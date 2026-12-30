#!/usr/bin/env python3
"""Unit tests for measure core on synthetic images. Run: python3 -m unittest -v"""
import json, unittest
from pathlib import Path
from PIL import Image
import capture_compare as cc

def solid(w=60, h=60, v=0): return Image.new("L", (w, h), v)

class LandingDiff(unittest.TestCase):
    def test_identical_is_zero(self):
        self.assertEqual(cc.landing_diff_pct(solid(v=128), solid(v=128)), 0.0)
    def test_full_change_is_100(self):
        self.assertEqual(cc.landing_diff_pct(solid(v=0), solid(v=255)), 100.0)
    def test_below_threshold_is_zero(self):  # delta 12 not > 12
        self.assertEqual(cc.landing_diff_pct(solid(v=100), solid(v=112)), 0.0)
    def test_above_threshold(self):
        self.assertEqual(cc.landing_diff_pct(solid(v=100), solid(v=113)), 100.0)
    def test_half_changed(self):
        a, b = solid(), solid()
        for x in range(30, 60):
            for y in range(60): b.putpixel((x, y), 255)
        self.assertAlmostEqual(cc.landing_diff_pct(a, b), 50.0, delta=1.0)
    def test_stride_samples(self):  # change only off-stride pixels -> 0%
        a, b = solid(), solid()
        for x in range(60):
            for y in range(60):
                if x % 6 or y % 6: b.putpixel((x, y), 255)
        self.assertEqual(cc.landing_diff_pct(a, b, stride=6), 0.0)
    def test_resize_b(self):
        self.assertEqual(cc.landing_diff_pct(solid(60,60,10), solid(30,30,10)), 0.0)
    def test_frame_to_frame(self):
        seq = [solid(v=0), solid(v=0), solid(v=255)]
        self.assertEqual(cc.frame_to_frame_pct(seq), [0.0, 100.0])

class Geometry(unittest.TestCase):
    def test_peek_mask_dock(self):
        g = cc.geometry_report({"density":3,"peek_px":205,"frame_width_px":1080,
            "mask_ramp_px":48,"dock_bounds_px":[24,2100,1056,2250],
            "hero_bounds_px":[0,0,1080,1140],"frame_height_px":2280})
        self.assertAlmostEqual(g["peek_dp"], 68.33); self.assertAlmostEqual(g["peek_share_of_width"], 0.1898)
        self.assertEqual(g["mask_ramp_dp"], 16.0); self.assertEqual(g["dock_size_dp"], [344.0, 50.0])
        self.assertEqual(g["hero_share_of_height"], 0.5)
    def test_duration_delta(self):
        self.assertEqual(cc.duration_delta_pct(2.0, 2.2), 10.0)

class Config(unittest.TestCase):
    def test_missing_clips_flagged_not_faked(self):
        cfg = json.loads((Path(__file__).parent/"references.json").read_text())
        for name in ("reel","inside-run"):
            clip, f = cc.resolve_clip(cfg, name)
            self.assertIsNone(f); self.assertTrue(clip["missing"])
    def test_windows_within_expected_duration(self):
        cfg = json.loads((Path(__file__).parent/"references.json").read_text())
        for name, clip in cfg["clips"].items():
            for wname, w in clip["windows"].items():
                self.assertLess(w["start_s"], w["end_s"], f"{name}/{wname}")
                if clip["expected"].get("duration_s"):
                    self.assertLessEqual(w["end_s"], clip["expected"]["duration_s"]+0.1, f"{name}/{wname}")

if __name__ == "__main__": unittest.main()
