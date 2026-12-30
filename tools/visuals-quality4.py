#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 4 (2026-12-30).

Base main 7954fa5b0f66e373f810da4e4b52e0ba71427769 (tree
7f0bc901f7cf6dd391e812f929564d1a49007ff7): strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q=6 63/1777
(verified live via GitHub Trequo connector API-only, no
tarball: commit tree match, recursive tree 3252 entries
not truncated, no visuals-quality4 path at base;
content/scene-pitch.json 7924775 B blob b37d6931 +
curriculum.json 19834437 B blob ba403422 fetched as git
blobs, blob SHA verified, serializer byte-identical).
Batches 1-3 closed every q>=7 scene; this batch takes
the 16 weakest q=6 scenes sub-ranked by longest arrow
ascending (15.3-16.5 units), then ring detachment and
entity count: the 8 concrete scenes below 16.5 (gate
pass, hot shots outside the arc, Bilardo back three,
sweeper keeper, wall players, hand-head, paper versus
positions, attack both ends) plus 8 of the tied
16.5-unit detached-ring template group in lesson-id
order (report sets training, action not blame,
performance not score, new team same page, leaders
serve standard, daily shifts, half-time message, star
standard). Remaining q=6 pool after: 47/1777.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, arc count and
verdict labels are preserved per scene. Each scene is
recomposed wholesale with its own concept geometry so
the ONE huge arrow is the caption action, ring on the
focal figure or goal at the arrow head, quiet supporting
figures, every player moves >=4.0 units. No two scenes
share player-path geometry. Entities carry no colour;
renderer owns gold #E3C078 on deep violet #201438,
exactly the existing 2 board styles, no Tifo assets.

Expected on base: strict 1777/1777 -> 1777/1777 (no
regression, denominator never shrunk), arrowless 0 -> 0,
quality-weak q>=7 scenes 0/1777 -> 0/1777, q>=6 scenes
63/1777 -> 47/1777, batch q sum 96 -> 11. Quality rubric
is an internal authoring measure, not 20/20 quality and
not an owner score; q>=7 0/1777 is candidate-unproven
until integrator apply + exact-head proof.

Usage:
  visuals-quality4.py fragment [--root .] [--out f.json]
  visuals-quality4.py apply    [--root .]  # integrator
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
HAND = [
 ('l4-39',2,'gate pass then shoot at once: the deep midfielder plays the long diagonal through the lower cone gate on the shooting-zone line to the ringed teammate behind it, second gate guarded, support holds the far side',
  {'m9us3xh': [[70, 34], [78, 38]], 'm7us3xi': [[24, 50], [30, 46]], 'm5us3xj': [[36, 14], [42, 18]], 'm4them3xk': [[64, 24], [60, 28]]},
  {'b3xl': [[30, 46], [78, 38], [92, 30]]},[[30, 46], [78, 38], 'pass'],[78, 38, 4.2],
  [[58, 8, 34, 44]],[[58, 18], [58, 26], [58, 34], [58, 42]]),
 ('l4-16',1,'hot shots, goals only from outside the arc: the ringed goal is attacked by the long shot from well outside the arc, attackers spread for the rebound, defenders and keeper protect the arc and goal',
  {'g7us3m4': [[34, 50], [38, 46]], 'g8us3m5': [[18, 14], [23, 17]], 'g9us3m6': [[30, 24], [35, 21]], 'g10us3m7': [[16, 40], [21, 37]], 'g4them3m8': [[52, 18], [47, 21]], 'g5them3m9': [[52, 42], [47, 39]], 'g6them3ma': [[62, 30], [57, 27]], 'g2them3mb': [[70, 16], [66, 20]], 'g1them3mc': [[92, 38], [88, 34]]},
  {'b3md': [[38, 46], [90, 30]]},[[38, 46], [90, 30], 'pass'],[90, 30, 4.2],
  [],[]),
 ('l2-17',0,'Bilardo back three, the settled knockout shape: three centre-backs and screen hold the zoned base, the ringed wing-back owns the whole far corridor on the long run, ten and nine ahead of him',
  {'w3l217s0p0': [[28, 30], [33, 28]], 'w3l217s0p1': [[18, 18], [23, 20]], 'w3l217s0p2': [[16, 30], [21, 32]], 'w3l217s0p3': [[34, 8], [44, 10]], 'w3l217s0p4': [[18, 42], [23, 40]], 'w3l217s0p5': [[30, 54], [78, 46]], 'w3l217s0p6': [[58, 14], [63, 17]], 'w3l217s0p7': [[52, 36], [58, 32]], 'w3l217s0p8': [[74, 28], [80, 30]]},
  {'w3l217s0b0': [[58, 32], [78, 46]]},[[30, 54], [78, 46], 'run'],[78, 46, 4.2],
  [[12, 14, 18, 32], [28, 44, 56, 10]],[]),
 ('l6-15',0,'sweeper keeper reads the space, not the line: the ringed keeper starts high in the zoned space behind his back four and sweeps the long diagonal to intercept the through ball before the striker',
  {'w3l615s0p0': [[20, 46], [60, 20]], 'w3l615s0p1': [[52, 50], [57, 47]], 'w3l615s0p2': [[50, 38], [55, 35]], 'w3l615s0p3': [[50, 26], [55, 29]], 'w3l615s0p4': [[46, 10], [50, 13]], 'w3l615s0p5': [[66, 36], [61, 33]], 'w3l615s0p6': [[72, 46], [67, 43]], 'w3l615s0p7': [[70, 24], [65, 27]], 'w3l615s0p8': [[82, 12], [76, 16]]},
  {'w3l615s0b0': [[82, 12], [60, 20]]},[[20, 46], [60, 20], 'run'],[60, 20, 4.2],
  [[14, 10, 34, 40]],[]),
 ('l6-39',1,'four wall players stretch both ends: the left wall player switches the full diagonal of the zoned field to the ringed far wall player, the inside four against four spread between the ends',
  {'w7l639s1p0': [[34, 20], [39, 17]], 'w7l639s1p1': [[34, 42], [39, 45]], 'w7l639s1p2': [[46, 30], [41, 27]], 'w7l639s1p3': [[28, 30], [33, 33]], 'w7l639s1p4': [[58, 20], [53, 23]], 'w7l639s1p5': [[58, 42], [53, 39]], 'w7l639s1p6': [[68, 30], [63, 33]], 'w7l639s1p7': [[64, 14], [69, 17]], 'w7l639s1p8': [[12, 16], [16, 13]], 'w7l639s1p9': [[10, 50], [14, 46]], 'w7l639s1p10': [[82, 18], [86, 14]], 'w7l639s1p11': [[84, 48], [88, 44]]},
  {'w7l639s1b0': [[14, 46], [86, 14]]},[[14, 46], [86, 14], 'pass'],[86, 14, 4.2],
  [[12, 12, 76, 36]],[]),
 ('l6-44',1,'hand pass, header, point: the throw is headed on the long diagonal to the ringed teammate, six against six spread across the zoned field so the flick-on lane reads at a glance',
  {'w7l644s1p0': [[16, 48], [20, 44]], 'w7l644s1p1': [[30, 20], [36, 16]], 'w7l644s1p2': [[44, 36], [49, 33]], 'w7l644s1p3': [[28, 34], [33, 37]], 'w7l644s1p4': [[76, 40], [82, 44]], 'w7l644s1p5': [[56, 14], [61, 17]], 'w7l644s1p6': [[52, 26], [47, 29]], 'w7l644s1p7': [[66, 20], [61, 24]], 'w7l644s1p8': [[68, 44], [63, 41]], 'w7l644s1p9': [[78, 28], [73, 31]], 'w7l644s1p10': [[86, 16], [82, 20]], 'w7l644s1p11': [[88, 50], [84, 46]]},
  {'w7l644s1b0': [[20, 44], [36, 16], [82, 44]]},[[36, 16], [82, 44], 'pass'],[82, 44, 4.2],
  [[14, 12, 76, 36]],[]),
 ('p-51',1,'paper formation is not positions: the rigid back line holds its paper shape while the ringed wide man has drifted far from his nominal slot, found by the long switch across the whole pitch',
  {'them1': [[92, 30], [88, 28]], 'them4': [[78, 16], [82, 20]], 'them5': [[80, 30], [76, 33]], 'them6': [[78, 44], [84, 44]], 'them3': [[44, 18], [30, 10]], 'them10': [[62, 36], [58, 32]], 'them8': [[64, 20], [68, 17]], 'us9': [[56, 28], [61, 25]], 'us6': [[40, 38], [45, 35]], 'us4': [[24, 26], [28, 30]]},
  {'ball': [[84, 44], [30, 10]]},[[84, 44], [30, 10], 'pass'],[30, 10, 4.2],
  [],[]),
 ('l4-37',3,'central team attacks both ends: after defending one cone goal the attack switches the long diagonal to the ringed man at the far cone goal, keeper and defenders recovering across',
  {'m9us3w7': [[44, 48], [50, 44]], 'm7us3w8': [[20, 12], [26, 16]], 'm5us3w9': [[78, 36], [84, 40]], 'g1them3wa': [[92, 30], [88, 34]], 'm2them3wb': [[62, 20], [57, 24]], 'm3them3wc': [[66, 44], [61, 40]]},
  {'b3wd': [[26, 16], [84, 40], [92, 30]]},[[26, 16], [84, 40], 'pass'],[84, 40, 4.2],
  [[30, 14, 40, 32]],[[10, 22], [10, 38], [90, 22], [90, 38]]),
 ('a-36',2,'the one-page report sets the training: one finding drives the session, the long switch to the ringed weak-side man the report flagged, everyone else in the structure that finding demands',
  {'us6': [[18, 44], [24, 40]], 'us9': [[58, 34], [64, 30]], 'us7': [[44, 48], [50, 44]], 'us11': [[76, 18], [84, 14]], 'them4': [[70, 40], [65, 36]], 'them5': [[72, 24], [67, 27]], 'them8': [[52, 26], [47, 29]]},
  {'ball': [[24, 40], [84, 14]]},[[24, 40], [84, 14], 'pass'],[84, 14, 4.2],
  [],[]),
 ('a-50',0,'action, not blame, after the decisive mistake: the misplaced pass is gone, the ringed recovery presser sprints the long diagonal at the carrier while the passer rejoins instead of hiding',
  {'us6': [[36, 30], [42, 34]], 'us9': [[56, 16], [62, 13]], 'us7': [[48, 48], [54, 44]], 'us11': [[30, 14], [78, 38]], 'them4': [[84, 20], [80, 24]], 'them5': [[86, 48], [82, 44]], 'them8': [[76, 30], [82, 34]]},
  {'ball': [[42, 34], [82, 34]]},[[30, 14], [78, 38], 'press'],[78, 38, 4.2],
  [],[]),
 ('f-01',1,'performance, not the score: leading without a plan, the team restores its structure with the long switch to the ringed far-side man and compact support behind the ball',
  {'us6': [[20, 20], [26, 16]], 'us9': [[54, 24], [60, 21]], 'us7': [[74, 42], [80, 46]], 'us11': [[44, 12], [50, 15]], 'them4': [[68, 34], [63, 31]], 'them5': [[72, 50], [67, 46]], 'them8': [[52, 38], [47, 41]]},
  {'ball': [[26, 16], [80, 46]]},[[26, 16], [80, 46], 'pass'],[80, 46, 4.2],
  [],[]),
 ('f-02',2,'same page, new team a year later: the philosophy pattern repeats with new faces, the long diagonal to the ringed far-post runner in the same structure the page describes',
  {'us6': [[16, 52], [22, 48]], 'us9': [[60, 36], [66, 32]], 'us7': [[40, 44], [46, 40]], 'us11': [[78, 22], [86, 18]], 'them4': [[74, 44], [69, 40]], 'them5': [[76, 28], [71, 31]], 'them8': [[54, 24], [49, 27]]},
  {'ball': [[22, 48], [86, 18]]},[[22, 48], [86, 18], 'pass'],[86, 18, 4.2],
  [],[]),
 ('l5-2',3,'leaders serve the standard visibly: the ringed carrier is pressed first and longest by the leader himself on the long sprint, the rest of the team takes its cue and squeezes up',
  {'us6': [[16, 30], [74, 16]], 'us9': [[50, 44], [56, 40]], 'us7': [[36, 48], [42, 44]], 'us11': [[62, 34], [68, 30]], 'them4': [[84, 30], [80, 34]], 'them5': [[86, 46], [82, 42]], 'them8': [[74, 12], [80, 12]]},
  {'ball': [[80, 12], [86, 30]]},[[16, 30], [74, 16], 'press'],[74, 16, 4.2],
  [],[]),
 ('l8-3',3,'daily small shifts compound like steps: the ball climbs the staircase of short daily gains on the long diagonal to the ringed man on the top step, each teammate one step below',
  {'us6': [[10, 54], [14, 50]], 'us9': [[52, 32], [58, 28]], 'us7': [[32, 42], [38, 38]], 'us11': [[76, 16], [84, 12]], 'them4': [[66, 44], [61, 40]], 'them5': [[84, 34], [79, 37]], 'them8': [[44, 20], [49, 23]]},
  {'ball': [[14, 50], [38, 38], [58, 28], [84, 12]]},[[14, 50], [84, 12], 'pass'],[84, 12, 4.2],
  [],[]),
 ('p-01',2,'the half-time message that lands is one clear instruction: the long direct ball to the ringed focal striker, every other role simple and spread so nobody has to guess',
  {'us6': [[14, 18], [20, 14]], 'us9': [[74, 30], [82, 34]], 'us7': [[38, 48], [44, 44]], 'us11': [[48, 16], [54, 13]], 'them4': [[70, 48], [65, 44]], 'them5': [[72, 20], [67, 24]], 'them8': [[56, 32], [51, 35]]},
  {'ball': [[20, 14], [82, 34]]},[[20, 14], [82, 34], 'pass'],[82, 34, 4.2],
  [],[]),
 ('p-07',1,'the star ignores the instruction, the standard does not move: play switches the full width to the ringed man doing the standard run while the star holds his lane and the structure stays',
  {'us6': [[18, 40], [24, 44]], 'us9': [[64, 10], [70, 13]], 'us7': [[76, 48], [84, 44]], 'us11': [[44, 18], [50, 15]], 'them4': [[72, 32], [67, 35]], 'them5': [[84, 24], [79, 27]], 'them8': [[54, 36], [49, 39]]},
  {'ball': [[24, 44], [84, 44]]},[[24, 44], [84, 44], 'pass'],[84, 44, 4.2],
  [],[]),
]
# arc entities preserved/repositioned per scene (count asserted)
ARCS = {('l4-16', 1): [[74, 30, 18, 'left']]}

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
    frag = {"lane": "visuals-quality4",
            "rule": "16 weakest q=6 scenes (longest arrow 15.3-16.5) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. arcs and labels preserved, no arrow-stretching, no shared geometry",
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
        assert quality_weak(old) == 6, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        assert quality_weak(new) < quality_weak(old), \
            (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality4-recompose",
                               "why": why,
                               "quality_before": quality_weak(old),
                               "quality_after": quality_weak(new),
                               "entities": new})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = weak = weak7 = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            ents = e["anim"]["entities"]
            arrowless += not [x for x in ents if x["type"] == "arrow"]
            weak += quality_weak(ents) >= 6
            weak7 += quality_weak(ents) >= 7
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless, weak, weak7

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
    note = (" Quality4 recompose (2026-12-30): 16 weakest q=6 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality4 recompose" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]}; "
          f"quality-weak q>=6 {before[3]}/{before[1]} -> {after[3]}/{after[1]}; "
          f"q>=7 {before[4]}/{before[1]} -> {after[4]}/{after[1]}")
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
            root / "content/lesson-visuals/fragments/visuals-quality4-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
