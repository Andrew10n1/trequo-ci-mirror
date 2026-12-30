#!/usr/bin/env python3
"""Train57 alias-route proof pins (TalkBack+motion+mapping).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack alias-route matrix 12/12 route-cells (3 alias
    routes x 411/320/XL/320-DE; was 0/12): study/matchlab,
    decide/decision, feedback/growth (parents/canonicals per
    RouteRegistry; growth lands on page profile), each
    asserting it rendered (expected page, no error card)
    before the audit. Every canonical route was audited by
    train56; analyse->study and board->boardpro aliases were
    already audited and are not re-counted.
  - parent->alias/room->parent route-switch motion settle
    16/16 route-cells (4 switches x 4 cells; was 0/16):
    study->matchlab, decide->decision, feedback->growth,
    home->debrief (debrief was TalkBack-audited, never
    dock-settle audited; parents per RouteRegistry)
  - render/judge family mapping sees capture-route-decision
    as matchlab, capture-route-growth as profile and
    capture-route-debrief as home (all family-less before);
    capture-route-matchlab already mapped via its token;
    judge subset for the train57 families (matchlab/profile/
    home + board/create/analyse) stays <100 files with every
    family >=4 frames
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("matchlab", "profile", "home", "board", "create",
            "analyse")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train57AliasesProofTest(unittest.TestCase):
    def test_talkback_aliases_12_of_12(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train57AliasesClickablesAreLabelled()",
                       "train57AliasesClickablesAreLabelledAt320",
                       "train57AliasesClickablesAreLabelledAtXl",
                       "train57AliasesClickablesAreLabelledAt320De",
                       '{"matchlab", "matchlab", "study/matchlab"}',
                       '{"decision", "decision", "decide/decision"}',
                       '{"growth", "profile", "feedback/growth"}',
                       "This page does not exist",
                       "train57-aliases cell="):
            self.assertIn(marker, src)

    def test_route_switch_motion_16_of_16_route_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('train57RouteSwitch("411", true)',
                       'train57RouteSwitch("320", false)',
                       'train57RouteSwitch("XL", false)',
                       'train57RouteSwitch("320-DE", false)',
                       "train57RouteSwitchSettleFramesKeepDock",
                       "train57RouteSwitchSettlesAt320",
                       "train57RouteSwitchSettlesAtXl",
                       "train57RouteSwitchSettlesAt320De",
                       '{"study", "matchlab", "matchlab"}',
                       '{"decide", "decision", "decision"}',
                       '{"feedback", "growth", "profile"}',
                       '{"home", "debrief", "debrief"}',
                       '"capture-route-" + pair[1]',
                       "MOTION train57 route settle cell="):
            self.assertIn(marker, src)

    def test_capture_route_frames_map_to_family(self):
        self.assertEqual(family_of("capture-route-matchlab.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-decision.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-growth.png"),
                         "profile")
        self.assertEqual(family_of("capture-route-debrief.png"),
                         "home")
        # Prior mappings must not regress.
        self.assertEqual(family_of("capture-route-analysislearn.png"),
                         "analyse")
        self.assertEqual(family_of("capture-route-djugendlessons.png"),
                         "create")
        self.assertEqual(family_of("capture-route-trackingclip.png"),
                         "matchlab")
        self.assertEqual(family_of("capture-route-issue.png"), "home")
        self.assertEqual(family_of("capture-route-viva.png"), "coachk")
        self.assertEqual(family_of("capture-route-boardpro.png"),
                         "board")

    def test_judge_subset_train57_families_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += ["capture-route-matchlab.png",
                  "capture-route-decision.png",
                  "capture-route-growth.png",
                  "capture-route-debrief.png",
                  "capture-route-analysislearn.png",
                  "capture-route-djugendlessons.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for frame in ("capture-route-matchlab.jpg",
                      "capture-route-decision.jpg",
                      "capture-route-growth.jpg",
                      "capture-route-debrief.jpg"):
            self.assertIn(frame, picked)


if __name__ == "__main__":
    unittest.main()
