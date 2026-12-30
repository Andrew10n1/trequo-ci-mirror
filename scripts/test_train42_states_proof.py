#!/usr/bin/env python3
"""Train42 states proof pins (search/matchlab/coachk/learn).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack train42 states matrix 24/24 state-cells (6 states x
    411/320/XL/320-DE; was 2/24, lesson steps at 411 only)
  - MatchLab run scrub + Coach K reveal motion settle 4/4 cells
    each (was 1/4 each, 411 only)
  - render/judge family mapping sees AnalyseDetail an-* frames
    in every cell, judge subset for the changed families stays
    <100 files
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402
from render_assertions import cell_of  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("search", "matchlab", "coachk", "learn")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train42StatesProofTest(unittest.TestCase):
    def test_talkback_train42_states_matrix_24_of_24(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train42StatesClickablesAreLabelled",
                       "train42StatesClickablesAreLabelledAt320",
                       "train42StatesClickablesAreLabelledAtXl",
                       "train42StatesClickablesAreLabelledAt320De",
                       'auditShown(a, "search/results")',
                       'auditShown(a, "search/nomatch")',
                       'auditShown(a, "coach/ask-open")',
                       'auditShown(a, "matchsim/live-run")',
                       "train42-states cell="):
            self.assertIn(marker, src)
        # Lesson steps ride the same matrix (step0+step1 per cell).
        self.assertIn('auditShown(a, "lesson/step" + step)', src)

    def test_matchsim_and_coachk_motion_4_of_4_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('matchSimRun("411", true)',
                       'matchSimRun("320", false)',
                       'matchSimRun("XL", false)',
                       'matchSimRun("320-DE", false)',
                       "matchSimRunSettlesAt320De",
                       'coachKReveal("411", true)',
                       'coachKReveal("320", false)',
                       'coachKReveal("XL", false)',
                       'coachKReveal("320-DE", false)',
                       "coachKRevealSettlesAt320De",
                       # DE finders, never EN-only at 320-DE.
                       "Frage Coach K",
                       "Fordere mich heraus"):
            self.assertIn(marker, src)

    def test_analyse_detail_frames_map_to_family_and_cells(self):
        self.assertEqual(family_of("an-411.png"), "analyse")
        self.assertEqual(family_of("an-320-low.png"), "analyse")
        self.assertEqual(family_of("an-320de-end.png"), "analyse")
        self.assertEqual(family_of("capture-matchsim-run-45.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-coachk-reveal-full.png"),
                         "coachk")
        self.assertEqual(cell_of("an-320de-end.png"), "320-DE")
        self.assertEqual(cell_of("an-320-low.png"), "320")
        self.assertEqual(cell_of("an-xl-mid.png"), "XL")
        self.assertEqual(cell_of("an-411.png"), "411")

    def test_judge_subset_train42_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += [f"an-{cell}.png" for cell in
                  ("411", "320", "xl", "320de")]
        names += ["sm-search-results-411.png",
                  "sm-matchlab-debrief-411.png",
                  "capture-coachk-reveal-full.png",
                  "capture-matchsim-run-45.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))


if __name__ == "__main__":
    unittest.main()
