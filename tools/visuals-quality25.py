#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 25, ninth q=4 batch (2026-12-30).

Base main 21144ab3023a6134fe616ed0cbc3efd372a7f270 (tree
6c02dabdcc61ae87f1d58a06ce8accbd8cc8d7dd, train61, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and curriculum.json blob ba403422 19834437 B
fetched as git blobs, SHA-verified; quality4-24 fragment
blobs fetched and SHA-verified likewise; tools/
visuals-quality25.py absent at base, 404). Shared JSONs at
base still carry pre-quality4 scenes, so candidate pool
measured after applying quality4-24 fragments on scratch
copies: strict 1777/1777, arrowless 0/1777, q>=7 0/1777,
q>=6 0/1777, q>=5 0/1777, q>=4 149/1777, reproducing the
brief candidate exactly (pristine q>=6 63/1777, q>=5
200/1777, q>=4 470/1777). This batch takes the next 16
q=4 scenes in scene-pitch file order, skipping l4-18[1]
only: it is format-floor locked at q=4 (21 entities +2,
13 players +1, 4 zones +1 = 4 minimum with counts
preserved, already recomposed in quality16), so it cannot
improve without falsifying the format; the next scene
l6-9[1] takes its slot. Targets: l7-10[3], l2-26[0],
l2-26[2], l4-12[0], l2-2[1], l2-2[2], l2-2[3], l4-53[2],
l6-19[0], l3-8[3], l6-13[0], l7-12[1], l4-18[0],
l7-13[2], l6-9[0], l6-9[1]. Scenes disjoint from
quality4-24, order-independent. Batch q sum 64 -> 6:
fourteen scenes reach q=0; l2-26[0] q=3 (20 entities +
8 grid zones preserved) and l4-18[0] q=3 (21 entities +
14 players preserved) are format floors, not skipped
work. Arrowless 0/1777 and strict 1777/1777 already at
ceiling candidate; this is quality recomposition, not
bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow (61.7-77.0 units) that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after quality4-24: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 149/1777 -> 133/1777, batch q sum 64 -> 6.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality25.py fragment [--root .] [--out f.json]
  visuals-quality25.py apply    [--root .]  # integrator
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
HAND = [('l7-10', 3, 'vertical shift, he has time so the line drops: the long retreat arrow falls back to the ringed centre-back, compactness bought with depth', {'w3l710s3p1': [[31, 36], [24, 38]], 'w3l710s3p0': [[16, 12], [22, 8]], 'w3l710s3p2': [[46, 18], [40, 22]], 'w3l710s3p3': [[61, 43], [66, 48]], 'w3l710s3p4': [[76, 15], [71, 10]], 'w3l710s3p5': [[53, 30], [60, 33]], 'w3l710s3p6': [[82, 46], [75, 43]]}, {'w3l710s3b0': [[88, 14], [24, 38]]}, [[88, 14], [24, 38], 'run'], [24, 38, 4.2], [], []), ('l2-26', 0, 'the twenty-zone grid, never more than three in a line: the long diagonal crosses the drawn grid to the ringed nine, options kept in every lane', {'w3l226s0p4': [[72, 37], [78, 40]], 'w3l226s0p0': [[52, 14], [46, 18]], 'w3l226s0p1': [[39, 42], [44, 45]], 'w3l226s0p2': [[26, 16], [21, 11]], 'w3l226s0p3': [[48, 31], [55, 34]], 'w3l226s0p5': [[20, 40], [26, 36]], 'w3l226s0p6': [[61, 44], [67, 41]]}, {'w3l226s0b0': [[18, 16], [78, 40]]}, [[18, 16], [78, 40], 'pass'], [78, 40, 4.2], [[16, 10, 68, 38], [29.6, 10, 0.4, 38], [43.2, 10, 0.4, 38], [56.8, 10, 0.4, 38], [70.4, 10, 0.4, 38], [16, 19.5, 68, 0.4], [16, 29, 68, 0.4], [16, 38.5, 68, 0.4]], []), ('l2-26', 2, 'the sweeper-keeper, the high line needs cover behind it: the long cover arrow sweeps back to the ringed keeper guarding the space behind the line', {'w3l226s2p0': [[23, 29], [16, 30]], 'w3l226s2p1': [[47, 43], [52, 48]], 'w3l226s2p2': [[62, 17], [57, 12]], 'w3l226s2p3': [[72, 44], [79, 47]], 'w3l226s2p4': [[54, 32], [47, 29]], 'w3l226s2p5': [[83, 15], [89, 11]], 'w3l226s2p6': [[40, 11], [34, 15]], 'w3l226s2p7': [[66, 8], [71, 13]]}, None, [[84, 16], [16, 30], 'run'], [16, 30, 4.2], [[8, 12, 20, 36]], []), ('l4-12', 0, "block or poke, tackle the ball not the moment: the long poke arrow reaches the ringed carrier's ball while the tackler stays standing", {'w3l412s0p0': [[70, 23], [76, 20]], 'w3l412s0p1': [[40, 46], [35, 41]], 'w3l412s0p2': [[27, 13], [34, 16]]}, {'w3l412s0b0': [[16, 44], [76, 20]]}, [[16, 44], [76, 20], 'press'], [76, 20, 4.2], [], []), ('l2-2', 1, 'Hidegkuti drops deep and drags the centre-half with him: the long dropping arrow pulls the ringed false nine away from the vacated zone', {'w3l22s1p2': [[36, 39], [30, 42]], 'w3l22s1p0': [[73, 14], [80, 17]], 'w3l22s1p1': [[55, 29], [48, 26]], 'w3l22s1p3': [[84, 45], [90, 41]], 'w3l22s1p4': [[67, 50], [61, 53]], 'w3l22s1p5': [[14, 46], [19, 51]]}, {'w3l22s1b0': [[86, 16], [30, 42]]}, [[86, 16], [30, 42], 'run'], [30, 42, 4.2], [[68, 18, 22, 24]], []), ('l2-2', 2, 'Puskas drag-back, movement beats man-for-man marking: the long drag-back arrow pulls the ringed eleven away from his marker into freedom', {'w3l22s2p2': [[40, 41], [34, 44]], 'w3l22s2p0': [[72, 28], [65, 25]], 'w3l22s2p1': [[45, 30], [51, 26]], 'w3l22s2p3': [[18, 18], [12, 22]]}, {'w3l22s2b0': [[88, 14], [34, 44]]}, [[88, 14], [34, 44], 'run'], [34, 44, 4.2], [], []), ('l2-2', 3, "the analyst's lesson, systems are answers to systems: the long answering arrow switches the whole shape onto the ringed ten", {'w3l22s3p4': [[73, 40], [80, 42]], 'w3l22s3p0': [[19, 13], [25, 9]], 'w3l22s3p1': [[34, 45], [28, 49]], 'w3l22s3p2': [[44, 14], [49, 19]], 'w3l22s3p3': [[59, 44], [54, 39]], 'w3l22s3p5': [[74, 16], [81, 19]], 'w3l22s3p6': [[27, 29], [20, 26]]}, {'w3l22s3b0': [[16, 18], [80, 42]]}, [[16, 18], [80, 42], 'pass'], [80, 42, 4.2], [], []), ('l4-53', 2, 'Wein game 6, dribble over the end line: the long dribble arrow carries the ringed diamond tip over the end-line zone, width and depth against the back line', {'w3l453s2p5': [[77, 31], [84, 30]], 'w3l453s2p0': [[68, 46], [62, 50]], 'w3l453s2p1': [[55, 15], [60, 20]], 'w3l453s2p2': [[42, 45], [37, 40]], 'w3l453s2p3': [[24, 12], [31, 15]], 'w3l453s2p4': [[46, 32], [39, 29]], 'w3l453s2p6': [[19, 43], [25, 39]]}, {'w3l453s2b0': [[16, 44], [84, 30]]}, [[16, 44], [84, 30], 'run'], [84, 30, 4.2], [[76, 8, 18, 44]], []), ('l6-19', 0, 'advantage windows stay open for seconds: the long pass arrow threads the window zone to the ringed seven before it closes', {'w3l619s0p1': [[69, 21], [76, 18]], 'w3l619s0p0': [[45, 44], [50, 49]], 'w3l619s0p2': [[60, 18], [55, 13]], 'w3l619s0p3': [[75, 45], [82, 48]], 'w3l619s0p4': [[28, 31], [21, 28]]}, {'w3l619s0b0': [[14, 42], [76, 18]]}, [[14, 42], [76, 18], 'pass'], [76, 18, 4.2], [[62, 10, 24, 20]], []), ('l3-8', 3, 'goals that move, brains that scan: the long scanning arrow finds the ringed ten at the goal that has just moved', {'w3l38s3p2': [[76, 19], [82, 16]], 'w3l38s3p0': [[38, 42], [33, 37]], 'w3l38s3p1': [[25, 14], [32, 17]]}, {'w3l38s3b0': [[16, 46], [82, 16]]}, [[16, 46], [82, 16], 'pass'], [82, 16, 4.2], [], []), ('l6-13', 0, 'the double six, one goes and one stays: the long going arrow sends the ringed eight forward while his partner holds the central zone', {'w4l613s0p0': [[71, 22], [78, 20]], 'w4l613s0p1': [[24, 28], [31, 31]], 'w4l613s0p2': [[53, 30], [46, 27]], 'w4l613s0p3': [[82, 46], [88, 42]], 'w4l613s0p4': [[39, 49], [33, 53]], 'w4l613s0p5': [[70, 51], [75, 53]], 'w4l613s0p6': [[12, 42], [7, 37]]}, {'w4l613s0b0': [[18, 42], [78, 20]]}, [[18, 42], [78, 20], 'run'], [78, 20, 4.2], [[38, 18, 28, 24]], []), ('l7-12', 1, 'middle block, win it and play forward quickly: the long counter arrow springs from the block to the ringed nine at once', {'w4l712s1p2': [[78, 21], [84, 18]], 'w4l712s1p0': [[48, 31], [41, 28]], 'w4l712s1p1': [[16, 14], [22, 10]], 'w4l712s1p3': [[61, 10], [55, 14]], 'w4l712s1p4': [[32, 12], [37, 17]], 'w4l712s1p5': [[14, 29], [9, 24]], 'w4l712s1p6': [[54, 20], [61, 23]]}, {'w4l712s1b0': [[20, 44], [84, 18]]}, [[20, 44], [84, 18], 'pass'], [84, 18, 4.2], [], []), ('l4-18', 0, 'five rungs up to the adult game: the long ladder arrow climbs the rungs to the ringed sixteen at the top stage', {'w4l418s0p13': [[78, 17], [84, 14]], 'w4l418s0p0': [[17, 14], [23, 10]], 'w4l418s0p1': [[32, 46], [26, 50]], 'w4l418s0p2': [[47, 15], [52, 20]], 'w4l418s0p3': [[62, 45], [57, 40]], 'w4l418s0p4': [[25, 30], [32, 33]], 'w4l418s0p5': [[54, 32], [47, 29]], 'w4l418s0p6': [[83, 43], [89, 39]], 'w4l418s0p7': [[40, 51], [34, 53]], 'w4l418s0p8': [[13, 44], [18, 49]], 'w4l418s0p9': [[88, 34], [83, 29]], 'w4l418s0p10': [[45, 37], [52, 40]], 'w4l418s0p11': [[64, 13], [57, 10]], 'w4l418s0p12': [[28, 10], [34, 7]]}, {'w4l418s0b0': [[14, 46], [84, 14]]}, [[14, 46], [84, 14], 'run'], [84, 14, 4.2], [[12, 36, 24, 16], [64, 8, 24, 16]], []), ('l7-13', 2, 'defensive phase, higher line compact and press together: the long collective press arrow squeezes onto the ringed centre-back', {'w4l713s2p8': [[71, 37], [78, 40]], 'w4l713s2p0': [[53, 16], [47, 20]], 'w4l713s2p1': [[40, 46], [45, 51]], 'w4l713s2p2': [[27, 13], [22, 8]], 'w4l713s2p3': [[44, 28], [51, 31]], 'w4l713s2p4': [[17, 44], [10, 41]], 'w4l713s2p5': [[62, 52], [68, 48]], 'w4l713s2p6': [[88, 45], [82, 49]], 'w4l713s2p7': [[10, 30], [15, 35]]}, {'w4l713s2b0': [[16, 16], [78, 40]]}, [[16, 16], [78, 40], 'press'], [78, 40, 4.2], [], []), ('l6-9', 0, 'four zones one craft, finishing: the long finishing arrow runs the ringed nine through the zones to the final strike', {'w4l69s0p0': [[79, 32], [86, 30]]}, {'w4l69s0b0': [[18, 46], [86, 30]]}, [[18, 46], [86, 30], 'run'], [86, 30, 4.2], [[58, 8, 16, 44], [78, 8, 16, 44]], []), ('l6-9', 1, 'where the defender starts is the curriculum: the long run arrow arrives at the ringed defender whose starting zone decides the lesson', {'w4l69s1p1': [[79, 24], [86, 22]], 'w4l69s1p0': [[41, 43], [36, 38]]}, {'w4l69s1b0': [[20, 44], [86, 22]]}, [[20, 44], [86, 22], 'run'], [86, 22, 4.2], [[62, 8, 14, 44], [80, 8, 14, 44]], [])]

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
    frag = {"lane": "visuals-quality25",
            "rule": "next 16 q=4 scenes after quality4 through quality24 (q>=5 pool exhausted candidate, q=4 pool 149/1777; floor-locked l4-18[1] skipped, l6-9[1] takes slot) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality25-recompose",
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
    note = (" Quality25 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality25 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality25-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
