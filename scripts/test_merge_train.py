"""merge_train: disjoint batching, duplicate detection, safe apply.

Uses throwaway git repos in temp dirs; never touches the real tree,
never pushes (the tool has no push path at all -- pinned below).
"""
import importlib.util
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location(
    "merge_train", ROOT / "scripts" / "merge_train.py")
mt = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(mt)


def git(tree, *args):
    return subprocess.run(
        ["git", "-C", str(tree), "-c", "user.email=t@local",
         "-c", "user.name=t", *args],
        capture_output=True, text=True, check=True)


def make_repo(path, files):
    path.mkdir(parents=True)
    git(path, "init", "-q")
    for name, body in files.items():
        (path / name).write_text(body)
    git(path, "add", "-A")
    git(path, "commit", "-qm", "base")
    return path


def make_patch(repo, out, changes):
    for name, body in changes.items():
        (repo / name).write_text(body)
    diff = git(repo, "diff").stdout
    git(repo, "checkout", "--", ".")
    out.write_text(diff)
    return out


class MergeTrainTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.repo = make_repo(self.dir / "repo",
                              {"a.txt": "a\n", "b.txt": "b\n",
                               "c.txt": "c\n"})

    def tearDown(self):
        self.tmp.cleanup()

    def test_disjoint_batching_and_overlap_deferred(self):
        p1 = make_patch(self.repo, self.dir / "1.patch", {"a.txt": "a1\n"})
        p2 = make_patch(self.repo, self.dir / "2.patch", {"b.txt": "b1\n"})
        p3 = make_patch(self.repo, self.dir / "3.patch", {"a.txt": "a2\n"})
        patches = mt.load_patches([str(p1), str(p2), str(p3)])
        batches = mt.batches(patches)
        self.assertEqual([[p.path.name for p in b] for b in batches],
                         [["1.patch", "2.patch"], ["3.patch"]])

    def test_duplicate_patch_id_detected(self):
        p1 = make_patch(self.repo, self.dir / "1.patch", {"a.txt": "a1\n"})
        copy = self.dir / "copy.patch"
        copy.write_text(p1.read_text())
        patches = mt.load_patches([str(p1), str(copy)])
        self.assertEqual(len(mt.duplicates(patches)), 1)
        self.assertEqual(mt.cmd_apply(patches, self.repo), 1)

    def test_apply_disjoint_train(self):
        p1 = make_patch(self.repo, self.dir / "1.patch", {"a.txt": "a1\n"})
        p2 = make_patch(self.repo, self.dir / "2.patch", {"b.txt": "b1\n"})
        patches = mt.load_patches([str(p1), str(p2)])
        self.assertEqual(mt.cmd_apply(patches, self.repo), 0)
        self.assertEqual((self.repo / "a.txt").read_text(), "a1\n")
        self.assertEqual((self.repo / "b.txt").read_text(), "b1\n")

    def test_apply_refuses_dirty_tree(self):
        (self.repo / "c.txt").write_text("dirty\n")
        p1 = make_patch(self.repo, self.dir / "1.patch", {"a.txt": "a1\n"})
        # make_patch checked out a.txt only via diff checkout of all;
        # re-dirty after patch creation:
        (self.repo / "c.txt").write_text("dirty\n")
        patches = mt.load_patches([str(p1)])
        self.assertEqual(mt.cmd_apply(patches, self.repo), 2)
        self.assertEqual((self.repo / "a.txt").read_text(), "a\n")

    def test_failed_patch_stops_train_and_is_named(self):
        p1 = make_patch(self.repo, self.dir / "1.patch", {"a.txt": "a1\n"})
        bad = self.dir / "bad.patch"
        bad.write_text(
            "diff --git a/b.txt b/b.txt\n--- a/b.txt\n+++ b/b.txt\n"
            "@@ -1 +1 @@\n-nonexistent context\n+b2\n")
        patches = mt.load_patches([str(p1), str(bad)])
        self.assertEqual(mt.cmd_apply(patches, self.repo), 1)
        # Earlier disjoint patch applied, failed one did not half-apply.
        self.assertEqual((self.repo / "a.txt").read_text(), "a1\n")
        self.assertEqual((self.repo / "b.txt").read_text(), "b\n")

    def test_no_push_path(self):
        source = (ROOT / "scripts" / "merge_train.py").read_text()
        self.assertNotIn('"push"', source)
        self.assertNotIn("'push'", source)


if __name__ == "__main__":
    unittest.main()
