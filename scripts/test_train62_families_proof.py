#!/usr/bin/env python3
"""Train62 family proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack train62-state matrix 16/16 state-cells (4 states
    x 411/320/XL/320-DE; was 0/16): board/transport-words
    (1.1-1.5 decorative numerals, Back/Library words, moment
    row doorway), create/three-rooms (itinerary head spoken,
    unnumbered room heads), home/issue-room08 (plaque door,
    control cells spoken, primary spoken),
    profile/plaque-disclosures-open (doors spoken, closed by
    default, state word flips). Train60 audited Board13/
    Home14/Profile14/Create13 states; the train62 Board14/
    Create14/Home15/Profile15 states were never audited.
  - state-open route-switch motion settle 16/16 route-cells
    (4 switches x 4 cells; was 0/16): home issue entered
    ->create, create rooms ->board, board transport
    ->profile, profile disclosure open ->home.
  - render/judge family mapping sees capture-home-state62
    as home, capture-create-state62 as create,
    capture-board-state62 as board and
    capture-profile-state62 as profile, now pinned;
    judge subset for the train62 families stays <100 files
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
FAMILIES = ("board", "create", "home", "profile")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train62FamiliesProofTest(unittest.TestCase):
    def test_talkback_train62_states_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train62StatesClickablesAreLabelled()",
                       "train62StatesClickablesAreLabelledAt320",
                       "train62StatesClickablesAreLabelledAtXl",
                       "train62StatesClickablesAreLabelledAt320De",
                       '"board/transport-words"',
                       '"create/three-rooms"',
                       '"home/issue-room08"',
                       '"profile/plaque-disclosures-open"',
                       '"board-back"',
                       '"board-library"',
                       '"board-moment-edit"',
                       '"create-room-plan"',
                       '"create-room-reference-week"',
                       '"home-daily-issue-door"',
                       '"home-control-cell"',
                       '"profile-plaque-disclosure-door"',
                       '"profile-plaque-disclosure"',
                       "train62-states cell="):
            self.assertIn(marker, src)

    def test_state_open_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train62StateSwitch("411", true)',
                       'train62StateSwitch("320", false)',
                       'train62StateSwitch("XL", false)',
                       'train62StateSwitch("320-DE", false)',
                       "train62StateSwitchSettleFramesKeepDock",
                       "train62StateSwitchSettlesAt320",
                       "train62StateSwitchSettlesAtXl",
                       "train62StateSwitchSettlesAt320De",
                       '"capture-home-state62"',
                       '"capture-create-state62"',
                       '"capture-board-state62"',
                       '"capture-profile-state62"',
                       '"home-daily-issue-door"',
                       '"create-room-plan"',
                       '"board-plaque-index-1.2"',
                       '"profile-plaque-disclosure-door"',
                       "MOTION train62 state-switch settle cell="):
            self.assertIn(marker, src)

    def test_capture_state62_frames_map_to_family(self):
        self.assertEqual(family_of("capture-home-state62.png"),
                         "home")
        self.assertEqual(family_of("capture-create-state62.png"),
                         "create")
        self.assertEqual(family_of("capture-board-state62.png"),
                         "board")
        self.assertEqual(family_of("capture-profile-state62.png"),
                         "profile")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-coach-state61.png"),
                         "coachk")
        self.assertEqual(family_of("capture-search-state61.png"),
                         "search")
        self.assertEqual(family_of("capture-lesson-state61.png"),
                         "lesson")
        self.assertEqual(family_of("capture-matchlab-state61.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-state-home.png"), "home")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train62_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-home-state62.png",
                  "capture-create-state62.png",
                  "capture-board-state62.png",
                  "capture-profile-state62.png",
                  "capture-coach-state61.png",
                  "capture-state-board.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-home-state62.jpg",
                      "capture-create-state62.jpg",
                      "capture-board-state62.jpg",
                      "capture-profile-state62.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
