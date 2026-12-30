import tempfile, unittest
from pathlib import Path
import docs_currency_gate as gate

class DocsCurrencyTests(unittest.TestCase):
    def test_round2_shapes_banned(self):
        samples = ["A ~60% / B ~70% / C ~60% / D ~45%",
                   "last green #1001 `217455eb`",
                   "see emulator-smoke.yml (Linux/KVM)",
                   "one concurrency group per SHA",
                   "Retention is 3 days (~150 MB per APK)",
                   "204 pre-existing errors at CI #1048",
                   "immediately copy the workspace APK to Downloads"]
        for s in samples:
            self.assertTrue(any(__import__("re").search(p, s)
                                for p, _ in gate.BANNED), s)
    def test_round3_self_qualifying_shape_banned(self):
        s = "Commits since last green: 0 at this line's writing."
        self.assertTrue(any(__import__("re").search(p, s)
                            for p, _ in gate.BANNED), s)
    def test_missing_ledger_fails(self):
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            for rel in gate.FILES:
                p = root / rel; p.parent.mkdir(parents=True, exist_ok=True)
                p.write_text("Last exact-head green CI: **#1, `abcdef12`**\n"
                             if "STATE" in rel else "clean\n")
            problems = gate.check(root)
            self.assertTrue(any("ledger" in p for p in problems))
    def test_missing_last_green_line_fails(self):
        with tempfile.TemporaryDirectory() as td:
            root = Path(td)
            for rel in gate.FILES:
                p = root / rel; p.parent.mkdir(parents=True, exist_ok=True)
                p.write_text("clean\n")
            problems = gate.check(root)
            self.assertTrue(any("last-green" in p for p in problems))

if __name__ == "__main__":
    unittest.main()
