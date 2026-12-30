#!/usr/bin/env python3
"""Generator-first strict-Tifo bulk fix, disjoint a/b/f/p ring/zone range.

Classification on main 3ce1e251 (rescore definition, denominator 1777 authored
pitch scenes excl. 112 schematic + 49 spot): strict 686/1777 = 38.6%. The
l-prefix lane (enqueued, not landed) owns 419 l scenes. This lane owns ONLY
the next disjoint range: a/b/f/p scenes failing only ring and/or zone --
101 scenes (a 42, b 0, f 18, p 41; ring-only 87, zone-only 9, ring+zone 5).
Those already carry a huge arrow (>=15 units, 100x60 frame) and a <=6-word
verdict, so they need no new claim and no templated scene: the ring snaps to
the player nearest the scene's OWN longest-arrow endpoint (median 0.8 units,
max 1.3 across all 101; arrow endpoint itself when no player is within 7),
radius 4.2, and the zone is 18x16 centred on that endpoint, clamped inside
the frame -- smaller than the pre-existing median 26x34 zone flagged
oversized. Colour is the renderer's gold-on-violet board (deep violet
#201438, gold #E3C078, violet #B896FF, lavender #F3EDF8); entities carry no
colour and no copied Tifo geometry/assets.

Arrow-failing, arrowless, verdict-failing, schematic and spot scenes are
never touched here; a huge arrow or a shortened verdict there could falsify
the scene, so those stay for hand-authored lanes.

Usage:
  visuals-tifo-ring-zone-abfp.py fragment [--root .] [--out fragment.json]
  visuals-tifo-ring-zone-abfp.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene (asserted before
mutating), is idempotent, and prints before/after strict counts. It does not
touch pins; the integrator regenerates shared assets + pin once per train.
Combined with the enqueued l lane (prefix-disjoint), strict would move
686/1777 -> 1206/1777 = 67.9% if both apply and exact-head proof is green.
"""
import argparse, json, math, re
from pathlib import Path

PREFIXES = ("a", "b", "f", "p")
SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

def r1(v):
    v = round(v, 1)
    return int(v) if v == int(v) else v

def scene_fails(ents, cap):
    arrows = [x for x in ents if x["type"] == "arrow"]
    huge = bool(arrows) and max(math.dist(x["from"], x["to"]) for x in arrows) >= 15
    ring = any(x["type"] == "ring" for x in ents)
    labels = [x["text"] for x in ents if x["type"] == "label"]
    verdict = bool(labels) and min(len(t.split()) for t in labels) <= 6
    space_ok = (not SPACE.search(cap + " " + " ".join(labels))) or \
        any(x["type"] == "zone" for x in ents)
    return {k for k, v in [("arrow", huge), ("ring", ring),
                           ("verdict", verdict), ("zone", space_ok)] if not v}

def additions(ents, fails):
    """Ring/zone entities derived from the scene's own longest arrow."""
    arrows = [x for x in ents if x["type"] == "arrow"]
    a = max(arrows, key=lambda x: math.dist(x["from"], x["to"]))
    end = a["to"]
    out = []
    if "zone" in fails:
        x = min(max(end[0] - 9, 2), 80)
        y = min(max(end[1] - 8, 2), 42)
        out.append({"type": "zone", "rect": [r1(x), r1(y), 18, 16]})
    if "ring" in fails:
        pts = [pt for p in ents if p["type"] == "player"
               for pt in p.get("path", [])]
        near = min(pts, key=lambda pt: math.dist(pt, end), default=None)
        c = near if near is not None and math.dist(near, end) <= 7 else end
        out.append({"type": "ring", "ring": [r1(c[0]), r1(c[1]), 4.2]})
    return out

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json")
                     .read_text())
    frag = {"lane": "visuals-tifo-ring-zone-abfp", "prefixes": list(PREFIXES),
            "rule": "a/b/f/p huge-arrow+verdict scenes failing only "
                    "ring/zone; ring snapped to player nearest own "
                    "longest-arrow endpoint (<=7 units, else endpoint), "
                    "zone 18x16 centred on endpoint clamped in-frame",
            "scenes": []}
    for lid in sorted(sp["visuals"]):
        if not lid.startswith(PREFIXES):
            continue
        for i in sorted(sp["visuals"][lid], key=int):
            e = sp["visuals"][lid][i]
            if "schematic" in e or "spot" in e:
                continue
            ents = e["anim"]["entities"]
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            fails = scene_fails(ents, cap)
            if fails and fails <= {"ring", "zone"}:
                frag["scenes"].append({
                    "id": lid, "scene": int(i), "kind": "ring-zone",
                    "fails": sorted(fails), "add": additions(ents, fails)})
    return sp, cur, frag

def strict_count(sp, cur):
    n = d = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(e["anim"]["entities"], cap)
    return n, d

def apply(root):
    sp, cur, frag = build(root)
    before = strict_count(sp, cur)
    touched = 0
    for s in frag["scenes"]:
        lid, i = s["id"], str(s["scene"])
        e = sp["visuals"][lid][i]
        cscene = cur["lessons"][lid]["scenes"][s["scene"]]
        assert cscene["anim"]["entities"] == e["anim"]["entities"], \
            f"mirror mismatch {lid}[{i}]"
        e["anim"]["entities"] = s["add"] + e["anim"]["entities"]
        cscene["anim"]["entities"] = json.loads(
            json.dumps(e["anim"]["entities"]))
        touched += 1
    after = strict_count(sp, cur)
    note = (" Tifo ring/zone a/b/f/p batch (2026-12-29): a/b/f/p-prefix "
            "huge-arrow scenes failing only ring/zone gained a ring on the "
            "player nearest their own longest-arrow endpoint and/or an "
            "18x16 space zone at that endpoint; schematic/spot/arrowless/"
            "verdict-failing untouched.")
    if "Tifo ring/zone a/b/f/p batch" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json",
                       cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {touched} scenes; strict {before[0]}/{before[1]} -> "
          f"{after[0]}/{after[1]}")
    return frag

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("cmd", choices=["fragment", "apply"])
    ap.add_argument("--root", default=".")
    ap.add_argument("--out")
    a = ap.parse_args()
    root = Path(a.root)
    if a.cmd == "apply":
        frag = apply(root)
    else:
        _, _, frag = build(root)
        print(f"fragment scenes: {len(frag['scenes'])}")
    if a.out:
        Path(a.out).write_text(json.dumps(frag, indent=1, ensure_ascii=False)
                               + "\n", encoding="utf-8")

if __name__ == "__main__":
    main()
