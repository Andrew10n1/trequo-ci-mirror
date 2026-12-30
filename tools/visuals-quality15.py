#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 15 (2026-12-30).

Base main cb52742d80c602a9579cac3513c0cf5b2895528d (tree
649155562280d1e0c625d1981e45297443c22704, verified live via
GitHub Trequo connector API-only, no tarball: recursive tree
3310 entries not truncated, no visuals-quality15 path at base;
content/scene-pitch.json 7924775 B blob b37d6931 +
curriculum.json 19834437 B blob ba403422 fetched as git
blobs, blob SHA verified; quality4-14 generator blobs fetched
and SHA-verified likewise).
Shared JSONs at base still carry the pre-quality4-14 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality15 generators on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777
candidate, q>=5 25/1777. The q>=7 and q>=6 tiers are
exhausted candidate, so this batch continues the q=5 craft
tier: the 16 weakest q=5 scenes (longest arrow
19.40-24.66, sub-rank longest-arrow ascending). Remaining
q>=5 pool after: 9/1777 candidate. Scenes are disjoint from
quality4-14, so apply order versus them does not matter;
q=5 asserted per scene either way.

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

Expected after quality4-14: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 25/1777 -> 9/1777, batch
q sum 80 -> 35 (residual q is format size only: entity/
player/zone counts preserved, e.g. 16-player and 5-zone
formats cannot reach q=0 without falsifying the format).
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality15.py fragment [--root .] [--out f.json]
  visuals-quality15.py apply    [--root .]  # integrator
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
HAND=[('l4-171', 0, 'two forwards against five at the back: the long diagonal splits the five and finds the ringed second forward, numbers beaten by timing', {'w6l4171s0p0': [[57, 20], [54, 14]], 'w6l4171s0p1': [[44, 18], [42, 23]], 'w6l4171s0p2': [[69, 11], [76, 9]], 'w6l4171s0p3': [[80, 46], [80, 41]], 'w6l4171s0p4': [[11, 20], [13, 27]], 'w6l4171s0p5': [[22, 29], [21, 22]], 'w6l4171s0p6': [[16, 44], [84, 18]], 'w6l4171s0p7': [[22, 19], [18, 16]]}, {'w6l4171s0b0': [[16, 44], [84, 18]]}, [[16, 44], [84, 18], 'pass'], [84, 18, 4.2], [], []), ('p-89', 0, 'red card in the 55th minute: the wide man sprints the long diagonal back inside to the ringed compact block, ten men closing ranks', {'us8': [[26, 19], [30, 22]], 'us7': [[86, 12], [22, 44]], 'us10': [[86, 46], [80, 45]], 'us11': [[9, 21], [13, 26]], 'us3': [[36, 12], [39, 17]], 'us4': [[79, 30], [73, 31]], 'us5': [[76, 7], [71, 12]], 'us2': [[67, 33], [63, 38]], 'us9': [[12, 34], [18, 31]], 'them10': [[46, 8], [39, 9]], 'them9': [[11, 10], [12, 17]]}, {'ball': [[50, 30], [58, 26]]}, [[86, 12], [22, 44], 'run'], [22, 44, 4.2], [], []), ('l1-3', 0, 'build-up manufactures the free player: the diagonal pass travels into the marked spare zone to the ringed free man the press cannot reach', {'w5l13s0p0': [[46, 11], [41, 14]], 'w5l13s0p1': [[44, 45], [37, 45]], 'w5l13s0p2': [[13, 31], [14, 26]], 'w5l13s0p3': [[78, 35], [75, 39]], 'w5l13s0p4': [[14, 46], [82, 14]], 'w5l13s0p5': [[68, 41], [66, 35]], 'w5l13s0p6': [[92, 18], [86, 22]], 'w5l13s0p7': [[59, 9], [54, 13]], 'w5l13s0p8': [[36, 20], [29, 17]]}, {'w5l13s0b0': [[14, 46], [82, 14]]}, [[14, 46], [82, 14], 'pass'], [82, 14, 4.2], [[72, 6, 20, 16]], []), ('l4-54', 2, 'four-goal shooting game in the marked square: the diagonal pass picks the ringed far goal between its cone posts, guards stretched four ways', {'g1us49m': [[44, 35], [41, 41]], 'g2us49n': [[90, 8], [91, 14]], 'g3us49o': [[16, 14], [86, 30]], 'g4us49p': [[54, 12], [50, 8]], 'm5them49q': [[56, 45], [51, 46]], 'm6them49r': [[81, 9], [84, 16]]}, {'b49s': [[16, 14], [86, 30]]}, [[16, 14], [86, 30], 'pass'], [86, 30, 4.2], [[28, 12, 44, 36]], [[10, 26], [10, 34], [90, 26], [90, 34], [46, 8], [54, 8], [46, 52], [54, 52]]), ('l1', 7, 'deny the centre, concede the ball: the pressing run shepherds play the long diagonal out to the ringed wide lane, centre kept shut', {'g10us079': [[47, 10], [44, 14]], 'g7us07a': [[12, 22], [10, 27]], 'g11us07b': [[80, 31], [83, 37]], 'g4them07c': [[79, 10], [72, 13]], 'g5them07d': [[23, 8], [29, 8]], 'g6them07e': [[9, 45], [8, 52]], 'g2them07f': [[90, 44], [89, 51]], 'g3them07g': [[36, 10], [36, 17]], 'g8them07h': [[20, 30], [15, 33]], 'm9us07i': [[70, 44], [14, 12]]}, {'b07j': [[38, 30], [46, 26]]}, [[70, 44], [14, 12], 'press'], [14, 12, 4.2], [], []), ('l6-43', 0, 'colour game, two offence teams together: the long diagonal keeps the ball inside the marked area to the ringed far attacker, possession shared', {'us1': [[78, 8], [82, 14]], 'us2': [[57, 44], [52, 49]], 'us3': [[36, 12], [41, 14]], 'us4': [[21, 8], [13, 8]], 'third5': [[22, 43], [19, 37]], 'third6': [[91, 21], [90, 26]], 'third7': [[14, 16], [84, 44]], 'third8': [[92, 34], [87, 33]], 'them9': [[45, 40], [45, 48]], 'them10': [[25, 31], [29, 36]], 'them11': [[77, 19], [79, 24]], 'them12': [[75, 30], [69, 27]]}, {'ball': [[14, 16], [84, 44]]}, [[14, 16], [84, 44], 'pass'], [84, 44, 4.2], [[14, 10, 72, 40]], []), ('l7-16', 0, 'keep it in one square, then switch: the diagonal pass leaves the marked left square for the ringed receiver in the right square', {'w5l716s0p0': [[66, 8], [61, 8]], 'w5l716s0p1': [[81, 45], [84, 40]], 'w5l716s0p2': [[44, 7], [41, 14]], 'w5l716s0p3': [[91, 12], [83, 10]], 'w5l716s0p4': [[26, 20], [28, 15]], 'w5l716s0p5': [[77, 32], [72, 38]], 'w5l716s0p6': [[43, 43], [37, 42]], 'w5l716s0p7': [[46, 20], [51, 16]], 'w5l716s0p8': [[18, 42], [82, 18]], 'w5l716s0p9': [[86, 29], [79, 29]], 'w5l716s0p10': [[57, 44], [58, 39]], 'w5l716s0p11': [[32, 46], [33, 52]]}, {'w5l716s0b0': [[18, 42], [82, 18]]}, [[18, 42], [82, 18], 'pass'], [82, 18, 4.2], [[10, 12, 34, 36], [56, 12, 34, 36]], []), ('l4-110', 3, 'pathway through the ages: the long diagonal run climbs from the youngest group to the ringed oldest selection age, one road travelled', {'us4': [[87, 34], [89, 27]], 'us5': [[31, 9], [35, 13]], 'us6': [[78, 33], [77, 26]], 'us8': [[43, 11], [49, 12]], 'us10': [[22, 30], [20, 35]], 'us7': [[65, 40], [62, 34]], 'us9': [[14, 46], [84, 16]], 'them9': [[79, 8], [74, 12]], 'them10': [[32, 23], [38, 26]], 'them4': [[13, 29], [9, 24]]}, {'ball': [[45, 33], [53, 29]]}, [[14, 46], [84, 16], 'run'], [84, 16, 4.2], [], []), ('l4-80', 2, 'learning to train is a long process: the diagonal run crosses the whole pitch to the ringed far stage, education taken slowly', {'us4': [[35, 40], [30, 43]], 'us5': [[58, 46], [64, 44]], 'us6': [[78, 12], [84, 15]], 'us8': [[46, 45], [47, 39]], 'us10': [[16, 14], [82, 46]], 'us7': [[87, 12], [91, 9]], 'us9': [[11, 31], [17, 31]], 'them9': [[68, 20], [66, 27]], 'them10': [[43, 8], [46, 12]], 'them4': [[78, 29], [73, 32]]}, {'ball': [[45, 32], [53, 28]]}, [[16, 14], [82, 46], 'run'], [82, 46, 4.2], [], []), ('p-06', 2, 'two clubs, one player, role not money: the diagonal pass finds the ringed role he will actually play, not the bigger badge', {'us4': [[53, 7], [48, 9]], 'us5': [[91, 30], [84, 29]], 'us6': [[89, 43], [87, 50]], 'us8': [[68, 9], [63, 12]], 'us10': [[18, 44], [84, 20]], 'us7': [[90, 9], [84, 11]], 'us9': [[14, 9], [20, 10]], 'them9': [[32, 8], [37, 10]], 'them10': [[32, 21], [37, 21]], 'them4': [[47, 42], [44, 47]]}, {'ball': [[18, 44], [84, 20]]}, [[18, 44], [84, 20], 'pass'], [84, 20, 4.2], [], []), ('p-100', 2, 'one clip, one sentence on Thursday: the long diagonal carries the single clear message to the ringed receiver, nothing else to decode', {'us4': [[14, 45], [18, 49]], 'us5': [[14, 30], [20, 28]], 'us6': [[44, 41], [50, 41]], 'us8': [[54, 8], [58, 14]], 'us10': [[11, 8], [9, 14]], 'us7': [[81, 7], [77, 14]], 'us9': [[84, 42], [18, 16]], 'them9': [[88, 29], [89, 36]], 'them10': [[23, 42], [30, 39]], 'them4': [[76, 30], [82, 30]]}, {'ball': [[84, 42], [18, 16]]}, [[84, 42], [18, 16], 'pass'], [18, 16, 4.2], [], []), ('p-22', 1, 'academy boy or expensive signing: the diagonal pass backs the ringed academy player in the space the signing would have bought', {'us4': [[15, 42], [8, 41]], 'us5': [[34, 42], [29, 40]], 'us6': [[89, 31], [83, 32]], 'us8': [[42, 8], [45, 15]], 'us10': [[14, 31], [8, 27]], 'us7': [[14, 18], [82, 44]], 'us9': [[90, 21], [86, 24]], 'them9': [[26, 9], [30, 14]], 'them10': [[59, 8], [54, 11]], 'them4': [[22, 32], [28, 33]]}, {'ball': [[14, 18], [82, 44]]}, [[14, 18], [82, 44], 'pass'], [82, 44, 4.2], [], []), ('l4-162', 0, 'between, beside, behind: the long pass travels through zone A and past the beside zones to the ringed man behind the last line in zone C', {'them7': [[22, 45], [20, 39]], 'them9': [[69, 11], [75, 13]], 'them10': [[21, 8], [19, 13]], 'them12': [[77, 43], [75, 38]], 'us6': [[44, 8], [51, 10]], 'us9': [[14, 30], [86, 30]], 'us11': [[88, 11], [84, 16]]}, {'ball': [[14, 30], [86, 30]]}, [[14, 30], [86, 30], 'pass'], [86, 30, 4.2], [[38, 10, 14, 40], [58, 6, 16, 12], [58, 42, 16, 12], [80, 10, 14, 40]], []), ('l4-137', 0, 'back-to-back goals in the centre: the diagonal pass escapes the marked centre to the ringed side overload, three against two', {'w10l4137s0p0': [[21, 11], [15, 13]], 'w10l4137s0p1': [[44, 12], [49, 12]], 'w10l4137s0p2': [[59, 7], [61, 14]], 'w10l4137s0p3': [[16, 44], [84, 16]], 'w10l4137s0p4': [[55, 43], [52, 39]], 'w10l4137s0p5': [[32, 10], [29, 15]], 'w10l4137s0p6': [[45, 23], [37, 24]], 'w10l4137s0p7': [[25, 31], [20, 26]], 'w10l4137s0p8': [[89, 43], [86, 49]], 'w10l4137s0p9': [[10, 30], [9, 37]]}, {'w10l4137s0b0': [[16, 44], [84, 16]]}, [[16, 44], [84, 16], 'pass'], [84, 16, 4.2], [[40, 20, 20, 20]], [[48, 24], [48, 36], [52, 24], [52, 36]]), ('l4-130', 2, 'two-zone game, two separate battles: the long diagonal crosses from the marked first zone to the ringed receiver winning the second battle', {'w10l4130s2p0': [[54, 19], [49, 15]], 'w10l4130s2p1': [[87, 12], [91, 8]], 'w10l4130s2p2': [[55, 8], [57, 14]], 'w10l4130s2p3': [[91, 34], [85, 34]], 'w10l4130s2p4': [[89, 21], [83, 20]], 'w10l4130s2p5': [[12, 7], [8, 10]], 'w10l4130s2p6': [[45, 42], [43, 48]], 'w10l4130s2p7': [[54, 42], [50, 39]], 'w10l4130s2p8': [[25, 10], [31, 8]], 'w10l4130s2p9': [[14, 16], [84, 44]], 'w10l4130s2p10': [[81, 30], [77, 34]], 'w10l4130s2p11': [[77, 22], [71, 22]], 'w10l4130s2p12': [[77, 11], [75, 16]], 'w10l4130s2p13': [[10, 32], [12, 27]], 'w10l4130s2p14': [[45, 8], [39, 13]], 'w10l4130s2p15': [[64, 12], [70, 10]]}, {'w10l4130s2b0': [[14, 16], [84, 44]]}, [[14, 16], [84, 44], 'pass'], [84, 44, 4.2], [[10, 12, 38, 36], [52, 12, 38, 36]], []), ('l6-49', 0, 'neutral wingers stretch the game: the long diagonal reaches the ringed neutral winger in the marked wing zone, pitch made wide', {'w9l649s0p0': [[33, 45], [38, 45]], 'w9l649s0p1': [[10, 13], [16, 16]], 'w9l649s0p2': [[45, 42], [51, 43]], 'w9l649s0p3': [[23, 22], [20, 27]], 'w9l649s0p4': [[32, 7], [33, 13]], 'w9l649s0p5': [[13, 30], [8, 25]], 'w9l649s0p6': [[90, 8], [92, 13]], 'w9l649s0p7': [[36, 22], [43, 21]], 'w9l649s0p8': [[75, 46], [80, 52]], 'w9l649s0p9': [[42, 13], [48, 15]], 'w9l649s0p10': [[80, 34], [85, 29]], 'w9l649s0p11': [[16, 42], [84, 16]]}, {'w9l649s0b0': [[16, 42], [84, 16]]}, [[16, 42], [84, 16], 'pass'], [84, 16, 4.2], [[30, 14, 40, 32], [8, 6, 16, 20], [8, 34, 16, 20], [76, 6, 16, 20], [76, 34, 16, 20]], [])]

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
    frag = {"lane": "visuals-quality15",
            "rule": "16 weakest q=5 scenes after quality4 through quality14 (longest arrow 19.40-24.66, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality15-recompose",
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
    note = (" Quality15 recompose (2026-12-30): 16 weakest q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality15 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality15-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
