#!/usr/bin/env python3
"""Train53 family-room routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack family-room matrix 16/16 route-cells (4 routes x
    411/320/XL/320-DE; was 0/16): study/review,
    study/studymatch, study/guidedmatch, study/studylog
    (study-parent MatchLab rooms per RouteRegistry), each
    asserting it rendered (canonical page, no error card)
    before the audit. Train53 Lesson/CoachK/MatchLab/Search
    primary surfaces + seeded states were already 16/16 /
    24/24 (train41/42) and coach/viva train45, so no
    duplicate cell is re-counted here.
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    study->review, study->studymatch, study->guidedmatch,
    study->studylog (parents per RouteRegistry)
  - render/judge family mapping sees capture-route-review,
    capture-route-studymatch, capture-route-guidedmatch and
    capture-route-studylog as matchlab (family-less before);
    judge subset for the four train53 families
    (lesson/coachk/matchlab/search) stays <100 files with
    every family >=4 frames
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("lesson", "coachk", "matchlab", "search")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train53RoutesProofTest(unittest.TestCase):
    def test_talkback_family_rooms_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train53RoutesClickablesAreLabelled()",
                       "train53RoutesClickablesAreLabelledAt320",
                       "train53RoutesClickablesAreLabelledAtXl",
                       "train53RoutesClickablesAreLabelledAt320De",
                       '{"review", "study/review"}',
                       '{"studymatch", "study/studymatch"}',
                       '{"guidedmatch", "study/guidedmatch"}',
                       '{"studylog", "study/studylog"}',
                       "This page does not exist",
                       "train53-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train53RouteSwitch("411", true)',
                       'train53RouteSwitch("320", false)',
                       'train53RouteSwitch("XL", false)',
                       'train53RouteSwitch("320-DE", false)',
                       "train53RouteSwitchSettleFramesKeepDock",
                       "train53RouteSwitchSettlesAt320",
                       "train53RouteSwitchSettlesAtXl",
                       "train53RouteSwitchSettlesAt320De",
                       '{"study", "review"}',
                       '{"study", "studymatch"}',
                       '{"study", "guidedmatch"}',
                       '{"study", "studylog"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train53 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        for frame in ("capture-route-review.png",
                      "capture-route-studymatch.png",
                      "capture-route-guidedmatch.png",
                      "capture-route-studylog.png"):
            self.assertEqual(family_of(frame), "matchlab", frame)
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-decide.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-viva.png"),
                         "coachk")
        self.assertEqual(family_of("capture-route-sessionplayer.png"),
                         "home")
        self.assertEqual(family_of("capture-route-sync.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-benchmark.png"),
                         "analyse")
        self.assertEqual(family_of("sm-search-411.png"), "search")
        self.assertEqual(family_of("rd-411-lesson.png"), "lesson")

    def test_judge_subset_train53_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-review.png",
                  "capture-route-studymatch.png",
                  "capture-route-guidedmatch.png",
                  "capture-route-studylog.png",
                  "capture-route-decide.png",
                  "capture-route-viva.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-review.jpg",
                      "capture-route-studymatch.jpg",
                      "capture-route-guidedmatch.jpg",
                      "capture-route-studylog.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
