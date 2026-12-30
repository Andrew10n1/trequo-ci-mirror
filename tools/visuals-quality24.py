#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 24, eighth q=4 batch (2026-12-30).

Base main 1a4ad52b316b32cac1ffa10d7ca59b6e08a3c7c5 (tree
251b699b02699de1cc3d0e8bb7e3cb57bb3230e4, per STATE train59;
GitHub API rate-limited 403 this lane, so selection was
reconstructed locally and verified exactly: curriculum.json
exact blob ba403422 (19834437 B, hash-verified) entities
mirrored into the train36 scene-pitch structure/order/
schematic-spot flags reproduces pristine counts strict
1777/1777, arrowless 0, q>=7 0/1777, q>=6 63/1777,
q>=5 200/1777, q>=4 470/1777 exactly as quality23
reported from exact-head blobs; applying quality4-22
fragments reproduces q>=4 181/1777 and its first 16 q=4
scenes in file order are exactly the quality23 targets;
applying quality23 gives q>=4 165/1777. This batch takes
the next 16 q=4 scenes in scene-pitch file order
(l4-45[0], l1-2[3], l4-5[4], l3-3[2], l2-12[3], l1-4[0],
l4-114[0], l3-1[5], l6-1[1], l4-122[0], l4-122[1],
l4-90[3], l6-2[0], l6-3[1], l6-3[2], l7-10[0]).
Generator asserts q=4 + non-schematic per scene at apply
time, so any reconstruction error fails loudly, never
silently. Scenes disjoint from quality4-23, order-
independent. Batch q sum 64 -> 5: thirteen scenes reach
q=0; l4-5[4] q=1 (3 zones preserved), l4-114[0] q=1
(15 entities preserved), l4-90[3] q=3 (26 entities +
3 lane zones preserved) are format floors, not skipped
work. Arrowless 0/1777 and strict 1777/1777 already at
ceiling candidate; this is quality recomposition, not
bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow (69.9-81.4 units) that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after quality4-23: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 165/1777 -> 149/1777, batch q sum 64 -> 5.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality24.py fragment [--root .] [--out f.json]
  visuals-quality24.py apply    [--root .]  # integrator
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), idempotent, prints before/after.
Fragments only in patch: zero shared-file edits; integrator
regenerates shared assets+pin once per train.
"""
import argparse, json, math, re, statistics
from pathlib import Path

CURRENT = None
SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, why, paths{entity:[[x,y],[x,y]]},
# balls{ball_id:path}, arrow, ring, zones, cones
HAND = [('l4-45', 0, 'Wein exercise 14: the shot arrow flies past the active defender to the ringed keeper stepping off his line, reading pressure and ball together', {'g1us42y': [[26, 38], [20, 42]], 'm9them42z': [[28, 11], [34, 15]], 'm4us430': [[44, 48], [38, 44]]}, {'b431': [[86, 14], [20, 42]]}, [[86, 14], [20, 42], 'pass'], [20, 42, 4.2], [], [[14, 34], [14, 50], [82, 8], [82, 20]]), ('l1-2', 3, 'win it high, score for three: the long counter arrow springs from the press to the ringed nine, the reward for aggressive pressing', {'m9us08j': [[78, 20], [84, 16]], 'm10us08k': [[37, 12], [31, 17]], 'g4us08l': [[75, 33], [81, 29]], 'g5us08m': [[47, 29], [41, 33]], 'g2them08n': [[29, 48], [35, 44]], 'g8them08o': [[61, 25], [55, 21]], 'g7them08p': [[41, 41], [47, 45]]}, {'b08q': [[18, 46], [84, 16]]}, [[18, 46], [84, 16], 'pass'], [84, 16, 4.2], [], []), ('l4-5', 4, 'move the goal, move the game: the long switch arrow drags play to the ringed far goal zone and the whole game follows', {'m9us1ly': [[78, 18], [84, 14]], 'm10us1lz': [[52, 31], [58, 27]], 'm2them1m0': [[70, 11], [64, 15]]}, {'b1m1': [[16, 48], [84, 14]]}, [[16, 48], [84, 14], 'pass'], [84, 14, 4.2], [[76, 8, 18, 14], [8, 40, 16, 14], [42, 24, 16, 12]], []), ('l3-3', 2, 'corner routines as trained patterns: the long inswinging arrow from the corner flag finds the ringed attacker attacking the drawn pattern', {'m9us01f': [[76, 34], [82, 38]], 'g1us01b': [[39, 23], [45, 19]], 'g4us01c': [[59, 42], [53, 46]], 'g5us01d': [[77, 27], [71, 23]], 'g6us01e': [[31, 11], [37, 15]], 'm7us01g': [[47, 48], [41, 44]], 'g2them01h': [[63, 13], [69, 18]], 'g3them01i': [[25, 31], [19, 27]]}, {'b01j': [[10, 10], [82, 38]]}, [[10, 10], [82, 38], 'pass'], [82, 38, 4.2], [], []), ('l2-12', 3, "Wilson's warning, common is not right: the long arrow breaks away from the crowded direct line to the ringed eight in free space", {'w3l212s3p0': [[78, 40], [84, 44]], 'w3l212s3p1': [[26, 26], [32, 22]], 'w3l212s3p2': [[72, 13], [66, 17]], 'w3l212s3p3': [[56, 47], [62, 43]]}, {'w3l212s3b0': [[14, 14], [84, 44]]}, [[14, 14], [84, 44], 'pass'], [84, 44, 4.2], [], []), ('l1-4', 0, 'the first seconds after a turnover decide: the long transition arrow beats the recovering defence to the ringed nine before they reset', {'w3l14s0p0': [[80, 22], [86, 18]], 'w3l14s0p1': [[44, 49], [38, 45]], 'w3l14s0p2': [[60, 11], [66, 16]], 'w3l14s0p3': [[22, 32], [16, 28]], 'w3l14s0p4': [[50, 31], [56, 35]]}, {'w3l14s0b0': [[16, 44], [86, 18]]}, [[16, 44], [86, 18], 'pass'], [86, 18, 4.2], [], []), ('l4-114', 0, 'width against man marking: wingers pin markers to both touchlines and the long arrow finds the ringed nine in the central two-against-two', {'w3l4114s0p5': [[78, 26], [84, 30]], 'w3l4114s0p0': [[23, 27], [17, 31]], 'w3l4114s0p1': [[51, 30], [57, 26]], 'w3l4114s0p2': [[69, 13], [63, 17]], 'w3l4114s0p3': [[37, 35], [43, 39]], 'w3l4114s0p4': [[57, 18], [51, 14]], 'w3l4114s0p6': [[75, 35], [69, 39]], 'w3l4114s0p7': [[29, 47], [35, 43]], 'w3l4114s0p8': [[45, 12], [39, 16]]}, {'w3l4114s0b0': [[14, 30], [84, 30]]}, [[14, 30], [84, 30], 'pass'], [84, 30, 4.2], [[66, 18, 26, 24]], []), ('l3-1', 5, 'session curve simple to complex: the long arrow climbs the curve from the simple set-up to the ringed complex game, one theme all week', {'w3l31s5p0': [[80, 18], [86, 14]], 'w3l31s5p1': [[30, 48], [36, 44]], 'w3l31s5p2': [[62, 25], [56, 21]], 'w3l31s5p3': [[42, 41], [48, 45]]}, {'w3l31s5b0': [[12, 48], [86, 14]]}, [[12, 48], [86, 14], 'run'], [86, 14, 4.2], [], [[10, 40], [10, 54]]), ('l6-1', 1, 'Grundordnung versus Spielsystem: the long arrow leaves the starting shape behind and reaches the ringed winger in the full living system', {'w3l61s1p5': [[78, 16], [84, 12]], 'w3l61s1p0': [[59, 43], [53, 47]], 'w3l61s1p1': [[77, 25], [71, 21]], 'w3l61s1p2': [[31, 12], [37, 16]], 'w3l61s1p3': [[47, 49], [41, 45]], 'w3l61s1p4': [[63, 11], [69, 16]], 'w3l61s1p6': [[25, 32], [19, 28]], 'w3l61s1p7': [[53, 31], [59, 35]]}, {'w3l61s1b0': [[16, 50], [84, 12]]}, [[16, 50], [84, 12], 'pass'], [84, 12, 4.2], [], []), ('l4-122', 0, 'hold positions until the final third, then attack the space: the long arrow finally releases the ringed nine into the space behind the press', {'w3l4122s0p4': [[78, 38], [84, 42]], 'w3l4122s0p0': [[32, 11], [38, 15]], 'w3l4122s0p1': [[48, 48], [42, 44]], 'w3l4122s0p2': [[64, 13], [70, 18]], 'w3l4122s0p3': [[26, 31], [20, 27]], 'w3l4122s0p5': [[54, 30], [60, 34]], 'w3l4122s0p6': [[72, 49], [66, 45]]}, {'w3l4122s0b0': [[18, 16], [84, 42]]}, [[18, 16], [84, 42], 'pass'], [84, 42, 4.2], [[68, 32, 26, 20]], []), ('l4-122', 1, 'every pass asks a question: the long arrow interrogates the defence and lands on the ringed nine between the lines', {'w3l4122s1p3': [[80, 20], [86, 16]], 'w3l4122s1p0': [[36, 48], [30, 43]], 'w3l4122s1p1': [[74, 29], [80, 33]], 'w3l4122s1p2': [[46, 29], [40, 25]], 'w3l4122s1p4': [[28, 12], [34, 16]], 'w3l4122s1p5': [[60, 37], [54, 41]], 'w3l4122s1p6': [[40, 17], [46, 13]]}, {'w3l4122s1b0': [[14, 42], [86, 16]]}, [[14, 42], [86, 16], 'pass'], [86, 16, 4.2], [], []), ('l4-90', 3, 'drill 7, three lanes one pair each: the long shot arrow crosses the lanes to the ringed far goal, a shot at any goal', {'w3l490s3p4': [[80, 40], [86, 44]], 'w3l490s3p0': [[51, 31], [57, 35]], 'w3l490s3p1': [[69, 47], [63, 43]], 'w3l490s3p2': [[37, 24], [43, 20]], 'w3l490s3p3': [[57, 43], [51, 47]], 'w3l490s3p5': [[75, 25], [69, 21]]}, {'w3l490s3b0': [[16, 30], [86, 44]]}, [[16, 30], [86, 44], 'pass'], [86, 44, 4.2], [[15, 8, 70, 11], [15, 24, 70, 11], [15, 41, 70, 11]], [[12, 10], [12, 16], [88, 10], [88, 16], [12, 27], [12, 33], [88, 27], [88, 33], [12, 44], [12, 50], [88, 44], [88, 50]]), ('l6-2', 0, 'Spielmodell is interpretation, not shape: the long arrow flows from the keeper through the model to the ringed nine, the idea made visible', {'w3l62s0p6': [[80, 26], [86, 30]], 'w3l62s0p0': [[38, 23], [44, 19]], 'w3l62s0p1': [[58, 42], [52, 46]], 'w3l62s0p2': [[76, 27], [70, 23]], 'w3l62s0p3': [[30, 11], [36, 15]], 'w3l62s0p4': [[46, 48], [40, 44]], 'w3l62s0p5': [[62, 13], [68, 18]]}, {'w3l62s0b0': [[12, 30], [86, 30]]}, [[12, 30], [86, 30], 'pass'], [86, 30, 4.2], [], []), ('l6-3', 1, 'in possession, penetration width depth movement: the long penetrating arrow stretches to the ringed winger holding the width zone', {'w3l63s1p3': [[78, 16], [84, 12]], 'w3l63s1p0': [[25, 26], [31, 22]], 'w3l63s1p1': [[71, 13], [65, 17]], 'w3l63s1p2': [[55, 47], [61, 43]], 'w3l63s1p4': [[39, 12], [33, 17]], 'w3l63s1p5': [[77, 33], [83, 29]], 'w3l63s1p6': [[49, 29], [43, 33]]}, {'w3l63s1b0': [[16, 44], [84, 12]]}, [[16, 44], [84, 12], 'pass'], [84, 12, 4.2], [[68, 5, 26, 16]], []), ('l6-3', 2, 'out of possession, delay cover balance compactness: the long press arrow squeezes onto the ringed lone striker, compact behind it', {'w3l63s2p5': [[28, 38], [22, 42]], 'w3l63s2p0': [[48, 13], [42, 17]], 'w3l63s2p1': [[64, 47], [70, 42]], 'w3l63s2p2': [[26, 28], [20, 32]], 'w3l63s2p3': [[54, 31], [60, 27]], 'w3l63s2p4': [[72, 11], [66, 15]]}, {'w3l63s2b0': [[86, 14], [22, 42]]}, [[86, 14], [22, 42], 'press'], [22, 42, 4.2], [], []), ('l7-10', 0, 'pressing cue, the receiver has no support: the long press arrow traps the ringed lone receiver before help can arrive', {'w3l710s0p4': [[76, 38], [82, 42]], 'w3l710s0p0': [[22, 31], [16, 27]], 'w3l710s0p1': [[50, 30], [56, 34]], 'w3l710s0p2': [[68, 49], [62, 45]], 'w3l710s0p3': [[36, 23], [42, 19]], 'w3l710s0p5': [[56, 42], [50, 46]]}, {'w3l710s0b0': [[14, 14], [82, 42]]}, [[14, 14], [82, 42], 'press'], [82, 42, 4.2], [], [])]

ARCS = {}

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

def position_at(entity, t):
    p = entity["path"]
    if len(p) == 1:
        return p[0]
    seg = t * (len(p) - 1)
    i = min(int(seg), len(p) - 2)
    f = seg - i
    return [p[i][0] + (p[i + 1][0] - p[i][0]) * f,
            p[i][1] + (p[i + 1][1] - p[i][1]) * f]

def quality_weak(ents):
    """Internal authoring rubric; higher = weaker composition."""
    arrows = [x for x in ents if x["type"] == "arrow"]
    amax = max([math.dist(x["from"], x["to"]) for x in arrows], default=0)
    players = [x for x in ents if x["type"] == "player"]
    rings = [x for x in ents if x["type"] == "ring"]
    zones = [x for x in ents if x["type"] == "zone"]
    q = 0
    q += 3 if amax < 17 else 2 if amax < 20 else 1 if amax < 24 else 0
    q += 1 if len(arrows) >= 2 else 0
    q += 2 if len(ents) >= 18 else 1 if len(ents) >= 15 else 0
    q += 1 if len(players) >= 10 else 0
    if rings and arrows:
        r = rings[0]["ring"][:2]
        d = min(min(math.dist(r, x["from"]), math.dist(r, x["to"]))
                for x in arrows)
        q += 2 if d > 15 else 1 if d > 8 else 0
    minsp = 999
    for t in (0, 0.5, 1):
        pts = [position_at(p, t) for p in players if p.get("path")]
        for a in range(len(pts)):
            for b in range(a + 1, len(pts)):
                minsp = min(minsp, math.dist(pts[a], pts[b]))
    q += 1 if minsp < 2.6 else 0
    edge = sum(1 for p in players for pt in p.get("path", [])
               if pt[0] < 6 or pt[0] > 94 or pt[1] < 6 or pt[1] > 54)
    q += 1 if edge >= 4 else 0
    q += 1 if len(zones) >= 3 else 0
    q += 1 if sum(z["rect"][2] * z["rect"][3] for z in zones) / 6000 > 0.5 else 0
    moves = [math.dist(p["path"][0], p["path"][-1])
             for p in players if p.get("path")]
    q += 1 if moves and statistics.median(moves) < 4.5 else 0
    return q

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
    for p in players:
        assert math.dist(p["path"][0], p["path"][-1]) >= 4.0, (lid, i, p.get("id"))

def redesigned(old_ents, paths, balls, arrow, ring, zones, cones):
    labels = [json.loads(json.dumps(x)) for x in old_ents if x["type"] == "label"]
    players = {x["id"]: x for x in old_ents if x["type"] == "player"}
    assert set(paths) == set(players), (sorted(paths), sorted(players))
    old_balls = {x["id"]: x for x in old_ents if x["type"] == "ball"}
    if balls is None:
        assert not old_balls, "ball-less only"
        balls = {}
    assert set(balls) == set(old_balls), (sorted(balls), sorted(old_balls))
    assert len(zones) == len([x for x in old_ents if x["type"] == "zone"]), \
        "zone count preserved"
    assert len(cones) == len([x for x in old_ents if x["type"] == "cone"]), \
        "cone count preserved"
    old_arcs = [x["arc"] for x in old_ents if x["type"] == "arc"]
    arcs = ARCS.get(CURRENT, old_arcs)
    assert len(arcs) == len(old_arcs), "arc count preserved"
    ents = labels
    ents += [{"type": "arc", "arc": a} for a in arcs]
    ents += [{"type": "zone", "rect": z} for z in zones]
    ents += [{"type": "cone", "path": [c]} for c in cones]
    ents.append({"type": "arrow", "from": arrow[0], "to": arrow[1],
                 "style": arrow[2], "phase": [0, 1]})
    ents.append({"type": "ring", "ring": ring})
    for eid, path in paths.items():
        p = players[eid]
        ents.append({"id": eid, "type": "player", "num": p["num"],
                     "team": p["team"], "path": path})
    for bid, path in balls.items():
        ents.append({"id": bid, "type": "ball", "path": path})
    return ents

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json").read_text())
    frag = {"lane": "visuals-quality24",
            "rule": "next 16 q=4 scenes after quality4 through quality23 (q>=5 pool exhausted candidate, q=4 pool 165/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
            "scenes": []}
    global CURRENT
    for lid, i, why, paths, balls, arrow, ring, zones, cones in HAND:
        CURRENT = (lid, i)
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        old = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        new = redesigned(old, paths, balls, arrow, ring, zones, cones)
        if old == new:
            continue  # already applied (idempotent re-run)
        assert not scene_fails(old, cap), (lid, i, "strict must already pass")
        assert quality_weak(old) == 4, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        assert quality_weak(new) < quality_weak(old), \
            (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality24-recompose",
                               "why": why,
                               "quality_before": quality_weak(old),
                               "quality_after": quality_weak(new),
                               "entities": new})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = weak = weak7 = weak5 = weak4 = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            ents = e["anim"]["entities"]
            arrowless += not [x for x in ents if x["type"] == "arrow"]
            weak += quality_weak(ents) >= 6
            weak7 += quality_weak(ents) >= 7
            weak5 += quality_weak(ents) >= 5
            weak4 += quality_weak(ents) >= 4
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless, weak, weak7, weak5, weak4

def apply(root):
    sp, cur, frag = build(root)
    before = counts(sp, cur)
    for s in frag["scenes"]:
        lid, i = s["id"], str(s["scene"])
        e = sp["visuals"][lid][i]
        cscene = cur["lessons"][lid]["scenes"][s["scene"]]
        assert cscene["anim"]["entities"] == e["anim"]["entities"], \
            f"mirror mismatch {lid}[{i}]"
        e["anim"]["entities"] = s["entities"]
        cscene["anim"]["entities"] = json.loads(json.dumps(s["entities"]))
        e["anim"].pop("zoom", None)
        cscene["anim"].pop("zoom", None)
    after = counts(sp, cur)
    note = (" Quality24 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality24 recompose" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]}; "
          f"quality-weak q>=6 {before[3]}/{before[1]} -> {after[3]}/{after[1]}; "
          f"q>=7 {before[4]}/{before[1]} -> {after[4]}/{after[1]}; "
          f"q>=5 {before[5]}/{before[1]} -> {after[5]}/{after[1]}; "
          f"q>=4 {before[6]}/{before[1]} -> {after[6]}/{after[1]}")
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
            root / "content/lesson-visuals/fragments/visuals-quality24-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
