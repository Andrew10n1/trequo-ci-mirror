#!/usr/bin/env python3
"""Tests for hardcoded_ui_text_gate (proof-2001). Auto-discovered by
run_python_tests_shard.py (scripts/test_*.py)."""
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import hardcoded_ui_text_gate as gate


class CountSourceTest(unittest.TestCase):
    def test_multiword_setter_literal_counted(self):
        c = gate.count_source('v.setText("Enter the scene");')
        self.assertEqual(c, {"setter_multiword_literals": 1,
                             "setter_word_literals": 1})

    def test_resource_and_variable_copy_not_counted(self):
        src = ('v.setText(getString(R.string.enter_scene));'
               'String s = "Enter the scene"; v.setText(s);')
        self.assertEqual(gate.count_source(src)["setter_word_literals"], 0)

    def test_comment_and_closed_setter_not_counted(self):
        src = ('// v.setText("Enter the scene")\n'
               'v.setText(x); log("Enter the scene now");')
        self.assertEqual(gate.count_source(src)["setter_word_literals"], 0)

    def test_concatenated_and_nested_fragments_counted(self):
        src = ('v.setContentDescription("Coach K sees " + name);'
               'w.setHint(String.format("Type your answer %s", x));')
        c = gate.count_source(src)
        self.assertEqual(c["setter_multiword_literals"], 2)

    def test_single_word_label_counts_word_only(self):
        c = gate.count_source('v.setContentDescription("Settings");')
        self.assertEqual(c, {"setter_multiword_literals": 0,
                             "setter_word_literals": 1})

    def test_unicode_escape_decoded_before_word_count(self):
        c = gate.count_source(r'v.setText("Story öffnen jetzt");')
        self.assertEqual(c["setter_multiword_literals"], 1)


class RepoGateTest(unittest.TestCase):
    def test_repo_within_baseline(self):
        root = Path(__file__).resolve().parent.parent
        self.assertEqual(gate.main([str(root)]), 0)

    def test_missing_java_tree_fails_closed(self):
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            (root / "scripts").mkdir()
            (root / gate.BASELINE).write_text(json.dumps(
                {"setter_multiword_literals": 0,
                 "setter_word_literals": 0}))
            self.assertEqual(gate.main([str(root)]), 1)

    def test_growth_over_baseline_fails(self):
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            java = root / gate.JAVA_DIR
            java.mkdir(parents=True)
            (java / "A.java").write_text(
                'class A { void f() { v.setText("Brand new copy"); } }')
            (root / "scripts").mkdir()
            (root / gate.BASELINE).write_text(json.dumps(
                {"setter_multiword_literals": 0,
                 "setter_word_literals": 0}))
            self.assertEqual(gate.main([str(root)]), 1)


if __name__ == "__main__":
    unittest.main()
