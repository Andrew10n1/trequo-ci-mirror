#!/usr/bin/env python3
"""Merge-train automation for patch lanes (speed, no quality weakening).

Problem (2026-12-25): ~20 parallel lanes each deliver a patch; the
integrator assembled them serially by hand, re-running full preflight
per patch and discovering overlaps/conflicts one at a time. The cloud
proof cycle then paid 9-11 min per fix-per-run push. This tool makes
assembly mechanical and auditable; it does NOT push, does NOT run
preflight, and does NOT weaken any gate -- the integrator still runs
canonical full preflight on the exact cumulative candidate tree and
one Semaphore proof per train (push lock unchanged).

Usage:
  merge_train.py plan PATCH...            manifest + disjoint batches
  merge_train.py apply --tree DIR PATCH...  apply to a clean git tree

plan prints, per patch: touched files, patch-id (git patch-id --stable,
dedupes resubmits of the same change), and greedy batches of patches
with pairwise-disjoint touched-file sets (batch members cannot conflict
with each other; overlapping patches land in later batches, in order).
Duplicate patch-ids are flagged, never silently applied twice.

apply refuses a dirty tree, applies batches in order with
`git apply --3way` (uses blob ids in the patch index lines, so a patch
based on an older main still merges where context moved), and stops at
the first failure naming the patch -- no partial silent train: patches
already applied stay applied (listed), the failed one and everything
after it do not. Enable rerere once in the integrator tree
(`git config rerere.enabled true`) so repeat conflicts auto-resolve;
this tool never edits git config itself.

Exit: 0 ok, 1 apply failure / duplicates in apply, 2 usage/input error.
"""
import argparse
import re
import subprocess
import sys
from pathlib import Path

DIFF_RE = re.compile(r"^diff --git a/(.*?) b/(.*?)$", re.M)


def touched_files(patch_text):
    files = []
    for _a, b in DIFF_RE.findall(patch_text):
        if b not in files:
            files.append(b)
    return files


def patch_id(patch_path):
    """git patch-id --stable, or None if the patch has no diff hunks."""
    with open(patch_path, "rb") as fh:
        proc = subprocess.run(["git", "patch-id", "--stable"],
                              stdin=fh, stdout=subprocess.PIPE,
                              stderr=subprocess.PIPE)
    out = proc.stdout.decode().split()
    return out[0] if proc.returncode == 0 and out else None


class Patch:
    def __init__(self, path):
        self.path = Path(path)
        self.text = self.path.read_text(encoding="utf-8", errors="replace")
        self.files = touched_files(self.text)
        self.pid = patch_id(self.path)


def load_patches(paths):
    patches = []
    for path in paths:
        if not Path(path).is_file():
            raise SystemExit(f"merge_train: no such patch: {path}")
        patch = Patch(path)
        if not patch.files:
            raise SystemExit(f"merge_train: {path} touches no files "
                             "(not a git patch?); refusing")
        patches.append(patch)
    return patches


def duplicates(patches):
    seen, dupes = {}, []
    for patch in patches:
        if patch.pid and patch.pid in seen:
            dupes.append((patch, seen[patch.pid]))
        elif patch.pid:
            seen[patch.pid] = patch
    return dupes


def batches(patches):
    """Greedy disjoint batches, input order preserved within/across.

    A patch joins the earliest batch whose touched files are disjoint
    from its own; otherwise it starts a new batch. Deterministic.
    """
    result, used = [], []
    for patch in patches:
        files = set(patch.files)
        for i, taken in enumerate(used):
            if files.isdisjoint(taken):
                result[i].append(patch)
                used[i] |= files
                break
        else:
            result.append([patch])
            used.append(set(files))
    return result


def cmd_plan(patches):
    for patch in patches:
        print(f"{patch.path}  patch-id={patch.pid or 'none'}  "
              f"files={len(patch.files)}")
        for name in patch.files:
            print(f"    {name}")
    for patch, first in duplicates(patches):
        print(f"DUPLICATE: {patch.path} has same patch-id as "
              f"{first.path}; drop one before apply")
    for i, batch in enumerate(batches(patches)):
        names = ", ".join(str(p.path) for p in batch)
        overlap_free = "disjoint" if len(batch) > 1 else "single"
        print(f"batch {i + 1} ({overlap_free}): {names}")
    print("next: apply to a clean tree, ONE full preflight on the exact "
          "cumulative candidate, one push, one Semaphore proof")
    return 0


def git(tree, *args):
    return subprocess.run(["git", "-C", str(tree), *args],
                          stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                          text=True, errors="replace")


def cmd_apply(patches, tree):
    tree = Path(tree)
    if git(tree, "rev-parse", "--git-dir").returncode != 0:
        print(f"merge_train: {tree} is not a git tree", file=sys.stderr)
        return 2
    dirty = git(tree, "status", "--porcelain").stdout.strip()
    if dirty:
        print(f"merge_train: {tree} is dirty; refusing to apply onto "
              f"uncommitted work:\n{dirty}", file=sys.stderr)
        return 2
    dupes = duplicates(patches)
    if dupes:
        for patch, first in dupes:
            print(f"merge_train: duplicate patch-id: {patch.path} == "
                  f"{first.path}; drop one", file=sys.stderr)
        return 1
    applied = []
    for i, batch in enumerate(batches(patches)):
        for patch in batch:
            proc = git(tree, "apply", "--3way", str(patch.path.resolve()))
            if proc.returncode != 0:
                print(f"merge_train: FAILED applying {patch.path} "
                      f"(batch {i + 1}):\n{proc.stderr.strip()}",
                      file=sys.stderr)
                print(f"applied before failure: "
                      f"{[str(p.path) for p in applied]}; "
                      "failed + later patches NOT applied. Fix/rebase "
                      "that patch, re-run plan, resume with the rest.",
                      file=sys.stderr)
                return 1
            applied.append(patch)
            print(f"applied {patch.path} ({len(patch.files)} files)")
    changed = git(tree, "status", "--porcelain").stdout.strip()
    print(f"merge_train: {len(applied)} patches applied; tree changes:")
    print(changed or "(none -- patches were already in the tree?)")
    print("next: ONE full preflight on this exact tree, then one push "
          "(push lock), then Semaphore proof. This tool does not push.")
    return 0


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    sub = parser.add_subparsers(dest="cmd", required=True)
    plan = sub.add_parser("plan", help="manifest + disjoint batches")
    plan.add_argument("patches", nargs="+")
    apply = sub.add_parser("apply", help="apply to a clean git tree")
    apply.add_argument("--tree", required=True)
    apply.add_argument("patches", nargs="+")
    args = parser.parse_args(argv)
    patches = load_patches(args.patches)
    if args.cmd == "plan":
        return cmd_plan(patches)
    return cmd_apply(patches, args.tree)


if __name__ == "__main__":
    sys.exit(main())
