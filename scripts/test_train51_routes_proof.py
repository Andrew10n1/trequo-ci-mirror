#!/usr/bin/env python3
"""Train51 analyse-depth routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack analyse-depth matrix 16/16 route-cells (4 routes x
    411/320/XL/320-DE; was 0/16, primary surfaces, seeded
    states and train45/46/47/48/49/50 routes only):
    analysehome/benchmark, analysehome/engines,
    analysehome/datadepth, analysehome/vaepvalidation, each
    asserting it rendered (canonical page, no error card)
    before the audit.
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    analysehome->benchmark, analysehome->engines,
    analysehome->datadepth, analysehome->vaepvalidation
    (parents per RouteRegistry, all Analyse dock tab)
  - render/judge family mapping sees capture-route-benchmark,
    capture-route-engines, capture-route-datadepth and
    capture-route-vaepvalidation as analyse (family-less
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
FAMILIES = ("analyse",)


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train51RoutesProofTest(unittest.TestCase):
    def test_talkback_analyse_depth_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train51RoutesClickablesAreLabelled()",
                       "train51RoutesClickablesAreLabelledAt320",
                       "train51RoutesClickablesAreLabelledAtXl",
                       "train51RoutesClickablesAreLabelledAt320De",
                       '{"benchmark", "analysehome/benchmark"}',
                       '{"engines", "analysehome/engines"}',
                       '{"datadepth", "analysehome/datadepth"}',
                       '{"vaepvalidation", "analysehome/vaepvalidation"}',
                       "This page does not exist",
                       "train51-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train51RouteSwitch("411", true)',
                       'train51RouteSwitch("320", false)',
                       'train51RouteSwitch("XL", false)',
                       'train51RouteSwitch("320-DE", false)',
                       "train51RouteSwitchSettleFramesKeepDock",
                       "train51RouteSwitchSettlesAt320",
                       "train51RouteSwitchSettlesAtXl",
                       "train51RouteSwitchSettlesAt320De",
                       '{"analysehome", "benchmark"}',
                       '{"analysehome", "engines"}',
                       '{"analysehome", "datadepth"}',
                       '{"analysehome", "vaepvalidation"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train51 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        for frame in ("capture-route-benchmark.png",
                      "capture-route-engines.png",
                      "capture-route-datadepth.png",
                      "capture-route-vaepvalidation.png"):
            self.assertEqual(family_of(frame), "analyse", frame)
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-matchweek.png"),
                         "create")
        self.assertEqual(family_of("capture-route-constraint.png"),
                         "create")
        self.assertEqual(family_of("capture-route-feedback.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-halftime.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-clipimport.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-players.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-dock-rest.png"), "home")

    def test_judge_subset_train51_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-benchmark.png",
                  "capture-route-engines.png",
                  "capture-route-datadepth.png",
                  "capture-route-vaepvalidation.png",
                  "capture-route-halftime.png",
                  "capture-route-clipimport.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-benchmark.jpg",
                      "capture-route-engines.jpg",
                      "capture-route-datadepth.jpg",
                      "capture-route-vaepvalidation.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
