#!/usr/bin/env python3
"""Train46 secondary-routes proof pins (TalkBack + motion + mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack secondary-routes matrix 16/16 route-cells
    (4 routes x 411/320/XL/320-DE; was 0/16, primary surfaces
    and seeded states only): create/model, create/drillnew,
    profile/notebook, profile/players, each asserting it
    rendered (canonical page, no error card) before the audit
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16)
  - render/judge family mapping sees capture-route-model and
    capture-route-drillnew as create, capture-route-notebook
    and capture-route-players as profile (all family-less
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
FAMILIES = ("create", "profile")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train46RoutesProofTest(unittest.TestCase):
    def test_talkback_secondary_routes_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train46RoutesClickablesAreLabelled()",
                       "train46RoutesClickablesAreLabelledAt320",
                       "train46RoutesClickablesAreLabelledAtXl",
                       "train46RoutesClickablesAreLabelledAt320De",
                       '{"model", "create/model"}',
                       '{"drillnew", "create/drillnew"}',
                       '{"notebook", "profile/notebook"}',
                       '{"players", "profile/players"}',
                       "This page does not exist",
                       "train46-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train46RouteSwitch("411", true)',
                       'train46RouteSwitch("320", false)',
                       'train46RouteSwitch("XL", false)',
                       'train46RouteSwitch("320-DE", false)',
                       "train46RouteSwitchSettleFramesKeepDock",
                       "train46RouteSwitchSettlesAt320",
                       "train46RouteSwitchSettlesAtXl",
                       "train46RouteSwitchSettlesAt320De",
                       '{"create", "model"}',
                       '{"create", "drillnew"}',
                       '{"profile", "notebook"}',
                       '{"profile", "players"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train46 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-model.png"), "create")
        self.assertEqual(family_of("capture-route-drillnew.png"), "create")
        self.assertEqual(family_of("capture-route-notebook.png"), "profile")
        self.assertEqual(family_of("capture-route-players.png"), "profile")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-route-examples.png"), "learn")
        self.assertEqual(family_of("capture-route-decide.png"), "matchlab")
        self.assertEqual(family_of("capture-route-clipimport.png"),
                         "analyse")
        self.assertEqual(family_of("capture-dock-rest.png"), "home")

    def test_judge_subset_train46_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-model.png",
                  "capture-route-drillnew.png",
                  "capture-route-notebook.png",
                  "capture-route-players.png",
                  "capture-route-viva.png",
                  "capture-tab-create.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-model.jpg",
                      "capture-route-drillnew.jpg",
                      "capture-route-notebook.jpg",
                      "capture-route-players.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
