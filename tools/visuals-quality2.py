#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 2 (2026-12-30).

Base main 349eeb4e9b5b30ae2718747d658718a4448ced1c (tree
dcc817ad44410b58330683cb4a08f2ae8e0681e7): strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0 (verified live on exact-head scene-pitch.json
7945350 B + curriculum.json 19821292 B). Batch 1 closed
16 of the 25 q>=8 scenes; this batch recomposes all 9
remaining q>=8 scenes plus 9 from the q=7 pool (22 at base),
chosen where the caption action is truthfully huge (funnel
pass back to keeper, W-M diagonal, shot earned by passes,
wave-pair run, strip-length pass, diagonal through the
staggered chain, wing double-up, counter-press after a
loss, mini-goal switch, sweeper pass, far-goal overload,
four-goal shot, man-marking release, pass to the unmarked
middle man, wing cross, dribble to the open goal, dribble
through the chain gap, intercept-and-break).

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count and verdict labels
are preserved per scene (funnel 8v6, wave pairs, strip,
four mini goals, back-to-back goals, multi-zone 3v3,
four goals, three thirds keep their numbers). Each scene
is recomposed wholesale across the full pitch so the ONE
huge arrow is the caption action, ring on the focal figure
or goal at the arrow head, quiet supporting figures, every
player moves >=4.0 units. Entities carry no colour;
renderer owns gold #E3C078 on deep violet #201438, exactly
the existing 2 board styles, no Tifo assets.

Expected on base: strict 1777/1777 -> 1777/1777 (no
regression, denominator never shrunk), arrowless 0 -> 0,
quality-weak q>=8 scenes 9/1777 -> 0/1777, q>=7 scenes
31/1777 -> 13/1777, batch q sum 136 -> 50. Quality rubric
is an internal authoring measure, not 20/20 quality and
not an owner score.

Usage:
  visuals-quality2.py fragment [--root .] [--out f.json]
  visuals-quality2.py apply    [--root .]  # integrator
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), idempotent, prints before/after.
Fragments only in the patch: zero shared-file edits;
integrator regenerates shared assets+pin once per train.
"""
import argparse, json, math, re, statistics
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, why, paths{entity:[[x,y],[x,y]]},
# balls{ball_id:path}, arrow, ring, zones, cones
HAND = [
 ('l6-50',1,'funnel after a win: ball won on the right is played back on the long diagonal to the keeper ringed at the funnel mouth, five-pass option spread through the funnel, pressers held wide',
  {'fzl650s1p0': [[22, 34], [16, 30]], 'fzl650s1p1': [[30, 18], [35, 20]], 'fzl650s1p2': [[30, 42], [35, 40]], 'fzl650s1p3': [[44, 14], [49, 16]], 'fzl650s1p4': [[44, 46], [49, 44]], 'fzl650s1p5': [[52, 26], [47, 28]], 'fzl650s1p6': [[52, 36], [57, 34]], 'fzl650s1p7': [[64, 30], [59, 28]], 'fzl650s1p8': [[84, 14], [79, 16]], 'fzl650s1p9': [[86, 26], [81, 28]], 'fzl650s1p10': [[86, 36], [81, 34]], 'fzl650s1p11': [[84, 48], [79, 46]], 'fzl650s1p12': [[72, 42], [67, 40]], 'fzl650s1p13': [[72, 20], [67, 22]]},
  {'fzl650s1b0': [[72, 42], [16, 30]]},[[72, 42], [16, 30], 'pass'],[16, 30, 4.2],
  [[10, 10, 72, 40]],[[24, 10], [24, 50], [48, 14], [48, 46], [72, 18], [72, 42]]),
 ('l2-1',0,'Chapman W-M control: three backs and the stopper spread deep, stopper plays the long diagonal to the far inside-forward ringed, W front five held wide across the pitch',
  {'g2us01v': [[18, 14], [23, 16]], 'g3us01w': [[14, 30], [19, 28]], 'g4us01x': [[18, 46], [23, 44]], 'g5us01y': [[32, 30], [37, 28]], 'g6us01z': [[42, 20], [47, 22]], 'g8us020': [[42, 40], [47, 38]], 'g7us021': [[72, 12], [67, 14]], 'g8us022': [[68, 26], [63, 28]], 'g9us023': [[74, 36], [82, 42]], 'g10us024': [[72, 48], [67, 46]], 'g11us025': [[58, 30], [53, 28]], 'm9us026': [[58, 16], [53, 18]]},
  {'b027': [[32, 30], [82, 42]]},[[32, 30], [82, 42], 'pass'],[82, 42, 4.2],
  [],[]),
 ('l3-14',2,'four passes earn the shot: three attackers spread around three defenders, ball worked across and shot on the long line into the coned goal ringed at the far end',
  {'w3l314s2p0': [[26, 18], [31, 20]], 'w3l314s2p1': [[42, 44], [47, 42]], 'w3l314s2p2': [[62, 34], [57, 32]], 'w3l314s2p3': [[54, 22], [49, 24]], 'w3l314s2p4': [[70, 44], [65, 42]], 'w3l314s2p5': [[76, 18], [71, 20]]},
  {'w3l314s2b0': [[26, 18], [42, 44], [62, 34], [90, 30]]},[[62, 34], [90, 30], 'pass'],[90, 30, 4.2],
  [],[[92, 24], [92, 36], [20, 14], [20, 46], [50, 12], [50, 48]]),
 ('l4-128',3,'wave game in pairs: waiting pair released, focal attacker runs the long diagonal at the large coned goal ringed, partner wide, defending pair and both keepers spread',
  {'fzl4128s3p0': [[12, 30], [17, 28]], 'fzl4128s3p1': [[88, 38], [83, 36]], 'fzl4128s3p2': [[34, 40], [39, 38]], 'fzl4128s3p3': [[42, 48], [47, 46]], 'fzl4128s3p4': [[56, 24], [51, 26]], 'fzl4128s3p5': [[58, 38], [53, 36]], 'fzl4128s3p6': [[38, 18], [82, 28]], 'fzl4128s3p7': [[48, 14], [43, 16]], 'fzl4128s3p8': [[66, 48], [61, 46]], 'fzl4128s3p9': [[74, 44], [69, 42]]},
  {'fzl4128s3b0': [[38, 18], [82, 28]]},[[38, 18], [82, 28], 'run'],[82, 28, 4.2],
  [],[[8, 24], [8, 36], [92, 24], [92, 36]]),
 ('l6-12',0,'pitch strip, game slice: play kept inside the narrow zoned strip, ball passed the full length of the strip to the far man ringed at the top, opponents squeezed inside',
  {'w4l612s0p0': [[46, 48], [51, 46]], 'w4l612s0p1': [[58, 44], [53, 42]], 'w4l612s0p2': [[44, 36], [49, 34]], 'w4l612s0p3': [[56, 32], [51, 30]], 'w4l612s0p4': [[48, 18], [54, 12]], 'w4l612s0p5': [[60, 22], [55, 24]], 'w4l612s0p6': [[42, 26], [47, 28]], 'w4l612s0p7': [[52, 40], [47, 38]], 'w4l612s0p8': [[62, 36], [57, 34]], 'w4l612s0p9': [[36, 22], [41, 24]], 'w4l612s0p10': [[64, 16], [59, 18]]},
  {'w4l612s0b0': [[46, 48], [54, 12]]},[[46, 48], [54, 12], 'pass'],[54, 12, 4.2],
  [[40, 8, 20, 44]],[[40, 30], [60, 30]]),
 ('l6-28',2,'staggered chain, depth not one line: chain held in two depth bands on a diagonal, ball played on the long diagonal through the stagger to the far man ringed beyond it',
  {'w10l628s2p0': [[44, 14], [49, 16]], 'w10l628s2p1': [[52, 24], [47, 26]], 'w10l628s2p2': [[58, 36], [53, 34]], 'w10l628s2p3': [[64, 46], [59, 44]], 'w10l628s2p4': [[16, 30], [21, 28]], 'w10l628s2p5': [[22, 46], [27, 44]], 'w10l628s2p6': [[30, 14], [35, 16]], 'w10l628s2p7': [[38, 32], [43, 30]], 'w10l628s2p8': [[86, 12], [81, 14]], 'w10l628s2p9': [[86, 48], [81, 46]], 'w10l628s2p10': [[68, 20], [74, 16]], 'w10l628s2p11': [[76, 38], [71, 36]]},
  {'w10l628s2b0': [[22, 46], [74, 16]]},[[22, 46], [74, 16], 'pass'],[74, 16, 4.2],
  [[40, 8, 8, 44], [56, 8, 8, 44]],[]),
 ('l6-36',2,'wing defence steer stop double: winger steered into the zoned wing channel and doubled at the touchline, press arrow the long diagonal to the trapped winger ringed in the corner',
  {'w10l636s2p0': [[90, 30], [85, 28]], 'w10l636s2p1': [[74, 28], [69, 30]], 'w10l636s2p2': [[78, 40], [73, 38]], 'w10l636s2p3': [[64, 20], [59, 22]], 'w10l636s2p4': [[56, 36], [51, 34]], 'w10l636s2p5': [[72, 50], [67, 48]], 'w10l636s2p6': [[16, 44], [21, 42]], 'w10l636s2p7': [[24, 20], [29, 22]], 'w10l636s2p8': [[36, 14], [41, 16]], 'w10l636s2p9': [[38, 34], [43, 32]], 'w10l636s2p10': [[50, 16], [55, 18]], 'w10l636s2p11': [[78, 44], [86, 50]]},
  {'w10l636s2b0': [[70, 40], [86, 50]]},[[56, 36], [86, 50], 'press'],[86, 50, 4.2],
  [[8, 38, 84, 16]],[[20, 38], [80, 38]]),
 ('l6-43',1,'after a loss tasks flip at once: nearest man counter-presses on the long diagonal to the new ball carrier ringed, both colour teams and wall team spread across the zoned field',
  {'us1': [[16, 16], [21, 18]], 'us2': [[24, 46], [29, 44]], 'us3': [[36, 20], [41, 22]], 'us4': [[30, 32], [35, 30]], 'third9': [[70, 14], [65, 16]], 'third10': [[84, 42], [79, 40]], 'third11': [[88, 22], [83, 24]], 'third12': [[72, 32], [67, 30]], 'them5': [[56, 38], [62, 34]], 'them6': [[52, 18], [47, 20]], 'them7': [[44, 44], [49, 42]], 'them8': [[60, 48], [55, 46]]},
  {'ball': [[48, 28], [62, 34]]},[[24, 46], [62, 34], 'press'],[62, 34, 4.2],
  [[12, 12, 76, 36]],[]),
 ('l6-45',0,'four mini goals, keep and collect: possession switched on the long diagonal away from the crowded side to the free man ringed by the far mini goal, four coned goals at the corners',
  {'fzl645s0p0': [[20, 16], [25, 18]], 'fzl645s0p1': [[24, 44], [29, 42]], 'fzl645s0p2': [[36, 24], [41, 26]], 'fzl645s0p3': [[30, 34], [35, 32]], 'fzl645s0p4': [[58, 16], [53, 18]], 'fzl645s0p5': [[66, 42], [61, 40]], 'fzl645s0p6': [[76, 20], [84, 14]], 'fzl645s0p7': [[60, 32], [55, 30]], 'fzl645s0p8': [[44, 36], [49, 34]], 'fzl645s0p9': [[48, 20], [43, 22]], 'fzl645s0p10': [[40, 46], [45, 44]], 'fzl645s0p11': [[70, 26], [65, 28]]},
  {'fzl645s0b0': [[24, 44], [84, 14]]},[[24, 44], [84, 14], 'pass'],[84, 14, 4.2],
  [[14, 10, 72, 40]],[[8, 12], [8, 20], [92, 12], [92, 20], [8, 40], [8, 48], [92, 40], [92, 48]]),
 ('l2-20',0,'sweeper wakes the forwards: sweeper behind the backs plays the one long pass through midfield to the centre-forward ringed, four forwards spread ahead of the two markers',
  {'w4l220s0p0': [[12, 30], [17, 28]], 'w4l220s0p1': [[26, 14], [31, 16]], 'w4l220s0p2': [[26, 46], [31, 44]], 'w4l220s0p3': [[38, 20], [43, 22]], 'w4l220s0p4': [[28, 30], [33, 28]], 'w4l220s0p5': [[72, 36], [80, 30]], 'w4l220s0p6': [[76, 12], [71, 14]], 'w4l220s0p7': [[76, 48], [71, 46]], 'w4l220s0p8': [[64, 42], [59, 40]], 'w4l220s0p9': [[56, 24], [51, 26]], 'w4l220s0p10': [[58, 38], [53, 36]]},
  {'w4l220s0b0': [[28, 30], [80, 30]]},[[28, 30], [80, 30], 'pass'],[80, 30, 4.2],
  [],[]),
 ('l4-127',3,'back-to-back goals, far overload: ball played past the coned back-to-back goals to the far-side overload man ringed, keepers at both ends, defenders drawn to the near side',
  {'w4l4127s3p0': [[16, 30], [21, 28]], 'w4l4127s3p1': [[86, 34], [81, 32]], 'w4l4127s3p2': [[28, 18], [33, 20]], 'w4l4127s3p3': [[34, 32], [39, 30]], 'w4l4127s3p4': [[24, 44], [29, 42]], 'w4l4127s3p5': [[74, 22], [82, 16]], 'w4l4127s3p6': [[68, 40], [63, 38]], 'w4l4127s3p7': [[76, 48], [71, 46]], 'w4l4127s3p8': [[62, 28], [57, 30]], 'w4l4127s3p9': [[58, 44], [53, 42]]},
  {'w4l4127s3b0': [[24, 44], [82, 16]]},[[24, 44], [82, 16], 'pass'],[82, 16, 4.2],
  [[12, 12, 76, 36]],[[48, 24], [48, 36], [52, 24], [52, 36]]),
 ('l4-132',0,'four-goal game: six passes worked across the field, then the shot on the long line into the open corner goal ringed between its cones, other three goals coned',
  {'w5l4132s0p0': [[24, 20], [29, 22]], 'w5l4132s0p1': [[38, 40], [43, 38]], 'w5l4132s0p2': [[56, 36], [51, 34]], 'w5l4132s0p3': [[66, 20], [61, 22]], 'w5l4132s0p4': [[46, 26], [51, 28]], 'w5l4132s0p5': [[52, 14], [47, 16]], 'w5l4132s0p6': [[34, 30], [39, 28]], 'w5l4132s0p7': [[70, 42], [65, 40]], 'w5l4132s0p8': [[78, 30], [73, 28]], 'w5l4132s0p9': [[60, 48], [55, 46]]},
  {'w5l4132s0b0': [[24, 20], [38, 40], [56, 36], [90, 14]]},[[56, 36], [90, 14], 'pass'],[90, 14, 4.2],
  [],[[8, 10], [8, 18], [92, 10], [92, 18], [8, 42], [8, 50], [92, 42], [92, 50]]),
 ('l4-138',3,'man-marking until the release: markers held man for man across the pitch, right central midfielder releases the forward on the long diagonal ringed beyond the press',
  {'w4l4138s3p0': [[12, 30], [17, 28]], 'w4l4138s3p1': [[26, 14], [31, 16]], 'w4l4138s3p2': [[26, 46], [31, 44]], 'w4l4138s3p3': [[38, 22], [43, 24]], 'w4l4138s3p4': [[38, 42], [43, 40]], 'w4l4138s3p5': [[42, 36], [47, 34]], 'w4l4138s3p6': [[54, 16], [49, 18]], 'w4l4138s3p7': [[54, 44], [49, 42]], 'w4l4138s3p8': [[76, 24], [84, 18]], 'w4l4138s3p9': [[30, 30], [35, 28]], 'w4l4138s3p10': [[48, 14], [53, 16]], 'w4l4138s3p11': [[48, 48], [43, 46]], 'w4l4138s3p12': [[62, 28], [57, 30]], 'w4l4138s3p13': [[64, 40], [59, 38]], 'w4l4138s3p14': [[70, 14], [65, 16]], 'w4l4138s3p15': [[72, 34], [67, 32]]},
  {'w4l4138s3b0': [[42, 36], [84, 18]]},[[42, 36], [84, 18], 'pass'],[84, 18, 4.2],
  [],[]),
 ('l4-141',0,'ends locked, middle duels: centre-backs and keeper held in the end zone, ball played into the middle zone to the unmarked central midfielder ringed in the 3v3',
  {'w6l4141s0p0': [[12, 30], [17, 28]], 'w6l4141s0p1': [[20, 16], [25, 18]], 'w6l4141s0p2': [[20, 44], [25, 42]], 'w6l4141s0p3': [[42, 20], [47, 22]], 'w6l4141s0p4': [[44, 36], [50, 30]], 'w6l4141s0p5': [[58, 42], [53, 40]], 'w6l4141s0p6': [[36, 30], [41, 28]], 'w6l4141s0p7': [[58, 18], [53, 20]], 'w6l4141s0p8': [[62, 34], [57, 32]], 'w6l4141s0p9': [[86, 30], [81, 28]]},
  {'w6l4141s0b0': [[20, 16], [50, 30]]},[[20, 16], [50, 30], 'pass'],[50, 30, 4.2],
  [[6, 12, 26, 36], [37, 12, 26, 36], [68, 12, 26, 36]],[]),
 ('l4-186',1,'wing wizards: ball played wide into the zoned wing channel, winger crosses on the long diagonal to the finisher ringed in the box, keeper and defenders spread',
  {'w6l4186s1p0': [[66, 10], [61, 12]], 'w6l4186s1p1': [[54, 42], [49, 40]], 'w6l4186s1p2': [[74, 40], [69, 38]], 'w6l4186s1p3': [[62, 28], [57, 30]], 'w6l4186s1p4': [[80, 20], [75, 22]], 'w6l4186s1p5': [[92, 44], [87, 42]], 'w6l4186s1p6': [[82, 30], [90, 36]], 'w6l4186s1p7': [[44, 18], [49, 20]]},
  {'w6l4186s1b0': [[66, 10], [90, 36]]},[[66, 10], [90, 36], 'pass'],[90, 36, 4.2],
  [[36, 6, 40, 14], [76, 20, 20, 24]],[]),
 ('l4-27',2,'four goals, one always open: carrier dribbles the long diagonal to the open corner goal ringed between its cones, partner central, two defenders guarding the other goals',
  {'m7us3ul': [[44, 42], [88, 14]], 'g9us3um': [[60, 30], [55, 28]], 'g4them3un': [[52, 18], [57, 20]], 'g6them3uo': [[70, 44], [65, 42]]},
  {'b3up': [[44, 42], [88, 14]]},[[44, 42], [88, 14], 'run'],[88, 14, 4.2],
  [[16, 12, 68, 36]],[[8, 10], [8, 18], [92, 10], [92, 18], [8, 42], [8, 50], [92, 42], [92, 50]]),
 ('l6-30',2,'patient, then dribble at the gap: chain held in depth bands, carrier waits then dribbles the long diagonal through the gap in the chain and is ringed beyond it',
  {'w10l630s2p0': [[52, 12], [57, 14]], 'w10l630s2p1': [[54, 24], [49, 26]], 'w10l630s2p2': [[54, 38], [49, 36]], 'w10l630s2p3': [[52, 48], [47, 46]], 'w10l630s2p4': [[14, 30], [19, 28]], 'w10l630s2p5': [[24, 14], [29, 16]], 'w10l630s2p6': [[22, 48], [27, 46]], 'w10l630s2p7': [[30, 44], [72, 24]], 'w10l630s2p8': [[86, 14], [81, 16]], 'w10l630s2p9': [[86, 46], [81, 44]], 'w10l630s2p10': [[76, 36], [71, 34]], 'w10l630s2p11': [[68, 48], [63, 46]]},
  {'w10l630s2b0': [[30, 44], [72, 24]]},[[30, 44], [72, 24], 'run'],[72, 24, 4.2],
  [[48, 8, 10, 44], [62, 8, 10, 44]],[]),
 ('l7-16',1,'extra defender intercepts the switch and breaks: switch cut out in the middle third, interceptor breaks on the long diagonal into the far third ringed, three teams spread',
  {'w5l716s1p0': [[22, 16], [27, 18]], 'w5l716s1p1': [[22, 44], [27, 42]], 'w5l716s1p2': [[34, 22], [39, 24]], 'w5l716s1p3': [[34, 40], [39, 38]], 'w5l716s1p4': [[28, 30], [33, 28]], 'w5l716s1p5': [[40, 34], [45, 32]], 'w5l716s1p6': [[42, 18], [47, 20]], 'w5l716s1p7': [[12, 30], [17, 28]], 'w5l716s1p8': [[64, 14], [59, 16]], 'w5l716s1p9': [[64, 46], [59, 44]], 'w5l716s1p10': [[90, 30], [85, 28]], 'w5l716s1p11': [[74, 22], [69, 24]], 'w5l716s1p12': [[46, 30], [86, 42]]},
  {'w5l716s1b0': [[34, 22], [46, 30], [86, 42]]},[[46, 30], [86, 42], 'run'],[86, 42, 4.2],
  [[6, 13, 28, 34], [36, 13, 28, 34], [66, 13, 28, 34]],[]),
]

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
    assert len(cones) == len([x for x in old_ents if x["type"] == "cone"]), \
        "cone count preserved"
    ents = labels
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
    frag = {"lane": "visuals-quality2",
            "rule": "quality-weakest remaining q>=8 plus q=7 scenes recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts and labels preserved, no arrow-stretching",
            "scenes": []}
    for lid, i, why, paths, balls, arrow, ring, zones, cones in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        old = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        new = redesigned(old, paths, balls, arrow, ring, zones, cones)
        if old == new:
            continue  # already applied (idempotent re-run)
        assert not scene_fails(old, cap), (lid, i, "strict must already pass")
        assert quality_weak(old) >= 7, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        assert quality_weak(new) < quality_weak(old), \
            (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality2-recompose",
                               "why": why,
                               "quality_before": quality_weak(old),
                               "quality_after": quality_weak(new),
                               "entities": new})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = weak = weak7 = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            ents = e["anim"]["entities"]
            arrowless += not [x for x in ents if x["type"] == "arrow"]
            weak += quality_weak(ents) >= 8
            weak7 += quality_weak(ents) >= 7
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless, weak, weak7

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
    note = (" Quality2 recompose (2026-12-30): 18 quality-weakest scenes "
            "(remaining q>=8 plus q=7 pool) recomposed, one semantic huge "
            "arrow and ringed focal each; format counts preserved, no "
            "arrow-stretching.")
    if "Quality2 recompose" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]}; "
          f"quality-weak q>=8 {before[3]}/{before[1]} -> {after[3]}/{after[1]}; "
          f"q>=7 {before[4]}/{before[1]} -> {after[4]}/{after[1]}")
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
            root / "content/lesson-visuals/fragments/visuals-quality2-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
