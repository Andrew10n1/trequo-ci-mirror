#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 31, fifteenth q=4 batch (2026-12-30).

Base main a11f01d04d91d244385c4506add0887cd5a6be83 (tree
b80560294568fd97889c29f17e8212578db534c2, train67+redfix, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and android curriculum.json blob ba403422 19834437 B
fetched as git blobs, SHA-verified; quality4-30 fragment
blobs fetched and SHA-verified likewise; tools/
visuals-quality31.py, tests/visuals-quality31.test.js and
the quality31 fragment absent at base, 404, quality30
present). Shared JSONs at base still carry pre-quality4
scenes, so candidate pool measured after applying
quality4-30 fragments on scratch copies: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 53/1777, reproducing the brief candidate exactly
(pristine q>=6 63/1777, q>=5 200/1777, q>=4 470/1777).
This batch takes the next 16 q=4 scenes in scene-pitch
file order, skipping eleven floor-locked scenes only:
l4-18[1], l4-131[2], l7-16[1], l4-141[0], l4-186[0],
l6-39[0], l6-49[0], l6-48[0] (known, quality16-30) plus
l4-129[3] and l4-130[3] (19 entities +2, 11 players +1,
3 zones +1 = 4 minimum) and l6-45[3] (20 entities +2,
12 players +1, 3 zones +1); none can improve without
falsifying the format, so the next scenes take their
slots. Targets: l6-37[0], l6-37[1], l6-40[0], l6-46[1],
l4-134[0], l4-137[3], a-40[1], l4-7[1], l4-10[3],
l4-3[0], l3-27[1], l6-16[1], l6-17[2], l7-7[4], l7-7[6],
l6-50[2]. Scenes disjoint from quality4-30,
order-independent. Batch q sum 64 -> 23: eight scenes
reach q=0, one q=2 (15 entities), seven q=3 format
floors (18-25 entities and 12-14 players preserved),
not skipped work. Arrowless 0/1777 and strict 1777/1777
already at ceiling candidate; this is quality
recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow (44.7-74.7 units) that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after quality4-30: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 53/1777 -> 37/1777, batch q sum 64 -> 23.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality31.py fragment [--root .] [--out f.json]
  visuals-quality31.py apply    [--root .]  # integrator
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
HAND = [('l6-37', 0, 'funnel sector narrows goalward: six attackers and two passers squeeze through the cone mouth, the long ball finding the ringed eleven inside the funnel', {'w10l637s0p0': [[84, 33], [90, 30]], 'w10l637s0p1': [[72, 19], [78, 16]], 'w10l637s0p2': [[72, 47], [78, 44]], 'w10l637s0p3': [[64, 25], [70, 22]], 'w10l637s0p4': [[64, 41], [70, 38]], 'w10l637s0p5': [[54, 15], [60, 12]], 'w10l637s0p6': [[54, 51], [60, 48]], 'w10l637s0p7': [[12, 15], [18, 12]], 'w10l637s0p8': [[12, 51], [18, 48]], 'w10l637s0p9': [[28, 21], [34, 18]], 'w10l637s0p10': [[69, 35], [80, 30]], 'w10l637s0p11': [[28, 45], [34, 42]], 'w10l637s0p12': [[40, 17], [46, 14]], 'w10l637s0p13': [[40, 49], [46, 46]]}, {'w10l637s0b0': [[16, 44], [80, 30]]}, [[16, 44], [80, 30], 'pass'], [80, 30, 4.2], [[14, 10, 70, 40]], [[68, 16], [68, 44]]), ('l6-37', 1, 'depth before horizontal: the first ball goes forward through the funnel to the ringed ten, sideways only after the defence is pinned back', {'w10l637s1p0': [[85, 30], [90, 34]], 'w10l637s1p1': [[71, 16], [76, 20]], 'w10l637s1p2': [[71, 44], [76, 48]], 'w10l637s1p3': [[63, 24], [68, 28]], 'w10l637s1p4': [[59, 38], [64, 42]], 'w10l637s1p5': [[51, 10], [56, 14]], 'w10l637s1p6': [[47, 46], [52, 50]], 'w10l637s1p7': [[15, 26], [20, 30]], 'w10l637s1p8': [[25, 40], [30, 44]], 'w10l637s1p9': [[72, 28], [82, 34]], 'w10l637s1p10': [[31, 10], [36, 14]], 'w10l637s1p11': [[39, 28], [44, 32]], 'w10l637s1p12': [[23, 48], [28, 52]], 'w10l637s1p13': [[43, 16], [48, 20]]}, {'w10l637s1b0': [[14, 16], [82, 34]]}, [[14, 16], [82, 34], 'pass'], [82, 34, 4.2], [[12, 10, 68, 38]], [[64, 10], [64, 52]]), ('l6-40', 0, 'two zones, one midline: the flat pass splits the four-man chain across the line and reaches the ringed ten free in the far zone', {'w10l640s0p0': [[44, 11], [50, 14]], 'w10l640s0p1': [[44, 21], [50, 24]], 'w10l640s0p2': [[44, 33], [50, 36]], 'w10l640s0p3': [[44, 43], [50, 46]], 'w10l640s0p4': [[10, 11], [16, 14]], 'w10l640s0p5': [[18, 41], [24, 44]], 'w10l640s0p6': [[28, 17], [34, 20]], 'w10l640s0p7': [[34, 47], [40, 50]], 'w10l640s0p8': [[58, 11], [64, 14]], 'w10l640s0p9': [[76, 34], [86, 30]], 'w10l640s0p10': [[62, 43], [68, 46]], 'w10l640s0p11': [[70, 15], [76, 18]]}, {'w10l640s0b0': [[12, 30], [86, 30]]}, [[12, 30], [86, 30], 'pass'], [86, 30, 4.2], [[6, 11, 40, 36], [54, 11, 40, 36]], []), ('l6-46', 1, 'vertical play with wall players at both ends: the long vertical ball hits the ringed twelve anchor, the far wall waiting for the return', {'w10l646s1p0': [[6, 34], [12, 30]], 'w10l646s1p1': [[20, 20], [26, 16]], 'w10l646s1p2': [[24, 48], [30, 44]], 'w10l646s1p3': [[36, 30], [42, 26]], 'w10l646s1p4': [[42, 18], [48, 14]], 'w10l646s1p5': [[48, 42], [54, 38]], 'w10l646s1p6': [[56, 24], [62, 20]], 'w10l646s1p7': [[62, 50], [68, 46]], 'w10l646s1p8': [[30, 56], [36, 52]], 'w10l646s1p9': [[52, 56], [58, 52]], 'w10l646s1p10': [[66, 34], [72, 30]], 'w10l646s1p11': [[75, 23], [84, 16]]}, {'w10l646s1b0': [[18, 48], [84, 16]]}, [[18, 48], [84, 16], 'pass'], [84, 16, 4.2], [[10, 10, 76, 38]], []), ('l4-134', 0, '7v7 two-zone game, full backs join: the low-zone 4v3 plays out and the long switch finds the ringed two arriving high on the far side', {'w10l4134s0p0': [[3, 28], [10, 30]], 'w10l4134s0p1': [[74, 37], [84, 42]], 'w10l4134s0p2': [[17, 44], [24, 46]], 'w10l4134s0p3': [[27, 22], [34, 24]], 'w10l4134s0p4': [[37, 38], [44, 40]], 'w10l4134s0p5': [[47, 14], [54, 16]], 'w10l4134s0p6': [[55, 32], [62, 34]], 'w10l4134s0p7': [[65, 12], [72, 14]], 'w10l4134s0p8': [[71, 26], [78, 28]], 'w10l4134s0p9': [[81, 16], [88, 18]], 'w10l4134s0p10': [[61, 48], [68, 50]], 'w10l4134s0p11': [[51, 48], [58, 50]]}, {'w10l4134s0b0': [[16, 14], [84, 42]]}, [[16, 14], [84, 42], 'pass'], [84, 42, 4.2], [[64, 32, 28, 18]], [[48, 10], [48, 50]]), ('l4-137', 3, 'pressing trap 6v8: keeper to centre-back is the trigger, the press funnels play to the touchline and the ringed seven closes the switch', {'w10l4137s3p0': [[94, 27], [88, 30]], 'w10l4137s3p1': [[82, 15], [76, 18]], 'w10l4137s3p2': [[76, 37], [70, 40]], 'w10l4137s3p3': [[66, 21], [60, 24]], 'w10l4137s3p4': [[58, 41], [52, 44]], 'w10l4137s3p5': [[50, 11], [44, 14]], 'w10l4137s3p6': [[17, 38], [26, 44]], 'w10l4137s3p7': [[40, 27], [34, 30]], 'w10l4137s3p8': [[48, 49], [42, 52]], 'w10l4137s3p9': [[24, 17], [18, 20]], 'w10l4137s3p10': [[36, 7], [30, 10]], 'w10l4137s3p11': [[58, 29], [52, 32]], 'w10l4137s3p12': [[70, 49], [64, 52]], 'w10l4137s3p13': [[18, 47], [12, 50]]}, {'w10l4137s3b0': [[84, 12], [40, 40]]}, [[84, 12], [26, 44], 'press'], [26, 44, 4.2], [], []), ('a-40', 1, 'the break that explains everything: one long diagonal breaks the block open and the ringed nine is already running through the crack', {'w10a40s1p0': [[3, 33], [10, 30]], 'w10a40s1p1': [[21, 17], [28, 14]], 'w10a40s1p2': [[27, 45], [34, 42]], 'w10a40s1p3': [[41, 27], [48, 24]], 'w10a40s1p4': [[51, 47], [58, 44]], 'w10a40s1p5': [[73, 24], [84, 20]], 'w10a40s1p6': [[63, 37], [70, 34]], 'w10a40s1p7': [[69, 51], [76, 48]], 'w10a40s1p8': [[55, 15], [62, 12]], 'w10a40s1p9': [[37, 55], [44, 52]]}, {'w10a40s1b0': [[14, 46], [84, 20]]}, [[14, 46], [84, 20], 'run'], [84, 20, 4.2], [], []), ('l4-7', 1, 'say it in seconds or lose them: one short clear message, the long ball to the ringed ten makes the picture before attention goes', {'fzl47s1p0': [[24, 40], [30, 44]], 'fzl47s1p1': [[72, 33], [82, 38]], 'fzl47s1p2': [[46, 14], [52, 18]]}, {'fzl47s1b0': [[16, 16], [82, 38]]}, [[16, 16], [82, 38], 'pass'], [82, 38, 4.2], [], [[46, 34]]), ('l4-10', 3, 'U8 ratio, one ball per pair: three pairs each with a ball, the long pass to the ringed nine shows every pair working at once', {'fzl410s3p0': [[18, 19], [24, 16]], 'fzl410s3p1': [[30, 41], [36, 38]], 'fzl410s3p2': [[46, 17], [52, 14]], 'fzl410s3p3': [[70, 23], [80, 18]], 'fzl410s3p4': [[58, 47], [64, 44]], 'fzl410s3p5': [[38, 53], [44, 50]]}, {'fzl410s3b0': [[14, 44], [80, 18]], 'fzl410s3b1': [[28, 30], [58, 26]], 'fzl410s3b2': [[70, 52], [40, 34]]}, [[14, 44], [80, 18], 'pass'], [80, 18, 4.2], [], []), ('l4-3', 0, 'small-sided, more touches and decisions: the long ball into the ringed nine in a tight 3v3, everybody close to the game', {'fzl43s0p0': [[10, 33], [16, 36]], 'fzl43s0p1': [[30, 13], [36, 16]], 'fzl43s0p2': [[36, 43], [42, 46]], 'fzl43s0p3': [[52, 17], [58, 20]], 'fzl43s0p4': [[58, 39], [64, 42]], 'fzl43s0p5': [[72, 30], [82, 36]]}, {'fzl43s0b0': [[14, 14], [82, 36]]}, [[14, 14], [82, 36], 'pass'], [82, 36, 4.2], [], []), ('l3-27', 1, 'shoot from your own zone only: the long shot from the left zone knocks toward the cones, the ringed nine waiting over the line', {'fzl327s1p0': [[72, 36], [84, 30]], 'fzl327s1p1': [[11, 48], [16, 44]]}, {'fzl327s1b0': [[16, 30], [84, 30]]}, [[16, 30], [84, 30], 'pass'], [84, 30, 4.2], [[6, 8, 20, 44], [76, 8, 20, 44]], [[50, 12], [50, 24], [50, 36], [50, 48]]), ('l6-16', 1, 'the tackle is a timing decision: wait, wait, then the long press run lands on the ringed nine exactly as he touches it loose', {'fzl616s1p0': [[6, 22], [12, 18]], 'fzl616s1p1': [[30, 44], [36, 40]], 'fzl616s1p2': [[71, 30], [80, 24]], 'fzl616s1p3': [[56, 48], [62, 44]]}, {'fzl616s1b0': [[70, 16], [80, 24]]}, [[18, 46], [80, 24], 'press'], [80, 24, 4.2], [], []), ('l6-17', 2, 'trap them wide and all eleven squeeze: the long press run herds the ringed seven to the touchline as the block slides across', {'fzl617s2p0': [[5, 27], [12, 30]], 'fzl617s2p1': [[23, 13], [30, 16]], 'fzl617s2p2': [[31, 39], [38, 42]], 'fzl617s2p3': [[47, 21], [54, 24]], 'fzl617s2p4': [[59, 45], [66, 48]], 'fzl617s2p5': [[74, 39], [84, 44]]}, {'fzl617s2b0': [[76, 36], [84, 44]]}, [[16, 14], [84, 44], 'press'], [84, 44, 4.2], [[74, 34, 22, 20]], []), ('l7-7', 4, 'first job after a loss, press the ball: the long recovery run closes straight onto the ringed six before he can turn', {'fzl77s4p0': [[18, 19], [24, 16]], 'fzl77s4p1': [[30, 41], [36, 38]], 'fzl77s4p2': [[42, 21], [48, 18]], 'fzl77s4p3': [[52, 47], [58, 44]], 'fzl77s4p4': [[68, 27], [78, 22]], 'fzl77s4p5': [[80, 43], [86, 40]], 'fzl77s4p6': [[62, 13], [68, 10]]}, {'fzl77s4b0': [[88, 14], [78, 22]]}, [[16, 44], [78, 22], 'press'], [78, 22, 4.2], [], []), ('l7-7', 6, 'Real Madrid after a central loss: close the inside first, the long squeeze run shuts the ringed seven in the middle', {'fzl77s6p0': [[36, 17], [30, 14]], 'fzl77s6p1': [[35, 20], [44, 26]], 'fzl77s6p2': [[64, 45], [58, 42]], 'fzl77s6p3': [[76, 19], [70, 16]], 'fzl77s6p4': [[82, 37], [76, 34]], 'fzl77s6p5': [[94, 25], [88, 22]], 'fzl77s6p6': [[70, 55], [64, 52]]}, {'fzl77s6b0': [[36, 38], [44, 26]]}, [[84, 46], [44, 26], 'press'], [44, 26, 4.2], [], []), ('l6-50', 2, 'defence counters on the big goal: the long counter ball races through the cone gates to the ringed fourteen sprinting clear', {'fzl650s2p0': [[2, 27], [8, 30]], 'fzl650s2p1': [[16, 11], [22, 14]], 'fzl650s2p2': [[20, 41], [26, 44]], 'fzl650s2p3': [[32, 21], [38, 24]], 'fzl650s2p4': [[36, 45], [42, 48]], 'fzl650s2p5': [[48, 11], [54, 14]], 'fzl650s2p6': [[52, 37], [58, 40]], 'fzl650s2p7': [[62, 21], [68, 24]], 'fzl650s2p8': [[66, 7], [72, 10]], 'fzl650s2p9': [[70, 45], [76, 48]], 'fzl650s2p10': [[56, 49], [62, 52]], 'fzl650s2p11': [[78, 11], [84, 14]], 'fzl650s2p12': [[84, 45], [90, 48]], 'fzl650s2p13': [[75, 30], [86, 34]]}, {'fzl650s2b0': [[14, 16], [86, 34]]}, [[14, 16], [86, 34], 'run'], [86, 34, 4.2], [], [[30, 8], [30, 52], [52, 8], [52, 52], [74, 8], [74, 52]])]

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
    frag = {"lane": "visuals-quality31",
            "rule": "next 16 q=4 scenes after quality4 through quality30 (q>=5 pool exhausted candidate, q=4 pool 53/1777; floor-locked l4-18[1], l4-131[2], l7-16[1], l4-141[0], l4-186[0], l6-39[0], l6-49[0], l6-48[0], l4-129[3], l4-130[3] and l6-45[3] skipped, next scenes take slots) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality31-recompose",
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
    note = (" Quality31 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality31 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality31-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
