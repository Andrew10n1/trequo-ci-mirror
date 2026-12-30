#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane 7 (2026-12-30 ~01:31 CET).

Base main 738a9bde (train26): strict-Tifo 1574/1777 = 88.6%,
verdict 1777/1777 = 100%, arrowless 97, denominator 1777 authored
pitch scenes (excl. 112 schematic + 49 spot, never shrunk).
Ready visuals-refill-0035 (+20) and visuals-refill-0105 (+20) are
disjoint from this batch; combined derived 1634/1777 = 92.0% if
all three land (1574 -> +20 -> +20 -> +20, simulated).
Classification at exact head: failures 203/1777, all huge-arrow
(arrow-only 111, arrow+ring 79, arrow+zone 7, arrow+ring+zone 6);
arrowless 97 are concept/templated scenes, refused again -- no
bulk arrows on concept captions, block/chain standing positions,
keeper-box coincidences or known drops (l4-187[0], l6-5[3],
l6-40[1], l6-37[2], l7-7, l4-47, l4-44[2], p-61[1] chaser).
The remaining honest pool is mixed, so this lane hand-authors 20
tactical/match-situation scenes in three labelled modes: trace
(2: authored ball displacement already >=15, huge arrow traces
path start->end, nobody moves), extend (11: authored endpoint
extended along its own direction, coincident ball/receiver
endpoints move only where flagged, endpoint-only and
team-coherent asserted), author (7: static tactical scene, ball
or actor endpoint authored to the caption's next action --
shot, keeper build-out, prisoner release, quick-attack switch,
sweeper-keeper cover, gate switch, wing-back push). Ring/zone
only where that fail present. No templated geometry, no
denominator shrink, entities carry no colour (renderer owns
gold #E3C078 on deep violet #201438, lavender #F3EDF8),
exactly 2 board styles, no Tifo assets.
Expected alone on base: 1574/1777 = 88.6% -> 1594/1777 = 89.7%;
combined with ready 0035+0105 (disjoint): 1634/1777 = 92.0%.

Usage:
  visuals-tifo-hand-extend7.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend7.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins. Apply after
visuals-0035/0105 in the same train (disjoint, order-safe).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, target endpoint, style, move coincident endpoints, why
HAND = [
 ("l6-14",1,"b2ht",[50,26.8],"pass",False,"trace: ball already played into the borrowed 5-4-1 block cover"),
 ("l4-127",3,"w4l4127s3b0",[27.9,21.5],"pass",False,"trace: ball already switched to the far-goal overload side"),
 ("l4-90",0,"w3l490s0b0",[48.9,16.9],"pass",False,"pass played further into space ahead of the receiver, four-goal game"),
 ("l4-41",0,"b40d",[30.6,36.3],"pass",True,"receiver takes the pass further, sudden direction change for the 2:1 gate"),
 ("l4-34",0,"b3yw",[35.8,40.5],"pass",True,"futsal wide player takes the ball further wide, keeper plus four"),
 ("l2-26",0,"w3l226s0b0",[44.9,29],"pass",True,"pass into the next grid zone, options stay open, never three in a line"),
 ("l6-1",0,"w3l61s0b0",[82.4,30],"pass",True,"opponent nine carries further beyond the block, compact is not a plan"),
 ("p-59",2,"anp59s2p6",[53.9,39.2],"run",True,"opponent wide runner advances while the six is caught between chairs"),
 ("a-28",2,"a-28-s2-9us",[92.8,30],"run",True,"nine drives further under pressure, same ritual next step"),
 ("f-40",1,"anf40s1p4",[68.4,33.6],"press",True,"opponent eight closes further, derby pressure answered with our game"),
 ("l2-2",0,"w3l22s0b0",[59.6,25.8],"pass",False,"Magyar ball played further into the deep space England cannot mark"),
 ("l4-183",1,"w4l4183s1p1",[52,28],"run",True,"author: five passes earn the run toward the cone"),
 ("l4-54",1,"b49l",[50,16],"pass",False,"author: shot from beyond 13 metres toward the keeper, counter follows"),
 ("l7-8",1,"b16b",[43.2,30],"pass",False,"author: keeper builds through the six and makes the pitch big"),
 ("l4-52",3,"b48b",[64,22.3],"pass",False,"author: pass releases the prisoner partner in the corner gate"),
 ("l4-52",1,"b480",[65,37.1],"pass",False,"author: quick-attack switch to the far attacker against two defenders"),
 ("l2-26",2,"w3l226s2p0",[17,28.6],"run",True,"author: sweeper-keeper drops further to cover behind the high line"),
 ("l4-41",2,"b40q",[34,41],"pass",False,"author: ball switched toward the far gate, third defender gives depth"),
 ("l2-10",1,"m8us0sz",[71,47],"run",True,"author: wing-back pushes further out, eight stay central in the 3-5-2"),
 ("a-43",0,"w9a43s0p2",[85.7,35.7],"run",True,"carrier drives further attacking late, leading 1:0 as if it were 0:0"),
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
    frag = {"lane": "visuals-tifo-hand-extend7-0131",
            "rule": "20 hand re-authored tactical/match strict failures: trace (2, authored displacement already huge, nobody moves), extend (11, endpoint along its own direction, coincident endpoints only where flagged), author (7, static tactical scene endpoint authored to the caption next action); huge arrow traces the movement, ring/zone only where that fail present; concept/templated arrowless scenes untouched (2 tactical arrowless scenes authored, arrowless 97 -> 95), block/chain standing positions and keeper-box coincidences untouched, no bulk arrows",
            "scenes": []}
    for lid, i, eid, target, style, move_coincident, why in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        ents = json.loads(json.dumps(e["anim"]["entities"]))
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        fails = scene_fails(ents, cap)
        src_ent = next(x for x in ents if x.get("id") == eid)
        frm, end = src_ent["path"][0], src_ent["path"][-1]
        if not fails:
            continue  # already applied (idempotent re-run)
        assert "arrow" in fails, (lid, i, fails)
        new_end = target
        assert math.dist(frm, new_end) >= 15, (lid, i, frm, new_end)
        ext = round(math.dist(end, new_end), 1)
        moves = []
        if ext > 0:
            for x in ents:
                if x.get("id") != eid and not move_coincident:
                    continue
                path = x.get("path", [])
                if path and math.dist(path[-1], end) < 0.6:
                    moves.append({"entity": x.get("id"),
                                  "point": len(path) - 1,
                                  "from": path[-1], "to": new_end})
                    x["path"][-1] = new_end
            assert any(m["entity"] == eid for m in moves), (lid, i)
            # endpoint-only: only final points move, never a start
            for m in moves:
                ent = next(x for x in ents if x.get("id") == m["entity"])
                assert m["point"] == len(ent["path"]) - 1 and m["point"] >= 1, (lid, i, m)
            # team coherence: a ball never lands on an opponent endpoint,
            # a player run never drags another player with it
            moved_players = [x for x in ents if x["type"] == "player"
                             and any(m["entity"] == x.get("id") for m in moves)]
            if src_ent["type"] == "ball":
                starters = [x for x in ents if x["type"] == "player" and x.get("path")
                            and math.dist(x["path"][0], src_ent["path"][0]) < 0.6]
                if starters:
                    for x in moved_players:
                        assert x.get("team") == starters[0].get("team"), (lid, i, x.get("id"))
            else:
                assert [x.get("id") for x in moved_players] == [eid], (lid, i)
        add = [{"type": "arrow", "from": frm, "to": new_end,
                "style": style, "phase": [0, 1]}]
        if "ring" in fails:
            add.append({"type": "ring", "ring": [new_end[0], new_end[1], 4.2]})
        if "zone" in fails:
            add.append(zone_entity(new_end))
        assert not scene_fails(add + ents, cap), (lid, i)
        check_geometry(ents, lid, i)
        step = len(src_ent["path"]) - 2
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
    note = (" Hand-extend strict batch 7 (2026-12-30): 20 tactical scenes "
            "re-authored, run/pass/shot endpoint extended along its own "
            "direction with a huge arrow tracing the full movement; "
            "concept scenes untouched.")
    if "Hand-extend strict batch 7" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals0131-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
