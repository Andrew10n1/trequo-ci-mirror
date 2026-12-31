"""Quality-weakest scene recomposition batch 46, thirteenth q=3 batch (2026-12-31).

Base main d276dc8cb364aa740716b89fe05d6396b56b59da (tree
cf4c6fe30f23e36ffbf34646f78063aa530ebce4, train83, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob dab6f230
7625696 B and android curriculum.json blob d659a1cc
19511155 B fetched as git blobs, SHA-verified; quality4-45
fragment blobs (42) fetched and SHA-verified likewise;
tools/visuals-quality46.py, tests/visuals-quality46.test.js
and the quality46 fragment absent at base; quality45
generator present at base). Shared JSONs at base already
carry quality4-45 applied (note tail Quality45), so
candidate pool is the base itself: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 11/1777, q=3 96/1777, distribution q0 972, q1 372,
q2 326, q3 96, q4 11 (sum 1777), reproducing the q45
candidate-after exactly. Touched by quality4-45: 664
scenes, of which 54 still q=3 on format floors; untouched
q=3 pool 42/1777.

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
sixteen untouched q=3 scenes in file order (l6-30[2],
l6-35[2], l6-36[1], l6-36[2], l6-37[2], l6-40[1],
l6-41[2], l6-46[0], l4-129[1], l4-129[2], l4-130[1],
l4-135[0], l4-179[0], a-40[0], l3-11[0], l4-10[0]),
disjoint from quality4-45, order-independent. Three drop
to q=0, one to q=1 (l4-179[0]: 15 ents), two to q=2
format floors (l6-46[0] and a-40[0]: 16 ents + 3 zones),
ten stay q=3 on format floors (19-24 ents, 12-18 players:
ents>=18 +2 and players>=10 +1, all other components 0;
recomposed with far longer arrows, floors kept honestly,
no player deleted to game the rubric). Batch q sum
48 -> 35. Arrowless 0/1777 and strict 1777/1777 already
at ceiling; quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count,
arc count and verdict labels EN/DE preserved per
scene (the two-arrow scene l6-35[2] consolidates to the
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
11/1777 -> 11/1777 (floor-locked), q=3 96/1777 ->
90/1777, batch q sum 48 -> 35. Internal authoring
rubric, not 20/20, not owner score; candidate-unproven
until integrator apply + exact-head proof. Checklist
9/11 = 82% proven-complete items (NOT app quality), no
checklist flip claimed. Deadline 2027-01-10.

Usage:
  visuals-quality46.py fragment [--root .] [--out f.json]
  visuals-quality46.py apply    [--root .]  # integrator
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
HAND = [['l6-30', 2, 'patience first, then the dribble at the gap: the ringed ten waits for the two strips to part and drives the long diagonal through the gap', {'w10l630s2p0': [[50.3, 39.6], [55, 41.5]], 'w10l630s2p1': [[62.7, 29.4], [68, 31.5]], 'w10l630s2p2': [[62.2, 19.2], [68, 21.5]], 'w10l630s2p3': [[63.3, 9.6], [68, 11.5]], 'w10l630s2p4': [[10.7, 9.4], [16, 11.5]], 'w10l630s2p5': [[10.2, 19.2], [16, 21.5]], 'w10l630s2p6': [[76.2, 40.3], [86, 44]], 'w10l630s2p7': [[10.7, 29.4], [16, 31.5]], 'w10l630s2p8': [[10.2, 39.2], [16, 41.5]], 'w10l630s2p9': [[24.3, 9.6], [29, 11.5]], 'w10l630s2p10': [[23.7, 19.4], [29, 21.5]], 'w10l630s2p11': [[23.2, 29.2], [29, 31.5]]}, {'w10l630s2b0': [[17.6, 18.1], [80.4, 41.9]]}, [[12, 16], [86, 44], 'run'], [86, 44, 4.2], [[48, 10, 8, 40], [64, 10, 8, 40]], []], ['l6-35', 2, 'a second chance under pressure: the rebound drops to the ringed ten on the long line while the closing defender arrives a step late', {'w10l635s2p0': [[23.3, 9.4], [18, 11.5]], 'w10l635s2p1': [[75.8, 9.2], [70, 11.5]], 'w10l635s2p2': [[22.7, 19.6], [18, 21.5]], 'w10l635s2p3': [[76.2, 40.2], [86, 44]], 'w10l635s2p4': [[75.8, 19.2], [70, 21.5]]}, {'w10l635s2b0': [[19.6, 18.2], [80.4, 41.8]]}, [[14, 16], [86, 44], 'pass'], [86, 44, 4.2], [[14, 10, 72, 40], [52, 50, 12, 5]], []], ['l6-36', 1, 'wide midfielder or one-two with the six: the long pass chooses the outside and finds the ringed eleven free in the wide channel', {'w10l636s1p0': [[53.2, 13.8], [59, 11.5]], 'w10l636s1p1': [[54.3, 23.4], [59, 21.5]], 'w10l636s1p2': [[53.7, 33.6], [59, 31.5]], 'w10l636s1p3': [[53.2, 43.8], [59, 41.5]], 'w10l636s1p4': [[67.3, 33.4], [72, 31.5]], 'w10l636s1p5': [[66.7, 43.6], [72, 41.5]], 'w10l636s1p6': [[14.2, 13.8], [20, 11.5]], 'w10l636s1p7': [[15.3, 43.4], [20, 41.5]], 'w10l636s1p8': [[14.7, 23.6], [20, 21.5]], 'w10l636s1p9': [[27.2, 13.8], [33, 11.5]], 'w10l636s1p10': [[78.3, 17.9], [88, 14]], 'w10l636s1p11': [[14.7, 33.6], [20, 31.5]]}, {'w10l636s1b0': [[19.6, 41.7], [82.4, 16.3]]}, [[14, 44], [88, 14], 'pass'], [88, 14, 4.2], [[12, 8, 76, 16]], [[20, 24], [76, 24]]], ['l6-36', 2, 'defence, steer stop and double: the ringed four leads the long press line outward, stops the carrier and the double-up arrives behind', {'w10l636s2p0': [[59.7, 24.9], [55, 23.0]], 'w10l636s2p1': [[73.3, 15.1], [68, 13.0]], 'w10l636s2p2': [[60.8, 35.3], [55, 33.0]], 'w10l636s2p3': [[76.2, 40.2], [86, 44]], 'w10l636s2p4': [[73.3, 25.1], [68, 23.0]], 'w10l636s2p5': [[60.8, 45.3], [55, 43.0]], 'w10l636s2p6': [[20.7, 14.9], [16, 13.0]], 'w10l636s2p7': [[21.3, 25.1], [16, 23.0]], 'w10l636s2p8': [[21.8, 35.3], [16, 33.0]], 'w10l636s2p9': [[20.7, 44.9], [16, 43.0]], 'w10l636s2p10': [[34.3, 15.1], [29, 13.0]], 'w10l636s2p11': [[34.8, 25.3], [29, 23.0]]}, {'w10l636s2b0': [[19.6, 18.2], [80.4, 41.8]]}, [[14, 16], [86, 44], 'press'], [86, 44, 4.2], [[12, 36, 76, 16]], [[20, 38], [80, 38]]], ['l6-37', 2, 'shift through together: the whole line slides on the long diagonal and the ringed eleven arrives with the line, not ahead of it', {'w10l637s2p0': [[41.9, 37.7], [44, 43.0]], 'w10l637s2p1': [[54.7, 7.2], [57, 13.0]], 'w10l637s2p2': [[55.1, 18.3], [57, 23.0]], 'w10l637s2p3': [[54.9, 27.7], [57, 33.0]], 'w10l637s2p4': [[54.7, 37.2], [57, 43.0]], 'w10l637s2p5': [[68.1, 28.3], [70, 33.0]], 'w10l637s2p6': [[67.9, 37.7], [70, 43.0]], 'w10l637s2p7': [[15.7, 7.2], [18, 13.0]], 'w10l637s2p8': [[16.1, 18.3], [18, 23.0]], 'w10l637s2p9': [[15.9, 27.7], [18, 33.0]], 'w10l637s2p10': [[78.1, 19.6], [88, 16]], 'w10l637s2p11': [[16.1, 38.3], [18, 43.0]], 'w10l637s2p12': [[28.9, 7.7], [31, 13.0]], 'w10l637s2p13': [[28.7, 17.2], [31, 23.0]]}, {'w10l637s2b0': [[17.6, 41.9], [82.4, 18.1]]}, [[12, 44], [88, 16], 'run'], [88, 16, 4.2], [[40, 10, 24, 40]], []], ['l6-40', 1, 'the chain shifts horizontally: the long slide across the pitch ends with the ringed four closing the far side of the chain', {'w10l640s1p0': [[43.3, 27.2], [41, 33.0]], 'w10l640s1p1': [[29.9, 18.3], [28, 23.0]], 'w10l640s1p2': [[30.1, 7.7], [28, 13.0]], 'w10l640s1p3': [[43.3, 37.2], [41, 43.0]], 'w10l640s1p4': [[81.9, 8.3], [80, 13.0]], 'w10l640s1p5': [[82.1, 17.7], [80, 23.0]], 'w10l640s1p6': [[82.3, 27.2], [80, 33.0]], 'w10l640s1p7': [[23.8, 40.2], [14, 44]], 'w10l640s1p8': [[82.1, 37.7], [80, 43.0]], 'w10l640s1p9': [[69.3, 7.2], [67, 13.0]], 'w10l640s1p10': [[68.9, 18.3], [67, 23.0]], 'w10l640s1p11': [[69.1, 27.7], [67, 33.0]]}, {'w10l640s1b0': [[80.4, 18.2], [19.6, 41.8]]}, [[86, 16], [14, 44], 'press'], [14, 44, 4.2], [[14, 10, 34, 40], [52, 10, 34, 40]], []], ['l6-41', 2, 'two 4:2 fields, the defending pair starts on a signal: the ringed eleven hunts on the long line the moment the signal starts the pair', {'w10l641s2p0': [[14.1, 19.2], [16, 14.5]], 'w10l641s2p1': [[26.9, 49.8], [29, 44.5]], 'w10l641s2p2': [[26.7, 40.3], [29, 34.5]], 'w10l641s2p3': [[27.1, 29.2], [29, 24.5]], 'w10l641s2p4': [[52.9, 49.8], [55, 44.5]], 'w10l641s2p5': [[65.7, 40.3], [68, 34.5]], 'w10l641s2p6': [[27.1, 19.2], [29, 14.5]], 'w10l641s2p7': [[13.9, 49.8], [16, 44.5]], 'w10l641s2p8': [[13.7, 40.3], [16, 34.5]], 'w10l641s2p9': [[14.1, 29.2], [16, 24.5]], 'w10l641s2p10': [[76.2, 19.8], [86, 16]], 'w10l641s2p11': [[65.7, 50.3], [68, 44.5]]}, {'w10l641s2b0': [[19.6, 41.8], [80.4, 18.2]]}, [[14, 44], [86, 16], 'press'], [86, 16, 4.2], [[14, 10, 34, 40], [52, 10, 34, 40]], []], ['l6-46', 0, 'goal zones and a pass zone: passing before scoring, the long pass through the middle zone finds the ringed four in the far goal zone', {'w10l646s0p0': [[20.1, 19.8], [18, 14.5]], 'w10l646s0p1': [[20.3, 50.3], [18, 44.5]], 'w10l646s0p2': [[19.9, 39.2], [18, 34.5]], 'w10l646s0p3': [[78.1, 38.6], [88, 42]], 'w10l646s0p4': [[20.3, 30.3], [18, 24.5]], 'w10l646s0p5': [[58.9, 49.2], [57, 44.5]], 'w10l646s0p6': [[72.1, 19.8], [70, 14.5]], 'w10l646s0p7': [[72.3, 30.3], [70, 24.5]]}, {'w10l646s0b0': [[17.7, 17.9], [82.3, 40.1]]}, [[12, 16], [88, 42], 'pass'], [88, 42, 4.2], [[14, 12, 16, 36], [36, 12, 28, 36], [70, 12, 16, 36]], []], ['l4-129', 1, '7v7 plus joker: to score a blue player must receive inside the end zone, and the long pass finds the ringed eight receiving inside it', {'w10l4129s1p0': [[14.2, 12.2], [20, 14.5]], 'w10l4129s1p1': [[15.3, 22.6], [20, 24.5]], 'w10l4129s1p2': [[14.7, 32.4], [20, 34.5]], 'w10l4129s1p3': [[14.2, 42.2], [20, 44.5]], 'w10l4129s1p4': [[28.3, 12.6], [33, 14.5]], 'w10l4129s1p5': [[27.7, 22.4], [33, 24.5]], 'w10l4129s1p6': [[27.2, 32.2], [33, 34.5]], 'w10l4129s1p7': [[78.1, 21.4], [88, 18]], 'w10l4129s1p8': [[40.7, 42.4], [46, 44.5]], 'w10l4129s1p9': [[53.2, 12.2], [59, 14.5]], 'w10l4129s1p10': [[54.3, 22.6], [59, 24.5]], 'w10l4129s1p11': [[53.7, 32.4], [59, 34.5]], 'w10l4129s1p12': [[53.2, 42.2], [59, 44.5]], 'w10l4129s1p13': [[67.3, 32.6], [72, 34.5]], 'w10l4129s1p14': [[66.7, 42.4], [72, 44.5]]}, {'w10l4129s1b0': [[17.7, 42.1], [82.3, 19.9]]}, [[12, 44], [88, 18], 'pass'], [88, 18, 4.2], [[84, 10, 10, 40]], []], ['l4-129', 2, '10v8 functional practice: the side-diamond pattern builds the wide overload and the long switch finds the ringed ten beyond the diamond', {'w10l4129s2p0': [[20.7, 9.6], [16, 11.5]], 'w10l4129s2p1': [[34.3, 9.4], [29, 11.5]], 'w10l4129s2p2': [[47.8, 9.2], [42, 11.5]], 'w10l4129s2p3': [[20.7, 39.6], [16, 41.5]], 'w10l4129s2p4': [[34.3, 39.4], [29, 41.5]], 'w10l4129s2p5': [[21.8, 29.2], [16, 31.5]], 'w10l4129s2p6': [[33.7, 29.6], [29, 31.5]], 'w10l4129s2p7': [[21.3, 19.4], [16, 21.5]], 'w10l4129s2p8': [[34.8, 19.2], [29, 21.5]], 'w10l4129s2p9': [[76.2, 40.2], [86, 44]], 'w10l4129s2p10': [[47.3, 39.4], [42, 41.5]], 'w10l4129s2p11': [[73.8, 29.2], [68, 31.5]], 'w10l4129s2p12': [[72.7, 19.6], [68, 21.5]], 'w10l4129s2p13': [[73.3, 9.4], [68, 11.5]], 'w10l4129s2p14': [[60.8, 39.2], [55, 41.5]], 'w10l4129s2p15': [[59.7, 29.6], [55, 31.5]], 'w10l4129s2p16': [[60.3, 19.4], [55, 21.5]], 'w10l4129s2p17': [[60.8, 9.2], [55, 11.5]]}, {'w10l4129s2b0': [[19.6, 18.2], [80.4, 41.8]]}, [[14, 16], [86, 44], 'pass'], [86, 44, 4.2], [[58, 20, 18, 16]], []], ['l4-130', 1, '7v7 plus joker directional game: the long pass reaches the ringed eight in the end zone the defenders cannot enter', {'w10l4130s1p0': [[12.7, 13.6], [18, 11.5]], 'w10l4130s1p1': [[12.2, 23.8], [18, 21.5]], 'w10l4130s1p2': [[13.3, 33.4], [18, 31.5]], 'w10l4130s1p3': [[12.7, 43.6], [18, 41.5]], 'w10l4130s1p4': [[25.2, 13.8], [31, 11.5]], 'w10l4130s1p5': [[26.3, 23.4], [31, 21.5]], 'w10l4130s1p6': [[25.7, 33.6], [31, 31.5]], 'w10l4130s1p7': [[76.2, 40.2], [86, 44]], 'w10l4130s1p8': [[39.3, 43.4], [44, 41.5]], 'w10l4130s1p9': [[51.7, 13.6], [57, 11.5]], 'w10l4130s1p10': [[51.2, 23.8], [57, 21.5]], 'w10l4130s1p11': [[52.3, 33.4], [57, 31.5]], 'w10l4130s1p12': [[51.7, 43.6], [57, 41.5]], 'w10l4130s1p13': [[64.2, 13.8], [70, 11.5]], 'w10l4130s1p14': [[65.3, 23.4], [70, 21.5]]}, {'w10l4130s1b0': [[19.6, 18.2], [80.4, 41.8]]}, [[14, 16], [86, 44], 'pass'], [86, 44, 4.2], [[6, 10, 10, 40], [84, 10, 10, 40]], []], ['l4-135', 0, '8v8, 4-3-1 against 3-3-2: even numbers, so the pattern creates the edge and the long switch finds the ringed seven free', {'w10l4135s0p0': [[25.8, 13.8], [20, 11.5]], 'w10l4135s0p1': [[24.7, 23.4], [20, 21.5]], 'w10l4135s0p2': [[25.3, 33.6], [20, 31.5]], 'w10l4135s0p3': [[25.8, 43.8], [20, 41.5]], 'w10l4135s0p4': [[37.7, 13.4], [33, 11.5]], 'w10l4135s0p5': [[38.3, 23.6], [33, 21.5]], 'w10l4135s0p6': [[78.1, 19.4], [88, 16]], 'w10l4135s0p7': [[37.7, 33.4], [33, 31.5]], 'w10l4135s0p8': [[51.3, 33.6], [46, 31.5]], 'w10l4135s0p9': [[77.8, 43.8], [72, 41.5]], 'w10l4135s0p10': [[76.7, 33.4], [72, 31.5]], 'w10l4135s0p11': [[64.3, 43.6], [59, 41.5]], 'w10l4135s0p12': [[64.8, 33.8], [59, 31.5]], 'w10l4135s0p13': [[63.7, 23.4], [59, 21.5]], 'w10l4135s0p14': [[64.3, 13.6], [59, 11.5]], 'w10l4135s0p15': [[51.8, 43.8], [46, 41.5]]}, {'w10l4135s0b0': [[17.7, 40.1], [82.3, 17.9]]}, [[12, 42], [88, 16], 'pass'], [88, 16, 4.2], [], []], ['l4-179', 0, "counter attack, the scorer's team is a player short: the ringed nine still breaks on the long line and the short team must defend the space behind", {'w10l4179s0p0': [[14.1, 8.3], [16, 13.0]], 'w10l4179s0p1': [[13.9, 17.7], [16, 23.0]], 'w10l4179s0p2': [[13.7, 27.2], [16, 33.0]], 'w10l4179s0p3': [[76.2, 40.2], [86, 44]], 'w10l4179s0p4': [[52.9, 27.7], [55, 33.0]], 'w10l4179s0p5': [[65.7, 17.2], [68, 23.0]], 'w10l4179s0p6': [[66.1, 8.3], [68, 13.0]], 'w10l4179s0p7': [[52.9, 37.7], [55, 43.0]]}, {'w10l4179s0b0': [[19.6, 18.2], [80.4, 41.8]]}, [[14, 16], [86, 44], 'run'], [86, 44, 4.2], [], [[16.0, 30.0], [16.0, 40.2]]], ['a-40', 0, 'Monday 09:00, we played badly and nobody knows what that means: the long line runs from the vague verdict to the ringed six, the third that actually broke', {'w10a40s0p0': [[20.1, 7.7], [18, 13.0]], 'w10a40s0p1': [[20.3, 37.2], [18, 43.0]], 'w10a40s0p2': [[76.2, 19.8], [86, 16]], 'w10a40s0p3': [[20.1, 27.7], [18, 33.0]], 'w10a40s0p4': [[20.3, 17.2], [18, 23.0]], 'w10a40s0p5': [[58.9, 38.3], [57, 43.0]], 'w10a40s0p6': [[72.1, 27.7], [70, 33.0]], 'w10a40s0p7': [[72.3, 37.2], [70, 43.0]]}, {'w10a40s0b0': [[19.6, 41.8], [80.4, 18.2]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [[14, 12, 20, 36], [40, 12, 20, 36], [66, 12, 20, 36]], []], ['l3-11', 0, 'football speed is twelve meters, not a hundred: the ringed seven wins the short burst on the long line before top speed ever matters', {'fzl311s0p0': [[78.1, 40.4], [88, 44]], 'fzl311s0p1': [[70.1, 27.7], [72, 23.0]]}, {'fzl311s0b0': [[17.6, 18.1], [82.4, 41.9]]}, [[12, 16], [88, 44], 'run'], [88, 44, 4.2], [], []], ['l4-10', 0, 'heading waits for the eyes: the long ball arrives only after the ringed nine has seen it, eyes first and the header later', {'fzl410s0p0': [[76.2, 19.8], [86, 16]], 'fzl410s0p1': [[70.1, 49.8], [68, 44.5]]}, {'fzl410s0b0': [[19.6, 41.8], [80.4, 18.2]]}, [[14, 44], [86, 16], 'pass'], [86, 16, 4.2], [], []]]

FLOOR = {('l6-30', 2), ('l6-36', 1), ('l6-36', 2), ('l6-37', 2), ('l6-40', 1), ('l6-41', 2), ('l4-129', 1), ('l4-129', 2), ('l4-130', 1), ('l4-135', 0)}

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
    frag = {"lane": "visuals-quality46",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality45 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 96/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality46-recompose",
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
    note = (" Quality46 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality46 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality46-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
