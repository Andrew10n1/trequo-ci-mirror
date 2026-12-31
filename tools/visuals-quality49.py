"""Quality-weakest scene recomposition batch 49, sixteenth q=3 batch (2026-12-31).

Base main d29ff7275b4ff479bee1a53db7f711aa25d3e664 (tree
499705dd7f1787b1fea2952b2be12bed3423ed10, train86, verified
via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob 7c0fac73
7615511 B and android curriculum.json blob df361b69
19499984 B fetched as git blobs, SHA-verified; quality1-48
fragment blobs (48) fetched and SHA-verified likewise;
tools/visuals-quality49.py, tests/visuals-quality49.test.js
and the quality49 fragment absent at base; quality48
generator present at base). Shared JSONs at base already
carry quality4-48 applied (note tail Quality48), so
candidate pool is the base itself: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 11/1777, q=3 68/1777, distribution q0 986, q1 376,
q2 336, q3 68, q4 11 (sum 1777), reproducing the q48
candidate-after exactly.

Every remaining q=3 scene is a pure format floor (q48
audit, recount exact here): 64 ents>=18 + players>=10 and
4 ents>=18 + zones>=3, all other rubric components 0.
Dropping below q=3 requires deleting a player, zone,
label, ball, ring or the one arrow, falsifying the
captioned format or breaking strict-Tifo; no deleting
players/zones to game the rubric, and q>=4 stays
11/1777 floor-locked on the same eleven ids. This batch
therefore takes the 16 shortest-arrow q=3 floors
(52.2-68.9 units, disjoint from quality48 scenes) and
recomposes each wholesale: one huge caption-action arrow
81.0-84.0 units, ringed focal at the arrow head, figures
spread full pitch, every player moves >=4.0, no two
scenes share player-path geometry. Player ids/nums/teams,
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
  visuals-quality49.py fragment [--root .] [--out f.json]
  visuals-quality49.py apply    [--root .]  # integrator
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
HAND = [['l6-30', 0, 'one disturber joins the chain: the ringed disturber sprints the long press line into the chain while the two fields stay split and the carriers spread full width', {'w10l630s0p0': [[19.0, 46.6], [12.0, 44.0]], 'w10l630s0p1': [[10.9, 9], [15.1, 12.3]], 'w10l630s0p2': [[75.8, 20.0], [80.0, 23.5]], 'w10l630s0p3': [[77.1, 10.8], [81.3, 14.3]], 'w10l630s0p4': [[32.8, 9], [37.0, 11.6]], 'w10l630s0p5': [[52.6, 38.9], [56.8, 42.4]], 'w10l630s0p6': [[11.6, 29.7], [15.8, 33.2]], 'w10l630s0p7': [[55.3, 10.4], [59.5, 13.9]], 'w10l630s0p8': [[22.3, 18.1], [26.5, 21.6]], 'w10l630s0p9': [[32.5, 30.0], [36.7, 33.5]], 'w10l630s0p10': [[41.9, 29.1], [46.1, 32.6]], 'w10l630s0p11': [[30.4, 39.7], [34.6, 43.2]]}, {'w10l630s0b0': [[82.7, 14.2], [16.9, 40.1]]}, [[88, 14], [12, 44], 'press'], [12, 44, 4.2], [[8, 12, 40, 36], [52, 12, 40, 36]], []], ['l6-30', 1, 'two disturbers, more pressure and less time: the second ringed disturber closes the long diagonal from the far field so the chain must play clock-faster', {'w10l630s1p0': [[51.5, 40.8], [51.7, 46.3]], 'w10l630s1p1': [[19.0, 13.4], [12.0, 16.0]], 'w10l630s1p2': [[49.7, 19.3], [49.9, 24.8]], 'w10l630s1p3': [[72.1, 38.4], [72.3, 43.9]], 'w10l630s1p4': [[15.4, 40.0], [15.6, 45.5]], 'w10l630s1p5': [[37.1, 29.6], [37.3, 35.1]], 'w10l630s1p6': [[59.1, 18.7], [59.3, 24.2]], 'w10l630s1p7': [[49.0, 28.0], [49.2, 33.5]], 'w10l630s1p8': [[39.5, 38.9], [39.7, 44.4]], 'w10l630s1p9': [[83.2, 38.7], [83.4, 44.2]], 'w10l630s1p10': [[71.1, 29.2], [71.3, 34.7]], 'w10l630s1p11': [[48.3, 9], [48.5, 13.6]]}, {'w10l630s1b0': [[84.0, 42.5], [18.2, 16.5]]}, [[88, 46], [12, 16], 'press'], [12, 16, 4.2], [[8, 12, 40, 36], [52, 12, 40, 36]], []], ['l6-44', 1, 'hand pass then header to a team-mate scores: the long hand-pass line finds the ringed six whose header drops to the team-mate for the point', {'w7l644s1p0': [[78.7, 22.2], [74.8, 26.1]], 'w7l644s1p1': [[25.7, 22.1], [21.8, 26.0]], 'w7l644s1p2': [[22.7, 31.7], [18.8, 35.6]], 'w7l644s1p3': [[80.3, 13.0], [76.4, 16.9]], 'w7l644s1p4': [[58.4, 24.0], [54.5, 27.9]], 'w7l644s1p5': [[84.1, 18.9], [88.0, 14.0]], 'w7l644s1p6': [[24.1, 43.7], [20.2, 47.6]], 'w7l644s1p7': [[23.7, 12.2], [19.8, 16.1]], 'w7l644s1p8': [[46.0, 12.9], [42.1, 16.8]], 'w7l644s1p9': [[69.8, 14.4], [65.9, 18.3]], 'w7l644s1p10': [[90.4, 24.5], [86.5, 28.4]], 'w7l644s1p11': [[35.2, 13.7], [31.3, 17.6]]}, {'w7l644s1b0': [[17.3, 45.7], [83.2, 18.0]]}, [[12, 46], [88, 14], 'pass'], [88, 14, 4.2], [[14, 12, 76, 36]], []], ['l6-28', 1, "klatsch, lay it off into the run: the ringed ten lays the long ball into the runner's stride across both fields instead of into feet", {'w10l628s1p0': [[62.9, 14.1], [57.4, 13.8]], 'w10l628s1p1': [[39.4, 32.4], [33.9, 32.1]], 'w10l628s1p2': [[28.2, 12.1], [22.7, 11.8]], 'w10l628s1p3': [[71.5, 33.4], [66.0, 33.1]], 'w10l628s1p4': [[39.6, 23.6], [34.1, 23.3]], 'w10l628s1p5': [[81.0, 46.6], [88.0, 44.0]], 'w10l628s1p6': [[29.3, 43.6], [23.8, 43.3]], 'w10l628s1p7': [[73.6, 22.4], [68.1, 22.1]], 'w10l628s1p8': [[30.3, 32.9], [24.8, 32.6]], 'w10l628s1p9': [[50.3, 33.6], [44.8, 33.3]], 'w10l628s1p10': [[83.5, 34.8], [78.0, 34.5]], 'w10l628s1p11': [[41.4, 14.4], [35.9, 14.1]]}, {'w10l628s1b0': [[16.0, 17.5], [81.8, 43.5]]}, [[12, 14], [88, 44], 'pass'], [88, 44, 4.2], [[8, 11, 38, 38], [54, 11, 38, 38]], []], ['l6-40', 2, "one disruptor goes into the attackers' field: the ringed disruptor hunts the long line back into their field while the attackers keep their width", {'w10l640s2p0': [[19.0, 11.4], [12.0, 14.0]], 'w10l640s2p1': [[50.2, 38.9], [46.7, 34.7]], 'w10l640s2p2': [[16.7, 49.4], [13.2, 45.2]], 'w10l640s2p3': [[82.6, 48.3], [79.1, 44.1]], 'w10l640s2p4': [[38.4, 37.8], [34.9, 33.6]], 'w10l640s2p5': [[73.2, 28.4], [69.7, 24.2]], 'w10l640s2p6': [[28.6, 28.6], [25.1, 24.4]], 'w10l640s2p7': [[51.9, 29.4], [48.4, 25.2]], 'w10l640s2p8': [[38.9, 50.6], [35.4, 46.4]], 'w10l640s2p9': [[50.7, 19.9], [47.2, 15.7]], 'w10l640s2p10': [[74.2, 37.8], [70.7, 33.6]], 'w10l640s2p11': [[82.2, 18.8], [78.7, 14.6]]}, {'w10l640s2b0': [[84.0, 40.5], [18.2, 14.5]]}, [[88, 44], [12, 14], 'press'], [12, 14, 4.2], [[8, 12, 40, 36], [52, 12, 40, 36]], []], ['l4-139', 0, 'rotational three-team 6v6: the ringed press leader leads the long press and blocks the inside pass to the red LCM while the third team waits in its zone', {'w8l4139s0p0': [[59.3, 51.4], [60.1, 46.0]], 'w8l4139s0p1': [[58.7, 23.3], [59.5, 17.9]], 'w8l4139s0p2': [[15.7, 43.6], [16.5, 38.2]], 'w8l4139s0p3': [[73.0, 23.5], [73.8, 18.1]], 'w8l4139s0p4': [[28.4, 41.9], [29.2, 36.5]], 'w8l4139s0p5': [[84.7, 37.3], [88.0, 44.0]], 'w8l4139s0p6': [[72.1, 52], [72.9, 47.6]], 'w8l4139s0p7': [[49.7, 51.3], [50.5, 45.9]], 'w8l4139s0p8': [[14.3, 32.4], [15.1, 27.0]], 'w8l4139s0p9': [[60.3, 41.1], [61.1, 35.7]], 'w8l4139s0p10': [[16.1, 21.3], [16.9, 15.9]], 'w8l4139s0p11': [[47.2, 42.2], [48.0, 36.8]]}, {'w8l4139s0b0': [[16.0, 17.5], [81.8, 43.5]]}, [[12, 14], [88, 44], 'press'], [88, 44, 4.2], [[8, 38, 30, 16]], []], ['l4-144', 0, '9v7 toward one goal through three cone gates on the midline: the ringed nine runs the long line through the middle gate, second ball waiting behind', {'w8l4144s0p0': [[58.7, 17.4], [63.2, 14.3]], 'w8l4144s0p1': [[35.5, 35.8], [40.0, 32.7]], 'w8l4144s0p2': [[69.3, 45.8], [73.8, 42.7]], 'w8l4144s0p3': [[47.2, 26.1], [51.7, 23.0]], 'w8l4144s0p4': [[59.8, 45.9], [64.3, 42.8]], 'w8l4144s0p5': [[80.3, 36.2], [84.8, 33.1]], 'w8l4144s0p6': [[68.9, 26.2], [73.4, 23.1]], 'w8l4144s0p7': [[83.9, 20.7], [88.0, 16.0]], 'w8l4144s0p8': [[69.1, 15.4], [73.6, 12.3]], 'w8l4144s0p9': [[25.5, 26.8], [30.0, 23.7]], 'w8l4144s0p10': [[49.4, 45.4], [53.9, 42.3]], 'w8l4144s0p11': [[15.9, 35.7], [20.4, 32.6]], 'w8l4144s0p12': [[70.4, 34.7], [74.9, 31.6]], 'w8l4144s0p13': [[82.9, 46.9], [87.4, 43.8]], 'w8l4144s0p14': [[16.9, 24.6], [21.4, 21.5]], 'w8l4144s0p15': [[39.0, 17.1], [43.5, 14.0]]}, {'w8l4144s0b0': [[17.3, 44.0], [83.0, 19.8]], 'w8l4144s0b1': [[39.0, 17.1], [43.5, 14.0]]}, [[12, 44], [88, 16], 'run'], [88, 16, 4.2], [], [[48, 12], [48, 17], [48, 27], [48, 32], [48, 43], [48, 48]]], ['l2-26', 0, 'the twenty-zone grid, never more than three in a line: the long diagonal crosses the grid lines to the ringed nine standing alone in his zone', {'w3l226s0p4': [[81.0, 37.2], [84.0, 44.0]], 'w3l226s0p0': [[30.5, 13.0], [35.9, 14.2]], 'w3l226s0p1': [[40.0, 44.6], [45.4, 45.8]], 'w3l226s0p2': [[50.0, 34.3], [55.4, 35.5]], 'w3l226s0p3': [[29.1, 34.2], [34.5, 35.4]], 'w3l226s0p5': [[16.4, 12.4], [21.8, 13.6]], 'w3l226s0p6': [[18.3, 34.4], [23.7, 35.6]]}, {'w3l226s0b0': [[11.8, 13.7], [77.8, 43.2]]}, [[8, 10], [84, 44], 'pass'], [84, 44, 4.2], [[16, 10, 68, 38], [29.6, 10, 0.4, 38], [43.2, 10, 0.4, 38], [56.8, 10, 0.4, 38], [70.4, 10, 0.4, 38], [16, 19.5, 68, 0.4], [16, 29, 68, 0.4], [16, 38.5, 68, 0.4]], []], ['l6-37', 0, 'funnel sector, six attackers plus two passers against six and a keeper: the long pass narrows through the cone funnel to the ringed fourteen goalward', {'w10l637s0p0': [[65.5, 40.7], [68.2, 45.5]], 'w10l637s0p1': [[13.2, 32.4], [15.9, 37.2]], 'w10l637s0p2': [[76.9, 33.4], [79.6, 38.2]], 'w10l637s0p3': [[45.1, 23.6], [47.8, 28.4]], 'w10l637s0p4': [[10.5, 41.2], [13.2, 46.0]], 'w10l637s0p5': [[54.9, 33.1], [57.6, 37.9]], 'w10l637s0p6': [[55.2, 11.5], [57.9, 16.3]], 'w10l637s0p7': [[78.9, 20.8], [81.6, 25.6]], 'w10l637s0p8': [[66.9, 23.0], [69.6, 27.8]], 'w10l637s0p9': [[10.2, 23.5], [12.9, 28.3]], 'w10l637s0p10': [[32.2, 21.6], [34.9, 26.4]], 'w10l637s0p11': [[11.8, 11.1], [14.5, 15.9]], 'w10l637s0p12': [[43.7, 32.6], [46.4, 37.4]], 'w10l637s0p13': [[73.3, 13.3], [84.0, 14.0]]}, {'w10l637s0b0': [[13.3, 47.6], [79.3, 18.1]]}, [[8, 48], [84, 14], 'pass'], [84, 14, 4.2], [[14, 10, 70, 40]], [[68, 16], [68, 44]]], ['l4-148', 2, 'finals format, one-minute games, goal on and goal off, four in a row wins: the ringed nine finishes the long line at the cone goal to stay on', {'w5l4148s2p0': [[38.8, 27.6], [37.1, 32.8]], 'w5l4148s2p1': [[28.0, 37.7], [26.3, 42.9]], 'w5l4148s2p2': [[63.0, 28.1], [61.3, 33.3]], 'w5l4148s2p3': [[50.9, 16.6], [49.2, 21.8]], 'w5l4148s2p4': [[86.1, 9], [84.4, 13.8]], 'w5l4148s2p5': [[73.1, 18.6], [71.4, 23.8]], 'w5l4148s2p6': [[85.3, 25.9], [90.0, 30.0]], 'w5l4148s2p7': [[20.1, 18.4], [18.4, 23.6]], 'w5l4148s2p8': [[75.5, 27.1], [73.8, 32.3]], 'w5l4148s2p9': [[42.7, 9], [41.0, 14.0]]}, {'w5l4148s2b0': [[12.5, 14.8], [83.8, 30.5]]}, [[8, 12], [90, 30], 'pass'], [90, 30, 4.2], [[18, 12, 56, 36]], [[90, 21], [90, 39]]], ['l7-17', 3, 'four zones, large goal for two, pole gates for one: play central first through the zones, then the long line to the ringed ten at the large goal', {'w7l717s3p0': [[67.7, 12.3], [62.7, 14.6]], 'w7l717s3p1': [[81.2, 23.2], [76.2, 25.5]], 'w7l717s3p2': [[85.6, 36.0], [90.0, 30.0]], 'w7l717s3p3': [[78.6, 42.3], [73.6, 44.6]], 'w7l717s3p4': [[58.5, 12.5], [53.5, 14.8]], 'w7l717s3p5': [[67.3, 41.7], [62.3, 44.0]], 'w7l717s3p6': [[37.2, 13.3], [32.2, 15.6]]}, {'w7l717s3b0': [[15.3, 46.8], [84.5, 32.9]]}, [[10, 46], [90, 30], 'pass'], [90, 30, 4.2], [[12, 12, 17, 36], [31, 12, 17, 36], [50, 12, 17, 36], [69, 12, 17, 36], [86, 24, 8, 12], [69, 14, 6, 6], [69, 40, 6, 6]], [[72, 16], [72, 20], [72, 40], [72, 44]]], ['l4-147', 0, 'remove-a-player press, nine against the stand-in opponent: as one presser fades off, the ringed eight leads the long press line and the shape adjusts', {'w9l4147s0p0': [[83.6, 50.4], [78.5, 48.2]], 'w9l4147s0p1': [[61.3, 39.0], [56.2, 36.8]], 'w9l4147s0p2': [[81.4, 39.4], [76.3, 37.2]], 'w9l4147s0p3': [[49.2, 38.2], [44.1, 36.0]], 'w9l4147s0p4': [[62.3, 28.7], [57.2, 26.5]], 'w9l4147s0p5': [[28.2, 38.2], [23.1, 36.0]], 'w9l4147s0p6': [[84.9, 20.7], [88.0, 14.0]], 'w9l4147s0p7': [[27.4, 28.9], [22.3, 26.7]], 'w9l4147s0p8': [[38.2, 49.2], [33.1, 47.0]], 'w9l4147s0p9': [[72.0, 30.1], [66.9, 27.9]], 'w9l4147s0p10': [[28.9, 49.6], [23.8, 47.4]], 'w9l4147s0p11': [[51.8, 48.2], [46.7, 46.0]], 'w9l4147s0p12': [[83.7, 18.1], [78.6, 15.9]], 'w9l4147s0p13': [[40.7, 38.2], [35.6, 36.0]]}, {'w9l4147s0b0': [[17.3, 45.7], [83.2, 18.0]]}, [[12, 46], [88, 14], 'press'], [88, 14, 4.2], [], []], ['l4-137', 3, '6v8 pressing trap from the red keeper to a centre-back: the ringed presser forces play one way along the long line and closes the switch', {'w10l4137s3p0': [[48.0, 49.0], [46.2, 43.8]], 'w10l4137s3p1': [[38.7, 48.0], [36.9, 42.8]], 'w10l4137s3p2': [[58.5, 16.8], [56.7, 11.6]], 'w10l4137s3p3': [[71.9, 28.0], [70.1, 22.8]], 'w10l4137s3p4': [[27.7, 27.8], [25.9, 22.6]], 'w10l4137s3p5': [[17.1, 42.0], [12.0, 44.0]], 'w10l4137s3p6': [[38.3, 19.1], [36.5, 13.9]], 'w10l4137s3p7': [[47.1, 39.1], [45.3, 33.9]], 'w10l4137s3p8': [[38.7, 37.5], [36.9, 32.3]], 'w10l4137s3p9': [[28.1, 49.2], [26.3, 44.0]], 'w10l4137s3p10': [[61.3, 27.4], [59.5, 22.2]], 'w10l4137s3p11': [[80.6, 29.6], [78.8, 24.4]], 'w10l4137s3p12': [[16.6, 39.2], [14.8, 34.0]], 'w10l4137s3p13': [[83.1, 39.1], [81.3, 33.9]]}, {'w10l4137s3b0': [[82.7, 14.2], [16.9, 40.1]]}, [[88, 14], [12, 44], 'press'], [12, 44, 4.2], [], []], ['l6-47', 2, '6:4 in field one, two defenders wait in field two: the long switch crosses into field two where the ringed waiting defender steps in', {'w7l647s2p0': [[24.9, 28.3], [27.5, 23.5]], 'w7l647s2p1': [[57.3, 20.4], [59.9, 15.6]], 'w7l647s2p2': [[24.8, 48.9], [27.4, 44.1]], 'w7l647s2p3': [[82.0, 49.3], [84.6, 44.5]], 'w7l647s2p4': [[79.3, 40.8], [81.9, 36.0]], 'w7l647s2p5': [[71.4, 30.2], [74.0, 25.4]], 'w7l647s2p6': [[57.0, 38.7], [59.6, 33.9]], 'w7l647s2p7': [[67.6, 18.9], [70.2, 14.1]], 'w7l647s2p8': [[15.3, 30.9], [17.9, 26.1]], 'w7l647s2p9': [[37.4, 30.5], [40.0, 25.7]], 'w7l647s2p10': [[82.9, 16.0], [88.0, 14.0]], 'w7l647s2p11': [[70.5, 49.4], [73.1, 44.6]]}, {'w7l647s2b0': [[17.3, 43.8], [83.1, 17.9]]}, [[12, 44], [88, 14], 'pass'], [88, 14, 4.2], [[6, 12, 50, 36], [64, 12, 30, 36]], []], ['l7-16', 0, 'keep it in one square, then switch to the other: the long switch leaves the crowded square for the ringed twelve alone in the far square', {'w5l716s0p0': [[23.9, 18.5], [29.2, 17.2]], 'w5l716s0p1': [[59.0, 38.9], [64.3, 37.6]], 'w5l716s0p2': [[45.8, 39.1], [51.1, 37.8]], 'w5l716s0p3': [[35.9, 29.2], [41.2, 27.9]], 'w5l716s0p4': [[35.1, 19.6], [40.4, 18.3]], 'w5l716s0p5': [[36.9, 39.0], [42.2, 37.7]], 'w5l716s0p6': [[57.3, 48.5], [62.6, 47.2]], 'w5l716s0p7': [[12.8, 19.3], [18.1, 18.0]], 'w5l716s0p8': [[80.2, 28.5], [85.5, 27.2]], 'w5l716s0p9': [[14.5, 47.9], [19.8, 46.6]], 'w5l716s0p10': [[46.1, 16.9], [51.4, 15.6]], 'w5l716s0p11': [[81.0, 46.6], [88.0, 44.0]]}, {'w5l716s0b0': [[16.0, 17.5], [81.8, 43.5]]}, [[12, 14], [88, 44], 'pass'], [88, 44, 4.2], [[10, 12, 34, 36], [56, 12, 34, 36]], []], ['l6-36', 0, 'open the build-up through the full-back: the long diagonal inside the sector finds the ringed six wide, opening the wing build-up', {'w10l636s0p0': [[50.3, 39.3], [54.9, 42.3]], 'w10l636s0p1': [[41.4, 38.7], [46.0, 41.7]], 'w10l636s0p2': [[29.3, 31.0], [33.9, 34.0]], 'w10l636s0p3': [[74.4, 9.4], [79.0, 12.4]], 'w10l636s0p4': [[18.1, 31.4], [22.7, 34.4]], 'w10l636s0p5': [[17.0, 18.5], [21.6, 21.5]], 'w10l636s0p6': [[79.6, 22.7], [88.0, 14.0]], 'w10l636s0p7': [[52.2, 9], [56.8, 12.0]], 'w10l636s0p8': [[62.8, 20.0], [67.4, 23.0]], 'w10l636s0p9': [[51.2, 30.4], [55.8, 33.4]], 'w10l636s0p10': [[51.6, 20.9], [56.2, 23.9]], 'w10l636s0p11': [[62.4, 41.0], [67.0, 44.0]]}, {'w10l636s0b0': [[17.3, 43.8], [83.1, 17.9]]}, [[12, 44], [88, 14], 'pass'], [88, 14, 4.2], [[12, 12, 76, 36]], [[30, 10], [70, 50]]]]

FLOOR = {('l6-30', 0), ('l6-30', 1), ('l6-44', 1), ('l6-28', 1), ('l6-40', 2), ('l4-139', 0), ('l4-144', 0), ('l2-26', 0), ('l6-37', 0), ('l4-148', 2), ('l7-17', 3), ('l4-147', 0), ('l4-137', 3), ('l6-47', 2), ('l7-16', 0), ('l6-36', 0)}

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
    frag = {"lane": "visuals-quality49",
            "rule": "16 shortest-arrow q=3 format-floor scenes recomposed wholesale after quality4 through quality48 (q>=4 pool 11/1777 floor-locked, q=3 pool 68/1777 all pure floors: ents>=18 + players>=10 or ents>=18 + zones>=3, all else 0): one huge caption-action arrow 81.0-84.0, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no arrow-stretching, no shared geometry; all 16 stay q=3 on floors honestly",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality49-recompose",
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
    note = (" Quality49 recompose (2026-12-31): 16 shortest-arrow "
            "q=3 format-floor scenes recomposed, one semantic huge "
            "arrow and ringed focal each; format counts preserved, "
            "no arrow-stretching, q=3 floors kept honestly.")
    if "Quality49 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality49-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
