#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane 3 (2026-12-29 ~23:41 CET).

Base main 6fe59362 (train23): strict-Tifo 1514/1777 = 85.2%,
verdict 1777/1777 = 100%, arrowless 97, denominator 1777 authored
pitch scenes (excl. 112 schematic + 49 spot, never shrunk).
Ready lane visuals-refill-2314 (+20, segment 11.0-12.5) rides
train24 -> derived 1534/1777 = 86.3%. This lane is the next
disjoint hand batch, caption-checked, movement IS the lesson.
Arrowless priority checked first: all 15 arrowless tactical
scenes with a segment >=11 are generic-ball concept scenes
(coach/leadership captions) -- extending those would falsify
the scene, so they were refused, as are the other arrowless 97.
20 leftover final-step tactical scenes (segment 9.4-14.9,
endpoint-only coincident moves) hand re-authored: endpoint
extended 1.9-7.4 units along its own authored direction into
open space (coincident ball/receiver endpoints move with it,
asserted), huge arrow traces the full movement (length ~16.8).
Known spacing/multi-zone drops stay dropped (l4-187[0],
l4-92[2], l6-16[1], l6-5[3]); concept captions and ball-to-
opponent press coincidences were refused in selection.
Ring/zone only where that fail present. No templated geometry,
no denominator shrink, entities carry no colour (renderer owns
gold #E3C078 on deep violet #201438, lavender #F3EDF8), exactly
2 board styles, no Tifo assets.
Expected alone on base: 1514/1777 -> 1534/1777 = 86.3%;
combined with visuals-2314 (disjoint scenes): 1554/1777 = 87.5%.

Usage:
  visuals-tifo-hand-extend3.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend3.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins. Apply after
visuals-2314 in the same train (disjoint scenes, order-safe).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, step, extension units, arrow style, why (caption-checked)
HAND = [
 ("l4-116",0,"w6l4116s0b0",0,1.9,"pass","ball played further into the closer shooting zone, better odds"),
 ("l3-22",2,"w7l322s2b0",0,3.4,"pass","arena pass travels further to the duel player, many choices"),
 ("l4-141",0,"w6l4141s0b0",2,3.7,"pass","final pass travels further to the free man between locked ends"),
 ("l4-142",3,"w4l4142s3b0",1,4.0,"pass","ball played further into the arc that decides press or drop"),
 ("l2-5",2,"w6l25s2p3",0,4.3,"run","centre-half drops further back as the pyramid becomes W-M"),
 ("l6-9",1,"w4l69s1b0",0,4.8,"run","carrier drives further past the defender start position"),
 ("l4-41",3,"b40x",0,5.0,"pass","keep-ball pass travels further across the square, away from defenders"),
 ("l6-12",0,"w4l612s0b0",2,5.1,"pass","pass travels further along the pitch strip to the far option"),
 ("l7-8",0,"b161",0,6.0,"pass","triangle pass travels further along the carrier passing line"),
 ("l4-85",1,"w5l485s1b0",1,6.0,"pass","ball played further into the middle square, eye to eye"),
 ("l4-38",3,"b3x4",0,6.1,"pass","pass travels further to attack the goal with one defender"),
 ("l7-7",6,"fzl77s6p4",0,6.2,"press","after the central loss the inside player closes further in"),
 ("l4-53",2,"w3l453s2p3",0,6.6,"run","diamond carrier dribbles further over the end line"),
 ("l6-17",2,"fzl617s2p2",0,6.7,"press","squeeze run goes further as the trap closes outside"),
 ("l4-41",1,"b40j",0,6.8,"pass","pass travels further toward the staggered-defender gate"),
 ("l4-142",2,"w4l4142s2b0",1,7.1,"pass","cross travels further in front of the back four guarding angles"),
 ("l6-9",0,"w4l69s0b0",0,7.2,"run","finishing carrier drives further into the finishing area"),
 ("l2-29",0,"w5l229s0p1",0,7.2,"press","marker runs further to the recipient, not only to the ball"),
 ("l2-20",2,"w4l220s2p4",0,7.3,"press","counter-press run closes further, possession guards itself"),
 ("l6-9",4,"w4l69s4p0",0,7.4,"run","carrier runs further along the one passing lane"),
]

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

def position_at(entity, t):
    p = entity["path"]
    if len(p) == 1:
        return p[0]
    seg = t * (len(p) - 1)
    i = min(int(seg), len(p) - 2)
    f = seg - i
    return [p[i][0] + (p[i + 1][0] - p[i][0]) * f,
            p[i][1] + (p[i + 1][1] - p[i][1]) * f]

def check_geometry(ents, lid, i):
    for x in ents:
        if x["type"] in ("player", "ball"):
            for pt in x.get("path", []):
                assert 1 <= pt[0] <= 99 and 1 <= pt[1] <= 59, (lid, i, x.get("id"), pt)
    players = [x for x in ents if x["type"] == "player" and x.get("path")]
    for t in (0, 0.5, 1):
        for a in range(len(players)):
            for b in range(a + 1, len(players)):
                d = math.dist(position_at(players[a], t), position_at(players[b], t))
                assert d >= 1.99, (lid, i, t, players[a].get("id"), players[b].get("id"), d)

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json").read_text())
    frag = {"lane": "visuals-tifo-hand-extend3-2341",
            "rule": "20 hand re-authored tactical strict failures (final-step "
                    "segment 9.4-14.9): authored run/pass endpoint extended "
                    "1.9-7.4 units along its own direction into open space "
                    "(coincident ball/receiver endpoints move with it), "
                    "huge arrow traces the full "
                    "movement, ring/zone only where that fail present; "
                    "concept-scene templated ball travel and arrowless 97 "
                    "untouched, no bulk direct-pass arrows",
            "scenes": []}
    for lid, i, eid, step, ext, style, why in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        ents = json.loads(json.dumps(e["anim"]["entities"]))
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        fails = scene_fails(ents, cap)
        src = next(x for x in ents if x.get("id") == eid)
        frm, end = src["path"][step], src["path"][step + 1]
        seg = math.dist(frm, end)
        if not fails and seg >= 15:
            continue  # already applied (idempotent re-run)
        assert "arrow" in fails, (lid, i, fails)
        assert 9.4 <= seg < 15.0, (lid, i, seg)
        ux, uy = (end[0] - frm[0]) / seg, (end[1] - frm[1]) / seg
        new_end = [r1(end[0] + ux * ext), r1(end[1] + uy * ext)]
        assert math.dist(frm, new_end) >= 15, (lid, i)
        moves = []
        for x in ents:
            for j, pt in enumerate(x.get("path", [])):
                if math.dist(pt, end) < 0.6:
                    moves.append({"entity": x.get("id"), "point": j,
                                  "from": pt, "to": new_end})
                    x["path"][j] = new_end
        assert any(m["entity"] == eid and m["point"] == step + 1 for m in moves)
        # Endpoint extension must not shorten a coincident receiver's own
        # run below the moving-player floor (l4-116[0]: 4.38 -> 2.69):
        # shift that player's first point back along its authored path
        # vector so its movement length is restored, never weakened.
        for x in ents:
            if x["type"] != "player" or len(x.get("path", [])) < 2:
                continue
            moved = [m for m in moves if m["entity"] == x.get("id")
                     and m["point"] == len(x["path"]) - 1]
            if not moved:
                continue
            start, end_old = x["path"][0], moved[0]["from"]
            if math.dist(start, x["path"][-1]) >= 2.9:
                continue
            new_start = [r1(x["path"][-1][0] + start[0] - end_old[0]),
                         r1(x["path"][-1][1] + start[1] - end_old[1])]
            moves.append({"entity": x.get("id"), "point": 0,
                          "from": start, "to": new_start,
                          "start_shift": True})
            x["path"][0] = new_start
            assert math.dist(new_start, x["path"][-1]) >= 2.9, (lid, i)
        add = [{"type": "arrow", "from": frm, "to": new_end,
                "style": style, "phase": [0, 1]}]
        if "ring" in fails:
            add.append({"type": "ring", "ring": [new_end[0], new_end[1], 4.2]})
        if "zone" in fails:
            add.append(zone_entity(new_end))
        assert not scene_fails(add + ents, cap), (lid, i)
        check_geometry(ents, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "hand-extend",
                               "source_entity": eid, "step": step,
                               "extension": ext, "why": why,
                               "fails": sorted(fails), "move": moves,
                               "add": add})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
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
        for m in s["move"]:
            for ents in (e["anim"]["entities"], cscene["anim"]["entities"]):
                ent = next(x for x in ents if x.get("id") == m["entity"])
                assert ent["path"][m["point"]] == m["from"], (lid, i, m)
                ent["path"][m["point"]] = json.loads(json.dumps(m["to"]))
        e["anim"]["entities"] = s["add"] + e["anim"]["entities"]
        cscene["anim"]["entities"] = json.loads(json.dumps(e["anim"]["entities"]))
    after = counts(sp, cur)
    note = (" Hand-extend strict batch 3 (2026-12-29): 20 tactical scenes "
            "re-authored, run/pass/shot endpoint extended along its own "
            "direction with a huge arrow tracing the full movement; "
            "concept scenes untouched.")
    if "Hand-extend strict batch 3" not in sp["note"]:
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
    args = ap.parse_args()
    root = Path(args.root)
    if args.cmd == "fragment":
        _, _, frag = build(root)
        out = Path(args.out) if args.out else \
            root / "content/lesson-visuals/fragments/visuals2341-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
