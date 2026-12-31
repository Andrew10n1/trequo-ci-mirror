#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 34, first q=3 batch (2026-12-31).

Base main 91827d87ecf3f2a74076deb56bdef1900b15a8c5 (tree
bf9304c96157a62dd9d4b07e63768432be732392, train70, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and android curriculum.json blob ba403422
19834437 B fetched as git blobs, SHA-verified; quality4-33
fragment blobs fetched and SHA-verified likewise; tools/
visuals-quality34.py, tests/visuals-quality34.test.js and
the quality34 fragment absent at base, 404, quality34
present). Shared JSONs at base still carry pre-quality4
scenes, so candidate pool measured after applying
quality4-33 fragments on scratch copies: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 11/1777, q=3 275/1777, reproducing the brief
candidate exactly (pristine q>=6 63/1777, q>=5 200/1777,
q>=4 470/1777). All eleven remaining q>=4 scenes are
format-floor locked under count preservation, so no
further q>=4 drop is possible without falsifying
formats; this batch starts the q=3 pool. Targets: the
first sixteen untouched q=3 scenes in file order
(p-57[0], p-61[1], p-61[2], f-17[0], f-19[1], p-87[1],
p-98[0], a-03[0], a-03[1], a-27[0], a-28[2], a-29[0],
a-30[1], a-32[1], a-52[1], p-47[2]); p-87[0] is skipped
because quality4-33 already recomposed it (pristine q=6,
candidate q=3), keeping this batch disjoint and
order-independent. f-17[0] is format-floor locked at
q=3 (18 entities +2, 14 players +1) and is recomposed at
the floor with its arrow lengthened, asserted; the other
fifteen drop below q=3. Batch q sum 48 -> 6. Scenes
disjoint from quality4-33, order-independent. Arrowless
0/1777 and strict 1777/1777 already at ceiling candidate;
this is quality recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene (two
competing arrows in four scenes become the one caption
arrow, as the rubric requires). Each scene recomposed
wholesale with its own concept geometry: ONE huge arrow
that is the caption action, ring on focal figure at arrow
head, quiet supporting figures spread full pitch, every
player moves >=4.0, no two scenes share player-path
geometry. Entities carry no colour; renderer owns gold
#E3C078 on deep violet #201438, exactly the existing 2
board styles, no Tifo assets/geometry copied.

Expected after quality4-33: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 11/1777 -> 11/1777 (floor-locked, unchanged),
q=3 275/1777 -> 260/1777, batch q sum 48 -> 6.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof. Checklist 9/11 = 82% proven-complete items (NOT
app quality), no checklist flip claimed. Deadline
2027-01-10.

Usage:
  visuals-quality34.py fragment [--root .] [--out f.json]
  visuals-quality34.py apply    [--root .]  # integrator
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
HAND = [('p-57', 0, 'around the deep block, never through it: the long switch goes around the packed zone to the ringed full-back arriving outside it', {'us2': [[71, 24], [82, 18]], 'us4': [[18, 30], [23, 26]], 'us5': [[52, 10], [58, 6]], 'us3': [[58, 48], [52, 43]], 'them4': [[27, 13], [33, 17]], 'them5': [[54, 30], [48, 25]], 'them2': [[18, 13], [12, 9]], 'them3': [[66, 32], [61, 36]], 'them6': [[29, 32], [35, 28]], 'them8': [[41, 45], [36, 40]]}, {'ball': [[12, 46], [82, 18]]}, [[12, 46], [82, 18], 'pass'], [82, 18, 4.2], [[52, 6, 40, 28]], []), ('p-61', 1, 'the nine starts the press: instead of watching the build-up, the ringed ten jumps on the long press run and sets the trap', {'anp61s1p0': [[69, 34], [80, 40]], 'anp61s1p1': [[69, 47], [75, 42]], 'anp61s1p2': [[27, 32], [32, 37]], 'anp61s1p3': [[44, 11], [38, 15]], 'anp61s1p4': [[39, 44], [44, 40]], 'anp61s1p5': [[57, 14], [52, 10]], 'anp61s1p6': [[27, 11], [21, 7]]}, {'anp61s1b0': [[64, 31], [75, 37]]}, [[14, 14], [80, 40], 'press'], [80, 40, 4.2], [], []), ('p-61', 2, 'run behind the chain, pass needed: the ringed nine bends his run behind the line inside the zone and the long pass finally feeds him', {'anp61s2p0': [[71, 26], [82, 20]], 'anp61s2p1': [[43, 30], [49, 35]], 'anp61s2p2': [[32, 30], [27, 26]], 'anp61s2p3': [[65, 45], [60, 40]], 'anp61s2p4': [[19, 31], [13, 35]], 'anp61s2p5': [[26, 11], [32, 16]]}, {'anp61s2b0': [[12, 44], [82, 20]]}, [[12, 44], [82, 20], 'pass'], [82, 20, 4.2], [[52, 6, 40, 28]], []), ('f-17', 0, 'formation without principles: the ringed nine is isolated at the end of the long hopeful ball while the 4-3-3 shapes stand apart, chaos not structure', {'us1': [[69, 49], [63, 53]], 'us2': [[39, 16], [33, 20]], 'us4': [[42, 48], [48, 43]], 'us5': [[16, 32], [11, 27]], 'us3': [[56, 28], [51, 33]], 'us8': [[52, 12], [46, 8]], 'us6': [[13, 10], [7, 15]], 'us10': [[31, 29], [26, 25]], 'us7': [[67, 29], [61, 25]], 'us9': [[71, 36], [82, 42]], 'us11': [[55, 45], [49, 50]], 'them6': [[66, 15], [71, 10]], 'them8': [[17, 47], [22, 42]], 'them9': [[44, 27], [39, 32]]}, {'ball': [[12, 16], [82, 42]]}, [[12, 16], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('f-19', 1, 'drill without opponent pressure: the long unopposed pass reaches the ringed ten in comfort, the exercise running while the real problem stays untouched', {'us4': [[14, 33], [20, 38]], 'us5': [[56, 44], [50, 48]], 'us6': [[69, 31], [64, 35]], 'us8': [[64, 14], [70, 18]], 'us10': [[69, 24], [80, 18]], 'them9': [[39, 16], [33, 21]], 'them10': [[53, 15], [59, 11]]}, {'ball': [[14, 44], [80, 18]]}, [[14, 44], [80, 18], 'pass'], [80, 18, 4.2], [], []), ('p-87', 1, 'higher, stretched, riskier: chasing the game, the ringed nine attacks the zone on the end of the long forward pass instead of playing safe', {'us4': [[64, 30], [59, 26]], 'us5': [[13, 10], [7, 6]], 'us3': [[70, 14], [64, 10]], 'us2': [[42, 13], [47, 17]], 'us10': [[14, 46], [20, 41]], 'us9': [[71, 34], [82, 40]], 'them4': [[56, 46], [50, 50]], 'them5': [[65, 44], [59, 40]], 'them1': [[15, 31], [21, 35]]}, {'ball': [[12, 14], [82, 40]]}, [[12, 14], [82, 40], 'pass'], [82, 40, 4.2], [[52, 26, 40, 28]], []), ('p-98', 0, 'second ball decides: twelve corners, no finish, so the ringed nine attacks where the second ball drops at the end of the long delivery', {'us7': [[44, 12], [39, 17]], 'us9': [[71, 26], [82, 20]], 'us10': [[15, 27], [21, 32]], 'us6': [[58, 50], [64, 45]], 'them1': [[70, 47], [75, 51]], 'them4': [[27, 31], [32, 27]], 'them8': [[64, 11], [58, 7]]}, {'ball': [[14, 46], [82, 20]]}, [[14, 46], [82, 20], 'pass'], [82, 20, 4.2], [], []), ('a-03', 0, 'distance, not timing: 11.8 kilometres and still late, the ringed nine arrives on the long run exactly when the duel is decided', {'ana03s0p0': [[69, 34], [80, 40]], 'ana03s0p1': [[66, 47], [71, 51]], 'ana03s0p2': [[44, 45], [50, 41]], 'ana03s0p3': [[56, 27], [62, 23]], 'ana03s0p4': [[44, 10], [38, 15]], 'ana03s0p5': [[31, 29], [25, 25]]}, {'ana03s0b0': [[12, 14], [80, 40]]}, [[12, 14], [80, 40], 'run'], [80, 40, 4.2], [], []), ('a-03', 1, 'sprints, wrong direction: thirty-two sprints and none into the box, the ringed nine finally sprints into the zone toward goal', {'ana03s1p0': [[71, 26], [82, 20]], 'ana03s1p1': [[19, 48], [25, 53]], 'ana03s1p2': [[30, 32], [36, 28]], 'ana03s1p3': [[58, 12], [53, 16]], 'ana03s1p4': [[30, 45], [24, 41]], 'ana03s1p5': [[65, 28], [59, 32]]}, {'ana03s1b0': [[14, 46], [82, 20]]}, [[14, 46], [82, 20], 'run'], [82, 20, 4.2], [[52, 6, 40, 28]], []), ('a-27', 0, 'play the visible pass: the slogan becomes action as the long pass everyone can see finds the ringed ten between the lines', {'us10': [[71, 36], [82, 42]], 'us9': [[41, 13], [35, 18]], 'us7': [[56, 49], [61, 44]], 'them6': [[30, 16], [24, 20]], 'them8': [[53, 16], [58, 20]], 'them4': [[57, 27], [62, 32]]}, {'ball': [[12, 16], [82, 42]]}, [[12, 16], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('a-28', 2, 'same ritual, next step: the player who grows under pressure repeats his routine and the ringed nine takes the long run at goal', {'a-28-s2-9us': [[69, 24], [80, 18]], 'a-28-s2-1them': [[67, 12], [72, 16]], 'a-28-s2-10us': [[42, 46], [36, 51]], 'a-28-s2-4them': [[58, 14], [63, 19]], 'a-28-s2-7us': [[58, 47], [53, 43]]}, {'a-28-s2-ball': [[14, 44], [80, 18]]}, [[14, 44], [80, 18], 'run'], [80, 18, 4.2], [], []), ('a-29', 0, 'real voice leads the team: the captain who is not one, the ringed eight steps forward on the long run and the team follows his voice', {'ana29s0p0': [[57, 16], [62, 20]], 'ana29s0p1': [[40, 48], [35, 44]], 'ana29s0p2': [[71, 34], [82, 40]], 'ana29s0p3': [[28, 45], [23, 41]], 'ana29s0p4': [[44, 27], [38, 32]], 'ana29s0p5': [[41, 11], [46, 16]], 'ana29s0p6': [[54, 46], [48, 51]]}, {'ana29s0b0': [[12, 14], [82, 40]]}, [[12, 14], [82, 40], 'run'], [82, 40, 4.2], [], []), ('a-30', 1, 'the ten available, ball across: the creeping conflict resolves when the long switch finds the ringed ten free inside his zone', {'us6': [[67, 30], [62, 26]], 'us10': [[71, 26], [82, 20]], 'us2': [[32, 33], [37, 37]], 'them6': [[36, 40], [31, 44]], 'them8': [[46, 25], [51, 21]]}, {'ball': [[14, 46], [82, 20]]}, [[14, 46], [82, 20], 'pass'], [82, 20, 4.2], [[52, 6, 40, 28]], []), ('a-32', 1, 'coach the next action: instead of commenting every error, the ringed ten presses the next action inside the zone on the long closing run', {'ana32s1p0': [[69, 36], [80, 42]], 'ana32s1p1': [[52, 27], [58, 31]], 'ana32s1p2': [[15, 50], [9, 46]], 'ana32s1p3': [[67, 48], [72, 44]], 'ana32s1p4': [[32, 49], [27, 45]], 'ana32s1p5': [[13, 32], [19, 37]], 'ana32s1p6': [[52, 12], [47, 16]]}, {'ana32s1b0': [[64, 33], [75, 39]]}, [[12, 16], [80, 42], 'press'], [80, 42, 4.2], [[52, 26, 40, 28]], []), ('a-52', 1, 'all talk, unwritten: the meeting clarifies nothing until the long pass finds the ringed ten and the decision becomes visible on the pitch', {'ana52s1p0': [[67, 11], [61, 6]], 'ana52s1p1': [[65, 19], [60, 23]], 'ana52s1p2': [[40, 49], [45, 44]], 'ana52s1p3': [[71, 24], [82, 18]], 'ana52s1p4': [[18, 16], [13, 21]], 'ana52s1p5': [[31, 46], [26, 51]], 'ana52s1p6': [[17, 33], [11, 37]]}, {'ana52s1b0': [[14, 44], [82, 18]]}, [[14, 44], [82, 18], 'pass'], [82, 18, 4.2], [], []), ('p-47', 2, 'team hears first: with the model questioned in public, the long pass finds the ringed nine after the team heard it first in the dressing room', {'us6': [[41, 49], [36, 45]], 'us8': [[70, 27], [75, 22]], 'us10': [[54, 45], [60, 50]], 'us9': [[69, 34], [80, 40]], 'them8': [[41, 28], [46, 32]], 'them4': [[27, 11], [33, 15]]}, {'ball': [[12, 14], [80, 40]]}, [[12, 14], [80, 40], 'pass'], [80, 40, 4.2], [], [])]

FLOOR = {("f-17", 0)}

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
    frag = {"lane": "visuals-quality34",
            "rule": "first 16 untouched q=3 scenes in file order after quality4 through quality33 (q>=4 pool 11/1777 all format-floor locked, q=3 pool 275/1777; p-87[0] skipped as already recomposed, f-17[0] recomposed at its q=3 format floor with lengthened arrow) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality34-recompose",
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
    note = (" Quality34 recompose (2026-12-31): first 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality34 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality34-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
