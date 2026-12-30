#!/usr/bin/env python3
"""Train45 secondary-routes proof pins (TalkBack + motion + mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack secondary-routes matrix 16/16 route-cells
    (4 routes x 411/320/XL/320-DE; was 0/16, primary surfaces
    only): coach/viva, learn/examples, matchlab/decide,
    analyse/clipimport, each asserting it rendered (canonical
    page, no error card) before the audit
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16,
    tab-switch covered only the seven dock pages)
  - render/judge family mapping sees capture-route-viva as
    coachk, capture-route-examples as learn,
    capture-route-decide as matchlab and
    capture-route-clipimport as analyse (all family-less
    before); judge subset for the changed families stays
    <100 files
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("coachk", "learn", "matchlab", "analyse")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train45RoutesProofTest(unittest.TestCase):
    def test_talkback_secondary_routes_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train45RoutesClickablesAreLabelled()",
                       "train45RoutesClickablesAreLabelledAt320",
                       "train45RoutesClickablesAreLabelledAtXl",
                       "train45RoutesClickablesAreLabelledAt320De",
                       '{"viva", "coach/viva"}',
                       '{"examples", "learn/examples"}',
                       '{"decide", "matchlab/decide"}',
                       '{"clipimport", "analyse/clipimport"}',
                       "This page does not exist",
                       "train45-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('secondaryRouteSwitch("411", true)',
                       'secondaryRouteSwitch("320", false)',
                       'secondaryRouteSwitch("XL", false)',
                       'secondaryRouteSwitch("320-DE", false)',
                       "secondaryRouteSwitchSettleFramesKeepDock",
                       "secondaryRouteSwitchSettlesAt320",
                       "secondaryRouteSwitchSettlesAtXl",
                       "secondaryRouteSwitchSettlesAt320De",
                       '{"coach", "viva"}',
                       '{"learn", "examples"}',
                       '{"home", "decide"}',
                       '{"analysehome", "clipimport"}',
                       '"capture-route-" + pair[1]',
                       "MOTION route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-route-examples.png"), "learn")
        self.assertEqual(family_of("capture-route-decide.png"), "matchlab")
        self.assertEqual(family_of("capture-route-clipimport.png"),
                         "analyse")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-tab-coach.png"), "coachk")
        self.assertEqual(family_of("capture-tab-analysehome.png"),
                         "analyse")
        self.assertEqual(family_of("capture-dock-rest.png"), "home")

    def test_judge_subset_train45_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-viva.png",
                  "capture-route-examples.png",
                  "capture-route-decide.png",
                  "capture-route-clipimport.png",
                  "capture-tab-coach.png",
                  "capture-coachk-reveal-full.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-viva.jpg",
                      "capture-route-examples.jpg",
                      "capture-route-decide.jpg",
                      "capture-route-clipimport.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
