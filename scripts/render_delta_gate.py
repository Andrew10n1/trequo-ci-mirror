#!/usr/bin/env python3
"""Render-harness delta gate (proof-2031): judge only survivors.

Fastest-plan item 3: one harness, delta reshoot, judge only survivors.
Until now the delta was manual: the exhibit re-judge lane byte-compared
40 shots by hand to learn which frames changed between heads. The
visual-evidence publish already ships MANIFEST.json with a sha256 per
frame and candidate_sha, so the delta is mechanical:

- STALE evidence fails closed: --expect-sha must equal the new
  manifest's candidate_sha (a publish for an older head can never be
  judged as exact-head evidence), and the old manifest must name a
  different candidate_sha (same-head delta proves nothing).
- REMOVED frames fail: a frame present at the old head and absent at
  the new head is a dropped evidence class, not a delta saving.
- SURVIVORS = changed + new frames: exactly the list a non-author
  judge must inspect. Byte-identical frames carry their prior verdict
  over; re-judging them is churn. The count line always carries its
  denominator (survivors/total) so a small delta cannot read as a
  small app.
- Coverage floor: the new manifest must hold >= MIN_TOTAL frames and
  every width/locale class in REQUIRED_CLASSES (320, 320xl, de, hero)
  must be present, so delta savings cannot shrink the matrix.

This gate proves WHICH frames changed; it never proves a frame is
good. DESIGN-GATE + RENDER-JUDGE on the survivors remain judge-owned,
and no score moves on this gate alone.

Usage:
  render_delta_gate.py --old OLD/MANIFEST.json --new NEW/MANIFEST.json \
      --expect-sha <exact head sha> [--json-out FILE]
Exit 1 on stale/removed/coverage/malformed; 0 with the survivor list.
"""
import argparse
import json
import sys
from pathlib import Path

MIN_TOTAL = 130  # same floor as visual_evidence_gate.MIN_TOTAL_PNGS
REQUIRED_CLASSES = ("320xl", "320", "de", "hero")  # longest first: 320xl contains 320


def load_manifest(path):
    """Return (candidate_sha, {name: sha256}); raise ValueError if bad."""
    try:
        data = json.loads(Path(path).read_text())
    except (OSError, ValueError) as exc:
        raise ValueError(f"unreadable manifest {path}: {exc}") from exc
    sha = data.get("candidate_sha")
    files = data.get("files")
    if not isinstance(sha, str) or len(sha) < 7:
        raise ValueError(f"manifest {path}: missing candidate_sha")
    if not isinstance(files, list) or not files:
        raise ValueError(f"manifest {path}: missing files list")
    frames = {}
    for entry in files:
        name, digest = entry.get("name"), entry.get("sha256")
        if not name or not digest:
            raise ValueError(f"manifest {path}: entry without name/sha256")
        if name in frames:
            raise ValueError(f"manifest {path}: duplicate frame {name}")
        frames[name] = digest
    if data.get("count") not in (None, len(frames)):
        raise ValueError(
            f"manifest {path}: count {data.get('count')} != {len(frames)} files")
    return sha, frames


def frame_class(name):
    low = name.lower()
    for cls in REQUIRED_CLASSES:
        if cls in low:
            return cls
    return None


def delta(old_frames, new_frames):
    changed = sorted(n for n in new_frames
                     if n in old_frames and old_frames[n] != new_frames[n])
    new = sorted(n for n in new_frames if n not in old_frames)
    removed = sorted(n for n in old_frames if n not in new_frames)
    identical = sorted(n for n in new_frames
                       if n in old_frames and old_frames[n] == new_frames[n])
    return changed, new, removed, identical


def check(old_path, new_path, expect_sha):
    """Return (problems, report dict). Problems fail the gate."""
    problems = []
    try:
        old_sha, old_frames = load_manifest(old_path)
        new_sha, new_frames = load_manifest(new_path)
    except ValueError as exc:
        return [str(exc)], {}
    if expect_sha and new_sha != expect_sha:
        problems.append(
            f"stale evidence: manifest candidate_sha {new_sha[:8]} "
            f"!= exact head {expect_sha[:8]}")
    if old_sha == new_sha:
        problems.append(
            f"same-head delta: both manifests candidate_sha {new_sha[:8]}")
    changed, new, removed, identical = delta(old_frames, new_frames)
    if removed:
        problems.append(
            f"removed frames ({len(removed)}): {', '.join(removed)}")
    if len(new_frames) < MIN_TOTAL:
        problems.append(
            f"coverage: {len(new_frames)} frames < floor {MIN_TOTAL}")
    present = {frame_class(n) for n in new_frames}
    for cls in REQUIRED_CLASSES:
        if cls not in present:
            problems.append(f"coverage: no {cls} class frame in new manifest")
    survivors = sorted(changed + new)
    report = {
        "old_sha": old_sha, "new_sha": new_sha,
        "total_new": len(new_frames), "total_old": len(old_frames),
        "changed": changed, "new": new, "removed": removed,
        "identical_count": len(identical),
        "survivors": survivors, "survivor_count": len(survivors),
    }
    return problems, report


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--old", required=True)
    ap.add_argument("--new", required=True)
    ap.add_argument("--expect-sha", required=True,
                    help="exact head the new manifest must name")
    ap.add_argument("--json-out")
    args = ap.parse_args(argv)
    problems, report = check(args.old, args.new, args.expect_sha)
    if report:
        print(f"delta {report['old_sha'][:8]} -> {report['new_sha'][:8]}: "
              f"judge {report['survivor_count']}/{report['total_new']} frames "
              f"(changed {len(report['changed'])}, new {len(report['new'])}); "
              f"{report['identical_count']}/{report['total_new']} identical "
              f"carry prior verdict; removed {len(report['removed'])}")
        for name in report["survivors"]:
            print(f"  SURVIVOR {name}")
    for problem in problems:
        print(f"FAIL {problem}")
    if args.json_out and report:
        Path(args.json_out).write_text(json.dumps(
            {**report, "problems": problems}, indent=1, sort_keys=True))
    if problems:
        return 1
    print("PASS render_delta_gate")
    return 0


if __name__ == "__main__":
    sys.exit(main())
