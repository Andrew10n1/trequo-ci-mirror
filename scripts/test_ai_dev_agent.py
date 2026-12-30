import unittest

from ai_dev_agent import PatchRejected, allowed_path, is_test_path, validate_patch


def diff(path, removed="", added=""):
    removed_line = f"-{removed}\n" if removed else ""
    return (
        f"diff --git a/{path} b/{path}\n"
        f"--- a/{path}\n+++ b/{path}\n@@ -1 +1 @@\n"
        f"{removed_line}+{added}\n"
    )


class AgentPatchSafetyTests(unittest.TestCase):
    def test_allowed_application_and_test_paths(self):
        self.assertTrue(allowed_path("android/app/src/main/java/com/pitchcraft/coach/CoachApi.java"))
        self.assertTrue(allowed_path("android/app/src/test/java/com/pitchcraft/coach/CoachApiTest.java"))
        self.assertTrue(allowed_path("api/tutor.js"))
        self.assertTrue(allowed_path("tests/api.test.js"))

    def test_protected_and_out_of_scope_paths_are_rejected(self):
        for path in (
            "AGENTS.md",
            ".github/workflows/ci.yml",
            ".mlai/CONVENTIONS.md",
            "scripts/ai_dev_agent.py",
            "package.json",
            "android/app/build.gradle",
            "content/quality-review.json",
            "docs/requirements.md",
            "api/.env.local",
            "api/private-key.pem",
        ):
            self.assertFalse(allowed_path(path), path)

    def test_path_traversal_and_absolute_paths_are_rejected(self):
        self.assertFalse(allowed_path("../api/tutor.js"))
        self.assertFalse(allowed_path("/api/tutor.js"))
        self.assertFalse(allowed_path("api/../AGENTS.md"))

    def test_production_change_requires_a_test_change(self):
        patch = diff("api/tutor.js", "old()", "new()")
        with self.assertRaisesRegex(PatchRejected, "regression test"):
            validate_patch(patch)

    def test_test_assertion_removal_is_rejected(self):
        patch = diff("tests/api.test.js", "assert.equal(actual, expected);", "assert.ok(true);")
        with self.assertRaisesRegex(PatchRejected, "Removing any existing test line"):
            validate_patch(patch)

    def test_additive_test_patch_is_allowed(self):
        patch = diff("tests/api.test.js", "", "assert.equal(actual, expected);")
        self.assertEqual(validate_patch(patch), ["tests/api.test.js"])

    def test_deletions_symlinks_binary_and_renames_are_rejected(self):
        with self.assertRaises(PatchRejected):
            validate_patch("diff --git a/api/a.js b/api/a.js\ndeleted file mode 100644\n")
        with self.assertRaises(PatchRejected):
            validate_patch("diff --git a/api/a.js b/api/a.js\nnew file mode 120000\n")
        with self.assertRaises(PatchRejected):
            validate_patch("diff --git a/api/a.js b/api/a.js\nGIT binary patch\n")
        with self.assertRaises(PatchRejected):
            validate_patch("diff --git a/api/a.js b/api/b.js\nrename from api/a.js\nrename to api/b.js\n")

    def test_rename_from_protected_file_is_rejected(self):
        patch = (
            "diff --git a/AGENTS.md b/api/tutor.js\n"
            "--- a/AGENTS.md\n+++ b/api/tutor.js\n@@ -1 +1 @@\n-old\n+new\n"
        )
        with self.assertRaisesRegex(PatchRejected, "File renames or cross-path"):
            validate_patch(patch)

    def test_production_changes_with_additive_test_lines_are_allowed(self):
        patch = diff("api/tutor.js", "old()", "new()") + diff(
            "tests/api.test.js", "", "assert.equal(actual, expected);"
        )
        self.assertEqual(
            validate_patch(patch),
            ["api/tutor.js", "tests/api.test.js"],
        )

    def test_unknown_test_file_suffix_does_not_get_test_privileges(self):
        self.assertFalse(is_test_path("api/tutor.js"))
        self.assertTrue(is_test_path("api/tutor.test.js"))


if __name__ == "__main__":
    unittest.main()
