#!/usr/bin/env python3
"""Tests for render_delta_gate (proof-2031)."""
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import render_delta_gate as gate

OLD_SHA = "a" * 40
NEW_SHA = "b" * 40


def manifest(sha, frames):
    return {"candidate_sha": sha, "count": len(frames),
            "files": [{"name": n, "sha256": d} for n, d in sorted(frames.items())]}


def base_frames(n=140):
    frames = {f"shot-{i:03d}.png": f"digest-{i}" for i in range(n)}
    frames["rp-320-home.png"] = "d320"
    frames["rp-320xl-board.png"] = "d320xl"
    frames["rp-de-home.png"] = "dde"
    frames["rp-hero-home.png"] = "dhero"
    return frames


class RenderDeltaGateTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, name, data):
        path = self.dir / name
        path.write_text(json.dumps(data))
        return str(path)

    def run_gate(self, old, new, expect=NEW_SHA):
        return gate.check(self.write("old.json", old),
                          self.write("new.json", new), expect)

    def test_changed_and_new_are_the_only_survivors(self):
        old = base_frames()
        new = dict(old, **{"shot-001.png": "changed", "extra.png": "new"})
        problems, report = self.run_gate(manifest(OLD_SHA, old),
                                         manifest(NEW_SHA, new))
        self.assertEqual(problems, [])
        self.assertEqual(report["survivors"], ["extra.png", "shot-001.png"])
        self.assertEqual(report["identical_count"], len(old) - 1)

    def test_stale_manifest_fails_closed(self):
        frames = base_frames()
        problems, _ = self.run_gate(manifest(OLD_SHA, frames),
                                    manifest(OLD_SHA, frames))
        self.assertTrue(any("stale evidence" in p for p in problems))
        self.assertTrue(any("same-head" in p for p in problems))

    def test_removed_frame_fails(self):
        old = base_frames()
        new = dict(old)
        del new["shot-002.png"]
        problems, report = self.run_gate(manifest(OLD_SHA, old),
                                         manifest(NEW_SHA, new))
        self.assertTrue(any("removed frames (1)" in p for p in problems))
        self.assertEqual(report["removed"], ["shot-002.png"])

    def test_coverage_floor_and_classes_fail(self):
        small = {"rp-320-home.png": "x", "rp-hero-home.png": "y"}
        problems, _ = self.run_gate(manifest(OLD_SHA, base_frames()),
                                    manifest(NEW_SHA, small))
        self.assertTrue(any("floor" in p for p in problems))
        self.assertTrue(any("no 320xl" in p for p in problems))
        self.assertTrue(any("no de" in p for p in problems))

    def test_malformed_manifest_fails_closed(self):
        bad = {"candidate_sha": NEW_SHA, "count": 2,
               "files": [{"name": "a.png"}]}  # no sha256
        problems, report = self.run_gate(manifest(OLD_SHA, base_frames()), bad)
        self.assertTrue(problems)
        self.assertEqual(report, {})

    def test_count_mismatch_and_duplicate_fail_closed(self):
        frames = base_frames()
        data = manifest(NEW_SHA, frames)
        data["count"] = len(frames) + 1
        problems, _ = self.run_gate(manifest(OLD_SHA, frames), data)
        self.assertTrue(any("count" in p for p in problems))
        dup = manifest(NEW_SHA, frames)
        dup["files"].append(dup["files"][0])
        dup["count"] = len(dup["files"])
        problems, _ = self.run_gate(manifest(OLD_SHA, frames), dup)
        self.assertTrue(any("duplicate" in p for p in problems))

    def test_cli_exit_codes(self):
        old = self.write("o.json", manifest(OLD_SHA, base_frames()))
        new_frames = dict(base_frames(), **{"shot-003.png": "changed"})
        new = self.write("n.json", manifest(NEW_SHA, new_frames))
        self.assertEqual(gate.main(["--old", old, "--new", new,
                                    "--expect-sha", NEW_SHA]), 0)
        self.assertEqual(gate.main(["--old", old, "--new", new,
                                    "--expect-sha", OLD_SHA]), 1)
        self.assertEqual(gate.main(["--old", old, "--new", "/nonexistent.json",
                                    "--expect-sha", NEW_SHA]), 1)


if __name__ == "__main__":
    unittest.main()
