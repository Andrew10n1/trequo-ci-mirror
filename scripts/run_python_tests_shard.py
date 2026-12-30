#!/usr/bin/env python3
"""Shard runner for the scripts/ python test suite (speed, no weakening).

`python3 -m unittest discover -s scripts -p 'test_*.py'` is serial and was
the preflight critical path (33.3s of a 55.8s wall, measured 2026-12-25).
This runner partitions the SAME discovered modules into N shards so
preflight can run them as parallel steps. Coverage is identical by
construction and pinned by scripts/test_shard_runners.py:

  * discovery is the same glob (scripts/test_*.py), sorted;
  * partition is deterministic LPT by measured module weight (seconds,
    2026-12-25 standalone timings below; unknown modules fall back to
    file-size proxy) -- weights are a scheduling hint only, discovery
    and coverage never depend on them;
  * every module lands in exactly one shard (union == discovery, disjoint);
  * a new test_*.py is picked up automatically -- there is no hand list
    that can silently drop it (the failure mode run_js_tests.js fixed
    for JS, avoided here from the start);
  * zero discovered modules, or an empty shard, exits 2 (fail closed,
    never a vacuous PASS).

Usage:
  run_python_tests_shard.py --shard 0/2     run shard 0 of 2
  run_python_tests_shard.py --shard 0/2 --list   print modules, run nothing
  run_python_tests_shard.py                 run everything (== discover)
"""
import argparse
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPTS = ROOT / "scripts"

# Standalone module runtimes measured 2026-12-25 (scheduling hint only).
# test_full_run dominates; size alone mis-balanced shards 3.6s vs 15.5s
# in the first preflight run, hence weights. Refresh when a module's
# runtime changes materially; a stale weight only unbalances shards.
WEIGHTS = {
    "test_full_run": 5.5, "test_rebaseline_visual": 2.2,
    "test_render_contact_sheet": 1.9, "test_merge_train": 1.6,
    "test_shard_runners": 0.6, "test_wireall_w6_gates": 0.6,
    "test_pitch_replay_clip": 0.6, "test_visual_compare": 0.5,
    "test_laneF_static_gates": 0.5,
}


def discover_modules(scripts_dir=SCRIPTS):
    """Module names for scripts/test_*.py, sorted (discover's pattern)."""
    return sorted(p.stem for p in Path(scripts_dir).glob("test_*.py"))


def partition(modules, shards, size_of):
    """Deterministic LPT partition: largest module into lightest shard.

    Ties break by module name / shard index, so the result depends only
    on (names, sizes, shard count) -- reproducible in tests and CI.
    """
    if shards < 1:
        raise ValueError("shards must be >= 1")
    buckets = [[] for _ in range(shards)]
    loads = [0] * shards
    for name in sorted(modules, key=lambda n: (-size_of(n), n)):
        i = min(range(shards), key=lambda k: (loads[k], k))
        buckets[i].append(name)
        loads[i] += size_of(name)
    return [sorted(b) for b in buckets]


def shard_modules(index, total, scripts_dir=SCRIPTS):
    modules = discover_modules(scripts_dir)
    if not modules:
        raise SystemExit("run_python_tests_shard: no test_*.py discovered "
                         f"in {scripts_dir}; refusing to pass")
    if not 0 <= index < total:
        raise SystemExit(f"run_python_tests_shard: shard {index}/{total} "
                         "out of range")
    def weight(m):
        if m in WEIGHTS:
            return WEIGHTS[m]
        return max(0.1, (Path(scripts_dir) / f"{m}.py").stat().st_size
                   / 20000)
    picked = partition(modules, total, weight)[index]
    if not picked:
        raise SystemExit(f"run_python_tests_shard: shard {index}/{total} "
                         "is empty; refusing to pass")
    return picked, modules


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--shard", metavar="I/N", default="0/1",
                        help="shard index/total (default 0/1 = everything)")
    parser.add_argument("--list", action="store_true",
                        help="print shard modules and exit (run nothing)")
    args = parser.parse_args(argv)
    try:
        index, total = (int(x) for x in args.shard.split("/"))
    except ValueError:
        parser.error(f"--shard must be I/N, got {args.shard!r}")
    picked, modules = shard_modules(index, total)
    print(f"python-tests shard {index}/{total}: {len(picked)} of "
          f"{len(modules)} modules: {', '.join(picked)}", flush=True)
    if args.list:
        return 0
    # Load exactly like `unittest discover -s scripts`: scripts/ on
    # sys.path, top-level module names. Loading as scripts.<name>
    # breaks sibling imports (from ai_dev_agent import ...) and only
    # appeared to work when an earlier module had mutated sys.path.
    for entry in (str(SCRIPTS), str(ROOT)):
        if entry not in sys.path:
            sys.path.insert(0, entry)
    loader = unittest.TestLoader()
    suite = unittest.TestSuite()
    for name in picked:
        suite.addTests(loader.loadTestsFromName(name))
    result = unittest.TextTestRunner(verbosity=1).run(suite)
    print(f"python-tests shard {index}/{total}: ran "
          f"{result.testsRun} tests")
    return 0 if result.wasSuccessful() else 1


if __name__ == "__main__":
    sys.exit(main())
