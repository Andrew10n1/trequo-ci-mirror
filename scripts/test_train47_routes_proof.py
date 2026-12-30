#!/usr/bin/env python3
"""Train47 trainer/pathway-routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack trainer/pathway-routes matrix 16/16 route-cells
    (4 routes x 411/320/XL/320-DE; was 0/16, primary surfaces,
    seeded states and train45/46 secondary routes only):
    learn/masterclasses, learn/licencepath, learn/proveit,
    analyse/halftime, each asserting it rendered (canonical
    page, no error card) before the audit
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    learn->masterclasses, learn->licencepath, decide->proveit,
    study->halftime (parents per RouteRegistry)
  - render/judge family mapping sees capture-route-masterclasses,
    capture-route-licencepath and capture-route-proveit as learn,
    capture-route-halftime as analyse (all family-less before);
    judge subset for the changed families stays <100 files
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("learn", "analyse")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train47RoutesProofTest(unittest.TestCase):
    def test_talkback_trainer_pathway_routes_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train47RoutesClickablesAreLabelled()",
                       "train47RoutesClickablesAreLabelledAt320",
                       "train47RoutesClickablesAreLabelledAtXl",
                       "train47RoutesClickablesAreLabelledAt320De",
                       '{"masterclasses", "learn/masterclasses"}',
                       '{"licencepath", "learn/licencepath"}',
                       '{"proveit", "learn/proveit"}',
                       '{"halftime", "analyse/halftime"}',
                       "This page does not exist",
                       "train47-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train47RouteSwitch("411", true)',
                       'train47RouteSwitch("320", false)',
                       'train47RouteSwitch("XL", false)',
                       'train47RouteSwitch("320-DE", false)',
                       "train47RouteSwitchSettleFramesKeepDock",
                       "train47RouteSwitchSettlesAt320",
                       "train47RouteSwitchSettlesAtXl",
                       "train47RouteSwitchSettlesAt320De",
                       '{"learn", "masterclasses"}',
                       '{"learn", "licencepath"}',
                       '{"decide", "proveit"}',
                       '{"study", "halftime"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train47 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-masterclasses.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-licencepath.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-proveit.png"), "learn")
        self.assertEqual(family_of("capture-route-halftime.png"),
                         "analyse")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-model.png"), "create")
        self.assertEqual(family_of("capture-route-players.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-route-examples.png"), "learn")
        self.assertEqual(family_of("capture-route-clipimport.png"),
                         "analyse")
        self.assertEqual(family_of("capture-dock-rest.png"), "home")

    def test_judge_subset_train47_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-masterclasses.png",
                  "capture-route-licencepath.png",
                  "capture-route-proveit.png",
                  "capture-route-halftime.png",
                  "capture-route-examples.png",
                  "capture-route-clipimport.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-masterclasses.jpg",
                      "capture-route-licencepath.jpg",
                      "capture-route-proveit.jpg",
                      "capture-route-halftime.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
