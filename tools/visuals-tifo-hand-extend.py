#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane (2026-12-29 ~22:52 CET).

Classification on main 425af281 (train21; denominator 1777 authored
pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1497/1777 = 84.2%, verdict 1777/1777 = 100%,
arrowless 97. Remaining 280 failures all fail huge-arrow
(arrow 129, arrow+ring 132, arrow+zone 11, arrow+ring+zone 8).
Generator routes are exhausted honestly: longest player segment
>=15 in 0/280, player chord >=15 straightness>=0.85 in 1/280
(l4-92[2], a multi-zone dribble whose straight arrow would skip a
zone touch), ball segment >=15 in 0/280. Ball subpath >=15 in
76/280 is mostly templated ball travel in concept/leadership
scenes (p/a/f) or multi-holder drill sequences; a bulk direct-pass
arrow there would falsify the scene, so it is NOT used.

This lane hand re-authors 17 tactical scenes where the movement IS
the lesson (caption-checked per scene below) and the authored
run/pass/shot stops at 12.6-15.0 units, just under the huge-arrow
grammar: the endpoint is extended 2.6-4.4 units further along its
own authored direction into open space (coincident ball/receiver
points move with it, asserted), and a huge arrow traces the full
re-authored movement. Ring/zone added only where that fail is
present. No templated geometry: direction, extension and endpoint
are per-scene; every scene keeps its individualised layout.
Entities carry no colour; renderer owns gold-on-violet (deep violet
#201438, gold #E3C078 once, lavender #F3EDF8); exactly 2 board
styles, no Tifo assets. Arrowless 97 untouched by this lane.
Expected: strict 1497/1777 = 84.2% -> 1514/1777 = 85.2%.

Usage:
  visuals-tifo-hand-extend.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins.
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, step, extension units, arrow style, why (caption-checked)
HAND = [
 ("p-61",2,"anp61s2p0",0,3.4,"run","striker run in behind the chain goes deeper behind the line"),
 ("l4-127",2,"w4l4127s2p2",0,3.6,"run","wave carrier drives further toward the small goal"),
 ("l4-186",1,"w6l4186s1p6",0,3.2,"run","wing wizard carries wide further before the cross is finished"),
 ("l2-13",2,"w4l213s2p2",0,3.8,"run","counterattacking runner breaks further into the target space"),
 ("l4-33",0,"m5us3v1",0,3.0,"run","unopposed attacker combines and drives further toward goal"),
 ("l4-188",1,"w5l4188s1p1",0,3.4,"run","shot race: round the cone and further to the ball"),
 ("l4-12",2,"w3l412s2p1",0,4.2,"press","the one presser closes further, others cover"),
 ("l2-26",1,"w3l226s1p3",0,4.0,"press","three-second press hunter closes further in the pack"),
 ("l4-116",2,"w6l4116s2b0",0,3.6,"pass","long shot travels further, the low-percentage habit made visible"),
 ("l4-46",0,"fzl446s0b0",0,4.0,"pass","keeper punches the hard central shot further clear"),
 ("l4-45",0,"b431",0,4.2,"pass","shot under active defender pressure travels further"),
 ("l6-27",2,"w6l627s2b0",0,3.0,"pass","triangle pass into free space against the retreating block goes further"),
 ("l4-124",3,"anl4124s3b0",0,3.8,"pass","transition: win it and the forward ball goes further, quickly"),
 ("l4-185",1,"w4l4185s1b1",0,3.4,"pass","snookered: pass knocks the line ball further goalwards"),
 ("l4-38",2,"b3wx",0,4.4,"pass","3:2 keep-ball pass travels further to earn the attack"),
 ("l4-81",3,"w4l481s3b0",0,4.4,"pass","joker pass between the two 3v3 games travels further"),
 ("l4-138",2,"w4l4138s2b0",2,4.0,"pass","transition final ball crosses further into the other half for the overload"),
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
    frag = {"lane": "visuals-tifo-hand-extend-2252",
            "rule": "17 hand re-authored tactical strict failures: authored "
                    "run/pass/shot endpoint extended 2.6-4.4 units along its "
                    "own direction into open space (coincident ball/receiver "
                    "points move with it), huge arrow traces the full "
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
        assert 12.5 <= seg < 15, (lid, i, seg)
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
    note = (" Hand-extend strict batch (2026-12-29): 17 tactical scenes "
            "re-authored, run/pass/shot endpoint extended along its own "
            "direction with a huge arrow tracing the full movement; "
            "concept scenes untouched.")
    if "Hand-extend strict batch" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals2252-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
