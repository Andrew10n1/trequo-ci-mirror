"""Quality-weakest scene recomposition batch 43, tenth q=3 batch (2026-12-31).

Base main ca46bb3db6ee73e50e38ffceb9b087774aea6102 (tree
de4a6ced523aafc3c1cf001ea8010aeadf3dcd98, train80, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob 8233c067
7647229 B and android curriculum.json blob ca2b55ff
19534234 B fetched as git blobs, SHA-verified; quality4-42
fragment blobs (39) fetched and SHA-verified likewise;
tools/visuals-quality43.py, tests/visuals-quality43.test.js
and the quality43 fragment absent at base, 404;
tools/visuals-quality43.py present at base). Shared JSONs
at base already carry quality4-42 applied (note tail
Quality42), so candidate pool is the base itself: strict
1777/1777, arrowless 0/1777, q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777, q>=4 11/1777, q=3 137/1777, distribution
q0 942, q1 367, q2 320, q3 137, q4 11 (sum 1777),
reproducing the q42 candidate-after exactly. Touched by
quality4-42: 616 scenes, of which 47 still q=3 on format
floors; untouched q=3 pool 90/1777.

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
sixteen untouched q=3 scenes in file order (l4-83[1],
l4-93[0], l1-3[2], l4-92[3], l3-17[0], l4-56[0],
l6-18[1], l6-18[2], l4-136[0], l4-85[3], l4-97[0],
f-10[1], l3-18[1], l4-132[0], f-11[0], f-11[3]),
disjoint from quality4-42, order-independent. Twelve drop
to q=0, two to q=1 (l4-136[0] and l4-97[0]: 16 entities
preserved, ents>=15 format floor), one to q=2 (l4-93[0]:
19 entities preserved, ents>=18 format floor), one stays
q=3 on format floors (l4-132[0] 23 ents/10 players:
ents>=18 +2 and players>=10 +1, all other components 0;
recomposed with a far longer arrow, floor kept honestly,
no player deleted to game the rubric). Batch q sum
48 -> 7. Arrowless 0/1777 and strict 1777/1777 already
at ceiling; quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count,
arc count and verdict labels EN/DE preserved per
scene. Each scene recomposed wholesale with its own
concept geometry: ONE huge arrow that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after: strict 1777/1777 -> 1777/1777 (denominator
never shrunk), arrowless 0 -> 0, q>=7 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777, q>=4
11/1777 -> 11/1777 (floor-locked), q=3 137/1777 ->
122/1777, batch q sum 48 -> 7. Internal authoring
rubric, not 20/20, not owner score; candidate-unproven
until integrator apply + exact-head proof. Checklist
9/11 = 82% proven-complete items (NOT app quality), no
checklist flip claimed. Deadline 2027-01-10.

Usage:
  visuals-quality43.py fragment [--root .] [--out f.json]
  visuals-quality43.py apply    [--root .]  # integrator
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
HAND = [['l4-83', 1, 'one-two round the middle-man in square eight: the long return pass travels round the ringed eight while the central player rotates out', {'w4l483s1p0': [[24.0, 42.0], [18, 42]], 'w4l483s1p1': [[73.7, 21.8], [84, 18]], 'w4l483s1p2': [[42.2, 31.9], [50, 30]]}, {'w4l483s1b0': [[17.7, 42.6], [79.3, 19.7]]}, [[14, 44], [84, 18], 'pass'], [84, 18, 4.2], [], [[32, 14], [68, 14], [32, 46], [68, 46]]], ['l4-93', 0, 'partner played free through the gate behind the pair: the long through pass splits the two defenders to the ringed eight beyond the gate', {'w4l493s0p0': [[22.8, 45.1], [18, 40]], 'w4l493s0p1': [[32.9, 24.1], [38, 18]], 'w4l493s0p2': [[47.0, 34.7], [52, 38]], 'w4l493s0p3': [[65.1, 17.7], [62, 24]], 'w4l493s0p4': [[75.5, 23.2], [86, 20]]}, {'w4l493s0b0': [[17.8, 40.8], [81.2, 21.5]]}, [[14, 42], [86, 20], 'pass'], [86, 20, 4.2], [[72, 8, 22, 44]], [[10, 10], [10, 50], [46, 10], [46, 50], [68, 14], [68, 28], [90, 10], [90, 50]]], ['l1-3', 2, 'five passes in your own half make pressure the teacher: the long release pass finally breaks the press to the ringed eight in space', {'w5l13s2p0': [[15.4, 24.0], [16, 16]], 'w5l13s2p1': [[22.0, 44.3], [28, 44]], 'w5l13s2p2': [[42.8, 17.1], [44, 24]], 'w5l13s2p3': [[75.5, 38.6], [86, 42]], 'w5l13s2p4': [[60.4, 45.5], [58, 40]], 'w5l13s2p5': [[62.0, 21.6], [68, 18]]}, {'w5l13s2b0': [[15.8, 19.2], [81.2, 40.5]]}, [[12, 18], [86, 42], 'pass'], [86, 42, 4.2], [], []], ['l4-92', 3, 'overload then counter to the waiting target: the long counter pass runs back the other way to the ringed one before the overload resets', {'w5l492s3p0': [[67.3, 21.8], [72, 18]], 'w5l492s3p1': [[53.0, 37.1], [58, 42]], 'w5l492s3p2': [[48.8, 13.6], [44, 20]], 'w5l492s3p3': [[69.2, 33.0], [64, 30]], 'w5l492s3p4': [[33.3, 50.4], [36, 44]], 'w5l492s3p5': [[26.2, 39.9], [16, 44]]}, {'w5l492s3b0': [[82.3, 17.5], [20.6, 42.1]]}, [[86, 16], [16, 44], 'pass'], [16, 44, 4.2], [], []], ['l3-17', 0, 'shadow dribbling, the follower must look up to copy: the ringed nine leads the long dribble line and the shadow mirrors every touch behind', {'w5l317s0p0': [[75.7, 20.0], [86, 16]], 'w5l317s0p1': [[68.1, 22.0], [68, 30]]}, {'w5l317s0b0': [[16.6, 39.8], [80.3, 15.0]], 'w5l317s0b1': [[18.8, 45.3], [82.4, 20.6]]}, [[14, 44], [86, 16], 'run'], [86, 16, 4.2], [], []], ['l4-56', 0, 'rotate through the tests and let the points speak: the ringed six runs the long rotation line to the next test station', {'w5l456s0p0': [[15.4, 35.4], [20, 42]], 'w5l456s0p1': [[75.7, 40.0], [86, 44]], 'w5l456s0p2': [[53.3, 22.6], [48, 18]], 'w5l456s0p3': [[57.5, 44.6], [62, 38]]}, {'w5l456s0b0': [[17.7, 17.4], [81.3, 42.2]]}, [[14, 16], [86, 44], 'run'], [86, 44, 4.2], [], [[38, 30], [70, 16]]], ['l6-18', 1, 'read what happens and what will happen next: the long pass is played where the picture is going, to the ringed ten arriving early', {'w5l618s1p0': [[74.0, 18.7], [84, 14]], 'w5l618s1p1': [[41.0, 20.6], [34, 20]], 'w5l618s1p2': [[52.3, 50.0], [52, 42]], 'w5l618s1p3': [[56.1, 26.9], [62, 26]], 'w5l618s1p4': [[26.1, 27.3], [28, 34]]}, {'w5l618s1b0': [[19.6, 44.3], [79.5, 16.1]]}, [[16, 46], [84, 14], 'pass'], [84, 14, 4.2], [], []], ['l6-18', 2, 'a transparent game everyone can download: the long predictable pass back to the ringed four shows why opponents read the same picture', {'w5l618s2p0': [[28.1, 20.3], [18, 16]], 'w5l618s2p1': [[46.9, 48.3], [42, 42]], 'w5l618s2p2': [[53.8, 24.2], [58, 20]], 'w5l618s2p3': [[64.5, 31.7], [70, 36]], 'w5l618s2p4': [[38.1, 23.1], [34, 30]]}, {'w5l618s2b0': [[80.3, 42.4], [22.6, 18.0]]}, [[84, 44], [18, 16], 'pass'], [18, 16, 4.2], [], []], ['l4-136', 0, 'wait in the low zone, then overload the forward zone: the long pass at the right moment finds the ringed five and support makes three against two', {'w5l4136s0p0': [[25.7, 20.2], [18, 18]], 'w5l4136s0p1': [[29.1, 47.9], [30, 42]], 'w5l4136s0p2': [[35.0, 23.8], [42, 24]], 'w5l4136s0p3': [[57.3, 36.0], [58, 44]], 'w5l4136s0p4': [[75.4, 37.1], [86, 40]], 'w5l4136s0p5': [[68.3, 24.6], [66, 18]], 'w5l4136s0p6': [[68.8, 33.5], [76, 30]], 'w5l4136s0p7': [[32.7, 31.0], [36, 36]]}, {'w5l4136s0b0': [[17.9, 21.1], [81.2, 38.7]]}, [[14, 20], [86, 40], 'pass'], [86, 40, 4.2], [[64, 8, 30, 44]], [[50, 10], [50, 50]]], ['l4-85', 3, 'angled goal demands a clean first touch, then feint and speed: the ringed nine bursts the long line past the defender toward the angled goal', {'w5l485s3p0': [[60.7, 41.3], [58, 36]], 'w5l485s3p1': [[75.6, 21.5], [86, 18]]}, {'w5l485s3b0': [[17.8, 40.7], [81.3, 19.6]]}, [[14, 42], [86, 18], 'run'], [86, 18, 4.2], [], [[80, 10], [92, 28]]], ['l4-97', 0, 'reversed goals with a target player in the end zone: the long pass into the far end zone finds the ringed eight facing the reversed goal', {'w5l497s0p0': [[17.6, 24.6], [20, 18]], 'w5l497s0p1': [[30.2, 40.2], [38, 42]], 'w5l497s0p2': [[52.6, 16.0], [52, 22]], 'w5l497s0p3': [[71.0, 37.9], [64, 38]], 'w5l497s0p4': [[73.8, 39.8], [84, 44]]}, {'w5l497s0b0': [[19.7, 17.5], [79.4, 42.1]]}, [[16, 16], [84, 44], 'pass'], [84, 44, 4.2], [[6, 8, 16, 44], [78, 8, 16, 44]], [[24, 10], [24, 50], [76, 10], [76, 50]]], ['f-10', 1, 'the indirect free kick that goes straight at goal: the long driven pass reaches the ringed nine inside the box before the wall can step', {'w5f10s1p0': [[12.6, 43.1], [20, 40]], 'w5f10s1p1': [[35.0, 12.8], [38, 18]], 'w5f10s1p2': [[77.5, 23.4], [88, 20]], 'w5f10s1p3': [[59.6, 35.8], [54, 30]], 'w5f10s1p4': [[80.2, 40.7], [84, 36]], 'w5f10s1p5': [[58.1, 40.3], [64, 44]]}, {'w5f10s1b0': [[17.8, 42.8], [83.2, 21.5]]}, [[14, 44], [88, 20], 'pass'], [88, 20, 4.2], [[68, 8, 26, 44]], []], ['l3-18', 1, 'turn and offer, show for the pass then spin to goal: the ringed eleven spins off the long line and finishes the combination', {'w5l318s1p0': [[16.5, 15.6], [22, 18]], 'w5l318s1p1': [[46.0, 29.3], [44, 36]], 'w5l318s1p2': [[67.9, 25.4], [60, 24]], 'w5l318s1p3': [[75.6, 21.6], [86, 18]]}, {'w5l318s1b0': [[19.8, 40.7], [81.3, 19.6]]}, [[16, 42], [86, 18], 'run'], [86, 18, 4.2], [], []], ['l4-132', 0, 'six passes unlock any of the four small goals: the long unlocking pass crosses the whole five-against-five to the ringed five at the far goals', {'w5l4132s0p0': [[15.7, 8], [18, 14]], 'w5l4132s0p1': [[39.2, 38.5], [32, 42]], 'w5l4132s0p2': [[49.3, 21.0], [46, 16]], 'w5l4132s0p3': [[54.6, 46.5], [60, 42]], 'w5l4132s0p4': [[77.0, 30.0], [88, 30]], 'w5l4132s0p5': [[29.5, 23.1], [26, 28]], 'w5l4132s0p6': [[46.1, 33.4], [40, 30]], 'w5l4132s0p7': [[51.0, 35.4], [54, 28]], 'w5l4132s0p8': [[64.2, 14.4], [70, 16]], 'w5l4132s0p9': [[73.0, 37.1], [72, 44]]}, {'w5l4132s0b0': [[16.0, 30.0], [83.0, 30.0]]}, [[12, 30], [88, 30], 'pass'], [88, 30, 4.2], [], [[8, 10], [8, 20], [8, 40], [8, 50], [92, 10], [92, 20], [92, 40], [92, 50]]], ['f-11', 0, 'captain asks, bench stays calm at nil-nil: the ringed twelve walks the long calm line to the referee while the bench holds its shape', {'w6f11s0p0': [[73.8, 8.9], [70, 16]], 'w6f11s0p1': [[59.6, 42.2], [54, 40]], 'w6f11s0p2': [[36.3, 28.8], [38, 22]], 'w6f11s0p3': [[28.3, 21.9], [18, 18]], 'w6f11s0p4': [[80.0, 24.0], [80, 30]], 'w6f11s0p5': [[68.9, 13.1], [62, 14]]}, {'w6f11s0b0': [[82.3, 42.6], [22.7, 19.8]]}, [[86, 44], [18, 18], 'run'], [18, 18, 4.2], [], []], ['f-11', 3, 'the young referee needs your calm, not your volume: the ringed six takes the long unhurried line toward him and lowers the temperature', {'w6f11s3p0': [[27.8, 40.4], [22, 42]], 'w6f11s3p1': [[46.6, 26.5], [44, 20]], 'w6f11s3p2': [[73.7, 40.2], [84, 44]], 'w6f11s3p3': [[58.5, 31.1], [62, 36]], 'w6f11s3p4': [[77.1, 11.2], [72, 16]], 'w6f11s3p5': [[40.1, 37.1], [34, 32]]}, {'w6f11s3b0': [[17.7, 19.4], [79.3, 42.3]]}, [[14, 18], [84, 44], 'run'], [84, 44, 4.2], [], []]]

FLOOR = {('l4-132', 0)}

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
    frag = {"lane": "visuals-quality43",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality42 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 137/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no deleting players/zones to game rubric, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality43-recompose",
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
    note = (" Quality43 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality43 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality43-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
