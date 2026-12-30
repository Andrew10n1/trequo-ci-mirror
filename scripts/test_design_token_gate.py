#!/usr/bin/env python3
"""Tests for design_token_gate.count_debt.

Runs under both runners:
  python3 -m pytest scripts/
  python3 -m unittest discover -s scripts -p 'test_*.py'
  python3 -m unittest scripts.test_design_token_gate
A plain `def test_...` module is invisible to unittest, so the cases are a
TestCase: unittest must execute them, not report a vacuous pass.
"""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from design_token_gate import count_debt  # noqa: E402


def _tree(files):
    tmp = tempfile.mkdtemp()
    for name, text in files.items():
        Path(tmp, name).write_text(text)
    return Path(tmp)


class DesignTokenGateTest(unittest.TestCase):
    def test_hex_outside_tokens_counted_token_files_exempt(self):
        root = _tree({
            "Screen.java": "int c = 0xFF150A20; int d = 0xFFE3C078;",
            "PremiumUi.java": "int c = 0xFF150A20;",
        })
        self.assertEqual(count_debt(root)["raw_hex_outside_tokens"], 2)

    def test_off_scale_dp(self):
        root = _tree({"Screen.java": "dp(4); dp(16); dp(10); dp(14); dp(-20);"})
        # 10, 14, 20 off the 4/8 scale; 4 and 16 on it.
        self.assertEqual(count_debt(root)["off_scale_dp"], 3)

    def test_kit_classes_and_insets(self):
        root = _tree({
            "FooStage.java": "class FooStage {}",
            "BarUi.java": "class BarUi { WindowInsets x; }",
            "Screen.java": "class Screen {}",
        })
        counts = count_debt(root)
        self.assertEqual(counts["kit_classes"], 2)
        self.assertEqual(counts["window_insets_refs"], 1)


    def test_gold_outside_tokens_counted_token_files_exempt(self):
        root = _tree({
            "Screen.java": "int g = 0xFFE3C078; int h = 0x80e3c078;",
            "TrequoWorld.java": "int g = 0xFFE3C078;",
        })
        self.assertEqual(count_debt(root)["gold_hex_outside_tokens"], 2)

    def test_gradient_constructions_counted_imports_not(self):
        root = _tree({"Screen.java":
            "import android.graphics.LinearGradient;"
            "Object a = new LinearGradient(0, 0, 1, 1, c, c, null);"
            "Object b = new android.graphics.RadialGradient(0, 0, 1, c, c, null);"})
        self.assertEqual(count_debt(root)["gradient_constructions"], 2)


if __name__ == "__main__":
    unittest.main()
