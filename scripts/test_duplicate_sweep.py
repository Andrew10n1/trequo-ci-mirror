#!/usr/bin/env python3
"""Tests for duplicate_sweep.py.

Run with the repository suite: python3 -m unittest discover -s scripts -p 'test_*.py'
or directly: python3 scripts/test_duplicate_sweep.py
"""
import os, sys, tempfile, unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import duplicate_sweep as ds

A = """package x;
class A {
    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    static TextView text(Context c, String s) { TextView t = new TextView(c); t.setText(s); t.setTextSize(14); return t; }
    void onCreate() { String brace = "}"; /* } comment */ }
}
"""
B = """package x;
class B {
    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    static TextView text(Context c, String s) { TextView t = new TextView(c); t.setText(s); t.setTextSize(16); return t; }
}
"""
C = """package x;
class C {
    private int dp(int v) { return v * 2; }
}
"""


def _tree(files):
    d = tempfile.mkdtemp()
    for name, src in files.items():
        p = os.path.join(d, name)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, "w") as fh:
            fh.write(src)
    return d


class DuplicateSweepTest(unittest.TestCase):
    def test_extract_ignores_braces_in_strings_and_comments(self):
        ms = ds.extract_methods("A.java", A)
        self.assertEqual([m["name"] for m in ms], ["dp", "text", "onCreate"])

    def test_exact_vs_skeleton(self):
        r = ds.sweep([_tree({"A.java": A, "B.java": B, "C.java": C})])
        dp, text = r["clusters"]["dp"], r["clusters"]["text"]
        self.assertEqual((dp["definitions"], dp["files"]), (3, 3))
        # A==B exact, C diverged
        self.assertEqual((dp["exact_bodies"], dp["skeletons"]), (2, 2))
        self.assertEqual(text["definitions"], 2)
        # 14 vs 16: parameterisable
        self.assertEqual((text["exact_bodies"], text["skeletons"]), (2, 1))

    def test_overlay_later_wins_and_fork_reported(self):
        r1 = _tree({"LearnHub.java": A})
        r2 = _tree({"LearnHub.java": B, "Other.java": C})
        r = ds.sweep([r1, r2])
        self.assertEqual(r["files"], 2)
        self.assertEqual(len(r["forked_paths"]), 1)
        self.assertEqual(r["forked_paths"][0]["winner"], r2)
        # B + C, not A
        self.assertEqual(r["clusters"]["dp"]["definitions"], 2)

    def test_near_duplicate_pair(self):
        body = "\n".join(f"    int x{i} = {i};" for i in range(60))
        src = "package x;\nclass %s {\n    void m() {\n" + body + "\n    }\n}\n"
        r = ds.sweep([_tree({"P.java": src % "P", "Q.java": src % "Q"})], threshold=0.80)
        self.assertEqual(len(r["near_duplicate_pairs"]), 1)
        self.assertGreater(r["near_duplicate_pairs"][0]["jaccard"], 0.9)

    def test_parallel_and_cache_match_serial(self):
        files = {f"F{i}.java": A.replace("class A", f"class F{i}")
                 for i in range(40)}
        root = _tree(files)
        serial = ds.sweep([root], workers=1, cache_dir="")
        parallel = ds.sweep([root], workers=4, cache_dir="")
        cache = tempfile.mkdtemp()
        cold = ds.sweep([root], workers=4, cache_dir=cache)
        warm = ds.sweep([root], workers=4, cache_dir=cache)
        for r in (parallel, cold, warm):
            self.assertEqual(r["helper_definitions"],
                             serial["helper_definitions"])
            self.assertEqual(r["methods"], serial["methods"])
            self.assertEqual(r["clusters"], serial["clusters"])
            self.assertEqual(r["near_duplicate_pairs"],
                             serial["near_duplicate_pairs"])

    def test_method_line_is_declaration_line(self):
        ms = ds.extract_methods("A.java", A)
        self.assertEqual(ms[0]["line"], 3)

    def test_render_md_smoke(self):
        md = ds.render_md(ds.sweep([_tree({"A.java": A})]))
        self.assertIn("Helper clusters", md)
        self.assertIn("dp", md)


if __name__ == "__main__":
    unittest.main(verbosity=2)
