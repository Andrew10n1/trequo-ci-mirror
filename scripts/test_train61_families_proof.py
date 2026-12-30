#!/usr/bin/env python3
"""Train61 family proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack train61-state matrix 16/16 state-cells (4 states
    x 411/320/XL/320-DE; was 0/16): coach/disclosure-entries
    (always/sharing/never/warning + share toggle spoken),
    search/route-line (one spoken line, IMPORTANT YES),
    lesson/step-index-disclosures-open (step in full words,
    disclosure expand->collapse flip),
    matchsim/options-room (options room + option kind words).
    Train42 audited search results/coach ask/lesson steps/
    live-run defaults; the train61 CoachK13/Lesson8/
    MatchLab13/Search13 states were never audited.
  - state-open route-switch motion settle 16/16 route-cells
    (4 switches x 4 cells; was 0/16): coach share flipped
    ->search, search writing filled ->lesson, lesson
    disclosure open ->matchlab, matchlab ->coach.
  - render/judge family mapping sees capture-coach-state61
    as coachk, capture-search-state61 as search,
    capture-lesson-state61 as lesson and
    capture-matchlab-state61 as matchlab, now pinned;
    judge subset for the train61 families stays <100 files
    with every family >=4 frames
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("coachk", "search", "lesson", "matchlab")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train61FamiliesProofTest(unittest.TestCase):
    def test_talkback_train61_states_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train61StatesClickablesAreLabelled()",
                       "train61StatesClickablesAreLabelledAt320",
                       "train61StatesClickablesAreLabelledAtXl",
                       "train61StatesClickablesAreLabelledAt320De",
                       '"coach/disclosure-entries"',
                       '"search/route-line"',
                       '"lesson/step-index-disclosures-open"',
                       '"matchsim/options-room"',
                       '"coachk-disclosure-always"',
                       '"coachk-disclosure-sharing"',
                       '"coachk-disclosure-never"',
                       '"coachk-disclosure-warning"',
                       '"coachk-share-toggle"',
                       '"search-sequence"',
                       '"lesson-step-index"',
                       '"sim.options.room"',
                       '"sim.option.kind"',
                       "train61-states cell="):
            self.assertIn(marker, src)

    def test_state_open_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train61StateSwitch("411", true)',
                       'train61StateSwitch("320", false)',
                       'train61StateSwitch("XL", false)',
                       'train61StateSwitch("320-DE", false)',
                       "train61StateSwitchSettleFramesKeepDock",
                       "train61StateSwitchSettlesAt320",
                       "train61StateSwitchSettlesAtXl",
                       "train61StateSwitchSettlesAt320De",
                       '"capture-coach-state61"',
                       '"capture-search-state61"',
                       '"capture-lesson-state61"',
                       '"capture-matchlab-state61"',
                       '"coachk-share-toggle"',
                       '"search-field"',
                       '"lesson-step-index"',
                       "MOTION train61 state-switch settle cell="):
            self.assertIn(marker, src)

    def test_capture_state61_frames_map_to_family(self):
        self.assertEqual(family_of("capture-coach-state61.png"),
                         "coachk")
        self.assertEqual(family_of("capture-search-state61.png"),
                         "search")
        self.assertEqual(family_of("capture-lesson-state61.png"),
                         "lesson")
        self.assertEqual(family_of("capture-matchlab-state61.png"),
                         "matchlab")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-state-home.png"), "home")
        self.assertEqual(family_of("capture-state-create.png"),
                         "create")
        self.assertEqual(family_of("capture-state-board.png"),
                         "board")
        self.assertEqual(family_of("capture-state-profile.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-session.png"),
                         "create")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train61_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-coach-state61.png",
                  "capture-search-state61.png",
                  "capture-lesson-state61.png",
                  "capture-matchlab-state61.png",
                  "capture-state-home.png",
                  "capture-state-board.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-coach-state61.jpg",
                      "capture-search-state61.jpg",
                      "capture-lesson-state61.jpg",
                      "capture-matchlab-state61.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
