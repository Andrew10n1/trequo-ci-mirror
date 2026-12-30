#!/usr/bin/env python3
"""Train49 feedback/feed/team-talk-routes proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack feedback/feed/team-talk-routes matrix 16/16
    route-cells (4 routes x 411/320/XL/320-DE; was 0/16,
    primary surfaces, seeded states and train45/46/47/48
    routes only): learn/feedback, learn/feed,
    learn/teamtalk, feedback/portfolio, each asserting it
    rendered (canonical page, no error card) before the audit.
  - parent->secondary->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    learn->feedback, learn->feed, learn->teamtalk,
    feedback->portfolio (parents per RouteRegistry)
  - render/judge family mapping sees capture-route-feedback,
    capture-route-feed, capture-route-teamtalk and
    capture-route-portfolio as learn (all family-less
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


class Train49RoutesProofTest(unittest.TestCase):
    def test_talkback_feedback_routes_16_of_16(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train49RoutesClickablesAreLabelled()",
                       "train49RoutesClickablesAreLabelledAt320",
                       "train49RoutesClickablesAreLabelledAtXl",
                       "train49RoutesClickablesAreLabelledAt320De",
                       '{"feedback", "learn/feedback"}',
                       '{"feed", "learn/feed"}',
                       '{"teamtalk", "learn/teamtalk"}',
                       '{"portfolio", "feedback/portfolio"}',
                       "This page does not exist",
                       "train49-routes cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train49RouteSwitch("411", true)',
                       'train49RouteSwitch("320", false)',
                       'train49RouteSwitch("XL", false)',
                       'train49RouteSwitch("320-DE", false)',
                       "train49RouteSwitchSettleFramesKeepDock",
                       "train49RouteSwitchSettlesAt320",
                       "train49RouteSwitchSettlesAtXl",
                       "train49RouteSwitchSettlesAt320De",
                       '{"learn", "feedback"}',
                       '{"learn", "feed"}',
                       '{"learn", "teamtalk"}',
                       '{"feedback", "portfolio"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train49 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        for frame in ("capture-route-feedback.png",
                      "capture-route-feed.png",
                      "capture-route-teamtalk.png",
                      "capture-route-portfolio.png"):
            self.assertEqual(family_of(frame), "learn", frame)
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-tacticalpath.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-substitution.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-masterclasses.png"),
                         "learn")
        self.assertEqual(family_of("capture-route-halftime.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-model.png"), "create")
        self.assertEqual(family_of("capture-route-players.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-dock-rest.png"), "home")

    def test_judge_subset_train49_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-feedback.png",
                  "capture-route-feed.png",
                  "capture-route-teamtalk.png",
                  "capture-route-portfolio.png",
                  "capture-route-tacticalpath.png",
                  "capture-route-substitution.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-feedback.jpg",
                      "capture-route-feed.jpg",
                      "capture-route-teamtalk.jpg",
                      "capture-route-portfolio.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
