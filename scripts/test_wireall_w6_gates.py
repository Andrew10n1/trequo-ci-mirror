#!/usr/bin/env python3
"""Wire-all W6 gate tests: the denominator checker must fail closed on a
synthetic tree with each defect class, and pass on a clean synthetic tree.
Runs under CI scripts discovery (test_*.py). No repo tree required."""
import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest

CHECKER = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                       "check_wireall_gates.py")


def build_tree(root, mutate=None):
    def w(rel, text):
        p = os.path.join(root, rel)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        open(p, "w").write(text)
    reg = {"entries": [{"id": "x", "content": "content/x.json",
                        "asset": "android/app/src/main/assets/x.json",
                        "disposition": "standalone-asset",
                        "requiredKeys": ["terms"]}],
           "baseAssets": [], "baseAssetDirs": [],
           "jsSuites": ["tests/x.test.js"], "javaSuites": ["XTest"]}
    w("content/export-whitelist.json", json.dumps(reg))
    w("content/x.json", '{"terms": []}')
    w("android/app/src/main/assets/x.json", '{"terms": []}')
    w("tests/x.test.js", "// suite\n")
    w("android/app/src/test/java/com/pitchcraft/coach/XTest.java",
      "class XTest { @org.junit.Test void t() {} }")
    w("android/app/src/main/java/com/pitchcraft/coach/RouteRegistry.java",
      'class RouteRegistry { static {'
      ' add("home", "home", null, "home", "Heute", true);'
      ' add("learn", "learn", "home", "learn", "Learn", true);'
      ' add("analyse", "learn", "learn", "learn", "Learn", true);'
      ' add("growth", "learn", "learn", "learn", "Learn", true); } }')
    w("android/app/src/main/java/com/pitchcraft/coach/MainActivity.java",
      'class MainActivity { void showPage(String next) {'
      ' if ("growth".equals(next)) next = "profile";'
      ' if ("analyse".equals(next)) next = "study";'
      ' switch (next) { case "home": break; case "learn": break;'
      ' default: break; } } void go() { showPage("learn"); } }')
    # REWRITTEN targets study/profile need not be cases in the synthetic
    # tree; checker only pins the rewrite lines themselves.
    w("android/app/src/main/AndroidManifest.xml",
      '<manifest><application>'
      '<activity android:name=".MainActivity"/></application></manifest>')
    for d in ("values", "values-en", "values-de"):
        w(f"android/app/src/main/res/{d}/strings.xml",
          '<resources><string name="a">A</string></resources>')
    w("content/specialist-mini-tracks.json",
      json.dumps({"tracks": [], "artefacts": []}))
    w("content/licence-pathway.json",
      json.dumps({"specialistTracks": [], "specialistArtefacts": []}))
    w("content/vocabulary-extension.json", json.dumps({"terms": []}))
    w("content/glossary.json", json.dumps({"terms": []}))
    if mutate:
        mutate(root, w)
    return root


def run(root):
    r = subprocess.run([sys.executable, CHECKER, root],
                       capture_output=True, text=True, timeout=60)
    return r.returncode, r.stdout + r.stderr


class WireallW6GateTest(unittest.TestCase):
    def check(self, mutate, expect_fail, needle=""):
        root = tempfile.mkdtemp()
        try:
            build_tree(root, mutate)
            code, out = run(root)
            self.assertEqual(code != 0, expect_fail, out)
            if needle:
                self.assertIn(needle, out)
        finally:
            shutil.rmtree(root)

    def test_clean_tree_passes(self):
        self.check(None, False, "WIREALL W6 GATE: PASS")

    def test_unregistered_asset_fails(self):
        self.check(lambda r, w: w("android/app/src/main/assets/new.json", "{}"),
                   True, "unregistered asset")

    def test_missing_whitelisted_asset_fails(self):
        self.check(lambda r, w: os.remove(
            os.path.join(r, "android/app/src/main/assets/x.json")),
            True, "missing")

    def test_missing_required_key_fails(self):
        self.check(lambda r, w: w("content/x.json", '{"other": 1}'),
                   True, "missing key terms")

    def test_unknown_nav_target_fails(self):
        def m(r, w):
            p = os.path.join(r, "android/app/src/main/java/com/pitchcraft/"
                                "coach/MainActivity.java")
            open(p, "a").write('class Z { void z(MainActivity a)'
                               ' { a.showPage("engines"); } }')
        self.check(m, True, "unknown nav target engines")

    def test_registered_route_without_case_fails(self):
        def m(r, w):
            p = os.path.join(r, "android/app/src/main/java/com/pitchcraft/"
                                "coach/RouteRegistry.java")
            s = open(p).read().replace(
                'add("learn"', 'add("engines", "engines", "home", "x", "X", true);'
                                ' add("learn"')
            open(p, "w").write(s)
        self.check(m, True, "without dispatch case engines")

    def test_string_parity_fails(self):
        self.check(lambda r, w: w(
            "android/app/src/main/res/values-en/strings.xml",
            "<resources></resources>"), True, "values-en missing a")

    def test_missing_js_suite_fails(self):
        self.check(lambda r, w: os.remove(os.path.join(r, "tests/x.test.js")),
                   True, "js suite missing")

    def test_java_suite_without_test_annotation_fails(self):
        self.check(lambda r, w: w(
            "android/app/src/test/java/com/pitchcraft/coach/XTest.java",
            "class XTest { void t() {} }"), True, "no @Test")


    def test_dual_source_drift_fails(self):
        self.check(lambda r, w: w(
            "content/specialist-mini-tracks.json",
            json.dumps({"tracks": [{"id": "x"}], "artefacts": []})),
            True, "specialist tracks drift")

if __name__ == "__main__":
    unittest.main()
