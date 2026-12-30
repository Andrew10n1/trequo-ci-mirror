"""Tests for proof_ledger.py and watchdog.py (lane C: proof + watchdog).

Fixtures: the 7479f88f green verdict uses the real recorded job durations,
APK name/bytes/sha256 and checklist 4/11; tests/lint/emulator/renders/visual
values are complete synthetic stand-ins. The 6ec800da fixture is the
red-visual verdict shape and must be refused PROVEN.
Run: python3 -m unittest scripts.test_proof_ledger  (or this file directly)
"""
import copy
import io
import json
import os
import sys
import tempfile
import unittest
from contextlib import redirect_stdout

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import proof_ledger
import watchdog

GREEN_SHA = "7479f88f63d71907e8019ab9fcc702e5b4ba8e99"
GREEN = {
    "sha": GREEN_SHA,
    "jobs": {
        "fast-gates": {"status": "passed", "duration": "02:11"},
        "emulator": {"status": "passed", "duration": "05:43"},
        "android": {"status": "passed", "duration": "11:13"},
    },
    "tests": {"total": 412, "failed": 0, "skipped": 3},
    "lint": {"errors": 0, "warnings": 0},
    "emulator": {"routes": "59/59", "unlabelled": 0},
    "apk": {"name": "trequo-debug-%s.apk" % GREEN_SHA, "bytes": 19821506,
            "sha256": "570efadbde2074e27ac6857c56adac156e42aa85c4173e4aaf03c8acef2345d1"},
    "renders": {"count": 24, "inspected": True, "inspector": "parent"},
    "visual": {"diffs": 0, "missing": 0, "untracked": 0},
    "checklist": {"total": 11,
                  "proven_items": ["ci-apk", "emulator", "licence-path", "d-jugend"]},
}

RED_VISUAL = copy.deepcopy(GREEN)
RED_VISUAL["sha"] = "6ec800da"
RED_VISUAL["apk"] = {"name": "trequo-debug-6ec800da.apk", "bytes": 19821506,
                     "sha256": "570efadbde2074e27ac6857c56adac156e42aa85c4173e4aaf03c8acef2345d1"}
RED_VISUAL["visual"] = {"diffs": 7, "missing": 2, "untracked": 1}


def entry(verdict, **kw):
    return proof_ledger.build_entry(verdict, now="2026-12-25T12:00:00Z", **kw)


class ProofLedgerGreen(unittest.TestCase):
    def test_real_7479f88f_green_verdict_is_proven(self):
        e = entry(copy.deepcopy(GREEN), expect_sha=GREEN_SHA)
        self.assertTrue(e["proven"], e["problems"])
        self.assertEqual(e["problems"], [])
        self.assertEqual(e["short_sha"], "7479f88f")
        self.assertEqual(e["jobs"]["fast-gates"]["duration_seconds"], 131)
        self.assertEqual(e["jobs"]["emulator"]["duration"], "05:43")
        self.assertEqual(e["jobs"]["android"]["duration_seconds"], 673)
        self.assertEqual(e["apk"]["bytes"], 19821506)
        self.assertEqual(e["checklist"]["proven"], 4)
        self.assertEqual(e["checklist"]["total"], 11)
        self.assertEqual(e["checklist"]["percent"], 36)

    def test_markdown_line_carries_the_proof(self):
        line = entry(copy.deepcopy(GREEN))["markdown_line"]
        self.assertIn("- [x] `7479f88f` PROVEN", line)
        self.assertIn("checklist 4/11 (36%)", line)
        self.assertIn("trequo-debug-%s.apk" % GREEN_SHA, line)
        self.assertIn("570efadb", line)


class ProofLedgerRefusals(unittest.TestCase):
    def assert_refused(self, verdict, needle, **kw):
        e = entry(verdict, **kw)
        self.assertFalse(e["proven"], e)
        self.assertTrue(any(needle in p for p in e["problems"]), e["problems"])
        self.assertIn("NOT PROVEN", e["markdown_line"])
        return e

    def test_6ec800da_red_visual_refused(self):
        e = self.assert_refused(copy.deepcopy(RED_VISUAL), "visual.diffs = 7")
        self.assertTrue(any("visual.missing" in p for p in e["problems"]))
        self.assertTrue(any("visual.untracked" in p for p in e["problems"]))

    def test_missing_fields_refused(self):
        for key in ("sha", "jobs", "tests", "lint", "emulator", "apk",
                    "renders", "visual", "checklist"):
            v = copy.deepcopy(GREEN)
            del v[key]
            with self.subTest(missing=key):
                self.assertFalse(entry(v)["proven"])

    def test_red_job_and_missing_required_job(self):
        v = copy.deepcopy(GREEN); v["jobs"]["android"]["status"] = "failed"
        self.assert_refused(v, "job android status is not green")
        v = copy.deepcopy(GREEN); del v["jobs"]["emulator"]
        self.assert_refused(v, "required job missing: emulator")

    def test_failed_tests_lint_errors_unlabelled(self):
        v = copy.deepcopy(GREEN); v["tests"]["failed"] = 1
        self.assert_refused(v, "tests.failed = 1")
        v = copy.deepcopy(GREEN); v["lint"]["errors"] = 2
        self.assert_refused(v, "lint.errors = 2")
        v = copy.deepcopy(GREEN); v["emulator"]["unlabelled"] = 5
        self.assert_refused(v, "emulator.unlabelled = 5")
        v = copy.deepcopy(GREEN); v["emulator"]["routes"] = "58/59"
        self.assert_refused(v, "not fully passed")

    def test_uninspected_renders_refused(self):
        v = copy.deepcopy(GREEN); v["renders"]["inspected"] = False
        self.assert_refused(v, "renders.inspected is not true")
        v = copy.deepcopy(GREEN); v["renders"]["inspector"] = ""
        self.assert_refused(v, "renders.inspector missing")

    def test_exact_head_and_apk_sha_mismatch(self):
        self.assert_refused(copy.deepcopy(GREEN), "does not match expected exact head",
                            expect_sha="6ec800da00000000000000000000000000000000")
        v = copy.deepcopy(GREEN)
        v["apk"]["name"] = "trequo-debug-%s.apk" % ("0" * 40)
        self.assert_refused(v, "embeds a different sha")

    def test_checklist_count_only_from_explicit_list(self):
        v = copy.deepcopy(GREEN)
        v["checklist"] = {"total": 11, "proven": 11, "percent": 100}
        e = self.assert_refused(v, "proven_items missing")
        self.assertEqual(e["checklist"]["proven"], 0)  # never invented
        v = copy.deepcopy(GREEN)
        v["checklist"]["proven_items"] = ["a", "a", "b"]
        self.assert_refused(v, "duplicates")
        v = copy.deepcopy(GREEN)
        v["checklist"] = {"total": 2, "proven_items": ["a", "b", "c"]}
        self.assert_refused(v, "exceeds total")

    def test_bad_apk_digest_and_bool_counts(self):
        v = copy.deepcopy(GREEN); v["apk"]["sha256"] = "xyz"
        self.assert_refused(v, "apk.sha256")
        v = copy.deepcopy(GREEN); v["tests"]["failed"] = False
        self.assert_refused(v, "tests.failed missing")


class ProofLedgerFiles(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.mkdtemp()
        self.verdict = os.path.join(self.dir, "verdict.json")
        with open(self.verdict, "w") as fh:
            json.dump(GREEN, fh)
        self.dashboard = os.path.join(self.dir, "DASHBOARD.md")
        with open(self.dashboard, "w") as fh:
            fh.write("# Dashboard\n\nChecklist proven: 18%\n")

    def run_cli(self, *extra):
        buf = io.StringIO()
        with redirect_stdout(buf):
            rc = proof_ledger.main(["--verdict", self.verdict,
                                    "--dashboard", self.dashboard] + list(extra))
        return rc, json.loads(buf.getvalue())

    def test_stale_dashboard_flagged_without_write(self):
        rc, e = self.run_cli()
        self.assertEqual(rc, 1)
        self.assertTrue(e["proven"])               # verdict itself is green
        self.assertTrue(e["dashboard"]["stale"])   # 18% != computed 36%
        self.assertEqual(e["dashboard"]["found_percent"], 18.0)
        with open(self.dashboard) as fh:
            self.assertIn("18%", fh.read())        # untouched without --write

    def test_write_updates_block_idempotently(self):
        rc, e = self.run_cli("--write")
        self.assertEqual(rc, 0)
        self.assertTrue(e["dashboard"]["written"])
        with open(self.dashboard) as fh:
            first = fh.read()
        self.assertIn(proof_ledger.MARK_START, first)
        self.assertIn("checklist 4/11 (36%)", first)
        rc, e = self.run_cli("--write")
        self.assertEqual(rc, 0)
        self.assertFalse(e["dashboard"]["written"])  # second run: no change
        self.assertFalse(e["dashboard"]["stale"])
        with open(self.dashboard) as fh:
            self.assertEqual(fh.read(), first)

    def test_red_verdict_cli_exit_1_and_bad_file_exit_2(self):
        with open(self.verdict, "w") as fh:
            json.dump(RED_VISUAL, fh)
        rc, e = self.run_cli()
        self.assertEqual(rc, 1)
        self.assertFalse(e["proven"])
        rc = proof_ledger.main(["--verdict", os.path.join(self.dir, "nope.json")])
        self.assertEqual(rc, 2)


class Watchdog(unittest.TestCase):
    def setUp(self):
        self.dir = os.path.join(tempfile.mkdtemp(), "state")
        self.t0 = 1_700_000_000.0

    def test_fresh_heartbeat_ok_then_idle_alert(self):
        watchdog.heartbeat(self.dir, "lane-c", now=self.t0, note="building")
        report = watchdog.check(self.dir, now=self.t0 + 10 * 60)  # exactly 10m: ok
        self.assertTrue(report["ok"], report)
        report = watchdog.check(self.dir, now=self.t0 + 10 * 60 + 1)
        self.assertFalse(report["ok"])
        self.assertEqual(report["alerts"][0]["type"], "lane_idle")
        self.assertEqual(report["alerts"][0]["lane"], "lane-c")

    def test_heartbeat_refresh_and_done(self):
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0)
        watchdog.heartbeat(self.dir, "lane-a", now=self.t0 + 9 * 60)
        self.assertTrue(watchdog.check(self.dir, now=self.t0 + 18 * 60)["ok"])
        self.assertTrue(watchdog.done(self.dir, "lane-a"))
        self.assertTrue(watchdog.check(self.dir, now=self.t0 + 999 * 60)["ok"])

    def test_verdict_pending_over_15m_alerts_until_recorded(self):
        watchdog.record_push(self.dir, GREEN_SHA, now=self.t0)
        self.assertTrue(watchdog.check(self.dir, now=self.t0 + 15 * 60)["ok"])
        report = watchdog.check(self.dir, now=self.t0 + 15 * 60 + 60)
        self.assertFalse(report["ok"])
        self.assertEqual(report["alerts"][0]["type"], "verdict_overdue")
        self.assertEqual(report["alerts"][0]["sha"], GREEN_SHA)
        watchdog.record_verdict(self.dir, GREEN_SHA, now=self.t0 + 16 * 60)
        report = watchdog.check(self.dir, now=self.t0 + 999 * 60)
        self.assertTrue(report["ok"], report)
        self.assertFalse(report["verdict"]["pending"])

    def test_new_push_resets_verdict_clock(self):
        watchdog.record_push(self.dir, "aaa", now=self.t0)
        watchdog.record_verdict(self.dir, "aaa", now=self.t0 + 60)
        watchdog.record_push(self.dir, "bbb", now=self.t0 + 120)
        report = watchdog.check(self.dir, now=self.t0 + 120 + 16 * 60)
        self.assertEqual(report["alerts"][0]["sha"], "bbb")

    def test_corrupt_state_and_bad_lane(self):
        os.makedirs(self.dir)
        with open(os.path.join(self.dir, "heartbeat-broken.json"), "w") as fh:
            fh.write("not json")
        report = watchdog.check(self.dir, now=self.t0)
        self.assertFalse(report["ok"])
        self.assertEqual(report["alerts"][0]["type"], "corrupt_heartbeat")
        with self.assertRaises(ValueError):
            watchdog.heartbeat(self.dir, "../escape", now=self.t0)

    def test_cli_check_alias_and_exit_codes(self):
        buf = io.StringIO()
        with redirect_stdout(buf):
            rc = watchdog.main(["heartbeat", "--dir", self.dir, "--lane", "lane-c",
                                "--now", str(self.t0)])
        self.assertEqual(rc, 0)
        with redirect_stdout(io.StringIO()):
            rc = watchdog.main(["--check", "--dir", self.dir,
                                "--now", str(self.t0 + 60)])
        self.assertEqual(rc, 0)
        with redirect_stdout(io.StringIO()):
            rc = watchdog.main(["check", "--dir", self.dir,
                                "--now", str(self.t0 + 11 * 60)])
        self.assertEqual(rc, 1)


if __name__ == "__main__":
    unittest.main()
