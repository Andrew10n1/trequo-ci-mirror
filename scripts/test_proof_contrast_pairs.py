#!/usr/bin/env python3
"""Proof intended-pair contrast pins (2026-12-30 train67).

Train66 asserted 12 text tokens x 7 surfaces (84 cells) + the
CONTROL_RIM row. The palette also declares intended pairs that
matrix never touches; this pins them so coverage cannot shrink:
  - 46 intended text cells at the 4.5:1 floor: on-accent ink x
    7 accent fills, semantic text on its tint surface (4),
    feature colours x featured surfaces (6 x 3 = 18),
    chalk/instrument/tag text on its board (11), the
    magnetic-disc label rule (DISC_INK on cream, WHITE on
    red/blue, 3), ink on gold button/Tifo gold (3).
  - 44 board-mark non-text cells at 3:1: 11 marks (teams, ball,
    pass/defence/space, discs, chalk) x 4 board bands.
At base 4 text cells failed: CHALK_FAINT on CHALK_BOARD 4.31:1
and CHALK_BOARD_DEEP 4.45:1, WHITE on DISC_RED 3.91:1 and
DISC_BLUE 3.20:1. Tokens moved in the same patch: CHALK_FAINT
0xFF8A8578 -> 0xFF959082, DISC_RED 0xFFE5484D -> 0xFFD34247,
DISC_BLUE 0xFF4C8DFF -> 0xFF3E74D1 (discs darkened for their
white labels while still clearing 3:1 against every board
band; tightest DISC_BLUE on PITCH_B 3.11:1). MARKER_LOCKED is
excluded by name: a deliberately dim locked state.
Ratios recomputed from PremiumUi literals; a palette move
breaking a cell fails here and in CraftGateTest. Token pairs
only; rendered text over photos/scrims stays frames/device.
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


TEXT_PAIRS = (
    [("ON_ACCENT_" + x, "ACCENT_" + x) for x in (
        "ACID_LIME", "PITCH_GREEN", "ICE_BLUE", "AMBER",
        "VIOLET", "TEAL", "ROSE")]
    + [("SUCCESS", "SUCCESS_TINT"), ("ERROR_TEXT", "ERROR_TINT"),
       ("CREAM", "SUCCESS_TINT"), ("CREAM", "ERROR_TINT")]
    + [(fg, bg) for fg in (
        "FEATURE_LIME", "FEATURE_LAVENDER", "FEATURE_TEAL",
        "FEATURE_ROSE", "FEATURE_BLUE", "FEATURE_SKY")
       for bg in ("FEATURED_A", "FEATURED_B", "FEATURED_C")]
    + [(fg, bg) for fg in ("CHALK", "CHALK_DIM", "CHALK_FAINT")
       for bg in ("CHALK_BOARD", "CHALK_BOARD_DEEP")]
    + [("INSTRUMENT_CHALK", "INSTRUMENT_BOARD"),
       ("INSTRUMENT_CHALK_MUTED", "INSTRUMENT_BOARD"),
       ("CHALK_UI_DIM", "CHALK_UI_BOARD"),
       ("CHALK_UI_DIM", "CHALK_UI_BOARD_DEEP"),
       ("TAG_CHALK", "TAG_BOARD"),
       ("DISC_INK", "CHALK"), ("WHITE", "DISC_RED"),
       ("WHITE", "DISC_BLUE"),
       ("ON_GOLD_DARK", "BUTTON_GOLD_TOP"),
       ("ON_GOLD_DARK", "BUTTON_GOLD_FOOT"),
       ("TIFO_INK", "TIFO_GOLD")])

MARKS = ["TEAM_HOME", "TEAM_OPPONENT", "TEAM_NEUTRAL",
         "TEAM_THIRD", "BALL", "PASS", "DEFENCE",
         "TACTICAL_SPACE", "DISC_RED", "DISC_BLUE", "CHALK"]
BANDS = ["DIAGRAM_BOARD", "PITCH_B", "PITCH_C"]
# PITCH_A delegates to CraftGate.PITCH (0xFF2A1848, = CHALK_BOARD
# value); asserted in Java, value-pinned here via CHALK_BOARD.


class ProofContrastPairsTest(unittest.TestCase):
    def setUp(self):
        self.tok = tokens(read(MAIN + "PremiumUi.java"))
        # CREAM/TEXT delegate to CraftGate literals.
        self.tok.update(tokens(read(MAIN + "CraftGate.java")))
        self.java = read(
            "android/app/src/test/java/com/pitchcraft/coach/"
            "CraftGateTest.java")

    def test_intended_text_pairs_46_of_46_at_4_5(self):
        self.assertEqual(46, len(TEXT_PAIRS))
        for fg, bg in TEXT_PAIRS:
            r = ratio(self.tok[fg], self.tok[bg])
            self.assertGreaterEqual(
                r, 4.5, "%s on %s ratio=%.2f" % (fg, bg, r))

    def test_board_marks_44_cells_at_3_0(self):
        cells = 0
        for mark in MARKS:
            for band in BANDS + ["CHALK_BOARD"]:
                r = ratio(self.tok[mark], self.tok[band])
                self.assertGreaterEqual(
                    r, 3.0, "%s on %s ratio=%.2f" % (mark, band, r))
                cells += 1
        self.assertEqual(44, cells)

    def test_fixed_tokens_pinned(self):
        self.assertEqual("959082", self.tok["CHALK_FAINT"])
        self.assertEqual("D34247", self.tok["DISC_RED"])
        self.assertEqual("3E74D1", self.tok["DISC_BLUE"])
        conv = read("android/app/src/test/java/com/pitchcraft/"
                    "coach/TokenConvergenceTest.java")
        self.assertIn("0xFFD34247, PremiumUi.DISC_RED", conv)

    def test_java_matrix_markers_present(self):
        for marker in ("intendedTextPairsClearTextFloor",
                       "boardMarksClearNonTextFloorOnEveryBand",
                       "assertEquals(46, pairs.length)",
                       "assertEquals(44, cells)",
                       "CONTRAST-AUDIT intended-text-cells=46/46",
                       "CONTRAST-AUDIT board-mark-cells=",
                       "MARKER_LOCKED stays excluded by name"):
            self.assertIn(marker, self.java)

    def test_disc_label_rule_source(self):
        kit = read(MAIN + "ChalkInstrumentKit.java")
        self.assertIn("fill == DISC_CREAM ? PremiumUi.DISC_INK"
                      " : PremiumUi.WHITE", kit)


if __name__ == "__main__":
    unittest.main()
