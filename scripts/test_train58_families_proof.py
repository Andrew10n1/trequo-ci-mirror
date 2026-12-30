#!/usr/bin/env python3
"""Train58 family proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack expanded-state matrix 16/16 state-cells (4 states
    x 411/320/XL/320-DE; was 0/16): home/disclosures-open,
    create/door-why-open, profile/folds-open (both fold
    groups), board/library-open (Dialog outside decor view).
    auditShown skips GONE subtrees, so these states were
    audited only closed/never; each is opened by its real
    door and asserted open before the audit.
  - parent->room->parent route-switch motion settle 16/16
    route-cells (4 switches x 4 cells; was 0/16):
    create->session, profile->settings, create->board
    (lands boardpro), home->profile (parents per
    RouteRegistry; session was a switch parent, never a
    target; settings was train57 named residue)
  - render/judge family mapping sees capture-route-session
    as create (family-less before); capture-route-settings
    as settings, capture-route-board as board and
    capture-route-profile as profile, now pinned; judge
    subset for the train58 families (board/profile/create/
    home + settings/matchlab) stays <100 files with every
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
FAMILIES = ("board", "profile", "create", "home", "settings",
            "matchlab")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train58FamiliesProofTest(unittest.TestCase):
    def test_talkback_expanded_states_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train58ExpandedStatesClickablesAreLabelled()",
                       "train58ExpandedStatesClickablesAreLabelledAt320",
                       "train58ExpandedStatesClickablesAreLabelledAtXl",
                       "train58ExpandedStatesClickablesAreLabelledAt320De",
                       '"home/disclosures-open"',
                       '"create/door-why-open"',
                       '"profile/folds-open"',
                       '"board/library-open"',
                       '"profile.licence-studios"',
                       '"profile.evidence-tail"',
                       '"create-problem-door-why"',
                       '"board-library"',
                       "train58-expanded cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train58RouteSwitch("411", true)',
                       'train58RouteSwitch("320", false)',
                       'train58RouteSwitch("XL", false)',
                       'train58RouteSwitch("320-DE", false)',
                       "train58RouteSwitchSettleFramesKeepDock",
                       "train58RouteSwitchSettlesAt320",
                       "train58RouteSwitchSettlesAtXl",
                       "train58RouteSwitchSettlesAt320De",
                       '{"create", "session", "session"}',
                       '{"profile", "settings", "settings"}',
                       '{"create", "board", "boardpro"}',
                       '{"home", "profile", "profile"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train58 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-session.png"),
                         "create")
        self.assertEqual(family_of("capture-route-settings.png"),
                         "settings")
        self.assertEqual(family_of("capture-route-board.png"),
                         "board")
        self.assertEqual(family_of("capture-route-profile.png"),
                         "profile")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-decision.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-growth.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-debrief.png"),
                         "home")
        self.assertEqual(family_of("capture-route-djugendlessons.png"),
                         "create")
        self.assertEqual(family_of("capture-route-issue.png"), "home")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train58_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-session.png",
                  "capture-route-settings.png",
                  "capture-route-board.png",
                  "capture-route-profile.png",
                  "capture-route-decision.png",
                  "capture-route-growth.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-session.jpg",
                      "capture-route-settings.jpg",
                      "capture-route-board.jpg",
                      "capture-route-profile.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
