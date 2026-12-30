#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 28, twelfth q=4 batch (2026-12-30).

Base main 06f57ba4a0a3e6a9883c6d5665ba73e8440423cc (tree
038d51446b0b2380ec0ea9da0ce2585cf981c147, train64, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and curriculum.json blob ba403422 19834437 B
fetched as git blobs, SHA-verified; quality4-27 fragment
blobs fetched and SHA-verified likewise; tools/
visuals-quality28.py absent at base, 404, quality27 present).
Shared JSONs at base still carry pre-quality4 scenes, so
candidate pool measured after applying quality4-27 fragments
on scratch copies: strict 1777/1777, arrowless 0/1777, q>=7
0/1777, q>=6 0/1777, q>=5 0/1777, q>=4 101/1777,
reproducing the brief candidate exactly (pristine q>=6
63/1777, q>=5 200/1777, q>=4 470/1777). This batch takes
the next 16 q=4 scenes in scene-pitch file order, skipping
four floor-locked scenes only: l4-18[1] (21 entities +2, 13
players +1, 4 zones +1 = 4 minimum, recomposed quality16),
l4-131[2] (19 entities +2, 10 players +1, 4 zones +1 = 4
minimum), l7-16[1] (21 entities +2, 13 players +1, 3 zones
+1 = 4 minimum) and l4-141[0] (18 entities +2, 10 players
+1, 3 zones +1 = 4 minimum); none can improve without
falsifying the format, so the next scenes take their slots.
Targets: l4-136[3], l4-148[0], l4-148[2], l4-85[0],
l4-97[2], l4-97[3], f-10[3], l6-24[0], l6-24[2],
l7-20[0], l7-20[2], f-11[1], l2-3[1], l4-115[2],
l4-141[3], l6-5[0]. Scenes disjoint from quality4-27,
order-independent. Batch q sum 64 -> 9: eleven scenes reach
q=0; l4-136[3] and l4-148[2] q=3 (22/18 entities, 16/10
players) and l4-97[3], l6-24[0], l6-24[2] q=1 (zones>=3
preserved) are format floors, not skipped work. Arrowless
0/1777 and strict 1777/1777 already at ceiling candidate;
this is quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow (39.4-79.6 units) that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after quality4-27: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 101/1777 -> 85/1777, batch q sum 64 -> 9.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality28.py fragment [--root .] [--out f.json]
  visuals-quality28.py apply    [--root .]  # integrator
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
HAND = [('l4-136', 3, '10v8 diamond: the ten receives between the lines in the zone and threads the through pass to the ringed nine beyond the last line', {'w5l4136s3p8': [[76.9, 34.1], [86, 30]], 'w5l4136s3p0': [[6, 27], [12, 30]], 'w5l4136s3p1': [[20, 9], [26, 12]], 'w5l4136s3p2': [[20, 21], [26, 24]], 'w5l4136s3p3': [[20, 33], [26, 36]], 'w5l4136s3p4': [[20, 45], [26, 48]], 'w5l4136s3p5': [[36, 27], [42, 30]], 'w5l4136s3p6': [[64, 10], [70, 13]], 'w5l4136s3p7': [[42, 12], [48, 15]], 'w5l4136s3p9': [[52, 41], [58, 44]], 'w5l4136s3p10': [[64, 44], [70, 47]], 'w5l4136s3p11': [[54, 20], [60, 23]], 'w5l4136s3p12': [[54, 32], [60, 35]], 'w5l4136s3p13': [[69, 20], [75, 23]], 'w5l4136s3p14': [[69, 35], [75, 38]], 'w5l4136s3p15': [[75, 27], [81, 30]]}, {'w5l4136s3b0': [[50, 46], [86, 30]]}, [[50, 46], [86, 30], 'pass'], [86, 30, 4.2], [[58, 16, 26, 28]], []), ('l4-148', 0, '5v2 rondo kept moving: the five spread round the two hunters and the long pass switches to the ringed four on the far side', {'w5l4148s0p0': [[76.7, 19.7], [86, 16]], 'w5l4148s0p1': [[69, 38], [64, 44]], 'w5l4148s0p2': [[43, 42], [38, 48]], 'w5l4148s0p3': [[21, 28], [16, 34]], 'w5l4148s0p4': [[35, 8], [30, 14]], 'w5l4148s0p5': [[53, 20], [48, 26]], 'w5l4148s0p6': [[61, 30], [56, 36]]}, {'w5l4148s0b0': [[16, 44], [86, 16]]}, [[16, 44], [86, 16], 'pass'], [86, 16, 4.2], [], []), ('l4-148', 2, 'finals, goal on goal off: the long winner-stays arrow scores through the cone goal onto the ringed four, next pair waiting wide', {'w5l4148s2p0': [[74.3, 27.6], [84, 30]], 'w5l4148s2p1': [[53, 13], [60, 15]], 'w5l4148s2p2': [[65, 42], [72, 44]], 'w5l4148s2p3': [[39, 20], [46, 22]], 'w5l4148s2p4': [[21, 43], [28, 45]], 'w5l4148s2p5': [[45, 34], [52, 36]], 'w5l4148s2p6': [[29, 11], [36, 13]], 'w5l4148s2p7': [[57, 28], [64, 30]], 'w5l4148s2p8': [[73, 12], [80, 14]], 'w5l4148s2p9': [[73, 44], [80, 46]]}, {'w5l4148s2b0': [[20, 14], [84, 30]]}, [[20, 14], [84, 30], 'pass'], [84, 30, 4.2], [[18, 12, 56, 36]], [[90, 21], [90, 39]]), ('l4-85', 0, 'pass starts the 1v1: the long starting pass finds the ringed nine beyond the defender, mini goals at both ends', {'w5l485s0p2': [[76.1, 31.6], [86, 30]], 'w5l485s0p0': [[28, 20], [22, 16]], 'w5l485s0p1': [[74, 42], [68, 38]]}, {'w5l485s0b0': [[14, 42], [86, 30]]}, [[14, 42], [86, 30], 'pass'], [86, 30, 4.2], [], [[8, 22], [8, 38], [92, 22], [92, 38]]), ('l4-97', 2, 'magic square pulls play central: the long pass is drawn into the square onto the ringed four in the middle', {'w5l497s2p1': [[40.9, 34.1], [50, 30]], 'w5l497s2p0': [[15, 10], [20, 16]], 'w5l497s2p2': [[67, 12], [72, 18]], 'w5l497s2p3': [[75, 38], [80, 44]]}, {'w5l497s2b0': [[14, 46], [50, 30]]}, [[14, 46], [50, 30], 'pass'], [50, 30, 4.2], [[36, 14, 28, 32]], []), ('l4-97', 3, 'vertical thirds for direct duels: the long combination crosses all three thirds to the ringed four in the far lane', {'w5l497s3p1': [[74.7, 38.4], [84, 42]], 'w5l497s3p0': [[12, 48], [18, 44]], 'w5l497s3p2': [[44, 22], [50, 18]], 'w5l497s3p3': [[66, 24], [72, 20]]}, {'w5l497s3b0': [[16, 16], [84, 42]]}, [[16, 16], [84, 42], 'pass'], [84, 42, 4.2], [[10, 12, 24, 36], [38, 12, 24, 36], [66, 12, 24, 36]], []), ('f-10', 3, 'throw-in switches the opponent: the long throw from the touchline changes the marker and lands on the ringed nine far side', {'w5f10s3p4': [[75.0, 39.7], [84, 44]], 'w5f10s3p0': [[31, 25], [24, 28]], 'w5f10s3p1': [[53, 13], [46, 16]], 'w5f10s3p2': [[65, 33], [58, 36]], 'w5f10s3p3': [[77, 15], [70, 18]]}, {'w5f10s3b0': [[12, 10], [84, 44]]}, [[12, 10], [84, 44], 'pass'], [84, 44, 4.2], [], []), ('l6-24', 0, 'shoot from far or pass to win the 1:1: the long far arrow reaches the ringed nine beyond the last zone, duel won', {'w5l624s0p2': [[76.5, 33.1], [86, 30]], 'w5l624s0p0': [[52, 9], [56, 16]], 'w5l624s0p1': [[64, 37], [68, 44]], 'w5l624s0p3': [[34, 11], [38, 18]]}, {'w5l624s0b0': [[30, 48], [86, 30]]}, [[30, 48], [86, 30], 'pass'], [86, 30, 4.2], [[8, 14, 10, 32], [22, 14, 20, 32], [46, 14, 20, 32], [70, 14, 18, 32]], []), ('l6-24', 2, 'bind the defender, choose late: nine pins his man in the third zone while the long arrow picks the ringed eleven wide', {'w5l624s2p3': [[75.1, 18.5], [84, 14]], 'w5l624s2p0': [[44, 9], [40, 16]], 'w5l624s2p1': [[68, 21], [64, 28]], 'w5l624s2p2': [[62, 27], [58, 34]]}, {'w5l624s2b0': [[24, 44], [84, 14]]}, [[24, 44], [84, 14], 'pass'], [84, 14, 4.2], [[10, 12, 12, 36], [26, 12, 18, 36], [48, 12, 18, 36], [70, 12, 18, 36]], []), ('l7-20', 0, 'back four shift together ballwards: the long switch drops onto the ringed five, the whole line slid across with him', {'w5l720s0p5': [[42.4, 40.6], [34, 46]], 'w5l720s0p0': [[62, 13], [62, 20]], 'w5l720s0p1': [[74, 29], [74, 36]], 'w5l720s0p2': [[38, 7], [38, 14]], 'w5l720s0p3': [[30, 17], [30, 24]], 'w5l720s0p4': [[30, 29], [30, 36]], 'w5l720s0p6': [[52, 23], [52, 30]], 'w5l720s0p7': [[86, 37], [86, 44]]}, {'w5l720s0b0': [[84, 14], [34, 46]]}, [[84, 14], [34, 46], 'pass'], [34, 46, 4.2], [], []), ('l7-20', 2, 'direct play to the weak centre-back: the long targeted pass lands on the ringed four, three pressers closing round him', {'w5l720s2p0': [[57.1, 37.5], [66, 42]], 'w5l720s2p1': [[37, 21], [44, 18]], 'w5l720s2p2': [[51, 29], [58, 26]], 'w5l720s2p3': [[71, 33], [78, 30]], 'w5l720s2p4': [[47, 53], [54, 50]], 'w5l720s2p5': [[75, 51], [82, 48]]}, {'w5l720s2b0': [[14, 16], [66, 42]]}, [[14, 16], [66, 42], 'pass'], [66, 42, 4.2], [], []), ('f-11', 1, 'protest costs focus: play runs on far from the protest zone to the ringed nine while the argument is left behind', {'w6f11s1p0': [[76.8, 21.8], [86, 18]], 'w6f11s1p1': [[34, 34], [28, 38]], 'w6f11s1p2': [[54, 40], [48, 44]], 'w6f11s1p3': [[66, 24], [60, 28]], 'w6f11s1p4': [[76, 40], [70, 44]], 'w6f11s1p5': [[42, 12], [36, 16]]}, {'w6f11s1b0': [[18, 46], [86, 18]]}, [[18, 46], [86, 18], 'run'], [86, 18, 4.2], [[12, 28, 24, 20]], []), ('l2-3', 1, 'zonal references, shared cover: the long attack arrow meets the ringed three covering inside the zone, line shared round him', {'w6l23s1p3': [[53.4, 26.6], [44, 30]], 'w6l23s1p0': [[19, 36], [14, 30]], 'w6l23s1p1': [[35, 20], [30, 14]], 'w6l23s1p2': [[35, 52], [30, 46]], 'w6l23s1p4': [[61, 24], [56, 18]], 'w6l23s1p5': [[77, 30], [72, 24]], 'w6l23s1p6': [[85, 46], [80, 40]], 'w6l23s1p7': [[69, 52], [64, 46]]}, {'w6l23s1b0': [[88, 14], [44, 30]]}, [[88, 14], [44, 30], 'press'], [44, 30, 4.2], [[34, 16, 28, 28]], []), ('l4-115', 2, 'linking striker drops deep: the long build-up pass finds the ringed nine between the lines, first presser behind him', {'w6l4115s2p0': [[42.6, 33.5], [52, 30]], 'w6l4115s2p1': [[62, 12], [68, 16]], 'w6l4115s2p2': [[68, 38], [74, 42]], 'w6l4115s2p3': [[30, 10], [36, 14]], 'w6l4115s2p4': [[56, 26], [62, 30]], 'w6l4115s2p5': [[76, 20], [82, 24]], 'w6l4115s2p6': [[84, 36], [90, 40]]}, {'w6l4115s2b0': [[14, 44], [52, 30]]}, [[14, 44], [52, 30], 'pass'], [52, 30, 4.2], [], []), ('l4-141', 3, 'keep the ball in front, block the through pass: the long attack arrow dies on the ringed two at the front of the zone', {'w6l4141s3p1': [[47.6, 32.8], [38, 30]], 'w6l4141s3p0': [[33, 18], [26, 16]], 'w6l4141s3p2': [[33, 46], [26, 44]], 'w6l4141s3p3': [[51, 48], [44, 46]], 'w6l4141s3p4': [[69, 20], [62, 18]], 'w6l4141s3p5': [[81, 36], [74, 34]], 'w6l4141s3p6': [[73, 50], [66, 48]], 'w6l4141s3p7': [[91, 18], [84, 16]]}, {'w6l4141s3b0': [[86, 44], [38, 30]]}, [[86, 44], [38, 30], 'press'], [38, 30, 4.2], [[16, 12, 56, 36]], []), ('l6-5', 0, 'the game teaches, the coach asks: the long discovery run carries the ringed seven through the problem the game set', {'w6l65s0p3': [[74.5, 32.9], [84, 36]], 'w6l65s0p0': [[29, 49], [34, 42]], 'w6l65s0p1': [[43, 25], [48, 18]], 'w6l65s0p2': [[57, 51], [62, 44]], 'w6l65s0p4': [[65, 23], [70, 16]], 'w6l65s0p5': [[37, 39], [42, 32]]}, {'w6l65s0b0': [[16, 14], [84, 36]]}, [[16, 14], [84, 36], 'run'], [84, 36, 4.2], [], [])]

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
    frag = {"lane": "visuals-quality28",
            "rule": "next 16 q=4 scenes after quality4 through quality27 (q>=5 pool exhausted candidate, q=4 pool 101/1777; floor-locked l4-18[1], l4-131[2], l7-16[1] and l4-141[0] skipped, next scenes take slots) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality28-recompose",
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
    note = (" Quality28 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality28 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality28-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
