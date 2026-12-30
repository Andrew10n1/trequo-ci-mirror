#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 32, sixteenth q=4 batch (2026-12-31).

Base main a9a8a39b4baa1660f0a0de1035a467f1b4a97cc4 (tree
7bf919735962ec11312b3844fb373ffe1f65087d, train68+redfix, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and android curriculum.json blob ba403422 19834437 B
fetched as git blobs, SHA-verified; quality4-31 fragment
blobs fetched and SHA-verified likewise; tools/
visuals-quality32.py, tests/visuals-quality32.test.js and
the quality32 fragment absent at base, 404, quality31
present). Shared JSONs at base still carry pre-quality4
scenes, so candidate pool measured after applying
quality4-31 fragments on scratch copies: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 37/1777, reproducing the brief candidate exactly
(pristine q>=6 63/1777, q>=5 200/1777, q>=4 470/1777).
This batch takes the next 16 q=4 scenes in scene-pitch
file order, skipping eleven floor-locked scenes only:
l4-18[1], l4-131[2], l7-16[1], l4-141[0], l4-186[0],
l6-39[0], l6-49[0], l6-48[0], l4-129[3], l4-130[3] and
l6-45[3] (18-22 entities +2, 10-13 players +1, 3-5 zones
+1 = 4 minimum); none can improve without falsifying the
format, so the next scenes take their slots. Targets:
l4-19[2], l4-44[3], l4-47[1], l4-47[2], l4-47[3],
l4-172[0], l4-180[0], l7-6[3], p-71[1], p-73[1],
p-101[0], l4-82[2], l4-89[3], l4-91[1], l4-96[4],
l4-100[1]. Scenes disjoint from quality4-31,
order-independent. Batch q sum 64 -> 6: thirteen scenes
reach q=0, one q=1 (15 entities), one q=2 (15 entities
and 5 zones), one q=3 (22 entities, 15 players), format
floors preserved, not skipped work. Arrowless 0/1777 and
strict 1777/1777 already at ceiling candidate; this is
quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene (two
competing arrows in eleven scenes become the one caption
arrow, as the rubric requires). Each scene recomposed
wholesale with its own concept geometry: ONE huge arrow
(64.4-76.6 units) that is the caption action, ring on
focal figure at arrow head, quiet supporting figures
spread full pitch, every player moves >=4.0, no two
scenes share player-path geometry. Entities carry no
colour; renderer owns gold #E3C078 on deep violet
#201438, exactly the existing 2 board styles, no Tifo
assets/geometry copied.

Expected after quality4-31: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 37/1777 -> 21/1777, batch q sum 64 -> 6.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof. Checklist 9/11 = 82% proven-complete items (NOT
app quality), no checklist flip claimed.

Usage:
  visuals-quality32.py fragment [--root .] [--out f.json]
  visuals-quality32.py apply    [--root .]  # integrator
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
HAND = [('l4-19', 2, 'risk and security balanced: the long ball finds the ringed nine on the balance point, cover behind and ambition ahead in one picture', {'fzl419s2p0': [[22, 24], [28, 27]], 'fzl419s2p1': [[76, 47], [82, 50]], 'fzl419s2p2': [[72, 17], [82, 22]], 'fzl419s2p3': [[25, 16], [31, 19]], 'fzl419s2p4': [[28, 38], [34, 41]]}, {'fzl419s2b0': [[14, 46], [82, 22]]}, [[14, 46], [82, 22], 'pass'], [82, 22, 4.2], [], []), ('l4-44', 3, 'right winger through the cone gate: the long dribble run beats the keeper to his near post, ringed seven deciding before the foot leaves the line', {'fzl444s3p0': [[40, 40], [34, 44]], 'fzl444s3p1': [[92, 34], [84, 40]], 'fzl444s3p2': [[20, 30], [14, 34]], 'fzl444s3p3': [[76, 15], [70, 19]]}, {'fzl444s3b0': [[74, 46], [84, 40]]}, [[12, 14], [84, 40], 'run'], [84, 40, 4.2], [], [[52, 10], [52, 22], [52, 38], [52, 50]]), ('l4-47', 1, 'race for the still ball: keeper and ringed nine sprint from opposite sides, the long run winning the loose ball outside the area', {'fzl447s1p0': [[9, 17], [14, 12]], 'fzl447s1p1': [[72, 32], [80, 24]]}, {'fzl447s1b0': [[70, 30], [80, 24]]}, [[14, 44], [80, 24], 'run'], [80, 24, 4.2], [], [[46, 16], [46, 44]]), ('l4-47', 2, 'come out, never wait: the ringed keeper charges the pushed-ahead ball, the long closing run shrinking the angle before the shot', {'fzl447s2p0': [[32, 28], [24, 20]], 'fzl447s2p1': [[29, 52], [24, 47]]}, {'fzl447s2b0': [[14, 26], [24, 20]]}, [[86, 46], [24, 20], 'press'], [24, 20, 4.2], [], [[58, 14], [58, 46]]), ('l4-47', 3, 'the sweat box: four attackers come from four sides, the ringed keeper owning the square as the long press run closes the first attack', {'fzl447s3p0': [[19, 45], [30, 42]], 'fzl447s3p1': [[35, 50], [42, 48]], 'fzl447s3p2': [[83, 15], [90, 13]], 'fzl447s3p3': [[76, 52], [83, 50]], 'fzl447s3p4': [[83, 35], [90, 33]]}, {'fzl447s3b0': [[20, 48], [30, 42]]}, [[88, 14], [30, 42], 'press'], [30, 42, 4.2], [[18, 18, 24, 24]], []), ('l4-172', 0, 'five against ten for fifteen minutes: ten attackers spread the pitch, the ringed one anchoring five defenders as the long squeeze run holds the middle', {'fzl4172s0p0': [[30, 9], [23, 12]], 'fzl4172s0p1': [[82, 24], [75, 27]], 'fzl4172s0p2': [[85, 48], [78, 51]], 'fzl4172s0p3': [[35, 48], [28, 51]], 'fzl4172s0p4': [[73, 38], [66, 41]], 'fzl4172s0p5': [[65, 46], [58, 49]], 'fzl4172s0p6': [[24, 48], [17, 51]], 'fzl4172s0p7': [[70, 12], [63, 9]], 'fzl4172s0p8': [[45, 12], [38, 9]], 'fzl4172s0p9': [[49, 29], [42, 32]], 'fzl4172s0p10': [[89, 13], [78, 18]], 'fzl4172s0p11': [[83, 29], [90, 32]], 'fzl4172s0p12': [[76, 14], [69, 17]], 'fzl4172s0p13': [[17, 32], [10, 35]], 'fzl4172s0p14': [[16, 13], [9, 10]]}, {'fzl4172s0b0': [[68, 24], [78, 18]]}, [[12, 50], [78, 18], 'press'], [78, 18, 4.2], [], [[40, 8], [40, 52]]), ('l4-180', 0, 'team pursuit raid: steal into the other half through the zones, then the ringed seven dribbles the long way home', {'fzl4180s0p0': [[74, 38], [84, 44]], 'fzl4180s0p1': [[19, 14], [25, 10]]}, {'fzl4180s0b0': [[74, 50], [84, 44]]}, [[16, 12], [84, 44], 'run'], [84, 44, 4.2], [[8, 8, 16, 12], [8, 40, 16, 12], [42, 24, 16, 12], [76, 8, 16, 12], [76, 40, 16, 12]], [[34, 18], [34, 42], [62, 30]]), ('l7-6', 3, 'two opponents on the whiteboard: the long diagonal switches the picture from the first opponent to the ringed nine against the second', {'fzl76s3p0': [[74, 44], [68, 41]], 'fzl76s3p1': [[65, 14], [59, 11]], 'fzl76s3p2': [[80, 34], [74, 31]], 'fzl76s3p3': [[74, 21], [68, 18]], 'fzl76s3p4': [[92, 47], [82, 42]]}, {'fzl76s3b0': [[14, 16], [82, 42]]}, [[14, 16], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('p-71', 1, 'the one clip that changes everything: ten presses the loss, six follows, the ringed ten landing the long press run on the ball', {'anp71s1p0': [[70, 15], [80, 20]], 'anp71s1p1': [[79, 48], [85, 51]], 'anp71s1p2': [[35, 45], [41, 48]], 'anp71s1p3': [[54, 27], [60, 30]], 'anp71s1p4': [[31, 13], [37, 10]], 'anp71s1p5': [[17, 47], [23, 50]], 'anp71s1p6': [[55, 12], [61, 9]]}, {'anp71s1b0': [[70, 26], [80, 20]]}, [[16, 48], [80, 20], 'press'], [80, 20, 4.2], [], []), ('p-73', 1, 'cut live, shown at half-time: the loss is clipped as it happens and the ringed ten closes it inside the marked zone', {'anp73s1p0': [[36, 12], [26, 18]], 'anp73s1p1': [[72, 36], [66, 40]], 'anp73s1p2': [[47, 27], [41, 31]], 'anp73s1p3': [[24, 47], [18, 51]], 'anp73s1p4': [[81, 44], [87, 48]], 'anp73s1p5': [[76, 12], [70, 16]], 'anp73s1p6': [[53, 32], [47, 36]]}, {'anp73s1b0': [[16, 24], [26, 18]]}, [[86, 44], [26, 18], 'press'], [26, 18, 4.2], [[14, 8, 34, 24]], []), ('p-101', 0, 'pressing often is not pressing well: the ringed ten picks the one real trigger inside the zone instead of chasing every pass', {'anp101s0p0': [[70, 52], [78, 44]], 'anp101s0p1': [[22, 37], [27, 32]], 'anp101s0p2': [[56, 44], [61, 49]], 'anp101s0p3': [[8, 14], [13, 9]], 'anp101s0p4': [[44, 48], [49, 43]], 'anp101s0p5': [[84, 51], [89, 46]], 'anp101s0p6': [[17, 35], [12, 30]]}, {'anp101s0b0': [[68, 50], [78, 44]]}, [[14, 14], [78, 44], 'press'], [78, 44, 4.2], [[62, 30, 30, 22]], []), ('l4-82', 2, 'one against three with the ball: the ringed ten drives the long diagonal through the zone, three opponents converging too late', {'anl482s2p0': [[92, 26], [84, 18]], 'anl482s2p1': [[74, 48], [69, 43]], 'anl482s2p2': [[81, 39], [76, 34]], 'anl482s2p3': [[90, 14], [85, 9]], 'anl482s2p4': [[64, 17], [59, 12]], 'anl482s2p5': [[83, 36], [88, 31]], 'anl482s2p6': [[19, 14], [14, 9]]}, {'anl482s2b0': [[74, 24], [84, 18]]}, [[12, 44], [84, 18], 'run'], [84, 18, 4.2], [[36, 16, 28, 28]], []), ('l4-89', 3, 'in 3v3 nobody hides: the long ball arrives at the ringed ten inside the zone and the decision has to be instant', {'anl489s3p0': [[69, 43], [80, 40]], 'anl489s3p1': [[59, 44], [66, 42]], 'anl489s3p2': [[11, 16], [18, 14]], 'anl489s3p3': [[37, 32], [44, 30]], 'anl489s3p4': [[53, 13], [60, 11]], 'anl489s3p5': [[84, 13], [91, 11]], 'anl489s3p6': [[28, 46], [35, 44]]}, {'anl489s3b0': [[16, 16], [80, 40]]}, [[16, 16], [80, 40], 'pass'], [80, 40, 4.2], [[64, 26, 28, 24]], []), ('l4-91', 1, 'loser leaves, winner attacks the next team: the ringed ten turns the turnover into the long attack through the zone', {'anl491s1p0': [[39, 39], [32, 42]], 'anl491s1p1': [[61, 24], [54, 27]], 'anl491s1p2': [[82, 29], [89, 32]], 'anl491s1p3': [[92, 19], [82, 24]], 'anl491s1p4': [[33, 13], [26, 16]], 'anl491s1p5': [[22, 48], [15, 51]], 'anl491s1p6': [[36, 48], [29, 51]]}, {'anl491s1b0': [[72, 30], [82, 24]]}, [[14, 46], [82, 24], 'run'], [82, 24, 4.2], [[34, 20, 30, 22]], []), ('l4-96', 4, 'a goal on every side: the long switch finds the ringed ten attacking the far goal while both side goals stay guarded', {'anl496s4p0': [[14, 41], [20, 45]], 'anl496s4p1': [[40, 27], [46, 31]], 'anl496s4p2': [[35, 15], [41, 11]], 'anl496s4p3': [[74, 36], [84, 42]], 'anl496s4p4': [[83, 46], [89, 50]], 'anl496s4p5': [[18, 13], [24, 9]], 'anl496s4p6': [[47, 16], [53, 20]]}, {'anl496s4b0': [[12, 18], [84, 42]]}, [[12, 18], [84, 42], 'pass'], [84, 42, 4.2], [], [[48, 10], [48, 30], [48, 50]]), ('l4-100', 1, 'safe body, mind and feelings: the long ball reaches the ringed ten inside the calm zone, support close on every side', {'anl4100s1p0': [[16, 27], [10, 24]], 'anl4100s1p1': [[55, 49], [49, 46]], 'anl4100s1p2': [[22, 12], [16, 9]], 'anl4100s1p3': [[88, 25], [78, 20]], 'anl4100s1p4': [[71, 19], [65, 16]], 'anl4100s1p5': [[46, 32], [40, 29]], 'anl4100s1p6': [[37, 13], [31, 10]]}, {'anl4100s1b0': [[16, 44], [78, 20]]}, [[16, 44], [78, 20], 'pass'], [78, 20, 4.2], [[60, 8, 32, 24]], [])]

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
    frag = {"lane": "visuals-quality32",
            "rule": "next 16 q=4 scenes after quality4 through quality31 (q>=5 pool exhausted candidate, q=4 pool 37/1777; floor-locked l4-18[1], l4-131[2], l7-16[1], l4-141[0], l4-186[0], l6-39[0], l6-49[0], l6-48[0], l4-129[3], l4-130[3] and l6-45[3] skipped, next scenes take slots) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality32-recompose",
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
    note = (" Quality32 recompose (2026-12-31): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality32 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality32-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
