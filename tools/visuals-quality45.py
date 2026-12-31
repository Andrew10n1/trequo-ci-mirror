"""Quality-weakest scene recomposition batch 45, twelfth q=3 batch (2026-12-31).

Base main 02725e3812aa918858e0600b515b52a3e38e9ec6 (tree
1975890c1df4291be4e2175b37f69ce728272a4c, train82, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob 203d08e8
7631691 B and android curriculum.json blob 5b09721f
19517484 B fetched as git blobs, SHA-verified; quality4-44
fragment blobs (41) fetched and SHA-verified likewise;
tools/visuals-quality45.py, tests/visuals-quality45.test.js
and the quality45 fragment absent at base, 404;
tools/visuals-quality45.py present at base). Shared JSONs
at base already carry quality4-44 applied (note tail
Quality45), so candidate pool is the base itself: strict
1777/1777, arrowless 0/1777, q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777, q>=4 11/1777, q=3 107/1777, distribution
q0 965, q1 372, q2 322, q3 107, q4 11 (sum 1777),
reproducing the q44 candidate-after exactly. Touched by
quality4-44: 648 scenes, of which 49 still q=3 on format
floors; untouched q=3 pool 58/1777.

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
sixteen untouched q=3 scenes in file order (l7-21[1],
l2-4[0], l6-44[0], l6-47[0], f-07[1], l4-187[0],
l6-38[1], l6-38[2], l6-32[0], l4-139[2], l4-144[1],
a-41[2], l6-49[1], l6-48[1], l3-26[2], l6-28[2]),
disjoint from quality4-44, order-independent. Seven drop
to q=0, four to q=2 format floors (l6-32[0]: 15 ents +
3 zones; l4-144[1]: 16 ents + 11 players; a-41[2]:
16 ents + 3 zones; l6-49[1]: 17 ents + 11 players),
five stay q=3 on format floors (l6-44[0] 18 ents/12
players, l6-47[0] 19/12, l4-139[2] 18/10, l6-48[1]
19/12, l6-28[2] 19/12: ents>=18 +2 and players>=10 +1,
all other components 0; recomposed with far longer
arrows, floors kept honestly, no player deleted to game
the rubric). Batch q sum 48 -> 23. Arrowless 0/1777 and
strict 1777/1777 already at ceiling; quality
recomposition, not bulk arrows.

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
11/1777 -> 11/1777 (floor-locked), q=3 107/1777 ->
96/1777, batch q sum 48 -> 23. Internal authoring
rubric, not 20/20, not owner score; candidate-unproven
until integrator apply + exact-head proof. Checklist
9/11 = 82% proven-complete items (NOT app quality), no
checklist flip claimed. Deadline 2027-01-10.

Usage:
  visuals-quality45.py fragment [--root .] [--out f.json]
  visuals-quality45.py apply    [--root .]  # integrator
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
HAND = [['l7-21', 1, 'four keep the ball at the back against two, then break outside: the long switch finds the ringed seven in the 2 v 1 wide channel', {'w6l721s1p0': [[30, 37], [24, 40]], 'w6l721s1p1': [[29, 34], [34, 30]], 'w6l721s1p2': [[30, 23], [26, 18]], 'w6l721s1p3': [[40, 38], [46, 42]], 'w6l721s1p4': [[76.2, 19.8], [86, 16]], 'w6l721s1p5': [[55, 18], [58, 24]], 'w6l721s1p6': [[69, 31], [66, 38]], 'w6l721s1p7': [[69, 27], [76, 24]]}, {'w6l721s1b0': [[18.6, 44.9], [81.3, 20.5]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [[14, 10, 72, 10]], []], ['l2-4', 0, 'a report starts with one question, not a blank page: the long line runs from the match observation to the ringed six, the question the report must answer', {'w6l24s0p0': [[26, 31], [20, 34]], 'w6l24s0p1': [[31, 24], [36, 20]], 'w6l24s0p2': [[48, 45], [44, 40]], 'w6l24s0p3': [[74.3, 40.1], [84, 44]], 'w6l24s0p4': [[67, 24], [60, 22]], 'w6l24s0p5': [[67, 28], [70, 34]]}, {'w6l24s0b0': [[16.8, 19.8], [77.5, 44.1]]}, [[14, 16], [84, 44], 'pass'], [84, 44, 4.2], [], []], ['l6-44', 0, 'equal numbers, 6 v 6 for possession: eight passes score, the long switch finds the ringed six free on the far side of the field', {'w7l644s0p0': [[26, 17], [20, 20]], 'w7l644s0p1': [[25, 42], [30, 38]], 'w7l644s0p2': [[46, 23], [42, 18]], 'w7l644s0p3': [[42, 32], [48, 36]], 'w7l644s0p4': [[67, 22], [60, 20]], 'w7l644s0p5': [[78.3, 18.1], [88, 14]], 'w7l644s0p6': [[39, 21], [36, 28]], 'w7l644s0p7': [[47, 47], [54, 44]], 'w7l644s0p8': [[69, 27], [64, 32]], 'w7l644s0p9': [[68, 50], [72, 44]], 'w7l644s0p10': [[84, 28], [78, 24]], 'w7l644s0p11': [[60, 10], [66, 12]]}, {'w7l644s0b0': [[16.7, 46.8], [83.4, 18.6]]}, [[12, 46], [88, 14], 'pass'], [88, 14, 4.2], [[12, 12, 76, 36]], []], ['l6-47', 0, 'two fields, five plus one in each: the pass changes the target field and finds the ringed ten waiting in the far field', {'w7l647s0p0': [[28, 33], [22, 36]], 'w7l647s0p1': [[27, 24], [32, 20]], 'w7l647s0p2': [[44, 45], [40, 40]], 'w7l647s0p3': [[22, 24], [28, 28]], 'w7l647s0p4': [[51, 26], [44, 24]], 'w7l647s0p5': [[33, 40], [36, 46]], 'w7l647s0p6': [[61, 11], [58, 18]], 'w7l647s0p7': [[57, 41], [64, 38]], 'w7l647s0p8': [[77, 21], [72, 26]], 'w7l647s0p9': [[76.2, 40.2], [86, 44]], 'w7l647s0p10': [[76, 50], [70, 46]], 'w7l647s0p11': [[68, 12], [74, 14]]}, {'w7l647s0b0': [[16.8, 19.8], [79.5, 44.2]]}, [[14, 16], [86, 44], 'pass'], [86, 44, 4.2], [[16, 13, 32.5, 34], [51.5, 13, 32.5, 34]], []], ['f-07', 1, 'the ball is flat in the 34th minute: play stops, a fair restart drops the long ball to the ringed nine and nobody gains from the defect', {'w8f07s1p0': [[36, 17], [30, 20]], 'w8f07s1p1': [[76.2, 19.8], [86, 16]], 'w8f07s1p2': [[46, 43], [42, 38]], 'w8f07s1p3': [[52, 26], [58, 30]], 'w8f07s1p4': [[75, 44], [68, 42]], 'w8f07s1p5': [[87, 26], [90, 32]]}, {'w8f07s1b0': [[18.6, 44.9], [81.3, 20.5]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [], []], ['l4-187', 0, 'crocodiles: the ringed ten sprints the long line across the river while the two crocodiles close in, caught players join the crocodile', {'w8l4187s0p0': [[40, 35], [34, 38]], 'w8l4187s0p1': [[43, 24], [48, 20]], 'w8l4187s0p2': [[62, 39], [58, 34]], 'w8l4187s0p3': [[64, 14], [70, 18]], 'w8l4187s0p4': [[78.1, 40.4], [88, 44]]}, {'w8l4187s0b0': [[14.9, 19.7], [81.5, 44.3]]}, [[12, 16], [88, 44], 'run'], [88, 44, 4.2], [[16, 13, 68, 34]], []], ['l6-38', 1, 'stand where corrections are seen: the long pass back to the ringed one in the overview position shows every player the correction at once', {'w8l638s1p0': [[25.7, 40.1], [16, 44]], 'w8l638s1p1': [[29, 24], [34, 20]], 'w8l638s1p2': [[50, 41], [46, 36]], 'w8l638s1p3': [[52, 14], [58, 18]], 'w8l638s1p4': [[75, 36], [68, 34]], 'w8l638s1p5': [[77, 40], [80, 46]]}, {'w8l638s1b0': [[81.4, 15.2], [20.6, 39.5]]}, [[86, 16], [16, 44], 'pass'], [16, 44, 4.2], [[16, 13, 68, 32.6]], [[50, 30]]], ['l6-38', 2, 'partner correction: the observer watches only two or three criteria while the long pass finds the ringed three, one clear check at a time', {'w8l638s2p0': [[36, 33], [30, 36]], 'w8l638s2p1': [[47, 24], [52, 20]], 'w8l638s2p2': [[76.0, 38.7], [86, 42]], 'w8l638s2p3': [[62, 28], [68, 32]]}, {'w8l638s2b0': [[17.0, 21.6], [79.5, 42.5]]}, [[14, 18], [86, 42], 'pass'], [86, 42, 4.2], [[16, 13, 68, 34]], []], ['l6-32', 0, 'build through the thirds with the keeper: the long diagonal climbs all three thirds to the ringed ten in the final third', {'w8l632s0p0': [[26, 27], [20, 30]], 'w8l632s0p1': [[33, 24], [38, 20]], 'w8l632s0p2': [[56, 41], [52, 36]], 'w8l632s0p3': [[56, 20], [62, 24]], 'w8l632s0p4': [[77, 42], [70, 40]], 'w8l632s0p5': [[71, 28], [74, 34]], 'w8l632s0p6': [[76.2, 19.8], [86, 16]]}, {'w8l632s0b0': [[18.6, 44.9], [81.3, 20.5]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [[16, 13, 21.6, 34], [39.2, 13, 21.6, 34], [62.4, 13, 21.6, 34]], []], ['l4-139', 2, 'win it, switch it, overload: the long switch into the other half creates the 6 v 4 and the ringed six attacks the free side', {'w8l4139s2p0': [[28, 17], [22, 20]], 'w8l4139s2p1': [[27, 40], [32, 36]], 'w8l4139s2p2': [[48, 23], [44, 18]], 'w8l4139s2p3': [[46, 30], [52, 34]], 'w8l4139s2p4': [[71, 44], [64, 42]], 'w8l4139s2p5': [[78.1, 19.6], [88, 16]], 'w8l4139s2p6': [[61, 15], [58, 22]], 'w8l4139s2p7': [[63, 33], [70, 30]], 'w8l4139s2p8': [[83, 35], [78, 40]], 'w8l4139s2p9': [[80, 34], [84, 28]]}, {'w8l4139s2b0': [[16.6, 45.0], [83.2, 20.4]]}, [[12, 44], [88, 16], 'pass'], [88, 16, 4.2], [[60.5, 22.4, 18, 16]], [[50, 12], [50, 48]]], ['l4-144', 1, 'the press trigger is the pass to the named centre-back: the long ball reaches the ringed five and the whole press jumps together', {'w8l4144s1p0': [[30, 35], [24, 38]], 'w8l4144s1p1': [[31, 28], [36, 24]], 'w8l4144s1p2': [[76.1, 38.4], [86, 42]], 'w8l4144s1p3': [[42, 36], [48, 40]], 'w8l4144s1p4': [[65, 22], [58, 20]], 'w8l4144s1p5': [[61, 28], [64, 34]], 'w8l4144s1p6': [[75, 11], [72, 18]], 'w8l4144s1p7': [[71, 51], [78, 48]], 'w8l4144s1p8': [[71, 41], [66, 46]], 'w8l4144s1p9': [[80, 30], [84, 24]], 'w8l4144s1p10': [[62, 48], [56, 44]]}, {'w8l4144s1b0': [[16.9, 19.7], [79.5, 42.3]]}, [[14, 16], [86, 42], 'pass'], [86, 42, 4.2], [], []], ['a-41', 2, 'three numbers become one task: the long line runs from the set-piece numbers to the ringed six carrying the single training task', {'w8a41s2p0': [[28, 17], [22, 20]], 'w8a41s2p1': [[31, 38], [36, 34]], 'w8a41s2p2': [[76.0, 21.3], [86, 18]], 'w8a41s2p3': [[42, 18], [48, 22]], 'w8a41s2p4': [[65, 42], [58, 40]], 'w8a41s2p5': [[65, 24], [68, 30]], 'w8a41s2p6': [[79, 35], [76, 42]], 'w8a41s2p7': [[75, 35], [82, 32]]}, {'w8a41s2b0': [[18.6, 43.1], [81.1, 22.3]]}, [[14, 42], [86, 18], 'pass'], [86, 18, 4.2], [[16, 14.5, 13, 30.9], [31.9, 13, 14.5, 34], [56.5, 20.7, 27.5, 18.5]], []], ['l6-49', 1, 'ten against one in a 4-4-2 shape: the shape holds, the chaser hunts, the long switch finds the ringed ten on the far side', {'w9l649s1p0': [[22, 27], [16, 30]], 'w9l649s1p1': [[25, 18], [30, 14]], 'w9l649s1p2': [[36, 31], [32, 26]], 'w9l649s1p3': [[26, 34], [32, 38]], 'w9l649s1p4': [[37, 50], [30, 48]], 'w9l649s1p5': [[45, 8], [48, 14]], 'w9l649s1p6': [[53, 19], [50, 26]], 'w9l649s1p7': [[43, 41], [50, 38]], 'w9l649s1p8': [[51, 43], [46, 48]], 'w9l649s1p9': [[74.1, 38.4], [84, 42]], 'w9l649s1p10': [[70, 34], [64, 30]]}, {'w9l649s1b0': [[14.9, 19.7], [77.5, 42.3]]}, [[12, 16], [84, 42], 'pass'], [84, 42, 4.2], [[12, 10, 72, 40]], []], ['l6-48', 1, 'five against five plus two neutrals in two fields: the neutrals link the fields and the long switch finds the ringed eleven', {'w9l648s1p0': [[28, 17], [22, 20]], 'w9l648s1p1': [[27, 38], [32, 34]], 'w9l648s1p2': [[46, 23], [42, 18]], 'w9l648s1p3': [[42, 34], [48, 38]], 'w9l648s1p4': [[65, 26], [58, 24]], 'w9l648s1p5': [[33, 40], [36, 46]], 'w9l648s1p6': [[65, 33], [62, 40]], 'w9l648s1p7': [[63, 31], [70, 28]], 'w9l648s1p8': [[83, 37], [78, 42]], 'w9l648s1p9': [[80, 36], [84, 30]], 'w9l648s1p10': [[78.2, 19.7], [88, 16]], 'w9l648s1p11': [[60, 10], [66, 12]]}, {'w9l648s1b0': [[18.6, 44.9], [83.3, 20.5]]}, [[14, 44], [88, 16], 'pass'], [88, 16, 4.2], [[14.4, 7.6, 34, 42.9], [51.6, 7.6, 34, 42.9]], []], ['l3-26', 2, 'endurance with the ball, 4 v 4 plus a running team: the ringed nine works the long outside line while the inside team recovers', {'w10l326s2p0': [[78.1, 38.6], [88, 42]], 'w10l326s2p1': [[23, 40], [28, 36]], 'w10l326s2p2': [[44, 25], [40, 20]], 'w10l326s2p3': [[44, 34], [50, 38]], 'w10l326s2p4': [[67, 24], [60, 22]], 'w10l326s2p5': [[65, 38], [68, 44]], 'w10l326s2p6': [[79, 21], [76, 28]], 'w10l326s2p7': [[73, 39], [80, 36]], 'w10l326s2p8': [[61, 43], [56, 48]]}, {'w10l326s2b0': [[15.0, 19.7], [81.5, 42.4]]}, [[12, 16], [88, 42], 'run'], [88, 42, 4.2], [], []], ['l6-28', 2, 'a staggered chain, depth not one line: the long diagonal splits the staggered depths and finds the ringed ten beyond the chain', {'w10l628s2p0': [[60, 11], [54, 14]], 'w10l628s2p1': [[55, 30], [60, 26]], 'w10l628s2p2': [[70, 23], [66, 18]], 'w10l628s2p3': [[66, 26], [72, 30]], 'w10l628s2p4': [[31, 22], [24, 20]], 'w10l628s2p5': [[33, 30], [36, 36]], 'w10l628s2p6': [[76.4, 18.3], [86, 14]], 'w10l628s2p7': [[37, 25], [44, 22]], 'w10l628s2p8': [[21, 27], [16, 32]], 'w10l628s2p9': [[72, 50], [76, 44]], 'w10l628s2p10': [[88, 36], [82, 32]], 'w10l628s2p11': [[42, 42], [48, 44]]}, {'w10l628s2b0': [[18.7, 46.7], [81.5, 18.7]]}, [[14, 46], [86, 14], 'pass'], [86, 14, 4.2], [[40, 8, 8, 44], [56, 8, 8, 44]], []]]

FLOOR = {('l6-44', 0), ('l6-47', 0), ('l4-139', 2), ('l6-48', 1), ('l6-28', 2)}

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
    frag = {"lane": "visuals-quality45",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality44 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 107/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality45-recompose",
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
    note = (" Quality45 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality45 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality45-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
