#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 6 (2026-12-30).

Base main 3dddb8412a8b72fcf5df0cdae54e3397c5fc3d5c (tree
541d2ee33468d7d85e5cbe9d4619de574c183792, verified live via
GitHub Trequo connector API-only, no tarball: commit tree
match, recursive tree 3264 entries not truncated, no
visuals-quality6 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified).
Shared JSONs at base still carry the pre-quality4/5 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying
tools/visuals-quality4.py + tools/visuals-quality6.py on
scratch copies: strict-Tifo 1777/1777 = 100% of the strict
entity-presence definition, arrowless 0, quality-weak
q>=7 0/1777, q=6 31/1777 candidate. This batch takes the
16 weakest of those 31 sub-ranked by longest arrow
ascending, then ring detachment descending, then entity
count descending (longest arrow 16.8-17.6). Remaining
q=6 pool after: 15/1777 candidate. Scenes are disjoint
from quality4 and quality5 (prior batches), so apply order versus them
does not matter; q=6 asserted per scene either way.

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

Expected after quality4+5: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777, q>=6
scenes 31/1777 -> 15/1777, batch q sum 96 -> 19 (residual
is format-true entity/zone/player counts). Quality rubric
is an internal authoring measure, not 20/20 quality and
not an owner score; counts are candidate-unproven until
integrator apply + exact-head proof.

Usage:
  visuals-quality6.py fragment [--root .] [--out f.json]
  visuals-quality6.py apply    [--root .]  # integrator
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
 ('l4-92',2,'three zones, one defender in each: the attacker touches in every zone on the long run through all three, ringed in the last zone past the third defender',
  {'w5l492s2p0': [[20, 28], [26, 30]], 'w5l492s2p1': [[57, 22], [52, 26]], 'w5l492s2p2': [[70, 49], [74, 44]], 'w5l492s2p3': [[18, 42], [32, 26], [50, 38], [68, 24], [84, 34]]},
  {'w5l492s2b0': [[18, 42], [32, 26], [50, 38], [68, 24], [84, 34]]},[[18, 42], [84, 34], 'run'],[84, 34, 4.2],[[12, 13, 24, 34], [38, 13, 24, 34], [64, 13, 24, 34]],[]),
 ('l4-144',2,'six passes in the middle zone, then the whistle: the long ball drops beyond the zone to the ringed runner while the middle group stays compact behind it',
  {'w8l4144s2p0': [[48, 22], [42, 20]], 'w8l4144s2p1': [[47, 19], [52, 24]], 'w8l4144s2p2': [[44, 43], [40, 38]], 'w8l4144s2p3': [[51, 39], [58, 38]], 'w8l4144s2p4': [[93, 15], [86, 18]], 'w8l4144s2p5': [[61, 10], [64, 16]], 'w8l4144s2p6': [[71, 38], [68, 32]], 'w8l4144s2p7': [[72, 46], [78, 42]], 'w8l4144s2p8': [[64, 43], [58, 48]]},
  {'w8l4144s2b0': [[40, 38], [86, 18]]},[[40, 38], [86, 18], 'pass'],[86, 18, 4.2],[[34, 14, 32, 32]],[]),
 ('l4-142',2,'6v4 plus keeper: the winger crosses long and the ringed back-four defender attacks it, the line keeping its angles and guarding the depth behind',
  {'w4l4142s2p0': [[83, 31], [90, 30]], 'w4l4142s2p1': [[83, 9], [76, 12]], 'w4l4142s2p2': [[73, 18], [76, 24]], 'w4l4142s2p3': [[79, 42], [76, 36]], 'w4l4142s2p4': [[70, 52], [76, 48]], 'w4l4142s2p5': [[58, 25], [52, 30]], 'w4l4142s2p6': [[24, 13], [28, 8]], 'w4l4142s2p7': [[49, 42], [44, 46]], 'w4l4142s2p8': [[80, 35], [84, 30]]},
  {'w4l4142s2b0': [[28, 8], [76, 24]]},[[28, 8], [76, 24], 'pass'],[76, 24, 4.2],[[68, 10, 24, 40]],[]),
 ('l4-145',3,'throw-in defending by areas, not men: the long throw drops into the middle area and the ringed defender who owns that area claims it, neighbours holding theirs',
  {'us2': [[73, 20], [70, 14]], 'us3': [[68, 34], [74, 30]], 'us4': [[76, 41], [70, 46]], 'them6': [[78, 14], [84, 16]], 'them7': [[91, 26], [86, 30]], 'them8': [[80, 49], [84, 44]]},
  {'ball': [[22, 50], [74, 30]]},[[22, 50], [74, 30], 'pass'],[74, 30, 4.2],[[56, 8, 36, 13], [56, 24, 36, 13], [56, 40, 36, 13]],[[14, 54]]),
 ('l4-172',2,'use the gaps between the lines: the ringed ten runs the long diagonal into the seam between the two opponent lines, the wide man stretching the far side',
  {'fzl4172s2p0': [[22, 14], [28, 16]], 'fzl4172s2p1': [[33, 26], [28, 30]], 'fzl4172s2p2': [[24, 49], [28, 44]], 'fzl4172s2p3': [[38, 44], [66, 30]], 'fzl4172s2p4': [[43, 9], [48, 14]], 'fzl4172s2p5': [[84, 21], [80, 16]], 'fzl4172s2p6': [[73, 31], [80, 30]], 'fzl4172s2p7': [[87, 41], [80, 44]]},
  {'fzl4172s2b0': [[44, 18], [66, 30]]},[[38, 44], [66, 30], 'run'],[66, 30, 4.2],[[22, 10, 16, 40], [44, 10, 16, 40], [70, 10, 16, 40]],[]),
 ('l4-37',0,'the hanging defender is relieved after the goal: the midfielder sprints the long diagonal back into the shooting zone, ringed as he takes over the hanging role',
  {'m9us3vr': [[52, 36], [46, 34]], 'm5us3vs': [[82, 44], [24, 18]], 'g7us3vt': [[66, 25], [62, 20]], 'm4them3vu': [[63, 37], [70, 36]]},
  {'b3vv': [[62, 20], [46, 34]]},[[82, 44], [24, 18], 'run'],[24, 18, 4.2],[[10, 10, 26, 40]],[[12, 14], [12, 26], [88, 34], [88, 46]]),
 ('l4-53',0,'only long passes release the prisoner: the long diagonal out of the square finds the ringed partner now waiting on the side, the short option refused',
  {'w3l453s0p0': [[29, 45], [36, 44]], 'w3l453s0p1': [[85, 10], [88, 16]], 'w3l453s0p2': [[47, 18], [50, 24]], 'w3l453s0p3': [[61, 44], [58, 38]]},
  {'w3l453s0b0': [[36, 44], [88, 16]]},[[36, 44], [88, 16], 'pass'],[88, 16, 4.2],[[30, 12, 40, 36]],[[28, 10], [72, 10], [28, 50], [72, 50]]),
 ('l4-172',1,'fresh legs for pressing: the fresh presser curves the long sprint onto the ringed ball carrier, the other fresh legs locking the lanes behind him',
  {'fzl4172s1p0': [[55, 24], [52, 18]], 'fzl4172s1p1': [[52, 46], [58, 42]], 'fzl4172s1p2': [[34, 48], [73, 35]], 'fzl4172s1p3': [[38, 28], [44, 30]], 'fzl4172s1p4': [[85, 26], [80, 30]], 'fzl4172s1p5': [[84, 21], [88, 16]]},
  {'fzl4172s1b0': [[86, 38], [80, 30]]},[[34, 48], [80, 30], 'press'],[80, 30, 4.2],[[12, 13, 24, 34], [38, 13, 24, 34], [64, 13, 24, 34]],[]),
 ('l4-35',1,'3:1+2 quick attack: the middle striker dribbles at the lone defender, then the one diagonal pass to the farther winger, ringed beyond the wide defender',
  {'w5l435s1p0': [[84, 28], [90, 30]], 'w5l435s1p1': [[71, 26], [66, 30]], 'w5l435s1p2': [[54, 19], [58, 14]], 'w5l435s1p3': [[64, 48], [58, 46]], 'w5l435s1p4': [[24, 44], [34, 38]], 'w5l435s1p5': [[45, 51], [52, 50]], 'w5l435s1p6': [[77, 15], [84, 14]]},
  {'w5l435s1b0': [[24, 44], [34, 38], [84, 14]]},[[34, 38], [84, 14], 'pass'],[84, 14, 4.2],[[78, 12, 16, 36], [30, 12, 10, 36]],[]),
 ('l4-42',1,'four gates in a cross: the long pass goes through the right-hand gate to the ringed teammate beyond it, never the same gate twice in a row',
  {'m9us41c': [[40, 44], [34, 42]], 'm7us41d': [[90, 25], [95, 30]], 'm5us41e': [[56, 25], [52, 20]], 'm4them41f': [[53, 39], [60, 38]], 'm2them41g': [[75, 15], [68, 18]], 'm3them41h': [[41, 26], [44, 32]]},
  {'b41i': [[34, 42], [95, 30]]},[[34, 42], [95, 30], 'pass'],[95, 30, 4.2],[],[[44, 10], [56, 10], [44, 50], [56, 50], [10, 24], [10, 36], [90, 24], [90, 36]]),
 ('l4-41',0,'attack the gate guarded by one defender: the long switch changes direction and pace into the ringed runner beyond that gate, creating the 2:1 there',
  {'m4them407': [[29, 25], [36, 24]], 'm2them408': [[83, 21], [76, 24]], 'm3them409': [[59, 28], [62, 34]], 'm9us40a': [[79, 52], [76, 46]], 'm7us40b': [[18, 20], [24, 16]], 'm5us40c': [[60, 39], [54, 44]]},
  {'b40d': [[76, 46], [24, 16]]},[[76, 46], [24, 16], 'pass'],[24, 16, 4.2],[],[[18, 10], [30, 10], [70, 10], [82, 10]]),
 ('l4-168',0,'where shots come from: the close shot is worked into the ringed zone in front of goal, the long cutback arrow showing the clearer chance over the far one',
  {'us9': [[61, 48], [58, 42]], 'us10': [[60, 22], [66, 18]], 'us11': [[54, 9], [48, 14]], 'us8': [[34, 34], [40, 36]], 'them4': [[83, 16], [78, 20]], 'them5': [[74, 47], [78, 42]], 'them1': [[87, 25], [92, 30]]},
  {'ball': [[58, 42], [86, 30]]},[[58, 42], [86, 30], 'pass'],[86, 30, 5],[],[]),
 ('l6-2',3,'zielspielgetreue forms, the model made real: the game-faithful shape plays the long diagonal to the ringed nine, every line in its real-game distance',
  {'w3l62s3p0': [[17, 26], [12, 30]], 'w3l62s3p1': [[35, 10], [30, 14]], 'w3l62s3p2': [[26, 51], [30, 46]], 'w3l62s3p3': [[36, 32], [30, 30]], 'w3l62s3p4': [[41, 17], [46, 22]], 'w3l62s3p5': [[52, 43], [48, 38]], 'w3l62s3p6': [[61, 17], [68, 16]], 'w3l62s3p7': [[75, 41], [68, 44]], 'w3l62s3p8': [[73, 30], [76, 36]], 'w3l62s3p9': [[87, 32], [84, 26]]},
  {'w3l62s3b0': [[48, 38], [84, 26]]},[[48, 38], [84, 26], 'pass'],[84, 26, 4.2],[],[]),
 ('l4-90',0,'free play, then the four-goal game: the long diagonal switches to the ringed attacker at the far goal, all four goals live on the small pitch',
  {'w3l490s0p0': [[34, 20], [28, 18]], 'w3l490s0p1': [[43, 9], [48, 14]], 'w3l490s0p2': [[86, 47], [82, 42]], 'w3l490s0p3': [[51, 31], [58, 30]], 'w3l490s0p4': [[73, 41], [66, 44]], 'w3l490s0p5': [[73, 14], [76, 20]]},
  {'w3l490s0b0': [[28, 18], [82, 42]]},[[28, 18], [82, 42], 'pass'],[82, 42, 4.2],[[18, 10, 64, 40]],[[10, 16], [10, 24], [10, 36], [10, 44], [90, 16], [90, 24], [90, 36], [90, 44]]),
 ('l2-2',0,'Wembley 1953, W-M meets the Magyars: the long pass back to the ringed deep-lying centre-forward drags the W-M centre-half out of his fixed post',
  {'w3l22s0p0': [[19, 27], [12, 30]], 'w3l22s0p1': [[37, 13], [30, 16]], 'w3l22s0p2': [[27, 24], [30, 30]], 'w3l22s0p3': [[33, 50], [30, 44]], 'w3l22s0p4': [[42, 18], [48, 14]], 'w3l22s0p5': [[54, 41], [48, 46]], 'w3l22s0p6': [[42, 28], [48, 30]], 'w3l22s0p7': [[75, 12], [70, 16]], 'w3l22s0p8': [[78, 35], [82, 30]], 'w3l22s0p9': [[62, 30], [56, 28]], 'w3l22s0p10': [[81, 43], [86, 48]]},
  {'w3l22s0b0': [[86, 48], [56, 28]]},[[86, 48], [56, 28], 'pass'],[56, 28, 4.2],[],[]),
 ('l2-10',1,'the 3-5-2: eight in the middle, wing-backs out — the ringed wing-back sprints the whole flank while the central eight hold the middle',
  {'g1us0su': [[15, 36], [12, 30]], 'g2us0sv': [[24, 22], [30, 18]], 'g3us0sw': [[36, 25], [30, 30]], 'g4us0sx': [[24, 40], [30, 42]], 'm6us0sy': [[81, 8], [76, 12]], 'm8us0sz': [[36, 50], [88, 44]], 'm5us0t0': [[54, 24], [48, 22]], 'm10us0t1': [[43, 33], [48, 38]], 'm7us0t2': [[62, 35], [58, 30]], 'g9us0t3': [[65, 25], [72, 24]], 'g11us0t4': [[79, 33], [72, 36]]},
  None,[[36, 50], [88, 44], 'run'],[88, 44, 4.2],[],[]),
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
    frag = {"lane": "visuals-quality6",
            "rule": "16 weakest remaining q=6 scenes after quality4+5 (longest arrow 16.8-17.6) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality6-recompose",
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
    note = (" Quality6 recompose (2026-12-30): 16 weakest remaining "
            "q=6 scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality6 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality6-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
