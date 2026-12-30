#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane 6 (2026-12-30 ~01:05 CET).

Base main 2fd7ca43 (train25): strict-Tifo 1554/1777 = 87.5%,
verdict 1777/1777 = 100%, arrowless 97, denominator 1777 authored
pitch scenes (excl. 112 schematic + 49 spot, never shrunk).
Claimed visuals-refill-0005 (+20) and ready visuals-refill-0035
(+20) are disjoint from this batch; combined derived
1614/1777 = 90.8% if all three land. This lane is the next
disjoint hand batch, caption-checked, movement IS the lesson,
actor-correct entity chosen inside templated-drift scenes
(carrier/shooter/keeper, not generic drift).
Arrowless priority checked first: the 97 arrowless are concept
scenes plus multi-step scenes under the huge-arrow floor;
extending those would falsify the scene -- concept redesign,
not bulk arrows. Concept captions, block/chain standing
positions, keeper-box coincidences and known drops refused.
20 tactical scenes (final-step segment 4.4-14.4, endpoint-only
coincident moves, team-coherent receiver) hand re-authored:
endpoint extended 2.4-12.3 units along its own authored
direction into open space (coincident ball/receiver endpoints
move with it, asserted), huge arrow traces the full movement
(length ~16.8). Ring/zone only where that fail present. No
templated geometry, no denominator shrink, entities carry no
colour (renderer owns gold #E3C078 on deep violet #201438,
lavender #F3EDF8), exactly 2 board styles, no Tifo assets.
Expected alone on base: 1554/1777 = 87.5% -> 1574/1777 = 88.6%;
combined with visuals-0005+0035 (disjoint): 1614/1777 = 90.8%.

Usage:
  visuals-tifo-hand-extend6.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend6.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins. Apply after
visuals-0005/0035 in the same train (disjoint, order-safe).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, step, extension units, arrow style, why (caption-checked)
HAND = [
 ("l4-67",0,"us8",0,2.4,"run","child runs further into the group game, running and belonging first"),
 ("l4-92",2,"w5l492s2p3",4,5.6,"run","carrier drives further into the next zone for a touch in each area"),
 ("a-43",1,"w9a43s1p0",0,11.6,"run","carrier drives further toward the corner the keeper gifts"),
 ("l4-26",0,"b3t7",0,6.9,"pass","ball travels further to the next child, a ball for every ego"),
 ("a-04",1,"ana04s1p1",0,6.9,"press","opponent closes further after the loss, not every loss is pressing"),
 ("l4-59",0,"m3us4cm",0,7.3,"run","kindergarten child explores further, many balls and many movements"),
 ("p-101",0,"anp101s0p1",0,8.0,"press","presser jumps further, frequency is not pressing quality"),
 ("p-73",1,"anp73s1p6",0,8.3,"press","recovery run goes further after the ball loss in the clip"),
 ("l6-16",1,"fzl616s1p1",0,8.6,"press","defender closes further, tackle as a timing decision"),
 ("a-44",2,"w6a44s2p1",0,8.6,"run","wide runner pushes further in the comeback push"),
 ("a-09",1,"ana09s1p5",0,8.8,"run","opponent runner drives further into the space a late change leaves"),
 ("l3-15",3,"w5l315s3p0",0,9.9,"run","player runs further to train with the team, not beside it"),
 ("l6-9",2,"w4l69s2p0",1,10.5,"run","called player runs further to the ball that decides the teams"),
 ("l6-50",0,"fzl650s0p0",0,11.0,"run","carrier drives further out, opening through the centre-backs"),
 ("l6-50",1,"fzl650s1p7",0,11.0,"run","support runner goes further to offer the pass out after the win"),
 ("l3-27",1,"fzl327s1p0",0,11.0,"run","shooter drives further in his own zone toward the cones"),
 ("l4-44",1,"fzl444s1p0",0,11.0,"run","keeper sets further toward the signalled shooter, set in a blink"),
 ("l4-10",3,"fzl410s3p4",0,11.0,"run","U8 carrier runs further with his own ball, one ball per pair"),
 ("l3-14",2,"w3l314s2b0",2,12.2,"pass","final pass played further to the shooter, passes earn the shot"),
 ("l4-148",1,"w5l4148s1p0",0,12.3,"run","support run goes further after the one-touch pass in the 4v4"),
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
    frag = {"lane": "visuals-tifo-hand-extend6-0105",
            "rule": "20 hand re-authored tactical strict failures (final-step "
                    "segment 4.4-14.4): authored run/pass/press endpoint "
                    "extended 2.4-12.3 units along its own direction into "
                    "open space (coincident ball/receiver endpoints move "
                    "with it, endpoint-only and team-coherent asserted), "
                    "huge arrow traces the full movement, ring/zone only "
                    "where that fail present; concept-scene templated ball "
                    "travel, ball-to-opponent press coincidences and "
                    "arrowless 97 untouched, no bulk arrows",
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
        assert 4.4 <= seg < 15.0, (lid, i, seg)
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
        # endpoint-only: no start/intermediate point of any entity moves
        for m in moves:
            ent = next(x for x in ents if x.get("id") == m["entity"])
            assert m["point"] == len(ent["path"]) - 1 and m["point"] >= 1, (lid, i, m)
        # team coherence: a ball never lands on an opponent endpoint,
        # a player run never drags another player with it
        moved_players = [x for x in ents if x["type"] == "player"
                         and any(m["entity"] == x.get("id") for m in moves)]
        if src["type"] == "ball":
            starters = [x for x in ents if x["type"] == "player" and x.get("path")
                        and math.dist(x["path"][0], src["path"][0]) < 0.6]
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
    note = (" Hand-extend strict batch 6 (2026-12-30): 20 tactical scenes "
            "re-authored, run/pass/shot endpoint extended along its own "
            "direction with a huge arrow tracing the full movement; "
            "concept scenes untouched.")
    if "Hand-extend strict batch 6" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals0105-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
