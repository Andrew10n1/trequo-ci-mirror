#!/usr/bin/env python3
"""Proof contrast-matrix pins (2026-12-30 train66).

Denominators pinned so coverage cannot silently shrink:
  - text contrast: 12 text/semantic tokens x 7 surface tokens
    = 84/84 cells at the 4.5:1 WCAG text floor (was 6 approved
    pairs, all on GROUND/PITCH). Tightest cell at base:
    ERROR on RAISED ~4.98:1.
  - non-text contrast: CONTROL_RIM (tappable ghost-control
    boundary) x 7 surfaces = 7/7 cells at the 3:1 floor.
    At base 0xFF706681 cleared only GROUND (3.21:1) and
    failed SURFACE (2.99:1) / RAISED (2.88:1) despite its
    comment claiming 3:1; the token is lightened to
    0xFF7A6F8C (>=3.30:1 on the lightest surface) in the
    same patch. HAIRLINE/FIELD_BORDER are decorative-only
    and deliberately excluded, named here so the exclusion
    is a decision, not an oversight.
Ratios are recomputed from the token literals in
PremiumUi.java / CraftGate.java, so a palette move that
breaks a cell fails here and in CraftGateTest, never
silently. This pins token pairs only; rendered text over
photos/scrims stays a frames/device-tier check.
"""
import os
import re
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAIN = "android/app/src/main/java/com/pitchcraft/coach/"


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def tokens(src):
    out = {}
    for name, val in re.findall(
            r"static final int (\w+) = 0xFF([0-9A-Fa-f]{6});", src):
        out[name] = val.upper()
    return out


def luminance(hex6):
    chans = [int(hex6[i:i + 2], 16) / 255.0 for i in (0, 2, 4)]
    chans = [c / 12.92 if c <= 0.03928
             else ((c + 0.055) / 1.055) ** 2.4 for c in chans]
    return 0.2126 * chans[0] + 0.7152 * chans[1] + 0.0722 * chans[2]


def ratio(fg, bg):
    a, b = luminance(fg), luminance(bg)
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)


SURFACES = ["GROUND", "SURFACE", "RAISED", "DEEP", "FIELD_FILL",
            "NAV_ACTIVE_FILL", "CALLOUT_FILL"]
# TEXT=CREAM, TEXT_MUTED=MUTED, GOLD delegate to CraftGate.
TEXT_TOKENS = ["CREAM", "TEXT_SECONDARY", "MUTED", "GOLD",
               "DOCK_MUTED", "SUCCESS", "WARNING", "ERROR",
               "INFO", "ERROR_TEXT", "SEVERITY_HIGH",
               "SEVERITY_MED"]


class ProofContrastMatrixTest(unittest.TestCase):
    def setUp(self):
        self.premium = tokens(read(MAIN + "PremiumUi.java"))
        self.craft = tokens(read(MAIN + "CraftGate.java"))
        self.all = dict(self.premium)
        self.all.update(self.craft)

    def test_text_matrix_84_of_84_at_4_5(self):
        cells = 0
        worst = (None, 99.0)
        for fg in TEXT_TOKENS:
            for bg in SURFACES:
                r = ratio(self.all[fg], self.all[bg])
                self.assertGreaterEqual(
                    r, 4.5, "%s on %s ratio=%.2f" % (fg, bg, r))
                if r < worst[1]:
                    worst = (fg + " on " + bg, r)
                cells += 1
        self.assertEqual(cells, 84)
        self.assertEqual(worst[0], "ERROR on RAISED")

    def test_control_rim_7_of_7_at_3_0(self):
        self.assertEqual(self.premium["CONTROL_RIM"], "7A6F8C")
        for bg in SURFACES:
            r = ratio(self.premium["CONTROL_RIM"], self.all[bg])
            self.assertGreaterEqual(
                r, 3.0, "CONTROL_RIM on %s ratio=%.2f" % (bg, r))

    def test_java_matrix_markers_present(self):
        src = read("android/app/src/test/java/com/pitchcraft/"
                   "coach/CraftGateTest.java")
        for marker in (
                "textTokensClearTextFloorOnEverySurface",
                "controlRimClearsNonTextFloorOnEverySurface",
                "assertEquals(84, cells)",
                "CONTRAST-AUDIT text-cells=",
                "CONTRAST-AUDIT rim-cells=7/7",
                "PremiumUi.CONTROL_RIM",
                "CraftGate.CONTRAST_TEXT_MIN",
                "CraftGate.CONTRAST_LARGE_MIN"):
            self.assertIn(marker, src)

    def test_decorative_exclusion_named_not_silent(self):
        src = read(MAIN + "PremiumUi.java")
        self.assertIn("HAIRLINE = 0xFF4A2E68", src)
        self.assertIn("decorative only", src)


if __name__ == "__main__":
    unittest.main()
