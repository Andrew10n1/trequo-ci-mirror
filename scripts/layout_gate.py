#!/usr/bin/env python3
"""Layout churn assertions over uiautomator hierarchy dumps.

Fastest-plan item 3 (automate churn pre-land): the pixel/layout half of
the churn list -- dock overlap, edge clip, above-fold words, 48dp touch
targets, unlabelled clickables -- asserted mechanically from a view
hierarchy dump (``adb shell uiautomator dump`` / emulator equivalent)
so the render judge only sees survivors. Gold-once/gradient are
ratcheted in design_token_gate.py; DE silent-English in churn_gate.py.

Usage:
    python3 scripts/layout_gate.py --density 2.625 \
        --dump home=home.xml --dump learn=learn.xml \
        [--baseline scripts/layout_baseline.json] [--require-dock]

Counts per surface, fail-closed (missing/unparseable dump, missing
dock under --require-dock, or any count above its baseline exits 1;
default baseline is zero for every count). A baseline file maps
surface name -> {count_name: ceiling}; ceilings only ever ratchet
down -- lower them in the same commit that fixes a surface.

Semantics (bounds are [x1,y1][x2,y2] px, density converts px->dp):
- edge_clip: a clickable or text-bearing node extending past the
  left/right screen edge, or past the bottom edge when no ancestor
  is scrollable (below-fold content in a scroller is normal, a
  clipped dock/CTA is not). Screen = root node bounds.
- dock_overlap: a clickable/text node that is not a descendant of
  the dock node (resource-id containing "dock", case-insensitive)
  intersecting the dock bounds with positive area.
- touch_target_below_48dp: clickable node narrower or shorter
  than 48dp (canonical minimum), dock items included.
- unlabelled_clickable: clickable node with no text, no
  content-desc, and no descendant carrying either.
- above_fold_words_over: words in text nodes fully above the fold
  (y2 <= screen height) minus the word budget (default 25,
  canonical above-fold cap), floored at 0. The raw word count is
  reported alongside as above_fold_words (informational, not gated
  unless a baseline names it).
"""
import argparse
import json
import re
import sys
import xml.etree.ElementTree as ET

BOUNDS_RE = re.compile(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]")
GATED = (
    "edge_clip",
    "dock_overlap",
    "touch_target_below_48dp",
    "unlabelled_clickable",
    "above_fold_words_over",
)


def parse_bounds(raw):
    m = BOUNDS_RE.fullmatch((raw or "").strip())
    if not m:
        return None
    return tuple(int(v) for v in m.groups())


def _truthy(node, attr):
    return node.get(attr) == "true"


def _label(node):
    return (node.get("text") or "").strip() or (
        node.get("content-desc") or ""
    ).strip()


def _has_label(node):
    if _label(node):
        return True
    return any(_label(child) for child in node.iter() if child is not node)


def _intersects(a, b):
    return a[0] < b[2] and b[0] < a[2] and a[1] < b[3] and b[1] < a[3]


def analyse(root, density, word_budget=25, require_dock=False):
    """Return (counts, problems) for one parsed hierarchy."""
    counts = {name: 0 for name in GATED}
    counts["above_fold_words"] = 0
    counts["dock_found"] = 0
    problems = []

    nodes = []  # (node, bounds, in_scrollable, in_dock)
    dock_bounds = None

    def walk(node, in_scrollable, in_dock):
        nonlocal dock_bounds
        bounds = parse_bounds(node.get("bounds"))
        is_dock = "dock" in (node.get("resource-id") or "").lower()
        if is_dock and bounds and dock_bounds is None:
            dock_bounds = bounds
            counts["dock_found"] = 1
        if bounds is not None:
            nodes.append((node, bounds, in_scrollable, in_dock or is_dock))
        scrollable = in_scrollable or _truthy(node, "scrollable")
        for child in node:
            walk(child, scrollable, in_dock or is_dock)

    walk(root, False, False)
    if not nodes:
        return counts, ["no nodes with bounds in dump"]
    screen = nodes[0][1]
    if require_dock and dock_bounds is None:
        problems.append("no dock node (resource-id containing 'dock') in dump")

    for node, (x1, y1, x2, y2), in_scrollable, in_dock in nodes:
        clickable = _truthy(node, "clickable")
        text = (node.get("text") or "").strip()
        if x2 <= x1 or y2 <= y1:
            continue  # zero-area placeholder, nothing painted or tappable
        if clickable or text:
            past_side = x1 < screen[0] or x2 > screen[2]
            past_bottom = y2 > screen[3] and not in_scrollable
            if past_side or past_bottom:
                counts["edge_clip"] += 1
        if (
            dock_bounds is not None
            and not in_dock
            and (clickable or text)
            and _intersects((x1, y1, x2, y2), dock_bounds)
        ):
            counts["dock_overlap"] += 1
        if clickable:
            if (x2 - x1) / density < 48 or (y2 - y1) / density < 48:
                counts["touch_target_below_48dp"] += 1
            if not _has_label(node):
                counts["unlabelled_clickable"] += 1
        if text and y2 <= screen[3] and y1 >= screen[1]:
            counts["above_fold_words"] += len(text.split())

    counts["above_fold_words_over"] = max(
        0, counts["above_fold_words"] - word_budget
    )
    return counts, problems


def check_dump(path, density, word_budget=25, require_dock=False):
    try:
        root = ET.parse(path).getroot()
    except (OSError, ET.ParseError) as exc:
        return None, [f"unreadable dump {path}: {exc}"]
    return analyse(root, density, word_budget, require_dock)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--dump", action="append", required=True,
                    metavar="NAME=PATH", help="surface name and hierarchy XML")
    ap.add_argument("--density", type=float, required=True,
                    help="display density (px per dp) the dump was taken at")
    ap.add_argument("--word-budget", type=int, default=25)
    ap.add_argument("--baseline", help="JSON {surface: {count: ceiling}}")
    ap.add_argument("--require-dock", action="store_true")
    args = ap.parse_args(argv)
    if args.density <= 0:
        ap.error("--density must be positive")

    baseline = {}
    if args.baseline:
        try:
            with open(args.baseline, encoding="utf-8") as fh:
                baseline = json.load(fh)
        except (OSError, ValueError) as exc:
            print(f"layout_gate: unreadable baseline: {exc}", file=sys.stderr)
            return 1

    failed = False
    report = {}
    for spec in args.dump:
        name, sep, path = spec.partition("=")
        if not sep or not name or not path:
            print(f"layout_gate: bad --dump {spec!r}, want NAME=PATH",
                  file=sys.stderr)
            return 1
        counts, problems = check_dump(
            path, args.density, args.word_budget, args.require_dock)
        if counts is None:
            failed = True
            report[name] = {"problems": problems}
            continue
        ceilings = baseline.get(name, {})
        over = {
            key: (counts[key], ceilings.get(key, 0))
            for key in GATED
            if counts[key] > ceilings.get(key, 0)
        }
        if over or problems:
            failed = True
        report[name] = {"counts": counts, "over_baseline": over,
                        "problems": problems}
    print(json.dumps(report, indent=2, sort_keys=True))
    print("layout_gate: " + ("FAILED" if failed else "PASS"), file=sys.stderr)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
