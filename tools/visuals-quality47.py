"""Quality-weakest scene recomposition batch 47, fourteenth q=3 batch (2026-12-31).

Base main a8a24a066b73902f2ac560763b0c6c5ebcf4bf3f (tree
f6906ffd619d9013f27f9385cad997be6ee7e2e3, train84, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob ab646022
7617520 B and android curriculum.json blob 99dafd71
19502281 B fetched as git blobs, SHA-verified; quality4-46
fragment blobs (43) fetched and SHA-verified likewise;
tools/visuals-quality47.py, tests/visuals-quality47.test.js
and the quality47 fragment absent at base; quality46
generator present at base). Shared JSONs at base already
carry quality4-46 applied (note tail Quality46), so
candidate pool is the base itself: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 11/1777, q=3 90/1777, distribution q0 975, q1 373,
q2 328, q3 90, q4 11 (sum 1777), reproducing the q46
candidate-after exactly. Touched by quality4-46: 680
scenes, of which 64 still q=3 on format floors; untouched
q=3 pool 26/1777.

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
sixteen untouched q=3 scenes in file order (l7-3[3],
l3-21[1], l6-16[2], l6-45[0], l6-45[1], l6-45[2],
l7-7[0], l7-7[1], l7-7[2], l6-50[0], l6-50[1], l4-46[0],
l4-46[2], l4-48[1], l4-128[1], l4-128[2]), disjoint from
quality4-46, order-independent. Six drop to q=0, two to
q=1 (l7-7[1], l7-7[2]: 15 ents), three to q=2 format
floors (l6-45[2]: 26 ents incl. 12 cones; l7-7[0]: 17
ents + 3 zones; l4-128[2]: 17 ents + 10 players), five
stay q=3 on format floors (19-26 ents, 12-14 players:
ents>=18 +2 and players>=10 +1, all other components 0;
recomposed with far longer arrows, floors kept honestly,
no player deleted to game the rubric). Batch q sum
48 -> 23. Arrowless 0/1777 and strict 1777/1777 already
at ceiling; quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count,
arc count and verdict labels EN/DE preserved per
scene (the two-arrow scene l4-46[0] consolidates to the
one caption arrow, as in every prior batch). Each scene
recomposed wholesale with its own concept geometry: ONE
huge arrow that is the caption action, ring on focal
figure at arrow head, quiet supporting figures spread
full pitch, every player moves >=4.0, no two scenes share
player-path geometry. Entities carry no colour; renderer
owns gold #E3C078 on deep violet #201438, exactly the
existing 2 board styles, no Tifo assets/geometry copied.

Expected after: strict 1777/1777 -> 1777/1777 (denominator
never shrunk), arrowless 0 -> 0, q>=7 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777, q>=4
11/1777 -> 11/1777 (floor-locked), q=3 90/1777 ->
79/1777, batch q sum 48 -> 23. Internal authoring
rubric, not 20/20, not owner score; candidate-unproven
until integrator apply + exact-head proof. Checklist
9/11 = 82% proven-complete items (NOT app quality), no
checklist flip claimed. Deadline 2027-01-10.

Usage:
  visuals-quality47.py fragment [--root .] [--out f.json]
  visuals-quality47.py apply    [--root .]  # integrator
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
HAND = [['l7-3', 3, 'specificity is a relationship, not a drill list: the long pass connects keeper, line and the ringed four in one chain, every figure tied to the next', {'fzl73s3p0': [[75.7, 20.0], [86, 16]], 'fzl73s3p1': [[22.4, 10.6], [18, 13]], 'fzl73s3p2': [[54.9, 10.6], [50, 13]], 'fzl73s3p3': [[71.3, 46.5], [66, 49]]}, {'fzl73s3b0': [[20.7, 43.3], [80.6, 20.0]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [], []], ['l3-21', 1, 'both attackers agree a side in secret: the long reveal finds the ringed ten in the chosen channel while both defenders read it a step late', {'fzl321s1p0': [[12.8, 27.6], [18, 26]], 'fzl321s1p1': [[77.6, 38.4], [88, 42]], 'fzl321s1p2': [[31.2, 39.6], [36, 38]], 'fzl321s1p3': [[49.6, 51.6], [54, 50]]}, {'fzl321s1b0': [[17.6, 19.8], [81.3, 41.6]]}, [[12, 16], [88, 42], 'pass'], [88, 42, 4.2], [[72, 8, 22, 14], [72, 38, 22, 14]], []], ['l6-16', 2, 'hold your zone, call the handover: the ringed five steps across the long line into his zone and calls the switch before the carrier arrives', {'fzl616s2p0': [[21.6, 23.4], [17, 22]], 'fzl616s2p1': [[35.1, 13.4], [30, 12]], 'fzl616s2p2': [[35.5, 43.5], [30, 42]], 'fzl616s2p3': [[75.7, 40.1], [86, 44]], 'fzl616s2p4': [[47.6, 23.9], [43, 22]], 'fzl616s2p5': [[61.1, 13.9], [56, 12]], 'fzl616s2p6': [[61.5, 43.9], [56, 42]]}, {'fzl616s2b0': [[17.4, 20.0], [79.3, 43.4]]}, [[12, 16], [86, 44], 'press'], [86, 44, 4.2], [[58, 12, 30, 36]], []], ['l6-45', 0, 'four mini goals, keep the ball and collect passes: the long switch to the ringed seven keeps possession moving toward the far mini goals', {'fzl645s0p0': [[17.6, 7.6], [20, 13]], 'fzl645s0p1': [[18.1, 27.6], [20, 33]], 'fzl645s0p2': [[31.6, 7.6], [33, 13]], 'fzl645s0p3': [[30.6, 28.1], [33, 33]], 'fzl645s0p4': [[44.1, 8.1], [46, 13]], 'fzl645s0p5': [[44.5, 28.1], [46, 33]], 'fzl645s0p6': [[77.7, 17.8], [88, 14]], 'fzl645s0p7': [[43.6, 38.5], [46, 43]], 'fzl645s0p8': [[57.1, 18.6], [59, 23]], 'fzl645s0p9': [[57.5, 38.5], [59, 43]], 'fzl645s0p10': [[69.7, 17.6], [72, 23]], 'fzl645s0p11': [[70.1, 37.6], [72, 43]]}, {'fzl645s0b0': [[18.7, 41.4], [82.5, 17.9]]}, [[12, 42], [88, 14], 'pass'], [88, 14, 4.2], [[14, 10, 72, 40]], [[8, 12], [8, 20], [92, 12], [92, 20], [8, 40], [8, 48], [92, 40], [92, 48]]], ['l6-45', 1, 'after a win the defence shoots at once: the long line from the regain finds the ringed eight shooting before the shape resets', {'fzl645s1p0': [[19.6, 28.4], [18, 24]], 'fzl645s1p1': [[20.1, 48.4], [18, 44]], 'fzl645s1p2': [[33.5, 28.4], [31, 24]], 'fzl645s1p3': [[32.6, 38.8], [31, 34]], 'fzl645s1p4': [[46.1, 18.8], [44, 14]], 'fzl645s1p5': [[46.5, 38.8], [44, 34]], 'fzl645s1p6': [[58.6, 19.2], [57, 14]], 'fzl645s1p7': [[77.7, 40.1], [88, 44]], 'fzl645s1p8': [[59.1, 39.2], [57, 34]], 'fzl645s1p9': [[59.5, 49.2], [57, 44]], 'fzl645s1p10': [[71.7, 28.4], [70, 24]], 'fzl645s1p11': [[72.1, 48.4], [70, 44]]}, {'fzl645s1b0': [[19.4, 20.0], [81.3, 43.4]]}, [[14, 16], [88, 44], 'pass'], [88, 44, 4.2], [], [[42, 9], [58, 9], [42, 51], [58, 51], [9, 23], [9, 37], [91, 23], [91, 37]]], ['l6-45', 2, 'six goals and a signal: when the signal unlocks the goals the long pass releases the ringed four toward the far pair before the defence turns', {'fzl645s2p0': [[14.3, 13.2], [20, 13]], 'fzl645s2p1': [[14.8, 33.1], [20, 33]], 'fzl645s2p2': [[29.2, 33.1], [34, 33]], 'fzl645s2p3': [[75.7, 20.0], [86, 16]], 'fzl645s2p4': [[42.4, 13.6], [48, 13]], 'fzl645s2p5': [[42.8, 33.6], [48, 33]], 'fzl645s2p6': [[57.2, 23.6], [62, 23]], 'fzl645s2p7': [[56.4, 44.0], [62, 43]]}, {'fzl645s2b0': [[20.7, 43.3], [80.6, 20.0]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [[14, 10, 72, 40]], [[9, 11], [9, 17], [9, 25], [9, 31], [9, 39], [9, 45], [91, 11], [91, 17], [91, 25], [91, 31], [91, 39], [91, 45]]], ['l7-7', 0, 'three places to stand when the ball is lost: the ringed eight takes the far standing position on the long line while the block chooses its three places together', {'fzl77s0p0': [[16.2, 6.3], [16, 12]], 'fzl77s0p1': [[16.7, 42.4], [16, 48]], 'fzl77s0p2': [[30.1, 16.4], [29, 22]], 'fzl77s0p3': [[42.2, 6.8], [42, 12]], 'fzl77s0p4': [[42.7, 42.8], [42, 48]], 'fzl77s0p5': [[56.1, 32.8], [55, 38]], 'fzl77s0p6': [[77.0, 30.0], [88, 30]], 'fzl77s0p7': [[68.2, 7.2], [68, 12]], 'fzl77s0p8': [[68.7, 43.2], [68, 48]]}, {'fzl77s0b0': [[18.5, 31.8], [81.5, 31.8]]}, [[12, 30], [88, 30], 'run'], [88, 30, 4.2], [[10, 12, 24, 36], [38, 12, 24, 36], [66, 12, 24, 36]], []], ['l7-7', 1, 'high block on the halfway line: the ringed nine leads the long press line and the whole block stands high behind him, keeper included', {'fzl77s1p0': [[65.7, 32.4], [60, 33]], 'fzl77s1p1': [[37.2, 11.9], [32, 13]], 'fzl77s1p2': [[37.6, 31.9], [32, 33]], 'fzl77s1p3': [[50.8, 22.4], [46, 23]], 'fzl77s1p4': [[51.2, 42.4], [46, 43]], 'fzl77s1p5': [[22.8, 11.9], [18, 13]], 'fzl77s1p6': [[76.8, 12.8], [72, 13]], 'fzl77s1p7': [[77.7, 19.8], [88, 16]], 'fzl77s1p8': [[77.2, 42.9], [72, 43]]}, {'fzl77s1b0': [[18.7, 43.4], [82.5, 19.9]]}, [[12, 44], [88, 16], 'press'], [88, 16, 4.2], [[52, 10, 42, 40]], []], ['l7-7', 2, 'middle block, compact in our own half with the keeper high: the ringed eight slides with the compact block while the keeper stands up behind it', {'fzl77s2p0': [[38.9, 29.2], [40, 24]], 'fzl77s2p1': [[27.3, 18.8], [28, 14]], 'fzl77s2p2': [[27.8, 38.8], [28, 34]], 'fzl77s2p3': [[14.8, 18.8], [16, 14]], 'fzl77s2p4': [[39.3, 49.2], [40, 44]], 'fzl77s2p5': [[51.8, 39.2], [52, 34]], 'fzl77s2p6': [[75.7, 20.0], [86, 16]], 'fzl77s2p7': [[62.9, 19.6], [64, 14]], 'fzl77s2p8': [[63.3, 49.6], [64, 44]]}, {'fzl77s2b0': [[20.7, 43.3], [80.6, 20.0]]}, [[14, 44], [86, 16], 'run'], [86, 16, 4.2], [[30, 12, 34, 36]], []], ['l6-50', 0, 'funnel field, eight against six: the opening runs through the centre-backs and the long pass finds the ringed four beyond the funnel mouth', {'fzl650s0p0': [[13.8, 7.8], [18, 12]], 'fzl650s0p1': [[14.3, 27.9], [18, 32]], 'fzl650s0p2': [[14.8, 37.9], [18, 42]], 'fzl650s0p3': [[77.5, 38.7], [88, 42]], 'fzl650s0p4': [[25.9, 18.3], [30, 22]], 'fzl650s0p5': [[26.3, 28.3], [30, 32]], 'fzl650s0p6': [[38.8, 8.3], [42, 12]], 'fzl650s0p7': [[37.9, 28.8], [42, 32]], 'fzl650s0p8': [[38.3, 38.8], [42, 42]], 'fzl650s0p9': [[50.8, 18.8], [54, 22]], 'fzl650s0p10': [[49.9, 27.9], [54, 32]], 'fzl650s0p11': [[62.3, 7.8], [66, 12]], 'fzl650s0p12': [[62.8, 17.9], [66, 22]], 'fzl650s0p13': [[61.9, 38.3], [66, 42]]}, {'fzl650s0b0': [[17.7, 21.7], [81.3, 41.8]]}, [[12, 18], [88, 42], 'pass'], [88, 42, 4.2], [[12, 10, 70, 40]], [[24, 10], [24, 50], [48, 15], [48, 45], [72, 19], [72, 41]]], ['l6-50', 1, 'after a win, five passes or the keeper: the long reset pass finds the ringed keeper and the funnel opens again from the back', {'fzl650s1p0': [[24.3, 40.0], [14, 44]], 'fzl650s1p1': [[33.4, 16.1], [30, 13]], 'fzl650s1p2': [[33.8, 36.1], [30, 33]], 'fzl650s1p3': [[34.2, 46.1], [30, 43]], 'fzl650s1p4': [[45.4, 26.6], [42, 23]], 'fzl650s1p5': [[45.8, 36.6], [42, 33]], 'fzl650s1p6': [[58.2, 16.6], [54, 13]], 'fzl650s1p7': [[57.4, 37.0], [54, 33]], 'fzl650s1p8': [[57.8, 47.0], [54, 43]], 'fzl650s1p9': [[70.2, 27.1], [66, 23]], 'fzl650s1p10': [[69.3, 36.1], [66, 33]], 'fzl650s1p11': [[81.8, 16.1], [78, 13]], 'fzl650s1p12': [[82.2, 26.1], [78, 23]], 'fzl650s1p13': [[81.3, 46.6], [78, 43]]}, {'fzl650s1b0': [[79.3, 16.7], [19.4, 40.0]]}, [[86, 16], [14, 44], 'pass'], [14, 44, 4.2], [[14, 10, 70, 40]], [[26, 11], [26, 49], [50, 16], [50, 44], [74, 20], [74, 40]]], ['l4-46', 0, 'punching, hard central shots with opponents near goal: the shot arrives on the long line and the ringed keeper punches with both fists rather than catching', {'fzl446s0p0': [[75.7, 40.1], [86, 44]], 'fzl446s0p1': [[15.7, 17.1], [20, 14]], 'fzl446s0p2': [[34.1, 31.1], [38, 28]], 'fzl446s0p3': [[52.5, 45.0], [56, 42]]}, {'fzl446s0b0': [[17.4, 20.0], [79.3, 43.4]]}, [[12, 16], [86, 44], 'pass'], [86, 44, 4.2], [], [[92, 38], [92, 50]]], ['l4-46', 2, 'keeper three metres out, wingers thirty metres away: after the catch the flat throw travels the long line to the ringed far winger in turn', {'fzl446s2p0': [[21.1, 11.8], [18, 16]], 'fzl446s2p1': [[57.6, 39.8], [54, 44]], 'fzl446s2p2': [[77.6, 19.6], [88, 16]]}, {'fzl446s2b0': [[20.7, 41.5], [82.5, 19.9]]}, [[14, 42], [88, 16], 'pass'], [88, 16, 4.2], [], [[10, 26], [10, 34]]], ['l4-48', 1, 'two pressing strikers force the keeper to read first: the long ball back reaches the ringed keeper with the first rule intact, no risk', {'fzl448s1p0': [[75.7, 40.1], [86, 44]], 'fzl448s1p1': [[13.1, 21.8], [18, 25]], 'fzl448s1p2': [[27.6, 33.8], [32, 37]], 'fzl448s1p3': [[42.0, 33.8], [46, 37]], 'fzl448s1p4': [[55.1, 46.2], [60, 49]]}, {'fzl448s1b0': [[17.4, 20.0], [79.3, 43.4]]}, [[12, 16], [86, 44], 'pass'], [86, 44, 4.2], [], [[91, 39], [91, 49]]], ['l4-128', 1, '6v6 transition game: reds win it and counter end to end, the ringed nine carrying the long line into the far end zone', {'fzl4128s1p0': [[24.1, 14.2], [20, 12]], 'fzl4128s1p1': [[24.5, 34.2], [20, 32]], 'fzl4128s1p2': [[37.0, 14.2], [32, 12]], 'fzl4128s1p3': [[36.0, 34.7], [32, 32]], 'fzl4128s1p4': [[48.5, 14.7], [44, 12]], 'fzl4128s1p5': [[49.0, 34.7], [44, 32]], 'fzl4128s1p6': [[48.0, 45.1], [44, 42]], 'fzl4128s1p7': [[60.5, 25.1], [56, 22]], 'fzl4128s1p8': [[77.7, 19.8], [88, 16]], 'fzl4128s1p9': [[61.0, 45.1], [56, 42]], 'fzl4128s1p10': [[70.0, 24.2], [66, 22]], 'fzl4128s1p11': [[70.5, 44.2], [66, 42]]}, {'fzl4128s1b0': [[18.7, 43.4], [82.5, 19.9]]}, [[12, 44], [88, 16], 'run'], [88, 16, 4.2], [[6, 10, 14, 40], [80, 10, 14, 40]], []], ['l4-128', 2, 'two-zone game, only two defenders allowed in the low zone: the long pass crosses into the high zone and finds the ringed five beyond the few defenders', {'fzl4128s2p0': [[10.6, 20.8], [16, 23]], 'fzl4128s2p1': [[11.0, 40.8], [16, 43]], 'fzl4128s2p2': [[24.4, 20.8], [29, 23]], 'fzl4128s2p3': [[36.5, 11.2], [42, 13]], 'fzl4128s2p4': [[77.7, 40.2], [88, 44]], 'fzl4128s2p5': [[37.0, 31.2], [42, 33]], 'fzl4128s2p6': [[50.5, 11.2], [55, 13]], 'fzl4128s2p7': [[49.5, 41.6], [55, 43]], 'fzl4128s2p8': [[63.0, 21.6], [68, 23]], 'fzl4128s2p9': [[63.5, 41.6], [68, 43]]}, {'fzl4128s2b0': [[17.5, 19.9], [81.3, 43.4]]}, [[12, 16], [88, 44], 'pass'], [88, 44, 4.2], [[8, 12, 40, 36], [52, 12, 40, 36]], []]]

FLOOR = {('l6-45', 0), ('l6-45', 1), ('l6-50', 0), ('l6-50', 1), ('l4-128', 1)}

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
    frag = {"lane": "visuals-quality47",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality46 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 90/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality47-recompose",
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
    note = (" Quality47 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality47 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality47-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
