#!/usr/bin/env python3
"""Evidence-render gate (verify P1-1): evidence PNGs fail, never warn.
Required renders must exist, be non-blank and plausibly sized; the dock
strip of the hub renders must contain ink in at least 3 of 5 column bands
(catches a missing/blank dock; it does NOT prove dock *labels* painted -
dock-label paint is asserted at render time by
RedesignShotsTest.assertDockLabelsDrawn, ink > 40 per label; this gate
is the missing/blank-dock backstop, incl. the profile hub).

Lane D 2026-12-25: also pins the render-proof matrix (RenderProofShots
Test: hero xxxhdpi EditorialGlass Home/Board top+end, 320dp/XL, DE/EN
lesson, dock crops), exact pixel sizes for the density-critical shots
(a density/qualifier drift silently halves proof resolution), the
fresh Board renders (critique: on-disk Board was stale CI #1001), and
a total-count floor so a dropped shot class cannot shrink evidence
unnoticed (132 PNGs reported before lane D, +17 rp-* with it; floor 130
tolerates count drift, still catches a dropped evidence class).
Usage: visual_evidence_gate.py [shots_dir] [--json-out FILE]

Report is grouped and deterministic (missing first, names sorted inside
each group) with a SUMMARY counts line; --json-out writes the same groups
plus zero-filled summary counts. Every group here fails: this gate is the
missing/blank backstop for the evidence renders that visual_compare.py
reports as non-failing untracked-evidence."""
import argparse
import json
import sys
from pathlib import Path

REQUIRED = ["cd-1x.png", "capture-home-settled.png", "capture-learn-settle.png",
            "rd-new-home.png", "rd-new-learn.png", "rd-new-analyse.png",
            "rd-new-create.png", "rd-new-profile.png",
            # Fresh Board every run (stale-CI-#1001 critique) + editorial
            # Home/Learn/Lesson at the exact head.
            "rd-new-board.png", "rd-new-board-end.png",
            "edit-home.png", "edit-learn.png", "edit-lesson.png",
            # Render-proof matrix (lane D).
            "rp-hero-home.png", "rp-hero-home-end.png", "rp-hero-learn.png",
            "rp-hero-profile-dark.png", "rp-hero-board.png",
            "rp-hero-board-end.png", "rp-dock-crop.png",
            "rp-320-home.png", "rp-320-learn.png", "rp-320-dock-crop.png",
            "rp-320xl-home.png", "rp-320xl-profile-dark.png",
            "rp-320xl-board.png",
            "rp-de-home.png", "rp-de-learn.png", "rp-de-lesson-visual.png",
            "rp-en-lesson-visual.png",
            # Settings hub + all 7 section pages (proof 2026-12-30:
            # train33 section pages UNJUDGED, set-* never published).
            "set-411-hub.png", "set-411-appearance.png",
            "set-411-language.png", "set-411-notifications.png",
            "set-411-learning.png", "set-411-coach.png",
            "set-411-data.png", "set-411-about.png",
            "set-de411-hub.png", "set-320de-hub.png",
            # Board phase seek sequence (proof 2026-12-30 train34
            # residue: board phase motion had no published frames).
            "capture-board-phase-0.png", "capture-board-phase-2.png",
            # MatchLab run timeline scrub (proof 2026-12-30 train35
            # residue: matchsim run motion had no published frames).
            "capture-matchsim-run-0.png", "capture-matchsim-run-90.png",
            # Coach K reveal stream poses (proof 2026-12-30 train36
            # residue: fake streaming CoachAsk, fixture reply).
            "capture-coachk-reveal-asking.png",
            "capture-coachk-reveal-full.png"]
DOCK_CHECK = ["rd-new-home.png", "rd-new-learn.png", "rd-new-analyse.png",
              "rd-new-create.png", "rd-new-profile.png",
              "rp-hero-home.png", "rp-320-home.png", "rp-de-home.png"]
# Exact sizes pin density/qualifiers: 411x891dp@xxxhdpi, 320x640dp@xxhdpi,
# 411x891dp@xxhdpi. Dock crops are width-pinned, height is 14% of frame.
EXPECTED_SIZE = {
    "rp-hero-home.png": (1644, 3564),
    "rp-hero-board.png": (1644, 3564),
    "rp-320-home.png": (960, 1920),
    "rp-320xl-board.png": (960, 1920),
    "rp-de-home.png": (1233, 2673),
    "rp-en-lesson-visual.png": (1233, 2673),
    "rd-new-home.png": (1233, 2673),
    "rd-new-board.png": (1233, 2673),
    "capture-home-settled.png": (1233, 2673),
    "cd-1x.png": (1233, 2589),
    "set-411-hub.png": (1233, 2673),
    "set-de411-hub.png": (1233, 2673),
    "capture-board-phase-0.png": (1233, 2673),
    "capture-board-phase-2.png": (1233, 2673),
    "capture-matchsim-run-0.png": (1233, 2673),
    "capture-matchsim-run-90.png": (1233, 2673),
    "capture-coachk-reveal-asking.png": (1233, 2673),
    "capture-coachk-reveal-full.png": (1233, 2673),
}
EXPECTED_WIDTH = {"rp-dock-crop.png": 1644, "rp-320-dock-crop.png": 960}
# 130 -> 200 with SettingsDetailShotsTest in evidence (176 published at
# train33 + 80 set-* hub/section/end cells; floor still catches a dropped
# evidence class, tolerates count drift).
MIN_TOTAL_PNGS = 200

def dock_bands(img):
    """Ink bands in the bottom 12% strip, relative to the strip median."""
    w, h = img.size
    strip = img.crop((0, int(h * 0.88), w, h)).convert("L")
    px = list(strip.getdata())
    med = sorted(px)[len(px) // 2]
    sw, sh = strip.size
    bands = [0] * 5
    for y in range(sh):
        row = px[y * sw:(y + 1) * sw]
        for x, v in enumerate(row):
            if abs(v - med) > 40:
                bands[min(4, x * 5 // sw)] += 1
    return [b for b in bands if b > sw * sh * 0.002]

# Fixed group order: missing first (a wiped shots tier, e.g. rp-* before
# RenderProofShotsTest joined evidenceShotClasses, must read as missing,
# not as a pile of size/blank noise), then invalid/size/blank/dock/count.
GROUP_ORDER = ("missing", "invalid", "size", "blank", "dock", "count")

def _problem(name, category, detail):
    return dict(name=name, category=category, failing=True, detail=detail)

def sort_problems(problems):
    return sorted(problems,
                  key=lambda p: (GROUP_ORDER.index(p["category"]), p["name"]))

def summarize(problems):
    summary = {group: 0 for group in GROUP_ORDER}
    for p in problems:
        summary[p["category"]] += 1
    summary["total"] = len(problems)
    return summary

def format_problems(problems):
    lines = []
    by_group = {group: [] for group in GROUP_ORDER}
    for p in sort_problems(problems):
        by_group[p["category"]].append(p)
    for group in GROUP_ORDER:
        entries = by_group[group]
        if not entries:
            continue
        lines.append(f"FAIL {group} ({len(entries)}):")
        lines += [f"  {p['detail']}" for p in entries]
    s = summarize(problems)
    lines.append(
        "SUMMARY " + " ".join(f"{g}={s[g]}" for g in GROUP_ORDER)
        + f" total={s['total']}")
    return lines

def check_detailed(shots):
    """Return sorted list of dict(name, category, failing, detail)."""
    from PIL import Image
    problems = []
    for name in REQUIRED:
        p = shots / name
        if not p.is_file() or p.stat().st_size < 2000:
            problems.append(_problem(
                name, "missing", f"{name}: missing or <2KB in {shots}"))
            continue
        try:
            img = Image.open(p); img.load()
        except Exception as e:
            problems.append(_problem(
                name, "invalid", f"{name}: unreadable PNG ({e})"))
            continue
        # Dock crops are deliberate short strips (14% of frame height).
        min_h = 200 if name in EXPECTED_WIDTH else 500
        if img.width < 300 or img.height < min_h:
            problems.append(_problem(
                name, "size", f"{name}: implausible size {img.size}"))
        if name in EXPECTED_SIZE and img.size != EXPECTED_SIZE[name]:
            problems.append(_problem(
                name, "size",
                f"{name}: size {img.size} != pinned {EXPECTED_SIZE[name]} "
                "(density/qualifier drift?)"))
        if name in EXPECTED_WIDTH and img.width != EXPECTED_WIDTH[name]:
            problems.append(_problem(
                name, "size",
                f"{name}: width {img.width} != pinned {EXPECTED_WIDTH[name]}"))
        extrema = img.convert("L").getextrema()
        if extrema[1] - extrema[0] < 20:
            problems.append(_problem(
                name, "blank",
                f"{name}: near-blank render (luma range {extrema})"))
        if name in DOCK_CHECK and len(dock_bands(img)) < 3:
            problems.append(_problem(
                name, "dock",
                f"{name}: dock strip has ink in <3/5 bands (dock missing/blank?)"))
    gallery = sorted(shots.glob("capture-gallery-t*.png"))
    if not gallery:
        problems.append(_problem(
            "capture-gallery-t*.png", "missing",
            "capture-gallery-t*.png: no gallery evidence render"))
    total = len(list(shots.glob("*.png")))
    if total < MIN_TOTAL_PNGS:
        problems.append(_problem(
            "*.png", "count",
            f"only {total} evidence PNGs < floor {MIN_TOTAL_PNGS} "
            "(a shot class dropped from shotsTest?)"))
    return sort_problems(problems)

def check(shots):
    """Problem detail strings, grouped/sorted (back-compat for callers)."""
    return [p["detail"] for p in check_detailed(shots)]

def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("shots", nargs="?", default="android/app/build/shots")
    parser.add_argument("--json-out", help="write machine-readable gate report")
    args = parser.parse_args(argv)
    shots = Path(args.shots)
    if not shots.is_dir():
        print(f"FAIL: shots dir not found: {shots}"); return 2
    problems = check_detailed(shots)
    total = len(list(shots.glob("*.png")))
    if args.json_out:
        out = Path(args.json_out)
        out.parent.mkdir(parents=True, exist_ok=True)
        groups = {group: [] for group in GROUP_ORDER}
        for p in problems:
            groups[p["category"]].append(p["name"])
        out.write_text(json.dumps(
            dict(ok=not problems, required=len(REQUIRED),
                 min_total_pngs=MIN_TOTAL_PNGS, total_pngs=total,
                 summary=summarize(problems), groups=groups,
                 problems=problems),
            indent=2, sort_keys=True) + "\n")
    if problems:
        for line in format_problems(problems):
            print(line)
        print("RESULT: FAIL")
        return 1
    print(f"visual evidence gate OK: {len(REQUIRED)} required renders present, sizes pinned, dock ink present, >={MIN_TOTAL_PNGS} PNGs")
    print("SUMMARY " + " ".join(f"{g}=0" for g in GROUP_ORDER) + " total=0")
    print("RESULT: PASS")
    return 0

if __name__ == "__main__":
    sys.exit(main())
