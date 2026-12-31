"""Quality-weakest scene recomposition batch 51, eighteenth q=3 batch (2026-12-31).

Base main 451cdf3784530b16b4c4f1d1da2fbd50734173a8 (tree
63295862b7ef4c7e23ff626a2ad9da9bb122d194, train88, verified
via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob bfd2506d
7618868 B and android curriculum.json blob 34f87b94
19502919 B fetched as git blobs, SHA-verified;
tools/visuals-quality51.py, tests/visuals-quality51.test.js
and the quality51 fragment absent at base; quality51
generator and fragment present at base, 50 quality
fragments in tree). Shared JSONs at base already carry
quality4-50 applied (note tail Quality51), so candidate
pool is the base itself: strict 1777/1777, arrowless
0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777, q>=4
11/1777, q=3 68/1777, distribution q0 986, q1 376, q2
336, q3 68, q4 11 (sum 1777), reproducing the q50
candidate-after exactly.

Every remaining q=3 scene is a pure format floor (q49
audit, recount exact here): 64 ents>=18 + players>=10 and
4 ents>=18 + zones>=3, all other rubric components 0.
Dropping below q=3 requires deleting a player, zone,
label, ball, ring or the one arrow, falsifying the
captioned format or breaking strict-Tifo; no deleting
players/zones to game the rubric, no rubric redefinition,
and q>=4 stays 11/1777 floor-locked on the same eleven
ids. This batch therefore takes the next 16
shortest-arrow q=3 floors (75.2-77.3 units, disjoint from
quality51 scenes, whose arrows are now 82.0-86.9) and
recomposes each wholesale: one huge caption-action arrow
82.5-88.0 units, ringed focal at the arrow head, figures
spread full pitch, every player moves >=6.3, no two
scenes share player-path geometry. Player ids/nums/teams,
ball/cone/zone/arc counts, zone rects, cone positions and
verdict labels EN/DE preserved per scene; entities carry
no colour, renderer owns gold #E3C078 on deep violet
#201438, exactly the existing 2 board styles, no Tifo
assets/geometry copied. All 16 stay q=3 on their format
floors honestly: batch q sum 48 -> 48, q=3 pool
68/1777 -> 68/1777. The gain is composition only (arrow
length + spread), not a rubric move; further q=3
reduction needs a rubric-owner decision or deleting
entities, both refused here. Arrowless 0/1777 and strict
1777/1777 already at ceiling; quality recomposition, not
bulk arrows, not arrow-stretching (whole scene redrawn).

Expected after: strict 1777/1777 -> 1777/1777 (denominator
never shrunk), arrowless 0 -> 0, q>=7 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777, q>=4
11/1777 -> 11/1777 (floor-locked), q=3 68/1777 ->
68/1777, batch q sum 48 -> 48. Internal authoring rubric,
not 20/20, not owner score; candidate-unproven until
integrator apply + exact-head proof. Checklist 9/11 = 82%
proven-complete items (NOT app quality), no checklist
flip claimed. Deadline 2027-01-10.

Usage:
  visuals-quality51.py fragment [--root .] [--out f.json]
  visuals-quality51.py apply    [--root .]  # integrator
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
HAND = [['l7-24', 1, 'press the ball carrier and direct play outside: the ringed ten leads the long press diagonal across both fields, showing the carrier to the touchline where help waits', {'w4l724s1p19': [[91.9, 20.6], [90, 14]], 'w4l724s1p0': [[64.2, 41.7], [68.9, 46.6]], 'w4l724s1p1': [[65.4, 28.5], [67.8, 35.9]], 'w4l724s1p2': [[84.3, 19.0], [88.3, 25.4]], 'w4l724s1p3': [[40.9, 9], [33.4, 10.1]], 'w4l724s1p4': [[28.0, 43.1], [29.7, 36.4]], 'w4l724s1p5': [[61.5, 13.4], [69.3, 12.1]], 'w4l724s1p6': [[12.0, 28.7], [13.3, 36.4]], 'w4l724s1p7': [[90.9, 32.5], [84.6, 34.6]], 'w4l724s1p8': [[30.5, 39.8], [30.4, 47.1]], 'w4l724s1p9': [[40.9, 12.4], [49.1, 10.0]], 'w4l724s1p10': [[58.9, 49.9], [51.4, 48.8]], 'w4l724s1p11': [[21.3, 52], [16.0, 48.2]], 'w4l724s1p12': [[21.7, 22.0], [14.9, 22.3]], 'w4l724s1p13': [[79.6, 46.2], [86.4, 48.0]], 'w4l724s1p14': [[66.7, 32.4], [65.7, 24.5]], 'w4l724s1p15': [[20.6, 9], [14.4, 10.8]], 'w4l724s1p16': [[27.0, 23.9], [34.1, 24.6]], 'w4l724s1p17': [[43.6, 24.9], [50.3, 24.4]], 'w4l724s1p18': [[57.5, 33.7], [50.6, 36.9]]}, {'w4l724s1b0': [[14.8, 47.3], [86.6, 17.5]]}, [[10, 46], [90, 14], 'press'], [90, 14, 4.2], [[8, 11, 38, 38], [54, 11, 38, 38]], []], ['l6-43', 0, 'two offence teams keep the ball together against one defending team: the long switch crosses the whole field to the ringed eight of the second attack team, possession shared', {'us1': [[61.0, 18.6], [56.0, 12.2]], 'us2': [[85.2, 26.1], [92, 29.6]], 'us3': [[15.9, 9], [9.1, 12.1]], 'us4': [[54.3, 44.1], [57.6, 50.0]], 'third5': [[74.1, 31.5], [66.8, 28.8]], 'third6': [[11.3, 29.2], [18.5, 30.3]], 'third7': [[17.1, 40.9], [10.3, 46.4]], 'third8': [[83.2, 41.5], [90, 46]], 'them9': [[37.3, 52], [30.5, 48.1]], 'them10': [[71.7, 9], [78.5, 11.2]], 'them11': [[43.2, 36.0], [45.4, 29.6]], 'them12': [[37.7, 15.9], [33.0, 10.3]]}, {'ball': [[10.6, 18.2], [85.1, 46.2]]}, [[8, 14], [90, 46], 'pass'], [90, 46, 4.2], [[14, 10, 72, 40]], []], ['l6-43', 2, 'four-colour game, three plus three plus three against three: the long pass finds the ringed neutral nine, the spare colour linking all three possession teams', {'neutral7': [[55.8, 9], [62.6, 9]], 'us1': [[9, 12.2], [15.5, 9]], 'us2': [[82.1, 45.4], [86.9, 51.6]], 'us3': [[43.2, 23.0], [39.1, 16.5]], 'third4': [[14.3, 52], [14.1, 44.8]], 'third5': [[11.9, 33.1], [11.9, 25.2]], 'third6': [[81.6, 35.4], [87.9, 32.4]], 'neutral8': [[67.5, 31.4], [61.0, 27.1]], 'neutral9': [[83.4, 14.9], [90, 14]], 'them10': [[33.1, 45.3], [37.6, 51.3]], 'them11': [[56.3, 44.9], [62.7, 42.5]], 'them12': [[32.8, 31.6], [38.8, 34.1]]}, {'ball': [[14.8, 45.4], [86.5, 17.5]]}, [[10, 44], [90, 14], 'pass'], [90, 14, 4.2], [[14, 10, 72, 38]], []], ['l4-130', 2, 'two-zone game on half a pitch, seven against seven plus keepers: the long pass leaves the first zone battle and finds the ringed ten in the second zone, battles kept separate', {'w10l4130s2p0': [[83.2, 42.4], [86.5, 35.1]], 'w10l4130s2p1': [[73.3, 9], [80.1, 10.9]], 'w10l4130s2p2': [[17.4, 45.3], [16.8, 37.5]], 'w10l4130s2p3': [[51.3, 9], [58.1, 12.0]], 'w10l4130s2p4': [[9, 19.9], [11.2, 25.9]], 'w10l4130s2p5': [[60.4, 17.0], [59.2, 24.6]], 'w10l4130s2p6': [[38.7, 43.4], [44.7, 47.3]], 'w10l4130s2p7': [[15.5, 9], [9, 10.4]], 'w10l4130s2p8': [[42.7, 20.5], [38.4, 25.6]], 'w10l4130s2p9': [[83.2, 12.6], [90, 16]], 'w10l4130s2p10': [[26.3, 17.2], [31.2, 12.7]], 'w10l4130s2p11': [[24.6, 52], [17.8, 46.7]], 'w10l4130s2p12': [[83.5, 52], [90.3, 46.7]], 'w10l4130s2p13': [[60.5, 41.8], [64.9, 35.1]], 'w10l4130s2p14': [[64.9, 40.6], [68.4, 47.2]], 'w10l4130s2p15': [[34.6, 30.8], [38.4, 36.9]]}, {'w10l4130s2b0': [[12.8, 47.4], [86.5, 19.4]]}, [[8, 46], [90, 16], 'pass'], [90, 16, 4.2], [[10, 12, 38, 36], [52, 12, 38, 36]], []], ['l4-81', 3, 'two small three-against-three games and a joker grow toward the adult game: the long pass through the middle finds the ringed joker, linking both small games', {'w4l481s3p0': [[40.7, 15.0], [47.9, 12.7]], 'w4l481s3p1': [[44.7, 33.6], [52.3, 31.2]], 'w4l481s3p2': [[63.7, 17.0], [67.1, 11.0]], 'w4l481s3p3': [[91.3, 12.7], [84.8, 11.6]], 'w4l481s3p4': [[19.0, 16.0], [12.2, 12.5]], 'w4l481s3p5': [[45.3, 52], [52.1, 48.9]], 'w4l481s3p6': [[38.1, 52], [32.3, 49.2]], 'w4l481s3p7': [[14.2, 43.1], [16.3, 49.6]], 'w4l481s3p8': [[30.4, 35.5], [33.5, 29.0]], 'w4l481s3p9': [[64.5, 33.9], [69.8, 28.1]], 'w4l481s3p10': [[23.5, 12.1], [30.0, 12.8]], 'w4l481s3p11': [[16.6, 25.8], [13.7, 31.8]], 'w4l481s3p12': [[82.7, 41.6], [90, 44]]}, {'w4l481s3b0': [[10.8, 20.1], [85.1, 44.4]]}, [[8, 16], [90, 44], 'pass'], [90, 44, 4.2], [[6, 12, 40, 36], [54, 12, 40, 36]], []], ['l4-132', 0, 'four-goal game, six passes unlock any of the four small goals: the long pass after the count finds the ringed five at the far corner goal between the cones', {'w5l4132s0p0': [[14.8, 17.2], [9, 13.1]], 'w5l4132s0p1': [[69.3, 11.3], [62.1, 11.4]], 'w5l4132s0p2': [[52.2, 51.1], [57.4, 46.8]], 'w5l4132s0p3': [[28.4, 48.9], [21.2, 46.9]], 'w5l4132s0p4': [[83.2, 13.4], [90, 15]], 'w5l4132s0p5': [[33.8, 9], [27.7, 10.6]], 'w5l4132s0p6': [[81.4, 43.7], [76.0, 48.6]], 'w5l4132s0p7': [[85.1, 42.0], [91.2, 46.3]], 'w5l4132s0p8': [[45.7, 48.6], [37.6, 47.6]], 'w5l4132s0p9': [[37.8, 9], [42.8, 13.7]]}, {'w5l4132s0b0': [[14.8, 47.4], [86.5, 18.5]]}, [[10, 46], [90, 15], 'pass'], [90, 15, 4.2], [], [[8, 10], [8, 20], [8, 40], [8, 50], [92, 10], [92, 20], [92, 40], [92, 50]]], ['l4-138', 3, 'man-to-man press against the build-up from the keeper: the long release pass breaks the man-marking and frees the ringed nine running beyond the press', {'w4l4138s3p8': [[83.2, 18.7], [90, 14]], 'w4l4138s3p0': [[43.1, 52], [36.3, 52]], 'w4l4138s3p1': [[44.7, 11.5], [37.2, 14.4]], 'w4l4138s3p2': [[56.3, 9], [63.1, 9]], 'w4l4138s3p3': [[68.4, 17.6], [60.5, 18.1]], 'w4l4138s3p4': [[10.7, 49.8], [15.2, 44.3]], 'w4l4138s3p5': [[67.9, 27.4], [63.5, 33.2]], 'w4l4138s3p6': [[79.1, 52], [85.9, 50.9]], 'w4l4138s3p7': [[65.9, 41.3], [60.1, 44.3]], 'w4l4138s3p9': [[18.9, 25.9], [14.7, 19.2]], 'w4l4138s3p10': [[78.8, 31.1], [86.5, 29.0]], 'w4l4138s3p11': [[91.2, 48.8], [87.5, 41.6]], 'w4l4138s3p12': [[33.0, 33.8], [38.4, 29.5]], 'w4l4138s3p13': [[21.1, 28.6], [14.3, 30.7]], 'w4l4138s3p14': [[44.1, 44.5], [40.2, 38.7]], 'w4l4138s3p15': [[21.9, 9], [15.1, 9.3]]}, {'w4l4138s3b0': [[12.8, 45.4], [86.5, 17.4]]}, [[8, 44], [90, 14], 'pass'], [90, 14, 4.2], [], []], ['l4-127', 3, 'back-to-back goals, the side with the ball hunts the three-against-two at the far goal: the long switch finds the ringed five arriving at the far overload', {'w4l4127s3p0': [[31.2, 52.0], [35.1, 46.1]], 'w4l4127s3p1': [[73.3, 44.2], [67.7, 49.3]], 'w4l4127s3p2': [[36.6, 9], [31.0, 12.5]], 'w4l4127s3p3': [[41.7, 9.8], [48.4, 12.6]], 'w4l4127s3p4': [[88.7, 38.7], [90, 46]], 'w4l4127s3p5': [[79.5, 9], [85.1, 11.9]], 'w4l4127s3p6': [[21.8, 52], [17.8, 46.2]], 'w4l4127s3p7': [[57.9, 9], [64.7, 12.9]], 'w4l4127s3p8': [[20.4, 14.7], [13.6, 13.4]], 'w4l4127s3p9': [[55.7, 45.3], [51.0, 50.0]]}, {'w4l4127s3b0': [[12.6, 18.3], [85.1, 46.2]]}, [[10, 14], [90, 46], 'pass'], [90, 46, 4.2], [[12, 12, 76, 36]], [[20, 10], [34, 50], [48, 10], [62, 50]]], ['l4-18', 0, 'five rungs up to the adult game: the ringed sixteen runs the long diagonal from the smallest rung zone into the adult-game zone, each step bigger', {'w4l418s0p13': [[78.1, 10.8], [84, 16]], 'w4l418s0p0': [[55.6, 43.8], [48.9, 46.9]], 'w4l418s0p1': [[35.7, 16.7], [32.3, 10.3]], 'w4l418s0p2': [[26.8, 45.0], [33.7, 49.0]], 'w4l418s0p3': [[65.9, 24.9], [67.0, 31.4]], 'w4l418s0p4': [[34.3, 39.1], [32.8, 31.7]], 'w4l418s0p5': [[67.5, 17.7], [69.4, 10.4]], 'w4l418s0p6': [[19.0, 9], [12.2, 10.8]], 'w4l418s0p7': [[43.8, 14.8], [50.3, 13.6]], 'w4l418s0p8': [[50.7, 38.7], [51.1, 30.7]], 'w4l418s0p9': [[21.8, 52], [15.0, 47.0]], 'w4l418s0p10': [[61.7, 51.5], [68.5, 48.0]], 'w4l418s0p11': [[89.8, 34.5], [84.3, 31.0]], 'w4l418s0p12': [[21.2, 30.0], [13.7, 29.6]]}, {'w4l418s0b0': [[12.9, 49.2], [80.6, 19.6]]}, [[8, 48], [84, 16], 'run'], [84, 16, 4.2], [[12, 36, 24, 16], [64, 8, 24, 16]], []], ['l6-47', 0, 'two fields with five plus one in each: the long pass changes the target field completely and finds the ringed twelve, the plus-one waiting in the far field', {'w7l647s0p0': [[51.3, 9], [58.1, 11.3]], 'w7l647s0p1': [[59.5, 34.2], [65.6, 29.2]], 'w7l647s0p2': [[19.4, 22.0], [21.5, 28.5]], 'w7l647s0p3': [[15.8, 9], [9, 12.1]], 'w7l647s0p4': [[10.0, 39.6], [9.6, 47.4]], 'w7l647s0p5': [[37.4, 9], [30.6, 12.9]], 'w7l647s0p6': [[84.1, 28.2], [92, 29.7]], 'w7l647s0p7': [[70.9, 52], [77.7, 48.6]], 'w7l647s0p8': [[28.4, 41.0], [31.3, 47.3]], 'w7l647s0p9': [[40.0, 24.5], [42.6, 31.3]], 'w7l647s0p10': [[49.4, 45.6], [55.2, 49.0]], 'w7l647s0p11': [[83.9, 10.3], [90, 14]]}, {'w7l647s0b0': [[14.8, 47.3], [86.6, 17.5]]}, [[10, 46], [90, 14], 'pass'], [90, 14, 4.2], [[16, 13, 32.5, 34], [51.5, 13, 32.5, 34]], []], ['l6-36', 2, 'defence steers outward, stops, then doubles: the long press line forces play to the ringed twelve in the low wide zone where the second defender arrives', {'w10l636s2p0': [[58.2, 30.6], [60.2, 24.3]], 'w10l636s2p1': [[92, 34.8], [84.4, 34.0]], 'w10l636s2p2': [[91.8, 17.4], [84.5, 15.4]], 'w10l636s2p3': [[13.0, 16.4], [14.9, 9]], 'w10l636s2p4': [[31.7, 45.2], [36.2, 51.7]], 'w10l636s2p5': [[33.3, 21.7], [38.4, 17.2]], 'w10l636s2p6': [[65.9, 49.3], [61.9, 43.5]], 'w10l636s2p7': [[10.2, 50.1], [13.1, 42.7]], 'w10l636s2p8': [[13.6, 34.1], [12.1, 27.1]], 'w10l636s2p9': [[35.2, 30.8], [39.5, 36.0]], 'w10l636s2p10': [[54.8, 9.5], [61.7, 10.0]], 'w10l636s2p11': [[83.2, 47.9], [90, 44]]}, {'w10l636s2b0': [[10.7, 18.2], [85.1, 44.3]]}, [[8, 14], [90, 44], 'press'], [90, 44, 4.2], [[12, 36, 76, 16]], [[20, 38], [80, 38]]], ['l6-40', 1, 'the chain shifts horizontally as one unit: the ringed five leads the long slide back across both zones, the whole chain sliding across together', {'w10l640s1p0': [[16.8, 46.0], [10, 46]], 'w10l640s1p1': [[52.0, 11.5], [60.0, 12.0]], 'w10l640s1p2': [[77.7, 9], [84.5, 11.0]], 'w10l640s1p3': [[90.0, 36.1], [85.5, 30.5]], 'w10l640s1p4': [[70.6, 44.7], [63.2, 46.0]], 'w10l640s1p5': [[63.6, 24.1], [60.0, 30.6]], 'w10l640s1p6': [[38.6, 24.7], [39.8, 31.4]], 'w10l640s1p7': [[82.9, 45.7], [89.7, 47.5]], 'w10l640s1p8': [[37.9, 52.0], [42.6, 46.2]], 'w10l640s1p9': [[15.0, 18.2], [12.5, 11.0]], 'w10l640s1p10': [[13.6, 38.3], [14.0, 31.5]], 'w10l640s1p11': [[27.3, 9], [34.5, 11.3]]}, {'w10l640s1b0': [[85.2, 12.7], [13.4, 42.5]]}, [[90, 14], [10, 46], 'press'], [10, 46, 4.2], [[14, 10, 34, 40], [52, 10, 34, 40]], []], ['l6-41', 2, 'two four-against-two fields, the defending pair starts on a signal: the ringed twelve sprints the long hunt line the instant the signal starts the press', {'w10l641s2p0': [[19.5, 46.8], [12.7, 48.4]], 'w10l641s2p1': [[79.9, 35.0], [86.2, 29.9]], 'w10l641s2p2': [[68.4, 9], [61.4, 11.3]], 'w10l641s2p3': [[56.7, 52], [63.5, 46.9]], 'w10l641s2p4': [[45.9, 9], [39.1, 13.3]], 'w10l641s2p5': [[22.9, 11.1], [15.8, 12.2]], 'w10l641s2p6': [[35.0, 42.2], [36.4, 49.3]], 'w10l641s2p7': [[77.8, 52], [84.6, 49.8]], 'w10l641s2p8': [[9, 33.9], [14.5, 28.3]], 'w10l641s2p9': [[29.8, 32.4], [36.1, 28.8]], 'w10l641s2p10': [[64.4, 36.4], [61.5, 30.5]], 'w10l641s2p11': [[83.2, 18.0], [90, 14]]}, {'w10l641s2b0': [[14.8, 45.4], [86.5, 17.5]]}, [[10, 44], [90, 14], 'press'], [90, 14, 4.2], [[14, 10, 34, 40], [52, 10, 34, 40]], []], ['l4-129', 2, 'ten against eight functional practice, side diamond patterns build a wide overload: the long diagonal leaves the diamond and finds the ringed eleven free on the far side', {'w10l4129s2p0': [[43.6, 52], [50.4, 46.8]], 'w10l4129s2p1': [[25.7, 31.0], [32.7, 30.7]], 'w10l4129s2p2': [[14.2, 27.5], [22.3, 28.1]], 'w10l4129s2p3': [[48.4, 17.7], [49.5, 11.1]], 'w10l4129s2p4': [[76.5, 19.5], [80.2, 13.5]], 'w10l4129s2p5': [[72.2, 9], [66.3, 12.9]], 'w10l4129s2p6': [[68.0, 26.6], [63.1, 31.4]], 'w10l4129s2p7': [[15.8, 11.3], [9, 10.7]], 'w10l4129s2p8': [[28.0, 18.7], [24.1, 12.1]], 'w10l4129s2p9': [[49.6, 24.5], [48.8, 31.0]], 'w10l4129s2p10': [[92, 52], [90, 46]], 'w10l4129s2p11': [[83.2, 36.0], [90.0, 30.4]], 'w10l4129s2p12': [[76.1, 35.2], [78.5, 28.7]], 'w10l4129s2p13': [[71.3, 42.4], [65.9, 46.3]], 'w10l4129s2p14': [[41.4, 18.1], [35.3, 13.5]], 'w10l4129s2p15': [[30.6, 52], [23.8, 46.1]], 'w10l4129s2p16': [[16.5, 48.8], [9, 49.3]], 'w10l4129s2p17': [[45.2, 45.1], [39.1, 48.4]]}, {'w10l4129s2b0': [[10.6, 18.2], [85.1, 46.2]]}, [[8, 14], [90, 46], 'pass'], [90, 46, 4.2], [[58, 20, 18, 16]], []], ['l4-130', 1, 'directional game with end zones defenders cannot enter: the long pass travels into the far end zone to the ringed eight, where no defender may follow', {'w10l4130s1p0': [[18.8, 37.6], [12.0, 42.4]], 'w10l4130s1p1': [[81.3, 12.0], [88.1, 9.2]], 'w10l4130s1p2': [[77.7, 50.8], [69.9, 51.2]], 'w10l4130s1p3': [[34.2, 26.8], [33.7, 33.2]], 'w10l4130s1p4': [[9, 32.1], [11.7, 25.1]], 'w10l4130s1p5': [[50.7, 38.8], [50.6, 45.5]], 'w10l4130s1p6': [[40.1, 23.5], [47.9, 24.3]], 'w10l4130s1p7': [[82.2, 44.8], [89, 44]], 'w10l4130s1p8': [[80.7, 18.9], [83.9, 24.8]], 'w10l4130s1p9': [[32.6, 23.7], [30.3, 16.3]], 'w10l4130s1p10': [[57.6, 14.1], [51.2, 9.9]], 'w10l4130s1p11': [[69.2, 21.9], [66.0, 15.4]], 'w10l4130s1p12': [[21.9, 9], [15.1, 9]], 'w10l4130s1p13': [[24.9, 52], [32.4, 52]], 'w10l4130s1p14': [[76.2, 30.7], [69.5, 33.5]]}, {'w10l4130s1b0': [[10.7, 18.2], [84.1, 44.3]]}, [[8, 14], [89, 44], 'pass'], [89, 44, 4.2], [[6, 10, 10, 40], [84, 10, 10, 40]], []], ['l6-50', 1, 'after a win, five passes or a pass back to the keeper: the long pass out of the pressure finds the ringed keeper, resetting the attack safely', {'fzl650s1p0': [[16.0, 49.6], [10, 44]], 'fzl650s1p1': [[78.6, 32.7], [84.4, 29.6]], 'fzl650s1p2': [[47.1, 25.3], [51.0, 31.5]], 'fzl650s1p3': [[77.3, 9], [84.1, 12.3]], 'fzl650s1p4': [[59.4, 9], [66.2, 11.7]], 'fzl650s1p5': [[65.9, 52], [72.7, 48.9]], 'fzl650s1p6': [[29.5, 52], [35.8, 49.9]], 'fzl650s1p7': [[53.4, 9], [46.6, 11.2]], 'fzl650s1p8': [[48.3, 47.1], [54.9, 47.1]], 'fzl650s1p9': [[14.5, 35.1], [14.1, 28.1]], 'fzl650s1p10': [[37.5, 33.4], [31.2, 29.5]], 'fzl650s1p11': [[76.0, 30.3], [69.5, 31.2]], 'fzl650s1p12': [[16.8, 13.8], [9, 13.0]], 'fzl650s1p13': [[33.8, 9], [27.0, 10.1]]}, {'fzl650s1b0': [[85.2, 12.6], [13.5, 40.5]]}, [[90, 14], [10, 44], 'pass'], [10, 44, 4.2], [[14, 10, 70, 40]], [[26, 11], [26, 49], [50, 16], [50, 44], [74, 20], [74, 40]]]]

FLOOR = {('l7-24', 1), ('l6-43', 0), ('l6-43', 2), ('l4-130', 2), ('l4-81', 3), ('l4-132', 0), ('l4-138', 3), ('l4-127', 3), ('l4-18', 0), ('l6-47', 0), ('l6-36', 2), ('l6-40', 1), ('l6-41', 2), ('l4-129', 2), ('l4-130', 1), ('l6-50', 1)}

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
    frag = {"lane": "visuals-quality51",
            "rule": "16 next-shortest-arrow q=3 format-floor scenes recomposed wholesale after quality4 through quality50 (q>=4 pool 11/1777 floor-locked, q=3 pool 68/1777 all pure floors: ents>=18 + players>=10 or ents>=18 + zones>=3, all else 0): one huge caption-action arrow 82.5-88.0, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no rubric redefinition, no arrow-stretching, no shared geometry; all 16 stay q=3 on floors honestly",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality51-recompose",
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
    note = (" Quality51 recompose (2026-12-31): 16 shortest-arrow "
            "q=3 format-floor scenes recomposed, one semantic huge "
            "arrow and ringed focal each; format counts preserved, "
            "no arrow-stretching, q=3 floors kept honestly.")
    if "Quality51 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality51-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
