#!/usr/bin/env python3
"""Stdlib-only tests: synthetic detections with known ground truth.

Run: python3 -m unittest discover -s tools/tracking/tests -v
No ultralytics/torch/opencv needed — the core must stay testable bare.
"""
import math
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from trequo_tracking.export import ClipError, validate_clip
from trequo_tracking.geometry import Homography, load_calibration, solve_homography
from trequo_tracking.metrics import track_metrics
from trequo_tracking.pipeline import GateRefusal, run_pipeline
from trequo_tracking.teams import cluster_teams
from trequo_tracking.tracker import ByteStyleTracker, Detection

# A plausible broadcast view: pitch metres -> image pixels (1920x1080-ish).
# Far touchline compressed near the top, near touchline at the bottom.
PITCH_TO_IMAGE = Homography(
    [[14.0, 3.0, 960.0], [1.5, -9.0, 620.0], [0.0, -0.011, 1.0]],
    0.0, 0.0, 0)
CALIB_PITCH = [(-52.5, 34.0), (52.5, 34.0), (52.5, -34.0), (-52.5, -34.0),
               (0.0, 0.0), (-36.0, 20.16), (36.0, -20.16), (0.0, -34.0)]


def calibration():
    return solve_homography(
        [PITCH_TO_IMAGE.apply(x, y) for x, y in CALIB_PITCH], CALIB_PITCH)


def det_at(frame, cls, pitch_xy, conf=0.9, colour=None, h_px=90.0, w_px=36.0):
    u, v = PITCH_TO_IMAGE.apply(*pitch_xy)
    return Detection(frame=frame, cls=cls,
                     bbox=(u - w_px / 2, v - h_px, u + w_px / 2, v),
                     confidence=conf, colour=colour)


def synthetic_match(n_frames=100, fps=10.0):
    """6 players (3 red, 3 blue) + ball, constant velocities."""
    starts = [(-20.0, 10.0, 3.0, 0.0, (200, 30, 30)),
              (-20.0, -5.0, 2.0, 0.5, (205, 35, 32)),
              (-30.0, 0.0, 1.0, -0.2, (195, 28, 28)),
              (20.0, 8.0, -2.5, 0.0, (30, 60, 200)),
              (25.0, -10.0, -1.5, 0.4, (35, 65, 205)),
              (10.0, 0.0, -1.0, -0.3, (28, 58, 195))]
    dets = []
    for frame in range(n_frames):
        t = frame / fps
        for x0, y0, vx, vy, colour in starts:
            dets.append(det_at(frame, "player",
                               (x0 + vx * t, y0 + vy * t), colour=colour))
        dets.append(det_at(frame, "ball", (-5.0 + 4.0 * t, 2.0),
                           conf=0.8, h_px=18.0, w_px=18.0))
    return dets, starts


class HomographyTest(unittest.TestCase):
    def test_round_trip_and_error(self):
        h = calibration()
        self.assertLess(h.rms_error_m, 1e-6)
        for x, y in [(-40.0, 15.0), (0.0, 0.0), (33.3, -21.7)]:
            u, v = PITCH_TO_IMAGE.apply(x, y)
            gx, gy = h.apply(u, v)
            self.assertAlmostEqual(gx, x, places=6)
            self.assertAlmostEqual(gy, y, places=6)

    def test_landmark_calibration(self):
        pts = []
        for name, xy in [("corner_tl", (-52.5, 34.0)),
                         ("corner_tr", (52.5, 34.0)),
                         ("corner_br", (52.5, -34.0)),
                         ("corner_bl", (-52.5, -34.0)),
                         ("centre_spot", (0.0, 0.0))]:
            pts.append({"image": list(PITCH_TO_IMAGE.apply(*xy)),
                        "landmark": name})
        h = load_calibration({"points": pts})
        self.assertLess(h.rms_error_m, 1e-6)

    def test_too_few_points_refused(self):
        with self.assertRaises(ValueError):
            solve_homography([(0, 0), (1, 0), (1, 1)],
                             [(0, 0), (1, 0), (1, 1)])


class TrackerTest(unittest.TestCase):
    def test_identity_through_low_confidence_occlusion(self):
        tracker = ByteStyleTracker(min_hits=2)
        for frame in range(30):
            # Player crosses; frames 12-16 only a low-conf detection
            # (partial occlusion) — ByteTrack stage 2 must keep the id.
            conf = 0.3 if 12 <= frame <= 16 else 0.9
            tracker.update(frame, [det_at(frame, "player",
                                          (-10.0 + frame * 0.5, 0.0),
                                          conf=conf)])
        tracks = tracker.finish()
        self.assertEqual(len(tracks), 1)
        self.assertEqual(len(tracks[0].observations), 30)

    def test_low_conf_never_starts_track(self):
        tracker = ByteStyleTracker(min_hits=2)
        for frame in range(10):
            tracker.update(frame, [det_at(frame, "player", (0.0, 0.0),
                                          conf=0.3)])
        self.assertEqual(tracker.finish(), [])

    def test_two_players_keep_distinct_ids(self):
        tracker = ByteStyleTracker(min_hits=2)
        for frame in range(20):
            tracker.update(frame, [
                det_at(frame, "player", (-10.0 + frame * 0.4, 5.0)),
                det_at(frame, "player", (10.0 - frame * 0.4, -5.0))])
        self.assertEqual(len(tracker.finish()), 2)


class TeamsTest(unittest.TestCase):
    def test_colour_split_and_home_hint(self):
        sides, _ = cluster_teams(
            {1: (200, 30, 30), 2: (205, 35, 32), 3: (30, 60, 200),
             4: (35, 65, 205)}, home_colour=(210, 20, 20))
        self.assertEqual(sides[1][0], "home")
        self.assertEqual(sides[3][0], "away")
        self.assertGreater(sides[1][1], 0.8)


class MetricsTest(unittest.TestCase):
    def test_speed_distance_and_cap(self):
        # 3 m/s for 10 s at 10 fps = 30 m; one teleport step excluded.
        pts = [(f, -15.0 + 0.3 * f, 0.0) for f in range(101)]
        pts.append((101, 40.0, 0.0))   # 25 m in 0.1 s: implausible
        pts.append((102, 40.3, 0.0))
        m = track_metrics(pts, fps=10.0, smooth_window=1)
        self.assertAlmostEqual(m["distance_m"], 30.3, delta=0.05)
        self.assertAlmostEqual(m["max_speed_mps"], 3.0, delta=0.01)
        self.assertEqual(m["implausible_steps"], 1)


class PipelineTest(unittest.TestCase):
    def test_end_to_end_schema_speeds_provenance(self):
        dets, starts = synthetic_match()
        clip, quality = run_pipeline(
            dets, calibration(), fps=10.0, n_frames=100,
            home_colour=(200, 30, 30), min_mean_players=4.0)
        validate_clip(clip)  # mirror of PitchReplayClip.parse
        self.assertEqual(clip["contract"], "trequo.tracking-clip/1")
        self.assertEqual(clip["fromContract"], "pitch-replay/match.json@1")
        self.assertEqual(clip["pitch"], {"length": 105.0, "width": 68.0})
        self.assertIn("DETECTED_FROM_VIDEO", clip["source"])
        self.assertEqual(clip["producer"]["provenance"],
                         "DETECTED_FROM_VIDEO")
        self.assertIsNone(clip["homeAttacks"])  # not stated, not invented
        self.assertEqual(quality["playerTracks"], 6)
        self.assertEqual(quality["meanObservedPlayersPerFrame"], 6.0)
        self.assertEqual(quality["ballCoveragePct"], 100.0)
        roles = {t["role"] for fr in clip["frames"] for t in fr["tracks"]}
        self.assertEqual(roles, {"home", "away", "ball"})
        # Fastest player: 3.0 m/s over ~9.9 s.
        player_q = [t for t in quality["tracks"] if t["role"] == "home"]
        fastest = max(player_q, key=lambda t: t["max_speed_mps"])
        self.assertAlmostEqual(fastest["max_speed_mps"], 3.0, delta=0.15)
        self.assertAlmostEqual(fastest["distance_m"], 29.7, delta=1.5)
        # Positions land where ground truth put them (frame 0, x=-20).
        frame0 = clip["frames"][0]["tracks"]
        self.assertTrue(any(abs(t["x"] + 20.0) < 0.05
                            and abs(t["y"] - 10.0) < 0.05 for t in frame0))

    def test_gap_fill_is_observed_false(self):
        dets, _ = synthetic_match(n_frames=40)
        dets = [d for d in dets
                if not (d.cls == "ball" and d.frame in (20, 21))]
        clip, quality = run_pipeline(
            dets, calibration(), fps=10.0, n_frames=40,
            home_colour=(200, 30, 30))
        self.assertEqual(quality["gapFilledObservedFalse"], 2)
        filled = [t for fr in clip["frames"] if fr["frame"] in (20, 21)
                  for t in fr["tracks"] if t["role"] == "ball"]
        self.assertEqual(len(filled), 2)
        self.assertTrue(all(t["observed"] is False for t in filled))

    def test_off_pitch_dropped_not_clamped(self):
        dets, _ = synthetic_match(n_frames=30)
        for frame in range(30):  # a "player" in the stands, x=70 m
            dets.append(det_at(frame, "player", (70.0, 0.0),
                               colour=(200, 30, 30)))
        clip, quality = run_pipeline(
            dets, calibration(), fps=10.0, n_frames=30,
            home_colour=(200, 30, 30))
        self.assertEqual(quality["droppedOffPitch"], 30)
        xs = [t["x"] for fr in clip["frames"] for t in fr["tracks"]]
        self.assertTrue(all(abs(x) <= 54.5 for x in xs))

    def test_bad_calibration_gate_refuses(self):
        bad_pts = [PITCH_TO_IMAGE.apply(x, y) for x, y in CALIB_PITCH]
        bad_pts[0] = (bad_pts[0][0] + 160.0, bad_pts[0][1] + 120.0)
        bad = solve_homography(bad_pts, CALIB_PITCH)
        self.assertGreater(bad.rms_error_m, 1.0)
        dets, _ = synthetic_match(n_frames=20)
        with self.assertRaises(GateRefusal):
            run_pipeline(dets, bad, fps=10.0, n_frames=20)

    def test_too_few_players_gate_refuses(self):
        dets = [det_at(f, "player", (0.0 + f * 0.1, 0.0),
                       colour=(200, 30, 30)) for f in range(30)]
        with self.assertRaises(GateRefusal):
            run_pipeline(dets, calibration(), fps=10.0, n_frames=30)

    def test_long_window_gate_refuses(self):
        dets, _ = synthetic_match(n_frames=30)
        with self.assertRaises(GateRefusal):
            run_pipeline(dets, calibration(), fps=10.0, n_frames=9000)

    def _valid_clip(self):
        dets, _ = synthetic_match(n_frames=20)
        clip, _ = run_pipeline(dets, calibration(), fps=10.0, n_frames=20,
                               home_colour=(200, 30, 30))
        return clip

    def test_validator_refuses_off_pitch_coords_counted(self):
        clip = self._valid_clip()
        clip["frames"][0]["tracks"][0]["x"] = 500.0
        with self.assertRaisesRegex(ClipError, "outside pitch metres"):
            validate_clip(clip)

    def test_validator_refuses_role_flip_and_bad_confidence(self):
        clip = self._valid_clip()
        track = clip["frames"][1]["tracks"][0]
        track["role"] = "away" if track["role"] == "home" else "home"
        track["confidence"] = 1.7
        with self.assertRaisesRegex(ClipError, "role flip"):
            validate_clip(clip)

    def test_validator_refuses_sampling_and_fps_units(self):
        clip = self._valid_clip()
        clip["frames"][1]["t"] = 30.0
        with self.assertRaisesRegex(ClipError, "sampling"):
            validate_clip(clip)
        clip = self._valid_clip()
        clip["fps"] = 25000.0
        with self.assertRaisesRegex(ClipError, "fps"):
            validate_clip(clip)

    def test_validator_refuses_team_overflow(self):
        clip = self._valid_clip()
        frame = clip["frames"][0]
        for extra_id in range(100, 112):
            frame["tracks"].append({"id": extra_id, "role": "home",
                                    "x": 0.0, "y": 0.0, "observed": True})
        with self.assertRaisesRegex(ClipError, "more than 11"):
            validate_clip(clip)

    def test_validator_catches_contract_breaks(self):
        dets, _ = synthetic_match(n_frames=20)
        clip, _ = run_pipeline(dets, calibration(), fps=10.0, n_frames=20,
                               home_colour=(200, 30, 30))
        clip["frames"][0]["tracks"].append(
            dict(clip["frames"][0]["tracks"][0]))  # duplicate id
        with self.assertRaises(ClipError):
            validate_clip(clip)


if __name__ == "__main__":
    unittest.main()
