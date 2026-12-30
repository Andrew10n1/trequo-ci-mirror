#!/usr/bin/env python3
"""Generator-first strict-Tifo bulk fix, arrow-fail ball-segment range.

Classification on main 62cd28a2 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict 686/1777.
This lane owns ONLY the disjoint subset of 158 scenes that fail the huge
arrow (>=15 units, 100x60 frame) while their OWN ball path already contains
a consecutive segment >=15 units (63 arrow-only, 78 arrow+ring, 15
arrow+zone, 2 arrow+ring+zone; verdict already passes in all 158). The
ball really travels that segment in the authored animation, so drawing the
pass arrow exactly along the longest ball segment (start, end and step
phase taken from the scene data, nothing invented or templated) is honest;
scenes whose ball never travels >=15 in one segment are never touched,
because a huge arrow there would falsify the scene.

Where the same scene also lacks a ring and/or space zone, those are
anchored to the new arrow's endpoint with the same rule as the enqueued
ring/zone lanes: ring snapped to the player nearest the endpoint (<=7
units, else the endpoint itself, e.g. a shot finishing away from any
player), radius 4.2; zone 18x16 centred on the endpoint, clamped
in-frame. Colour is the renderer's gold-on-violet board (deep violet
#201438, gold #E3C078); entities carry no colour and no copied Tifo
geometry/assets. Disjoint from the ring/zone lanes by construction: they
own huge-arrow scenes, these scenes fail the huge arrow.

Usage:
  visuals-tifo-arrow-ball.py fragment [--root .] [--out fragment.json]
  visuals-tifo-arrow-ball.py apply    [--root .]   # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene (asserted
before mutating), is idempotent, and prints before/after strict counts.
It does not touch pins; the integrator regenerates shared assets + pin
once per train.
"""
import argparse, json, math, re
from pathlib import Path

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

def longest_ball_segment(ents):
    """(length, step index, start, end) of the longest consecutive ball
    segment in the scene's own authored ball path, or None."""
    best = None
    for ball in ents:
        if ball["type"] != "ball":
            continue
        path = ball.get("path", [])
        for idx, (a, b) in enumerate(zip(path, path[1:])):
            seg = (math.dist(a, b), idx, a, b)
            if best is None or seg[0] > best[0]:
                best = seg
    return best

def additions(ents, fails, seg):
    """Arrow along the ball segment, plus ring/zone anchored to its end."""
    _, idx, start, end = seg
    out = [{"type": "arrow", "from": list(start), "to": list(end),
            "style": "pass", "phase": [idx, idx + 1]}]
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
    frag = {"lane": "visuals-tifo-arrow-ball",
            "rule": "arrow-fail scenes whose own ball path has a consecutive "
                    "segment >=15 units (verdict already passing); pass arrow "
                    "drawn exactly along the longest ball segment with its "
                    "step phase, ring snapped to player nearest segment end "
                    "(<=7 units, else endpoint) radius 4.2, zone 18x16 "
                    "centred on segment end clamped in-frame",
            "scenes": []}
    for lid in sorted(sp["visuals"]):
        for i in sorted(sp["visuals"][lid], key=int):
            e = sp["visuals"][lid][i]
            if "schematic" in e or "spot" in e:
                continue
            ents = e["anim"]["entities"]
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            fails = scene_fails(ents, cap)
            if "arrow" not in fails or not fails <= {"arrow", "ring", "zone"}:
                continue
            seg = longest_ball_segment(ents)
            if seg is None or seg[0] < 15:
                continue
            frag["scenes"].append({
                "id": lid, "scene": int(i), "kind": "arrow-ball",
                "fails": sorted(fails),
                "ball_segment": {"from": list(seg[2]), "to": list(seg[3]),
                                 "step": seg[1],
                                 "length": round(seg[0], 2)},
                "add": additions(ents, fails, seg)})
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
    note = (" Tifo arrow-ball batch (2026-12-29): 158 arrow-failing scenes "
            "whose own ball path travels >=15 units in one segment gained a "
            "pass arrow exactly along that segment (ring/zone anchored to "
            "its endpoint where missing); schematic/spot and ball segments "
            "under 15 untouched.")
    if "Tifo arrow-ball batch" not in sp["note"]:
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
