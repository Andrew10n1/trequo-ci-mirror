#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane 4 (2026-12-30 ~00:05 CET).

Base main 0cf24cb4 (train24): strict-Tifo 1534/1777 = 86.3%,
verdict 1777/1777 = 100%, arrowless 97, denominator 1777 authored
pitch scenes (excl. 112 schematic + 49 spot, never shrunk).
Ready lane visuals-refill-2341 (+20) rides train25 -> derived
1554/1777 = 87.5%. This lane is the next disjoint hand batch,
caption-checked, movement IS the lesson.
Arrowless priority checked first: the 97 arrowless are concept
scenes (generic ball travel, coach/leadership captions) plus a
few authored multi-step scenes whose shot/press displacement is
under the huge-arrow floor; extending those would falsify the
scene, so they were refused -- concept redesign, not bulk arrows.
Ball-to-opponent press coincidences (templated an* press scenes
where the ball endpoint is the opponent centre-back) and
stationary/start-point moves were also refused in selection.
20 tactical scenes (final-step segment 6.6-14.4, endpoint-only
coincident moves, team-coherent receiver) hand re-authored:
endpoint extended 2.4-10.2 units along its own authored
direction into open space (coincident ball/receiver endpoints
move with it, asserted), huge arrow traces the full movement
(length ~16.8). Ring/zone only where that fail present. No
templated geometry, no denominator shrink, entities carry no
colour (renderer owns gold #E3C078 on deep violet #201438,
lavender #F3EDF8), exactly 2 board styles, no Tifo assets.
Expected alone on base: 1534/1777 -> 1554/1777 = 87.5%;
combined with visuals-2341 (disjoint scenes): 1574/1777 = 88.6%.

Usage:
  visuals-tifo-hand-extend4.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend4.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins. Apply after
visuals-2341 in the same train (disjoint scenes, order-safe).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, step, extension units, arrow style, why (caption-checked)
HAND = [
 ("l4-78",1,"m1us4d5",0,2.4,"run","heading-duel player runs further in, brave and early to the ball"),
 ("l2-5",0,"w6l25s0p1",0,3.8,"run","wide defender steps further up as two defenders replace three"),
 ("l6-5",1,"w6l65s1b0",1,5.4,"pass","final pass travels further to the nine in the tactical task space"),
 ("l4-78",2,"m3us4da",0,5.7,"run","3v3 attacker runs further toward the one goal"),
 ("l3-36",1,"w4l336s1p0",0,6.0,"run","4v4 carrier drives further with the ball in the tournament game"),
 ("l3-14",1,"w3l314s1b0",0,7.2,"run","duel carrier drives further across the four-duel field"),
 ("l3-13",0,"m9us1o6",0,7.2,"run","duel carrier drives further through one of the twelve doors"),
 ("l4-35",2,"w5l435s2b0",1,7.7,"pass","ball played further through the gate, helper still waiting"),
 ("l4-55",1,"w5l455s1p1",0,7.8,"press","defender closes further on the shielding carrier, side-on"),
 ("l4-55",2,"w5l455s2p3",0,8.3,"run","carrier drives further at the outnumbered cone-gate guard"),
 ("l4-51",1,"w6l451s1p1",0,8.5,"run","player runs further into the half that counts as penalty area"),
 ("l4-89",3,"anl489s3p6",0,8.6,"run","wide player runs further to offer in 3v3, nobody hides"),
 ("l4-27",2,"m7us3ul",0,8.7,"run","carrier drives further toward the open one of four goals"),
 ("p-65",2,"anp65s2p1",0,8.7,"press","six follows further in cover as the centre-back steps out"),
 ("l6-18",0,"w5l618s0p0",0,8.8,"run","player runs further into the 30 to 40 metre action space"),
 ("l4-121",1,"anl4121s1p1",0,8.9,"press","six goes further with the trigger in the whole-team press"),
 ("l4-42",1,"m9us41c",0,9.2,"run","carrier drives further toward the cross gate to pass through"),
 ("l4-44",3,"fzl444s3p1",0,9.3,"run","right winger dribbles further through the cone gate"),
 ("l4-117",2,"w6l4117s2p0",0,9.4,"run","throw-in receiver drives further infield under pressure"),
 ("l4-50",0,"w4l450s0p2",0,10.2,"run","midfielder runs further to the centre partner, release the prisoner"),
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
    frag = {"lane": "visuals-tifo-hand-extend4-0005",
            "rule": "20 hand re-authored tactical strict failures (final-step "
                    "segment 6.6-14.4): authored run/pass/press endpoint "
                    "extended 2.4-10.2 units along its own direction into "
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
        assert 6.5 <= seg < 15.0, (lid, i, seg)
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
    note = (" Hand-extend strict batch 4 (2026-12-30): 20 tactical scenes "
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
            root / "content/lesson-visuals/fragments/visuals0005-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
