#!/usr/bin/env python3
"""Render-evidence coverage gate (proof-2131): surface x class matrix.

Fastest-plan item 3 (churn automation): visual_evidence_gate pins a
fixed REQUIRED filename list and render_delta_gate refuses removed
frames, but neither enumerates WHICH surface/width/locale cells have
no frame at all. That gap was found by hand repeatedly (Search and
MatchLab had 0 frames in the 149-frame publish at 4df93328, DE only
covered home/learn, 320 only home/learn) and a judge could pass a
family while whole surfaces were never rendered.

This gate computes the matrix mechanically from MANIFEST.json:
13 surfaces x 6 classes (base, end-scroll, xl, 320, 320xl, de) =
78 cells. Missing cells are a ratchet: BASELINE_MISSING is the count
measured on the real 50afc72b publish (37/78 present, 41 missing).
Coach K and Lesson were added 2026-12-30 (proof-refill-0201): both
had real frames (edit-coach.png, edit-lesson.png) yet sat outside the
matrix, so a judge read Coach K as UNJUDGED/absent while its frame
existed and nobody was forced to shoot its DE/320/XL cells. Search
and MatchLab remain 0/6 each at that head.
Coverage may only improve; a publish missing more cells than the
baseline fails, and every missing cell is named so the harness lane
knows exactly which shots to add. Lower the baseline in the same
commit that adds frames; never raise it to make a publish pass.

Fail-closed: stale evidence (--expect-sha != candidate_sha),
malformed/duplicate/count-mismatched manifests all exit 1.
This gate proves a frame EXISTS for a cell; it never proves the
frame is good. DESIGN-GATE + RENDER-JUDGE remain judge-owned.

Usage:
  render_coverage_gate.py --manifest MANIFEST.json \
      --expect-sha <exact head sha> [--baseline-missing N] [--json-out F]
Exit 1 on stale/malformed/missing-over-baseline; 0 otherwise.
"""
import argparse
import json
import sys
from pathlib import Path

SURFACES = ("home", "learn", "lesson", "coach", "analyse", "board",
            "create", "growth", "profile", "session", "settings",
            "search", "matchlab")
CLASSES = ("base", "end", "xl", "320", "320xl", "de")
# Measured 2026-12-30 on visual-evidence candidate 50afc72b, 149
# frames: 37/78 cells present (was 34/66 before coach+lesson joined
# the matrix; +3 present, +9 missing, denominator grew, no cell was
# dropped). Ratchet down only.
BASELINE_MISSING = 41


def cell_candidates(surface, cls):
    """Frame names that satisfy one surface/class cell."""
    s = surface
    if cls == "base":
        return (f"rd-big-{s}.png", f"rd-new-{s}.png",
                f"rp-hero-{s}.png", f"rp-hero-{s}-dark.png",
                f"edit-{s}.png")
    if cls == "end":
        return (f"rd-big-{s}-end.png", f"rd-new-{s}-end.png",
                f"rp-hero-{s}-end.png")
    if cls == "xl":
        return (f"rd-xl-{s}.png",)
    if cls == "320":
        return (f"rp-320-{s}.png",)
    if cls == "320xl":
        return (f"rp-320xl-{s}.png", f"rp-320xl-{s}-dark.png")
    if cls == "de":
        return (f"rp-de-{s}.png", f"rp-de-{s}-visual.png")
    raise ValueError(f"unknown class {cls}")


def load_manifest(path):
    """Return (candidate_sha, set(names)); raise ValueError if bad."""
    try:
        data = json.loads(Path(path).read_text())
    except (OSError, ValueError) as exc:
        raise ValueError(f"unreadable manifest {path}: {exc}") from exc
    if not isinstance(data, dict):
        raise ValueError(f"manifest {path}: not an object")
    sha, files, count = data.get("candidate_sha"), data.get("files"), data.get("count")
    if not isinstance(sha, str) or len(sha) < 7:
        raise ValueError(f"manifest {path}: missing candidate_sha")
    if not isinstance(files, list) or not files:
        raise ValueError(f"manifest {path}: missing files list")
    if count != len(files):
        raise ValueError(f"manifest {path}: count {count} != {len(files)} files")
    names = set()
    for entry in files:
        name = entry.get("name") if isinstance(entry, dict) else None
        if not name or not entry.get("sha256"):
            raise ValueError(f"manifest {path}: entry without name/sha256")
        if name in names:
            raise ValueError(f"manifest {path}: duplicate frame {name}")
        names.add(name)
    return sha, names


def coverage(names):
    """Return (present, missing) cell lists over SURFACES x CLASSES."""
    present, missing = [], []
    for surface in SURFACES:
        for cls in CLASSES:
            cell = f"{surface}/{cls}"
            if any(c in names for c in cell_candidates(surface, cls)):
                present.append(cell)
            else:
                missing.append(cell)
    return present, missing


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", required=True)
    ap.add_argument("--expect-sha", required=True)
    ap.add_argument("--baseline-missing", type=int, default=BASELINE_MISSING)
    ap.add_argument("--json-out")
    args = ap.parse_args(argv)
    problems = []
    try:
        sha, names = load_manifest(args.manifest)
    except ValueError as exc:
        print(f"FAIL {exc}")
        return 1
    if sha != args.expect_sha:
        problems.append(f"stale evidence: candidate_sha {sha} != head {args.expect_sha}")
    present, missing = coverage(names)
    total = len(SURFACES) * len(CLASSES)
    if len(missing) > args.baseline_missing:
        problems.append(
            f"coverage regressed: {len(missing)} missing cells > baseline "
            f"{args.baseline_missing} (present {len(present)}/{total})")
    result = {"candidate_sha": sha, "present": len(present), "total": total,
              "missing": missing, "baseline_missing": args.baseline_missing,
              "ok": not problems}
    if args.json_out:
        Path(args.json_out).write_text(json.dumps(result, indent=1) + "\n")
    print(f"coverage {len(present)}/{total} cells present, "
          f"{len(missing)} missing (baseline {args.baseline_missing})")
    for cell in missing:
        print(f"  missing {cell}")
    for problem in problems:
        print(f"FAIL {problem}")
    if problems:
        return 1
    print("render coverage gate OK (existence only; quality is judge-owned)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
