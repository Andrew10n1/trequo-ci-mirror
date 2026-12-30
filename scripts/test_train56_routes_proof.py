#!/usr/bin/env python3
"""Train56 remaining-room routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack remaining-room matrix 16/16 route-cells (4 routes x
    411/320/XL/320-DE; was 0/16): analysehome/analysisguide,
    analysisguide/analysislearn, djugend/djugenddrills,
    djugend/djugendlessons (parents per RouteRegistry), each
    asserting it rendered (canonical page, no error card)
    before the audit. Named remaining in train55 proof; debrief
    was already audited (411 EN/DE + train43 narrow/XL/320-DE)
    so no duplicate cell is re-counted here.
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    analysehome->analysisguide, analysisguide->analysislearn,
    djugend->djugenddrills, djugend->djugendlessons
    (parents per RouteRegistry)
  - render/judge family mapping sees
    capture-route-analysisguide/-analysislearn as analyse
    (analysislearn mapped to learn before) and
    capture-route-djugenddrills/-djugendlessons as create
    (djugendlessons mapped to lesson before); judge subset for
    the train56 families (board/profile/create/home + analyse)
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
FAMILIES = ("board", "profile", "create", "home", "analyse")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train56RoutesProofTest(unittest.TestCase):
    def test_talkback_remaining_rooms_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train56RoutesClickablesAreLabelled()",
                       "train56RoutesClickablesAreLabelledAt320",
                       "train56RoutesClickablesAreLabelledAtXl",
                       "train56RoutesClickablesAreLabelledAt320De",
                       '{"analysisguide", "analysehome/analysisguide"}',
                       '{"analysislearn", "analysisguide/analysislearn"}',
                       '{"djugenddrills", "djugend/djugenddrills"}',
                       '{"djugendlessons", "djugend/djugendlessons"}',
                       "This page does not exist",
                       "train56-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train56RouteSwitch("411", true)',
                       'train56RouteSwitch("320", false)',
                       'train56RouteSwitch("XL", false)',
                       'train56RouteSwitch("320-DE", false)',
                       "train56RouteSwitchSettleFramesKeepDock",
                       "train56RouteSwitchSettlesAt320",
                       "train56RouteSwitchSettlesAtXl",
                       "train56RouteSwitchSettlesAt320De",
                       '{"analysehome", "analysisguide"}',
                       '{"analysisguide", "analysislearn"}',
                       '{"djugend", "djugenddrills"}',
                       '{"djugend", "djugendlessons"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train56 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-analysisguide.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-analysislearn.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-djugenddrills.png"),
                         "create")
        self.assertEqual(family_of("capture-route-djugendlessons.png"),
                         "create")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-trackingclip.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-matchvideo.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-djugendplaner.png"),
                         "create")
        self.assertEqual(family_of("capture-route-issue.png"), "home")
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train56_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-analysisguide.png",
                  "capture-route-analysislearn.png",
                  "capture-route-djugenddrills.png",
                  "capture-route-djugendlessons.png",
                  "capture-route-djugendplaner.png",
                  "capture-route-matchvideo.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-analysisguide.jpg",
                      "capture-route-analysislearn.jpg",
                      "capture-route-djugenddrills.jpg",
                      "capture-route-djugendlessons.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
