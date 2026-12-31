#!/usr/bin/env python3
"""Train70 family proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack train70-state matrix 16/16 state-cells (4 states
    x 411/320/XL/320-DE; was 0/16): board/transport-boundary
    (Previous/Next/Restart muted + spoken reason EN+DE at
    first/last phase), create/catalogue-gallery (9 paintings
    decorative, 6 rows spoken), home/room-headings (every
    room head a TalkBack heading), profile/first-room-plates
    (kicker/exhibit/skills/honesty words, artwork decorative,
    next step spoken). Train62 audited Board14/Create14/
    Home15/Profile15 states; train70 Board18/Create18/
    Home19/Profile19 states were family-test 411 EN only.
  - state-open route-switch motion settle 16/16 route-cells
    (4 switches x 4 cells; was 0/16).
  - capture-*-state70 frames map to their families;
    judge subset for the train70 families stays <100 files
    with every family >=4 frames.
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


class Train70FamiliesProofTest(unittest.TestCase):
    def test_talkback_train70_states_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train70StatesClickablesAreLabelled()",
                       "train70StatesClickablesAreLabelledAt320",
                       "train70StatesClickablesAreLabelledAtXl",
                       "train70StatesClickablesAreLabelledAt320De",
                       '"board/transport-boundary"',
                       '"create/catalogue-gallery"',
                       '"home/room-headings"',
                       '"profile/first-room-plates"',
                       '"create-catalogue-"',
                       '"create-plaque-"',
                       '"home-room-head"',
                       '"profile-kicker"',
                       '"profile-exhibit-plate"',
                       '"profile-skills-plate"',
                       '"profile-honesty-line"',
                       '"profile-artwork"',
                       '"profile-next-step"',
                       "isAccessibilityHeading",
                       "train70-states cell="):
            self.assertIn(marker, src)

    def test_state_open_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train70StateSwitch("411", true)',
                       'train70StateSwitch("320", false)',
                       'train70StateSwitch("XL", false)',
                       'train70StateSwitch("320-DE", false)',
                       "train70StateSwitchSettleFramesKeepDock",
                       "train70StateSwitchSettlesAt320",
                       "train70StateSwitchSettlesAtXl",
                       "train70StateSwitchSettlesAt320De",
                       '"capture-home-state70"',
                       '"capture-create-state70"',
                       '"capture-board-state70"',
                       '"capture-profile-state70"',
                       '"home-room-head"',
                       '"create-catalogue-session"',
                       '"board-plaque-index-1.2"',
                       '"profile-exhibit-plate"',
                       "MOTION train70 state-switch settle cell="):
            self.assertIn(marker, src)

    def test_capture_state70_frames_map_to_family(self):
        for fam in FAMILIES:
            self.assertEqual(
                family_of(f"capture-{fam}-state70.png"), fam)
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-home-state62.png"),
                         "home")
        self.assertEqual(family_of("capture-board-state62.png"),
                         "board")
        self.assertEqual(family_of("capture-state-home.png"), "home")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train70_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += [f"capture-{fam}-state70.png" for fam in FAMILIES]
        names += ["capture-home-state62.png",
                  "capture-state-board.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks
                   if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for fam in FAMILIES:
            self.assertIn(f"capture-{fam}-state70.jpg", picked)


if __name__ == "__main__":
    unittest.main()
