#!/usr/bin/env python3
"""Perf/ANR gate pins: thresholds stated, red = fail, missing = fail."""
import unittest

from scripts.perf_gate import (
    JANKY_PCT_MAX, P95_MS_MAX, P99_MS_MAX, STARTUP_MEDIAN_MS,
    STARTUP_RUNS, STARTUP_WORST_MS, evaluate, parse_gfxinfo,
    parse_startup, scan_logcat)

PKG = "com.pitchcraft.coach"
GOOD_STARTUP = [900, 1100, 1000, 1300, 1050]
GOOD_GFX = {"total_frames": 600, "janky_pct": 4.5, "p50": 8,
            "p90": 16, "p95": 21, "p99": 40}
CLEAN_LOG = "I TrequoAudit: ROUTE start 59/59 settings\n"


class PerfGateTest(unittest.TestCase):
    def test_thresholds_are_the_stated_gate(self):
        self.assertEqual((STARTUP_RUNS, STARTUP_MEDIAN_MS,
                          STARTUP_WORST_MS), (5, 3000, 5000))
        self.assertEqual((JANKY_PCT_MAX, P95_MS_MAX, P99_MS_MAX),
                         (20.0, 48, 100))

    def test_clean_evidence_passes(self):
        ok, lines = evaluate(GOOD_STARTUP, GOOD_GFX, CLEAN_LOG, PKG)
        self.assertTrue(ok, lines)
        self.assertIn("PERF GATE PASS", lines[-1])

    def test_slow_startup_median_fails(self):
        ok, _ = evaluate([4000] * 5, GOOD_GFX, CLEAN_LOG, PKG)
        self.assertFalse(ok)

    def test_one_very_slow_startup_fails_on_worst(self):
        ok, _ = evaluate([900, 900, 900, 900, 6000], GOOD_GFX,
                         CLEAN_LOG, PKG)
        self.assertFalse(ok)

    def test_missing_startup_runs_fail_not_waived(self):
        ok, lines = evaluate([900, 900], GOOD_GFX, CLEAN_LOG, PKG)
        self.assertFalse(ok)
        self.assertIn("2/5", lines[0])

    def test_jank_and_percentiles_fail(self):
        for bad in ({"janky_pct": 35.0}, {"p95": 80}, {"p99": 250}):
            gfx = dict(GOOD_GFX, **bad)
            ok, _ = evaluate(GOOD_STARTUP, gfx, CLEAN_LOG, PKG)
            self.assertFalse(ok, bad)

    def test_missing_gfxinfo_fails(self):
        ok, _ = evaluate(GOOD_STARTUP, None, CLEAN_LOG, PKG)
        self.assertFalse(ok)
        ok, _ = evaluate(GOOD_STARTUP, dict(GOOD_GFX, total_frames=0),
                         CLEAN_LOG, PKG)
        self.assertFalse(ok)

    def test_anr_and_fatal_fail(self):
        for log in (f"E ActivityManager: ANR in {PKG}\n",
                    "E AndroidRuntime: FATAL EXCEPTION: main\n"
                    f"E AndroidRuntime: Process: {PKG}, PID: 123\n",
                    f"I ActivityManager: Process {PKG} (pid 123) has died\n"):
            ok, _ = evaluate(GOOD_STARTUP, GOOD_GFX, log, PKG)
            self.assertFalse(ok, log)

    def test_other_package_crash_is_not_ours(self):
        log = ("E AndroidRuntime: FATAL EXCEPTION: main\n"
               "E AndroidRuntime: Process: com.example.other, PID: 9\n"
               "E ActivityManager: ANR in com.example.other\n")
        self.assertEqual(scan_logcat(log, PKG), [])

    def test_missing_logcat_fails(self):
        ok, _ = evaluate(GOOD_STARTUP, GOOD_GFX, None, PKG)
        self.assertFalse(ok)

    def test_parsers_read_real_tool_output(self):
        self.assertEqual(
            parse_startup("Status: ok\nTotalTime: 1234\nWaitTime: 1300\n"
                          "TotalTime: 999\n"), [1234, 999])
        gfx = parse_gfxinfo(
            "Total frames rendered: 612\n"
            "Janky frames: 27 (4.41%)\n"
            "50th percentile: 8ms\n90th percentile: 15ms\n"
            "95th percentile: 21ms\n99th percentile: 39ms\n")
        self.assertEqual(gfx["total_frames"], 612)
        self.assertAlmostEqual(gfx["janky_pct"], 4.41)
        self.assertEqual((gfx["p95"], gfx["p99"]), (21, 39))


if __name__ == "__main__":
    unittest.main()
