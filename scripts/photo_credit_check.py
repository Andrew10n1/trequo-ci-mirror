#!/usr/bin/env python3
"""Lint: every bundled photo carries a source/caption entry.

Real photography only — no AI-generated photos. A photo is not done when its file
lands under ``android/app/src/main/assets/photos/``; it is done when
``docs/photo-credits.md`` has a row for it. This check enforces that, so a photo
can never slip in uncredited:

1. Every bundled photo file has exactly one row in exactly one of the doc's two
   credit tables, and every row names a file that is actually bundled.
2. Legacy table (``| File | Pixels | sha256 (first 12) | Place |``) — the
   grandfathered record for the 18 photos bundled 9–10 Dec 2026. Its Place
   column is the caption; its "Source and licence: not recorded" note is the
   source statement for those files. New photos must NOT go in this table.
3. New-photos table (``| File | Spot(s) | Subject | Caption | Source |``) — every
   row needs a non-empty caption and a real source (author + licence + origin).
   A bare ``TBD``, ``TODO``, ``?`` or empty cell is not a source, and every spot
   id in a row must exist in ``ClubPhotoSpots.java``.
4. Every bundled photo is named in ``ClubPhotoSpots.java`` (bundled but unshown
   photos do not ship).

The check cannot verify that a source is *true* — only that one is stated.
The 18 grandfathered files state honestly that their original author/licence
was not recorded at bundling (see docs/photo-credits.md); new rows must name
the author and licence, and the table must be updated with them before any
public distribution.

Usage: ``python3 scripts/photo_credit_check.py [--root <repo-root>]``
Exit 0 when every photo is credited, 1 otherwise. Standard library only.
"""

import argparse
import pathlib
import re
import sys

PHOTOS_DIR = pathlib.Path("android/app/src/main/assets/photos")
CREDITS_MD = pathlib.Path("docs/photo-credits.md")
SPOTS_JAVA = pathlib.Path(
    "android/app/src/main/java/com/pitchcraft/coach/ClubPhotoSpots.java"
)
IMAGE_EXTENSIONS = {".jpg", ".jpeg", ".png", ".webp"}
PLACEHOLDER_SOURCES = {"", "tbd", "todo", "tbc", "?", "-", "n/a", "unknown", "none"}

LEGACY_HEADER = ["file", "pixels", "sha256 (first 12)", "place"]
NEW_HEADER = ["file", "spot(s)", "subject", "caption", "source"]


def repo_root(explicit=None):
    if explicit:
        return pathlib.Path(explicit)
    return pathlib.Path(__file__).resolve().parent.parent


def parse_tables(text):
    """Return ({header: [rows]}, errors): rows are dicts keyed by the header."""
    tables = {}
    errors = []
    lines = text.splitlines()
    i = 0
    while i < len(lines):
        cells = [c.strip() for c in lines[i].strip().strip("|").split("|")]
        header = [c.lower() for c in cells]
        if header in (LEGACY_HEADER, NEW_HEADER):
            key = tuple(header)
            rows = []
            i += 1
            while i < len(lines):
                stripped = lines[i].strip()
                if not stripped.startswith("|"):
                    break
                row_cells = [c.strip() for c in stripped.strip("|").split("|")]
                if len(row_cells) == len(header) and all(
                    set(c) <= set("-: ") for c in row_cells
                ):
                    i += 1
                    continue  # separator row
                if len(row_cells) != len(header):
                    errors.append(
                        "docs/photo-credits.md: malformed table row (want %d cells): %s"
                        % (len(header), stripped)
                    )
                    i += 1
                    continue
                rows.append(dict(zip(header, row_cells)))
                i += 1
            if key in tables:
                errors.append(
                    "docs/photo-credits.md: duplicate table with header %s" % (header,)
                )
            tables[key] = rows
            continue
        i += 1
    if tuple(LEGACY_HEADER) not in tables:
        errors.append(
            "docs/photo-credits.md has no legacy '| File | Pixels | sha256 (first 12) | Place |' table"
        )
    if tuple(NEW_HEADER) not in tables:
        errors.append(
            "docs/photo-credits.md has no new-photos '| File | Spot(s) | Subject | Caption | Source |' table"
        )
    return tables, errors


def parse_spots(java_text):
    """Return (spot_ids, quoted_names) from ClubPhotoSpots.java.

    A bundled photo counts as named when its file stem appears as a quoted
    string in the file — the SPOTS table is the only place photo names occur,
    so no filename-prefix assumption is needed.
    """
    spot_ids = set(re.findall(r'new\s+Spot\("([^"]*)"', java_text))
    # "*" not "+": the file has empty strings (""), and "+" would skip them and
    # mis-pair every quote that follows.
    quoted_names = set(re.findall(r'"([^"]*)"', java_text))
    return spot_ids, quoted_names


def stem_of(name):
    """File stem of a table File value: the legacy table carries the extension
    (``team-messi-barca.jpg``), the new table does not — both mean the same photo."""
    name = name.strip()
    for ext in (".jpg", ".jpeg", ".png", ".webp"):
        if name.lower().endswith(ext):
            return name[: -len(ext)]
    return name


def check(root):
    """Return a list of error strings; empty means every photo is credited."""
    root = pathlib.Path(root)
    errors = []
    photos_dir = root / PHOTOS_DIR
    credits_md = root / CREDITS_MD
    spots_java = root / SPOTS_JAVA

    if not photos_dir.is_dir():
        return ["missing photos directory: %s" % PHOTOS_DIR]
    if not credits_md.is_file():
        return ["missing credits file: %s" % CREDITS_MD]
    if not spots_java.is_file():
        return ["missing spots file: %s" % SPOTS_JAVA]

    bundled = {}
    for path in sorted(photos_dir.iterdir()):
        if path.is_file() and path.suffix.lower() in IMAGE_EXTENSIONS:
            if path.stem in bundled:
                errors.append(
                    "duplicate photo stem %r: %s and %s"
                    % (path.stem, bundled[path.stem], path.name)
                )
            bundled[path.stem] = path.name

    tables, parse_errors = parse_tables(credits_md.read_text(encoding="utf-8"))
    errors.extend(parse_errors)
    legacy = tables.get(tuple(LEGACY_HEADER), [])
    new = tables.get(tuple(NEW_HEADER), [])

    credited = {}
    for row in legacy:
        name = stem_of(row["file"])
        if name in credited:
            errors.append("docs/photo-credits.md: duplicate row for %r" % name)
        credited[name] = ("legacy", row)
        if not row["place"]:
            errors.append("docs/photo-credits.md: legacy row %r has no place (caption)" % name)
        if name not in bundled:
            errors.append(
                "docs/photo-credits.md: legacy row %r is credited but not bundled under %s"
                % (name, PHOTOS_DIR)
            )
    for row in new:
        name = stem_of(row["file"])
        if name in credited:
            if credited[name][0] == "legacy":
                errors.append(
                    "docs/photo-credits.md: %r has a row in both credit tables" % name
                )
            else:
                errors.append("docs/photo-credits.md: duplicate row for %r" % name)
        credited[name] = ("new", row)
        if not row["caption"]:
            errors.append("docs/photo-credits.md: %r has no caption" % name)
        if row["source"].strip().lower().strip(".,") in PLACEHOLDER_SOURCES:
            errors.append(
                "docs/photo-credits.md: %r has no real source (author + licence + origin)"
                % name
            )
        if name not in bundled:
            errors.append(
                "docs/photo-credits.md: %r is credited but not bundled under %s"
                % (name, PHOTOS_DIR)
            )

    for stem, filename in bundled.items():
        if stem not in credited:
            errors.append(
                "%s has no row in docs/photo-credits.md (add file, spots, caption, source)"
                % filename
            )

    spot_ids, photo_names = parse_spots(spots_java.read_text(encoding="utf-8"))
    for stem in bundled:
        if stem not in photo_names:
            errors.append(
                "%s is bundled but not named in ClubPhotoSpots.java (bundled but unshown photos do not ship)"
                % bundled[stem]
            )
    for row in new:
        for spot in [s.strip() for s in row["spot(s)"].split(",") if s.strip()]:
            if spot_ids and spot not in spot_ids:
                errors.append(
                    "docs/photo-credits.md: %r names unknown spot %r" % (row["file"], spot)
                )

    return errors


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", default=None, help="repo root (default: parent of scripts/)")
    args = parser.parse_args(argv)
    errors = check(repo_root(args.root))
    if errors:
        for error in errors:
            print("photo_credit_check: FAIL: %s" % error)
        print("photo_credit_check: %d problem(s)" % len(errors))
        return 1
    photos = [
        p.name
        for p in sorted((repo_root(args.root) / PHOTOS_DIR).iterdir())
        if p.is_file() and p.suffix.lower() in IMAGE_EXTENSIONS
    ]
    print("photo_credit_check: OK (%d photo(s) credited)" % len(photos))
    return 0


if __name__ == "__main__":
    sys.exit(main())
