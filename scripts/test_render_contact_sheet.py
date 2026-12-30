import hashlib
import json
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(__file__))
from PIL import Image
import render_contact_sheet as rcs


class ContactSheet(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.shots = os.path.join(self.tmp.name, "shots")
        os.makedirs(self.shots)

    def tearDown(self):
        self.tmp.cleanup()

    def put(self, name, size=(400, 800), color=(32, 20, 56)):
        Image.new("RGB", size, color).save(os.path.join(self.shots, name))

    def test_groups_sheets_and_manifest(self):
        self.put("rp-hero-home.png", (1644, 3564))
        self.put("rp-320-home.png", (960, 1920))
        self.put("capture-home-settled.png", (1233, 2673))
        self.put("rd-new-home.png", (1233, 2673))
        self.put("cd-1x.png", (1233, 2589))
        self.put("sm-search-empty-411.png", (1233, 2673))
        self.put("cap-wyscout-xg-withheld-de411.png", (1233, 2673))
        self.put("set-411-appearance.png", (1233, 2673))
        self.put("misc.png", (300, 300))
        rc = rcs.main([self.shots, "--candidate-sha", "abc123",
                       "--min-count", "9"])
        self.assertEqual(rc, 0)
        out = os.path.join(self.shots, "contact")
        man = json.load(open(os.path.join(out, "MANIFEST.json")))
        self.assertEqual(man["candidate_sha"], "abc123")
        self.assertEqual(man["count"], 9)
        groups = {e["name"]: e["group"] for e in man["files"]}
        self.assertEqual(groups["rp-hero-home.png"], "rp")
        self.assertEqual(groups["capture-home-settled.png"], "capture")
        self.assertEqual(groups["sm-search-empty-411.png"], "sm")
        self.assertEqual(groups["cap-wyscout-xg-withheld-de411.png"], "cap")
        self.assertEqual(groups["set-411-appearance.png"], "set")
        self.assertEqual(groups["misc.png"], "other")
        for e in man["files"]:
            path = os.path.join(self.shots, e["name"])
            self.assertEqual(
                e["sha256"],
                hashlib.sha256(open(path, "rb").read()).hexdigest())
        for sheet in man["sheets"]:
            with Image.open(os.path.join(out, sheet)) as im:
                self.assertEqual(im.format, "PNG")
                self.assertGreater(im.width, 360)

    def test_deterministic_bytes(self):
        self.put("rp-hero-home.png", (800, 1600), (10, 20, 30))
        self.put("rd-new-home.png", (800, 1600), (40, 50, 60))
        self.assertEqual(rcs.main([self.shots]), 0)
        first = {f: open(os.path.join(self.shots, "contact", f), "rb").read()
                 for f in os.listdir(os.path.join(self.shots, "contact"))}
        self.assertEqual(rcs.main([self.shots]), 0)
        second = {f: open(os.path.join(self.shots, "contact", f), "rb").read()
                  for f in os.listdir(os.path.join(self.shots, "contact"))}
        self.assertEqual(first, second)

    def test_empty_dir_fails_closed(self):
        self.assertEqual(rcs.main([self.shots]), 2)

    def test_missing_dir_fails_closed(self):
        self.assertEqual(rcs.main([os.path.join(self.tmp.name, "nope")]), 2)

    def test_min_count_guard(self):
        self.put("rp-hero-home.png")
        self.assertEqual(rcs.main([self.shots, "--min-count", "120"]), 1)

    def test_invalid_png_fails_closed(self):
        with open(os.path.join(self.shots, "rp-broken.png"), "wb") as f:
            f.write(b"not a png")
        self.assertEqual(rcs.main([self.shots]), 2)

    def test_contact_subdir_not_recounted(self):
        self.put("rp-hero-home.png")
        self.assertEqual(rcs.main([self.shots]), 0)
        self.assertEqual(rcs.main([self.shots]), 0)
        man = json.load(open(os.path.join(
            self.shots, "contact", "MANIFEST.json")))
        self.assertEqual(man["count"], 1)


if __name__ == "__main__":
    unittest.main()
