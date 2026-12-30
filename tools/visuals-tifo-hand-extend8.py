#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane 8 (2026-12-30 ~02:01 CET).

Base main 4b79dbc4 (train27): strict-Tifo 1614/1777 = 90.8%,
verdict 1777/1777 = 100%, arrowless 97, denominator 1777 authored
pitch scenes (excl. 112 schematic + 49 spot, never shrunk).
Ready visuals-refill-0131 (+20, disjoint ids/files) derives
1634/1777 = 91.9%; this batch is disjoint from it, combined
derived 1654/1777 = 93.1% if both land (simulated: apply 0131
fragment moves first via its generator on scratch, then this).
Classification at exact head: failures 163/1777, all huge-arrow
(arrow-only 97, arrow+ring 56, arrow+zone 5, arrow+ring+zone 5);
arrowless 97 checked first: 7 tactical arrowless scenes are
authored here (arrowless 97 -> 90 alone, 88 after ready 0131);
the rest are concept/templated, refused, no bulk arrows on
concept captions; also refused block/chain standing positions
(l7-7, l6-37[2], l6-40[1], l3-16[3]), keeper-box coincidences
(l4-47[0] sprint-out overshoot), cover-shadow overshoot
(l1-2[2]), nine-press overshoot (p-61[1]), captain-to-referee
overshoot (a-33[1]). This lane hand-authors 20 tactical/match
scenes, all author mode (authored endpoint extended to the
caption next action; ball endpoints move alone where flagged
False so no receiver/opponent is dragged, player runs move
only the runner, team-coherence asserted). Ring/zone only
where that fail present. No templated geometry, no denominator
shrink, entities carry no colour (renderer owns gold #E3C078
on deep violet #201438, lavender #F3EDF8), exactly 2 board
styles, own geometry, no Tifo assets.
Expected alone on base: 1614/1777 = 90.8% -> 1634/1777 = 91.9%;
combined with ready 0131 (disjoint): 1654/1777 = 93.1%.
Arrowless 97 -> 90 alone (88 combined after 0131).

Usage:
  visuals-tifo-hand-extend8.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend8.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins. Apply after
visuals-0131 in the same train (disjoint, order-safe).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, target endpoint, style, move coincident endpoints, why
HAND = [
 ("p-48",1,"ball",[51,42],"pass",False,"author: counter ball played further into space after the turnover, press-fall-cover"),
 ("p-90",1,"them9",[40,29],"run",True,"author: opponent nine drives further after the late error, hold and sort"),
 ("p-70",1,"us9",[73,6],"press",True,"author: nine closes further in the corner press that wins the ball"),
 ("p-74",2,"them6",[48,41],"run",True,"author: opponent six carries further, first action after the training question"),
 ("a-25",1,"ball",[84,49],"pass",False,"author: striker lays the ball further into the eleven path instead of shooting"),
 ("l4-45",3,"b43j",[58,31.5],"pass",False,"author: overload ball played further between the two defenders toward the keeper"),
 ("l4-47",3,"fzl447s3p3",[56,35],"run",True,"author: sweat-box attacker drives further to the box edge against the keeper"),
 ("l4-44",2,"fzl444s2p3",[66,27],"run",True,"author: three-gates attacker drives further toward the centre gate"),
 ("l4-187",0,"w8l4187s0p0",[54,33],"run",True,"author: caught player runs further to join the crocodile line"),
 ("l6-5",3,"w6l65s3b0",[44,35],"pass",False,"author: possession-game ball played further through the pressing pair"),
 ("l6-38",0,"w8l638s0b0",[38,33],"pass",False,"author: ball played further into the shrunken area, one variable changed"),
 ("l2-10",2,"m10us0ta",[72,45],"run",True,"author: back-three midfielder pushes further wide, system as surprise"),
 ("l2-7",3,"m6us0qo",[42,13.5],"run",True,"author: midfielder drops further as the square becomes a diamond"),
 ("a-32",1,"ana32s1p1",[37,25.5],"press",True,"author: six recovery-presses further, coach the next action after the error"),
 ("l4-19",3,"fzl419s3b0",[46,33],"pass",False,"author: decision-drill ball played further through the cone gate"),
 ("l2-15",0,"m9us1mv",[80,30],"run",True,"author: Brazil nine runs further beyond the line, beautiful and prepared"),
 ("l2-11",3,"m9us0ua",[70,19],"press",True,"author: Sacchi nine presses further toward the carrier, defensive insight"),
 ("l3-1",3,"w3l31s3b0",[62,42],"pass",False,"author: game-design ball switched further to the far side, one parameter changed"),
 ("l6-38",2,"w8l638s2b0",[52,25.8],"pass",False,"author: partner-correction pass played further to the next player"),
 ("f-23",1,"us6",[63,30],"run",True,"author: after the freeze the six drives further through, all have seen it"),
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
    frag = {"lane": "visuals-tifo-hand-extend8-0201",
            "rule": "20 hand re-authored tactical/match strict failures, all author mode: endpoint extended to the caption next action, huge arrow traces the movement, ring/zone only where that fail present; ball endpoints move alone where flagged so no receiver is dragged, player runs move only the runner; 7 tactical arrowless scenes authored (arrowless 97 -> 90 alone), concept/templated arrowless untouched, block/chain standing positions, keeper-box, cover-shadow and press overshoots untouched, no bulk arrows",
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
    note = (" Hand-extend strict batch 8 (2026-12-30): 20 tactical scenes "
            "re-authored, endpoint extended to the caption next action "
            "with a huge arrow tracing the full movement; "
            "concept scenes untouched.")
    if "Hand-extend strict batch 8" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals0201-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
