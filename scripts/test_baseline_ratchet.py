#!/usr/bin/env python3
"""Tests for baseline_ratchet new-key calibration (churn gates).

A new debt key may enter only at 0 or at/below what the new gate logic
measures in the base tree; above the base measurement it still fails, so
first-counting existing debt cannot hide debt added in the same commit.
"""
import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).parent))
import baseline_ratchet  # noqa: E402


class NewKeyCalibrationTest(unittest.TestCase):
    def _check(self, new_val, measured):
        tmp = Path(tempfile.mkdtemp())
        (tmp / "scripts").mkdir()
        for path in baseline_ratchet.FILES:
            (tmp / path).write_text(json.dumps(
                {"gold_hex_outside_tokens": new_val}
                if path.endswith("design_token_baseline.json") else {}))
        with mock.patch.object(baseline_ratchet, "at_base",
                               return_value={}), \
             mock.patch.object(baseline_ratchet, "measured_at_base",
                               return_value={"gold_hex_outside_tokens":
                                             measured}), \
             mock.patch.object(baseline_ratchet,
                               "check_code_gate_baselines",
                               return_value=[]):
            return baseline_ratchet.check("a" * 40, root=tmp)

    def test_new_key_at_base_measurement_allowed(self):
        self.assertEqual(self._check(6, 6), [])

    def test_new_key_above_base_measurement_fails(self):
        problems = self._check(7, 6)
        self.assertEqual(len(problems), 1)
        self.assertIn("new debt ceiling 7", problems[0])

    def test_new_key_unmeasurable_fails_closed(self):
        problems = self._check(6, None)
        self.assertEqual(len(problems), 1)


if __name__ == "__main__":
    unittest.main()
