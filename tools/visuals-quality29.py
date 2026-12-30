#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 29, thirteenth q=4 batch (2026-12-30).

Base main 3e4bf2eb9bb9fcc644a7c11120e32145b9409093 (tree
4e25094643bf5bef08c862e30adac13818d62a26, train65, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and curriculum.json blob ba403422 19834437 B
fetched as git blobs, SHA-verified; quality4-28 fragment
blobs fetched and SHA-verified likewise; tools/
visuals-quality29.py, tests/visuals-quality29.test.js and
the quality29 fragment absent at base, 404, quality28
present). Shared JSONs at base still carry pre-quality4
scenes, so candidate pool measured after applying
quality4-28 fragments on scratch copies: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 85/1777, reproducing the brief candidate exactly
(pristine q>=6 63/1777, q>=5 200/1777, q>=4 470/1777).
This batch takes the next 16 q=4 scenes in scene-pitch
file order, skipping six floor-locked scenes only:
l4-18[1] (21 entities +2, 13 players +1, 4 zones +1 = 4
minimum, recomposed quality16), l4-131[2] (19 entities
+2, 10 players +1, 4 zones +1), l7-16[1] (21 entities
+2, 13 players +1, 3 zones +1), l4-141[0] (18 entities
+2, 10 players +1, 3 zones +1), l4-186[0] (19 entities
+2, 10 players +1, 4 zones +1) and l6-39[0] (20 entities
+2, 12 players +1, 3 zones +1); none can improve without
falsifying the format, so the next scenes take their
slots. Targets: l6-5[1], l6-5[3], l6-26[1], f-09[2],
l4-117[0], l4-117[2], a-44[0], l4-171[2], l4-51[2],
l6-23[2], l2-4[1], l2-4[2], l2-5[0], l3-28[1], l6-44[2],
l4-173[0]. Scenes disjoint from quality4-28,
order-independent. Batch q sum 64 -> 4: thirteen scenes
reach q=0; l4-51[2] q=1 (15 entities), l6-23[2] q=1
(4 zones preserved) and l6-44[2] q=2 (17 entities,
3 zones) are format floors, not skipped work. Arrowless
0/1777 and strict 1777/1777 already at ceiling candidate;
this is quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow (39.4-77.6 units) that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after quality4-28: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 85/1777 -> 69/1777, batch q sum 64 -> 4.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality29.py fragment [--root .] [--out f.json]
  visuals-quality29.py apply    [--root .]  # integrator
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
HAND = [('l6-5', 1, 'technique is the tool, tactics set the task: the long pass is chosen for the ringed nine beyond the press, not played for its own sake', {'w6l65s1p1': [[76.5, 33.6], [86, 30]], 'w6l65s1p0': [[28, 14], [34, 18]], 'w6l65s1p3': [[44, 44], [50, 48]], 'w6l65s1p2': [[58, 22], [64, 18]], 'w6l65s1p4': [[66, 40], [72, 36]], 'w6l65s1p5': [[38, 30], [44, 26]]}, {'w6l65s1b0': [[16, 46], [86, 30]]}, [[16, 46], [86, 30], 'pass'], [86, 30, 4.2], [], []), ('l6-5', 3, 'possession game as problem accelerator: the long pass escapes the crowded side into the zone onto the ringed nine, hunters left behind', {'w6l65s3p5': [[74.5, 26.4], [84, 30]], 'w6l65s3p0': [[18, 12], [24, 16]], 'w6l65s3p1': [[20, 42], [26, 46]], 'w6l65s3p2': [[38, 18], [44, 14]], 'w6l65s3p3': [[46, 34], [52, 38]], 'w6l65s3p4': [[34, 48], [40, 44]], 'w6l65s3p6': [[64, 44], [70, 48]]}, {'w6l65s3b0': [[14, 30], [84, 30]]}, [[14, 30], [84, 30], 'pass'], [84, 30, 4.2], [[62, 14, 28, 32]], []), ('l6-26', 1, 'partner on the other field creates the lane: play in the top field opens the diagonal into the lower field onto the ringed eleven', {'w6l626s1p2': [[74.5, 38.4], [84, 42]], 'w6l626s1p0': [[30, 16], [36, 12]], 'w6l626s1p1': [[52, 20], [58, 16]], 'w6l626s1p3': [[66, 48], [72, 52]]}, {'w6l626s1b0': [[16, 14], [84, 42]]}, [[16, 14], [84, 42], 'pass'], [84, 42, 4.2], [[12, 9, 76, 17], [12, 34, 76, 17]], []), ('f-09', 2, 'reckless or excessive force: the long lunging run arrives at the ringed nine with the ball, force judged at contact', {'w6f09s2p0': [[74.5, 26.4], [84, 30]], 'w6f09s2p1': [[90, 42], [84, 46]], 'w6f09s2p2': [[34, 44], [40, 48]], 'w6f09s2p3': [[52, 14], [58, 10]], 'w6f09s2p4': [[24, 20], [30, 16]]}, {'w6f09s2b0': [[18, 44], [84, 30]]}, [[18, 44], [84, 30], 'run'], [84, 30, 4.2], [], []), ('l4-117', 0, 'pitch control in one picture: the long pass into the upper zone is good because the ringed eight reaches that space before the four', {'w6l4117s0p1': [[72.5, 15.6], [82, 19]], 'w6l4117s0p0': [[24, 38], [18, 42]], 'w6l4117s0p2': [[44, 46], [50, 50]], 'w6l4117s0p3': [[64, 30], [70, 26]], 'w6l4117s0p4': [[70, 44], [76, 40]]}, {'w6l4117s0b0': [[14, 48], [82, 19]]}, [[14, 48], [82, 19], 'pass'], [82, 19, 4.2], [[68, 10, 24, 18], [68, 34, 24, 18]], []), ('l4-117', 2, 'pressured throw-in lost: the long throw from the touchline drops onto the ringed eight already closed down by two pressers', {'w6l4117s2p1': [[72.5, 33.6], [82, 30]], 'w6l4117s2p0': [[18, 10], [24, 14]], 'w6l4117s2p2': [[44, 46], [50, 42]], 'w6l4117s2p3': [[66, 18], [72, 14]], 'w6l4117s2p4': [[68, 44], [74, 48]]}, {'w6l4117s2b0': [[12, 8], [82, 30]]}, [[12, 8], [82, 30], 'pass'], [82, 30, 4.2], [], []), ('a-44', 0, 'behind in the 70th minute, unchanged approach: the long pass still goes backwards to the ringed four while the forwards wait isolated', {'w6a44s0p0': [[25.5, 16.4], [16, 20]], 'w6a44s0p1': [[24, 44], [30, 48]], 'w6a44s0p2': [[46, 18], [52, 14]], 'w6a44s0p3': [[78, 26], [84, 22]], 'w6a44s0p4': [[70, 42], [76, 46]], 'w6a44s0p5': [[56, 36], [62, 32]]}, {'w6a44s0b0': [[84, 46], [16, 20]]}, [[84, 46], [16, 20], 'pass'], [16, 20, 4.2], [], []), ('l4-171', 2, 'substitutions when ahead: fresh legs protect the lead, the long outlet pass finds the ringed fourteen wide and the block stays compact', {'w6l4171s2p0': [[74.5, 15.6], [84, 12]], 'w6l4171s2p1': [[62, 34], [68, 38]], 'w6l4171s2p2': [[26, 18], [32, 14]], 'w6l4171s2p3': [[24, 42], [30, 46]], 'w6l4171s2p4': [[44, 28], [50, 24]], 'w6l4171s2p5': [[70, 46], [76, 50]], 'w6l4171s2p6': [[52, 48], [58, 44]]}, {'w6l4171s2b0': [[16, 44], [84, 12]]}, [[16, 44], [84, 12], 'pass'], [84, 12, 4.2], [], []), ('l4-51', 2, 'fluid roles in the Wein format: three forwards, three midfielders, free defender and keeper rotate, the long pass through the zone finds the ringed seven in a new lane', {'w6l451s2p6': [[74.5, 42.4], [84, 46]], 'w6l451s2p0': [[12, 30], [18, 26]], 'w6l451s2p1': [[30, 14], [36, 10]], 'w6l451s2p2': [[32, 44], [38, 48]], 'w6l451s2p3': [[48, 20], [54, 16]], 'w6l451s2p4': [[58, 38], [64, 34]], 'w6l451s2p5': [[44, 50], [50, 46]], 'w6l451s2p7': [[70, 24], [76, 20]], 'w6l451s2p8': [[86, 30], [80, 26]]}, {'w6l451s2b0': [[18, 14], [84, 46]]}, [[18, 14], [84, 46], 'pass'], [84, 46, 4.2], [[38, 20, 26, 20]], []), ('l6-23', 2, 'open stance forces the defender to move: the long pass across the strips reaches the ringed nine, the five shifted out of the lane', {'w6l623s2p2': [[74.5, 33.6], [84, 30]], 'w6l623s2p0': [[70, 16], [76, 12]], 'w6l623s2p1': [[52, 44], [58, 48]], 'w6l623s2p3': [[28, 18], [34, 14]]}, {'w6l623s2b0': [[16, 46], [84, 30]]}, [[16, 46], [84, 30], 'pass'], [84, 30, 4.2], [[8, 12, 18, 36], [30, 12, 18, 36], [52, 12, 18, 36], [74, 12, 18, 36]], []), ('l2-4', 1, 'attribute every event: team, half, player, place - the long event arrow lands on the ringed five at the exact place it happened', {'w6l24s1p2': [[43.5, 33.6], [53, 30]], 'w6l24s1p0': [[12, 30], [18, 26]], 'w6l24s1p1': [[30, 14], [36, 10]], 'w6l24s1p3': [[30, 46], [36, 50]], 'w6l24s1p4': [[78, 16], [84, 12]], 'w6l24s1p5': [[78, 44], [84, 48]]}, {'w6l24s1b0': [[88, 48], [53, 30]]}, [[88, 48], [53, 30], 'pass'], [53, 30, 4.2], [], []), ('l2-4', 2, 'patterns before opinions: the repeated event arrow lands again on the ringed nine, the second ball tracing the same pattern', {'w6l24s2p1': [[72.5, 21.6], [82, 18]], 'w6l24s2p0': [[16, 42], [22, 46]], 'w6l24s2p2': [[62, 38], [68, 42]], 'w6l24s2p3': [[84, 44], [78, 48]]}, {'w6l24s2b0': [[14, 44], [82, 18]], 'w6l24s2b1': [[20, 50], [76, 26]]}, [[14, 44], [82, 18], 'pass'], [82, 18, 4.2], [], []), ('l2-5', 0, '1925, two defenders not three: the long run goes through the gap the missing third defender left, onto the ringed nine', {'w6l25s0p3': [[74.5, 26.4], [84, 30]], 'w6l25s0p0': [[10, 30], [16, 26]], 'w6l25s0p1': [[52, 12], [58, 16]], 'w6l25s0p2': [[52, 48], [58, 44]]}, {'w6l25s0b0': [[20, 48], [84, 30]]}, [[20, 48], [84, 30], 'run'], [84, 30, 4.2], [], []), ('l3-28', 1, 'pass against the bench, meet the rebound: the long pass strikes the bench zone and the ringed nine meets it in stride', {'w7l328s1p0': [[68.5, 33.6], [78, 30]], 'w7l328s1p1': [[34, 46], [40, 42]]}, {'w7l328s1b0': [[14, 14], [78, 30]]}, [[14, 14], [78, 30], 'pass'], [78, 30, 4.2], [[80, 20, 14, 20]], []), ('l6-44', 2, 'three fields, three pass rules: the long pass crosses all three fields to the ringed five, each field demanding a different pass', {'w7l644s2p6': [[74.5, 15.6], [84, 19]], 'w7l644s2p0': [[16, 18], [22, 14]], 'w7l644s2p1': [[18, 42], [24, 46]], 'w7l644s2p2': [[28, 30], [34, 26]], 'w7l644s2p3': [[46, 18], [52, 14]], 'w7l644s2p4': [[48, 42], [54, 46]], 'w7l644s2p5': [[58, 30], [64, 26]], 'w7l644s2p7': [[76, 44], [82, 48]], 'w7l644s2p8': [[66, 36], [72, 40]]}, {'w7l644s2b0': [[12, 48], [84, 19]]}, [[12, 48], [84, 19], 'pass'], [84, 19, 4.2], [[8, 12, 26, 36], [38, 12, 26, 36], [68, 12, 26, 36]], []), ('l4-173', 0, 'compact block tracks back: the long recovery run brings the ringed nine back in front of the block, whole team slid goalwards', {'w7l4173s0p0': [[35.5, 23.6], [26, 27]], 'w7l4173s0p1': [[44, 44], [38, 48]], 'w7l4173s0p2': [[30, 14], [24, 10]], 'w7l4173s0p3': [[36, 34], [30, 38]], 'w7l4173s0p4': [[52, 48], [46, 44]], 'w7l4173s0p5': [[16, 42], [10, 46]], 'w7l4173s0p6': [[18, 18], [12, 14]], 'w7l4173s0p7': [[72, 20], [78, 16]], 'w7l4173s0p8': [[84, 38], [78, 42]]}, {'w7l4173s0b0': [[88, 48], [26, 27]]}, [[88, 48], [26, 27], 'run'], [26, 27, 4.2], [], [])]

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
    frag = {"lane": "visuals-quality29",
            "rule": "next 16 q=4 scenes after quality4 through quality28 (q>=5 pool exhausted candidate, q=4 pool 85/1777; floor-locked l4-18[1], l4-131[2], l7-16[1], l4-141[0], l4-186[0] and l6-39[0] skipped, next scenes take slots) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality29-recompose",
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
    note = (" Quality29 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality29 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality29-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
