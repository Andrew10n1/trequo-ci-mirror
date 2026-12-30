#!/usr/bin/env python3
"""Train50 create-rooms routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack create-rooms matrix 16/16 route-cells (4 routes x
    411/320/XL/320-DE; was 0/16, primary surfaces, seeded
    states and train45/46/47/48/49 routes only):
    session/matchweek, session/livematchday,
    model/modelstudio, create/constraint, each asserting it
    rendered (canonical page, no error card) before the audit.
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    session->matchweek, session->livematchday,
    model->modelstudio, create->constraint (parents per
    RouteRegistry, all Create dock tab)
  - render/judge family mapping sees capture-route-matchweek,
    capture-route-livematchday, capture-route-modelstudio and
    capture-route-constraint as create (matchweek/livematchday/
    constraint family-less before); judge subset for the
    changed family stays <100 files
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("create",)


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train50RoutesProofTest(unittest.TestCase):
    def test_talkback_create_rooms_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train50RoutesClickablesAreLabelled()",
                       "train50RoutesClickablesAreLabelledAt320",
                       "train50RoutesClickablesAreLabelledAtXl",
                       "train50RoutesClickablesAreLabelledAt320De",
                       '{"matchweek", "session/matchweek"}',
                       '{"livematchday", "session/livematchday"}',
                       '{"modelstudio", "model/modelstudio"}',
                       '{"constraint", "create/constraint"}',
                       "This page does not exist",
                       "train50-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train50RouteSwitch("411", true)',
                       'train50RouteSwitch("320", false)',
                       'train50RouteSwitch("XL", false)',
                       'train50RouteSwitch("320-DE", false)',
                       "train50RouteSwitchSettleFramesKeepDock",
                       "train50RouteSwitchSettlesAt320",
                       "train50RouteSwitchSettlesAtXl",
                       "train50RouteSwitchSettlesAt320De",
                       '{"session", "matchweek"}',
                       '{"session", "livematchday"}',
                       '{"model", "modelstudio"}',
                       '{"create", "constraint"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train50 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        for frame in ("capture-route-matchweek.png",
                      "capture-route-livematchday.png",
                      "capture-route-modelstudio.png",
                      "capture-route-constraint.png"):
            self.assertEqual(family_of(frame), "create", frame)
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-feedback.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-portfolio.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-tacticalpath.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-halftime.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-model.png"), "create")
        self.assertEqual(family_of("capture-route-drillnew.png"),
                         "create")
        self.assertEqual(family_of("capture-route-players.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-dock-rest.png"), "home")

    def test_judge_subset_train50_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-matchweek.png",
                  "capture-route-livematchday.png",
                  "capture-route-modelstudio.png",
                  "capture-route-constraint.png",
                  "capture-route-model.png",
                  "capture-route-drillnew.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-matchweek.jpg",
                      "capture-route-livematchday.jpg",
                      "capture-route-modelstudio.jpg",
                      "capture-route-constraint.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
