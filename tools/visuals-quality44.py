"""Quality-weakest scene recomposition batch 44, eleventh q=3 batch (2026-12-31).

Base main 0e9651563fbbd0140a0248c34aae2bbaf656ee8a (tree
d9587bbeb715297286fd88149edb58e2cb122629, train81, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob a2183912
7638928 B and android curriculum.json blob a26caa2f
19525247 B fetched as git blobs, SHA-verified; quality4-43
fragment blobs (40) fetched and SHA-verified likewise;
tools/visuals-quality44.py, tests/visuals-quality44.test.js
and the quality44 fragment absent at base, 404;
tools/visuals-quality43.py present at base). Shared JSONs
at base already carry quality4-43 applied (note tail
Quality43), so candidate pool is the base itself: strict
1777/1777, arrowless 0/1777, q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777, q>=4 11/1777, q=3 122/1777, distribution
q0 954, q1 369, q2 321, q3 122, q4 11 (sum 1777),
reproducing the q43 candidate-after exactly. Touched by
quality4-43: 632 scenes, of which 48 still q=3 on format
floors; untouched q=3 pool 74/1777.

q>=4 floor-locked, do not falsify (audited in q36, recount
exact here, same eleven ids): all eleven remaining q=4
scenes score 0 on arrow length, multi-arrow, ring
distance, spacing, edge, zone area and median move; q=4
is exactly ents>=18 (+2) + players>=10 (+1) + zones>=3
(+1) under count preservation. Dropping below 4 requires
deleting a player, zone, label, ball, ring or the one
arrow, falsifying the captioned format or breaking
strict-Tifo; no deleting players/zones to game the rubric.
This batch therefore continues the q=3 pool: the next
sixteen untouched q=3 scenes in file order (l2-3[3],
l4-115[0], l4-115[3], a-42[2], l4-174[0], l6-26[2],
l6-27[0], f-09[0], l3-2[0], l3-2[2], l4-116[2], l7-2[0],
a-44[1], l4-175[2], l6-23[0], l6-23[1]), disjoint from
quality4-43, order-independent. Eleven drop to q=0, three
to q=1 (l6-26[2]: 15 entities preserved, ents>=15 format
floor; l6-23[0] and l6-23[1]: 4 zones preserved, zones>=3
format floor), one to q=2 (l4-174[0]: 16 entities and 10
players preserved, ents>=15 + players>=10 floors), one
stays q=3 on format floors (l3-2[0] 22 ents/12 players:
ents>=18 +2 and players>=10 +1, all other components 0;
recomposed with a far longer arrow, floor kept honestly,
no player deleted to game the rubric). Batch q sum
48 -> 8. Arrowless 0/1777 and strict 1777/1777 already
at ceiling; quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count,
arc count and verdict labels EN/DE preserved per
scene (two-arrow scenes consolidate to the one caption
arrow, as in every prior batch). Each scene recomposed
wholesale with its own concept geometry: ONE huge arrow
that is the caption action, ring on focal figure at arrow
head, quiet supporting figures spread full pitch, every
player moves >=4.0, no two scenes share player-path
geometry. Entities carry no colour; renderer owns gold
#E3C078 on deep violet #201438, exactly the existing 2
board styles, no Tifo assets/geometry copied.

Expected after: strict 1777/1777 -> 1777/1777 (denominator
never shrunk), arrowless 0 -> 0, q>=7 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777, q>=4
11/1777 -> 11/1777 (floor-locked), q=3 122/1777 ->
107/1777, batch q sum 48 -> 8. Internal authoring
rubric, not 20/20, not owner score; candidate-unproven
until integrator apply + exact-head proof. Checklist
9/11 = 82% proven-complete items (NOT app quality), no
checklist flip claimed. Deadline 2027-01-10.

Usage:
  visuals-quality44.py fragment [--root .] [--out f.json]
  visuals-quality44.py apply    [--root .]  # integrator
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
HAND = [['l2-3', 3, 'zonal marking demands organisation: the long switch finds the ringed seven holding the far zone while the whole back line shifts across together', {'w6l23s3p0': [[22, 39], [16, 42]], 'w6l23s3p1': [[27, 20], [32, 16]], 'w6l23s3p2': [[40, 37], [34, 34]], 'w6l23s3p3': [[44, 20], [50, 18]], 'w6l23s3p4': [[57, 36], [52, 40]], 'w6l23s3p5': [[75.7, 38.3], [86, 42]], 'w6l23s3p6': [[64, 17], [68, 22]], 'w6l23s3p7': [[74, 41], [70, 36]]}, {'w6l23s3b0': [[17.1, 18.8], [80.4, 41.7]]}, [[14, 16], [86, 42], 'pass'], [86, 42, 4.2], [[58, 8, 34, 44]], []], ['l4-115', 0, 'target striker pins both centre-backs high: the long direct pass is played into the ringed nine and the team plays off his layoff', {'w6l4115s0p0': [[75.7, 21.7], [86, 18]], 'w6l4115s0p1': [[76, 31], [70, 28]], 'w6l4115s0p2': [[66, 44], [72, 42]], 'w6l4115s0p3': [[53, 16], [48, 20]], 'w6l4115s0p4': [[56, 38], [50, 40]], 'w6l4115s0p5': [[26, 25], [30, 30]], 'w6l4115s0p6': [[86, 39], [90, 34]]}, {'w6l4115s0b0': [[18.1, 44.2], [81.5, 21.3]]}, [[14, 44], [86, 18], 'pass'], [86, 18, 4.2], [], []], ['l4-115', 3, 'children rotate the striker roles: the long pass finds the ringed ten taking his turn as target while the nine drops to link', {'w6l4115s3p0': [[64, 23], [58, 20]], 'w6l4115s3p1': [[73.8, 39.8], [84, 44]], 'w6l4115s3p2': [[37, 36], [32, 40]], 'w6l4115s3p3': [[76, 28], [70, 30]], 'w6l4115s3p4': [[68, 19], [72, 14]], 'w6l4115s3p5': [[86, 37], [90, 32]]}, {'w6l4115s3b0': [[18.8, 18.9], [78.6, 43.5]]}, [[16, 16], [84, 44], 'pass'], [84, 44, 4.2], [], []], ['a-42', 2, 'the incoming player gets one clear job: the ringed eight sprints the long line into his position and knows exactly where to press', {'w6a42s2p0': [[75.7, 20.0], [86, 16]], 'w6a42s2p1': [[69, 36], [64, 40]], 'w6a42s2p2': [[50, 16], [44, 18]], 'w6a42s2p3': [[68, 23], [72, 28]], 'w6a42s2p4': [[56, 47], [52, 42]], 'w6a42s2p5': [[28, 36], [34, 32]]}, {'w6a42s2b0': [[18.2, 44.1], [81.5, 19.5]]}, [[14, 44], [86, 16], 'run'], [86, 16, 4.2], [], []], ['l4-174', 0, 'compact block leaves little space: the long diagonal stretches the squeezed block to the ringed five on the far side of it', {'w6l4174s0p0': [[35, 20], [30, 16]], 'w6l4174s0p1': [[40, 38], [34, 40]], 'w6l4174s0p2': [[22, 25], [18, 30]], 'w6l4174s0p3': [[56, 21], [52, 16]], 'w6l4174s0p4': [[48, 38], [54, 34]], 'w6l4174s0p5': [[55, 42], [50, 46]], 'w6l4174s0p6': [[63, 14], [68, 18]], 'w6l4174s0p7': [[76, 34], [70, 32]], 'w6l4174s0p8': [[60, 41], [66, 44]], 'w6l4174s0p9': [[75.7, 40.3], [86, 44]]}, {'w6l4174s0b0': [[17.1, 20.8], [80.4, 43.7]]}, [[14, 18], [86, 44], 'pass'], [86, 44, 4.2], [[46, 8, 34, 44]], []], ['l6-26', 2, 'two linked pairs, back serves front: the long serve from the back pair finds the ringed eight in the front pair beyond the press', {'w6l626s2p0': [[28, 38], [22, 40]], 'w6l626s2p1': [[32, 39], [36, 44]], 'w6l626s2p2': [[32, 35], [28, 30]], 'w6l626s2p3': [[36, 36], [42, 32]], 'w6l626s2p4': [[75.7, 20.0], [86, 16]], 'w6l626s2p5': [[67, 20], [72, 24]], 'w6l626s2p6': [[70, 16], [64, 14]], 'w6l626s2p7': [[60, 31], [66, 34]]}, {'w6l626s2b0': [[18.2, 44.1], [81.5, 19.5]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [[8, 26, 36, 28], [56, 6, 38, 28]], []], ['l6-27', 0, 'called numbers, speed decides who attacks: the ringed nine reacts first and sprints the long line into the attacking zone', {'w6l627s0p0': [[26, 13], [30, 18]], 'w6l627s0p1': [[75.6, 21.5], [86, 18]], 'w6l627s0p2': [[52, 46], [58, 42]], 'w6l627s0p3': [[77, 36], [72, 32]]}, {'w6l627s0b0': [[18.1, 42.3], [81.5, 21.2]]}, [[14, 42], [86, 18], 'run'], [86, 18, 4.2], [[40, 8, 52, 44]], []], ['f-09', 0, 'the tactical foul stops the counter at nil risk: the ringed ten breaks the long line and the six closes him before halfway opens', {'w6f09s0p0': [[75.6, 38.5], [86, 42]], 'w6f09s0p1': [[68, 36], [74, 32]], 'w6f09s0p2': [[63, 20], [58, 16]], 'w6f09s0p3': [[55, 40], [60, 44]], 'w6f09s0p4': [[50, 26], [44, 24]], 'w6f09s0p5': [[24, 27], [18, 30]]}, {'w6f09s0b0': [[17.1, 20.7], [80.5, 41.8]]}, [[14, 18], [86, 42], 'run'], [86, 42, 4.2], [], []], ['l3-2', 0, 'overload one side to isolate the other: numbers in the box draw the block and the long switch frees the ringed nine alone', {'w6l32s0p0': [[14, 24], [20, 20]], 'w6l32s0p1': [[35, 40], [30, 36]], 'w6l32s0p2': [[17, 40], [22, 44]], 'w6l32s0p3': [[44, 28], [38, 26]], 'w6l32s0p4': [[20, 29], [14, 32]], 'w6l32s0p5': [[29, 40], [34, 44]], 'w6l32s0p6': [[36, 12], [42, 16]], 'w6l32s0p7': [[42, 38], [48, 36]], 'w6l32s0p8': [[48, 26], [54, 22]], 'w6l32s0p9': [[68, 42], [62, 44]], 'w6l32s0p10': [[70, 18], [64, 14]], 'w6l32s0p11': [[77.7, 19.8], [88, 16]]}, {'w6l32s0b0': [[16.4, 44.1], [83.2, 19.5]]}, [[12, 44], [88, 16], 'pass'], [88, 16, 4.2], [[10, 10, 36, 40]], [[10, 10], [10, 50], [46, 10], [46, 50]]], ['l3-2', 2, 'third man, the pass you do not see coming: the long ball bypasses the wall pass and finds the ringed ten running beyond', {'w6l32s2p0': [[33, 22], [28, 18]], 'w6l32s2p1': [[43, 32], [48, 36]], 'w6l32s2p2': [[75.7, 20.0], [86, 16]], 'w6l32s2p3': [[56, 25], [62, 28]], 'w6l32s2p4': [[65, 46], [70, 42]]}, {'w6l32s2b0': [[18.2, 44.1], [81.5, 19.5]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [], []], ['l4-116', 2, 'long shots waste good attacks: work it into the box instead, the long cutback pass finds the ringed nine where shots score', {'w6l4116s2p0': [[39, 14], [44, 18]], 'w6l4116s2p1': [[75.7, 38.3], [86, 42]], 'w6l4116s2p2': [[24, 31], [30, 34]], 'w6l4116s2p3': [[61, 28], [66, 24]], 'w6l4116s2p4': [[74, 43], [68, 40]], 'w6l4116s2p5': [[84, 30], [90, 28]]}, {'w6l4116s2b0': [[17.1, 18.8], [80.4, 41.7]]}, [[14, 16], [86, 42], 'pass'], [86, 42, 4.2], [[64, 8, 30, 44]], []], ['l7-2', 0, 'every moment belongs to one of four phases: the ringed four carries the long transition line from defence into attack', {'w6l72s0p0': [[75.7, 20.0], [86, 16]], 'w6l72s0p1': [[18, 17], [24, 20]], 'w6l72s0p2': [[43, 42], [48, 38]], 'w6l72s0p3': [[70, 29], [64, 26]], 'w6l72s0p4': [[60, 42], [66, 44]], 'w6l72s0p5': [[45, 20], [40, 16]]}, {'w6l72s0b0': [[18.2, 44.1], [81.5, 19.5]]}, [[14, 44], [86, 16], 'run'], [86, 16, 4.2], [], []], ['a-44', 1, 'all forward and punished three times: the counter runs the long empty line back to the ringed nine behind the stranded team', {'w6a44s1p0': [[72, 17], [78, 20]], 'w6a44s1p1': [[75, 42], [80, 38]], 'w6a44s1p2': [[70, 33], [64, 30]], 'w6a44s1p3': [[64, 16], [70, 14]], 'w6a44s1p4': [[66, 43], [72, 46]], 'w6a44s1p5': [[24.3, 40.0], [14, 44]], 'w6a44s1p6': [[18, 23], [22, 28]]}, {'w6a44s1b0': [[81.8, 15.9], [18.5, 40.5]]}, [[86, 16], [14, 44], 'run'], [14, 44, 4.2], [[6, 8, 30, 44]], []], ['l4-175', 2, 'a brave keeper joins the build-up: the long pass back finds the ringed keeper stepping out as the extra man in possession', {'w6l4175s2p0': [[26.4, 21.6], [16, 18]], 'w6l4175s2p1': [[48, 19], [42, 16]], 'w6l4175s2p2': [[38, 42], [44, 40]], 'w6l4175s2p3': [[73, 40], [68, 44]], 'w6l4175s2p4': [[66, 22], [60, 24]], 'w6l4175s2p5': [[72, 25], [76, 30]]}, {'w6l4175s2b0': [[83.0, 39.3], [21.4, 18.2]]}, [[86, 42], [16, 18], 'pass'], [16, 18, 4.2], [], []], ['l6-23', 0, 'dribble first, then shoot, no static ball: the ringed nine drives the long line through every strip before finishing', {'w6l623s0p0': [[76, 43], [70, 40]], 'w6l623s0p1': [[77.6, 21.6], [88, 18]]}, {'w6l623s0b0': [[16.3, 44.2], [83.2, 21.3]]}, [[12, 44], [88, 18], 'run'], [88, 18, 4.2], [[18, 8, 12, 44], [36, 8, 12, 44], [54, 8, 12, 44], [72, 8, 12, 44]], []], ['l6-23', 1, 'two partners and one free lane: the long pass splits the strips and finds the ringed eleven running the free lane alone', {'w6l623s1p0': [[66, 20], [72, 18]], 'w6l623s1p1': [[63, 32], [58, 36]], 'w6l623s1p2': [[42, 18], [36, 20]], 'w6l623s1p3': [[75.7, 40.0], [86, 44]]}, {'w6l623s1b0': [[17.0, 18.9], [80.4, 43.5]]}, [[14, 16], [86, 44], 'pass'], [86, 44, 4.2], [[16, 8, 12, 44], [34, 8, 12, 44], [52, 8, 12, 44], [70, 8, 12, 44]], []]]

FLOOR = {('l3-2', 0)}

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
    frag = {"lane": "visuals-quality44",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality43 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 122/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no arrow-stretching, no shared geometry",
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
        assert quality_weak(old) == 3, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        if (lid, i) in FLOOR:
            assert quality_weak(new) == quality_weak(old) == 3, \
                (lid, i, quality_weak(old), quality_weak(new))
            old_arrow = max(math.dist(x["from"], x["to"])
                            for x in old if x["type"] == "arrow")
            assert math.dist(arrow[0], arrow[1]) > old_arrow, \
                (lid, i, old_arrow, arrow)
        else:
            assert quality_weak(new) < quality_weak(old), \
                (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality44-recompose",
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
    note = (" Quality44 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality44 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality44-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
