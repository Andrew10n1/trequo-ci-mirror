#!/usr/bin/env python3
"""Unit tests for baseline_ratchet / docs_currency_gate (synthetic trees)."""
import json, sys, tempfile, unittest
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
import baseline_ratchet, docs_currency_gate

class Ratchet(unittest.TestCase):
    def tree(self, token, dialog):
        d = tempfile.mkdtemp(); root = Path(d)
        (root / "scripts").mkdir()
        (root / "scripts/design_token_baseline.json").write_text(json.dumps(token))
        (root / "scripts/ui_dialog_baseline.json").write_text(json.dumps(dialog))
        (root / "scripts/duplicate_baseline.json").write_text(json.dumps({"near_dup_pairs": 3}))
        return root
    def test_missing_duplicate_baseline_fails_closed(self):
        root = self.tree({"raw_hex_outside_tokens": 1}, {"raw_dialogs": 0})
        (root / "scripts/duplicate_baseline.json").unlink()
        self.assertTrue(any("duplicate" in p for p in baseline_ratchet.check("", root)))

class Docs(unittest.TestCase):
    def test_stale_line_caught(self):
        d = tempfile.mkdtemp(); root = Path(d)
        for rel in docs_currency_gate.FILES:
            p = root / rel; p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text("clean\n")
        (root / "README.md").write_text("wait for all four jobs green\n")
        self.assertTrue(docs_currency_gate.check(root))
    def test_clean_tree_passes(self):
        d = tempfile.mkdtemp(); root = Path(d)
        for rel in docs_currency_gate.FILES:
            p = root / rel; p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text("clean\n")
        # STATE must carry a parseable last-green line (verify P1-5).
        (root / "docs/STATE-2026-12-22.md").write_text(
            "Last exact-head green CI: **#1, `12345678`**\n"
            "Settled-run ledger:\n| #1 | `12345678` | green |\n")
        self.assertEqual(docs_currency_gate.check(root), [])

if __name__ == "__main__":
    unittest.main()
