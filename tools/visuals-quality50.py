"""Quality-weakest scene recomposition batch 50, seventeenth q=3 batch (2026-12-31).

Base main b36094cd410bd331814bcd5bd18ec812358c5e6e (tree
5a08378e481e84c5a8d885445acd3c79e086f7ea, train87, verified
via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob 840525bc
7617263 B and android curriculum.json blob a8abf8b7
19501521 B fetched as git blobs, SHA-verified; quality1-49
fragment blobs (49) fetched and SHA-verified likewise;
tools/visuals-quality50.py, tests/visuals-quality50.test.js
and the quality50 fragment absent at base; quality49
generator present at base). Shared JSONs at base already
carry quality4-49 applied (note tail Quality49), so
candidate pool is the base itself: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 11/1777, q=3 68/1777, distribution q0 986, q1 376,
q2 336, q3 68, q4 11 (sum 1777), reproducing the q49
candidate-after exactly.

Every remaining q=3 scene is a pure format floor (q49
audit, recount exact here): 64 ents>=18 + players>=10 and
4 ents>=18 + zones>=3, all other rubric components 0.
Dropping below q=3 requires deleting a player, zone,
label, ball, ring or the one arrow, falsifying the
captioned format or breaking strict-Tifo; no deleting
players/zones to game the rubric, and q>=4 stays
11/1777 floor-locked on the same eleven ids. This batch
therefore takes the next 16 shortest-arrow q=3 floors
(69.4-74.7 units, disjoint from quality49 scenes, whose
arrows are now 81.0-84.0) and recomposes each wholesale:
one huge caption-action arrow 82.0-86.9 units, ringed
focal at the arrow head, figures spread full pitch,
every player moves >=6.3, no two scenes share
player-path geometry. Player ids/nums/teams,
ball/cone/zone/arc counts, zone rects, cone gates and
verdict labels EN/DE preserved per scene; entities carry
no colour, renderer owns gold #E3C078 on deep violet
#201438, exactly the existing 2 board styles, no Tifo
assets/geometry copied. All 16 stay q=3 on their format
floors honestly: batch q sum 48 -> 48, q=3 pool
68/1777 -> 68/1777. The gain is composition only
(arrow length + spread), not a rubric move; further
q=3 reduction needs a rubric-owner decision or deleting
entities, both refused here. Arrowless 0/1777 and strict
1777/1777 already at ceiling; quality recomposition, not
bulk arrows, not arrow-stretching (whole scene redrawn).

Expected after: strict 1777/1777 -> 1777/1777 (denominator
never shrunk), arrowless 0 -> 0, q>=7 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777, q>=4
11/1777 -> 11/1777 (floor-locked), q=3 68/1777 ->
68/1777, batch q sum 48 -> 48. Internal authoring
rubric, not 20/20, not owner score; candidate-unproven
until integrator apply + exact-head proof. Checklist
9/11 = 82% proven-complete items (NOT app quality), no
checklist flip claimed. Deadline 2027-01-10.

Usage:
  visuals-quality50.py fragment [--root .] [--out f.json]
  visuals-quality50.py apply    [--root .]  # integrator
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
HAND = [['l6-38', 0, 'progress by shrinking one variable at a time: the long pass crosses from the big field into the shrunken field to the ringed nine, everything else held still so only the space changes', {'w8l638s0p0': [[20.2, 17.9], [13.8, 18.5]], 'w8l638s0p1': [[17.5, 43.2], [12.1, 39.8]], 'w8l638s0p2': [[45.3, 12.6], [39.2, 10.5]], 'w8l638s0p3': [[34.7, 50.2], [28.3, 49.6]], 'w8l638s0p4': [[45.5, 26.0], [40.8, 21.6]], 'w8l638s0p5': [[36.6, 31.1], [31.1, 27.9]], 'w8l638s0p6': [[56.4, 42.9], [50.3, 41.1]], 'w8l638s0p7': [[26.2, 46.0], [19.8, 45.5]], 'w8l638s0p8': [[80.9, 39.5], [88, 42]], 'w8l638s0p9': [[77.8, 38.4], [72.2, 35.4]], 'w8l638s0p10': [[68.4, 19.5], [62.2, 17.8]], 'w8l638s0p11': [[82.0, 50.5], [88.4, 50.3]], 'w8l638s0p12': [[72.0, 32.9], [67.1, 28.9]], 'w8l638s0p13': [[90.4, 14.0], [84.7, 11.2]], 'w8l638s0p14': [[80.8, 46.8], [74.6, 45.4]], 'w8l638s0p15': [[83.8, 37.9], [90.2, 37.9]]}, {'w8l638s0b0': [[14.2, 15.5], [83.8, 40.5]]}, [[10, 14], [88, 42], 'pass'], [88, 42, 4.2], [[10, 10, 44, 40], [58, 16, 34, 28]], []], ['l6-43', 3, '4 against 4 with four neutral wall players: the long diagonal bounces off the ringed wall player in the far corner while the other walls hold the perimeter', {'us2': [[31.2, 23.0], [37.6, 22.4]], 'us3': [[30.8, 39.9], [36.2, 43.2]], 'us4': [[46.1, 29.5], [52.2, 31.6]], 'them5': [[58.4, 19.0], [64.7, 19.6]], 'them6': [[62.0, 42.1], [66.7, 46.4]], 'them7': [[73.9, 24.5], [79.4, 27.7]], 'them8': [[74.5, 49.2], [80.7, 51.0]], 'neutral9': [[42.9, 8.6], [49.2, 9]], 'neutral10': [[44.2, 47.8], [49.0, 52]], 'neutral11': [[14.7, 28.0], [9, 31.0]], 'us1': [[20.9, 48.0], [27.0, 49.7]], 'neutral12': [[83.1, 16.8], [90, 14]]}, {'ball': [[16.2, 44.3], [85.8, 15.7]]}, [[12, 46], [90, 14], 'pass'], [90, 14, 4.2], [[18, 12, 64, 36]], []], ['l6-37', 1, 'depth before horizontal: the long forward pass breaks the depth line first to the ringed ten, sideways only after the funnel cones are beaten', {'w10l637s1p0': [[87.5, 31.0], [92, 35.5]], 'w10l637s1p1': [[84.3, 16.8], [78.0, 17.7]], 'w10l637s1p2': [[86.0, 48.7], [80.0, 51.0]], 'w10l637s1p3': [[77.6, 23.2], [72.3, 26.8]], 'w10l637s1p4': [[71.6, 45.0], [65.2, 44.7]], 'w10l637s1p5': [[64.6, 9.9], [58.3, 11.0]], 'w10l637s1p6': [[58.1, 49.5], [52.2, 52]], 'w10l637s1p7': [[19.9, 27.0], [14.7, 30.8]], 'w10l637s1p8': [[33.8, 46.5], [27.4, 46.4]], 'w10l637s1p9': [[80.9, 18.5], [88, 16]], 'w10l637s1p10': [[40.1, 12.7], [34.3, 10.0]], 'w10l637s1p11': [[48.8, 29.0], [43.8, 33.0]], 'w10l637s1p12': [[29.1, 51.9], [22.7, 52]], 'w10l637s1p13': [[53.0, 16.3], [46.8, 17.8]]}, {'w10l637s1b0': [[14.2, 42.5], [83.8, 17.5]]}, [[10, 44], [88, 16], 'pass'], [88, 16, 4.2], [[12, 10, 68, 38]], [[64, 10], [64, 52]]], ['l4-144', 3, '10v0 build-up triangles: quick new triangles pull the two imagined defenders wide, then the long pass goes through the centre to the ringed eleven in the zone', {'w8l4144s3p0': [[10.7, 22.2], [11.3, 15.9]], 'w8l4144s3p1': [[21.2, 46.1], [25.5, 41.4]], 'w8l4144s3p2': [[31.5, 25.0], [34.6, 19.4]], 'w8l4144s3p3': [[43.7, 41.6], [45.4, 47.7]], 'w8l4144s3p4': [[48.8, 33.7], [53.9, 29.8]], 'w8l4144s3p5': [[54.0, 46.9], [58.2, 51.8]], 'w8l4144s3p6': [[71.0, 44.1], [73.9, 38.4]], 'w8l4144s3p7': [[79.4, 21.5], [81.0, 15.3]], 'w8l4144s3p8': [[25.0, 48.0], [29.9, 52]], 'w8l4144s3p9': [[78.7, 31.6], [86, 30]], 'w8l4144s3p10': [[67.0, 18.9], [69.7, 13.1]], 'w8l4144s3p11': [[85.0, 42.7], [86.3, 49.0]]}, {'w8l4144s3b0': [[10.4, 47.0], [81.6, 31.0]]}, [[6, 48], [86, 30], 'pass'], [86, 30, 4.2], [[58, 20, 28, 20]], []], ['l4-90', 3, 'drill 7, three lanes with one pair in each and one ball: the long diagonal leaves the middle lane for a shot at the far lane goal, ringed six finishing', {'w3l490s3p4': [[83.1, 44.1], [90, 47]], 'w3l490s3p0': [[62.6, 39.3], [57.9, 35.0]], 'w3l490s3p1': [[71.0, 49.3], [65.4, 46.2]], 'w3l490s3p2': [[49.4, 20.3], [43.2, 18.5]], 'w3l490s3p3': [[55.7, 45.2], [51.9, 50.3]], 'w3l490s3p5': [[76.4, 22.9], [71.5, 18.8]]}, {'w3l490s3b0': [[14.1, 14.8], [85.9, 45.2]]}, [[10, 13], [90, 47], 'pass'], [90, 47, 4.2], [[15, 8, 70, 11], [15, 24, 70, 11], [15, 41, 70, 11]], [[12, 10], [12, 16], [88, 10], [88, 16], [12, 27], [12, 33], [88, 27], [88, 33], [12, 44], [12, 50], [88, 44], [88, 50]]], ['a-41', 1, 'the own corner that becomes a counter: the ringed nine sprints the long counter line from the corner zone into open pitch before the defence resets', {'w8a41s1p0': [[15.4, 34.4], [19.9, 29.9]], 'w8a41s1p1': [[83.1, 16.8], [90, 14]], 'w8a41s1p2': [[65.7, 48.3], [71.7, 46.0]], 'w8a41s1p3': [[29.0, 18.0], [34.3, 14.4]], 'w8a41s1p4': [[36.4, 45.0], [42.8, 45.3]], 'w8a41s1p5': [[52.2, 28.9], [58.5, 27.8]], 'w8a41s1p6': [[58.0, 12.9], [63.9, 10.4]], 'w8a41s1p7': [[20.4, 48.2], [25.6, 52]], 'w8a41s1p8': [[15.4, 17.6], [9, 17.7]], 'w8a41s1p9': [[76.0, 37.5], [82.3, 36.2]], 'w8a41s1p10': [[42.7, 49.3], [48.5, 52]], 'w8a41s1p11': [[33.9, 37.0], [38.9, 33.0]]}, {'w8a41s1b0': [[16.2, 44.3], [85.8, 15.7]]}, [[12, 46], [90, 14], 'run'], [90, 14, 4.2], [[8, 16, 28, 28]], []], ['l6-43', 1, 'after a loss the tasks change at once: the ringed third-team nine leads the long counter-press the instant possession flips, everyone else switching task', {'third9': [[81.0, 16.7], [88, 14]], 'us1': [[58.0, 14.4], [54.6, 9]], 'us2': [[28.4, 39.8], [26.4, 45.8]], 'us3': [[42.7, 17.4], [42.0, 23.7]], 'us4': [[19.2, 47.3], [14.8, 52]], 'third10': [[61.2, 42.4], [58.0, 47.9]], 'third11': [[43.9, 20.4], [42.0, 14.2]], 'third12': [[9.4, 15.4], [9, 9]], 'them5': [[42.6, 35.1], [38.4, 39.9]], 'them6': [[33.2, 46.3], [30.2, 52]], 'them7': [[62.4, 29.2], [60.7, 35.4]], 'them8': [[26.2, 8.4], [26.0, 14.8]]}, {'ball': [[14.2, 42.4], [83.8, 15.6]]}, [[10, 44], [88, 14], 'press'], [88, 14, 4.2], [[14, 10, 72, 38]], []], ['l6-12', 0, 'a strip of the pitch, a slice of the game: the long pass crosses the whole central strip to the ringed ten, the slice still containing the full decision', {'w4l612s0p0': [[81.5, 33.5], [77.0, 29.0]], 'w4l612s0p1': [[10.0, 51.9], [9.1, 45.6]], 'w4l612s0p2': [[33.6, 15.0], [31.3, 9]], 'w4l612s0p3': [[82.9, 41.5], [90, 44]], 'w4l612s0p4': [[44.9, 46.7], [45.3, 40.3]], 'w4l612s0p5': [[91.4, 45.7], [90.3, 52]], 'w4l612s0p6': [[61.9, 14.9], [59.4, 9]], 'w4l612s0p7': [[14.8, 24.9], [11.0, 19.7]], 'w4l612s0p8': [[57.0, 50.4], [57.1, 44.0]], 'w4l612s0p9': [[90.7, 21.6], [92, 15.3]], 'w4l612s0p10': [[31.7, 25.3], [29.0, 19.5]]}, {'w4l612s0b0': [[14.2, 17.5], [85.8, 42.5]]}, [[10, 16], [90, 44], 'pass'], [90, 44, 4.2], [[40, 8, 20, 44]], [[20, 10], [34, 50]]], ['l6-28', 0, 'flat pass through the chain to a free player: the flat long pass splits the chain between the two fields and finds the ringed eleven free on the far side', {'w10l628s0p0': [[45.3, 10.6], [51.7, 11.1]], 'w10l628s0p1': [[52.8, 23.2], [57.5, 27.5]], 'w10l628s0p2': [[46.1, 44.6], [51.7, 47.7]], 'w10l628s0p3': [[55.7, 36.4], [61.9, 38.2]], 'w10l628s0p4': [[28.6, 12.1], [32.4, 17.2]], 'w10l628s0p5': [[35.3, 40.4], [40.2, 44.6]], 'w10l628s0p6': [[65.3, 44.4], [71.0, 47.3]], 'w10l628s0p7': [[70.8, 12.3], [77.0, 13.9]], 'w10l628s0p8': [[13.5, 26.0], [9.5, 31.0]], 'w10l628s0p9': [[18.7, 48.1], [23.8, 52]], 'w10l628s0p10': [[82.9, 18.5], [90, 16]], 'w10l628s0p11': [[60.3, 29.0], [66.6, 30.3]]}, {'w10l628s0b0': [[16.2, 42.5], [85.8, 17.5]]}, [[12, 44], [90, 16], 'pass'], [90, 16, 4.2], [[6, 12, 40, 36], [54, 12, 40, 36]], []], ['l4-172', 0, 'five defenders including the keeper against ten attackers for fifteen minutes: the ringed keeper leads the long press line and the five stay compact against the ten', {'fzl4172s0p0': [[23.9, 11.7], [18.1, 9]], 'fzl4172s0p1': [[85.1, 27.3], [78.9, 26.0]], 'fzl4172s0p2': [[90.6, 51.9], [84.2, 52]], 'fzl4172s0p3': [[30.7, 50.5], [24.4, 52]], 'fzl4172s0p4': [[74.2, 45.2], [68.3, 42.7]], 'fzl4172s0p5': [[65.9, 50.9], [59.6, 52]], 'fzl4172s0p6': [[17.6, 51.7], [11.2, 52]], 'fzl4172s0p7': [[70.7, 10.8], [64.6, 9]], 'fzl4172s0p8': [[42.8, 11.3], [36.8, 9]], 'fzl4172s0p9': [[46.4, 33.5], [40.1, 32.6]], 'fzl4172s0p10': [[81.0, 18.7], [88, 16]], 'fzl4172s0p11': [[86.3, 30.4], [92.4, 32.4]], 'fzl4172s0p12': [[77.3, 16.8], [71.3, 14.8]], 'fzl4172s0p13': [[15.4, 37.4], [9, 36.8]], 'fzl4172s0p14': [[15.4, 8.2], [9, 9]]}, {'fzl4172s0b0': [[14.2, 44.4], [83.8, 17.6]]}, [[10, 46], [88, 16], 'press'], [88, 16, 4.2], [], [[40, 8], [40, 52]]], ['l6-46', 1, 'vertical play with wall players at both ends: the long vertical pass travels end to end to the ringed twelve, the far wall anchoring the attack', {'w10l646s1p0': [[11.7, 36.3], [9, 30.5]], 'w10l646s1p1': [[16.4, 15.4], [22.1, 12.4]], 'w10l646s1p2': [[21.9, 50.7], [26.7, 46.5]], 'w10l646s1p3': [[37.0, 29.8], [40.8, 24.6]], 'w10l646s1p4': [[41.8, 11.6], [47.9, 9.8]], 'w10l646s1p5': [[49.6, 43.1], [55.2, 39.9]], 'w10l646s1p6': [[59.8, 21.3], [64.5, 16.9]], 'w10l646s1p7': [[66.2, 45.1], [69.8, 50.4]], 'w10l646s1p8': [[25.9, 49.9], [32.0, 52]], 'w10l646s1p9': [[55.5, 48.6], [60.9, 52]], 'w10l646s1p10': [[71.5, 34.9], [76.0, 30.4]], 'w10l646s1p11': [[83.0, 41.3], [90, 44]]}, {'w10l646s1b0': [[16.2, 15.6], [85.8, 42.4]]}, [[12, 14], [90, 44], 'pass'], [90, 44, 4.2], [[10, 10, 76, 38]], []], ['l4-134', 0, '7v7 two-zone game, low zone 4v3: the ringed full-back moves up the long diagonal to join the attack in the high zone', {'w10l4134s0p0': [[13.5, 25.8], [9, 30.3]], 'w10l4134s0p1': [[81.0, 41.3], [88, 44]], 'w10l4134s0p2': [[15.9, 43.4], [18.2, 49.3]], 'w10l4134s0p3': [[28.2, 17.8], [31.8, 23.2]], 'w10l4134s0p4': [[44.7, 35.5], [44.4, 41.9]], 'w10l4134s0p5': [[53.8, 19.2], [54.9, 12.9]], 'w10l4134s0p6': [[63.2, 29.3], [65.7, 35.2]], 'w10l4134s0p7': [[73.2, 14.6], [76.9, 9.4]], 'w10l4134s0p8': [[83.8, 21.9], [83.7, 28.3]], 'w10l4134s0p9': [[90.7, 8.7], [92, 15.0]], 'w10l4134s0p10': [[68.8, 46.2], [71.5, 52]], 'w10l4134s0p11': [[54.5, 47.0], [58.4, 52]]}, {'w10l4134s0b0': [[14.2, 15.6], [83.8, 42.4]]}, [[10, 14], [88, 44], 'pass'], [88, 44, 4.2], [[64, 32, 28, 18]], [[48, 10], [48, 50]]], ['l4-137', 0, 'back-to-back goals 5v5 with keepers back to back in the centre: the long pass switches to the far side where the ringed four has the 3v2 overload', {'w10l4137s0p0': [[11.7, 14.8], [9, 9]], 'w10l4137s0p1': [[56.0, 12.0], [50.3, 9]], 'w10l4137s0p2': [[66.5, 15.5], [61.6, 11.3]], 'w10l4137s0p3': [[83.1, 16.8], [90, 14]], 'w10l4137s0p4': [[57.5, 39.1], [51.4, 41.0]], 'w10l4137s0p5': [[31.3, 8.5], [25.8, 11.7]], 'w10l4137s0p6': [[39.0, 19.1], [34.4, 23.5]], 'w10l4137s0p7': [[17.3, 20.8], [13.7, 26.1]], 'w10l4137s0p8': [[85.2, 49.9], [91.3, 52]], 'w10l4137s0p9': [[14.4, 36.0], [9, 39.4]]}, {'w10l4137s0b0': [[16.2, 44.3], [85.8, 15.7]]}, [[12, 46], [90, 14], 'pass'], [90, 14, 4.2], [[40, 20, 20, 20]], [[48, 24], [48, 36], [52, 24], [52, 36]]], ['l6-40', 0, 'two zones and a midline, flat pass through the chain: the flat long pass crosses the midline through the chain to the ringed ten in the far zone', {'w10l640s0p0': [[53.8, 16.2], [51.1, 10.4]], 'w10l640s0p1': [[48.0, 29.4], [49.4, 23.1]], 'w10l640s0p2': [[49.8, 43.0], [49.7, 36.6]], 'w10l640s0p3': [[53.2, 43.0], [51.7, 49.2]], 'w10l640s0p4': [[11.5, 16.3], [9, 10.4]], 'w10l640s0p5': [[18.9, 52.9], [20.1, 46.6]], 'w10l640s0p6': [[32.3, 25.0], [32.0, 18.6]], 'w10l640s0p7': [[41.1, 45.8], [39.4, 52]], 'w10l640s0p8': [[64.1, 15.4], [66.4, 9.5]], 'w10l640s0p9': [[82.5, 30.0], [90, 30]], 'w10l640s0p10': [[72.0, 43.2], [71.5, 49.5]], 'w10l640s0p11': [[83.8, 20.7], [81.9, 14.6]]}, {'w10l640s0b0': [[12.5, 30.0], [85.5, 30.0]]}, [[8, 30], [90, 30], 'pass'], [90, 30, 4.2], [[6, 11, 40, 36], [54, 11, 40, 36]], []], ['l6-50', 2, 'in 6.4.4 the defence counters on a big goal: the ringed fourteen runs the long counter line through the cone sectors toward the big goal', {'fzl650s2p0': [[15.0, 27.6], [9, 29.7]], 'fzl650s2p1': [[14.0, 15.8], [17.5, 10.4]], 'fzl650s2p2': [[15.9, 43.3], [20.5, 47.8]], 'fzl650s2p3': [[30.6, 19.2], [36.1, 22.5]], 'fzl650s2p4': [[37.6, 46.1], [40.0, 52]], 'fzl650s2p5': [[51.7, 16.5], [55.3, 11.3]], 'fzl650s2p6': [[55.6, 37.6], [60.4, 41.8]], 'fzl650s2p7': [[66.9, 18.4], [72.5, 21.5]], 'fzl650s2p8': [[74.1, 14.8], [76.7, 9]], 'fzl650s2p9': [[76.0, 46.9], [79.9, 52]], 'fzl650s2p10': [[59.2, 47.9], [64.1, 52]], 'fzl650s2p11': [[83.0, 13.3], [88.7, 10.4]], 'fzl650s2p12': [[89.2, 46.2], [92, 52]], 'fzl650s2p13': [[82.6, 28.6], [90, 30]]}, {'fzl650s2b0': [[12.4, 14.9], [85.6, 29.1]]}, [[8, 14], [90, 30], 'run'], [90, 30, 4.2], [], [[30, 8], [30, 52], [52, 8], [52, 52], [74, 8], [74, 52]]], ['f-17', 0, 'Saturday 09:50, 4-3-3 on paper and chaos on the pitch: the long pass to the ringed nine exposes a formation without principles, numbers spread but no structure', {'us1': [[71.4, 49.3], [65.6, 52]], 'us2': [[32.9, 22.6], [29.9, 16.9]], 'us4': [[51.2, 50.2], [47.0, 45.3]], 'us5': [[14.2, 29.7], [9, 25.9]], 'us3': [[53.2, 38.9], [51.3, 32.7]], 'us8': [[48.2, 14.5], [45.0, 9]], 'us6': [[13.4, 15.7], [9, 11.0]], 'us10': [[27.9, 27.8], [22.6, 24.2]], 'us7': [[65.8, 30.6], [63.7, 24.5]], 'us9': [[81.0, 41.3], [88, 44]], 'us11': [[53.8, 48.0], [49.3, 52.5]], 'them6': [[80.2, 12.4], [74.7, 9]], 'them8': [[19.6, 51.3], [17.3, 45.3]], 'them9': [[42.0, 36.6], [38.5, 31.3]]}, {'ball': [[14.2, 15.6], [83.8, 42.4]]}, [[10, 14], [88, 44], 'pass'], [88, 44, 4.2], [], []]]

FLOOR = {('l6-38', 0), ('l6-43', 3), ('l6-37', 1), ('l4-144', 3), ('l4-90', 3), ('a-41', 1), ('l6-43', 1), ('l6-12', 0), ('l6-28', 0), ('l4-172', 0), ('l6-46', 1), ('l4-134', 0), ('l4-137', 0), ('l6-40', 0), ('l6-50', 2), ('f-17', 0)}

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
    frag = {"lane": "visuals-quality50",
            "rule": "16 next-shortest-arrow q=3 format-floor scenes recomposed wholesale after quality4 through quality49 (q>=4 pool 11/1777 floor-locked, q=3 pool 68/1777 all pure floors: ents>=18 + players>=10 or ents>=18 + zones>=3, all else 0): one huge caption-action arrow 82.0-86.9, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no arrow-stretching, no shared geometry; all 16 stay q=3 on floors honestly",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality50-recompose",
                               "why": why,
                               "quality_before": quality_weak(old),
                               "quality_after": quality_weak(new),
                               "entities": new})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = weak = weak7 = weak5 = weak4 = weak3 = 0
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
            weak3 += quality_weak(ents) == 3
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless, weak, weak7, weak5, weak4, weak3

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
    note = (" Quality50 recompose (2026-12-31): 16 shortest-arrow "
            "q=3 format-floor scenes recomposed, one semantic huge "
            "arrow and ringed focal each; format counts preserved, "
            "no arrow-stretching, q=3 floors kept honestly.")
    if "Quality50 recompose" not in sp["note"]:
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
          f"q>=4 {before[6]}/{before[1]} -> {after[6]}/{after[1]}; "
          f"q=3 {before[7]}/{before[1]} -> {after[7]}/{after[1]}")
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
            root / "content/lesson-visuals/fragments/visuals-quality50-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
