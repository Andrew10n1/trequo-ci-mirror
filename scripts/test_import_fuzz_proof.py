#!/usr/bin/env python3
"""P2 perf-fuzz denominator pins (2026-12-31).

Pins that the perf gate thresholds, the 59-route crash/ANR window and
the import-fuzz matrix (corrupt/huge/cancel/provider) stay wired.
Removing a case or loosening a threshold turns this red.
"""
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent


def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")


class ImportFuzzProofTest(unittest.TestCase):
    def test_perf_gate_thresholds_and_red_fail(self):
        gate = read("scripts/perf_gate.py")
        for needle in ("STARTUP_MEDIAN_MS = 3000",
                       "STARTUP_WORST_MS = 5000",
                       "JANKY_PCT_MAX = 20.0", "P95_MS_MAX = 48",
                       "P99_MS_MAX = 100", "FATAL EXCEPTION",
                       "ANR in", "59-route", "return 0 if ok else 1"):
            self.assertIn(needle, gate)

    def test_import_fuzz_matrix_cases_present(self):
        fuzz = read("android/app/src/test/java/com/pitchcraft/coach/"
                    "ImportFuzzTest.java")
        for needle in ("corruptCsvRefusesWithReasonNeverCrashes",
                       "corruptClipJsonRefusesNeverHalfLoads",
                       "hugeCsvRefusesAtRowCapWithCounts",
                       "hugeFrameCountRefusesAtFrameCap",
                       "hugeProviderStreamRefusesAtCap",
                       "nullProviderStreamRefusesWithoutNpe",
                       "stalledProviderTimesOutHonestly",
                       "zeroByteProviderDoesNotSpinForever",
                       "cancelledReadStatesNothingChanged",
                       "corruptVideoStoreLoadsAsEmptyNeverInvented",
                       "humanErrorEn", "humanErrorDe"):
            self.assertIn(needle, fuzz)

    def test_guard_wired_and_cancel_is_stated(self):
        screen = read("android/app/src/main/java/com/pitchcraft/coach/"
                      "TrackingClipScreen.java")
        self.assertIn("ImportReadGuard.readCapped", screen)
        main = read("android/app/src/main/java/com/pitchcraft/coach/"
                    "MainActivity.java")
        self.assertGreaterEqual(
            main.count("Import cancelled. Nothing on this device "
                       "was changed."), 3)
        summary = read("android/app/src/main/java/com/pitchcraft/coach/"
                       "tracking/TrackingImportSummary.java")
        self.assertIn("timed out", summary)
        self.assertIn("abgebrochen", summary)


if __name__ == "__main__":
    unittest.main()
