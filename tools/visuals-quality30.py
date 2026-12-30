#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 30, fourteenth q=4 batch (2026-12-30).

Base main 34d324b33bdccda3ab65919cd8f1410a1e6c1a35 (tree
0f06638089a7a4f53176347974a0ee93b0cf377d, train66, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and curriculum.json blob ba403422 19834437 B
fetched as git blobs, SHA-verified; quality4-29 fragment
blobs fetched and SHA-verified likewise; tools/
visuals-quality30.py, tests/visuals-quality30.test.js and
the quality30 fragment absent at base, 404, quality29
present). Shared JSONs at base still carry pre-quality4
scenes, so candidate pool measured after applying
quality4-29 fragments on scratch copies: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 69/1777, reproducing the brief candidate exactly
(pristine q>=6 63/1777, q>=5 200/1777, q>=4 470/1777).
This batch takes the next 16 q=4 scenes in scene-pitch
file order, skipping eight floor-locked scenes only:
l4-18[1], l4-131[2], l7-16[1], l4-141[0], l4-186[0] and
l6-39[0] (known, quality16-29) plus l6-49[0] (22 entities
+2, 12 players +1, 5 zones +1 = 4 minimum) and l6-48[0]
(21 entities +2, 12 players +1, 4 zones +1); none can
improve without falsifying the format, so the next scenes
take their slots. Targets: l6-47[1], l6-47[2], f-07[2],
f-07[3], l4-146[1], l6-32[1], l6-32[2], l4-144[3],
a-41[0], a-41[1], a-43[0], a-43[1], l4-147[0], l6-28[0],
l6-28[1], l6-35[0]. Scenes disjoint from quality4-29,
order-independent. Batch q sum 64 -> 24: six scenes reach
q=0; the rest are format floors (entity/player/zone counts
preserved: q=3 scenes carry 18-19 entities and 12-14
players, q=2 scenes 16 entities, q=1 scenes 15 entities
or 3 zones), not skipped work. Arrowless 0/1777 and
strict 1777/1777 already at ceiling candidate; this is
quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow (32.8-76.2 units) that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after quality4-29: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 69/1777 -> 53/1777, batch q sum 64 -> 24.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality30.py fragment [--root .] [--out f.json]
  visuals-quality30.py apply    [--root .]  # integrator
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
HAND = [('l6-47', 1, 'switch through the middle zone: the long diagonal crosses the narrow middle third onto the ringed four wide right, the block dragged left', {'w7l647s1p0': [[10, 46], [16, 42]], 'w7l647s1p1': [[22, 24], [28, 20]], 'w7l647s1p2': [[40, 42], [46, 38]], 'w7l647s1p3': [[74.8, 19.9], [84, 16]], 'w7l647s1p4': [[46, 28], [52, 24]], 'w7l647s1p5': [[56, 48], [62, 44]], 'w7l647s1p6': [[66, 36], [72, 32]], 'w7l647s1p7': [[32, 18], [38, 14]]}, {'w7l647s1b0': [[14, 46], [84, 16]]}, [[14, 46], [84, 16], 'pass'], [84, 16, 4.2], [[8, 12, 24, 36], [38, 12, 24, 36], [68, 12, 24, 36]], []), ('l6-47', 2, '6v4 in field one, two defenders wait in field two: the long pass leaves the crowded first field for the ringed waiting defender in the second', {'w7l647s2p0': [[9, 13], [14, 18]], 'w7l647s2p1': [[19, 33], [24, 38]], 'w7l647s2p2': [[29, 15], [34, 20]], 'w7l647s2p3': [[37, 37], [42, 42]], 'w7l647s2p4': [[45, 21], [50, 26]], 'w7l647s2p5': [[25, 43], [30, 48]], 'w7l647s2p6': [[33, 27], [38, 32]], 'w7l647s2p7': [[43, 9], [48, 14]], 'w7l647s2p8': [[49, 39], [54, 44]], 'w7l647s2p9': [[21, 23], [26, 28]], 'w7l647s2p10': [[72.7, 23.6], [82, 20]], 'w7l647s2p11': [[71, 37], [76, 42]]}, {'w7l647s2b0': [[20, 44], [82, 20]]}, [[20, 44], [82, 20], 'pass'], [82, 20, 4.2], [[6, 12, 50, 36], [64, 12, 30, 36]], []), ('f-07', 2, 'player without shin guards: the long run stops at the ringed seven, who cannot play until the guards are on, team-mates held back', {'w8f07s2p0': [[74.2, 28.2], [84, 30]], 'w8f07s2p1': [[36, 40], [30, 44]], 'w8f07s2p2': [[52, 12], [46, 16]], 'w8f07s2p3': [[28, 26], [22, 30]], 'w8f07s2p4': [[68, 38], [62, 42]], 'w8f07s2p5': [[76, 14], [70, 18]]}, {'w8f07s2b0': [[18, 18], [84, 30]]}, [[18, 18], [84, 30], 'run'], [84, 30, 4.2], [], []), ('f-07', 3, 'only seven players left: the compact block stays tight in its zone and the long attack is funnelled onto the ringed nine in the middle', {'w8f07s3p0': [[32, 26], [36, 20]], 'w8f07s3p1': [[38, 48], [42, 42]], 'w8f07s3p2': [[54, 24], [58, 18]], 'w8f07s3p3': [[30, 38], [34, 32]], 'w8f07s3p4': [[58, 46], [62, 40]], 'w8f07s3p5': [[44, 54], [48, 48]], 'w8f07s3p6': [[59.2, 33.9], [50, 30]], 'w8f07s3p7': [[80, 22], [84, 16]], 'w8f07s3p8': [[84, 50], [88, 44]], 'w8f07s3p9': [[70, 36], [74, 30]]}, {'w8f07s3b0': [[88, 46], [50, 30]]}, [[88, 46], [50, 30], 'press'], [50, 30, 4.2], [[30, 14, 40, 32]], []), ('l4-146', 1, 'two balls, constant one-v-ones: the first ball flies long to the ringed ten for his duel while the second ball starts the next duel below', {'w8l4146s1p0': [[21, 27], [28, 30]], 'w8l4146s1p1': [[45, 41], [52, 44]], 'w8l4146s1p2': [[72.7, 21.7], [82, 18]], 'w8l4146s1p3': [[57, 25], [64, 28]], 'w8l4146s1p4': [[33, 13], [40, 16]]}, {'w8l4146s1b0': [[16, 44], [82, 18]], 'w8l4146s1b1': [[22, 16], [70, 44]]}, [[16, 44], [82, 18], 'pass'], [82, 18, 4.2], [[14, 12, 72, 36]], []), ('l6-32', 1, 'pass on and follow, the overload follows the ball: the long pass crosses all three strips to the ringed ten, followers arriving behind it', {'w8l632s1p0': [[12, 38], [18, 42]], 'w8l632s1p1': [[30, 20], [36, 24]], 'w8l632s1p2': [[52, 40], [58, 44]], 'w8l632s1p3': [[74.3, 33.5], [84, 36]], 'w8l632s1p4': [[60, 16], [66, 20]], 'w8l632s1p5': [[40, 30], [46, 34]]}, {'w8l632s1b0': [[14, 18], [84, 36]]}, [[14, 18], [84, 36], 'pass'], [84, 36, 4.2], [[8, 12, 24, 36], [38, 12, 24, 36], [68, 12, 24, 36]], []), ('l6-32', 2, 'vertical pass to the wall player, direct return: the long vertical ball finds the ringed nine with his back to goal, ready to lay it straight back', {'w8l632s2p0': [[25, 25], [20, 20]], 'w8l632s2p1': [[57, 21], [52, 16]], 'w8l632s2p2': [[65, 49], [60, 44]], 'w8l632s2p3': [[43, 41], [38, 36]], 'w8l632s2p4': [[74.4, 32.8], [84, 30]], 'w8l632s2p5': [[35, 51], [30, 46]]}, {'w8l632s2b0': [[30, 46], [84, 30]]}, [[30, 46], [84, 30], 'pass'], [84, 30, 4.2], [[12, 12, 76, 36]], []), ('l4-144', 3, '10v0 build-up triangles pull the two imagined defenders apart: the long pass through the centre finds the ringed eleven, defenders stranded wide', {'w8l4144s3p0': [[13, 23], [18, 18]], 'w8l4144s3p1': [[23, 45], [28, 40]], 'w8l4144s3p2': [[33, 27], [38, 22]], 'w8l4144s3p3': [[41, 49], [46, 44]], 'w8l4144s3p4': [[49, 35], [54, 30]], 'w8l4144s3p5': [[53, 53], [58, 48]], 'w8l4144s3p6': [[65, 41], [70, 36]], 'w8l4144s3p7': [[71, 23], [76, 18]], 'w8l4144s3p8': [[29, 55], [34, 50]], 'w8l4144s3p9': [[76.2, 32.0], [86, 30]], 'w8l4144s3p10': [[61, 21], [66, 16]], 'w8l4144s3p11': [[75, 51], [80, 46]]}, {'w8l4144s3b0': [[16, 44], [86, 30]]}, [[16, 44], [86, 30], 'pass'], [86, 30, 4.2], [[58, 20, 28, 20]], []), ('a-41', 0, 'third corner, second goal conceded: the long corner swings from the flag onto the ringed nine in the box, markers a step behind him', {'w8a41s0p0': [[62, 24], [58, 30]], 'w8a41s0p1': [[70, 36], [66, 42]], 'w8a41s0p2': [[82, 34], [78, 40]], 'w8a41s0p3': [[68, 10], [64, 16]], 'w8a41s0p4': [[88, 38], [84, 44]], 'w8a41s0p5': [[92, 14], [88, 20]], 'w8a41s0p6': [[78.1, 33.9], [72, 26]], 'w8a41s0p7': [[56, 38], [52, 44]], 'w8a41s0p8': [[52, 12], [48, 18]]}, {'w8a41s0b0': [[92, 52], [72, 26]]}, [[92, 52], [72, 26], 'pass'], [72, 26, 4.2], [[62, 16, 30, 28]], []), ('a-41', 1, 'own corner becomes the counter: the long clearance-run breaks from the own box to the ringed nine, the whole team sprinting out behind him', {'w8a41s1p0': [[17, 33], [24, 30]], 'w8a41s1p1': [[76.5, 25.1], [86, 22]], 'w8a41s1p2': [[61, 47], [68, 44]], 'w8a41s1p3': [[29, 21], [36, 18]], 'w8a41s1p4': [[37, 45], [44, 42]], 'w8a41s1p5': [[49, 31], [56, 28]], 'w8a41s1p6': [[55, 17], [62, 14]], 'w8a41s1p7': [[23, 53], [30, 50]], 'w8a41s1p8': [[7, 23], [14, 20]], 'w8a41s1p9': [[71, 39], [78, 36]], 'w8a41s1p10': [[43, 53], [50, 50]], 'w8a41s1p11': [[33, 35], [40, 32]]}, {'w8a41s1b0': [[18, 44], [86, 22]]}, [[18, 44], [86, 22], 'run'], [86, 22, 4.2], [[8, 16, 28, 28]], []), ('a-43', 0, 'leading 1-0 in the 82nd minute yet attacking like 0-0: the long pass still drives into the final third onto the ringed nine instead of killing the game', {'w9a43s0p0': [[28, 15], [34, 20]], 'w9a43s0p1': [[36, 39], [42, 44]], 'w9a43s0p2': [[52, 23], [58, 28]], 'w9a43s0p3': [[74.2, 27.9], [84, 30]], 'w9a43s0p4': [[60, 9], [66, 14]], 'w9a43s0p5': [[68, 41], [74, 46]], 'w9a43s0p6': [[8, 31], [14, 36]]}, {'w9a43s0b0': [[18, 16], [84, 30]]}, [[18, 16], [84, 30], 'pass'], [84, 30, 4.2], [[62, 10, 30, 40]], []), ('a-43', 1, "the keeper who gifts the corner: the long ball from the keeper's hands travels all the way to the ringed nine waiting at the corner flag", {'w9a43s1p0': [[31, 21], [24, 18]], 'w9a43s1p1': [[45, 45], [38, 42]], 'w9a43s1p2': [[59, 27], [52, 24]], 'w9a43s1p3': [[78.3, 45.6], [88, 48]], 'w9a43s1p4': [[79, 35], [72, 32]]}, {'w9a43s1b0': [[16, 30], [88, 48]]}, [[16, 30], [88, 48], 'pass'], [88, 48, 4.2], [], []), ('l4-147', 0, 'remove-a-player press, nine against the stand-in opponent: the long press run closes on the ringed ten as the shape adjusts around the missing presser', {'w9l4147s0p0': [[17, 12], [22, 16]], 'w9l4147s0p1': [[25, 30], [30, 34]], 'w9l4147s0p2': [[33, 14], [38, 18]], 'w9l4147s0p3': [[39, 38], [44, 42]], 'w9l4147s0p4': [[47, 20], [52, 24]], 'w9l4147s0p5': [[53, 42], [58, 46]], 'w9l4147s0p6': [[59, 12], [64, 16]], 'w9l4147s0p7': [[65, 34], [70, 38]], 'w9l4147s0p8': [[74.3, 32.4], [84, 30]], 'w9l4147s0p9': [[71, 10], [76, 14]], 'w9l4147s0p10': [[75, 44], [80, 48]], 'w9l4147s0p11': [[57, 26], [62, 30]], 'w9l4147s0p12': [[43, 28], [48, 32]], 'w9l4147s0p13': [[31, 46], [36, 50]]}, {'w9l4147s0b0': [[90, 44], [84, 30]]}, [[20, 46], [84, 30], 'press'], [84, 30, 4.2], [], []), ('l6-28', 0, 'flat pass through the chain to the free player: the long flat ball splits the four-man chain and reaches the ringed eleven spare on the far side', {'w10l628s0p0': [[46, 18], [52, 14]], 'w10l628s0p1': [[50, 32], [56, 28]], 'w10l628s0p2': [[46, 48], [52, 44]], 'w10l628s0p3': [[54, 40], [60, 36]], 'w10l628s0p4': [[28, 24], [34, 20]], 'w10l628s0p5': [[36, 46], [42, 42]], 'w10l628s0p6': [[62, 48], [68, 44]], 'w10l628s0p7': [[68, 20], [74, 16]], 'w10l628s0p8': [[10, 34], [16, 30]], 'w10l628s0p9': [[22, 52], [28, 48]], 'w10l628s0p10': [[76.1, 25.6], [86, 24]], 'w10l628s0p11': [[58, 34], [64, 30]]}, {'w10l628s0b0': [[14, 36], [86, 24]]}, [[14, 36], [86, 24], 'pass'], [86, 24, 4.2], [[6, 12, 40, 36], [54, 12, 40, 36]], []), ('l6-28', 1, 'Klatsch, lay it off into the run: the long lay-off drops into the stride of the ringed seven bursting through the second field', {'w10l628s1p0': [[44, 12], [48, 18]], 'w10l628s1p1': [[50, 28], [54, 34]], 'w10l628s1p2': [[44, 40], [48, 46]], 'w10l628s1p3': [[58, 18], [62, 24]], 'w10l628s1p4': [[32, 24], [36, 30]], 'w10l628s1p5': [[66, 42], [70, 48]], 'w10l628s1p6': [[74.9, 33.9], [84, 38]], 'w10l628s1p7': [[20, 36], [24, 42]], 'w10l628s1p8': [[10, 18], [14, 24]], 'w10l628s1p9': [[72, 10], [76, 16]], 'w10l628s1p10': [[60, 34], [64, 40]], 'w10l628s1p11': [[36, 8], [40, 14]]}, {'w10l628s1b0': [[30, 14], [84, 38]]}, [[30, 14], [84, 38], 'pass'], [84, 38, 4.2], [[8, 11, 38, 38], [54, 11, 38, 38]], []), ('l6-35', 0, 'wall players give the fast finish: the long ball off the wall sends the ringed seven in to finish before the defence can reset', {'w10l635s0p0': [[9, 26], [16, 30]], 'w10l635s0p1': [[51, 14], [58, 18]], 'w10l635s0p2': [[57, 40], [64, 44]], 'w10l635s0p3': [[31, 20], [38, 24]], 'w10l635s0p4': [[41, 38], [48, 42]], 'w10l635s0p5': [[76.4, 33.0], [86, 30]], 'w10l635s0p6': [[65, 12], [72, 16]]}, {'w10l635s0b0': [[28, 48], [86, 30]]}, [[28, 48], [86, 30], 'pass'], [86, 30, 4.2], [[12, 12, 76, 36]], [])]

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
    frag = {"lane": "visuals-quality30",
            "rule": "next 16 q=4 scenes after quality4 through quality29 (q>=5 pool exhausted candidate, q=4 pool 69/1777; floor-locked l4-18[1], l4-131[2], l7-16[1], l4-141[0], l4-186[0], l6-39[0], l6-49[0] and l6-48[0] skipped, next scenes take slots) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality30-recompose",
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
    note = (" Quality30 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality30 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality30-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
