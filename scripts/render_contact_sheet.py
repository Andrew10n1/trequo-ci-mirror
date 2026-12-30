#!/usr/bin/env python3
"""Contact sheets + manifest for render evidence (Pillow only).

Usage: render_contact_sheet.py SHOTS_DIR [--out DIR] [--candidate-sha SHA]
       [--min-count N] [--tile-width PX] [--per-sheet N]

Groups top-level PNGs by name prefix (cap-/sm-/set-/rp-/capture-/rd-/cd-/edit-/other),
tiles each group into labelled contact sheets under SHOTS_DIR/contact/
(so visual_compare's top-level listing is unaffected), and writes
contact/MANIFEST.json with per-file sha256/size/group plus the candidate
SHA. Deterministic: sorted names, no timestamps in images or manifest,
so two runs over the same renders produce byte-identical sheets.
Fail-closed: missing dir, zero PNGs, unreadable PNG or count below
--min-count exit nonzero -- a silently empty evidence set must never
look like a successful publish.
"""
import argparse
import hashlib
import json
import os
import sys

from PIL import Image, ImageDraw, ImageFont, UnidentifiedImageError

GROUPS = ("cap-", "sm-", "set-", "rp-", "capture-", "rd-", "cd-", "edit-")
BG = (32, 20, 56)        # Trequo deep violet #201438
LABEL_BG = (24, 14, 42)
LABEL_FG = (227, 192, 120)  # gold #E3C078
LABEL_H = 30
PAD = 8


def group_of(name):
    for prefix in GROUPS:
        if name.startswith(prefix):
            return prefix.rstrip("-")
    return "other"


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def font():
    for path in ("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                 "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        if os.path.isfile(path):
            try:
                return ImageFont.truetype(path, 15)
            except OSError:
                pass
    try:
        return ImageFont.load_default(size=15)
    except TypeError:
        return ImageFont.load_default()


def load_png(path):
    try:
        with Image.open(path) as im:
            im.load()
            if im.format != "PNG":
                raise ValueError("not a PNG (%s)" % im.format)
            return im.convert("RGB")
    except (UnidentifiedImageError, OSError, SyntaxError, ValueError) as e:
        raise ValueError("%s: invalid image: %s" % (path, e))


def make_sheets(shots_dir, out_dir, tile_width=360, per_sheet=24):
    """Return manifest dict. Raises ValueError on unusable evidence."""
    if not os.path.isdir(shots_dir):
        raise ValueError("shots dir not found: %s" % shots_dir)
    names = sorted(f for f in os.listdir(shots_dir)
                   if f.lower().endswith(".png")
                   and os.path.isfile(os.path.join(shots_dir, f)))
    if not names:
        raise ValueError("no PNG renders in %s" % shots_dir)
    os.makedirs(out_dir, exist_ok=True)
    fnt = font()
    entries, sheets = [], []
    by_group = {}
    for name in names:
        path = os.path.join(shots_dir, name)
        im = load_png(path)
        entry = {"name": name, "group": group_of(name),
                 "width": im.width, "height": im.height,
                 "bytes": os.path.getsize(path), "sha256": sha256(path)}
        entries.append(entry)
        by_group.setdefault(entry["group"], []).append((name, im))
    for group in sorted(by_group):
        items = by_group[group]
        for start in range(0, len(items), per_sheet):
            chunk = items[start:start + per_sheet]
            tiles = []
            for name, im in chunk:
                scale = tile_width / im.width
                tile_h = max(1, round(im.height * scale))
                tiles.append((name, im.size, im.resize((tile_width, tile_h),
                                              Image.LANCZOS)))
            cols = 4 if len(tiles) > 6 else max(1, min(3, len(tiles)))
            rows = (len(tiles) + cols - 1) // cols
            row_h = [0] * rows
            for i, (_, _, tile) in enumerate(tiles):
                row_h[i // cols] = max(row_h[i // cols], tile.height)
            sheet_w = cols * tile_width + (cols + 1) * PAD
            sheet_h = sum(h + LABEL_H for h in row_h) + (rows + 1) * PAD
            sheet = Image.new("RGB", (sheet_w, sheet_h), BG)
            draw = ImageDraw.Draw(sheet)
            y = PAD
            for r in range(rows):
                x = PAD
                for name, orig, tile in tiles[r * cols:(r + 1) * cols]:
                    draw.rectangle([x, y, x + tile_width - 1,
                                    y + LABEL_H - 1], fill=LABEL_BG)
                    draw.text((x + 6, y + 7),
                              "%s  %dx%d" % (name, orig[0], orig[1]),
                              fill=LABEL_FG, font=fnt)
                    sheet.paste(tile, (x, y + LABEL_H))
                    x += tile_width + PAD
                y += row_h[r] + LABEL_H + PAD
            sheet_name = "contact-%s-%02d.png" % (
                group, start // per_sheet + 1)
            sheet.save(os.path.join(out_dir, sheet_name), optimize=True)
            sheets.append(sheet_name)
    return {"count": len(entries), "sheets": sorted(sheets),
            "files": entries}


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__,
                                formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("shots")
    p.add_argument("--out", help="default: SHOTS/contact")
    p.add_argument("--candidate-sha", default="",
                   help="exact candidate SHA recorded in MANIFEST.json")
    p.add_argument("--min-count", type=int, default=1,
                   help="fail if fewer than N renders (silent-drop guard)")
    p.add_argument("--tile-width", type=int, default=360)
    p.add_argument("--per-sheet", type=int, default=24)
    args = p.parse_args(argv)
    if args.tile_width < 120 or args.per_sheet < 1 or args.min_count < 0:
        print("ERROR: bad tile/per-sheet/min-count", file=sys.stderr)
        return 2
    out = args.out or os.path.join(args.shots, "contact")
    try:
        manifest = make_sheets(args.shots, out, args.tile_width,
                               args.per_sheet)
    except ValueError as e:
        print("ERROR:", e, file=sys.stderr)
        return 2
    manifest = {"candidate_sha": args.candidate_sha, **manifest}
    with open(os.path.join(out, "MANIFEST.json"), "w") as f:
        json.dump(manifest, f, indent=2, sort_keys=True)
        f.write("\n")
    print("contact sheets: %d renders, %d sheets in %s"
          % (manifest["count"], len(manifest["sheets"]), out))
    for sheet in manifest["sheets"]:
        print("  " + sheet)
    if manifest["count"] < args.min_count:
        print("FAIL: %d renders < --min-count %d (a shot class dropped?)"
              % (manifest["count"], args.min_count), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
