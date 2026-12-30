#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane 9 (2026-12-30 ~02:02 CET).

Base main 50afc72b (train28): strict-Tifo 1634/1777 = 92.0%,
verdict 1777/1777 = 100%, arrowless 95, denominator 1777 authored
pitch scenes (excl. schematic + spot, never shrunk). Ready
visuals-refill-0201 (+20, disjoint ids/files) derives
1654/1777 = 93.1%; this batch disjoint from it, combined derived
1674/1777 = 94.2% if both land (simulated apply order-safe).
Classification at exact head: failures 143/1777, all huge-arrow
(arrow-only 93, arrow+ring 42, arrow+zone 5, arrow+ring+zone 3);
arrowless 95 are concept/templated scenes, refused, no bulk
arrows on concept captions; also refused block/chain standing
positions (l7-7, l6-37[2], l6-40[1], l3-16[3]) and keeper-box
sprint-out overshoot (l4-47[0]). This lane hand-authors 20
tactical/match scenes with existing short arrows, all author mode
(endpoint extended along the authored movement to the caption
next action; ball endpoints move alone where flagged False so no
receiver/opponent is dragged, player runs move only the runner,
team-coherence asserted). Ring/zone only where that fail present.
No templated geometry, no denominator shrink, entities carry no
colour (renderer owns gold #E3C078 on deep violet #201438,
lavender #F3EDF8), exactly 2 board styles, own geometry, no
Tifo assets.
Expected alone on base: 1634/1777 = 92.0% -> 1654/1777 = 93.1%;
combined with ready 0201 (disjoint): 1674/1777 = 94.2%.
Arrowless 95 unchanged alone (88 after ready 0201).

Usage:
  visuals-tifo-hand-extend9.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend9.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins. Apply after
visuals-0201 in the same train (disjoint, order-safe).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, target endpoint, style, move coincident endpoints, why
HAND = [
 ("p-61",1,"anp61s1p2",[46.9,37.0],"run",True,"author: opponent build-up runner drives further after the turnover, nine watches"),
 ("a-29",0,"ana29s0b0",[42.3,29.5],"pass",False,"author: ball played further into the middle, captain moment in open play"),
 ("f-40",2,"anf40s2b0",[42.2,28.5],"pass",False,"author: identity ball played further through the middle line"),
 ("p-28",1,"them4",[51.4,26.7],"press",True,"author: opponent four presses further onto the frozen final team"),
 ("l4-6",0,"b1pp",[29.2,26.6],"pass",False,"author: session-story ball played further to the next player"),
 ("l4-57",1,"m1us4bh",[55.5,20.3],"run",True,"author: Wein player drives further, finds the answer by playing"),
 ("l4-57",3,"b4bv",[58.8,23.5],"pass",False,"author: varied-menu ball played further to the next stage"),
 ("l2-14",0,"b1ma",[69.0,30.0],"pass",False,"author: era ball played further down the chain of opponents"),
 ("l2-11",0,"b0tw",[47.9,30.0],"pass",False,"author: Sacchi ball played further back into the compact block"),
 ("l2-10",3,"m6us0th",[68.5,9.3],"run",True,"author: Denmark wide midfielder runs further up the flank"),
 ("l4-25",1,"w5l425s1p2",[84.5,36.2],"run",True,"author: stimulated player runs further into the next action"),
 ("f-11",1,"w6f11s1b0",[60.4,40.1],"pass",False,"author: contradiction ball played further into the open lane"),
 ("f-11",3,"w6f11s3p2",[52.0,51.4],"run",True,"author: young-referee match runner drives further wide"),
 ("l2-4",1,"w6l24s1b0",[60.8,29.5],"pass",False,"author: event ball played further to the next place on the pitch"),
 ("f-07",1,"w8f07s1b0",[42.1,30.0],"pass",False,"author: flat-ball match pass played further through the middle"),
 ("f-07",2,"w8f07s2p3",[33.0,29.0],"run",True,"author: shinpad-match player runs further into play"),
 ("l4-7",1,"fzl47s1b0",[65.5,24.1],"pass",False,"author: seconds-or-lose-them ball played further to the receiver"),
 ("l4-19",2,"fzl419s2b0",[31.1,29.9],"pass",False,"author: risk-security ball played further to the balance point"),
 ("p-71",2,"anp71s2b0",[56.4,29.4],"pass",False,"author: false-clip ball played further, error exposed in play"),
 ("l4-123",1,"anl4123s1b0",[55.2,28.9],"pass",False,"author: four-Ps ball played further around the central player"),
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
    frag = {"lane": "visuals-tifo-hand-extend9-0201",
            "rule": "20 hand re-authored tactical/match strict failures, all author mode: endpoint extended along authored movement to caption next action, huge arrow traces movement, ring/zone only where fail present; ball endpoints move alone where flagged, player runs move only runner; arrowless concept scenes untouched, block/chain standing positions and keeper-box overshoot untouched, no bulk arrows",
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
    note = (" Hand-extend strict batch 9 (2026-12-30): 20 tactical scenes "
            "re-authored, endpoint extended to the caption next action "
            "with a huge arrow tracing the full movement; "
            "concept scenes untouched.")
    if "Hand-extend strict batch 9" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals0202-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
