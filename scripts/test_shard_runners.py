"""Shard runners must cover exactly the unsharded suites (no weakening).

npm-test / python-tests were the preflight critical path; sharding is
only a speed win if union(shards) == full discovery and shards are
disjoint. These tests pin that for both runners, plus fail-closed
behaviour on bad shard specs. They run --list only: fast, no suite run.
"""
import importlib.util
import subprocess
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location(
    "run_python_tests_shard", ROOT / "scripts" / "run_python_tests_shard.py")
shard = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(shard)


class PythonShardTest(unittest.TestCase):
    def test_union_is_discovery_and_disjoint(self):
        a, all_modules = shard.shard_modules(0, 2)
        b, _ = shard.shard_modules(1, 2)
        self.assertEqual(sorted(a + b), all_modules)
        self.assertTrue(set(a).isdisjoint(b))
        self.assertTrue(a and b)

    def test_single_shard_is_everything(self):
        picked, all_modules = shard.shard_modules(0, 1)
        self.assertEqual(picked, all_modules)

    def test_partition_deterministic(self):
        modules = shard.discover_modules()
        weight = lambda m: shard.WEIGHTS.get(m, 0.1)  # noqa: E731
        one = shard.partition(modules, 2, weight)
        two = shard.partition(list(reversed(modules)), 2, weight)
        self.assertEqual(one, two)  # input order must not matter
        loads = [sum(weight(m) for m in bucket) for bucket in one]
        self.assertLess(max(loads), 1.6 * min(loads),
                        f"weight loads unbalanced: {loads}")

    def test_shard_test_count_equals_discover_count(self):
        # Loading must match discover semantics (scripts/ on sys.path,
        # top-level names): scripts.<name> breaks sibling imports and
        # silently turns modules into _FailedTest placeholders.
        import sys
        scripts = str(ROOT / "scripts")
        if scripts not in sys.path:
            sys.path.insert(0, scripts)
        loader = unittest.TestLoader()
        discover = loader.discover(scripts, pattern="test_*.py")
        total = 0
        for index in (0, 1):
            picked, _ = shard.shard_modules(index, 2)
            for name in picked:
                total += loader.loadTestsFromName(name).countTestCases()
        self.assertEqual(total, discover.countTestCases())

    def test_bad_shard_fails_closed(self):
        with self.assertRaises(SystemExit):
            shard.shard_modules(2, 2)
        proc = subprocess.run(
            [sys.executable, "scripts/run_python_tests_shard.py",
             "--shard", "x/y", "--list"],
            cwd=ROOT, capture_output=True, text=True)
        self.assertNotEqual(proc.returncode, 0)


class JsShardTest(unittest.TestCase):
    def _list(self, spec):
        proc = subprocess.run(
            ["node", "scripts/run_js_tests.js", "--shard", spec, "--list"],
            cwd=ROOT, capture_output=True, text=True)
        self.assertEqual(proc.returncode, 0, proc.stderr)
        lines = proc.stdout.splitlines()
        files = [l.strip() for l in lines if l.startswith("  ")]
        return lines[0], files

    def test_union_is_discovery_and_disjoint(self):
        head_a, a = self._list("0/2")
        _head_b, b = self._list("1/2")
        _head_all, everything = self._list("0/1")
        self.assertEqual(sorted(a + b), sorted(everything))
        self.assertTrue(set(a).isdisjoint(b))
        self.assertTrue(a and b)
        self.assertIn(f"{len(everything)} files discovered", head_a)

    def test_bad_shard_fails_closed(self):
        proc = subprocess.run(
            ["node", "scripts/run_js_tests.js", "--shard", "2/2", "--list"],
            cwd=ROOT, capture_output=True, text=True)
        self.assertEqual(proc.returncode, 2)


if __name__ == "__main__":
    unittest.main()
