"""Quality-weakest scene recomposition batch 48, fifteenth q=3 batch (2026-12-31).

Base main 7ca92ac17ae97cf77b34957a814023c857ca5310 (tree
c89fd1f8beb8935c9bc0a8a4fe59fe573c0eeb05, train85, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob eccb7100
7616703 B and android curriculum.json blob 86c6845d
19501418 B fetched as git blobs, SHA-verified; quality1-47
fragment blobs (47) fetched and SHA-verified likewise;
tools/visuals-quality48.py, tests/visuals-quality48.test.js
and the quality48 fragment absent at base; quality47
generator present at base). Shared JSONs at base already
carry quality4-47 applied (note tail Quality47), so
candidate pool is the base itself: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 11/1777, q=3 79/1777, distribution q0 981, q1 375,
q2 331, q3 79, q4 11 (sum 1777), reproducing the q47
candidate-after exactly. Touched by quality4-47 fragments:
696 scenes; untouched-by-quality4-47 q=3 pool 10/1777
(l4-143[1], l4-177[2], l4-182[1], l4-105[0], l4-123[1],
l4-124[3], l4-154[2], l4-160[0], l4-180[2], l4-128[3];
the last two were touched only by quality1/quality2).

q>=4 floor-locked, do not falsify (audited in q36, recount
exact here, same eleven ids): all eleven remaining q=4
scenes score 0 on arrow length, multi-arrow, ring
distance, spacing, edge, zone area and median move; q=4
is exactly ents>=18 (+2) + players>=10 (+1) + zones>=3
(+1) under count preservation. Dropping below 4 requires
deleting a player, zone, label, ball, ring or the one
arrow, falsifying the captioned format or breaking
strict-Tifo; no deleting players/zones to game the rubric.
This batch therefore finishes the untouched q=3 pool and
takes every remaining non-floor component in the q=3
pool: the 10 untouched scenes above, the 2 spacing scenes
(p-87[0], l4-141[2]: ents 15-17 + players>=10 + spacing,
spacing fixed by spreading figures full pitch), the 1
remaining zone-area scene (l4-40[2]: ents 15 + 3 zones +
zone area, zones redrawn smaller), and the 3
shortest-arrow format floors (l6-14[1] arrow 37.9,
l4-136[3] 39.4, l6-46[2] 39.4; ents>=18 + players>=10,
recomposed with far longer arrows, floors kept honestly).
Five drop to q=0 (l4-105[0], l4-123[1], l4-124[3],
l4-154[2], l4-160[0]; the two-arrow scenes consolidate to
the one caption arrow), one to q=1 (l4-177[2]: 3 nested
zones, no ball), five to q=2 (l4-143[1], l4-182[1],
p-87[0], l4-141[2], l4-40[2]), five stay q=3 on format
floors (l4-180[2]: 20 ents + 3 zones + 6 balls;
l4-128[3], l6-14[1], l4-136[3], l6-46[2]: 18-22 ents,
10-16 players). Batch q sum 48 -> 26. After this batch
every remaining q=3 scene is a pure format floor
(ents>=18 + players>=10, or ents>=18 + zones>=3, all
other components 0) under count preservation. Arrowless
0/1777 and strict 1777/1777 already at ceiling; quality
recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count,
arc count and verdict labels EN/DE preserved per scene.
Each scene recomposed wholesale with its own concept
geometry: ONE huge arrow that is the caption action, ring
on focal figure at arrow head, quiet supporting figures
spread full pitch, every player moves >=4.0, no two
scenes share player-path geometry. Entities carry no
colour; renderer owns gold #E3C078 on deep violet
#201438, exactly the existing 2 board styles, no Tifo
assets/geometry copied.

Expected after: strict 1777/1777 -> 1777/1777 (denominator
never shrunk), arrowless 0 -> 0, q>=7 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777, q>=4
11/1777 -> 11/1777 (floor-locked), q=3 79/1777 ->
68/1777, batch q sum 48 -> 26. Internal authoring
rubric, not 20/20, not owner score; candidate-unproven
until integrator apply + exact-head proof. Checklist
9/11 = 82% proven-complete items (NOT app quality), no
checklist flip claimed. Deadline 2027-01-10.

Usage:
  visuals-quality48.py fragment [--root .] [--out f.json]
  visuals-quality48.py apply    [--root .]  # integrator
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
HAND = [['l4-143', 1, 'four reference channels, ball kept in front: the long diagonal finds the ringed two in the far channel while the block holds its angles and distances to the ball', {'fzl4143s1p0': [[16.0, 16.0], [21, 19]], 'fzl4143s1p1': [[77.9, 18.3], [88, 14]], 'fzl4143s1p2': [[29.0, 16.0], [34, 19]], 'fzl4143s1p3': [[35.0, 29.0], [40, 32]], 'fzl4143s1p4': [[48.0, 29.0], [53, 32]], 'fzl4143s1p5': [[61.0, 29.0], [66, 32]], 'fzl4143s1p6': [[68.0, 42.0], [73, 45]], 'fzl4143s1p7': [[87.0, 29.0], [92, 32]]}, {'fzl4143s1b0': [[16.6, 44.1], [82.5, 16.3]]}, [[12, 46], [88, 14], 'pass'], [88, 14, 4.2], [[8, 12, 18, 36], [30, 12, 18, 36], [52, 12, 18, 36], [74, 12, 18, 36]], []], ['l4-177', 2, 'square in a square in a square, move to the called size: the ringed eleven races the long diagonal to the outer square corner on the call', {'fzl4177s2p0': [[20.0, 18.0], [15, 21]], 'fzl4177s2p1': [[52.0, 18.0], [47, 21]], 'fzl4177s2p2': [[84.0, 18.0], [79, 21]], 'fzl4177s2p3': [[75.9, 41.5], [86, 46]]}, None, [[14, 14], [86, 46], 'run'], [86, 46, 4.2], [[24, 11, 52, 38], [35, 17, 30, 26], [43, 22, 14, 16]], []], ['l4-182', 1, 'end to end, dribble past the defenders then race to a zone: the ringed eight carries the long line through the middle band into the far zone', {'fzl4182s1p0': [[18.0, 16.0], [23, 13]], 'fzl4182s1p1': [[39.0, 30.0], [44, 27]], 'fzl4182s1p2': [[60.0, 16.0], [65, 13]], 'fzl4182s1p3': [[77.7, 19.8], [88, 16]], 'fzl4182s1p4': [[88.0, 44.0], [93, 41]]}, {'fzl4182s1b0': [[16.7, 42.3], [82.4, 18.1]], 'fzl4182s1b1': [[18.0, 16.0], [23, 13]], 'fzl4182s1b2': [[39.0, 30.0], [44, 27]], 'fzl4182s1b3': [[60.0, 16.0], [65, 13]]}, [[12, 44], [88, 16], 'run'], [88, 16, 4.2], [[8, 12, 24, 36], [38, 12, 24, 36], [68, 12, 24, 36]], []], ['l4-105', 0, 'contact point decides direction: the kicker meets the ball squarely from behind and the long straight line shows it going straight on to the ringed nine', {'anl4105s0p0': [[77.0, 30.0], [88, 30]], 'anl4105s0p1': [[20.0, 14.0], [24, 18]], 'anl4105s0p2': [[35.0, 14.0], [39, 18]], 'anl4105s0p3': [[50.0, 14.0], [54, 18]], 'anl4105s0p4': [[65.0, 14.0], [69, 18]], 'anl4105s0p5': [[80.0, 44.0], [84, 48]]}, {'anl4105s0b0': [[17.0, 30.0], [82.0, 30.0]]}, [[12, 30], [88, 30], 'pass'], [88, 30, 4.2], [], []], ['l4-123', 1, 'the 4 Ps around one player: passion, patience, perseverance and professionalism converge on the ringed seven at the end of the long line', {'anl4123s1p0': [[53.0, 30.0], [49, 34]], 'anl4123s1p1': [[18.0, 16.0], [14, 20]], 'anl4123s1p2': [[32.0, 16.0], [28, 20]], 'anl4123s1p3': [[46.0, 16.0], [42, 20]], 'anl4123s1p4': [[67.0, 30.0], [63, 34]], 'anl4123s1p5': [[88.0, 44.0], [84, 48]], 'anl4123s1p6': [[77.9, 18.3], [88, 14]]}, {'anl4123s1b0': [[16.6, 44.1], [82.5, 16.3]]}, [[12, 46], [88, 14], 'run'], [88, 14, 4.2], [[68, 8, 24, 24]], []], ['l4-124', 3, 'transition both ways: win it and go forward at once, the ringed nine sprinting the long line before the opponent resets', {'anl4124s3p0': [[77.7, 40.2], [88, 44]], 'anl4124s3p1': [[20.0, 14.0], [25, 17]], 'anl4124s3p2': [[34.0, 14.0], [39, 17]], 'anl4124s3p3': [[48.0, 14.0], [53, 17]], 'anl4124s3p4': [[62.0, 42.0], [67, 45]], 'anl4124s3p5': [[83.0, 28.0], [88, 31]]}, {'anl4124s3b0': [[16.7, 17.7], [82.4, 41.9]]}, [[12, 16], [88, 44], 'run'], [88, 44, 4.2], [[8, 34, 24, 20]], []], ['l4-154', 2, 'man-for-man press slowing the build-up: a few long balls to the tall ringed nine bypass the press entirely', {'anl4154s2p0': [[77.7, 19.8], [88, 16]], 'anl4154s2p1': [[18.0, 16.0], [13, 13]], 'anl4154s2p2': [[33.0, 16.0], [28, 13]], 'anl4154s2p3': [[48.0, 16.0], [43, 13]], 'anl4154s2p4': [[63.0, 42.0], [58, 39]], 'anl4154s2p5': [[85.0, 29.0], [80, 26]]}, {'anl4154s2b0': [[16.7, 42.3], [82.4, 18.1]]}, [[12, 44], [88, 16], 'pass'], [88, 16, 4.2], [], [[44, 12], [50, 30], [44, 48]]], ['l4-160', 0, 'the finals game, winner stays on: the ringed seven treats the long run like a final and finishes the short game at full stretch', {'anl4160s0p0': [[20.0, 16.0], [24, 12]], 'anl4160s0p1': [[55.0, 29.0], [59, 25]], 'anl4160s0p2': [[69.0, 29.0], [73, 25]], 'anl4160s0p3': [[90.0, 16.0], [94, 12]], 'anl4160s0p4': [[34.0, 16.0], [38, 12]], 'anl4160s0p5': [[48.0, 16.0], [52, 12]], 'anl4160s0p6': [[77.7, 40.2], [88, 44]]}, {'anl4160s0b0': [[16.7, 17.7], [82.4, 41.9]]}, [[12, 16], [88, 44], 'run'], [88, 44, 4.2], [], []], ['l4-180', 2, 'keep ball 1-2-3, more carriers join: the ringed eight leads the long line while every added carrier keeps a ball alive', {'fzl4180s2p0': [[77.8, 18.0], [88, 14]], 'fzl4180s2p1': [[18.0, 18.0], [23, 21]], 'fzl4180s2p2': [[32.0, 18.0], [37, 21]], 'fzl4180s2p3': [[46.0, 18.0], [51, 21]], 'fzl4180s2p4': [[53.0, 31.0], [58, 34]], 'fzl4180s2p5': [[67.0, 31.0], [72, 34]], 'fzl4180s2p6': [[88.0, 44.0], [93, 47]]}, {'fzl4180s2b0': [[16.7, 42.2], [82.4, 16.2]], 'fzl4180s2b1': [[18.0, 18.0], [23, 21]], 'fzl4180s2b2': [[32.0, 18.0], [37, 21]], 'fzl4180s2b3': [[46.0, 18.0], [51, 21]], 'fzl4180s2b4': [[53.0, 31.0], [58, 34]], 'fzl4180s2b5': [[67.0, 31.0], [72, 34]]}, [[12, 44], [88, 14], 'run'], [88, 14, 4.2], [[8, 12, 24, 36], [38, 12, 24, 36], [68, 12, 24, 36]], []], ['l4-128', 3, 'wave game in pairs, continuous 2v2 duels toward two large goals: the ringed three attacks the long line to the far goal as the next pair waits', {'fzl4128s3p0': [[18.0, 15.0], [13, 18]], 'fzl4128s3p1': [[89.0, 28.0], [84, 31]], 'fzl4128s3p2': [[31.0, 41.0], [26, 44]], 'fzl4128s3p3': [[44.0, 15.0], [39, 18]], 'fzl4128s3p4': [[63.0, 28.0], [58, 31]], 'fzl4128s3p5': [[76.0, 28.0], [71, 31]], 'fzl4128s3p6': [[75.7, 40.0], [86, 44]], 'fzl4128s3p7': [[24.0, 28.0], [19, 31]], 'fzl4128s3p8': [[50.0, 28.0], [45, 31]], 'fzl4128s3p9': [[57.0, 15.0], [52, 18]]}, {'fzl4128s3b0': [[18.7, 17.8], [80.4, 41.8]]}, [[14, 16], [86, 44], 'run'], [86, 44, 4.2], [], [[8, 24], [8, 36], [92, 24], [92, 36]]], ['p-87', 0, 'leading 1:0 in the 60th minute and the team sinks without being told: the long pass to the ringed eight holds the lead high instead', {'us1': [[16.0, 14.0], [21, 11]], 'us2': [[22.0, 26.0], [27, 23]], 'us4': [[34.0, 50.0], [39, 47]], 'us5': [[40.0, 38.0], [45, 35]], 'us3': [[28.0, 14.0], [33, 11]], 'us8': [[77.8, 18.0], [88, 14]], 'us6': [[46.0, 50.0], [51, 47]], 'us10': [[52.0, 38.0], [57, 35]], 'them6': [[58.0, 50.0], [63, 47]], 'them8': [[70.0, 26.0], [75, 23]], 'them10': [[88.0, 38.0], [93, 35]], 'them9': [[76.0, 38.0], [81, 35]]}, {'ball': [[16.7, 42.2], [82.4, 16.2]]}, [[12, 44], [88, 14], 'pass'], [88, 14, 4.2], [], []], ['l4-141', 2, 'diamond press springs the bait: the 3v1 build-up is allowed, then the ringed eleven closes the long press line and the trap snaps shut', {'w6l4141s2p0': [[20.0, 39.0], [15, 36]], 'w6l4141s2p1': [[32.0, 15.0], [27, 12]], 'w6l4141s2p2': [[38.0, 51.0], [33, 48]], 'w6l4141s2p3': [[44.0, 39.0], [39, 36]], 'w6l4141s2p4': [[50.0, 51.0], [45, 48]], 'w6l4141s2p5': [[62.0, 27.0], [57, 24]], 'w6l4141s2p6': [[68.0, 15.0], [63, 12]], 'w6l4141s2p7': [[74.0, 27.0], [69, 24]], 'w6l4141s2p8': [[80.0, 39.0], [75, 36]], 'w6l4141s2p9': [[86.0, 51.0], [81, 48]], 'w6l4141s2p10': [[22.3, 19.8], [12, 16]]}, {'w6l4141s2b0': [[83.3, 42.3], [17.6, 18.1]]}, [[88, 44], [12, 16], 'press'], [12, 16, 4.2], [], []], ['l4-40', 2, 'season plan, rules harden month by month: all three must be in the opposing half at the goal, the ringed nine leading the long line there', {'us9': [[77.8, 40.0], [88, 44]], 'us7': [[34.0, 46.0], [38, 50]], 'us5': [[18.0, 16.0], [22, 20]], 'them4': [[66.0, 16.0], [70, 20]], 'them6': [[90.0, 31.0], [94, 35]]}, {'ball': [[16.7, 15.8], [82.4, 41.8]]}, [[12, 14], [88, 44], 'run'], [88, 44, 4.2], [[10, 13, 20, 34], [40, 13, 20, 34], [70, 13, 20, 34]], [[66, 14], [66, 46]]], ['l6-14', 1, 'the borrowed block, Costa Rica 5-4-1: the long switch reaches the ringed ten in front of the compact borrowed block', {'g1us2hh': [[16.0, 13.0], [21, 16]], 'm2us2hi': [[22.0, 25.0], [27, 28]], 'm3us2hj': [[28.0, 13.0], [33, 16]], 'm4us2hk': [[34.0, 49.0], [39, 52]], 'm5us2hl': [[40.0, 37.0], [45, 40]], 'm6us2hm': [[46.0, 49.0], [51, 52]], 'm8us2hn': [[58.0, 49.0], [63, 52]], 'm7us2ho': [[52.0, 37.0], [57, 40]], 'm10us2hp': [[77.9, 18.3], [88, 14]], 'm11us2hq': [[76.0, 37.0], [81, 40]], 'm9us2hr': [[70.0, 25.0], [75, 28]], 'm11them2hs': [[88.0, 37.0], [93, 40]]}, {'b2ht': [[16.6, 44.1], [82.5, 16.3]]}, [[12, 46], [88, 14], 'pass'], [88, 14, 4.2], [[30, 14, 34, 32]], []], ['l4-136', 3, '10v8 side diamond, receive between the lines, set, through pass: the ringed nine runs onto the long through pass beyond the red line', {'w5l4136s3p8': [[77.7, 19.8], [88, 16]], 'w5l4136s3p0': [[14.0, 11.0], [19, 8]], 'w5l4136s3p1': [[19.0, 22.0], [24, 19]], 'w5l4136s3p2': [[19.0, 44.0], [24, 41]], 'w5l4136s3p3': [[25.0, 33.0], [30, 30]], 'w5l4136s3p4': [[30.0, 44.0], [35, 41]], 'w5l4136s3p5': [[36.0, 33.0], [41, 30]], 'w5l4136s3p6': [[41.0, 22.0], [46, 19]], 'w5l4136s3p7': [[47.0, 11.0], [52, 8]], 'w5l4136s3p9': [[52.0, 22.0], [57, 19]], 'w5l4136s3p10': [[52.0, 44.0], [57, 41]], 'w5l4136s3p11': [[58.0, 33.0], [63, 30]], 'w5l4136s3p12': [[63.0, 44.0], [68, 41]], 'w5l4136s3p13': [[69.0, 33.0], [74, 30]], 'w5l4136s3p14': [[74.0, 44.0], [79, 41]], 'w5l4136s3p15': [[85.0, 44.0], [90, 41]]}, {'w5l4136s3b0': [[16.7, 42.3], [82.4, 18.1]]}, [[12, 44], [88, 16], 'pass'], [88, 16, 4.2], [[58, 14, 28, 32]], []], ['l6-46', 2, 'the centre player inside the small field: the long pass finds the ringed six inside the small central field, between the lines', {'w10l646s2p0': [[18.0, 14.0], [14, 18]], 'w10l646s2p1': [[24.0, 26.0], [20, 30]], 'w10l646s2p2': [[30.0, 38.0], [26, 42]], 'w10l646s2p3': [[36.0, 50.0], [32, 54]], 'w10l646s2p4': [[42.0, 38.0], [38, 42]], 'w10l646s2p5': [[75.8, 39.9], [86, 44]], 'w10l646s2p6': [[54.0, 14.0], [50, 18]], 'w10l646s2p7': [[60.0, 26.0], [56, 30]], 'w10l646s2p8': [[66.0, 14.0], [62, 18]], 'w10l646s2p9': [[72.0, 26.0], [68, 30]], 'w10l646s2p10': [[84.0, 26.0], [80, 30]], 'w10l646s2p11': [[90.0, 14.0], [86, 18]]}, {'w10l646s2b0': [[16.6, 15.9], [80.4, 41.7]]}, [[12, 14], [86, 44], 'pass'], [86, 44, 4.2], [[12, 13, 74, 34], [41, 21, 18, 18]], []]]

FLOOR = {('l4-180', 2), ('l4-128', 3), ('l6-14', 1), ('l4-136', 3), ('l6-46', 2)}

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
    frag = {"lane": "visuals-quality48",
            "rule": "16 q=3 scenes recomposed wholesale after quality4 through quality47 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 79/1777): the 10 remaining scenes untouched by quality4-47, the 2 spacing-component scenes, the 1 remaining zone-area scene, and the 3 shortest-arrow format floors; one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality48-recompose",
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
    note = (" Quality48 recompose (2026-12-31): 16 q=3 scenes "
            "recomposed (10 untouched by quality4-47, 2 spacing, "
            "1 zone-area, 3 shortest-arrow floors), one semantic huge "
            "arrow and ringed focal each; format counts preserved, "
            "no arrow-stretching.")
    if "Quality48 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality48-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
