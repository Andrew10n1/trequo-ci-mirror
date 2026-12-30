#!/usr/bin/env python3
"""Next-iteration states proof pins (home/create/board/profile).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack states matrix 20/20 state-cells (5 seeded/playback
    states x 411/320/XL/320-DE; was 0/20, default states only)
  - board phase-seek motion settle 4/4 cells (was 1/4, 411 only)
  - render/judge family mapping sees detail-state frames
    (cr-/session- = create, bd2-/bp- = board) in every cell,
    judge subset for home/create/board/profile stays <100 files
Pixels cannot assert labels and stills cannot assert pacing:
unlabelled stays Robolectric/traversal, pacing emulator/device.
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select  # noqa: E402
from render_assertions import cell_of  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FAMILIES = ("home", "create", "board", "profile")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class NextIterationStatesProofTest(unittest.TestCase):
    def test_talkback_states_matrix_20_of_20(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("nextIterationStatesClickablesAreLabelled",
                       "nextIterationStatesClickablesAreLabelledAt320",
                       "nextIterationStatesClickablesAreLabelledAtXl",
                       "nextIterationStatesClickablesAreLabelledAt320De",
                       'auditShown(a, "home/seeded")',
                       'auditShown(a, "create/seeded")',
                       'auditShown(a, "session/seeded")',
                       'auditShown(a, "profile/seeded")',
                       'auditShown(a, "board/playback-pose")',
                       "next-iteration-states cell="):
            self.assertIn(marker, src)

    def test_board_phase_seek_4_of_4_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('boardPhaseSeek("411", true)',
                       'boardPhaseSeek("320", false)',
                       'boardPhaseSeek("XL", false)',
                       'boardPhaseSeek("320-DE", false)',
                       "boardPhaseSeekSettlesAt320De"):
            self.assertIn(marker, src)

    def test_detail_state_frames_map_to_families_and_cells(self):
        self.assertEqual(family_of("cr-411.png"), "create")
        self.assertEqual(family_of("cr-320de-end.png"), "create")
        self.assertEqual(family_of("session-linked-13.png"), "create")
        self.assertEqual(family_of("bd2-xl-coachk.png"), "board")
        self.assertEqual(family_of("bp-new-play.png"), "board")
        self.assertEqual(cell_of("cr-320de-end.png"), "320-DE")
        self.assertEqual(cell_of("bd2-320.png"), "320")
        self.assertEqual(cell_of("cr-xl.png"), "XL")
        self.assertEqual(cell_of("bd2-411.png"), "411")

    def test_judge_subset_next_iteration_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += [f"cr-{cell}.png" for cell in
                  ("411", "320", "xl", "320de")]
        names += [f"bd2-{cell}.png" for cell in
                  ("411", "320", "xl", "320de")]
        names += ["session-art-10.png", "profile-empty-10.png",
                  "capture-board-phase-15.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))


if __name__ == "__main__":
    unittest.main()
