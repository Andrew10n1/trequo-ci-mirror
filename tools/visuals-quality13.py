#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 13 (2026-12-30).

Base main 0d05f0a6da8c8f87a9a38e7907a08e9645e904be (tree
a48cbc839410228a5de9da16f12715de19b20a24, verified live via
GitHub Trequo connector API-only, no tarball: recursive tree
3300 entries not truncated, no visuals-quality13 path at base;
content/scene-pitch.json 7924775 B blob b37d6931 +
curriculum.json 19834437 B blob ba403422 fetched as git
blobs, blob SHA verified; quality4-12 generator blobs fetched
and SHA-verified likewise).
Shared JSONs at base still carry the pre-quality4-12 scenes
(generators landed through train48, shared assets not yet
regenerated), so the candidate pool is measured after
applying the quality4+5+6+7+8+9+10+11+12 generators on
scratch copies: strict-Tifo 1777/1777 = 100% of the strict
entity-presence definition, arrowless 0, quality-weak
q>=7 0/1777, q>=6 0/1777 candidate, q>=5 57/1777. The
q>=7 and q>=6 tiers are exhausted candidate, so this batch
continues the q=5 craft tier: the 16 weakest q=5 scenes
(longest arrow 17.09-17.98, sub-rank longest-arrow
ascending). Remaining q>=5 pool after: 41/1777 candidate.
Scenes are disjoint from quality4-12, so apply order versus
them does not matter; q=5 asserted per scene either way.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels are preserved per scene. Each
scene is recomposed wholesale with its own concept
geometry so the ONE huge arrow is the caption action, ring
on the focal figure at the arrow head, quiet supporting
figures, every player moves >=4.0 units. No two scenes
share player-path geometry. Entities carry no colour;
renderer owns gold #E3C078 on deep violet #201438, exactly
the existing 2 board styles, no Tifo assets.

Expected after quality4-12: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 57/1777 -> 41/1777, batch
q sum 80 -> 21 (residual q is format size only: entity/
player/zone counts preserved, e.g. 12-player and 5-zone
formats cannot reach q=0 without falsifying the format).
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality13.py fragment [--root .] [--out f.json]
  visuals-quality13.py apply    [--root .]  # integrator
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), idempotent, prints before/after.
Fragments only in the patch: zero shared-file edits;
integrator regenerates shared assets+pin once per train.
"""

import argparse, json, math, re, statistics
from pathlib import Path

CURRENT = None
SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, why, paths{entity:[[x,y],[x,y]]},
# balls{ball_id:path}, arrow, ring, zones, cones
HAND=[
 ('l4-41', 2, 'three teams attack gates on both lines: the long diagonal switches play gate to gate while the third defender holds depth on the goal line', {'m3them40k': [[22, 29], [28, 33]], 'm4them40l': [[69, 33], [63, 37]], 'm2them40m': [[28, 15], [34, 11]], 'm9us40n': [[16, 44], [84, 16]], 'm7us40o': [[69, 9], [63, 13]], 'm5us40p': [[41, 9], [45, 15]]}, {'b40q': [[16, 44], [84, 16]]}, [[16, 44], [84, 16], 'pass'], [84, 16, 4.2], [[62, 8, 30, 20]], [[84, 12], [84, 20]]),
 ('l4-132', 2, 'six against four overload wide: the winger cross travels the full diagonal to the ringed far runner, overload converted before the block resets', {'w5l4132s2p0': [[30, 9], [24, 13]], 'w5l4132s2p1': [[69, 22], [75, 18]], 'w5l4132s2p2': [[64, 9], [58, 13]], 'w5l4132s2p3': [[21, 24], [25, 30]], 'w5l4132s2p4': [[21, 39], [17, 45]], 'w5l4132s2p5': [[40, 46], [44, 40]], 'w5l4132s2p6': [[18, 14], [82, 44]], 'w5l4132s2p7': [[36, 34], [32, 28]], 'w5l4132s2p8': [[44, 9], [50, 13]], 'w5l4132s2p9': [[56, 23], [50, 27]], 'w5l4132s2p10': [[74, 35], [80, 31]]}, {'w5l4132s2b0': [[18, 14], [82, 44]]}, [[18, 14], [82, 44], 'pass'], [82, 44, 4.2], [[8, 6, 34, 22]], []),
 ('l3-23', 2, 'three hunters against eight: the nearest hunter sprints the long diagonal to cut the ringed lane, unit hunting not chasing alone', {'w5l323s2p0': [[38, 23], [44, 19]], 'w5l323s2p1': [[35, 48], [29, 44]], 'w5l323s2p2': [[75, 36], [79, 42]], 'w5l323s2p3': [[52, 18], [48, 24]], 'w5l323s2p4': [[22, 27], [26, 21]], 'w5l323s2p5': [[20, 17], [16, 11]], 'w5l323s2p6': [[72, 17], [78, 21]], 'w5l323s2p7': [[58, 48], [52, 52]], 'w5l323s2p8': [[20, 46], [80, 14]], 'w5l323s2p9': [[44, 10], [50, 6]], 'w5l323s2p10': [[44, 40], [38, 36]]}, {'w5l323s2b0': [[46, 30], [54, 26]]}, [[20, 46], [80, 14], 'press'], [80, 14, 4.2], [], []),
 ('l4-52', 3, 'release of prisoners: the pass escapes the square on the long diagonal to the ringed partner waiting in the diagonal corner gate', {'m1us487': [[24, 42], [78, 16]], 'm2us488': [[39, 44], [33, 40]], 'm3them489': [[70, 48], [74, 54]], 'm4them48a': [[22, 28], [18, 34]]}, {'b48b': [[24, 42], [78, 16]]}, [[24, 42], [78, 16], 'pass'], [78, 16, 4.2], [[30, 18, 36, 24]], [[30, 18], [66, 18], [30, 42], [66, 42]]),
 ('p-36', 0, 'the player who is never recovered: the tired sprint decays across the long diagonal to the ringed late decision, recovery debt made visible', {'us9': [[16, 18], [84, 42]], 'us10': [[78, 15], [82, 21]], 'us8': [[77, 30], [73, 36]], 'us6': [[39, 38], [43, 32]], 'them4': [[21, 47], [17, 41]], 'them5': [[21, 9], [27, 13]], 'them6': [[46, 15], [40, 19]]}, {'ball': [[16, 18], [84, 42]]}, [[16, 18], [84, 42], 'run'], [84, 42, 4.2], [], []),
 ('l2-1', 3, 'total football: the pass crosses the whole pitch to the ringed free man, space the only constant while positions rotate', {'g4us02r': [[74, 39], [70, 45]], 'g3us02s': [[41, 16], [45, 10]], 'm2us02t': [[23, 28], [19, 22]], 'g6us02u': [[62, 14], [68, 18]], 'g8us02v': [[21, 42], [15, 46]], 'g10us02w': [[14, 30], [86, 30]], 'g9us02x': [[42, 47], [48, 43]], 'g11us02y': [[76, 24], [70, 20]], 'g7us02z': [[29, 11], [33, 17]], 'g5them030': [[60, 45], [56, 51]], 'g3them031': [[78, 12], [82, 6]]}, {'b032': [[14, 30], [86, 30]]}, [[14, 30], [86, 30], 'pass'], [86, 30, 4.2], [[14, 10, 72, 40]], []),
 ('l2-1', 2, 'catenaccio chain: the sweeper slides behind the chain on the long diagonal to the ringed cover point, defending redefined by depth', {'g2us02h': [[51, 39], [55, 33]], 'g3us02i': [[30, 33], [26, 27]], 'g4us02j': [[39, 40], [45, 44]], 'g5us02k': [[20, 44], [14, 48]], 'g6us02l': [[70, 16], [76, 12]], 'g7them02m': [[41, 29], [35, 25]], 'g9them02n': [[53, 9], [57, 15]], 'g11them02o': [[68, 26], [64, 32]], 'm9us02p': [[22, 14], [78, 44]]}, {'b02q': [[45, 28], [53, 24]]}, [[22, 14], [78, 44], 'run'], [78, 44, 4.2], [], []),
 ('l4-97', 1, 'horizontal thirds: the build-up pass climbs through all three marked thirds to the ringed far line, zonal positioning kept short', {'w5l497s1p0': [[32, 20], [28, 14]], 'w5l497s1p1': [[33, 10], [39, 14]], 'w5l497s1p2': [[20, 48], [80, 12]], 'w5l497s1p3': [[72, 40], [66, 44]], 'w5l497s1p4': [[20, 15], [26, 11]]}, {'w5l497s1b0': [[20, 48], [80, 12]]}, [[20, 48], [80, 12], 'pass'], [80, 12, 4.2], [[14, 6, 72, 14], [14, 23, 72, 14], [14, 40, 72, 14]], []),
 ('l4-127', 0, 'keeper angles pole to pole: the keeper travels the long diagonal across the pole lines to the ringed far angle, set before the shot', {'w4l4127s0p0': [[18, 44], [82, 16]], 'w4l4127s0p1': [[47, 8], [53, 12]], 'w4l4127s0p2': [[57, 9], [51, 13]], 'w4l4127s0p3': [[68, 39], [74, 35]], 'w4l4127s0p4': [[29, 26], [23, 22]], 'w4l4127s0p5': [[35, 11], [39, 17]]}, {'w4l4127s0b0': [[47, 30], [55, 26]]}, [[18, 44], [82, 16], 'run'], [82, 16, 4.2], [], [[34, 38], [48, 32], [62, 26], [74, 20]]),
 ('l6-27', 2, 'triangles stretch a retreating block: the diagonal pass finds the ringed free space beyond the block, triangle stretched until it breaks', {'w6l627s2p0': [[77, 22], [71, 26]], 'w6l627s2p1': [[78, 10], [84, 6]], 'w6l627s2p2': [[47, 42], [41, 38]], 'w6l627s2p3': [[58, 36], [62, 42]], 'w6l627s2p4': [[18, 16], [82, 42]], 'w6l627s2p5': [[74, 42], [70, 48]]}, {'w6l627s2b0': [[18, 16], [82, 42]]}, [[18, 16], [82, 42], 'pass'], [82, 42, 4.2], [[12, 8, 24, 16], [38, 30, 24, 16], [64, 8, 24, 16], [64, 36, 24, 16]], []),
 ('l4-38', 2, 'keep the ball, earn the attack: after six seconds kept, all three break on the long diagonal to the ringed attack point', {'m7us3wr': [[68, 14], [74, 10]], 'm5us3ws': [[52, 20], [46, 16]], 'g9us3wt': [[20, 18], [84, 40]], 'm4them3wu': [[71, 45], [75, 51]], 'm2them3wv': [[36, 32], [32, 38]], 'g1them3ww': [[28, 9], [32, 15]]}, {'b3wx': [[20, 18], [84, 40]]}, [[20, 18], [84, 40], 'run'], [84, 40, 4.2], [[24, 12, 34, 24]], [[24, 12], [58, 12], [24, 36], [58, 36]]),
 ('l6-34', 2, 'through the centre: the central run splits the marked middle third to the ringed overload in front, duel won facing forward', {'w3l634s2p0': [[20, 26], [14, 22]], 'w3l634s2p1': [[39, 10], [43, 16]], 'w3l634s2p2': [[33, 22], [29, 28]], 'w3l634s2p3': [[24, 44], [76, 16]], 'w3l634s2p4': [[64, 47], [68, 41]], 'w3l634s2p5': [[72, 9], [68, 15]], 'w3l634s2p6': [[44, 42], [50, 46]]}, {'w3l634s2b0': [[24, 44], [76, 16]]}, [[24, 44], [76, 16], 'run'], [76, 16, 4.2], [[40, 6, 20, 12], [40, 24, 20, 12], [40, 42, 20, 12], [10, 24, 24, 12], [66, 24, 24, 12]], []),
 ('b-09', 0, 'free kick from twenty metres: the shot bends toward the ringed near corner the wall was agreed to cover, agreement tested', {'us1': [[27, 17], [31, 23]], 'us4': [[20, 46], [16, 52]], 'us5': [[71, 33], [75, 27]], 'us6': [[52, 33], [48, 27]], 'us8': [[51, 48], [57, 52]], 'them10': [[24, 30], [84, 12]]}, {'ball': [[24, 30], [84, 12]]}, [[24, 30], [84, 12], 'pass'], [84, 12, 4.2], [[68, 6, 26, 22]], []),
 ('l1', 3, 'numerical superiority: six attackers move the ball on the long diagonal to the ringed free attacker, four defenders stretched past covering', {'g1us067': [[63, 32], [59, 38]], 'g2us068': [[69, 10], [73, 16]], 'g3us069': [[36, 46], [32, 40]], 'g4us06a': [[50, 14], [56, 18]], 'g5us06b': [[41, 21], [35, 25]], 'm7us06c': [[16, 42], [84, 18]], 'g2them06d': [[32, 16], [38, 12]], 'g5them06e': [[26, 41], [20, 37]], 'g6them06f': [[77, 39], [81, 45]], 'g3them06g': [[57, 41], [53, 47]]}, {'b06h': [[16, 42], [84, 18]]}, [[16, 42], [84, 18], 'pass'], [84, 18, 4.2], [], []),
 ('l4-139', 0, 'rotational press: the right central midfielder leads the press on the long diagonal and blocks the ringed inside pass, third team waiting', {'w8l4139s0p0': [[39, 47], [43, 41]], 'w8l4139s0p1': [[65, 11], [61, 17]], 'w8l4139s0p2': [[51, 39], [57, 43]], 'w8l4139s0p3': [[51, 15], [45, 19]], 'w8l4139s0p4': [[20, 29], [26, 25]], 'w8l4139s0p5': [[22, 16], [78, 42]], 'w8l4139s0p6': [[39, 14], [33, 10]], 'w8l4139s0p7': [[59, 29], [63, 35]], 'w8l4139s0p8': [[76, 21], [72, 27]], 'w8l4139s0p9': [[20, 45], [24, 39]], 'w8l4139s0p10': [[22, 8], [18, 14]], 'w8l4139s0p11': [[42, 35], [48, 39]]}, {'w8l4139s0b0': [[48, 30], [56, 26]]}, [[22, 16], [78, 42], 'press'], [78, 42, 4.2], [[8, 38, 30, 16]], []),
 ('l4-39', 1, 'wing gates at midfield: the flank run goes through the marked wing gate and continues straight into the ringed next attack', {'m9us3xd': [[14, 14], [86, 30]], 'm5us3xe': [[28, 36], [24, 30]], 'm4them3xf': [[42, 41], [48, 45]]}, {'b3xg': [[14, 14], [86, 30]]}, [[14, 14], [86, 30], 'run'], [86, 30, 4.2], [[40, 6, 28, 20]], [[44, 10], [44, 22], [60, 10], [60, 22], [76, 24], [76, 36]]),
]

ARCS={}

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
    frag = {"lane": "visuals-quality13",
            "rule": "16 weakest q=5 scenes after quality4+5+6+7+8+9+10+11+12 (longest arrow 17.09-17.98, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        assert quality_weak(old) == 5, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        assert quality_weak(new) < quality_weak(old), \
            (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality13-recompose",
                               "why": why,
                               "quality_before": quality_weak(old),
                               "quality_after": quality_weak(new),
                               "entities": new})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = weak = weak7 = weak5 = 0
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
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless, weak, weak7, weak5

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
    note = (" Quality13 recompose (2026-12-30): 16 weakest q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality13 recompose" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]}; "
          f"quality-weak q>=6 {before[3]}/{before[1]} -> {after[3]}/{after[1]}; "
          f"q>=7 {before[4]}/{before[1]} -> {after[4]}/{after[1]}; "
          f"q>=5 {before[5]}/{before[1]} -> {after[5]}/{after[1]}")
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
            root / "content/lesson-visuals/fragments/visuals-quality13-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
