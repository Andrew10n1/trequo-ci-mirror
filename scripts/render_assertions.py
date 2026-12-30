#!/usr/bin/env python3
"""Render assertions for UI lanes, run BEFORE enqueue (s10 red-fix cut).

A UI lane that enqueues on hope discovers blank/flat/dockless/stale
frames in an 8-10 min Sengi run and burns a red-fix cycle. This harness
asserts, per touched family, on the lane's own shots dir:
  - family frames exist (zero frames for a claimed family = FAIL)
  - all four cells present (411/320/XL/320-DE): a missing cell is
    FAIL, not a WARN a lane can enqueue past (weakest families
    home/create/board/profile shipped judged on 411 alone)
  - no blank/flat frame (luma range < 20 or < 8 distinct colours)
  - dock ink in >=3/5 bottom bands for dock families (home/learn/
    analyse/create/board/profile/settings) in EVERY cell, not
    only 411: dock-slice at 320/XL/320-DE is the judged defect
  - gold-once: gold-ish pixels > 8% of a frame = FAIL (gold flood is
    the purple-gradient-slop tell; exhibit genre spends gold once)
  - no duplicate frame bytes under two names in the family (stale
    copy masquerading as a second state)
It does NOT assert labels/TalkBack (pixels cannot): unlabelled
clickables stay with the Robolectric audit + traversal naming
(docs/engineering/TALKBACK-DEVICE-CHECKLIST.md).

Usage: render_assertions.py SHOTS_DIR --family home [--family profile]
       render_assertions.py SHOTS_DIR --families home,profile
Exit 1 on any FAIL, 2 on usage/no shots dir. Report names exact
commands' pass counts for the lane REPORT (s10 pre-enqueue evidence).
"""
import argparse
import hashlib
import os
import re
import pathlib
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from judge_subset import FAMILIES, family_of  # noqa: E402
from visual_evidence_gate import dock_bands  # noqa: E402

DOCK_FAMILIES = {"home", "learn", "analyse", "create", "board",
                 "profile", "settings"}
REQUIRED_CELLS = ("411", "320", "XL", "320-DE")
GOLD_FLOOD = 0.08


def cell_of(name):
    low = name.lower()
    # Hyphen/underscore variants (sm-search-320-de, de-320) counted
    # as plain 320 before train40 proof: a 320-DE frame masked the
    # missing 320 cell and the required 320-DE cell read missing.
    if re.search(r"(?<![a-z])de[-_]?320|320[-_]?de(?![a-z])", low):
        return "320-DE"
    if re.search(r"320[-_]?xl(?![a-z])", low) \
            or "-xl" in low or "xl-" in low:
        return "XL"
    if "320" in low:
        return "320"
    if "de411" in low or "-de-" in low or "de-" in low:
        return "DE"
    return "411"


def gold_fraction(img):
    """Share of gold-ish pixels (palette gold #E3C078 family)."""
    small = img.convert("RGB").resize((64, 64))
    px = list(small.getdata())
    gold = sum(1 for r, g, b in px
               if r > 170 and 130 < g < 220 and b < 170 and r - b > 60)
    return gold / len(px) if px else 0.0


def is_flat(img):
    grey = img.convert("L")
    lo, hi = grey.getextrema()
    colours = len(img.convert("RGB").resize((64, 64)).getcolors(4096)
                  or [])
    return (hi - lo < 20) or colours < 8


def check_family(shots, family, names):
    """Return (fails, warns, stats) for one family."""
    from PIL import Image
    frames = sorted(n for n in names if family_of(n) == family)
    fails, warns = [], []
    if not frames:
        return [f"{family}: no frames in {shots} (claimed family, "
                f"nothing to judge)"], warns, dict(frames=0, cells=[])
    cells = sorted({cell_of(n) for n in frames})
    missing = [c for c in REQUIRED_CELLS if c not in cells]
    if missing:
        fails.append(f"{family}: missing cells {missing} "
                     f"(have {cells}; 411/320/XL/320-DE required)")
    seen_hash = {}
    for name in frames:
        path = os.path.join(shots, name)
        digest = hashlib.sha256(pathlib.Path(path).read_bytes()).hexdigest()
        if digest in seen_hash:
            fails.append(f"{name}: duplicate bytes of "
                         f"{seen_hash[digest]} (stale copy?)")
        seen_hash[digest] = name
        try:
            img = Image.open(path)
            img.load()
        except Exception as e:
            fails.append(f"{name}: unreadable PNG ({e})")
            continue
        if img.width < 300 or img.height < 500:
            fails.append(f"{name}: implausible size {img.size}")
        if is_flat(img):
            fails.append(f"{name}: blank/flat frame")
        gold = gold_fraction(img)
        if gold > GOLD_FLOOD:
            fails.append(f"{name}: gold flood {gold:.1%} > "
                         f"{GOLD_FLOOD:.0%} (gold-once violated)")
        if family in DOCK_FAMILIES \
                and "dock-crop" not in name \
                and len(dock_bands(img)) < 3:
            fails.append(f"{name}: dock strip ink in <3/5 bands")
    return fails, warns, dict(frames=len(frames), cells=cells)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("shots")
    parser.add_argument("--family", action="append", default=[])
    parser.add_argument("--families", default="")
    args = parser.parse_args(argv)
    families = list(args.family) + [f.strip() for f in
                                     args.families.split(",") if f.strip()]
    if not families:
        print("FAIL: name at least one --family (the touched families)")
        return 2
    unknown = [f for f in families if f not in FAMILIES]
    if unknown:
        print(f"FAIL: unknown families {unknown}; known {sorted(FAMILIES)}")
        return 2
    if not os.path.isdir(args.shots):
        print(f"FAIL: shots dir not found: {args.shots}")
        return 2
    names = [n for n in os.listdir(args.shots) if n.endswith(".png")]
    all_fails = []
    for family in families:
        fails, warns, stats = check_family(args.shots, family, names)
        print(f"{family}: frames={stats['frames']} cells={stats['cells']} "
              f"fails={len(fails)} warns={len(warns)}")
        for w in warns:
            print(f"  WARN {w}")
        for f in fails:
            print(f"  FAIL {f}")
        all_fails += fails
    print(f"RESULT: {'FAIL' if all_fails else 'PASS'} "
          f"({len(families)} families, {len(all_fails)} fails)")
    return 1 if all_fails else 0


if __name__ == "__main__":
    sys.exit(main())
