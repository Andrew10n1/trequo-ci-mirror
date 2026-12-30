#!/usr/bin/env python3
"""Tests for render_coverage_gate (proof-2131)."""
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import render_coverage_gate as gate

SHA = "a" * 40


def manifest(names, sha=SHA, count=None):
    files = [{"name": n, "sha256": "0" * 64} for n in names]
    return {"candidate_sha": sha, "count": len(files) if count is None else count,
            "files": files}


def full_names():
    return [gate.cell_candidates(s, c)[0]
            for s in gate.SURFACES for c in gate.CLASSES]


class CoverageGateTest(unittest.TestCase):
    def write(self, data):
        tmp = tempfile.NamedTemporaryFile("w", suffix=".json", delete=False)
        json.dump(data, tmp)
        tmp.close()
        return tmp.name

    def test_full_matrix_no_missing(self):
        present, missing = gate.coverage(set(full_names()))
        self.assertEqual((len(present), missing), (78, []))

    def test_search_matchlab_absent_is_12_missing(self):
        names = {n for n in full_names()
                 if "search" not in n and "matchlab" not in n}
        present, missing = gate.coverage(names)
        self.assertEqual(len(present), 66)
        self.assertEqual(len(missing), 12)
        self.assertIn("search/de", missing)
        self.assertIn("matchlab/320xl", missing)

    def test_coach_lesson_real_frames_and_missing_cells(self):
        # Exact frame names from the 50afc72b publish (149 frames).
        present, missing = gate.coverage(
            {"edit-coach.png", "edit-lesson.png",
             "rp-de-lesson-visual.png"})
        self.assertEqual(sorted(present),
                         ["coach/base", "lesson/base", "lesson/de"])
        for cell in ("coach/end", "coach/xl", "coach/320",
                     "coach/320xl", "coach/de", "lesson/end",
                     "lesson/xl", "lesson/320", "lesson/320xl"):
            self.assertIn(cell, missing)

    def test_dark_variant_satisfies_cell(self):
        present, _ = gate.coverage({"rp-320xl-profile-dark.png"})
        self.assertEqual(present, ["profile/320xl"])

    def test_cli_pass_at_baseline(self):
        path = self.write(manifest(full_names()))
        self.assertEqual(gate.main(["--manifest", path, "--expect-sha", SHA]), 0)

    def test_cli_stale_fails_closed(self):
        path = self.write(manifest(full_names()))
        self.assertEqual(
            gate.main(["--manifest", path, "--expect-sha", "b" * 40]), 1)

    def test_cli_regression_over_baseline_fails(self):
        path = self.write(manifest(full_names()[:10]))
        self.assertEqual(gate.main(["--manifest", path, "--expect-sha", SHA]), 1)

    def test_malformed_count_and_duplicate_fail(self):
        for bad in (manifest(full_names(), count=1),
                    manifest(full_names() + full_names()[:1]),
                    {"candidate_sha": SHA, "count": 1,
                     "files": [{"name": "x.png"}]}):
            path = self.write(bad)
            self.assertEqual(
                gate.main(["--manifest", path, "--expect-sha", SHA]), 1)


if __name__ == "__main__":
    unittest.main()
