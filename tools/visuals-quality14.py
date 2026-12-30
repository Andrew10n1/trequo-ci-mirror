#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 14 (2026-12-30).

Base main e0c5aa99efc8a0e7dc1f46b31b2ad1bda0d63f69 (tree
0ff399509882c69b47e2b845fbf43c36dbce6c16, verified live via
GitHub Trequo connector API-only, no tarball: recursive tree
3304 entries not truncated, no visuals-quality14 path at base;
content/scene-pitch.json 7924775 B blob b37d6931 +
curriculum.json 19834437 B blob ba403422 fetched as git
blobs, blob SHA verified; quality4-13 generator blobs fetched
and SHA-verified likewise).
Shared JSONs at base still carry the pre-quality4-13 scenes
(generators landed through train49, shared assets not yet
regenerated), so the candidate pool is measured after
applying the quality4 through quality13 generators on
scratch copies: strict-Tifo 1777/1777 = 100% of the strict
entity-presence definition, arrowless 0, quality-weak
q>=7 0/1777, q>=6 0/1777 candidate, q>=5 41/1777. The
q>=7 and q>=6 tiers are exhausted candidate, so this batch
continues the q=5 craft tier: the 16 weakest q=5 scenes
(longest arrow 18.00-19.38, sub-rank longest-arrow
ascending). Remaining q>=5 pool after: 25/1777 candidate.
Scenes are disjoint from quality4-13, so apply order versus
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

Expected after quality4-13: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 41/1777 -> 25/1777, batch
q sum 80 -> 20 (residual q is format size only: entity/
player/zone counts preserved, e.g. 11-player and 4-zone
formats cannot reach q=0 without falsifying the format).
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality14.py fragment [--root .] [--out f.json]
  visuals-quality14.py apply    [--root .]  # integrator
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
 ('p-119', 0, 'deep block, fast counter against the better side: the long diagonal breaks from the marked deep zone to the ringed outlet before the favourites reset', {'us1': [[80, 10], [87, 7]], 'us3': [[36, 40], [43, 37]], 'us4': [[80, 20], [84, 26]], 'us5': [[25, 50], [18, 53]], 'us2': [[36, 50], [42, 46]], 'us6': [[58, 40], [62, 46]], 'us9': [[18, 42], [84, 16]], 'us7': [[25, 10], [31, 14]], 'them10': [[69, 30], [66, 23]], 'them4': [[69, 50], [75, 46]], 'them5': [[47, 10], [54, 7]]}, {'ball': [[18, 42], [84, 16]]}, [[18, 42], [84, 16], 'pass'], [84, 16, 4.2], [[10, 32, 28, 22]], []),
 ('l2-19', 1, 'formation arithmetic has legs: the diagonal pass finds the ringed spare man the numbers promised, shape turned into a free player', {'w4l219s1p0': [[15, 51], [22, 48]], 'w4l219s1p1': [[59, 11], [63, 17]], 'w4l219s1p2': [[70, 51], [74, 45]], 'w4l219s1p3': [[37, 21], [44, 18]], 'w4l219s1p4': [[16, 14], [82, 44]], 'w4l219s1p5': [[26, 41], [32, 45]], 'w4l219s1p6': [[37, 41], [43, 45]], 'w4l219s1p7': [[70, 11], [77, 8]], 'w4l219s1p8': [[15, 41], [8, 44]]}, {'w4l219s1b0': [[16, 14], [82, 44]]}, [[16, 14], [82, 44], 'pass'], [82, 44, 4.2], [], []),
 ('l4-186', 2, 'magic men session: the touchline player joins from the marked strip and the long pass makes the 5v4 overload real at the ringed far side', {'w6l4186s2p0': [[71, 12], [77, 8]], 'w6l4186s2p1': [[82, 32], [75, 35]], 'w6l4186s2p2': [[27, 12], [20, 15]], 'w6l4186s2p3': [[71, 42], [65, 38]], 'w6l4186s2p4': [[49, 42], [53, 48]], 'w6l4186s2p5': [[27, 22], [21, 26]], 'w6l4186s2p6': [[38, 42], [32, 46]], 'w6l4186s2p7': [[14, 12], [86, 38]], 'w6l4186s2p8': [[38, 32], [42, 38]]}, {'w6l4186s2b0': [[14, 12], [86, 38]]}, [[14, 12], [86, 38], 'pass'], [86, 38, 4.2], [[8, 6, 84, 10]], []),
 ('l6-24', 1, 'dribble across, then the 1:1: the long carry crosses every marked quarter to the ringed duel, defender dragged out of his zone', {'w5l624s1p0': [[39, 10], [32, 13]], 'w5l624s1p1': [[61, 40], [55, 44]], 'w5l624s1p2': [[16, 44], [80, 18]], 'w5l624s1p3': [[72, 40], [66, 44]], 'w5l624s1p4': [[61, 10], [54, 13]]}, {'w5l624s1b0': [[49, 29], [57, 25]]}, [[16, 44], [80, 18], 'run'], [80, 18, 4.2], [[10, 8, 22, 16], [38, 8, 22, 16], [66, 8, 22, 16], [38, 36, 22, 16]], []),
 ('l4-146', 3, 'outside space always covered: the long diagonal reaches the ringed wide man in the marked outside strip, someone always owns the flank', {'w8l4146s3p0': [[20, 14], [84, 48]], 'w8l4146s3p1': [[80, 41], [87, 38]], 'w8l4146s3p2': [[14, 21], [17, 28]], 'w8l4146s3p3': [[36, 51], [42, 47]], 'w8l4146s3p4': [[25, 51], [29, 45]], 'w8l4146s3p5': [[14, 41], [10, 47]], 'w8l4146s3p6': [[80, 11], [87, 8]], 'w8l4146s3p7': [[58, 31], [62, 25]], 'w8l4146s3p8': [[25, 41], [29, 35]], 'w8l4146s3p9': [[47, 21], [40, 24]]}, {'w8l4146s3b0': [[20, 14], [84, 48]]}, [[20, 14], [84, 48], 'pass'], [84, 48, 4.2], [[8, 44, 84, 10]], []),
 ('l4-127', 2, 'wave game: the coach-fed wave surges on the long diagonal through the marked wave area to the ringed overload, duel grown into numbers', {'w4l4127s2p0': [[81, 32], [74, 35]], 'w4l4127s2p1': [[70, 52], [64, 48]], 'w4l4127s2p2': [[18, 16], [82, 42]], 'w4l4127s2p3': [[70, 22], [63, 25]], 'w4l4127s2p4': [[59, 12], [53, 16]]}, {'w4l4127s2b0': [[46, 27], [54, 23]]}, [[18, 16], [82, 42], 'run'], [82, 42, 4.2], [[30, 10, 40, 40]], [[30, 10], [70, 10], [30, 50], [70, 50]]),
 ('l4-45', 3, 'four attackers against two and a keeper: the diagonal pass beats the eight-second clock to the ringed finisher between the cone goal posts', {'g1us43c': [[49, 10], [55, 14]], 'm9them43d': [[18, 44], [84, 20]], 'm7them43e': [[27, 10], [34, 7]], 'm5them43f': [[60, 10], [64, 16]], 'm3them43g': [[38, 30], [32, 26]], 'm4us43h': [[16, 30], [23, 27]], 'm2us43i': [[71, 10], [77, 14]]}, {'b43j': [[18, 44], [84, 20]]}, [[18, 44], [84, 20], 'pass'], [84, 20, 4.2], [], [[84, 14], [84, 26]]),
 ('l4-102', 3, 'varied games build fitness: the long diagonal run crosses the whole pitch to the ringed next activity, variety as the training load', {'us3': [[28, 11], [22, 7]], 'us4': [[83, 41], [77, 37]], 'us5': [[61, 21], [67, 25]], 'us2': [[28, 51], [34, 47]], 'us8': [[28, 31], [22, 35]], 'us10': [[17, 51], [23, 47]], 'us9': [[16, 18], [84, 42]], 'them6': [[72, 31], [76, 25]], 'them4': [[50, 21], [43, 24]], 'them5': [[83, 21], [80, 14]]}, {'ball': [[48, 29], [56, 25]]}, [[16, 18], [84, 42], 'run'], [84, 42, 4.2], [], []),
 ('l4-65', 1, 'one short hint beside the pitch: the long diagonal pass carries the single concrete phrase to the ringed receiver, nothing else to read', {'us3': [[69, 22], [66, 15]], 'us4': [[47, 22], [40, 25]], 'us5': [[36, 42], [42, 46]], 'us2': [[25, 52], [31, 48]], 'us8': [[69, 12], [75, 8]], 'us10': [[84, 44], [18, 16]], 'us9': [[47, 52], [54, 49]], 'them6': [[25, 12], [31, 16]], 'them4': [[69, 42], [63, 46]], 'them5': [[25, 42], [18, 45]]}, {'ball': [[84, 44], [18, 16]]}, [[84, 44], [18, 16], 'pass'], [18, 16, 4.2], [], []),
 ('l4-67', 1, 'harder and easier in the same session: the straight run crosses all three marked demand lanes to the ringed level that fits the player', {'us7': [[15, 40], [11, 46]], 'us9': [[81, 20], [78, 13]], 'us11': [[14, 30], [86, 30]], 'us10': [[15, 10], [9, 14]]}, {'ball': [[50, 27], [58, 23]]}, [[14, 30], [86, 30], 'run'], [86, 30, 4.2], [[12, 6, 76, 12], [12, 24, 76, 12], [12, 42, 76, 12]], [[30, 12], [30, 48], [66, 12], [66, 48]]),
 ('l6-33', 0, 'fetch a ball and restart at once: the sprint back from the cone store to the ringed restart zone kills the dead time between repetitions', {'w5l633s0p0': [[82, 41], [88, 45]], 'w5l633s0p1': [[60, 31], [67, 28]], 'w5l633s0p2': [[71, 51], [77, 47]], 'w5l633s0p3': [[84, 14], [20, 44]], 'w5l633s0p4': [[71, 41], [78, 38]]}, {'w5l633s0b0': [[46, 28], [54, 24]]}, [[84, 14], [20, 44], 'run'], [20, 44, 4.2], [[12, 36, 24, 16]], [[78, 8], [84, 8], [90, 8], [78, 20], [84, 20], [90, 20]]),
 ('l2-19', 0, 'every machine keeps a ghost: the diagonal pass finds the ringed spare man haunting the marked space between the two zones', {'w4l219s0p0': [[28, 22], [35, 19]], 'w4l219s0p1': [[61, 32], [67, 28]], 'w4l219s0p2': [[28, 52], [22, 48]], 'w4l219s0p3': [[50, 42], [56, 38]], 'w4l219s0p4': [[39, 32], [42, 39]], 'w4l219s0p5': [[16, 42], [80, 14]], 'w4l219s0p6': [[39, 12], [45, 16]], 'w4l219s0p7': [[72, 32], [75, 39]]}, {'w4l219s0b0': [[16, 42], [80, 14]]}, [[16, 42], [80, 14], 'pass'], [80, 14, 4.2], [[12, 36, 26, 16], [62, 8, 26, 16]], []),
 ('l4-40', 2, 'monthly rules get harder: the diagonal pass puts the ringed third attacker into the far marked third, all three beyond halfway at the goal', {'us9': [[20, 16], [84, 40]], 'us7': [[58, 30], [62, 24]], 'us5': [[36, 10], [29, 13]], 'them4': [[25, 30], [29, 24]], 'them6': [[14, 10], [17, 17]]}, {'ball': [[20, 16], [84, 40]]}, [[20, 16], [84, 40], 'pass'], [84, 40, 4.2], [[10, 8, 24, 44], [38, 8, 24, 44], [66, 8, 24, 44]], [[66, 14], [66, 46]]),
 ('f-11', 2, 'the slow substitution burns a minute: the substitute sprints the long diagonal to the ringed position while the game refuses to wait', {'w6f11s2p0': [[81, 11], [88, 8]], 'w6f11s2p1': [[14, 44], [82, 18]], 'w6f11s2p2': [[70, 11], [74, 17]], 'w6f11s2p3': [[81, 31], [87, 27]], 'w6f11s2p4': [[59, 21], [55, 27]], 'w6f11s2p5': [[81, 41], [87, 37]]}, {'w6f11s2b0': [[49, 27], [57, 23]]}, [[14, 44], [82, 18], 'run'], [82, 18, 4.2], [], []),
 ('b-09', 2, 'free kick near goal, rebound owned: the diagonal delivery reaches the ringed second-ball hunter at the edge of the marked box', {'us10': [[24, 44], [84, 16]], 'us8': [[38, 52], [32, 48]], 'us9': [[38, 42], [44, 38]], 'us6': [[71, 12], [65, 16]], 'them1': [[60, 32], [66, 28]], 'them4': [[16, 12], [20, 18]], 'them5': [[38, 32], [44, 28]]}, {'ball': [[24, 44], [84, 16]]}, [[24, 44], [84, 16], 'pass'], [84, 16, 4.2], [[68, 8, 26, 20]], []),
 ('l6-27', 1, 'keeper joins the attack, 3 against 2 plus 1: the keeper travels the long diagonal out of the marked quarters to the ringed overload point', {'w6l627s1p0': [[28, 30], [32, 36]], 'w6l627s1p1': [[72, 40], [68, 46]], 'w6l627s1p2': [[61, 30], [55, 26]], 'w6l627s1p3': [[17, 10], [10, 13]], 'w6l627s1p4': [[28, 50], [22, 46]], 'w6l627s1p5': [[18, 44], [82, 18]]}, {'w6l627s1b0': [[18, 44], [82, 18]]}, [[18, 44], [82, 18], 'pass'], [82, 18, 4.2], [[10, 8, 22, 16], [38, 8, 22, 16], [66, 8, 22, 16], [38, 36, 22, 16]], []),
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
    frag = {"lane": "visuals-quality14",
            "rule": "16 weakest q=5 scenes after quality4 through quality13 (longest arrow 18.00-19.38, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality14-recompose",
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
    note = (" Quality14 recompose (2026-12-30): 16 weakest q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality14 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality14-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
