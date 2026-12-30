#!/usr/bin/env python3
"""Weakest-family proof pins (home/create/board/profile, 2026-12-30).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack labelled-clickable matrix 16/16 family-cells
    (4 families x 411/320/XL/320-DE; was 4/16, 411 only)
  - tab-settle motion frames 7/7 dock pages (was 4/7, weakest
    create/board/profile missing, dock labels captured but
    never compared)
  - render assertions: required cells 4/4, board is a dock
    family, dock ink asserted in every cell
  - judge-subset for the four weakest families stays <100
    files with every changed family present in >=4 cells
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402
from render_assertions import DOCK_FAMILIES, REQUIRED_CELLS  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WEAKEST = ("home", "create", "board", "profile")
CELLS = ("411", "320", "320xl", "320de")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class WeakestFamilyProofTest(unittest.TestCase):
    def test_talkback_matrix_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("weakestFamiliesClickablesAreLabelledAt320",
                       "weakestFamiliesClickablesAreLabelledAtXl",
                       "weakestFamiliesClickablesAreLabelledAt320De",
                       'qualifiers = "w320dp-h640dp-xxhdpi"',
                       "fontScale = 2.0f",
                       'qualifiers = "de-w320dp-h640dp-xxhdpi"',
                       'audit(a, "board", "boardpro")'):
            self.assertIn(marker, src)
        # 411 cell pre-exists (home/create/profile EN + board EN).
        self.assertIn("homeLearnCreateProfileClickablesAreLabelled", src)
        self.assertIn("lessonBoardClickablesAreLabelled", src)

    def test_tab_settle_7_of_7_and_labels_compared(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for page in ('{"create", "create"}', '{"board", "boardpro"}',
                     '{"profile", "profile"}'):
            self.assertIn(page, src)
        self.assertIn("must not change dock labels/order", src)
        self.assertIn("dock item unlabelled on ", src)

    def test_render_assertion_denominators(self):
        self.assertEqual(REQUIRED_CELLS, ("411", "320", "XL", "320-DE"))
        for fam in WEAKEST:
            self.assertIn(fam, DOCK_FAMILIES)

    def test_judge_subset_weakest_under_100_all_cells(self):
        names = [f"rd-{cell}-{fam}.png" for fam in WEAKEST
                 for cell in CELLS]
        names += [f"rd-411-{fam}.png" for fam in
                  ("learn", "lesson", "analyse", "coachk", "search",
                   "matchlab", "settings")]
        names += [f"capture-tab-{p}.png" for p in
                  ("home", "create", "board", "profile")]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=WEAKEST)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in WEAKEST:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))


if __name__ == "__main__":
    unittest.main()
