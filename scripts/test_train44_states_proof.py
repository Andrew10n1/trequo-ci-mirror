#!/usr/bin/env python3
"""Train44 states proof pins (conditional states + settings motion).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack conditional-states matrix 16/16 state-cells
    (4 states x 411/320/XL/320-DE; was 0/16, defaults only):
    profile goals-seeded, profile saved-analyses,
    analysehome question-selected, settings coach-connected
  - settings hub->section->hub motion settle 4/4 cells
    (was 1/4, 411 only)
  - render/judge family mapping sees capture-tab-coach as
    coachk (was family-less); judge subset for the changed
    families stays <100 files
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
FAMILIES = ("profile", "analyse", "settings", "coachk")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train44StatesProofTest(unittest.TestCase):
    def test_talkback_conditional_states_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train44StatesClickablesAreLabelled()",
                       "train44StatesClickablesAreLabelledAt320",
                       "train44StatesClickablesAreLabelledAtXl",
                       "train44StatesClickablesAreLabelledAt320De",
                       'auditShown(a, "profile/goals-seeded")',
                       'auditShown(a, "profile/saved-analyses")',
                       'auditShown(a, "analysehome/question-selected")',
                       'auditSettings(a, "coach")',
                       "CoachGoals.KEY",
                       "SavedAnalysisStore.KEY",
                       "AnalyseJourney.QUESTION_KEY",
                       '"coach.endpoint"',
                       "train44-states cell="):
            self.assertIn(marker, src)

    def test_settings_section_switch_motion_4_of_4_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "SettingsDetailShotsTest.java")
        for marker in ('settingsSectionSwitch("411")',
                       'settingsSectionSwitch("320")',
                       'settingsSectionSwitch("XL")',
                       'settingsSectionSwitch("320-DE")',
                       "settingsSectionSwitchSettlesAt320",
                       "settingsSectionSwitchSettlesAtXl",
                       "settingsSectionSwitchSettlesAt320De",
                       "MOTION settings settle cell="):
            self.assertIn(marker, src)

    def test_capture_tab_frames_map_to_family_and_cells(self):
        self.assertEqual(family_of("capture-tab-coach.png"), "coachk")
        self.assertEqual(family_of("capture-tab-home.png"), "home")
        self.assertEqual(family_of("capture-tab-analysehome.png"),
                         "analyse")
        self.assertEqual(family_of("capture-tab-board.png"), "board")
        self.assertEqual(family_of("an-320de-end.png"), "analyse")
        self.assertEqual(family_of("set-320de-coach.png"), "settings")
        self.assertEqual(cell_of("set-320de-coach.png"), "320-DE")
        self.assertEqual(cell_of("an-xl.png"), "XL")

    def test_judge_subset_train44_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += [f"an-{cell}.png" for cell in
                  ("411", "320", "xl", "320de")]
        names += [f"set-{cell}-coach.png" for cell in
                  ("411", "320", "xl", "320de")]
        names += ["capture-tab-coach.png", "capture-tab-home.png",
                  "capture-coachk-reveal-full.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        self.assertIn("capture-tab-coach.jpg", picked)


if __name__ == "__main__":
    unittest.main()
