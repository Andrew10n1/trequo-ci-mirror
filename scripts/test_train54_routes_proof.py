#!/usr/bin/env python3
"""Train54 family-room routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack family-room matrix 16/16 route-cells (4 routes x
    411/320/XL/320-DE; was 0/16): home/issue,
    home/diagnostic, profile/idp, create/djugendplaner
    (parents per RouteRegistry), each asserting it rendered
    (canonical page, no error card) before the audit.
    Train54 Board/Profile/Create/Home primary surfaces were
    already 16/16, seeded states 24/24, board playback-pose
    and train52 rooms audited, so no duplicate cell is
    re-counted here; board has no further room (board
    canonicalises to boardpro).
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    home->issue, home->diagnostic, players->idp,
    djugend->djugendplaner (parents per RouteRegistry)
  - render/judge family mapping sees capture-route-issue and
    capture-route-diagnostic as home, capture-route-idp as
    profile and capture-route-djugendplaner as create
    (family-less / substring-only before); judge subset for
    the four train54 families (board/profile/create/home)
    stays <100 files with every family >=4 frames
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


class Train54RoutesProofTest(unittest.TestCase):
    def test_talkback_family_rooms_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train54RoutesClickablesAreLabelled()",
                       "train54RoutesClickablesAreLabelledAt320",
                       "train54RoutesClickablesAreLabelledAtXl",
                       "train54RoutesClickablesAreLabelledAt320De",
                       '{"issue", "home/issue"}',
                       '{"diagnostic", "home/diagnostic"}',
                       '{"idp", "profile/idp"}',
                       '{"djugendplaner", "create/djugendplaner"}',
                       "This page does not exist",
                       "train54-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train54RouteSwitch("411", true)',
                       'train54RouteSwitch("320", false)',
                       'train54RouteSwitch("XL", false)',
                       'train54RouteSwitch("320-DE", false)',
                       "train54RouteSwitchSettleFramesKeepDock",
                       "train54RouteSwitchSettlesAt320",
                       "train54RouteSwitchSettlesAtXl",
                       "train54RouteSwitchSettlesAt320De",
                       '{"home", "issue"}',
                       '{"home", "diagnostic"}',
                       '{"players", "idp"}',
                       '{"djugend", "djugendplaner"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train54 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-issue.png"), "home")
        self.assertEqual(family_of("capture-route-diagnostic.png"),
                         "home")
        self.assertEqual(family_of("capture-route-idp.png"), "profile")
        self.assertEqual(family_of("capture-route-djugendplaner.png"),
                         "create")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")
        self.assertEqual(family_of("capture-route-sessionplayer.png"),
                         "home")
        self.assertEqual(family_of("capture-route-sync.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-djugend.png"),
                         "create")
        self.assertEqual(family_of("capture-route-review.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-viva.png"),
                         "coachk")

    def test_judge_subset_train54_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-issue.png",
                  "capture-route-diagnostic.png",
                  "capture-route-idp.png",
                  "capture-route-djugendplaner.png",
                  "capture-route-boardpro.png",
                  "capture-route-sessionplayer.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-issue.jpg",
                      "capture-route-diagnostic.jpg",
                      "capture-route-idp.jpg",
                      "capture-route-djugendplaner.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
