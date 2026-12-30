"""Stdlib unittest for tools/tracking. Run:
python3 -m unittest discover -s tools/tracking -p 'test_*.py'"""
import json
import os
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import backends
from tracking_core import (DEFAULT_IMGSZ, Detection, assign_teams,
                           build_clip, evaluate, pitch_corners_pairs,
                           solve_homography, apply_homography)

CORNERS = [(200, 150), (1720, 130), (1880, 950), (40, 980)]


class HomographyTest(unittest.TestCase):
    def test_corners_map_to_pitch(self):
        H, err = solve_homography(pitch_corners_pairs(CORNERS))
        self.assertLess(err, 1e-6)
        x, y = apply_homography(H, *CORNERS[0])
        self.assertAlmostEqual(x, -52.5, places=4)
        self.assertAlmostEqual(y, 34.0, places=4)

    def test_too_few_points_refused(self):
        with self.assertRaises(ValueError):
            solve_homography(pitch_corners_pairs(CORNERS)[:3])


class DefaultsTest(unittest.TestCase):
    def test_imgsz_default_1280(self):
        self.assertEqual(DEFAULT_IMGSZ, 1280)

    def test_agpl_flagged(self):
        self.assertIn("AGPL-3.0", backends.BACKEND_LICENCES["yolo"])
        self.assertIn("Apache-2.0", backends.BACKEND_LICENCES["rfdetr"])


class SyntheticEndToEndTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.mkdtemp()
        here = os.path.dirname(os.path.abspath(__file__))
        subprocess.run([sys.executable,
                        os.path.join(here, "make_synthetic_sample.py"),
                        cls.tmp], check=True, capture_output=True)
        dets, n, fps = backends.detect_replay_json(
            os.path.join(cls.tmp, "synthetic-detections.json"))
        cls.clip, cls.sidecar = build_clip(
            dets, n, fps, CORNERS, model_name="synthetic",
            model_licence="n/a", video_name="synthetic")
        with open(os.path.join(cls.tmp, "synthetic-ground-truth.json")) as fh:
            cls.gt = json.load(fh)

    def test_provenance_and_no_identity(self):
        self.assertEqual(self.clip["provenance"], "DETECTED_FROM_VIDEO")
        self.assertTrue(self.clip["source"].startswith("DETECTED_FROM_VIDEO"))
        blob = json.dumps(self.clip).lower()
        for forbidden in ("playername", "shirt", "jersey_number", "\"name\": \"player"):
            self.assertNotIn(forbidden, blob)
        for fr in self.clip["frames"]:
            for t in fr["tracks"]:
                self.assertIn(t["role"],
                              ("home", "away", "referee", "ball", "unknown"))
                self.assertIsInstance(t["id"], int)

    def test_one_ball_max(self):
        for fr in self.clip["frames"]:
            balls = [t for t in fr["tracks"] if t["role"] == "ball"]
            self.assertLessEqual(len(balls), 1)

    def test_accuracy_vs_ground_truth(self):
        m = evaluate(self.clip, self.gt, radius_m=2.0)
        print("\nsynthetic accuracy:", m)
        print("gates:", self.sidecar["quality_gates"])
        self.assertGreater(m["recall"], 0.85)
        self.assertGreater(m["precision"], 0.85)
        self.assertLess(m["mean_position_error_m"], 0.8)

    def test_team_assignment_from_colour(self):
        roles = {t["role"] for fr in self.clip["frames"] for t in fr["tracks"]}
        self.assertIn("home", roles)
        self.assertIn("away", roles)


class HonestyGateTest(unittest.TestCase):
    def test_no_colour_no_team(self):
        dets = []
        for f in range(20):
            for i in range(10):
                dets.append(Detection(frame=f, cls="player",
                                      x=400 + i * 100 + f * 2, y=600,
                                      w=36, h=90, conf=0.9))
        clip, sidecar = build_clip(dets, 20, 25.0, CORNERS,
                                   model_name="t", model_licence="t",
                                   video_name="t")
        roles = {t["role"] for fr in clip["frames"] for t in fr["tracks"]}
        self.assertEqual(roles, {"unknown"})
        self.assertIn("unknown", sidecar["quality_gates"]["team_assignment"])

    def test_long_gap_not_interpolated(self):
        dets = [Detection(frame=f, cls="player", x=960, y=600, w=36, h=90,
                          conf=0.9) for f in list(range(5)) + list(range(30, 35))]
        dets += [Detection(frame=f, cls="player", x=500 + i * 80, y=700,
                           w=36, h=90, conf=0.9)
                 for f in range(35) for i in range(6)]
        clip, _ = build_clip(dets, 35, 25.0, CORNERS, model_name="t",
                             model_licence="t", video_name="t")
        mid = [t for fr in clip["frames"][10:25] for t in fr["tracks"]
               if abs(t["x"]) < 2]
        self.assertEqual(mid, [])

    def test_assign_teams_gate(self):
        class T:
            pass
        tracks = []
        for i in range(8):
            t = T(); t.tid = i; t.cls = "player"
            t.jersey = [(200, 30, 30)] * 5 if i < 4 else [(205, 35, 35)] * 5
            tracks.append(t)
        teams, sep = assign_teams(tracks)
        self.assertEqual(teams, {})   # near-identical kits: refuse


if __name__ == "__main__":
    unittest.main()
