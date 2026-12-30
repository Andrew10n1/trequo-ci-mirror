#!/usr/bin/env python3
"""Judge-subset selection pins (s10: never upload the full shots set)."""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import HARD_CEILING, family_of, select, write_order  # noqa: E402


def names():
    out = []
    for fam in ("home", "learn", "lesson", "analyse", "board",
                "create", "profile", "coachk", "search", "matchlab"):
        for cell in ("411", "320", "320xl", "320de"):
            out.append(f"rd-{cell}-{fam}.png")
    out += [f"set-411-{s}.png" for s in
            ("hub", "appearance", "language", "data", "about")]
    out += [f"cap-statsbomb-{i}.png" for i in range(60)]
    out += [f"sm-search-{i}.png" for i in range(40)]
    out += [f"capture-pose-{i}.png" for i in range(40)]
    return out


SHEETS = [f"contact-{p}-{i:02d}.png" for p in
          ("cap", "sm", "set", "rp", "rd", "capture") for i in range(4)]


class JudgeSubsetTest(unittest.TestCase):
    def test_under_hard_ceiling(self):
        picks = select(names(), SHEETS, changed=("home", "profile"))
        self.assertLessEqual(len(picks), 96)
        self.assertLess(len(picks) + 2, 100)  # + MANIFEST pair
        with self.assertRaises(ValueError):
            select(names(), SHEETS, cap=HARD_CEILING + 1)

    def test_changed_family_never_starved(self):
        picks = [d for _, d, _ in
                 select(names(), SHEETS, changed=("home", "profile"))]
        home = [p for p in picks if family_of(p) == "home"]
        profile = [p for p in picks if family_of(p) == "profile"]
        self.assertGreaterEqual(len(home), 4)   # 411/320/XL/320-DE
        self.assertGreaterEqual(len(profile), 4)

    def test_every_family_present(self):
        picks = [d for _, d, _ in select(names(), SHEETS)]
        present = {family_of(p) for p in picks if family_of(p)}
        self.assertTrue({"home", "learn", "lesson", "board", "create",
                         "profile", "settings"} <= present)

    def test_contact_sheets_first_and_capped(self):
        picks = select(names(), SHEETS, changed=("home",))
        sheets = [s for s, _, _ in picks if s.startswith("contact/")]
        self.assertLessEqual(len(sheets), 16)
        self.assertTrue(picks[0][0].startswith("contact/"))

    def test_write_order_changed_frames_before_sheets(self):
        # Byte-cap survival: changed-family frames write first, sheets
        # second, fill last; select() order kept inside each tier.
        picks = select(names(), SHEETS, changed=("home", "profile"))
        ordered = [d for _, d, _ in write_order(picks, ("home", "profile"))]
        first_sheet = next(i for i, d in enumerate(ordered)
                           if d.startswith("contact-"))
        changed_idx = [i for i, d in enumerate(ordered)
                       if family_of(d) in ("home", "profile")
                       and not d.startswith("contact-")]
        self.assertTrue(changed_idx)
        self.assertLess(max(changed_idx), first_sheet)
        self.assertEqual(sorted(ordered), sorted(d for _, d, _ in picks))

    def test_deterministic_no_duplicates(self):
        a = select(names(), SHEETS, changed=("board",))
        b = select(list(reversed(names())), list(reversed(SHEETS)),
                   changed=("board",))
        self.assertEqual(a, b)
        self.assertEqual(len({d for _, d, _ in a}), len(a))


if __name__ == "__main__":
    unittest.main()
