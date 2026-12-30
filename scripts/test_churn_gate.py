#!/usr/bin/env python3
"""Tests for churn_gate (DE silent-English resource counts).

Auto-discovered by run_python_tests_shard.py (scripts/test_*.py), so
the gate runs in preflight python-tests without a new preflight step.
"""
import importlib.util
import os
import tempfile
import unittest
from pathlib import Path

REPO = Path(os.environ.get("TREQUO_REPO", Path(__file__).resolve().parent.parent))


def load_gate():
    spec = importlib.util.spec_from_file_location(
        "churn_gate", Path(__file__).resolve().parent / "churn_gate.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def write_locale(root, locale, entries):
    d = Path(root) / locale
    d.mkdir(parents=True)
    body = "".join(f'<string name="{k}">{v}</string>' for k, v in entries.items())
    (d / "strings.xml").write_text(f"<resources>{body}</resources>")


class ChurnGateCount(unittest.TestCase):
    def setUp(self):
        self.gate = load_gate()

    def counts(self, en, de):
        with tempfile.TemporaryDirectory() as td:
            write_locale(td, "values-en", en)
            write_locale(td, "values-de", de)
            return self.gate.count(td)

    def test_multiword_copy_paste_counted(self):
        c = self.counts({"a": "Open the board"}, {"a": "Open the board"})
        self.assertEqual(1, c["de_identical_multiword"])
        self.assertEqual(1, c["de_identical_word"])

    def test_translated_and_cognate(self):
        c = self.counts(
            {"a": "Open the board", "b": "Pause"},
            {"a": "Tafel öffnen", "b": "Pause"})
        self.assertEqual(0, c["de_identical_multiword"])
        self.assertEqual(1, c["de_identical_word"])

    def test_format_only_identical_not_word(self):
        c = self.counts({"a": "%1$s / %2$s"}, {"a": "%1$s / %2$s"})
        self.assertEqual(0, c["de_identical_word"])

    def test_name_mismatch_fails_closed(self):
        with self.assertRaises(ValueError):
            self.counts({"a": "Open"}, {"b": "Öffnen"})

    def test_missing_locale_fails_closed(self):
        with tempfile.TemporaryDirectory() as td:
            write_locale(td, "values-en", {"a": "Open"})
            with self.assertRaises(FileNotFoundError):
                self.gate.count(td)

    def test_repo_within_baseline(self):
        import json
        baseline = json.loads(
            (Path(__file__).resolve().parent / "churn_baseline.json").read_text())
        counts = self.gate.count(REPO / self.gate.RES)
        for k, v in counts.items():
            self.assertLessEqual(v, baseline[k], k)


if __name__ == "__main__":
    unittest.main()
