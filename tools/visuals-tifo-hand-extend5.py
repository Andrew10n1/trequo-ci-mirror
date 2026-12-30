#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane 5 (2026-12-30 ~00:35 CET).

Base main 2fd7ca43 (train25): strict-Tifo 1554/1777 = 87.5%,
verdict 1777/1777 = 100%, arrowless 97, denominator 1777 authored
pitch scenes (excl. 112 schematic + 49 spot, never shrunk).
Claimed lane visuals-refill-0005 (+20, train26) -> derived
1574/1777 = 88.6%. This lane is the next disjoint hand batch,
caption-checked, movement IS the lesson.
Arrowless priority checked first: the 97 arrowless are concept
scenes (generic ball travel, coach/leadership captions) plus a
few authored multi-step scenes whose shot/press displacement is
under the huge-arrow floor; extending those would falsify the
scene, so they were refused -- concept redesign, not bulk arrows.
Ball-to-opponent press coincidences (templated an* press scenes
where the ball endpoint is the opponent centre-back) and
stationary/start-point moves were also refused in selection.
20 tactical scenes (final-step segment 4.7-13.8, endpoint-only
coincident moves, team-coherent receiver) hand re-authored:
endpoint extended 2.4-12.1 units along its own authored
direction into open space (coincident ball/receiver endpoints
move with it, asserted), huge arrow traces the full movement
(length ~16.8). Ring/zone only where that fail present. No
templated geometry, no denominator shrink, entities carry no
colour (renderer owns gold #E3C078 on deep violet #201438,
lavender #F3EDF8), exactly 2 board styles, no Tifo assets.
Expected alone on base: 1554/1777 = 87.5% -> 1574/1777 = 88.6%;
combined with visuals-0005 (disjoint scenes): 1594/1777 = 89.7%.

Usage:
  visuals-tifo-hand-extend5.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend5.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins. Apply after
visuals-0005 in the same train (disjoint scenes, order-safe).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, step, extension units, arrow style, why (caption-checked)
HAND = [
 ("l4-57",2,"b4bo",0,2.4,"pass","ball played further back to the support player, repeated situation at match speed"),
 ("l4-3",0,"fzl43s0p5",0,3.0,"run","small-sided carrier drives further with the ball, more touches and decisions"),
 ("l4-82",2,"anl482s2p6",0,6.7,"run","one-against-three player drives further in direct confrontation"),
 ("l6-39",0,"w7l639s0b0",0,7.5,"pass","warm-up ball played further across to the next zone group"),
 ("l6-43",1,"us2",0,7.9,"run","player sprints further into the new task after the loss"),
 ("p-118",2,"anp118s2p5",0,8.2,"press","presser closes further on their right centre-back"),
 ("l4-107",2,"anl4107s2p5",0,8.2,"run","step-feint dribbler exits further past on the other side"),
 ("p-71",1,"anp71s1p5",0,8.6,"press","six follows further behind the ten pressing after the loss"),
 ("l4-124",1,"anl4124s1p4",0,9.4,"press","first presser jumps further, showing the carrier outside"),
 ("l4-154",3,"anl4154s3p0",0,9.6,"press","presser goes further and harder at the key opponent"),
 ("l4-169",2,"anl4169s2p0",0,9.8,"press","forward chases further at the keeper, lane opens behind"),
 ("l4-151",1,"anl4151s1p5",0,9.9,"press","hidden press squeezes further once the trigger comes"),
 ("l4-150",3,"anl4150s3p0",0,9.9,"press","presser steps further into the space in front of the deep pair"),
 ("l6-45",1,"fzl645s1p11",1,10.0,"press","defender closes further on the carrier after the win"),
 ("l4-145",3,"us3",0,10.8,"run","throw-in defender runs further across to cover the zone"),
 ("l6-36",2,"w10l636s2p4",1,10.9,"press","second defender steps further in to double up"),
 ("l4-47",2,"fzl447s2p0",0,11.0,"run","attacker chases further toward the penalty spot"),
 ("l4-128",3,"fzl4128s3p8",0,11.0,"run","wave-game duellist drives further toward the large goal"),
 ("l6-44",0,"w7l644s0p9",0,12.0,"press","6v6 defender closes further on the possession team"),
 ("l4-37",0,"m9us3vr",0,12.1,"run","relieved hanging defender runs further out of the shooting zone"),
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
    frag = {"lane": "visuals-tifo-hand-extend5-0035",
            "rule": "20 hand re-authored tactical strict failures (final-step "
                    "segment 4.7-13.8): authored run/pass/press endpoint "
                    "extended 2.4-12.1 units along its own direction into "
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
        assert 4.5 <= seg < 15.0, (lid, i, seg)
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
    note = (" Hand-extend strict batch 5 (2026-12-30): 20 tactical scenes "
            "re-authored, run/pass/shot endpoint extended along its own "
            "direction with a huge arrow tracing the full movement; "
            "concept scenes untouched.")
    if "Hand-extend strict batch 5" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals0035-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
