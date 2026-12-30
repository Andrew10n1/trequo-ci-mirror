#!/usr/bin/env python3
"""Canonical exact-tree preflight for Trequo (one command, no weakening).

Modes
-----
--full (default)   Every fast-gate step, no skipping. This is the pre-push
                   proof: all 31 steps of the old sequential preflight-all.sh
                   plus the one verify-local.sh --fast step it did not cover
                   (lessonvisual-harness), with npm-test and python-tests
                   each split into two parallel shards (same suites, union
                   pinned by test_shard_runners.py). 34 steps total.
--changed <base>   Dev-only smart selection: steps whose declared inputs
                   intersect `git diff --name-only <base>` (worktree vs base,
                   so uncommitted edits count) plus untracked files, plus the
                   cheap repo-wide "always" gates. A changed path that no
                   step claims, or a global config path (package.json, CI
                   config, this script, ...), selects ALL steps: selection
                   fails safe, never silently narrower. A --changed pass is
                   NOT pre-push evidence; run --full before pushing.
--fast             The old verify-local.sh --fast step set, deduplicated
                   (23 steps; duplicate-sweep stays excluded there because
                   it is minutes-scale -- it is in --full). Dev subset only.
--only a,b,c       Exactly the named steps (debugging).

Speed comes only from parallelism, scheduling, dedupe and selection:
  * phase 0: ci-preflight (+ export-check) run serially first -- sub-second
    exact-candidate validation, so a wrong tree fails before the pool starts;
  * phase 1: independent steps in a bounded thread pool (subprocesses release
    the GIL), submitted longest-expected-first so an expensive step never
    becomes a serial tail; failures are printed as they complete;
  * phase 2: ba-overlay runs exclusively last because it rewrites
    content/licence-migration.json in-tree and must not race steps that
    read that file (node-wire-tests).
Measured 2026-12-25 on this tree: sequential step-sum 240s, of which
duplicate-sweep alone is 128s -- it is the critical path, so it is
scheduled first and the pool stays small (this VM has a 1.5-CPU quota
behind 4 visible cores: wall was 219s at 6 workers, 215s at 4, 191s at 2,
vs 238s for the old 31-step sequential script). On unquota'd cores the
128s critical path bounds --full regardless of workers, so the default
pool is 3 (duplicate-sweep + two others; the remaining ~112s of steps
fit beside it). Further full-mode speed requires parallelising
duplicate_sweep.py itself, not fewer checks.
No cross-run result cache: several gates scan the whole tree, so an input
hash that provably covers a step's inputs is not available; a stale PASS
would be weakening. The only cache is within-run dedupe of identical steps.
--fail-fast cancels not-yet-started steps after the first failure; the
default runs every selected step and prints a grouped failure summary
(same failure visibility as the old sequential script).

Exit 0 iff every selected step passed. --json [PATH] writes a machine
report (PATH omitted or "-" = stdout, JSON only).
"""
import argparse
import fnmatch
import json
import os
import signal
import subprocess
import sys
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


@dataclass(frozen=True)
class Step:
    name: str
    argv: tuple
    cost: int = 1                 # 1 cheap .. 5 expensive (scheduling hint)
    inputs: tuple = ()            # path prefixes / globs this step reads
    always: bool = False          # repo-wide cheap gate: run in --changed too
    phase: int = 1                # 0 serial first, 1 pool, 2 exclusive last


# The 31 preflight-all.sh steps, commands verbatim, in canonical order,
# plus lessonvisual-harness (the only verify-local.sh --fast step not
# already covered; verify-local's other fast steps are duplicates of
# steps below, and its full-mode diff-check is inside ci-preflight).
STEPS = (
    Step("ci-preflight", ("bash", "scripts/ci-preflight.sh"), cost=1, phase=0,
         always=True,
         inputs=("scripts/ci-preflight.sh", "scripts/ci-toolchain.env",
                 ".github/", ".semaphore/", ".circleci/")),
    # npm-test sharded 2026-12-25: was 28.6s serial critical path.
    # Both shards partition the same auto-discovered file list
    # (run_js_tests.js --shard); union/disjoint pinned in
    # test_shard_runners.py. `npm test` itself still runs everything.
    Step("npm-test-a", ("node", "scripts/run_js_tests.js", "--shard", "0/2"),
         cost=4,
         inputs=("js/", "api/", "tests/", "tools/", "content/", "cloudflare/",
                 "scripts/run_js_tests.js", "package.json")),
    Step("npm-test-b", ("node", "scripts/run_js_tests.js", "--shard", "1/2"),
         cost=4,
         inputs=("js/", "api/", "tests/", "tools/", "content/", "cloudflare/",
                 "scripts/run_js_tests.js", "package.json")),
    Step("content-credibility", ("npm", "run", "content:credibility:test"), cost=1,
         inputs=("content/", "tests/content-rights-gate.test.js",
                 "tests/content-credibility-report.test.js",
                 "tools/content-credibility-report.js", "js/tracks")),
    Step("npm-check", ("npm", "run", "check"), cost=2,
         inputs=("js/", "api/", "tools/", "cloudflare/", "scripts/coachk-golden-run.js")),
    Step("npm-lint", ("npm", "run", "lint"), cost=4,
         inputs=("api/", "js/", "tools/", "tests/", "scripts/", "cloudflare/",
                 "tool/", "android/screenshots/")),
    Step("content-report", ("npm", "run", "content:report"), cost=1,
         inputs=("content/", "js/tracks", "tools/check-content-quality.js")),
    Step("content-gate", ("npm", "run", "content:gate"), cost=1,
         inputs=("content/", "js/tracks", "tools/check-content-quality.js",
                 "tools/check-honesty-coverage.js", "tools/build-honesty-labels.js",
                 "tools/content-credibility-report.js",
                 "android/app/src/main/assets/curriculum.json",
                 "android/app/src/main/java/com/pitchcraft/coach/CurriculumContentOverlay.java")),
    # python-tests sharded 2026-12-25: was 33.3s serial critical path,
    # the longest step. Same discovered modules, LPT partition
    # (run_python_tests_shard.py); union/disjoint pinned in
    # test_shard_runners.py.
    Step("python-tests-a",
         ("python3", "scripts/run_python_tests_shard.py", "--shard", "0/2"),
         cost=3, inputs=("scripts/", "tools/")),
    Step("python-tests-b",
         ("python3", "scripts/run_python_tests_shard.py", "--shard", "1/2"),
         cost=3, inputs=("scripts/", "tools/")),
    Step("capture-compare",
         ("bash", "-c", "cd scripts/capture-compare && python3 -m unittest test_capture_compare"),
         cost=2, inputs=("scripts/capture-compare/", "scripts/visual_compare.py",
                         "scripts/test_visual_compare.py", "android/visual-baselines/")),
    Step("tracking-tests",
         ("python3", "-m", "unittest", "discover", "-s", "tools/tracking/tests",
          "-p", "test_tracking.py"),
         cost=2, inputs=("tools/tracking/", "tracker-qa/")),
    Step("trackproto-tests",
         ("python3", "-m", "unittest", "discover", "-s", "tools/tracker-prototype",
          "-p", "test_trackproto.py"),
         cost=2, inputs=("tools/tracker-prototype/",)),
    Step("openplay", ("python3", "tools/openplay-import.test.py"), cost=1,
         inputs=("tools/openplay-import.test.py", "tools/openplay", "js/match")),
    Step("lesson-visual-scenes", ("python3", "tools/check-lesson-visual-scenes.py"),
         cost=2, inputs=("js/", "content/", "tools/check-lesson-visual-scenes.py",
                         "android/app/src/main/java/com/pitchcraft/coach/lessonvisual/",
                         "renders/")),
    Step("validate-decision", ("node", "tools/validate-decision-scenarios.js"), cost=1,
         inputs=("js/decision", "tools/validate-decision-scenarios.js", "content/")),
    Step("validate-curriculum", ("node", "tools/validate-curriculum.js"), cost=2,
         inputs=("js/", "content/", "tools/validate-curriculum.js",
                 "android/app/src/main/assets/")),
    Step("security-scan", ("python3", "scripts/security_scan.py"), cost=3, always=True,
         inputs=("scripts/security_scan.py", ".gitignore")),
    Step("code-gates", ("python3", "tools/check-code-gates.py", "."), cost=2,
         always=True, inputs=("tools/check-code-gates.py", "android/", "js/")),
    Step("dead-code", ("python3", "tools/dead-code-gate.py", "."), cost=2,
         inputs=("tools/dead-code-gate.py", "android/", "js/", "scripts/", "tools/")),
    Step("ui-dialog",
         ("python3", "scripts/ui_dialog_gate.py",
          "android/app/src/main/java/com/pitchcraft/coach"),
         cost=2, inputs=("android/app/src/main/java/", "scripts/ui_dialog_gate.py",
                         "scripts/ui_dialog_baseline.json")),
    Step("design-token", ("python3", "scripts/design_token_gate.py"), cost=2,
         inputs=("android/", "scripts/design_token_gate.py",
                 "scripts/design_token_baseline.json")),
    Step("duplicate-sweep",
         ("python3", "scripts/duplicate_sweep.py", "--root",
          "android/app/src/main/java", "--baseline", "scripts/duplicate_baseline.json"),
         cost=5, inputs=("android/app/src/main/java/", "scripts/duplicate_sweep.py",
                         "scripts/duplicate_baseline.json")),
    Step("photo-credit", ("python3", "scripts/photo_credit_check.py"), cost=1,
         inputs=("android/", "content/", "brand/", "public/", "renders/",
                 "scripts/photo_credit_check.py")),
    Step("python-deps", ("python3", "scripts/check_python_deps.py"), cost=1,
         inputs=("scripts/", "tools/", "scripts/requirements.txt")),
    Step("baseline-ratchet", ("python3", "scripts/baseline_ratchet.py", "{base}"),
         cost=1, always=True, inputs=("scripts/baseline_ratchet.py",)),
    Step("docs-currency", ("python3", "scripts/docs_currency_gate.py"), cost=1,
         always=True, inputs=("docs/", "reports/", "*.md",
                              "scripts/docs_currency_gate.py")),
    Step("pin-audit", ("python3", "scripts/pin_audit.py"), cost=1, always=True,
         inputs=("scripts/pin_audit.py", "scripts/ci-toolchain.env",
                 "android/", ".github/", ".semaphore/")),
    Step("wireall", ("python3", "scripts/check_wireall_gates.py", "."), cost=1,
         inputs=("android/", "js/", "content/", "docs/redesign/",
                 "scripts/check_wireall_gates.py")),
    Step("wireall-tests",
         ("python3", "-m", "unittest", "scripts.test_wireall_w6_gates"), cost=2,
         inputs=("scripts/test_wireall_w6_gates.py", "scripts/check_wireall_gates.py",
                 "android/", "js/", "content/")),
    Step("node-wire-tests",
         ("node", "--test", "tests/premium-pathways.test.js",
          "tests/data-depth-wire.test.js", "tests/djugend-wireall.test.js",
          "tests/djugend-laneF.test.js", "tests/djugend-approval-qa.test.js",
          "tests/content-indexes.test.js", "tests/content-gaps.test.js",
          "tests/licence-migration.test.js",
          "tests/artefact-lesson-links.test.js"),
         cost=1, inputs=("tests/", "js/", "content/", "android/", "tools/")),
    Step("ba-overlay",
         ("bash", "-c",
          "if [ -f docs/redesign/b-track-mapping.md ] && "
          "[ -f docs/redesign/a-track-mapping.md ]; then "
          "node tools/build-licence-migration.js && "
          "git diff --exit-code -- content/licence-migration.json; "
          "elif [ -f docs/redesign/b-track-mapping.md ] || "
          "[ -f docs/redesign/a-track-mapping.md ]; then echo only-one; exit 1; "
          "else echo \"B/A absent overlay no-op\"; fi"),
         cost=1, phase=2,  # rewrites content/licence-migration.json: exclusive
         inputs=("docs/redesign/b-track-mapping.md",
                 "docs/redesign/a-track-mapping.md",
                 "content/licence-migration.json",
                 "tools/build-licence-migration.js", "tools/licence-migration")),
    Step("export-check", ("node", "--check", "tools/export-curriculum.js"),
         cost=1, phase=0, inputs=("tools/export-curriculum.js",)),
    # verify-local.sh --fast only (not in preflight-all.sh): pure-Java lesson
    # visual harness + forbidden-tech grep over android main sources.
    Step("lessonvisual-harness", ("bash", "android/run-tests.sh"), cost=2,
         inputs=("android/run-tests.sh", "android/app/src/main/java/",
                 "android/app/src/test/java/com/pitchcraft/coach/lessonvisual/")),
)

# Old verify-local.sh --fast set, deduplicated (it listed tracking-tests,
# trackproto-tests, openplay, lesson-visual-scenes, validate-*, pin-audit,
# code-gates and wireall twice, the second copy via an undefined `step`).
FAST_STEPS = frozenset({
    "npm-test-a", "npm-test-b", "npm-lint", "npm-check",
    "tracking-tests", "trackproto-tests",
    "openplay", "lesson-visual-scenes", "validate-decision",
    "validate-curriculum", "pin-audit", "code-gates", "lessonvisual-harness",
    "python-tests-a", "python-tests-b", "capture-compare", "ui-dialog", "dead-code",
    "security-scan", "design-token", "photo-credit", "python-deps",
    "docs-currency", "wireall", "content-gate",
})

# Changing any of these can affect every step: select all.
GLOBAL_PATTERNS = (
    "package.json", "package-lock.json", "scripts/preflight.py",
    "scripts/verify-local.sh", "scripts/ci-preflight.sh",
    "scripts/ci-toolchain.env", ".github/", ".semaphore/", ".circleci/",
    ".githooks/", ".devcontainer/", ".mlai/",
)


def _matches(pattern, path):
    if pattern.endswith("/"):
        return path.startswith(pattern)
    if "*" in pattern:
        return fnmatch.fnmatch(path, pattern)
    return path == pattern or path.startswith(pattern)


def select_steps(changed, steps=STEPS):
    """Smart selection. Returns (selected, reasons, unmatched).

    Fail-safe: a global path or a path no step claims selects every step.
    """
    changed = [p for p in changed if p]
    global_hits = [p for p in changed
                   if any(_matches(g, p) for g in GLOBAL_PATTERNS)]
    if global_hits:
        return list(steps), {s.name: "global:" + global_hits[0] for s in steps}, []
    claimed = {p: [s.name for s in steps
                   if any(_matches(i, p) for i in s.inputs)] for p in changed}
    unmatched = [p for p in changed if not claimed[p]]
    if unmatched:
        return (list(steps),
                {s.name: "unmatched-path:" + unmatched[0] for s in steps},
                unmatched)
    reasons = {}
    for s in steps:
        if s.always:
            reasons[s.name] = "always"
    for path, names in claimed.items():
        for name in names:
            reasons.setdefault(name, "changed:" + path)
    return [s for s in steps if s.name in reasons], reasons, []


@dataclass
class Result:
    name: str
    code: int = None          # None = skipped (fail-fast)
    seconds: float = 0.0
    output: str = ""

    @property
    def status(self):
        if self.code is None:
            return "SKIPPED"
        return "PASS" if self.code == 0 else "FAILED"


def step_timeout(env):
    """Per-step wall bound in seconds (default 600).

    Every step was unbounded: one hung gate (deadlock, stuck child
    holding the stdout pipe -- the same hang class as the emulator
    tee stall, 6fd8a2ad) hung fast-gates/pre-push proof forever
    instead of failing. 600s is >4x the slowest step ever measured
    here (duplicate-sweep 128s pre-shard/cache; now ~5s), so no
    legit step is cut; a timeout is a FAILED step (exit 124),
    never a pass. TREQUO_PREFLIGHT_STEP_TIMEOUT overrides (tests
    use a tiny value) but is clamped to at most 600 (2026-12-26
    lane D: an unclamped env value could silently unbound the
    cap); a non-positive/garbage value falls back to 600.
    """
    try:
        value = int(env.get("TREQUO_PREFLIGHT_STEP_TIMEOUT", ""))
    except (TypeError, ValueError):
        return 600
    return min(value, 600) if value > 0 else 600


def _subprocess_runner(step, root, env):
    argv = [a.replace("{base}", env["TREQUO_EXPECTED_BASE"]) for a in step.argv]
    # Own session/process group: on timeout the whole group dies, so
    # grandchildren (node --test children, daemons) cannot keep the
    # stdout pipe open and block communicate() past the bound.
    proc = subprocess.Popen(argv, cwd=root, env=env,
                            stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True,
                            errors="replace", start_new_session=True)
    try:
        out, _ = proc.communicate(timeout=step_timeout(env))
        return proc.returncode, out or ""
    except subprocess.TimeoutExpired as expired:
        out = expired.output or ""
        for sig, grace in ((signal.SIGTERM, 5), (signal.SIGKILL, 5)):
            try:
                os.killpg(proc.pid, sig)
            except (ProcessLookupError, PermissionError):
                break
            try:
                out, _ = proc.communicate(timeout=grace)
                break
            except subprocess.TimeoutExpired:
                pass
        return 124, ((out or "") + f"\npreflight: step {step.name} "
                     f"timed out after {step_timeout(env)}s "
                     f"(process group killed)\n")


def run_steps(steps, root, env, workers=6, fail_fast=False,
              runner=_subprocess_runner, on_done=None):
    """Run steps phase by phase; pool phase longest-expected-first.

    Identical steps (same name+argv) run once; later copies reuse the
    result (within-run dedupe only -- see module docstring).
    Returns (results in canonical step order, wall_seconds).
    """
    started = time.monotonic()
    unique, seen = [], set()
    for s in steps:
        if (s.name, s.argv) not in seen:
            seen.add((s.name, s.argv))
            unique.append(s)
    results = {}
    failed = False

    def run_one(step):
        t0 = time.monotonic()
        try:
            code, output = runner(step, root, env)
        except Exception as exc:  # runner itself blew up: that is a failure
            code, output = 1, f"preflight runner error: {exc!r}"
        result = Result(step.name, code, time.monotonic() - t0, output)
        results[step.name] = result
        if on_done:
            on_done(result)
        return result

    for phase in (0, 1, 2):
        todo = [s for s in unique if s.phase == phase]
        if phase == 1:
            todo.sort(key=lambda s: (-s.cost, s.name))
        if failed and fail_fast:
            for s in todo:
                results[s.name] = Result(s.name)
            continue
        if phase == 1 and workers > 1 and len(todo) > 1:
            with ThreadPoolExecutor(max_workers=min(workers, len(todo))) as pool:
                futures = {pool.submit(run_one, s): s for s in todo}
                for fut in as_completed(futures):
                    if fut.result().code != 0:
                        failed = True
                        if fail_fast:
                            for other, step in futures.items():
                                if other.cancel():
                                    results[step.name] = Result(step.name)
        else:
            for s in todo:
                if failed and fail_fast:
                    results[s.name] = Result(s.name)
                    continue
                if run_one(s).code != 0:
                    failed = True
    ordered = [results[s.name] for s in unique]
    return ordered, time.monotonic() - started


def failure_lines(output):
    """Diagnostic lines for a failed step: unittest FAIL:/ERROR: names and
    verdict lines first (they sit mid-output, buried under test stdout),
    then the output tail."""
    lines = output.rstrip().splitlines()
    picked = [l for l in lines if l.startswith(("FAIL:", "ERROR:"))
              or l.startswith(("Ran ", "FAILED", "OK"))]
    return picked[-20:] + lines[-12:]


def summarize(results, wall, mode, selected_count):
    """Grouped human summary: passes counted, failures grouped with tails."""
    passed = [r for r in results if r.status == "PASS"]
    failed = [r for r in results if r.status == "FAILED"]
    skipped = [r for r in results if r.status == "SKIPPED"]
    lines = []
    if failed:
        lines.append(f"FAILED ({len(failed)}):")
        for r in failed:
            lines.append(f"  {r.name} exit={r.code} ({r.seconds:.2f}s)")
            for tail in failure_lines(r.output):
                lines.append(f"    {tail}")
    if skipped:
        lines.append("SKIPPED (fail-fast): " + ", ".join(r.name for r in skipped))
    step_seconds = sum(r.seconds for r in results)
    lines.append(
        f"preflight mode={mode} steps={selected_count} pass={len(passed)} "
        f"fail={len(failed)} skipped={len(skipped)} "
        f"wall={wall:.2f}s step-sum={step_seconds:.2f}s "
        f"parallelism={step_seconds / wall if wall else 0:.2f}x")
    lines.append("PREFLIGHT PASSED" if not failed and not skipped
                 else "PREFLIGHT FAILED")
    return "\n".join(lines)


def default_workers():
    """Pool size: env override, else cgroup CPU quota, else 2.

    Visible cores lie under a quota (this VM: 4 cores, 1.5-CPU quota,
    cpu.max unreadable in its cgroup namespace). Measured curve:
    w2=191.5s best, w3~210s, w4=215s, w6=219s, so the unreadable-
    quota fallback is 2, not 3. duplicate-sweep is no longer the
    critical path (sharded+cached, ~5s), so re-measure before raising.
    """
    env = os.environ.get("TREQUO_PREFLIGHT_WORKERS")
    if env:
        try:
            return max(1, min(16, int(env)))
        except ValueError:
            pass
    try:
        quota, period = Path("/sys/fs/cgroup/cpu.max").read_text().split()
        if quota != "max":
            return max(1, min(8, round(int(quota) / int(period))))
    except Exception:
        pass
    return max(1, min(2, os.cpu_count() or 2))


def git(root, *args):
    return subprocess.run(["git", "-C", str(root), *args],
                          stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                          text=True, errors="replace", timeout=120)


def changed_paths(root, base):
    diff = git(root, "diff", "--name-only", base)
    if diff.returncode != 0:
        raise SystemExit(f"preflight: git diff --name-only {base} failed: "
                         f"{diff.stderr.strip()}")
    untracked = git(root, "ls-files", "--others", "--exclude-standard")
    paths = diff.stdout.splitlines() + untracked.stdout.splitlines()
    return sorted({p.strip() for p in paths if p.strip()})


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--full", action="store_true",
                      help="all steps, no skipping (default; pre-push proof)")
    mode.add_argument("--changed", metavar="BASE",
                      help="dev smart selection vs BASE (not pre-push evidence)")
    mode.add_argument("--fast", action="store_true",
                      help="old verify-local --fast subset (dev only)")
    mode.add_argument("--only", metavar="A,B,C", help="exactly these steps")
    parser.add_argument("--base", metavar="SHA",
                        help="expected base SHA (default: env or HEAD^)")
    parser.add_argument("--workers", type=int, default=default_workers(),
                        help="bounded pool size (default: TREQUO_PREFLIGHT_WORKERS, "
                             "else CPU quota if readable, else 2)")
    parser.add_argument("--fail-fast", action="store_true",
                        help="cancel not-yet-started steps after first failure")
    parser.add_argument("--json", nargs="?", const="-", metavar="PATH",
                        help="write JSON report to PATH (default stdout)")
    parser.add_argument("--list", action="store_true", help="list steps, exit")
    parser.add_argument("--root", default=str(ROOT), help=argparse.SUPPRESS)
    args = parser.parse_args(argv)
    root = Path(args.root).resolve()

    if args.list:
        for s in STEPS:
            print(f"{s.name}\tphase={s.phase} cost={s.cost}"
                  f"{' always' if s.always else ''}"
                  f"{' fast' if s.name in FAST_STEPS else ''}\t"
                  + " ".join(s.argv))
        print(f"{len(STEPS)} steps ({len(FAST_STEPS)} in --fast)")
        return 0

    head = git(root, "rev-parse", "HEAD").stdout.strip()
    base_ref = (args.changed or args.base
                or os.environ.get("TREQUO_EXPECTED_BASE") or "HEAD^")
    # ci-preflight/baseline-ratchet require a full SHA, so resolve refs
    # like HEAD or a branch name before handing the base to any step.
    base = git(root, "rev-parse", f"{base_ref}^{{commit}}").stdout.strip()
    if not base:
        parser.error(f"cannot resolve base ref: {base_ref}")
    env = dict(os.environ)
    env["COACH_LIVE_TESTS"] = "0"
    env.setdefault("TREQUO_EXPECTED_SHA", head)
    env["TREQUO_EXPECTED_BASE"] = base

    changed, reasons, unmatched = [], {}, []
    if args.changed:
        mode_name = "changed"
        changed = changed_paths(root, args.changed)
        selected, reasons, unmatched = select_steps(changed)
    elif args.fast:
        mode_name = "fast"
        selected = [s for s in STEPS if s.name in FAST_STEPS]
    elif args.only:
        mode_name = "only"
        wanted = [n.strip() for n in args.only.split(",") if n.strip()]
        by_name = {s.name: s for s in STEPS}
        unknown = [n for n in wanted if n not in by_name]
        if unknown:
            parser.error(f"unknown step(s): {', '.join(unknown)} (see --list)")
        selected = [by_name[n] for n in wanted]
    else:
        mode_name = "full"
        selected = list(STEPS)

    json_stdout = args.json == "-"
    if not json_stdout:
        print(f"candidate {head} base {base} mode={mode_name} "
              f"steps={len(selected)}/{len(STEPS)} workers={args.workers}")
        if args.changed:
            print(f"changed paths vs {args.changed}: {len(changed)}"
                  + (f"; unmatched (selecting all): {unmatched}" if unmatched
                     else "")
                  + " -- dev selection, NOT pre-push evidence; "
                    "run --full before pushing")
        if args.fast:
            print("fast subset -- NOT exact-candidate/pre-push evidence; "
                  "run --full before pushing")

    def on_done(result):
        if not json_stdout:
            print(f"{result.name} {result.status} ({result.seconds:.2f}s)",
                  flush=True)

    results, wall = run_steps(selected, root, env, workers=args.workers,
                              fail_fast=args.fail_fast, on_done=on_done)
    failed = [r for r in results if r.status != "PASS"]
    report = {
        "mode": mode_name, "head": head, "base": base,
        "changed": changed, "unmatched": unmatched, "reasons": reasons,
        "workers": args.workers, "wall_seconds": round(wall, 3),
        "step_seconds": round(sum(r.seconds for r in results), 3),
        "pass": sum(1 for r in results if r.status == "PASS"),
        "fail": sum(1 for r in results if r.status == "FAILED"),
        "skipped": sum(1 for r in results if r.status == "SKIPPED"),
        "steps": [{"name": r.name, "status": r.status, "code": r.code,
                   "seconds": round(r.seconds, 3),
                   **({"output_tail": failure_lines(r.output)}
                      if r.status != "PASS" else {})} for r in results],
    }
    if args.json:
        text = json.dumps(report, indent=2)
        if json_stdout:
            print(text)
        else:
            Path(args.json).write_text(text + "\n", encoding="utf-8")
            print(f"json report: {args.json}")
    if not json_stdout:
        print(summarize(results, wall, mode_name, len(selected)))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
