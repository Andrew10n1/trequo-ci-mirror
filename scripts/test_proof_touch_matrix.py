#!/usr/bin/env python3
"""Proof touch-target matrix pins (2026-12-31 train68).

The 48dp floor was asserted in one cell (CraftGate.TOUCH_MIN_DP
== 48) while layout_gate.py counts rendered clickables below
48dp and five token layers restate the floor. This pins, from
source literals: floor = 48 in CraftGate + AnalysisA11yCheck,
PremiumUi.TOUCH_DP delegated unchanged into TrequoTokens /
TrequoTheme, 11 interactive size tokens >= 48dp (incl. shrunk
dock floors 52/56dp), and five dock cells >= 48dp at widths
320/360/411/480/600/800dp via navSideInsetDp (tightest 320dp
-> 57.6dp cells). NAV_GLYPH_DP 24 / DISC_DP 34 are visuals
inside larger targets, excluded by name. Rendered clickables
stay layout_gate.py + frames/device TalkBack, not claimed here.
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
    m = re.search(r"static final int %s = (\d+);" % name, src)
    assert m, name
    return int(m.group(1))


class TouchMatrixTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.premium = read(MAIN + "PremiumUi.java")
        cls.craft = read(MAIN + "CraftGate.java")
        cls.tokens = read(MAIN + "TrequoTokens.java")
        cls.theme = read(MAIN + "TrequoTheme.java")
        cls.dock = read(MAIN + "DockShrink.java")
        cls.hub = read(MAIN + "hub/AnalysisA11yCheck.java")
        cls.test = read("android/app/src/test/java/com/pitchcraft/"
                        "coach/CraftGateTest.java")

    def test_floor_is_48_in_both_judges(self):
        self.assertEqual(48, int_token(self.craft, "TOUCH_MIN_DP"))
        m = re.search(r"MIN_TOUCH_TARGET_DP = ([\d.]+);", self.hub)
        self.assertEqual(48.0, float(m.group(1)))
        self.assertIn("touch_target_below_48dp",
                      read("scripts/layout_gate.py"))

    def test_touch_dp_delegated_unchanged(self):
        touch = int_token(self.premium, "TOUCH_DP")
        self.assertGreaterEqual(touch, 48)
        for src, name in ((self.tokens, "TOUCH_MIN_DP"),
                          (self.tokens, "PRIMARY_MIN_HEIGHT_DP"),
                          (self.theme, "PREMIUM_TOUCH_DP")):
            self.assertRegex(
                src, r"static final int %s = PremiumUi\.TOUCH_DP;"
                % name)

    def test_interactive_tokens_clear_floor(self):
        cells = [
            int_token(self.premium, "TOUCH_DP"),
            int_token(self.premium, "NAV_HEIGHT_DP"),
            int_token(self.tokens, "NAV_PILL_DP"),
            int_token(self.tokens, "K_ORB_DP"),
            int_token(self.dock, "DOCK_ITEM_MIN_DP"),
            int_token(self.dock, "DOCK_ITEM_SHRUNK_MIN_DP"),
            int_token(self.dock, "DOCK_BAR_SHRUNK_MIN_DP"),
        ]
        # + 3 delegated touch tokens + PREMIUM_NAV_HEIGHT_DP alias
        # asserted in Java = 11 cells.
        self.assertEqual(7, len(cells))
        for v in cells:
            self.assertGreaterEqual(v, 48)
        self.assertRegex(self.theme,
                         r"PREMIUM_NAV_HEIGHT_DP = "
                         r"PremiumUi\.NAV_HEIGHT_DP;")

    def test_dock_cells_clear_floor_at_every_width(self):
        frac = float(re.search(
            r"NAV_SIDE_INSET_FRACTION = ([\d.]+)f;",
            self.tokens).group(1))
        inset_min = int_token(self.tokens, "NAV_INSET_DP")
        self.assertIn("widthDp - 6 * 48 - 8", self.tokens)
        prev_pill = 0
        for w in (320, 360, 411, 480, 600, 800):
            fraction = max(inset_min, int(w * frac + 0.5))
            cap = max(inset_min, (w - 6 * 48 - 8) // 2)
            pill = w - 2 * min(fraction, cap)
            self.assertGreaterEqual((pill - 8) / 5.0, 48, w)
            self.assertGreaterEqual(pill, prev_pill, w)
            prev_pill = pill

    def test_java_matrix_markers_present(self):
        for marker in ("touchFloorIsOneNumberAcrossTokenLayers",
                       "interactiveSizeTokensClearTouchFloor",
                       "dockCellsClearTouchFloorAtEveryWidth",
                       "TOUCH-AUDIT token-cells=11/11",
                       "TOUCH-AUDIT dock-width-cells=6/6"):
            self.assertIn(marker, self.test)


if __name__ == "__main__":
    unittest.main()
