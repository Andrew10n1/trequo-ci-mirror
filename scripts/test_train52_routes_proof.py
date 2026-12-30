#!/usr/bin/env python3
"""Train52 family-room routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack family-room matrix 16/16 route-cells (4 routes x
    411/320/XL/320-DE; was 0/16, primary surfaces, seeded
    states and train45/46/47/48/49/50/51 routes only):
    home/sessionplayer, create/gamelab, create/djugend,
    profile/sync, each asserting it rendered (canonical page,
    no error card) before the audit. Board primary was already
    16/16 family-cells, so no board route is re-counted here.
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    home->sessionplayer, create->gamelab, create->djugend,
    profile->sync (parents per RouteRegistry)
  - render/judge family mapping sees capture-route-sessionplayer
    as home, capture-route-gamelab/-djugend as create and
    capture-route-sync as profile (family-less before), and
    capture-route-boardpro as board; judge subset for the four
    train52 families (board/profile/home/create) stays
    <100 files with every family >=4 frames
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("board", "profile", "home", "create")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train52RoutesProofTest(unittest.TestCase):
    def test_talkback_family_rooms_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train52RoutesClickablesAreLabelled()",
                       "train52RoutesClickablesAreLabelledAt320",
                       "train52RoutesClickablesAreLabelledAtXl",
                       "train52RoutesClickablesAreLabelledAt320De",
                       '{"sessionplayer", "home/sessionplayer"}',
                       '{"gamelab", "create/gamelab"}',
                       '{"djugend", "create/djugend"}',
                       '{"sync", "profile/sync"}',
                       "This page does not exist",
                       "train52-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train52RouteSwitch("411", true)',
                       'train52RouteSwitch("320", false)',
                       'train52RouteSwitch("XL", false)',
                       'train52RouteSwitch("320-DE", false)',
                       "train52RouteSwitchSettleFramesKeepDock",
                       "train52RouteSwitchSettlesAt320",
                       "train52RouteSwitchSettlesAtXl",
                       "train52RouteSwitchSettlesAt320De",
                       '{"home", "sessionplayer"}',
                       '{"create", "gamelab"}',
                       '{"create", "djugend"}',
                       '{"profile", "sync"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train52 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        for frame, fam in (("capture-route-sessionplayer.png", "home"),
                           ("capture-route-gamelab.png", "create"),
                           ("capture-route-djugend.png", "create"),
                           ("capture-route-sync.png", "profile"),
                           ("capture-route-boardpro.png", "board")):
            self.assertEqual(family_of(frame), fam, frame)
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-benchmark.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-matchweek.png"),
                         "create")
        self.assertEqual(family_of("capture-route-notebook.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-players.png"),
                         "profile")
        self.assertEqual(family_of("capture-dock-rest.png"), "home")
        self.assertEqual(family_of("bd2-board-411.png"), "board")

    def test_judge_subset_train52_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-sessionplayer.png",
                  "capture-route-gamelab.png",
                  "capture-route-djugend.png",
                  "capture-route-sync.png",
                  "capture-route-boardpro.png",
                  "capture-route-benchmark.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-sessionplayer.jpg",
                      "capture-route-gamelab.jpg",
                      "capture-route-djugend.jpg",
                      "capture-route-sync.jpg",
                      "capture-route-boardpro.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
