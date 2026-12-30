#!/usr/bin/env python3
"""Train43 families proof pins (analyse/settings + dock shrink).

Denominators pinned so coverage cannot silently shrink:
  - TalkBack analyse/settings matrix 44/44 surface-cells
    (11 surfaces x 411/320/XL/320-DE; was 11/44, 411 only),
    closing the cell matrix for all eleven judged families
  - dock rest/shrunk/restored motion settle 4/4 cells
    (was 1/4, 411 only, the last 411-only motion sequence)
  - render/judge family mapping sees capture-dock-* frames as
    home (shot on home) plus an-*/set-* as analyse/settings in
    every cell; judge subset for the changed families stays
    <100 files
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
FAMILIES = ("home", "analyse", "settings")


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


class Train43FamiliesProofTest(unittest.TestCase):
    def test_talkback_analyse_settings_matrix_44_of_44(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "CoachSearchMatchLabTalkBackTest.java")
        for marker in ("train43FamiliesClickablesAreLabelledAt320",
                       "train43FamiliesClickablesAreLabelledAtXl",
                       "train43FamiliesClickablesAreLabelledAt320De",
                       'audit(a, "analyse", "study")',
                       'audit(a, "analysehome", "analysehome")',
                       'audit(a, "debrief", "debrief")',
                       "for (String section : SETTINGS_SECTIONS)",
                       "train43-matrix cell="):
            self.assertIn(marker, src)
        # Hub + all seven sections ride every cell (8 surfaces).
        for section in ('""', '"appearance"', '"language"',
                        '"notifications"', '"learning"', '"coach"',
                        '"data"', '"about"'):
            self.assertIn(section, src)

    def test_dock_shrink_motion_4_of_4_cells(self):
        src = read("android/app/src/test/java/com/pitchcraft/coach/"
                   "DockMotionShotsTest.java")
        for marker in ('dockShrink("411", true)',
                       'dockShrink("320", false)',
                       'dockShrink("XL", false)',
                       'dockShrink("320-DE", false)',
                       "dockShrinkSettlesAt320",
                       "dockShrinkSettlesAtXl",
                       "dockShrinkSettlesAt320De",
                       '"capture-dock-rest"',
                       '"capture-dock-shrunk"',
                       '"capture-dock-restored"',
                       "MOTION dock cell="):
            self.assertIn(marker, src)

    def test_dock_and_detail_frames_map_to_family_and_cells(self):
        self.assertEqual(family_of("capture-dock-rest.png"), "home")
        self.assertEqual(family_of("capture-dock-shrunk.png"), "home")
        self.assertEqual(family_of("capture-dock-restored.png"), "home")
        self.assertEqual(family_of("an-320de-end.png"), "analyse")
        self.assertEqual(family_of("set-320de-language.png"), "settings")
        self.assertEqual(family_of("set-xl-hub.png"), "settings")
        self.assertEqual(cell_of("set-320de-language.png"), "320-DE")
        self.assertEqual(cell_of("set-320-hub.png"), "320")
        self.assertEqual(cell_of("set-xl-hub.png"), "XL")
        self.assertEqual(cell_of("an-411.png"), "411")

    def test_judge_subset_train43_under_100(self):
        names = [f"rd-{cell}-{fam}.png" for fam in FAMILIES
                 for cell in ("411", "320", "320xl", "320de")]
        names += [f"an-{cell}.png" for cell in
                  ("411", "320", "xl", "320de")]
        names += [f"set-{cell}-hub.png" for cell in
                  ("411", "320", "xl", "320de")]
        names += ["capture-dock-rest.png", "capture-dock-shrunk.png",
                  "capture-dock-restored.png", "capture-tab-home.png"]
        sheets = [f"contact-rd-{i:02d}.png" for i in range(20)]
        picks = select(names, sheets, changed=FAMILIES)
        self.assertLess(len(picks), 100)
        self.assertLessEqual(len(picks), HARD_CEILING)
        for fam in FAMILIES:
            got = [dst for _, dst, _ in picks if family_of(dst) == fam]
            self.assertGreaterEqual(len(got), 4, (fam, got))
        picked = {dst for _, dst, _ in picks}
        for dock in ("capture-dock-rest.jpg", "capture-dock-shrunk.jpg",
                     "capture-dock-restored.jpg"):
            self.assertIn(dock, picked)


if __name__ == "__main__":
    unittest.main()
