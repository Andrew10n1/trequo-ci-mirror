#!/usr/bin/env python3
"""Strict-Tifo player-run generator lane (2026-12-29 ~22:01 CET).

Classification on main 3c4ca9ef (train19; rescore definition,
denominator 1777 authored pitch scenes excl. 112 schematic + 49
spot, never shrunk): strict-Tifo 1443/1777 = 81.2%, verdict 2-3
words 1777/1777 = 100%, arrowless 97. Failures 334: arrow 158,
arrow+ring 154, arrow+zone 12, arrow+ring+zone 8, ring 2.
This lane owns the generator-reachable subset only (54 scenes):
 A) 38 arrow-fail scenes whose longest PLAYER consecutive path
    segment is >=15 units -- added run arrow traces that exact
    segment endpoint-to-endpoint;
 B) 14 arrow-fail scenes (no A segment) whose longest player
    start-to-end displacement is >=15 with straightness
    (displacement/path length) >=0.85 -- run arrow traces the
    player's own start-to-end line, intermediate points lie on it;
 C) 2 ring-only scenes -- ring snapped to the player nearest the
    existing longest-arrow endpoint.
Ring (radius 4.2, on arrow endpoint) / 18x16 zone (centred on
endpoint, clamped in-frame) added only where that fail is present.
Arrowless 97 are NOT touched: prior hand lanes established they are
mostly concept/leadership scenes with templated ball travel or
short-mover tactical scenes (max segment <15); a bulk huge arrow
there would falsify the scene. Ball-chord arrows likewise excluded.
No templated geometry: every arrow endpoint is copied from the
scene's own authored player path. Entities carry no colour;
renderer owns gold-on-violet (deep violet #201438, gold #E3C078
once, lavender #F3EDF8); exactly 2 board styles, no Tifo assets.
Expected: strict 1443/1777 = 81.2% -> 1497/1777 = 84.2%.

Usage:
  visuals-tifo-player-run.py fragment [--root .] [--out fragment.json]
  visuals-tifo-player-run.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins.
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)
EXPECTED = {"segment": 38, "chord": 14, "ring-only": 2}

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

def zone_entity(end):
    x = min(max(end[0] - 9, 2), 80)
    y = min(max(end[1] - 8, 2), 42)
    return {"type": "zone", "rect": [r1(x), r1(y), 18, 16]}

def plen(p):
    return sum(math.dist(p[k], p[k + 1]) for k in range(len(p) - 1))

def pick(ents, fails):
    """Return (kind, source_id, frm, to) or None. Deterministic."""
    players = [x for x in ents if x["type"] == "player" and x.get("path")]
    if fails == {"ring"}:
        arrows = [x for x in ents if x["type"] == "arrow"]
        longest = max(arrows, key=lambda x: math.dist(x["from"], x["to"]))
        end = longest["to"]
        # player position nearest endpoint (any path point)
        best = None
        for x in players:
            for pt in x["path"]:
                d = math.dist(pt, end)
                if best is None or d < best[0]:
                    best = (d, x.get("id"), pt)
        if best is None or best[0] > 7:
            return ("ring-only", None, None, end)
        return ("ring-only", best[1], None, best[2])
    if "arrow" not in fails:
        return None
    seg = None
    for x in players:
        p = x["path"]
        for k in range(len(p) - 1):
            d = math.dist(p[k], p[k + 1])
            if seg is None or d > seg[0]:
                seg = (d, x.get("id"), p[k], p[k + 1])
    if seg and seg[0] >= 15:
        return ("segment", seg[1], seg[2], seg[3])
    chord = None
    for x in players:
        p = x["path"]
        if len(p) < 2 or plen(p) == 0:
            continue
        d = math.dist(p[0], p[-1])
        if chord is None or d > chord[0]:
            chord = (d, x.get("id"), p[0], p[-1], d / plen(p))
    if chord and chord[0] >= 15 and chord[4] >= 0.85:
        return ("chord", chord[1], chord[2], chord[3])
    return None

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json").read_text())
    frag = {"lane": "visuals-tifo-player-run-2201",
            "rule": "54 generator-reachable strict failures: 38 player "
                    "consecutive-segment >=15 run arrows + 14 player "
                    "chord >=15 straightness>=0.85 run arrows + 2 "
                    "ring-only snapped to arrow-end player; ring/zone "
                    "only where that fail present; arrowless 97 and "
                    "ball-chord concept scenes untouched",
            "scenes": []}
    counts = {"segment": 0, "chord": 0, "ring-only": 0}
    for lid in sorted(sp["visuals"]):
        for i in sorted(sp["visuals"][lid], key=int):
            e = sp["visuals"][lid][i]
            if "schematic" in e or "spot" in e:
                continue
            ents = e["anim"]["entities"]
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            fails = scene_fails(ents, cap)
            if not fails:
                continue
            got = pick(ents, fails)
            if got is None:
                continue
            kind, src, frm, to = got
            add = []
            if kind != "ring-only":
                arrow = {"type": "arrow", "from": frm, "to": to,
                         "style": "run", "phase": [0, 1]}
                assert math.dist(frm, to) >= 15, (lid, i)
                assert arrow not in ents, (lid, i)
                add.append(arrow)
            if "ring" in fails:
                add.append({"type": "ring", "ring": [r1(to[0]), r1(to[1]), 4.2]})
            if "zone" in fails:
                add.append(zone_entity(to))
            # simulated post-apply must be strict: no partial flips
            assert not scene_fails(add + json.loads(json.dumps(ents)), cap), (lid, i)
            counts[kind] += 1
            frag["scenes"].append({"id": lid, "scene": int(i), "kind": kind,
                                   "source_entity": src, "fails": sorted(fails),
                                   "add": add})
    # On a fresh base the pool is exactly EXPECTED; after apply the
    # scenes are strict, so the pool is empty (idempotent re-run).
    assert counts in (EXPECTED, {"segment": 0, "chord": 0, "ring-only": 0}), counts
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            ents = e["anim"]["entities"]
            arrowless += not [x for x in ents if x["type"] == "arrow"]
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless

def apply(root):
    sp, cur, frag = build(root)
    before = counts(sp, cur)
    for s in frag["scenes"]:
        lid, i = s["id"], str(s["scene"])
        e = sp["visuals"][lid][i]
        cscene = cur["lessons"][lid]["scenes"][s["scene"]]
        assert cscene["anim"]["entities"] == e["anim"]["entities"], \
            f"mirror mismatch {lid}[{i}]"
        e["anim"]["entities"] = s["add"] + e["anim"]["entities"]
        cscene["anim"]["entities"] = json.loads(json.dumps(e["anim"]["entities"]))
    after = counts(sp, cur)
    note = (" Player-run strict batch (2026-12-29): 54 scenes gained a "
            "run arrow tracing their own player path (38 segment + 14 "
            "chord) or a snapped ring (2); arrowless concept scenes "
            "untouched.")
    if "Player-run strict batch" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]}")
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
        print(f"fragment scenes {len(frag['scenes'])}")
    if a.out:
        Path(a.out).write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                               encoding="utf-8")

if __name__ == "__main__":
    main()
