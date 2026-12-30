#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 3 (2026-12-30).

Base main 5c81116cf0172d43e73148a06afee8e384350c76 (tree
b6781e7112d21b9f17d84e63867f1a4826d802b4): strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=8 0/1777, q>=7 13/1777
(verified live on exact-head scene-pitch.json 7934464 B +
curriculum.json 19826538 B, reproducing the brief numbers
exactly). Batches 1-2 closed every q>=8 scene and 22 of
the q=7 pool; this batch recomposes all 13 remaining q=7
scenes (corner routine, formation without principles,
W-M stopper drop, four-goal pressing trigger, defensive
arc switch, waiting child on the giant pitch, two-touch
finishing, ball for every ego, four-corner 2v1, two 3v3
games plus joker, chain sliding horizontally, four-colour
possession switch, equal-numbers possession switch).

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count and verdict labels
are preserved per scene (corner routine, 4-3-3 plus three
pressers, W-M eleven, four corner goals, defensive arc,
giant-pitch ladder, finishing pairs with two balls, three
1v1 squares with three balls, two 3v3 games plus joker,
chain plus eight, four colours, 6v6 keep their numbers).
Each scene is recomposed wholesale across the full pitch
so the ONE huge arrow is the caption action, ring on the
focal figure or goal at the arrow head, quiet supporting
figures, every player moves >=4.0 units. Entities carry
no colour; renderer owns gold #E3C078 on deep violet
#201438, exactly the existing 2 board styles, no Tifo
assets.

Expected on base: strict 1777/1777 -> 1777/1777 (no
regression, denominator never shrunk), arrowless 0 -> 0,
quality-weak q>=8 scenes 0/1777 -> 0/1777, q>=7 scenes
13/1777 -> 0/1777, batch q sum 91 -> 28. Quality rubric
is an internal authoring measure, not 20/20 quality and
not an owner score.

Usage:
  visuals-quality3.py fragment [--root .] [--out f.json]
  visuals-quality3.py apply    [--root .]  # integrator
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), idempotent, prints before/after.
Fragments only in the patch: zero shared-file edits;
integrator regenerates shared assets+pin once per train.
"""
import argparse, json, math, re, statistics
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, why, paths{entity:[[x,y],[x,y]]},
# balls{ball_id:path}, arrow, ring, zones, cones
HAND = [
 ('b-08',0,'corner routine, not hope: taker delivers from the corner on the long diagonal to the ringed runner attacking the penalty spot, near and far runners split the markers, edge man holds the second ball',
  {'us7': [[96, 4], [91, 8]], 'us4': [[76, 18], [82, 22]], 'us5': [[76, 42], [82, 38]], 'us9': [[70, 30], [82, 30]], 'us6': [[62, 30], [67, 28]], 'them1': [[94, 34], [94, 29]], 'them4': [[86, 20], [84, 24]], 'them5': [[86, 40], [84, 36]]},
  {'ball': [[96, 4], [82, 30], [95, 32]]},[[96, 4], [82, 30], 'pass'],[82, 30, 4.2],
  [],[]),
 ('f-17',0,'formation without principles: the 4-3-3 lines shift rigidly together and stay disconnected, opponents play the long diagonal through the gap between midfield and defence to the ringed runner',
  {'us1': [[8, 26], [12, 30]], 'us2': [[20, 8], [25, 10]], 'us4': [[18, 20], [23, 22]], 'us5': [[18, 38], [23, 40]], 'us3': [[20, 50], [25, 52]], 'us8': [[38, 16], [43, 18]], 'us6': [[36, 28], [41, 30]], 'us10': [[42, 44], [47, 46]], 'us7': [[62, 6], [67, 8]], 'us9': [[64, 28], [69, 30]], 'us11': [[62, 52], [67, 54]], 'them6': [[78, 30], [73, 28]], 'them8': [[66, 14], [61, 18]], 'them9': [[58, 48], [42, 38]]},
  {'ball': [[78, 30], [42, 38]]},[[78, 30], [42, 38], 'pass'],[42, 38, 4.2],
  [],[]),
 ('l2-5',2,'2-3-5 becomes 3-2-2-3: the centre-half drops the full length between the two backs and is ringed as the stopper, wing-halves and inside-forwards form the W ahead of him',
  {'w6l25s2p0': [[8, 26], [12, 30]], 'w6l25s2p1': [[24, 10], [28, 14]], 'w6l25s2p2': [[24, 50], [28, 46]], 'w6l25s2p3': [[58, 30], [30, 30]], 'w6l25s2p4': [[44, 14], [48, 18]], 'w6l25s2p5': [[44, 46], [48, 42]], 'w6l25s2p6': [[60, 16], [64, 20]], 'w6l25s2p7': [[60, 44], [64, 40]], 'w6l25s2p8': [[78, 6], [82, 10]], 'w6l25s2p9': [[74, 34], [78, 30]], 'w6l25s2p10': [[78, 54], [82, 50]]},
  {'w6l25s2b0': [[74, 34], [64, 20]]},[[58, 30], [30, 30], 'run'],[30, 30, 4.2],
  [],[]),
 ('l4-138',0,'four-goal pressing game: the trigger pass switches the full diagonal of the zoned 40x30 area to the ringed man at the far corner goal, pressers and support spread so the chain reaction reads',
  {'w4l4138s0p0': [[50, 34], [55, 32]], 'w4l4138s0p1': [[36, 18], [41, 20]], 'w4l4138s0p2': [[64, 42], [59, 40]], 'w4l4138s0p3': [[24, 44], [29, 42]], 'w4l4138s0p4': [[70, 24], [78, 18]], 'w4l4138s0p5': [[44, 36], [49, 34]]},
  {'w4l4138s0b0': [[24, 44], [78, 18]]},[[24, 44], [78, 18], 'pass'],[78, 18, 4.2],
  [[14, 10, 72, 40]],[[18, 14], [18, 22], [82, 14], [82, 22], [18, 38], [18, 46], [82, 38], [82, 46]]),
 ('l4-142',3,'defensive arc decides press-or-drop: attackers switch the ball the full width in front of the arc to the ringed far man, back four, screen and keeper hold the arc and must slide or drop together',
  {'w4l4142s3p0': [[90, 34], [85, 30]], 'w4l4142s3p1': [[72, 10], [67, 14]], 'w4l4142s3p2': [[76, 20], [71, 24]], 'w4l4142s3p3': [[76, 40], [71, 36]], 'w4l4142s3p4': [[72, 50], [67, 46]], 'w4l4142s3p5': [[62, 32], [57, 28]], 'w4l4142s3p6': [[32, 8], [37, 10]], 'w4l4142s3p7': [[42, 20], [47, 22]], 'w4l4142s3p8': [[42, 40], [47, 38]], 'w4l4142s3p9': [[24, 52], [32, 48]]},
  {'w4l4142s3b0': [[32, 8], [32, 48]]},[[32, 8], [32, 48], 'pass'],[32, 48, 4.2],
  [],[]),
 ('l4-18',2,'why not straight to eleven-a-side: on the giant pitch the ball travels the long diagonal to the ringed child waiting far from the action, everyone else spread thin across the full field',
  {'w4l418s2p0': [[14, 26], [19, 28]], 'w4l418s2p1': [[18, 44], [23, 42]], 'w4l418s2p2': [[30, 14], [35, 16]], 'w4l418s2p3': [[38, 32], [43, 30]], 'w4l418s2p4': [[46, 48], [51, 46]], 'w4l418s2p5': [[76, 20], [84, 14]], 'w4l418s2p6': [[56, 12], [61, 14]], 'w4l418s2p7': [[62, 36], [67, 34]], 'w4l418s2p8': [[70, 48], [65, 46]], 'w4l418s2p9': [[84, 40], [79, 38]], 'w4l418s2p10': [[90, 26], [85, 24]], 'w4l418s2p11': [[58, 52], [63, 50]]},
  {'w4l418s2b0': [[18, 44], [84, 14]]},[[18, 44], [84, 14], 'pass'],[84, 14, 4.2],
  [],[]),
 ('l4-188',2,'two-touch finishing pairs: setter plays in, finisher takes the touch and shoots the long line into the ringed far goal, second pair and second ball wait their turn, keepers in both goals',
  {'w5l4188s2p0': [[88, 34], [83, 30]], 'w5l4188s2p1': [[12, 26], [17, 30]], 'w5l4188s2p2': [[24, 44], [29, 42]], 'w5l4188s2p3': [[56, 38], [64, 34]], 'w5l4188s2p4': [[36, 16], [41, 18]]},
  {'w5l4188s2b0': [[24, 44], [56, 38], [88, 30]], 'w5l4188s2b1': [[36, 16], [48, 22]]},[[56, 38], [88, 30], 'pass'],[88, 30, 4.2],
  [[16, 12, 68, 36], [84, 22, 10, 16], [6, 22, 10, 16]],[]),
 ('l4-26',0,'a ball for every ego: three one-v-one squares each with its own ball, the ringed carrier dribbles the long diagonal of his square past the beaten defender while the other pairs play',
  {'g3us3sz': [[16, 16], [21, 18]], 'g4them3t0': [[34, 20], [29, 22]], 'g5us3t2': [[64, 16], [69, 18]], 'g6them3t3': [[82, 20], [77, 22]], 'g7us3t5': [[30, 48], [64, 38]], 'g8them3t6': [[54, 50], [49, 52]]},
  {'b3t1': [[16, 16], [26, 14]], 'b3t4': [[64, 16], [74, 22]], 'b3t7': [[30, 48], [64, 38]]},[[30, 48], [64, 38], 'run'],[64, 38, 4.2],
  [[8, 8, 36, 20], [56, 8, 36, 20], [24, 34, 52, 20]],[]),
 ('l4-38',3,'goals in all four corners: attack the goal only one defender guards, switch the long diagonal to the ringed man at that corner goal and turn it into a 2v1 with the support runner',
  {'m9us3wy': [[28, 44], [33, 42]], 'm7us3wz': [[70, 24], [78, 18]], 'm5us3x0': [[54, 38], [59, 36]], 'm4them3x1': [[66, 32], [61, 28]], 'm2them3x2': [[34, 16], [39, 18]], 'm3them3x3': [[44, 28], [49, 26]]},
  {'b3x4': [[28, 44], [78, 18]]},[[28, 44], [78, 18], 'pass'],[78, 18, 4.2],
  [[14, 10, 72, 40]],[[18, 14], [18, 22], [82, 14], [82, 22], [18, 38], [18, 46], [82, 38], [82, 46]]),
 ('l4-81',3,'two 3v3 games and a joker: both small games spread in their zoned pitches, the joker between them switches play on the long diagonal to the ringed man in the far game',
  {'w4l481s3p0': [[16, 18], [21, 20]], 'w4l481s3p1': [[28, 32], [33, 30]], 'w4l481s3p2': [[16, 42], [21, 40]], 'w4l481s3p3': [[38, 18], [33, 20]], 'w4l481s3p4': [[38, 42], [33, 40]], 'w4l481s3p5': [[30, 24], [25, 26]], 'w4l481s3p6': [[64, 18], [69, 20]], 'w4l481s3p7': [[76, 22], [84, 16]], 'w4l481s3p8': [[64, 42], [69, 40]], 'w4l481s3p9': [[88, 38], [83, 36]], 'w4l481s3p10': [[74, 46], [69, 44]], 'w4l481s3p11': [[68, 30], [63, 32]], 'w4l481s3p12': [[44, 36], [50, 30]]},
  {'w4l481s3b0': [[50, 30], [84, 16]]},[[50, 30], [84, 16], 'pass'],[84, 16, 4.2],
  [[6, 12, 40, 36], [54, 12, 40, 36]],[]),
 ('l6-40',1,'flat play through the chain: the switch to the far side forces the whole chain to slide horizontally across, the ringed far chain man presses the long slide, attackers spread in both halves',
  {'w10l640s1p0': [[30, 46], [58, 46]], 'w10l640s1p1': [[38, 38], [66, 38]], 'w10l640s1p2': [[46, 30], [74, 30]], 'w10l640s1p3': [[54, 22], [86, 18]], 'w10l640s1p4': [[16, 14], [21, 16]], 'w10l640s1p5': [[24, 30], [29, 28]], 'w10l640s1p6': [[16, 44], [21, 42]], 'w10l640s1p7': [[36, 12], [41, 14]], 'w10l640s1p8': [[88, 44], [83, 42]], 'w10l640s1p9': [[90, 32], [85, 30]], 'w10l640s1p10': [[78, 50], [73, 48]], 'w10l640s1p11': [[40, 52], [45, 50]]},
  {'w10l640s1b0': [[24, 30], [90, 32]]},[[54, 22], [86, 18], 'press'],[86, 18, 4.2],
  [[8, 12, 40, 36], [52, 12, 40, 36]],[]),
 ('l6-43',2,'four-colour game, three plus three plus three against three: possession switches the long diagonal of the zoned field to the ringed spare man, colours and wall players spread, pressers in the middle',
  {'us1': [[18, 18], [23, 20]], 'us2': [[24, 44], [29, 42]], 'us3': [[74, 22], [82, 16]], 'third4': [[62, 14], [57, 16]], 'third5': [[18, 34], [23, 32]], 'third6': [[44, 46], [49, 44]], 'neutral7': [[56, 34], [61, 32]], 'neutral8': [[84, 44], [79, 42]], 'neutral9': [[88, 28], [83, 26]], 'them10': [[38, 24], [43, 22]], 'them11': [[52, 28], [57, 26]], 'them12': [[66, 40], [61, 38]]},
  {'ball': [[24, 44], [82, 16]]},[[24, 44], [82, 16], 'pass'],[82, 16, 4.2],
  [[12, 12, 76, 36]],[]),
 ('l6-44',0,'equal numbers, six against six for possession: eight passes score, so the ball switches the long diagonal away from the press to the ringed free man, both teams spread across the zoned field',
  {'w7l644s0p0': [[18, 18], [23, 20]], 'w7l644s0p1': [[30, 36], [35, 34]], 'w7l644s0p2': [[22, 44], [27, 42]], 'w7l644s0p3': [[44, 46], [49, 44]], 'w7l644s0p4': [[74, 22], [82, 16]], 'w7l644s0p5': [[40, 20], [45, 22]], 'w7l644s0p6': [[56, 30], [51, 28]], 'w7l644s0p7': [[62, 14], [57, 16]], 'w7l644s0p8': [[60, 44], [55, 42]], 'w7l644s0p9': [[70, 34], [65, 32]], 'w7l644s0p10': [[86, 28], [81, 26]], 'w7l644s0p11': [[84, 46], [79, 44]]},
  {'w7l644s0b0': [[22, 44], [82, 16]]},[[22, 44], [82, 16], 'pass'],[82, 16, 4.2],
  [[12, 12, 76, 36]],[]),
]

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
    ents = labels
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
    frag = {"lane": "visuals-quality3",
            "rule": "all 13 remaining q=7 scenes recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts and labels preserved, no arrow-stretching",
            "scenes": []}
    for lid, i, why, paths, balls, arrow, ring, zones, cones in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        old = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        new = redesigned(old, paths, balls, arrow, ring, zones, cones)
        if old == new:
            continue  # already applied (idempotent re-run)
        assert not scene_fails(old, cap), (lid, i, "strict must already pass")
        assert quality_weak(old) == 7, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        assert quality_weak(new) < quality_weak(old), \
            (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality3-recompose",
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
            weak += quality_weak(ents) >= 8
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
    note = (" Quality3 recompose (2026-12-30): all 13 remaining q=7 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality3 recompose" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]}; "
          f"quality-weak q>=8 {before[3]}/{before[1]} -> {after[3]}/{after[1]}; "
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
            root / "content/lesson-visuals/fragments/visuals-quality3-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
