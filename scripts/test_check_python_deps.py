"""Tests for check_python_deps: declaration check only, installs nothing."""
import tempfile
import unittest
from pathlib import Path

import check_python_deps


def make_tree(root, files):
    for rel, text in files.items():
        path = Path(root) / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")


class CheckPythonDepsTest(unittest.TestCase):
    def run_check(self, files):
        with tempfile.TemporaryDirectory() as tmp:
            make_tree(tmp, files)
            return check_python_deps.check(Path(tmp))

    def test_stdlib_only_passes_with_empty_manifest(self):
        problems = self.run_check({
            "scripts/requirements.txt": "# nothing third-party\n",
            "scripts/tool.py": "import json\nfrom pathlib import Path\n",
        })
        self.assertEqual(problems, [])

    def test_declared_pinned_import_passes(self):
        problems = self.run_check({
            "scripts/requirements.txt": "Pillow==11.3.0\n",
            "scripts/visual.py": "from PIL import Image\n",
        })
        self.assertEqual(problems, [])

    def test_undeclared_import_fails(self):
        problems = self.run_check({
            "scripts/requirements.txt": "# empty\n",
            "scripts/visual.py": "import requests\n",
        })
        self.assertEqual(len(problems), 1)
        self.assertIn("requests", problems[0])

    def test_mapped_but_unpinned_import_fails(self):
        problems = self.run_check({
            "scripts/requirements.txt": "pandas\n",
            "scripts/tool.py": "import pandas\n",
        })
        self.assertTrue(any("not pinned" in p for p in problems))
        self.assertTrue(any("needs pinned" in p for p in problems))

    def test_unused_pin_fails(self):
        problems = self.run_check({
            "scripts/requirements.txt": "numpy==2.3.3\n",
            "scripts/tool.py": "import json\n",
        })
        self.assertEqual(len(problems), 1)
        self.assertIn("not imported", problems[0])

    def test_local_module_import_is_not_third_party(self):
        problems = self.run_check({
            "scripts/requirements.txt": "# empty\n",
            "scripts/helper.py": "VALUE = 1\n",
            "scripts/test_helper.py": "import helper\n",
        })
        self.assertEqual(problems, [])

    def test_missing_manifest_fails(self):
        problems = self.run_check({"scripts/tool.py": "import json\n"})
        self.assertEqual(problems, ["scripts/requirements.txt is missing"])


if __name__ == "__main__":
    unittest.main()
