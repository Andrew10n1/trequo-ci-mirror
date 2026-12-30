#!/usr/bin/env python3
"""Train48 pathway/trainer-routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack pathway/trainer-routes matrix 16/16 route-cells
    (4 routes x 411/320/XL/320-DE; was 0/16, primary surfaces,
    seeded states and train45/46/47 routes only):
    learn/tacticalpath, learn/artefacts, learn/glossary,
    learn/substitution, each asserting it rendered (canonical
    page, no error card) before the audit. This completes the
    premium-pathway rooms (licencepath train47) in the matrix.
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    learn->tacticalpath, learn->artefacts, learn->glossary,
    learn->substitution (parents per RouteRegistry)
  - render/judge family mapping sees capture-route-tacticalpath,
    capture-route-artefacts, capture-route-glossary and
    capture-route-substitution as learn (all family-less
    before); judge subset for the changed family stays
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
FAMILIES = ("learn",)


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train48RoutesProofTest(unittest.TestCase):
    def test_talkback_pathway_trainer_routes_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train48RoutesClickablesAreLabelled()",
                       "train48RoutesClickablesAreLabelledAt320",
                       "train48RoutesClickablesAreLabelledAtXl",
                       "train48RoutesClickablesAreLabelledAt320De",
                       '{"tacticalpath", "learn/tacticalpath"}',
                       '{"artefacts", "learn/artefacts"}',
                       '{"glossary", "learn/glossary"}',
                       '{"substitution", "learn/substitution"}',
                       "This page does not exist",
                       "train48-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train48RouteSwitch("411", true)',
                       'train48RouteSwitch("320", false)',
                       'train48RouteSwitch("XL", false)',
                       'train48RouteSwitch("320-DE", false)',
                       "train48RouteSwitchSettleFramesKeepDock",
                       "train48RouteSwitchSettlesAt320",
                       "train48RouteSwitchSettlesAtXl",
                       "train48RouteSwitchSettlesAt320De",
                       '{"learn", "tacticalpath"}',
                       '{"learn", "artefacts"}',
                       '{"learn", "glossary"}',
                       '{"learn", "substitution"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train48 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        for frame in ("capture-route-tacticalpath.png",
                      "capture-route-artefacts.png",
                      "capture-route-glossary.png",
                      "capture-route-substitution.png"):
            self.assertEqual(family_of(frame), "learn", frame)
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-masterclasses.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-licencepath.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-halftime.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-model.png"), "create")
        self.assertEqual(family_of("capture-route-players.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-dock-rest.png"), "home")

    def test_judge_subset_train48_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-tacticalpath.png",
                  "capture-route-artefacts.png",
                  "capture-route-glossary.png",
                  "capture-route-substitution.png",
                  "capture-route-masterclasses.png",
                  "capture-route-licencepath.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-tacticalpath.jpg",
                      "capture-route-artefacts.jpg",
                      "capture-route-glossary.jpg",
                      "capture-route-substitution.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
