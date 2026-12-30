"""Tests for the offline tracker prototype. Run with:
    python3 -m unittest discover -s tools/tracker-prototype -p 'test_*.py'
"""
import os
import tempfile
import unittest
import xml.etree.ElementTree as ET

from trackproto.homography import estimate_homography, apply_homography, solve_linear
from trackproto.detect import Detection
from trackproto.tracker import ByteTrackLite
from trackproto.idsse_out import track_rows, write_positions_xml
from trackproto import pipeline, synth


class HomographyTest(unittest.TestCase):
    def test_solve_linear_known_system(self):
        x = solve_linear([[2.0, 1.0], [1.0, 3.0]], [5.0, 10.0])
        self.assertAlmostEqual(x[0], 1.0, places=9)
        self.assertAlmostEqual(x[1], 3.0, places=9)

    def test_corners_round_trip(self):
        src = [(0.0, 0.0), (105.0, 0.0), (105.0, 68.0), (0.0, 68.0)]
        dst = [(20.0, 170.0), (300.0, 170.0), (260.0, 30.0), (60.0, 30.0)]
        h = estimate_homography(src, dst)
        for (sx, sy), (dx, dy) in zip(src, dst):
            px, py = apply_homography(h, sx, sy)
            self.assertAlmostEqual(px, dx, places=6)
            self.assertAlmostEqual(py, dy, places=6)

    def test_inverse_maps_pixel_to_pitch(self):
        src = [(0.0, 0.0), (105.0, 0.0), (105.0, 68.0), (0.0, 68.0)]
        dst = [(20.0, 170.0), (300.0, 170.0), (260.0, 30.0), (60.0, 30.0)]
        inv = estimate_homography(dst, src)
        x, y = apply_homography(inv, *synth.pitch_to_image(52.5, 34.0))
        self.assertAlmostEqual(x, 52.5, places=6)
        self.assertAlmostEqual(y, 34.0, places=6)

    def test_degenerate_points_rejected(self):
        with self.assertRaises(ValueError):
            estimate_homography([(0, 0), (1, 1), (2, 2), (3, 3)], [(0, 0), (1, 1), (2, 2), (3, 3)])


class TrackerTest(unittest.TestCase):
    def test_identity_kept_for_moving_objects(self):
        tr = ByteTrackLite()
        ids = set()
        for f in range(20):
            dets = [Detection(10 + f * 0.8, 20.0, 4.0, 0.9), Detection(100.0, 60 - f * 0.5, 4.0, 0.9)]
            matched = tr.update(dets, f)
            ids |= {t.track_id for t in matched}
        self.assertEqual(len(ids), 2)

    def test_low_score_detection_rescues_track_in_second_stage(self):
        tr = ByteTrackLite()
        tr.update([Detection(50.0, 50.0, 4.0, 0.9)], 0)
        tr.update([Detection(50.5, 50.0, 4.0, 0.25)], 1)   # only a low-score detection
        self.assertEqual(tr.stats["matched_low"], 1)
        self.assertEqual(len(tr.tracks), 1)

    def test_track_survives_short_gap(self):
        tr = ByteTrackLite(max_age=5)
        first = tr.update([Detection(30.0, 30.0, 4.0, 0.9)], 0)[0].track_id
        for f in range(1, 4):
            tr.update([], f)
        again = tr.update([Detection(31.0, 30.0, 4.0, 0.9)], 4)[0].track_id
        self.assertEqual(first, again)


class SynthAndOutputTest(unittest.TestCase):
    def test_truth_is_inside_pitch(self):
        for f in (0, 50, 99):
            for _, (team, x, y) in synth.truth_at(f, 100).items():
                self.assertTrue(-1 <= x <= synth.PITCH_L + 1, (team, x))
                self.assertTrue(-1 <= y <= synth.PITCH_W + 1, (team, y))

    def test_idsse_coordinates_are_centre_origin(self):
        rows = track_rows({"P": [(0, 52.5, 34.0), (1, 52.5 + 0.4, 34.0)]}, 25.0)["P"]
        self.assertAlmostEqual(rows[0]["X"], 0.0)
        self.assertAlmostEqual(rows[0]["Y"], 0.0)
        self.assertAlmostEqual(rows[1]["D"], 0.4)
        self.assertAlmostEqual(rows[1]["S"], 10.0)

    def test_xml_matches_idsse_layout(self):
        rows = track_rows({"PROTO-RED-001": [(0, 10.0, 20.0), (1, 10.2, 20.0)]}, 25.0)
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, "positions.xml")
            write_positions_xml(path, "PROTO-CLIP-0001", rows, {"PROTO-RED-001": "PROTO-TEAM-RED"},
                                25.0, "2026-12-16T00:00:00+00:00")
            root = ET.parse(path).getroot()
        self.assertEqual(root.tag, "PutDataRequest")
        pitch = root.find("./Positions/MetaData/PitchSize")
        self.assertEqual((pitch.get("X"), pitch.get("Y")), ("105.00", "68.00"))
        frameset = root.find("./Positions/FrameSet")
        self.assertEqual(frameset.get("PersonId"), "PROTO-RED-001")
        frame = frameset.find("Frame")
        self.assertEqual(set(frame.keys()), {"N", "T", "X", "Y", "D", "S", "A", "M"})


class RfDetrGuardTest(unittest.TestCase):
    def test_platform_licence_sizes_refused(self):
        from trackproto.detect import RfDetrDetector
        for size in ("RFDETRMedium", "RFDETRLarge", "RFDETRXLarge", "RFDETR2XLarge", "RFDETRNano2"):
            with self.assertRaises(ValueError):
                RfDetrDetector(model_size=size)


class EndToEndTest(unittest.TestCase):
    def test_synthetic_clip_tracks_within_one_metre(self):
        result = pipeline.run(n_frames=40)
        score = result["score"]
        self.assertIsNotNone(score["recall_within_1m"])
        self.assertGreaterEqual(score["recall_within_1m"], 0.95)
        self.assertLess(score["mean_error_m"], 0.5)
        self.assertLess(score["id_switches"], 5)
        self.assertEqual(result["detector"], "colour-blob-stand-in")


if __name__ == "__main__":
    unittest.main()
