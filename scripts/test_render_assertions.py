#!/usr/bin/env python3
"""Render-assertion harness pins (s10 pre-enqueue red-fix cut)."""
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render_assertions import cell_of, check_family, main  # noqa: E402


def frame(path, base=(32, 20, 56), dock=True, gold=False):
    from PIL import Image, ImageDraw
    img = Image.new("RGB", (411, 891), base)
    d = ImageDraw.Draw(img)
    d.rectangle([20, 60, 390, 300], fill=(90, 60, 140))
    d.rectangle([20, 340, 390, 560], fill=(243, 237, 248))
    if gold:
        d.rectangle([0, 0, 411, 500], fill=(227, 192, 120))
    if dock:
        for i in range(5):
            x = 20 + i * 78
            d.rectangle([x, 820, x + 40, 860], fill=(243, 237, 248))
    img.save(path)


class RenderAssertionsTest(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.mkdtemp()

    def names(self):
        return [n for n in os.listdir(self.dir) if n.endswith(".png")]

    def four_cells(self, family, dock=True):
        for i, cell in enumerate(("411", "320", "320xl", "320de")):
            frame(os.path.join(self.dir, f"rd-{cell}-{family}.png"),
                  base=(32 + i * 8, 20, 56), dock=dock)

    def test_good_family_passes(self):
        self.four_cells("home")
        fails, warns, stats = check_family(self.dir, "home", self.names())
        self.assertEqual(fails, [])
        self.assertEqual(stats["frames"], 4)
        self.assertEqual(sorted(stats["cells"]),
                         ["320", "320-DE", "411", "XL"])
        self.assertEqual(main([self.dir, "--family", "home"]), 0)

    def test_missing_cell_fails_not_warns(self):
        frame(os.path.join(self.dir, "rd-411-create.png"))
        frame(os.path.join(self.dir, "rd-320-create.png"),
              base=(40, 24, 70))
        fails, _, _ = check_family(self.dir, "create", self.names())
        self.assertTrue(any("missing cells" in f and "XL" in f
                            and "320-DE" in f for f in fails), fails)
        self.assertEqual(main([self.dir, "--family", "create"]), 1)

    def test_dock_slice_fails_at_320_and_board(self):
        # Dock ink was asserted only at 411 and board was not a dock
        # family: a 320/XL dock-sliced frame passed pre-enqueue.
        self.four_cells("profile", dock=False)
        fails, _, _ = check_family(self.dir, "profile", self.names())
        dock_fails = [f for f in fails if "dock strip" in f]
        self.assertEqual(len(dock_fails), 4, fails)
        self.four_cells("board", dock=False)
        fails, _, _ = check_family(self.dir, "board", self.names())
        self.assertTrue(any("dock strip" in f for f in fails), fails)

    def test_missing_family_fails(self):
        fails, _, _ = check_family(self.dir, "profile", self.names())
        self.assertEqual(len(fails), 1)
        self.assertEqual(main([self.dir, "--family", "profile"]), 1)

    def test_flat_and_gold_flood_and_duplicate_fail(self):
        from PIL import Image
        Image.new("RGB", (411, 891), (32, 20, 56)).save(
            os.path.join(self.dir, "rd-411-board.png"))
        frame(os.path.join(self.dir, "rd-320-board.png"), gold=True)
        frame(os.path.join(self.dir, "rd-411-create.png"))
        frame(os.path.join(self.dir, "rd-320-create.png"))
        board, _, _ = check_family(self.dir, "board", self.names())
        self.assertTrue(any("flat" in f for f in board), board)
        self.assertTrue(any("gold flood" in f for f in board), board)
        create, _, _ = check_family(self.dir, "create", self.names())
        self.assertTrue(any("duplicate" in f for f in create), create)

    def test_cells(self):
        self.assertEqual(cell_of("set-320de-hub.png"), "320-DE")
        self.assertEqual(cell_of("rp-320xl-home.png"), "XL")
        self.assertEqual(cell_of("rp-320-home.png"), "320")
        self.assertEqual(cell_of("rd-new-home.png"), "411")
        # Hyphen/underscore cell spellings (train40 proof).
        self.assertEqual(cell_of("sm-search-empty-320-de.png"), "320-DE")
        self.assertEqual(cell_of("sm-search-empty-de-320.png"), "320-DE")
        self.assertEqual(cell_of("sm-matchlab-index-320_de.png"), "320-DE")
        self.assertEqual(cell_of("sm-search-empty-320-xl.png"), "XL")
        self.assertEqual(cell_of("sm-search-empty-de411.png"), "DE")
        # No false 320-DE from words ending in -de before 320.
        self.assertEqual(cell_of("qr-code-320.png"), "320")
        self.assertEqual(cell_of("sm-matchlab-debrief-320.png"), "320")


if __name__ == "__main__":
    unittest.main()
