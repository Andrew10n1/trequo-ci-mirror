import unittest

from pathlib import Path

from security_scan import DENY_NAME, PATTERNS, TRIGGERS, scan_bytes, scan_file, scan_text


class SecretScanTests(unittest.TestCase):
    def test_detects_high_confidence_token_formats(self):
        samples = [
            "key = " + "AIza" + "A" * 35,
            "token = ghp_" + "a" * 36,
            "secret = sk-" + "b" * 36,
            "-----BEGIN " + "PRIVATE KEY-----",
        ]
        for sample in samples:
            self.assertEqual(len(scan_text(sample)), 1)

    def test_does_not_flag_placeholders_or_environment_names(self):
        sample = 'const key = process.env.GEMINI_KEY; const token = "not-the-token";'
        self.assertEqual(scan_text(sample), [])

    def test_findings_include_line_and_type_without_returning_secret_value(self):
        sample = "line one\n" + "token=github_pat_" + "x" * 40
        findings = scan_text(sample)
        self.assertEqual(len(findings), 1)
        self.assertEqual(findings[0][0], 2)
        self.assertEqual(findings[0][1], "GitHub token")


    def test_generic_assignment_exempt_only_in_test_fixtures(self):
        import tempfile, os
        line = 'api_key = "' + "Ab3" * 10 + '"\n'
        with tempfile.TemporaryDirectory() as td:
            prod = Path(td) / "Main.java"; prod.write_text(line)
            fix = Path(td) / "test_fixture.py"; fix.write_text(line)
            self.assertTrue(scan_file(prod))
            self.assertEqual(scan_file(fix), [])

    def test_pycache_pyc_denied_by_name(self):
        self.assertTrue(DENY_NAME.search("scripts/__pycache__/security_scan.cpython-312.pyc"))
        self.assertFalse(DENY_NAME.search("scripts/security_scan.py"))

    def test_trigger_prefilter_never_hides_a_match(self):
        # One positive sample per pattern family; scan_bytes (prefiltered)
        # must equal the unfiltered line scan for every sample.
        samples = [
            "AIza" + "A" * 35, "ghp_" + "a" * 36, "sk-" + "b" * 36,
            "-----BEGIN " + "PRIVATE KEY-----", "cfat_" + "c" * 32,
            "Authorization: Bearer " + "d" * 30,
            "api-football: '" + "e" * 28 + "'",
            'api_key = "' + "Ab3" * 10 + '"',
            'process.env.API_KEY || "' + "f" * 24 + '"',
            "AKIA" + "G" * 16, "xoxb-" + "1" * 12,
            "eyJ" + "h" * 12 + "." + "i" * 12 + "." + "j" * 12,
            "plain text, no secrets here",
        ]
        self.assertEqual(len(TRIGGERS), len(PATTERNS))
        for sample in samples:
            self.assertEqual(scan_bytes(sample.encode(), False),
                             scan_text(sample), sample[:24])

    def test_content_cache_identical_and_corruption_rescans(self):
        import os, tempfile
        line = 'api_key = "' + "Ab3" * 10 + '"\n'
        with tempfile.TemporaryDirectory() as td:
            cache = Path(td) / "cache"
            prod = Path(td) / "Main.java"; prod.write_text(line)
            old = os.environ.get("TREQUO_SEC_CACHE")
            os.environ["TREQUO_SEC_CACHE"] = str(cache)
            try:
                first = scan_file(prod)
                self.assertTrue(first)
                self.assertEqual(scan_file(prod), first)  # warm cache
                for f in cache.glob("*.json"):
                    f.write_text("not json")
                self.assertEqual(scan_file(prod), first)  # corrupt -> rescan
                prod.write_text("clean\n")
                self.assertEqual(scan_file(prod), [])  # changed -> rescan
            finally:
                if old is None:
                    os.environ.pop("TREQUO_SEC_CACHE", None)
                else:
                    os.environ["TREQUO_SEC_CACHE"] = old


if __name__ == "__main__":
    unittest.main()
