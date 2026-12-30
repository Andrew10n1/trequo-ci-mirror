#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 1 (2026-12-30).

Base main a715ac80fce04258a4bceeb1ef9961bc89fb9631 (tree
c5522a2ee7867c9763d0e1b0d7f0b1a7f8bd0ca3): strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0 (verified live on exact-head scene-pitch.json
7959626 B + curriculum.json 19822199 B). Strict presence is
not quality: median longest arrow is only 24.1 units on a
100-wide pitch and 644/1777 scenes have longest arrow <20.

Sample-judge method: every scene scored with a quality-weak
rubric (barely-huge arrow, competing arrows, entity/player
crowding, ring detached from arrow, tight spacing, edge
clipping, zone clutter/area, static median movement), the
24 weakest distinct lessons rendered and inspected against
a 12-scene stratified control sample. Weakest scenes read
cramped/clustered with a tiny arrow and overlapping ring;
control scenes read sparse with one huge arrow. 25/1777
scenes score q>=8; this batch recomposes 16 of them.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count and verdict labels
are preserved per scene (training formats keep their
numbers: 6v6, 8v6 funnel, 4v4+3, four rooms, twenty-zone
grid, three groups of four). Each scene is recomposed
wholesale across the full pitch so the ONE huge arrow is
the caption action (counter end-to-end, switch around the
block, overload-to-isolate switch, cross defended and
second ball exited, square becoming diamond), ring on the
focal figure at the arrow head, quiet supporting figures,
every player moves >=4.0 units. Ball-less scene stays
ball-less. Entities carry no colour; renderer owns gold
#E3C078 on deep violet #201438, exactly the existing 2
board styles, no Tifo assets.

Expected on base: strict 1777/1777 -> 1777/1777 (no
regression, denominator never shrunk), arrowless 0 -> 0,
quality-weak q>=8 scenes 25/1777 -> 9/1777, batch q sum
134 -> 52. Quality rubric is an internal authoring
measure, not 20/20 quality and not an owner score.

Usage:
  visuals-quality1.py fragment [--root .] [--out f.json]
  visuals-quality1.py apply    [--root .]  # integrator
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
# balls{ball_id:path} or None, arrow, ring, zones, cones
HAND = [
 ('p-57',0,'around the deep block, never through it: one huge switch across the front of the zoned block from the bottom wide man to the top wide man, ringed at the far corner, block held inside its zone',
  {'us2': [[64,10],[68,12]], 'us4': [[44,22],[48,26]],
   'us5': [[44,38],[48,34]], 'us3': [[52,52],[56,50]],
   'them4': [[84,20],[88,22]], 'them5': [[84,40],[88,38]],
   'them2': [[80,14],[84,16]], 'them3': [[80,46],[84,44]],
   'them6': [[76,26],[80,28]], 'them8': [[76,34],[80,32]]},
  {'ball': [[52,52],[68,12]]},[[52,52],[68,12],'pass'],[68,12,4.2],
  [[72,10,20,40]],[]),
 ('l4-180',2,'keep ball 1-2-3: six carriers each with a ball spread across the three bands, focal carrier dribbles the long diagonal out of the defender reach and is ringed clear, lone defender left behind',
  {'fzl4180s2p0': [[18,44],[72,16]], 'fzl4180s2p1': [[30,16],[38,22]],
   'fzl4180s2p2': [[44,42],[52,36]], 'fzl4180s2p3': [[58,14],[60,24]],
   'fzl4180s2p4': [[84,34],[78,40]], 'fzl4180s2p5': [[62,48],[70,44]],
   'fzl4180s2p6': [[14,30],[34,38]]},
  {'fzl4180s2b0': [[18,44],[72,16]], 'fzl4180s2b1': [[30,16],[38,22]],
   'fzl4180s2b2': [[44,42],[52,36]], 'fzl4180s2b3': [[58,14],[60,24]],
   'fzl4180s2b4': [[84,34],[78,40]], 'fzl4180s2b5': [[62,48],[70,44]]},
  [[18,44],[72,16],'run'],[72,16,4.2],
  [[6,12,26,36],[36,12,26,36],[66,12,26,36]],[]),
 ('l6-50',0,'funnel field 8 against 6 opening through the centre-backs: keeper plays the long diagonal to the split centre-back ringed wide, funnel cones narrow toward the six pressers',
  {'fzl650s0p0': [[12,30],[20,30]], 'fzl650s0p1': [[30,20],[38,14]],
   'fzl650s0p2': [[30,40],[38,46]], 'fzl650s0p3': [[46,12],[54,14]],
   'fzl650s0p4': [[46,48],[54,46]], 'fzl650s0p5': [[52,26],[60,24]],
   'fzl650s0p6': [[52,34],[60,36]], 'fzl650s0p7': [[66,30],[74,30]],
   'fzl650s0p8': [[86,14],[80,18]], 'fzl650s0p9': [[88,26],[82,28]],
   'fzl650s0p10': [[88,36],[82,34]], 'fzl650s0p11': [[86,48],[80,44]],
   'fzl650s0p12': [[74,20],[68,22]], 'fzl650s0p13': [[74,42],[68,40]]},
  {'fzl650s0b0': [[12,30],[38,14]]},[[12,30],[38,14],'pass'],[38,14,4.2],
  [[10,10,72,40]],[[24,10],[24,50],[48,14],[48,46],[72,18],[72,42]]),
 ('l6-50',2,'funnel counter on the big goal: the defence wins it and counters the full length of the funnel to the big goal, ringed at the goal end, support and retreat spread behind',
  {'fzl650s2p0': [[14,30],[20,26]], 'fzl650s2p1': [[28,18],[34,22]],
   'fzl650s2p2': [[28,42],[34,38]], 'fzl650s2p3': [[42,14],[48,18]],
   'fzl650s2p4': [[42,46],[48,42]], 'fzl650s2p5': [[50,26],[56,22]],
   'fzl650s2p6': [[50,36],[56,40]], 'fzl650s2p7': [[62,30],[68,34]],
   'fzl650s2p8': [[84,14],[78,18]], 'fzl650s2p9': [[86,26],[80,24]],
   'fzl650s2p10': [[86,36],[80,38]], 'fzl650s2p11': [[84,48],[78,44]],
   'fzl650s2p12': [[72,24],[34,28]], 'fzl650s2p13': [[72,42],[66,38]]},
  {'fzl650s2b0': [[72,24],[18,30]]},[[72,24],[18,30],'pass'],[18,30,4.2],
  [],[[24,10],[24,50],[48,14],[48,46],[72,18],[72,42]]),
 ('l4-148',1,'centre-circle 4v4 plus three midfielders: one-touch pass played out of the crowded circle to the far midfielder ringed wide, ten passes earn the point',
  {'w5l4148s1p0': [[42,24],[46,28]], 'w5l4148s1p1': [[50,18],[54,22]],
   'w5l4148s1p2': [[40,38],[46,40]], 'w5l4148s1p3': [[58,40],[62,36]],
   'w5l4148s1p4': [[48,30],[44,34]], 'w5l4148s1p5': [[58,24],[62,28]],
   'w5l4148s1p6': [[52,44],[48,46]], 'w5l4148s1p7': [[64,32],[68,30]],
   'w5l4148s1p8': [[16,30],[22,26]], 'w5l4148s1p9': [[80,26],[88,30]],
   'w5l4148s1p10': [[50,54],[56,52]]},
  {'w5l4148s1b0': [[42,24],[88,30]]},[[42,24],[88,30],'pass'],[88,30,4.2],
  [[32,12,36,36]],[]),
 ('l4-186',0,'goals versus passes: six keepers spread in a wide hexagon around four hunters, ball switched on the long diagonal across the hunters to the far keeper ringed, corner goals zoned small',
  {'w6l4186s0p0': [[22,18],[28,14]], 'w6l4186s0p1': [[50,12],[56,16]],
   'w6l4186s0p2': [[78,18],[72,22]], 'w6l4186s0p3': [[72,40],[78,44]],
   'w6l4186s0p4': [[50,48],[44,44]], 'w6l4186s0p5': [[22,42],[28,46]],
   'w6l4186s0p6': [[42,28],[46,24]], 'w6l4186s0p7': [[58,28],[54,24]],
   'w6l4186s0p8': [[46,38],[42,34]], 'w6l4186s0p9': [[54,38],[58,34]]},
  {'w6l4186s0b0': [[22,18],[50,12],[78,44]]},
  [[22,18],[78,44],'pass'],[78,44,4.2],
  [[8,8,10,10],[82,8,10,10],[8,42,10,10],[82,42,10,10]],[]),
 ('l4-128',1,'6v6 transition: reds win it and counter end to end into the far end zone, focal carrier ringed in the zone, both sixes spread across the pitch behind the counter',
  {'fzl4128s1p0': [[18,16],[24,20]], 'fzl4128s1p1': [[16,32],[22,36]],
   'fzl4128s1p2': [[18,48],[24,44]], 'fzl4128s1p3': [[36,22],[42,26]],
   'fzl4128s1p4': [[36,42],[42,38]], 'fzl4128s1p5': [[52,32],[58,28]],
   'fzl4128s1p6': [[64,16],[58,20]], 'fzl4128s1p7': [[30,30],[86,30]],
   'fzl4128s1p8': [[64,48],[58,44]], 'fzl4128s1p9': [[78,18],[72,22]],
   'fzl4128s1p10': [[78,44],[72,40]], 'fzl4128s1p11': [[48,14],[54,18]]},
  {'fzl4128s1b0': [[30,30],[86,30]]},[[30,30],[86,30],'run'],[86,30,4.2],
  [[4,10,16,40],[80,10,16,40]],[]),
 ('l6-36',1,'wing sector: outside or one-two with the six, ball played on the long diagonal out to the wide man ringed in the wing channel, six supporting inside, sector zoned as the channel',
  {'w10l636s1p0': [[88,32],[82,36]], 'w10l636s1p1': [[76,28],[70,32]],
   'w10l636s1p2': [[76,42],[70,38]], 'w10l636s1p3': [[52,24],[46,28]],
   'w10l636s1p4': [[62,36],[56,32]], 'w10l636s1p5': [[44,14],[38,18]],
   'w10l636s1p6': [[28,44],[36,40]], 'w10l636s1p7': [[20,20],[26,16]],
   'w10l636s1p8': [[34,36],[40,32]], 'w10l636s1p9': [[42,46],[48,42]],
   'w10l636s1p10': [[56,16],[62,12]], 'w10l636s1p11': [[64,18],[72,14]]},
  {'w10l636s1b0': [[34,36],[72,14]]},[[34,36],[72,14],'pass'],[72,14,4.2],
  [[8,6,84,18]],[[20,24],[76,24]]),
 ('l6-8',1,'doppelspielrecht four rooms: one ball moved from the first room on the long diagonal to the far room, receiver ringed there, few touches, rooms spread across the whole pitch',
  {'m4us1oz': [[18,16],[24,20]], 'm5us1p0': [[18,44],[24,40]],
   'm6us1p1': [[34,14],[40,18]], 'm8us1p2': [[36,24],[42,20]],
   'm2them1p3': [[28,30],[34,34]], 'm3them1p4': [[58,30],[64,34]],
   'm9us1p5': [[74,16],[80,20]], 'm10us1p6': [[76,40],[82,44]]},
  {'b1p7': [[36,24],[82,44]]},[[36,24],[82,44],'pass'],[82,44,4.2],
  [[6,8,42,20],[52,8,42,20],[6,34,42,20],[52,34,42,20]],[]),
 ('l2-26',0,'twenty-zone grid: grid spread across the full pitch, ball passed across four zones to the ringed receiver in a free cell, never more than three in a line',
  {'w3l226s0p0': [[20,14],[26,18]], 'w3l226s0p1': [[44,14],[50,18]],
   'w3l226s0p2': [[68,14],[74,18]], 'w3l226s0p3': [[58,40],[66,44]],
   'w3l226s0p4': [[52,30],[58,26]], 'w3l226s0p5': [[24,46],[30,42]],
   'w3l226s0p6': [[76,46],[82,42]]},
  {'w3l226s0b0': [[20,14],[66,44]]},[[20,14],[66,44],'pass'],[66,44,4.2],
  [[10,6,80,48],[26,6,0.4,48],[42,6,0.4,48],[58,6,0.4,48],
   [74,6,0.4,48],[10,18,80,0.4],[10,30,80,0.4],[10,42,80,0.4]],[]),
 ('l7-21',2,'defend the cross then win the second ball: cross comes into the zoned box, defender clears the second ball on the long diagonal out to the neutral ringed wide',
  {'w6l721s2p0': [[18,14],[24,18]], 'w6l721s2p1': [[34,12],[40,16]],
   'w6l721s2p2': [[18,46],[24,42]], 'w6l721s2p3': [[36,50],[30,46]],
   'w6l721s2p4': [[84,12],[78,16]], 'w6l721s2p5': [[62,24],[56,28]],
   'w6l721s2p6': [[68,34],[62,38]], 'w6l721s2p7': [[76,42],[70,46]],
   'w6l721s2p8': [[72,22],[66,26]], 'w6l721s2p9': [[80,34],[74,38]]},
  {'w6l721s2b0': [[84,12],[64,30],[30,46]]},
  [[64,30],[30,46],'pass'],[30,46,4.2],
  [[56,16,34,28]],[]),
 ('l6-47',2,'changing the target space: 6 against 4 in field one, focal runner breaks into field two past the two waiting defenders and is ringed in the next field',
  {'w7l647s2p0': [[16,18],[22,22]], 'w7l647s2p1': [[16,42],[22,38]],
   'w7l647s2p2': [[30,14],[36,18]], 'w7l647s2p3': [[38,30],[44,26]],
   'w7l647s2p4': [[30,46],[36,42]], 'w7l647s2p5': [[48,42],[82,44]],
   'w7l647s2p6': [[28,28],[34,32]], 'w7l647s2p7': [[42,40],[48,36]],
   'w7l647s2p8': [[44,16],[50,20]], 'w7l647s2p9': [[24,34],[30,38]],
   'w7l647s2p10': [[74,20],[80,24]], 'w7l647s2p11': [[74,34],[68,38]]},
  {'w7l647s2b0': [[48,42],[82,44]]},[[48,42],[82,44],'run'],[82,44,4.2],
  [[6,10,52,40],[66,10,28,40]],[]),
 ('l6-45',1,'after a win the defence shoots at once: winner drives the shot on the long line into the right mini goal ringed between its cones, other mini goals coned at the edges',
  {'fzl645s1p0': [[20,16],[26,20]], 'fzl645s1p1': [[28,42],[34,38]],
   'fzl645s1p2': [[40,18],[46,22]], 'fzl645s1p3': [[24,30],[30,34]],
   'fzl645s1p4': [[62,14],[68,18]], 'fzl645s1p5': [[74,44],[68,40]],
   'fzl645s1p6': [[82,20],[76,24]], 'fzl645s1p7': [[66,34],[72,38]],
   'fzl645s1p8': [[46,28],[40,32]], 'fzl645s1p9': [[52,40],[46,36]],
   'fzl645s1p10': [[36,34],[42,38]], 'fzl645s1p11': [[52,26],[62,30]]},
  {'fzl645s1b0': [[58,30],[90,30]]},[[58,30],[90,30],'pass'],[90,30,4.2],
  [],[[44,8],[56,8],[44,52],[56,52],[8,24],[8,36],[92,24],[92,36]]),
 ('l2-7',3,'square becomes diamond: midfield square opens into a diamond in its zone, ten drops to the diamond tip ringed, four forwards spread ahead, ball-less stays ball-less',
  {'g1us0qj': [[12,30],[16,30]], 'g2us0qk': [[30,24],[34,26]],
   'g3us0ql': [[30,36],[34,34]], 'g4us0qm': [[28,14],[32,16]],
   'g5us0qn': [[28,46],[32,44]], 'm6us0qo': [[46,22],[54,18]],
   'm8us0qp': [[46,38],[54,42]], 'g7us0qq': [[84,14],[88,16]],
   'g9us0qr': [[82,24],[86,26]], 'g10us0qs': [[78,38],[70,30]],
   'g11us0qt': [[84,46],[88,44]]},
  None,[[38,30],[70,30],'run'],[70,30,4.2],
  [[42,12,36,36]],[]),
 ('l3-2',0,'overload to isolate: numbers overload the zoned left side and draw the defence in, ball switched on the long diagonal to the isolated man ringed far right',
  {'w6l32s0p0': [[22,30],[28,26]], 'w6l32s0p1': [[30,20],[36,24]],
   'w6l32s0p2': [[30,40],[36,36]], 'w6l32s0p3': [[38,30],[44,30]],
   'w6l32s0p4': [[16,30],[22,34]], 'w6l32s0p5': [[34,34],[40,38]],
   'w6l32s0p6': [[40,22],[46,26]], 'w6l32s0p7': [[44,40],[50,36]],
   'w6l32s0p8': [[48,28],[54,24]], 'w6l32s0p9': [[52,12],[58,16]],
   'w6l32s0p10': [[52,48],[58,44]], 'w6l32s0p11': [[80,14],[86,18]]},
  {'w6l32s0b0': [[38,30],[86,18]]},[[38,30],[86,18],'pass'],[86,18,4.2],
  [[14,14,32,32]],[[14,14],[14,46],[46,14],[46,46]]),
 ('l6-39',0,'three groups in three thirds: ball played into depth on the long diagonal from the first third to the far group ringed in the third third, groups of four held in their thirds',
  {'w7l639s0p0': [[16,20],[22,24]], 'w7l639s0p1': [[16,40],[22,36]],
   'w7l639s0p2': [[26,28],[32,24]], 'w7l639s0p3': [[26,44],[32,40]],
   'w7l639s0p4': [[44,18],[50,22]], 'w7l639s0p5': [[44,42],[50,38]],
   'w7l639s0p6': [[56,28],[62,24]], 'w7l639s0p7': [[56,44],[62,40]],
   'w7l639s0p8': [[72,14],[76,16]], 'w7l639s0p9': [[72,42],[78,38]],
   'w7l639s0p10': [[78,28],[84,24]], 'w7l639s0p11': [[84,44],[90,40]]},
  {'w7l639s0b0': [[16,20],[84,24]]},[[16,20],[84,24],'pass'],[84,24,4.2],
  [[4,10,29,40],[35,10,29,40],[67,10,29,40]],[]),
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
    frag = {"lane": "visuals-quality1",
            "rule": "quality-weakest q>=8 scenes recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts and labels preserved, no arrow-stretching",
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
        assert quality_weak(old) >= 8, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        assert quality_weak(new) < quality_weak(old), \
            (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality1-recompose",
                               "why": why,
                               "quality_before": quality_weak(old),
                               "quality_after": quality_weak(new),
                               "entities": new})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = weak = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            ents = e["anim"]["entities"]
            arrowless += not [x for x in ents if x["type"] == "arrow"]
            weak += quality_weak(ents) >= 8
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless, weak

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
    note = (" Quality1 recompose (2026-12-30): 16 quality-weakest scenes "
            "recomposed, one semantic huge arrow and ringed focal each; "
            "format counts preserved, no arrow-stretching.")
    if "Quality1 recompose" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]};"
          f" quality-weak q>=8 {before[3]}/{before[1]} -> {after[3]}/{after[1]}")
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
            root / "content/lesson-visuals/fragments/visuals-quality1-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
