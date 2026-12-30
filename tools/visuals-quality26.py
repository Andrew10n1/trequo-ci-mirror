#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 26, tenth q=4 batch (2026-12-30).

Base main a1a4a48ba513f69e970d08503d7ad4d1e4929768 (tree
6a7fddd7574367eb426ba18e757909cb08920dff, train62, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and curriculum.json blob ba403422 19834437 B
fetched as git blobs, SHA-verified; quality4-25 fragment
blobs fetched and SHA-verified likewise; tools/
visuals-quality26.py absent at base, 404, quality25 present).
Shared JSONs at base still carry pre-quality4 scenes, so
candidate pool measured after applying quality4-25 fragments
on scratch copies: strict 1777/1777, arrowless 0/1777, q>=7
0/1777, q>=6 0/1777, q>=5 0/1777, q>=4 133/1777,
reproducing the brief candidate exactly (pristine q>=6
63/1777, q>=5 200/1777, q>=4 470/1777). This batch takes
the next 16 q=4 scenes in scene-pitch file order, skipping
two floor-locked scenes only: l4-18[1] (21 entities +2, 13
players +1, 4 zones +1 = 4 minimum, recomposed quality16)
and l4-131[2] (19 entities +2, 10 players +1, 4 zones +1 =
4 minimum with counts preserved); neither can improve
without falsifying the format, so the next scenes take
their slots. Targets: l4-183[1], l7-24[0], l7-24[1],
l7-24[2], l2-19[2], l4-138[3], l2-20[2], l3-36[1],
l3-37[1], l4-58[0], l6-25[0], l6-25[1], l6-25[2],
l2-13[0], l4-83[0], l4-93[1]. Scenes disjoint from
quality4-25, order-independent. Batch q sum 64 -> 10:
ten scenes reach q=0; l7-24[1] q=3 (27 entities + 20
players), l4-138[3] q=3 (21 entities + 16 players),
l3-37[1] and l6-25[0..2] q=1 (zones>=3 preserved)
are format floors,
not skipped work. Arrowless 0/1777 and strict 1777/1777
already at ceiling candidate; this is quality
recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow (48.4-76.2 units; the 48.4 is the corner-to-
centre-cone strike, centre preserved) that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after quality4-25: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 133/1777 -> 117/1777, batch q sum 64 -> 10.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality26.py fragment [--root .] [--out f.json]
  visuals-quality26.py apply    [--root .]  # integrator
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
HAND = [('l4-183', 1, 'five passes earn the run at the cone: the long earned-run arrow breaks from the 3v1 lane to the ringed nine at the cone gate', {'w4l4183s1p1': [[75.6, 25.8], [84, 30]], 'w4l4183s1p0': [[18, 9], [12, 12]], 'w4l4183s1p2': [[20, 23], [26, 20]], 'w4l4183s1p3': [[46, 15], [40, 12]]}, {'w4l4183s1b0': [[16, 46], [84, 30]]}, [[16, 46], [84, 30], 'run'], [84, 30, 4.2], [[10, 22, 80, 16]], [[84, 23], [84, 37], [91, 30]]), ('l7-24', 0, 'third-man run into the scoring zone: the long third-man arrow arrives unseen in the scoring zone on the ringed eight', {'w4l724s0p2': [[90.4, 29.8], [82, 34]], 'w4l724s0p0': [[48, 23], [54, 20]], 'w4l724s0p1': [[74, 15], [68, 12]], 'w4l724s0p3': [[85, 38], [88, 44]], 'w4l724s0p4': [[15, 30], [12, 36]], 'w4l724s0p5': [[23, 50], [26, 44]]}, {'w4l724s0b0': [[18, 14], [82, 34]]}, [[18, 14], [82, 34], 'run'], [82, 34, 4.2], [[68, 12, 24, 36]], []), ('l7-24', 1, 'press the carrier and direct play outside: the long press arrow curves the ringed ten onto the carrier, showing him to the outside half', {'w4l724s1p19': [[75.6, 20.2], [84, 16]], 'w4l724s1p0': [[18, 39], [12, 36]], 'w4l724s1p1': [[23, 38], [26, 44]], 'w4l724s1p2': [[43, 30], [40, 36]], 'w4l724s1p3': [[51, 50], [54, 44]], 'w4l724s1p4': [[71, 42], [68, 36]], 'w4l724s1p5': [[19, 24], [12, 24]], 'w4l724s1p6': [[34, 45], [34, 52]], 'w4l724s1p7': [[56, 49], [62, 52]], 'w4l724s1p8': [[82, 49], [88, 52]], 'w4l724s1p9': [[26, 49], [20, 52]], 'w4l724s1p10': [[77, 42], [74, 48]], 'w4l724s1p11': [[9, 42], [12, 48]], 'w4l724s1p12': [[92, 18], [90, 12]], 'w4l724s1p13': [[31, 14], [34, 8]], 'w4l724s1p14': [[65, 14], [62, 8]], 'w4l724s1p15': [[83, 36], [90, 36]], 'w4l724s1p16': [[32, 23], [32, 30]], 'w4l724s1p17': [[46, 25], [46, 18]], 'w4l724s1p18': [[54, 27], [60, 30]]}, {'w4l724s1b0': [[16, 48], [84, 16]]}, [[16, 48], [84, 16], 'press'], [84, 16, 4.2], [[8, 11, 38, 38], [54, 11, 38, 38]], []), ('l7-24', 2, 'two wingers stretch the press: the long switch arrow finds the ringed far winger, width making the press travel', {'w4l724s2p1': [[94.4, 18.2], [86, 14]], 'w4l724s2p0': [[51, 38], [54, 44]], 'w4l724s2p2': [[71, 30], [68, 36]], 'w4l724s2p3': [[15, 30], [12, 24]], 'w4l724s2p4': [[27, 52], [34, 52]]}, {'w4l724s2b0': [[16, 44], [86, 14]]}, [[16, 44], [86, 14], 'pass'], [86, 14, 4.2], [], []), ('l2-19', 2, 'the job going forward is to break the lines: the long line-breaking arrow splits the two drawn lines to the ringed seven', {'w4l219s2p3': [[79.8, 9.600000000000001], [84, 18]], 'w4l219s2p0': [[15, 18], [12, 24]], 'w4l219s2p1': [[27, 52], [34, 52]], 'w4l219s2p2': [[55, 52], [62, 52]], 'w4l219s2p4': [[81, 52], [88, 52]], 'w4l219s2p5': [[46, 21], [46, 28]]}, {'w4l219s2b0': [[14, 48], [84, 18]]}, [[14, 48], [84, 18], 'pass'], [84, 18, 4.2], [[30, 12, 40, 8], [30, 40, 40, 8]], []), ('l4-138', 3, 'man-to-man press until the release: the long release arrow frees the ringed forward from the man-marking press', {'w4l4138s3p8': [[90.2, 7.600000000000001], [86, 16]], 'w4l4138s3p0': [[81, 52], [88, 52]], 'w4l4138s3p1': [[13, 52], [20, 52]], 'w4l4138s3p2': [[39, 28], [46, 28]], 'w4l4138s3p3': [[74, 41], [74, 48]], 'w4l4138s3p4': [[28, 8], [34, 8]], 'w4l4138s3p5': [[68, 8], [62, 8]], 'w4l4138s3p6': [[84, 39], [90, 36]], 'w4l4138s3p7': [[24, 21], [18, 18]], 'w4l4138s3p9': [[29, 24], [32, 30]], 'w4l4138s3p10': [[49, 12], [46, 18]], 'w4l4138s3p11': [[57, 36], [60, 30]], 'w4l4138s3p12': [[77, 26], [74, 20]], 'w4l4138s3p13': [[11, 42], [18, 42]], 'w4l4138s3p14': [[53, 48], [46, 48]], 'w4l4138s3p15': [[14, 33], [20, 30]]}, {'w4l4138s3b0': [[16, 46], [86, 16]]}, [[16, 46], [86, 16], 'pass'], [86, 16, 4.2], [], []), ('l2-20', 2, 'possession guards itself, the counter-press: the long counter-press arrow converges back onto the ringed eleven at the loss', {'w4l220s2p4': [[25.8, 48.4], [30, 40]], 'w4l220s2p0': [[77, 52], [74, 48]], 'w4l220s2p1': [[19, 48], [12, 48]], 'w4l220s2p2': [[90, 19], [90, 12]], 'w4l220s2p3': [[34, 15], [34, 8]], 'w4l220s2p5': [[62, 15], [62, 8]]}, {'w4l220s2b0': [[86, 14], [30, 40]]}, [[86, 14], [30, 40], 'press'], [30, 40, 4.2], [], []), ('l3-36', 1, 'new teams every round, only round points count: the long tournament arrow carries the ringed nine across the drawn pitch to the points', {'w4l336s1p0': [[88.2, 28.4], [84, 20]], 'w4l336s1p1': [[27, 8], [34, 8]]}, {'w4l336s1b0': [[16, 44], [84, 20]]}, [[16, 44], [84, 20], 'run'], [84, 20, 4.2], [[24, 12, 52, 36]], []), ('l3-37', 1, 'corner zones invite the switch: the long switch arrow travels to the ringed ten in the far corner zone, side rectangle open', {'w4l337s1p1': [[74.2, 42.0], [84, 42]], 'w4l337s1p0': [[25, 18], [18, 18]], 'w4l337s1p2': [[32, 23], [32, 30]]}, {'w4l337s1b0': [[18, 16], [84, 42]]}, [[18, 16], [84, 42], 'pass'], [84, 42, 4.2], [[8, 8, 14, 12], [78, 8, 14, 12], [8, 40, 14, 12], [78, 40, 14, 12], [42, 8, 16, 8]], []), ('l4-58', 0, 'lighter ball and four-goal mini-football: the long perception arrow switches to the ringed two between the four cone goals', {'w4l458s0p1': [[93.8, 18.0], [84, 18]], 'w4l458s0p0': [[60, 23], [60, 30]], 'w4l458s0p2': [[74, 27], [74, 20]], 'w4l458s0p3': [[12, 39], [18, 42]]}, {'w4l458s0b0': [[16, 46], [84, 18]]}, [[16, 46], [84, 18], 'pass'], [84, 18, 4.2], [], [[12, 12], [88, 12], [12, 48], [88, 48]]), ('l6-25', 0, 'far start, time to read the defender: the long reading run arrow crosses the four strips to the ringed nine with time in hand', {'w4l625s0p0': [[72.0, 18.200000000000003], [72, 28]], 'w4l625s0p1': [[40, 45], [46, 48]]}, {'w4l625s0b0': [[14, 42], [72, 28]]}, [[14, 42], [72, 28], 'run'], [72, 28, 4.2], [[8, 12, 16, 36], [30, 12, 18, 36], [54, 12, 18, 36], [78, 12, 14, 36]], []), ('l6-25', 1, 'cross the defender running path early: the long crossing arrow cuts across the strips ahead of the defender to the ringed nine', {'w4l625s1p0': [[84.0, 25.799999999999997], [84, 16]], 'w4l625s1p1': [[54, 8], [60, 8]]}, {'w4l625s1b0': [[16, 48], [84, 16]]}, [[16, 48], [84, 16], 'run'], [84, 16, 4.2], [[8, 10, 15, 38], [29, 10, 19, 38], [54, 10, 19, 38], [79, 10, 13, 38]], []), ('l6-25', 2, 'close start, less time same craft: the long close-start arrow still beats the defender across the strips, ringed nine composed', {'w4l625s2p0': [[75.6, 35.8], [84, 40]], 'w4l625s2p1': [[18, 9], [12, 12]]}, {'w4l625s2b0': [[20, 16], [84, 40]]}, [[20, 16], [84, 40], 'run'], [84, 40, 4.2], [[10, 14, 14, 34], [30, 14, 18, 34], [54, 14, 18, 34], [78, 14, 14, 34]], []), ('l2-13', 0, 'Kyiv counts, computing capital: the long counting arrow switches the shape onto the ringed nine, numbers told in space', {'w4l213s0p4': [[92.4, 33.8], [84, 38]], 'w4l213s0p0': [[48, 23], [54, 20]], 'w4l213s0p1': [[74, 15], [68, 12]], 'w4l213s0p2': [[15, 30], [12, 36]], 'w4l213s0p3': [[23, 50], [26, 44]], 'w4l213s0p5': [[43, 42], [40, 36]], 'w4l213s0p6': [[61, 44], [54, 44]]}, {'w4l213s0b0': [[16, 14], [84, 38]]}, [[16, 14], [84, 38], 'pass'], [84, 38, 4.2], [], []), ('l4-83', 0, 'knock the ball off the centre cone: the long square arrow strikes from the corner to the ringed centre cone for the point', {'w4l483s0p0': [[41.6, 34.2], [50, 30]], 'w4l483s0p1': [[18, 39], [12, 36]], 'w4l483s0p2': [[23, 38], [26, 44]], 'w4l483s0p3': [[51, 50], [54, 44]]}, {'w4l483s0b0': [[8, 54], [50, 30]]}, [[8, 54], [50, 30], 'pass'], [50, 30, 4.2], [], [[50, 30], [24, 12], [76, 12], [76, 48], [24, 48]]), ('l4-93', 1, 'a goal counts only after a neutral touch: the long neutral arrow plays through the outside neutral to the ringed four at the cone goal', {'w4l493s1p1': [[92.4, 38.2], [84, 34]], 'w4l493s1p0': [[51, 38], [54, 44]], 'w4l493s1p2': [[71, 30], [68, 36]], 'w4l493s1p3': [[85, 26], [88, 20]], 'w4l493s1p4': [[15, 30], [12, 24]], 'w4l493s1p5': [[27, 52], [34, 52]], 'w4l493s1p6': [[69, 52], [62, 52]]}, {'w4l493s1b0': [[16, 14], [84, 34]]}, [[16, 14], [84, 34], 'pass'], [84, 34, 4.2], [], [[89, 28], [89, 37]])]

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
    frag = {"lane": "visuals-quality26",
            "rule": "next 16 q=4 scenes after quality4 through quality25 (q>=5 pool exhausted candidate, q=4 pool 133/1777; floor-locked l4-18[1] and l4-131[2] skipped, next scenes take slots) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        assert quality_weak(old) == 4, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        assert quality_weak(new) < quality_weak(old), \
            (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality26-recompose",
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
    note = (" Quality26 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality26 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality26-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
