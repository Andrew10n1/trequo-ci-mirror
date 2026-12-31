#!/usr/bin/env python3
"""Visible-motion gate: frame-sequence diff assertions, not eyeball.

Root cause this closes (2026-12-31): the only running emulator route
(Sengi) zeroes window/transition/animator scales before the shards, so
SessionMotion's reduced-motion gate shows every end state at once and
no captured frame can ever show motion in progress. Robolectric
DockMotionShotsTest pins stills/geometry only. Motion therefore
existed in source but was invisible and unjudged.

TrequoVideoInstrumentation check14 (motionCaptureSequence) restores
animator scale 1 inside the check, captures motion-<seq>-<t>ms.png
frame sequences on the emulator for exhibit hero reveal, board step,
session phase and dock shrink, asserts in-Java, then restores scale 0
and captures a reduced-motion sequence. This script re-asserts the
same contract on the pulled PNGs in CI so a green shard with blank,
jump-cut or frozen frames still fails:

- motion seq: diff(first,last) >= MIN_END_DIFF (something moved),
  diff(first,mid) >= MIN_MID_DIFF and diff(mid,last) >= MIN_MID_DIFF
  (mid frame is genuinely in progress, not a jump cut to end state).
- reduced seq: diff(first,mid) <= MAX_REDUCED_DIFF and
  diff(mid,last) <= MAX_REDUCED_DIFF (reduced motion = end state at
  once, honesty check; ambient loops must not sneak back).

Diff = mean absolute per-channel difference on a downscaled copy.
Usage: motion_frame_diff.py <frames_dir> [--json-out FILE]
Exit 0 only if every required sequence is present and passes.
"""
import argparse
import json
import sys
from pathlib import Path

from PIL import Image

# sequence name -> kind. Frame files: motion-<name>-<t>ms.png, t sorted.
SEQUENCES = {
    "exhibit-reveal": "motion",
    "board-step": "motion",
    "session-phase": "motion",
    "dock-shrink": "motion",
    "reduced-exhibit": "reduced",
}
MIN_FRAMES = 4
MIN_END_DIFF = 2.0    # mean abs channel diff, 0..255 scale
MIN_MID_DIFF = 0.5
MAX_REDUCED_DIFF = 0.5
DOWNSCALE = (135, 300)


def load_gray(path):
    with Image.open(path) as im:
        return list(im.convert("L").resize(DOWNSCALE).getdata())


def mean_abs_diff(a, b):
    if len(a) != len(b):
        raise ValueError("frame size mismatch %d vs %d" % (len(a), len(b)))
    return sum(abs(x - y) for x, y in zip(a, b)) / len(a)


def check_sequence(frames_dir, name, kind):
    files = sorted(Path(frames_dir).glob("motion-%s-*ms.png" % name),
                   key=lambda p: int(p.stem.rsplit("-", 1)[1][:-2]))
    result = {"sequence": name, "kind": kind, "frames": len(files),
              "pass": False, "diffs": {}}
    if len(files) < MIN_FRAMES:
        result["error"] = "only %d frames, need >= %d" % (len(files), MIN_FRAMES)
        return result
    px = [load_gray(f) for f in files]
    mid = len(px) // 2
    d = {"first_mid": round(mean_abs_diff(px[0], px[mid]), 3),
         "mid_last": round(mean_abs_diff(px[mid], px[-1]), 3),
         "first_last": round(mean_abs_diff(px[0], px[-1]), 3)}
    result["diffs"] = d
    if kind == "motion":
        result["pass"] = (d["first_last"] >= MIN_END_DIFF
                          and d["first_mid"] >= MIN_MID_DIFF
                          and d["mid_last"] >= MIN_MID_DIFF)
        if not result["pass"]:
            result["error"] = ("frozen or jump-cut: need first_last>=%.1f "
                               "first_mid>=%.1f mid_last>=%.1f"
                               % (MIN_END_DIFF, MIN_MID_DIFF, MIN_MID_DIFF))
    else:
        result["pass"] = (d["first_mid"] <= MAX_REDUCED_DIFF
                          and d["mid_last"] <= MAX_REDUCED_DIFF)
        if not result["pass"]:
            result["error"] = ("reduced motion still moving: need diffs "
                               "<=%.1f" % MAX_REDUCED_DIFF)
    return result


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("frames_dir")
    ap.add_argument("--json-out")
    args = ap.parse_args(argv)
    results = [check_sequence(args.frames_dir, n, k)
               for n, k in SEQUENCES.items()]
    for r in results:
        print("AUDIT-MOTION seq=%s kind=%s frames=%d diffs=%s %s%s" % (
            r["sequence"], r["kind"], r["frames"], r["diffs"],
            "PASS" if r["pass"] else "FAIL",
            (" " + r["error"]) if r.get("error") else ""))
    passed = sum(1 for r in results if r["pass"])
    print("AUDIT-MOTION SUMMARY %d/%d sequences pass" % (passed, len(results)))
    if args.json_out:
        Path(args.json_out).write_text(json.dumps(
            {"passed": passed, "total": len(results), "results": results},
            indent=1))
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    sys.exit(main())
