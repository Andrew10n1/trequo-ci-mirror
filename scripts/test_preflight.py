"""Unit tests for scripts/preflight.py (selection, full set, grouping).

Mock-step tests only: no gate subprocesses run here, so this stays fast
inside the python-tests step that preflight itself invokes.
"""
import importlib.util
import threading
import time
import unittest
from pathlib import Path

_spec = importlib.util.spec_from_file_location(
    "preflight", Path(__file__).resolve().parent / "preflight.py")
preflight = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(preflight)

# The 31 steps of the old sequential preflight-all.sh, with npm-test and
# python-tests each replaced by their two parallel shards (2026-12-25;
# same suites, union pinned by test_shard_runners.py).
OLD_31 = {
    "ci-preflight", "npm-test-a", "npm-test-b", "content-credibility",
    "npm-check",
    "npm-lint", "content-report", "content-gate",
    "python-tests-a", "python-tests-b",
    "capture-compare", "tracking-tests", "trackproto-tests", "openplay",
    "lesson-visual-scenes", "validate-decision", "validate-curriculum",
    "security-scan", "code-gates", "dead-code", "ui-dialog", "design-token",
    "duplicate-sweep", "photo-credit", "python-deps", "baseline-ratchet",
    "docs-currency", "pin-audit", "wireall", "wireall-tests",
    "node-wire-tests", "ba-overlay", "export-check",
}
ALWAYS = {s.name for s in preflight.STEPS if s.always}


def selected_names(changed):
    selected, _reasons, _unmatched = preflight.select_steps(changed)
    return {s.name for s in selected}


class FullSetTest(unittest.TestCase):
    def test_full_includes_all_31_old_steps(self):
        names = [s.name for s in preflight.STEPS]
        self.assertTrue(OLD_31.issubset(set(names)),
                        f"missing: {OLD_31 - set(names)}")

    def test_full_is_old_31_plus_verify_local_harness_only(self):
        names = {s.name for s in preflight.STEPS}
        self.assertEqual(names, OLD_31 | {"lessonvisual-harness"})
        self.assertEqual(len(preflight.STEPS), 34)

    def test_no_duplicate_step_names_or_commands(self):
        names = [s.name for s in preflight.STEPS]
        self.assertEqual(len(names), len(set(names)))
        argvs = [s.argv for s in preflight.STEPS]
        self.assertEqual(len(argvs), len(set(argvs)))

    def test_fast_subset_deduped_and_within_full(self):
        self.assertEqual(len(preflight.FAST_STEPS), 25)
        self.assertTrue(preflight.FAST_STEPS.issubset(
            {s.name for s in preflight.STEPS}))
        self.assertIn("lessonvisual-harness", preflight.FAST_STEPS)
        # Minutes-scale sweep stays out of --fast, in --full (documented).
        self.assertNotIn("duplicate-sweep", preflight.FAST_STEPS)

    def test_phases(self):
        by_name = {s.name: s for s in preflight.STEPS}
        self.assertEqual(by_name["ci-preflight"].phase, 0)
        # ba-overlay rewrites content/licence-migration.json: exclusive last.
        self.assertEqual(by_name["ba-overlay"].phase, 2)
        self.assertTrue(all(s.phase == 1 for s in preflight.STEPS
                            if s.name not in
                            {"ci-preflight", "export-check", "ba-overlay"}))


class SelectionTest(unittest.TestCase):
    def test_js_change(self):
        got = selected_names(["js/board.js"])
        self.assertTrue({"npm-test-a", "npm-test-b", "npm-check", "npm-lint",
                         "validate-curriculum", "node-wire-tests",
                         "wireall"} <= got)
        self.assertTrue(ALWAYS <= got)
        self.assertNotIn("tracking-tests", got)
        self.assertNotIn("duplicate-sweep", got)
        self.assertNotIn("ui-dialog", got)
        self.assertNotIn("python-tests-a", got)
        self.assertNotIn("python-tests-b", got)

    def test_android_java_change(self):
        got = selected_names(
            ["android/app/src/main/java/com/pitchcraft/coach/Home.java"])
        self.assertTrue({"ui-dialog", "design-token", "duplicate-sweep",
                         "dead-code", "lessonvisual-harness", "wireall",
                         "node-wire-tests"} <= got)
        self.assertNotIn("npm-test-a", got)
        self.assertNotIn("npm-test-b", got)
        self.assertNotIn("content-gate", got)

    def test_python_script_change(self):
        got = selected_names(["scripts/security_scan.py"])
        self.assertTrue({"python-tests-a", "python-tests-b", "python-deps", "npm-lint",
                         "security-scan"} <= got)
        self.assertNotIn("npm-test-a", got)
        self.assertNotIn("npm-test-b", got)
        self.assertNotIn("duplicate-sweep", got)

    def test_content_change(self):
        got = selected_names(["content/quality-review.json"])
        self.assertTrue({"content-report", "content-gate",
                         "content-credibility", "validate-curriculum",
                         "npm-test-a", "npm-test-b", "node-wire-tests"} <= got)
        self.assertNotIn("ui-dialog", got)

    def test_docs_change_is_narrow(self):
        got = selected_names(["docs/engineering/TESTING.md"])
        self.assertIn("docs-currency", got)
        self.assertNotIn("npm-test-a", got)
        self.assertNotIn("npm-test-b", got)
        self.assertNotIn("python-tests-a", got)
        self.assertNotIn("python-tests-b", got)
        self.assertEqual(got, ALWAYS | {"docs-currency"})

    def test_tracking_change_does_not_select_trackproto(self):
        got = selected_names(["tools/tracking/tracker.py"])
        self.assertIn("tracking-tests", got)
        self.assertNotIn("trackproto-tests", got)

    def test_ba_mapping_selects_overlay(self):
        got = selected_names(["docs/redesign/b-track-mapping.md"])
        self.assertIn("ba-overlay", got)
        self.assertIn("wireall", got)

    def test_global_path_selects_all(self):
        for path in ("package.json", "scripts/preflight.py",
                     ".github/workflows/ci.yml", "scripts/ci-toolchain.env"):
            self.assertEqual(selected_names([path]),
                             {s.name for s in preflight.STEPS}, path)

    def test_unmatched_path_fails_safe_to_all(self):
        selected, reasons, unmatched = preflight.select_steps(["vercel.json"])
        self.assertEqual({s.name for s in selected},
                         {s.name for s in preflight.STEPS})
        self.assertEqual(unmatched, ["vercel.json"])
        self.assertTrue(all(r.startswith("unmatched-path:")
                            for r in reasons.values()))

    def test_empty_change_runs_only_always_gates(self):
        self.assertEqual(selected_names([]), ALWAYS)
        self.assertTrue(ALWAYS)  # never a vacuous pass


def fake_step(name, phase=1, cost=1):
    return preflight.Step(name, ("true", name), cost=cost, phase=phase)


class RunnerTest(unittest.TestCase):
    def test_grouping_and_timing_with_mock_steps(self):
        # Concurrency is proven deterministically, not by a wall-clock
        # bound: all three runners must rendezvous at one barrier
        # (impossible if run sequentially -- it would time out and
        # break), then their measured intervals must overlap. A
        # wall < sequential-sum assert flakes under parallel load,
        # where scheduler delay alone exceeds the margin.
        barrier = threading.Barrier(3)
        spans = {}
        lock = threading.Lock()
        def runner(step, root, env):
            # Start before the barrier: last arrival starts by the
            # release, every end is >= release + sleep, so overlap
            # holds however the scheduler delays individual threads.
            start = time.monotonic()
            barrier.wait(timeout=30)
            time.sleep(0.02)
            with lock:
                spans[step.name] = (start, time.monotonic())
            return (1 if step.name == "bad" else 0), f"out-{step.name}\n"
        steps = [fake_step("a"), fake_step("bad"), fake_step("c")]
        results, wall = preflight.run_steps(
            steps, root=".", env={}, workers=3, runner=runner)
        self.assertEqual([r.name for r in results], ["a", "bad", "c"])
        self.assertEqual([r.status for r in results],
                         ["PASS", "FAILED", "PASS"])
        self.assertTrue(all(r.seconds >= 0.02 for r in results))
        # Parallel: every interval overlaps every other (barrier
        # release + equal sleep), and wall covers the longest step.
        starts = [s for s, _e in spans.values()]
        ends = [e for _s, e in spans.values()]
        self.assertLess(max(starts), min(ends))
        self.assertGreaterEqual(wall, max(r.seconds for r in results))
        summary = preflight.summarize(results, wall, "full", 3)
        self.assertIn("FAILED (1):", summary)
        self.assertIn("bad exit=1", summary)
        self.assertIn("out-bad", summary)
        self.assertIn("pass=2 fail=1", summary)
        self.assertIn("PREFLIGHT FAILED", summary)

    def test_identical_steps_run_once(self):
        calls = []
        def runner(step, root, env):
            calls.append(step.name)
            return 0, ""
        steps = [fake_step("a"), fake_step("a"), fake_step("b")]
        results, _wall = preflight.run_steps(
            steps, root=".", env={}, workers=2, runner=runner)
        self.assertEqual(sorted(calls), ["a", "b"])
        self.assertEqual([r.name for r in results], ["a", "b"])

    def test_fail_fast_skips_later_phases(self):
        def runner(step, root, env):
            return (1 if step.phase == 0 else 0), ""
        steps = [fake_step("first", phase=0), fake_step("pool"),
                 fake_step("last", phase=2)]
        results, _wall = preflight.run_steps(
            steps, root=".", env={}, workers=2, fail_fast=True, runner=runner)
        self.assertEqual([r.status for r in results],
                         ["FAILED", "SKIPPED", "SKIPPED"])

    def test_default_runs_everything_despite_failure(self):
        def runner(step, root, env):
            return (1 if step.phase == 0 else 0), ""
        steps = [fake_step("first", phase=0), fake_step("pool"),
                 fake_step("last", phase=2)]
        results, _wall = preflight.run_steps(
            steps, root=".", env={}, workers=2, runner=runner)
        self.assertEqual([r.status for r in results],
                         ["FAILED", "PASS", "PASS"])

    def test_exclusive_phase_runs_after_pool(self):
        order, lock = [], threading.Lock()
        def runner(step, root, env):
            with lock:
                order.append(step.name)
            return 0, ""
        steps = [fake_step("overlay", phase=2), fake_step("p1"),
                 fake_step("p2"), fake_step("prologue", phase=0)]
        preflight.run_steps(steps, root=".", env={}, workers=2, runner=runner)
        self.assertEqual(order[0], "prologue")
        self.assertEqual(order[-1], "overlay")

    def test_step_timeout_bounds_and_defaults(self):
        self.assertEqual(preflight.step_timeout({}), 600)
        self.assertEqual(preflight.step_timeout(
            {"TREQUO_PREFLIGHT_STEP_TIMEOUT": "7"}), 7)
        for bad in ("0", "-3", "soon"):
            self.assertEqual(preflight.step_timeout(
                {"TREQUO_PREFLIGHT_STEP_TIMEOUT": bad}), 600)
        # Override ceiling (lane D): env cannot unbound the cap.
        self.assertEqual(preflight.step_timeout(
            {"TREQUO_PREFLIGHT_STEP_TIMEOUT": "99999"}), 600)
        self.assertEqual(preflight.step_timeout(
            {"TREQUO_PREFLIGHT_STEP_TIMEOUT": "600"}), 600)

    def test_hung_step_times_out_as_failure_not_hang(self):
        # Real subprocess: step sleeps far past a 1s bound and spawns
        # a grandchild holding the stdout pipe (tee-stall class).
        # The runner must return promptly with exit 124 / FAILED,
        # killing the whole process group, never PASS, never hang.
        import os
        import sys
        step = preflight.Step("hung", (sys.executable, "-c",
            "import subprocess,sys,time;"
            "subprocess.Popen([sys.executable,'-c',"
            "'import time;time.sleep(60)']);"
            "print('started',flush=True);time.sleep(60)"))
        env = dict(os.environ, TREQUO_EXPECTED_BASE="x" * 40,
                   TREQUO_PREFLIGHT_STEP_TIMEOUT="1")
        t0 = time.monotonic()
        code, out = preflight._subprocess_runner(step, ".", env)
        self.assertLess(time.monotonic() - t0, 20)
        self.assertEqual(code, 124)
        self.assertIn("timed out after 1s", out)

    def test_fast_step_still_passes_with_output(self):
        import os
        import sys
        step = preflight.Step("ok", (sys.executable, "-c",
                                     "print('hello')"))
        env = dict(os.environ, TREQUO_EXPECTED_BASE="x" * 40)
        code, out = preflight._subprocess_runner(step, ".", env)
        self.assertEqual((code, out.strip()), (0, "hello"))

    def test_runner_exception_is_failure_not_crash(self):
        def runner(step, root, env):
            raise RuntimeError("boom")
        results, _wall = preflight.run_steps(
            [fake_step("a")], root=".", env={}, workers=1, runner=runner)
        self.assertEqual(results[0].status, "FAILED")
        self.assertIn("boom", results[0].output)


if __name__ == "__main__":
    unittest.main()
