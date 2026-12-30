import json, tempfile, unittest
from pathlib import Path
import lint_ratchet

XML = """<?xml version="1.0"?><issues>
<issue id="A" severity="Error"/><issue id="A" severity="Warning"/>
<issue id="B" severity="Warning"/></issues>"""

class LintRatchetTests(unittest.TestCase):
    def test_counts_by_severity_and_id(self):
        with tempfile.TemporaryDirectory() as td:
            p = Path(td) / "lint.xml"; p.write_text(XML)
            self.assertEqual(lint_ratchet.counts(p), (1, 2, {"A": 2, "B": 1}))
    def test_write_issue_ceilings(self):
        # Fixture within the real ceilings: errors 0 / warnings 0
        # (wire-all W5, 2026-12-24; CI measures the real count and the
        # baseline ratchets to it, down only). Empty issues fixture;
        # ceilings output shape unchanged.
        xml = '<?xml version="1.0"?><issues></issues>'
        with tempfile.TemporaryDirectory() as td:
            p = Path(td) / "lint.xml"; p.write_text(xml)
            out = Path(td) / "ceilings.json"
            self.assertEqual(
                lint_ratchet.main(["lint_ratchet.py", str(p),
                                   "--write-ceilings", str(out)]), 0)
            self.assertEqual(json.loads(out.read_text()), {})
    def _report_with_baseline(self, td, baseline_ids, pseudo='LintBaseline', severity='Information'):
        # android/app/build/reports/lint-results-debug.xml layout so
        # baseline_issue_ids finds android/app/lint-baseline.xml.
        app = Path(td) / "android" / "app"
        (app / "build" / "reports").mkdir(parents=True)
        report = app / "build" / "reports" / "lint-results-debug.xml"
        report.write_text('<?xml version="1.0"?><issues>'
                          f'<issue id="{pseudo}" severity="{severity}"/>'
                          '</issues>')
        issues = "".join(f'<issue id="{i}"/>' for i in baseline_ids)
        (app / "lint-baseline.xml").write_text(
            f'<?xml version="1.0"?><issues>{issues}</issues>')
        return report
    def test_lintbaseline_pseudo_issue_excluded_when_reviewed(self):
        # Sengi 52251765188: 0/0 but LintBaseline=1 tripped ceilings.
        with tempfile.TemporaryDirectory() as td:
            report = self._report_with_baseline(td, ["OldTargetApi"])
            self.assertEqual(
                lint_ratchet.main(["lint_ratchet.py", str(report)]), 0)
    def test_lintbaselinefixed_warning_excluded_when_reviewed(self):
        # Buildkite #210: LintBaselineFixed=1 Warning tripped 0 ceiling.
        with tempfile.TemporaryDirectory() as td:
            report = self._report_with_baseline(
                td, ["OldTargetApi"], pseudo="LintBaselineFixed",
                severity="Warning")
            self.assertEqual(
                lint_ratchet.main(["lint_ratchet.py", str(report)]), 0)
    def test_unreviewed_baseline_content_fails(self):
        with tempfile.TemporaryDirectory() as td:
            report = self._report_with_baseline(
                td, ["OldTargetApi", "NewDebt"])
            self.assertEqual(
                lint_ratchet.main(["lint_ratchet.py", str(report)]), 1)
    def test_write_ceilings_excludes_pseudo_issue(self):
        with tempfile.TemporaryDirectory() as td:
            report = self._report_with_baseline(td, ["OldTargetApi"])
            out = Path(td) / "ceilings.json"
            self.assertEqual(lint_ratchet.main(
                ["lint_ratchet.py", str(report),
                 "--write-ceilings", str(out)]), 0)
            self.assertNotIn("LintBaseline", json.loads(out.read_text()))
    def test_issue_ceilings_file_shape(self):
        c = json.loads((Path(__file__).parent /
                        "lint_issue_ceilings.json").read_text())
        self.assertTrue(all(isinstance(v, int) and v >= 0
                            for v in c.values()))
    def test_ceilings_file_shape(self):
        c = json.loads((Path(__file__).parent /
                        "lint_baseline_counts.json").read_text())
        self.assertEqual(set(c), {"errors", "warnings"})
        self.assertTrue(all(isinstance(v, int) and v >= 0 for v in c.values()))

if __name__ == "__main__":
    unittest.main()
