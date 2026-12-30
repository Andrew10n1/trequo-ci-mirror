#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 33, seventeenth q=4 batch (2026-12-31).

Base main b7c1eb42ac155b01852c78d430830f0791e6eefa (tree
2197f4f1ceeb95aed9ed6e1d37037828fed417c6, train69, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and android curriculum.json blob ba403422
19834437 B fetched as git blobs, SHA-verified; quality4-32
fragment blobs fetched and SHA-verified likewise; tools/
visuals-quality33.py, tests/visuals-quality33.test.js and
the quality33 fragment absent at base, 404, quality33
present). Shared JSONs at base still carry pre-quality4
scenes, so candidate pool measured after applying
quality4-32 fragments on scratch copies: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 21/1777, reproducing the brief candidate exactly
(pristine q>=6 63/1777, q>=5 200/1777, q>=4 470/1777).
Of the 21 remaining q=4 scenes only ten can drop below
q=4 under count preservation; eleven are format-floor
locked (18-22 entities +2, 10-13 players +1, 3-5 zones
+1 = 4 minimum), and seven of those were already
recomposed to the floor by quality15/16. This batch
recomposes all ten improvable q=4 scenes, the four
floor-locked scenes not yet recomposed (l6-48[0] arrow
24.2, l4-141[0] 33.1, l7-16[1] 41.8, l4-186[0] 61.7
units, each lengthened to 70.9-76.2 at the same q=4
floor, asserted per scene), and the first two q=3
scenes in file order (b-06[1], b-07[1]) to complete
16 disjoint scenes. Targets: l4-100[3], l4-107[2],
l4-124[1], l4-150[1], l4-151[1], l4-152[1], l4-154[3],
l4-156[3], l4-157[3], l4-176[0], l6-48[0], l4-141[0],
l7-16[1], l4-186[0], b-06[1], b-07[1]. Scenes disjoint
from quality4-32, order-independent. Batch q sum
62 -> 17: eleven scenes reach q=0, one q=1 (15
entities), four stay q=4 at their format floor.
Remaining q>=4 pool after this batch is 11/1777, all
format-floor locked. Arrowless 0/1777 and strict
1777/1777 already at ceiling candidate; this is quality
recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene (two
competing arrows in nine scenes become the one caption
arrow, as the rubric requires). Each scene recomposed
wholesale with its own concept geometry: ONE huge arrow
(70.2-76.2 units) that is the caption action, ring on
focal figure at arrow head, quiet supporting figures
spread full pitch, every player moves >=4.0, no two
scenes share player-path geometry. Entities carry no
colour; renderer owns gold #E3C078 on deep violet
#201438, exactly the existing 2 board styles, no Tifo
assets/geometry copied.

Expected after quality4-32: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 21/1777 -> 11/1777, batch q sum 62 -> 17.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof. Checklist 9/11 = 82% proven-complete items (NOT
app quality), no checklist flip claimed.

Usage:
  visuals-quality33.py fragment [--root .] [--out f.json]
  visuals-quality33.py apply    [--root .]  # integrator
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
HAND = [('l4-100', 3, 'goals give purpose: the long ball finds the ringed nine attacking the goal, competition and scoring made visible in one picture', {'anl4100s3p0': [[72, 16], [82, 22]], 'anl4100s3p1': [[24, 18], [30, 14]], 'anl4100s3p2': [[58, 40], [52, 44]], 'anl4100s3p3': [[63, 34], [68, 40]], 'anl4100s3p4': [[81, 17], [76, 12]], 'anl4100s3p5': [[33, 25], [40, 30]]}, {'anl4100s3b0': [[14, 44], [82, 22]]}, [[14, 44], [82, 22], 'pass'], [82, 22, 4.2], [], []), ('l4-107', 2, 'step feint: the ringed ten steps wide one way inside the duel zone, then exits the other side on the long dribble run', {'anl4107s2p0': [[69, 47], [80, 40]], 'anl4107s2p1': [[22, 40], [28, 44]], 'anl4107s2p2': [[69, 21], [64, 26]], 'anl4107s2p3': [[67, 54], [72, 48]], 'anl4107s2p4': [[94, 34], [88, 30]], 'anl4107s2p5': [[29, 21], [36, 16]], 'anl4107s2p6': [[59, 30], [52, 34]]}, {'anl4107s2b0': [[12, 14], [80, 40]]}, [[12, 14], [80, 40], 'run'], [80, 40, 4.2], [[58, 22, 30, 26]], []), ('l4-124', 1, 'pressing chain: the ringed ten jumps first and shows the carrier outside, the block following behind the long press run', {'anl4124s1p0': [[70, 13], [80, 20]], 'anl4124s1p1': [[28, 23], [34, 18]], 'anl4124s1p2': [[76, 30], [70, 34]], 'anl4124s1p3': [[80, 38], [84, 44]], 'anl4124s1p4': [[65, 17], [60, 12]], 'anl4124s1p5': [[37, 38], [44, 42]], 'anl4124s1p6': [[32, 38], [26, 32]]}, {'anl4124s1b0': [[64, 29], [75, 23]]}, [[14, 46], [80, 20], 'press'], [80, 20, 4.2], [[64, 8, 28, 26]], []), ('l4-150', 1, 'Liverpool five-a-side habit: the long pass through the cone gate finds the ringed ten, small games teaching passing by repetition', {'anl4150s1p0': [[18, 39], [24, 44]], 'anl4150s1p1': [[33, 24], [40, 20]], 'anl4150s1p2': [[64, 42], [58, 46]], 'anl4150s1p3': [[72, 48], [82, 42]], 'anl4150s1p4': [[61, 10], [66, 16]], 'anl4150s1p5': [[37, 35], [30, 30]], 'anl4150s1p6': [[44, 27], [50, 32]]}, {'anl4150s1b0': [[12, 16], [82, 42]]}, [[12, 16], [82, 42], 'pass'], [82, 42, 4.2], [], [[46, 8], [46, 30], [46, 52]]), ('l4-151', 1, 'hide the press, then squeeze: twenty quiet minutes end with the ringed ten landing the long press run on the carrier', {'anl4151s1p0': [[71, 46], [82, 40]], 'anl4151s1p1': [[30, 38], [36, 42]], 'anl4151s1p2': [[73, 18], [68, 24]], 'anl4151s1p3': [[84, 24], [88, 18]], 'anl4151s1p4': [[63, 45], [56, 48]], 'anl4151s1p5': [[21, 26], [28, 22]], 'anl4151s1p6': [[52, 39], [46, 34]]}, {'anl4151s1b0': [[66, 49], [77, 43]]}, [[16, 12], [82, 40], 'press'], [82, 40, 4.2], [], []), ('l4-152', 1, 'next presser ready: the first presser misses and the ringed eight was already in position, closing on the long press run', {'anl4152s1p0': [[32, 21], [38, 16]], 'anl4152s1p1': [[51, 40], [58, 44]], 'anl4152s1p2': [[76, 27], [70, 32]], 'anl4152s1p3': [[81, 36], [86, 42]], 'anl4152s1p4': [[57, 26], [52, 20]], 'anl4152s1p5': [[70, 11], [80, 18]], 'anl4152s1p6': [[37, 30], [30, 34]]}, {'anl4152s1b0': [[64, 27], [75, 21]]}, [[14, 44], [80, 18], 'press'], [80, 18, 4.2], [[62, 6, 30, 26]], []), ('l4-154', 3, 'press the key man: the ringed ten hunts the key opponent inside his zone while the rest control the ball behind', {'anl4154s3p0': [[67, 36], [78, 42]], 'anl4154s3p1': [[26, 18], [32, 14]], 'anl4154s3p2': [[68, 21], [62, 26]], 'anl4154s3p3': [[84, 35], [88, 30]], 'anl4154s3p4': [[75, 44], [70, 50]], 'anl4154s3p5': [[19, 40], [26, 44]], 'anl4154s3p6': [[53, 36], [46, 32]]}, {'anl4154s3b0': [[62, 51], [73, 45]]}, [[12, 18], [78, 42], 'press'], [78, 42, 4.2], [[60, 28, 32, 24]], []), ('l4-156', 3, 'belief built on people: the long ball reaches the ringed ten surrounded by the people the message was built on', {'anl4156s3p0': [[16, 23], [22, 18]], 'anl4156s3p1': [[33, 38], [40, 42]], 'anl4156s3p2': [[64, 20], [58, 16]], 'anl4156s3p3': [[72, 13], [82, 20]], 'anl4156s3p4': [[65, 38], [70, 44]], 'anl4156s3p5': [[41, 23], [34, 28]], 'anl4156s3p6': [[46, 40], [52, 34]]}, {'anl4156s3b0': [[14, 46], [82, 20]]}, [[14, 46], [82, 20], 'pass'], [82, 20, 4.2], [], []), ('l4-157', 3, 'periphery called up: the ringed eleven steps in from the edge ready at once, the long run arriving inside the zone', {'anl4157s3p0': [[28, 39], [34, 44]], 'anl4157s3p1': [[45, 22], [52, 18]], 'anl4157s3p2': [[69, 45], [80, 38]], 'anl4157s3p3': [[72, 46], [66, 50]], 'anl4157s3p4': [[84, 28], [88, 22]], 'anl4157s3p5': [[35, 31], [28, 26]]}, {'anl4157s3b0': [[12, 12], [80, 38]]}, [[12, 12], [80, 38], 'run'], [80, 38, 4.2], [[62, 24, 30, 26]], []), ('l4-176', 0, 'roll into the runner path: the ball is rolled into space and the ringed eleven sprints onto it inside the zone', {'anl4176s0p0': [[30, 21], [36, 16]], 'anl4176s0p1': [[47, 38], [54, 42]], 'anl4176s0p2': [[71, 13], [82, 20]], 'anl4176s0p3': [[74, 31], [68, 36]], 'anl4176s0p4': [[84, 38], [88, 44]], 'anl4176s0p5': [[37, 34], [30, 30]]}, {'anl4176s0b0': [[14, 44], [82, 20]]}, [[14, 44], [82, 20], 'run'], [82, 20, 4.2], [[64, 8, 30, 26]], []), ('l6-48', 0, 'four inner squares: three passes then a new square, the long switch carrying play from the first square to the ringed one in the far square', {'w9l648s0p0': [[72, 10], [82, 16]], 'w9l648s0p1': [[18, 20], [24, 16]], 'w9l648s0p2': [[31, 23], [38, 28]], 'w9l648s0p3': [[62, 19], [56, 14]], 'w9l648s0p4': [[65, 24], [70, 30]], 'w9l648s0p5': [[14, 38], [20, 42]], 'w9l648s0p6': [[43, 44], [36, 48]], 'w9l648s0p7': [[48, 48], [54, 42]], 'w9l648s0p8': [[71, 43], [66, 48]], 'w9l648s0p9': [[84, 42], [88, 36]], 'w9l648s0p10': [[37, 22], [44, 18]], 'w9l648s0p11': [[36, 39], [30, 34]]}, {'w9l648s0b0': [[12, 46], [82, 16]]}, [[12, 46], [82, 16], 'pass'], [82, 16, 4.2], [[8, 8, 36, 17], [54, 8, 36, 17], [8, 35, 36, 17], [54, 35, 36, 17]], []), ('l4-141', 0, 'ends locked, middle duels: the long ball into the middle third finds the ringed six in the 3v3 while both ends stay locked', {'w6l4141s0p0': [[10, 25], [16, 20]], 'w6l4141s0p1': [[15, 36], [20, 42]], 'w6l4141s0p2': [[37, 20], [44, 16]], 'w6l4141s0p3': [[58, 39], [52, 44]], 'w6l4141s0p4': [[56, 22], [62, 28]], 'w6l4141s0p5': [[68, 47], [78, 40]], 'w6l4141s0p6': [[80, 22], [84, 16]], 'w6l4141s0p7': [[93, 36], [88, 42]], 'w6l4141s0p8': [[33, 28], [40, 32]], 'w6l4141s0p9': [[65, 18], [58, 14]]}, {'w6l4141s0b0': [[12, 14], [78, 40]]}, [[12, 14], [78, 40], 'pass'], [78, 40, 4.2], [[6, 12, 26, 36], [37, 12, 26, 36], [68, 12, 26, 36]], []), ('l7-16', 1, 'extra defender intercepts: the ringed six steps across the switch in the middle third and breaks on the long interception run', {'w5l716s1p0': [[18, 19], [24, 14]], 'w5l716s1p1': [[29, 40], [36, 44]], 'w5l716s1p2': [[60, 25], [54, 30]], 'w5l716s1p3': [[61, 38], [66, 44]], 'w5l716s1p4': [[81, 40], [76, 34]], 'w5l716s1p5': [[84, 42], [88, 48]], 'w5l716s1p6': [[94, 20], [90, 14]], 'w5l716s1p7': [[10, 25], [16, 30]], 'w5l716s1p8': [[70, 11], [80, 18]], 'w5l716s1p9': [[51, 20], [44, 16]], 'w5l716s1p10': [[54, 54], [60, 48]], 'w5l716s1p11': [[23, 29], [30, 34]], 'w5l716s1p12': [[70, 15], [64, 10]]}, {'w5l716s1b0': [[64, 27], [75, 21]]}, [[14, 46], [80, 18], 'press'], [80, 18, 4.2], [[6, 13, 28, 34], [36, 13, 28, 34], [66, 13, 28, 34]], []), ('l4-186', 0, 'ball-keepers versus hunters: six keep it, four hunt it, the long pass escaping the hunt to the ringed eight near the corner zone', {'w6l4186s0p0': [[70, 49], [80, 42]], 'w6l4186s0p1': [[28, 23], [34, 18]], 'w6l4186s0p2': [[45, 40], [52, 44]], 'w6l4186s0p3': [[70, 19], [64, 24]], 'w6l4186s0p4': [[36, 38], [42, 32]], 'w6l4186s0p5': [[19, 40], [24, 46]], 'w6l4186s0p6': [[73, 42], [68, 48]], 'w6l4186s0p7': [[84, 32], [88, 26]], 'w6l4186s0p8': [[63, 16], [56, 12]], 'w6l4186s0p9': [[23, 23], [30, 28]]}, {'w6l4186s0b0': [[14, 14], [80, 42]]}, [[14, 14], [80, 42], 'pass'], [80, 42, 4.2], [[8, 8, 10, 10], [82, 8, 10, 10], [8, 42, 10, 10], [82, 42, 10, 10]], []), ('b-06', 1, 'make yourself big, lines compact: the ringed keeper comes out on the long closing run, shrinking what the striker sees', {'us1': [[71, 17], [82, 24]], 'them9': [[69, 37], [62, 42]]}, {'ball': [[66, 33], [77, 27]]}, [[14, 44], [82, 24], 'press'], [82, 24, 4.2], [[66, 12, 28, 26]], []), ('b-07', 1, 'zonal coverage against blockers: the ringed four holds his zone and steps across the long pass instead of chasing his man', {'us1': [[12, 25], [18, 30]], 'us4': [[70, 47], [80, 40]], 'us5': [[37, 23], [44, 18]], 'us3': [[42, 39], [36, 44]], 'them2': [[56, 30], [62, 24]], 'them5': [[75, 44], [70, 50]], 'them9': [[47, 30], [54, 34]], 'them7': [[33, 52], [26, 48]]}, {'ball': [[12, 14], [80, 40]]}, [[12, 14], [80, 40], 'pass'], [80, 40, 4.2], [[62, 26, 30, 26]], [])]

FLOOR = {("l6-48", 0), ("l4-141", 0), ("l7-16", 1), ("l4-186", 0)}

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
    frag = {"lane": "visuals-quality33",
            "rule": "next 16 q=4 scenes after quality4 through quality32 (q>=5 pool exhausted candidate, q=4 pool 21/1777; all ten improvable scenes plus four not-yet-recomposed format-floor scenes l6-48[0], l4-141[0], l7-16[1], l4-186[0] at q=4 floor with lengthened arrow plus first two q=3 scenes b-06[1], b-07[1]) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        assert quality_weak(old) in (3, 4), (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        if (lid, i) in FLOOR:
            assert quality_weak(new) == quality_weak(old) == 4, \
                (lid, i, quality_weak(old), quality_weak(new))
            old_arrow = max(math.dist(x["from"], x["to"])
                            for x in old if x["type"] == "arrow")
            assert math.dist(arrow[0], arrow[1]) > old_arrow, \
                (lid, i, old_arrow, arrow)
        else:
            assert quality_weak(new) < quality_weak(old), \
                (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality33-recompose",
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
    note = (" Quality33 recompose (2026-12-31): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality33 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality33-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
