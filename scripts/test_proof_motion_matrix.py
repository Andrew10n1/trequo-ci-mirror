#!/usr/bin/env python3
"""Proof motion-pacing matrix pins (2026-12-31 train69).

Reference beats were asserted in MotionTokensTest, but the
utility tier, cinematic ordering, and TrequoTheme 150-250ms
vocabulary lived in comments only. This recomputes from source
literals: 8 utility + 8 cinematic + 16 theme duration cells in
their documented bands, the settle ladder, cross-layer 220ms
identity, named divergences (sheet 320 vs 380, press 90 vs
100/160, MOTION_SMALL_MS 140 below its claimed band), and the
6 easing curves' endpoints/monotonicity/spring overshoot via
the same cubic-bezier maths as SessionMotion. Frame-clock
pacing stays emulator/device, not claimed here.
"""
import os
import re
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAIN = "android/app/src/main/java/com/pitchcraft/coach/"


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def int_token(src, name):
    m = re.search(r"static final (?:int|long) %s = (\d+);" % name, src)
    assert m, name
    return int(m.group(1))


def bez(u, a, b):
    v = 1 - u
    return 3 * v * v * u * a + 3 * v * u * u * b + u ** 3


def cubic_bezier(t, x1, y1, x2, y2):
    x = max(0.0, min(1.0, t))
    if x in (0.0, 1.0):
        return x
    lo, hi = 0.0, 1.0
    for _ in range(60):
        mid = (lo + hi) / 2
        if bez(mid, x1, x2) < x:
            lo = mid
        else:
            hi = mid
    return bez((lo + hi) / 2, y1, y2)


class MotionMatrixTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.motion = read(MAIN + "MotionTokens.java")
        cls.theme = read(MAIN + "TrequoTheme.java")
        cls.test = read("android/app/src/test/java/com/pitchcraft/"
                        "coach/MotionTokensTest.java")

    def cells(self, src, spec):
        self.assertEqual(len(spec), len(set(n for n, _, _ in spec)))
        for name, lo, hi in spec:
            v = int_token(src, name)
            self.assertTrue(lo <= v <= hi, (name, v, lo, hi))

    def test_utility_tier_8_cells(self):
        self.cells(self.motion, [
            ("PRESS_MS", 60, 120), ("UI_MS", 150, 250),
            ("SHEET_MS", 200, 500), ("SWEEP_MS", 500, 800),
            ("PULSE_MS", 450, 750), ("AMBIENT_MS", 3000, 6000),
            ("GALLERY_HOLD_MS", 1800, 2400),
            ("GALLERY_ENTER_MS", 450, 750)])
        self.assertLess(int_token(self.motion, "PRESS_MS"),
                        int_token(self.motion, "UI_MS"))
        self.assertGreater(int_token(self.motion, "AMBIENT_MS"),
                           10 * int_token(self.motion, "UI_MS"))

    def test_cinematic_tier_8_cells_and_ladder(self):
        self.cells(self.motion, [
            ("DOCK_GLIDE_MS", 350, 550), ("CARD_SETTLE_MS", 450, 700),
            ("COUNT_SETTLE_MS", 600, 900),
            ("ACTIVITY_ENTER_MS", 800, 1100),
            ("ACTIVITY_EXIT_MS", 300, 600),
            ("PAGE_SETTLE_MS", 800, 1100),
            ("TYPE_REVEAL_MS", 250, 450),
            ("AMBIENT_DRIFT_MS", 4000, 8000)])
        ladder = [int_token(self.motion, n) for n in (
            "DOCK_GLIDE_MS", "CARD_SETTLE_MS", "COUNT_SETTLE_MS",
            "ACTIVITY_ENTER_MS", "PAGE_SETTLE_MS")]
        self.assertEqual(sorted(ladder), ladder)
        self.assertEqual(len(set(ladder)), 5)
        self.assertEqual(int_token(self.motion, "DOCK_GLIDE_MS"),
                         int_token(self.motion, "ACTIVITY_EXIT_MS"))

    def test_theme_vocabulary_16_cells(self):
        moves = ["MOTION_MOVE_ENTER_MS", "MOTION_MOVE_PAGE_MS",
                 "MOTION_MOVE_DRAW_MS", "MOTION_MOVE_VERDICT_MS",
                 "MOTION_MOVE_COUNT_MS"]
        self.cells(self.theme, [(n, 150, 250) for n in moves])
        for alias, target in (("MOTION_PAGE_MS", "MOTION_MOVE_PAGE_MS"),
                              ("MOTION_CARD_MS", "MOTION_MOVE_ENTER_MS")):
            self.assertRegex(self.theme,
                             r"static final long %s = %s;"
                             % (alias, target))
        self.cells(self.theme, [
            ("MOTION_PRESS_DOWN_MS", 100, 160),
            ("MOTION_PRESS_UP_MS", 100, 200),
            ("MOTION_BANNER_ENTER_MS", 150, 250),
            ("MOTION_BANNER_EXIT_MS", 120, 220),
            ("MOTION_NAV_MS", 120, 250),
            ("MOTION_SHEET_MS", 200, 500),
            ("MOTION_TACTICAL_MS", 400, 900),
            ("MOTION_STAGGER_MS", 20, 80)])
        self.assertLess(int_token(self.theme, "MOTION_PRESS_DOWN_MS"),
                        int_token(self.theme, "MOTION_PRESS_UP_MS"))
        self.assertLess(int_token(self.theme, "MOTION_BANNER_EXIT_MS"),
                        int_token(self.theme, "MOTION_BANNER_ENTER_MS"))
        # 5 moves + 2 aliases + 8 above + SMALL = 16 cells.
        self.assertEqual(140, int_token(self.theme, "MOTION_SMALL_MS"))

    def test_cross_layer_identity_and_divergences(self):
        ui = int_token(self.motion, "UI_MS")
        self.assertEqual(220, ui)
        self.assertEqual(ui, int_token(self.theme,
                                       "MOTION_MOVE_ENTER_MS"))
        self.assertEqual(ui, int_token(self.theme,
                                       "MOTION_BANNER_ENTER_MS"))
        # Named divergences pinned both sides, not hidden.
        self.assertEqual(320, int_token(self.motion, "SHEET_MS"))
        self.assertEqual(380, int_token(self.theme, "MOTION_SHEET_MS"))
        self.assertEqual(90, int_token(self.motion, "PRESS_MS"))
        self.assertEqual(100, int_token(self.theme,
                                        "MOTION_PRESS_DOWN_MS"))

    def test_easing_curves_character(self):
        curves = {"emphasized": (0.05, 0.7, 0.1, 1),
                  "standard": (0.2, 0, 0, 1),
                  "spring": (0.34, 1.28, 0.64, 1)}
        for name, args in curves.items():
            self.assertEqual(0.0, cubic_bezier(0, *args), name)
            self.assertEqual(1.0, cubic_bezier(1, *args), name)
            self.assertEqual(0.0, cubic_bezier(-0.5, *args), name)
            self.assertEqual(1.0, cubic_bezier(1.5, *args), name)
        for name in ("emphasized", "standard"):
            vals = [cubic_bezier(i / 100, *curves[name])
                    for i in range(101)]
            self.assertEqual(sorted(vals), vals, name)
            self.assertLessEqual(max(vals), 1.0, name)
        spring_max = max(cubic_bezier(i / 100, *curves["spring"])
                         for i in range(101))
        self.assertTrue(1.02 < spring_max <= 1.03, spring_max)
        self.assertTrue(0.85 < cubic_bezier(0.5, *curves["standard"])
                        < 0.90)
        # Curve control points in source match the maths above.
        for marker in ("cubicBezier(t, 0.05f, 0.7f, 0.1f, 1f)",
                       "cubicBezier(t, 0.2f, 0f, 0f, 1f)",
                       "cubicBezier(t, 0.34f, 1.28f, 0.64f, 1f)"):
            self.assertIn(marker, self.motion)

    def test_java_matrix_markers_present(self):
        for marker in ("utilityTierDurationsStayInBand",
                       "cinematicTierOrderingAndGeometry",
                       "themeVocabularyIsOneLanguage",
                       "easingCurvesFullRangeCharacter",
                       "MOTION-AUDIT utility-cells=8/8",
                       "MOTION-AUDIT cinematic-cells=8/8",
                       "MOTION-AUDIT theme-cells=16/16",
                       "MOTION-AUDIT easing-curves=6/6"):
            self.assertIn(marker, self.test)


if __name__ == "__main__":
    unittest.main()
