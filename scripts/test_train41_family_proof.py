#!/usr/bin/env python3
"""Train41-family proof pins (learn/coach/search/matchsim, 2026-12-30).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack labelled-clickable matrix 16/16 family-cells
    (4 families x 411/320/XL/320-DE; was 4/16, 411 only)
  - tab-settle motion 28/28 page-cells (7 dock pages x
    411/320/XL/320-DE; was 7/28, 411 only, frames at 411 only)
  - render cell_of hyphen/underscore spellings classify to the
    same cells (320-de/de-320 = 320-DE, 320-xl = XL) with no
    false 320-DE from words ending in -de (code-320 = 320)
  - judge-subset for the four train41 families stays <100 files
    with every changed family present in >=4 cells
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402
from render_assertions import REQUIRED_CELLS, cell_of  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TRAIN41 = ("learn", "coachk", "search", "matchlab")
CELLS = ("411", "320", "320xl", "320de")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train41FamilyProofTest(unittest.TestCase):
    def test_talkback_matrix_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train41FamiliesClickablesAreLabelledAt320",
                       "train41FamiliesClickablesAreLabelledAtXl",
                       "train41FamiliesClickablesAreLabelledAt320De",
                       'audit(a, "learn", "learn")',
                       'audit(a, "coach", "coach")',
                       'audit(a, "search", "search")',
                       'audit(a, "matchsim", "matchsim")'):
            self.assertIn(marker, src)
        # 411 cell pre-exists (learn/coach/search/matchsim EN).
        self.assertIn("homeLearnCreateProfileClickablesAreLabelled", src)
        self.assertIn("coachSearchAnalyseClickablesAreLabelled", src)

    def test_tab_settle_28_of_28_page_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ("tabSwitchSettleFramesKeepDock",
                       "tabSwitchSettleKeepDockAt320",
                       "tabSwitchSettleKeepDockAtXl",
                       "tabSwitchSettleKeepDockAt320De",
                       "dockSettleMatrix"):
            self.assertIn(marker, src)
        self.assertIn("must not change dock labels/order", src)

    def test_render_cell_spellings(self):
        self.assertEqual(REQUIRED_CELLS, ("411", "320", "XL", "320-DE"))
        self.assertEqual(cell_of("sm-search-empty-320-de.png"), "320-DE")
        self.assertEqual(cell_of("sm-search-empty-de-320.png"), "320-DE")
        self.assertEqual(cell_of("sm-search-empty-320-xl.png"), "XL")
        self.assertEqual(cell_of("qr-code-320.png"), "320")

    def test_judge_subset_train41_under_100_all_cells(self):
        names = [f"rd-{cell}-{fam}.png" for fam in TRAIN41
                 for cell in CELLS]
        names += [f"rd-411-{fam}.png" for fam in
                  ("home", "create", "board", "profile", "lesson",
                   "analyse", "settings")]
        names += [f"capture-tab-{p}.png" for p in
                  ("learn", "coach", "home", "profile")]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=TRAIN41)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in TRAIN41:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))


if __name__ == "__main__":
    unittest.main()
