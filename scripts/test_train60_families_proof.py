#!/usr/bin/env python3
"""Train60 family proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack train60-state matrix 16/16 state-cells (4 states
    x 411/320/XL/320-DE; was 0/16): home/editors-note,
    create/closing-plaque, profile/plaque-drawers-open (all
    five drawers, licence fold opened first),
    board/indexed-rows (formation head + 1.1/1.2/3.1-3.4
    decorative numerals). Train58/59 audited disclosures
    opened/returned; the train60 Board13/Home14/Profile14/
    Create13 states were never audited.
  - state-open route-switch motion settle 16/16 route-cells
    (4 switches x 4 cells; was 0/16): home disclosure open
    ->create, create door-why open ->board (boardpro),
    board library dialog dismissed ->profile, profile
    plaque drawer open ->home. Prior switches left from
    default states only.
  - render/judge family mapping sees capture-state-home as
    home, capture-state-create as create, capture-state-
    board as board and capture-state-profile as profile,
    now pinned; judge subset for the train60 families
    (board/profile/create/home) stays <100 files with every
    family >=4 frames
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("board", "profile", "create", "home")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train60FamiliesProofTest(unittest.TestCase):
    def test_talkback_train60_states_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train60StatesClickablesAreLabelled()",
                       "train60StatesClickablesAreLabelledAt320",
                       "train60StatesClickablesAreLabelledAtXl",
                       "train60StatesClickablesAreLabelledAt320De",
                       '"home/editors-note"',
                       '"create/closing-plaque"',
                       '"profile/plaque-drawers-open"',
                       '"board/indexed-rows"',
                       '"home-editors-note"',
                       '"create-closing-plaque"',
                       '"profile.licence-studios-toggle"',
                       '"profile-plaque-drawer-door"',
                       '"dashboard-drawer-content"',
                       '"board-formation-head"',
                       '"board-plaque-index-"',
                       "train60-states cell="):
            self.assertIn(marker, src)

    def test_state_open_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train60StateSwitch("411", true)',
                       'train60StateSwitch("320", false)',
                       'train60StateSwitch("XL", false)',
                       'train60StateSwitch("320-DE", false)',
                       "train60StateSwitchSettleFramesKeepDock",
                       "train60StateSwitchSettlesAt320",
                       "train60StateSwitchSettlesAtXl",
                       "train60StateSwitchSettlesAt320De",
                       '"capture-state-home"',
                       '"capture-state-create"',
                       '"capture-state-board"',
                       '"capture-state-profile"',
                       '"create-problem-door-why"',
                       '"board-library"',
                       '"profile-plaque-drawer-door"',
                       "MOTION train60 state-switch settle cell="):
            self.assertIn(marker, src)

    def test_capture_state_frames_map_to_family(self):
        self.assertEqual(family_of("capture-state-home.png"), "home")
        self.assertEqual(family_of("capture-state-create.png"), "create")
        self.assertEqual(family_of("capture-state-board.png"), "board")
        self.assertEqual(family_of("capture-state-profile.png"),
                         "profile")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-home.png"), "home")
        self.assertEqual(family_of("capture-route-board.png"), "board")
        self.assertEqual(family_of("capture-route-create.png"), "create")
        self.assertEqual(family_of("capture-route-profile.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-session.png"),
                         "create")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train60_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-state-home.png",
                  "capture-state-create.png",
                  "capture-state-board.png",
                  "capture-state-profile.png",
                  "capture-route-home.png",
                  "capture-route-board.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-state-home.jpg",
                      "capture-state-create.jpg",
                      "capture-state-board.jpg",
                      "capture-state-profile.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
