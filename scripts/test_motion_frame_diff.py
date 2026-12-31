#!/usr/bin/env python3
"""Unit tests for motion_frame_diff on synthetic frame sequences."""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from PIL import Image
import motion_frame_diff as m


def write_seq(d, name, values):
    for t, v in zip((0, 120, 300, 700, 1200), values):
        Image.new("L", (270, 600), v).save(
            Path(d) / ("motion-%s-%dms.png" % (name, t)))


class MotionFrameDiffTest(unittest.TestCase):
    def test_moving_sequence_passes(self):
        with tempfile.TemporaryDirectory() as d:
            write_seq(d, "exhibit-reveal", [20, 60, 110, 160, 200])
            r = m.check_sequence(d, "exhibit-reveal", "motion")
            self.assertTrue(r["pass"], r)

    def test_frozen_sequence_fails(self):
        with tempfile.TemporaryDirectory() as d:
            write_seq(d, "board-step", [90, 90, 90, 90, 90])
            self.assertFalse(m.check_sequence(d, "board-step", "motion")["pass"])

    def test_jump_cut_fails(self):
        # End state reached by mid frame: scale-0 behaviour, must fail.
        with tempfile.TemporaryDirectory() as d:
            write_seq(d, "session-phase", [20, 200, 200, 200, 200])
            self.assertFalse(
                m.check_sequence(d, "session-phase", "motion")["pass"])

    def test_missing_frames_fail(self):
        with tempfile.TemporaryDirectory() as d:
            write_seq(d, "dock-shrink", [20, 200])
            r = m.check_sequence(d, "dock-shrink", "motion")
            self.assertFalse(r["pass"])
            self.assertIn("only 2 frames", r["error"])

    def test_reduced_motion_still_passes(self):
        with tempfile.TemporaryDirectory() as d:
            write_seq(d, "reduced-exhibit", [200, 200, 200, 200, 200])
            self.assertTrue(
                m.check_sequence(d, "reduced-exhibit", "reduced")["pass"])

    def test_reduced_motion_moving_fails(self):
        with tempfile.TemporaryDirectory() as d:
            write_seq(d, "reduced-exhibit", [20, 60, 110, 160, 200])
            self.assertFalse(
                m.check_sequence(d, "reduced-exhibit", "reduced")["pass"])

    def test_main_exit_codes(self):
        with tempfile.TemporaryDirectory() as d:
            for name, kind in m.SEQUENCES.items():
                write_seq(d, name,
                          [200] * 5 if kind == "reduced"
                          else [20, 60, 110, 160, 200])
            self.assertEqual(0, m.main([d]))
            write_seq(d, "dock-shrink", [90] * 5)
            self.assertEqual(1, m.main([d]))


if __name__ == "__main__":
    unittest.main()
