#!/usr/bin/env python3
"""Train59 family proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack return-state matrix 16/16 state-cells (4 states
    x 411/320/XL/320-DE; was 0/16): home/disclosure-return,
    create/door-why-return, profile/folds-return,
    board/library-reopen (Dialog dismissed and reopened).
    Train58 audited these states opened; the leave-and-return
    rebuild render was never audited.
  - cross-family route-switch motion settle 16/16 route-cells
    (4 switches x 4 cells; was 0/16): board->home,
    profile->board (lands boardpro), home->create,
    create->profile -- all four families as parent and target,
    return leg included (tab-settle visited dock order only,
    train58 switched parent->room only)
  - render/judge family mapping sees capture-route-home as
    home, capture-route-board as board, capture-route-create
    as create and capture-route-profile as profile, now
    pinned; judge subset for the train59 families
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


class Train59FamiliesProofTest(unittest.TestCase):
    def test_talkback_return_states_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train59ReturnStatesClickablesAreLabelled()",
                       "train59ReturnStatesClickablesAreLabelledAt320",
                       "train59ReturnStatesClickablesAreLabelledAtXl",
                       "train59ReturnStatesClickablesAreLabelledAt320De",
                       '"home/disclosure-return"',
                       '"create/door-why-return"',
                       '"profile/folds-return"',
                       '"board/library-reopen"',
                       '"profile.licence-studios"',
                       '"profile.evidence-tail"',
                       '"create-problem-door-why"',
                       '"board-library"',
                       "train59-return cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train59RouteSwitch("411", true)',
                       'train59RouteSwitch("320", false)',
                       'train59RouteSwitch("XL", false)',
                       'train59RouteSwitch("320-DE", false)',
                       "train59RouteSwitchSettleFramesKeepDock",
                       "train59RouteSwitchSettlesAt320",
                       "train59RouteSwitchSettlesAtXl",
                       "train59RouteSwitchSettlesAt320De",
                       '{"board", "boardpro", "home", "home"}',
                       '{"profile", "profile", "board", "boardpro"}',
                       '{"home", "home", "create", "create"}',
                       '{"create", "create", "profile", "profile"}',
                       '"capture-route-" + pair[2]',
                       "MOTION train59 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-home.png"), "home")
        self.assertEqual(family_of("capture-route-board.png"), "board")
        self.assertEqual(family_of("capture-route-create.png"), "create")
        self.assertEqual(family_of("capture-route-profile.png"),
                         "profile")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-session.png"),
                         "create")
        self.assertEqual(family_of("capture-route-settings.png"),
                         "settings")
        self.assertEqual(family_of("capture-route-decision.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-growth.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-debrief.png"), "home")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train59_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-home.png",
                  "capture-route-board.png",
                  "capture-route-create.png",
                  "capture-route-profile.png",
                  "capture-route-session.png",
                  "capture-route-settings.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-home.jpg",
                      "capture-route-board.jpg",
                      "capture-route-create.jpg",
                      "capture-route-profile.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
