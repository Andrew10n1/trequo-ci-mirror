#!/usr/bin/env python3
"""Train55 family-room routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack family-room matrix 16/16 route-cells (4 routes x
    411/320/XL/320-DE; was 0/16): study/trackingclip,
    matchlab/tagger, analysehome/matchvideo,
    matchvideo/videoembed (parents per RouteRegistry), each
    asserting it rendered (canonical page, no error card)
    before the audit. Train55 CoachK/Lesson/Search/MatchLab
    primary surfaces were already 16/16, seeded states
    24/24, coach/viva train45 and study rooms train53, so
    no duplicate cell is re-counted here.
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    study->trackingclip, matchlab->tagger,
    analysehome->matchvideo, matchvideo->videoembed
    (parents per RouteRegistry)
  - render/judge family mapping sees
    capture-route-trackingclip/-tagger as matchlab and
    capture-route-matchvideo/-videoembed as analyse
    (all family-less before); judge subset for the train55
    families (coachk/lesson/search/matchlab + analyse)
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
FAMILIES = ("coachk", "lesson", "search", "matchlab", "analyse")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train55RoutesProofTest(unittest.TestCase):
    def test_talkback_family_rooms_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train55RoutesClickablesAreLabelled()",
                       "train55RoutesClickablesAreLabelledAt320",
                       "train55RoutesClickablesAreLabelledAtXl",
                       "train55RoutesClickablesAreLabelledAt320De",
                       '{"trackingclip", "study/trackingclip"}',
                       '{"tagger", "matchlab/tagger"}',
                       '{"matchvideo", "analysehome/matchvideo"}',
                       '{"videoembed", "matchvideo/videoembed"}',
                       "This page does not exist",
                       "train55-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train55RouteSwitch("411", true)',
                       'train55RouteSwitch("320", false)',
                       'train55RouteSwitch("XL", false)',
                       'train55RouteSwitch("320-DE", false)',
                       "train55RouteSwitchSettleFramesKeepDock",
                       "train55RouteSwitchSettlesAt320",
                       "train55RouteSwitchSettlesAtXl",
                       "train55RouteSwitchSettlesAt320De",
                       '{"study", "trackingclip"}',
                       '{"matchlab", "tagger"}',
                       '{"analysehome", "matchvideo"}',
                       '{"matchvideo", "videoembed"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train55 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-trackingclip.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-tagger.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-matchvideo.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-videoembed.png"),
                         "analyse")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-issue.png"), "home")
        self.assertEqual(family_of("capture-route-idp.png"), "profile")
        self.assertEqual(family_of("capture-route-djugendplaner.png"),
                         "create")
        self.assertEqual(family_of("capture-route-review.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-viva.png"),
                         "coachk")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train55_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-trackingclip.png",
                  "capture-route-tagger.png",
                  "capture-route-matchvideo.png",
                  "capture-route-videoembed.png",
                  "capture-route-review.png",
                  "capture-route-viva.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-trackingclip.jpg",
                      "capture-route-tagger.jpg",
                      "capture-route-matchvideo.jpg",
                      "capture-route-videoembed.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
