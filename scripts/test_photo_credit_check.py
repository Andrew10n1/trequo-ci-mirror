#!/usr/bin/env python3
"""Tests for photo_credit_check.py — run: python3 scripts/test_photo_credit_check.py
(or: python3 -m unittest test_photo_credit_check -v, from scripts/). Stdlib only."""

import pathlib
import shutil
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

import photo_credit_check as pcc  # noqa: E402


def make_repo(root, photos, legacy_rows=(), new_rows=(), spots_java=None):
    """Build a minimal repo layout under root. photos: [filenames]."""
    photos_dir = root / pcc.PHOTOS_DIR
    photos_dir.mkdir(parents=True, exist_ok=True)
    for name in photos:
        (photos_dir / name).write_bytes(b"fake-jpeg")
    credits = root / pcc.CREDITS_MD
    credits.parent.mkdir(parents=True, exist_ok=True)
    credits.write_text(
        "# Photo credits\n\n"
        "| File | Pixels | sha256 (first 12) | Place |\n"
        "| --- | --- | --- | --- |\n"
        + "".join(legacy_rows)
        + "\n## Lint\n\n"
        "| File | Spot(s) | Subject | Caption | Source |\n"
        "| --- | --- | --- | --- | --- |\n"
        + "".join(new_rows),
        encoding="utf-8",
    )
    spots = root / pcc.SPOTS_JAVA
    spots.parent.mkdir(parents=True, exist_ok=True)
    if spots_java is None:
        names = ", ".join('"%s"' % pathlib.Path(p).stem for p in photos)
        spots_java = (
            "final class ClubPhotoSpots {\n"
            '    static final Spot[] SPOTS = { new Spot("messi", "Lionel Messi", "", "", "", %s) };\n'
            "}\n" % names
        )
    spots.write_text(spots_java, encoding="utf-8")


def legacy_row(name, place="Lionel Messi · FC Barcelona", pixels="977x554",
               sha="ee06fb5e4166"):
    return "| %s | %s | %s | %s |\n" % (name, pixels, sha, place)


def row(name, spots="messi", subject="Lionel Messi", caption="Lionel Messi",
        source="Jane Doe, CC BY-SA 4.0, https://example.test/photo.jpg"):
    return "| %s | %s | %s | %s | %s |\n" % (name, spots, subject, caption, source)


class PhotoCreditCheckTest(unittest.TestCase):
    def setUp(self):
        self.tmp = pathlib.Path(tempfile.mkdtemp(prefix="photo-check-"))
        self.addCleanup(lambda: shutil.rmtree(self.tmp, ignore_errors=True))

    def test_happy_path_passes(self):
        # One grandfathered photo in the legacy table, one new photo in the new table.
        make_repo(self.tmp, ["team-messi-barca.jpg", "coach-klopp.jpg"],
                  legacy_rows=[legacy_row("team-messi-barca")],
                  new_rows=[row("coach-klopp", spots="klopp",
                                subject="Jürgen Klopp", caption="Jürgen Klopp")],
                  spots_java='new Spot("messi", "", "", "", "", "team-messi-barca")\n'
                             'new Spot("klopp", "", "", "", "", "coach-klopp")\n')
        self.assertEqual(pcc.check(self.tmp), [])

    def test_missing_credit_row_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg", "coach-klopp.jpg"],
                  legacy_rows=[legacy_row("team-messi-barca")])
        errors = pcc.check(self.tmp)
        self.assertTrue(any("coach-klopp" in e and "no row" in e for e in errors), errors)

    def test_placeholder_source_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg"],
                  new_rows=[row("team-messi-barca", source="TBD")])
        errors = pcc.check(self.tmp)
        self.assertTrue(any("no real source" in e for e in errors), errors)

    def test_empty_caption_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg"],
                  new_rows=[row("team-messi-barca", caption="")])
        errors = pcc.check(self.tmp)
        self.assertTrue(any("no caption" in e for e in errors), errors)

    def test_legacy_row_without_place_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg"],
                  legacy_rows=[legacy_row("team-messi-barca", place="")])
        errors = pcc.check(self.tmp)
        self.assertTrue(any("no place" in e for e in errors), errors)

    def test_credited_but_not_bundled_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg"],
                  legacy_rows=[legacy_row("team-messi-barca")],
                  new_rows=[row("coach-klopp")])
        errors = pcc.check(self.tmp)
        self.assertTrue(any("not bundled" in e for e in errors), errors)

    def test_bundled_but_not_in_spots_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg", "coach-klopp.jpg"],
                  legacy_rows=[legacy_row("team-messi-barca")],
                  new_rows=[row("coach-klopp")],
                  spots_java='new Spot("messi", "", "", "", "", "team-messi-barca")\n')
        errors = pcc.check(self.tmp)
        self.assertTrue(any("not named in ClubPhotoSpots" in e for e in errors), errors)

    def test_unknown_spot_id_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg"],
                  new_rows=[row("team-messi-barca", spots="nope")])
        errors = pcc.check(self.tmp)
        self.assertTrue(any("unknown spot" in e for e in errors), errors)

    def test_duplicate_row_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg"],
                  new_rows=[row("team-messi-barca"), row("team-messi-barca")])
        errors = pcc.check(self.tmp)
        self.assertTrue(any("duplicate row" in e for e in errors), errors)

    def test_row_in_both_tables_fails(self):
        make_repo(self.tmp, ["team-messi-barca.jpg"],
                  legacy_rows=[legacy_row("team-messi-barca")],
                  new_rows=[row("team-messi-barca")])
        errors = pcc.check(self.tmp)
        self.assertTrue(any("both credit tables" in e for e in errors), errors)

    def test_real_repo_passes(self):
        """The 18 photos actually bundled are all credited, captioned and spotted."""
        repo = pathlib.Path(__file__).resolve().parent.parent
        self.assertEqual(pcc.check(repo), [])


if __name__ == "__main__":
    unittest.main()
