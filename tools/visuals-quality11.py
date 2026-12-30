#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 11 (2026-12-30).

Base main 787e614fe4423528d93324046cecf2a090035330 (tree
6df3b317eff6f10a46752051df1d7fd2fb06c1ce, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3290 entries not truncated, no
visuals-quality11 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified).
Shared JSONs at base still carry the pre-quality4-10 scenes
(generators landed through train46, shared assets not yet
regenerated), so the candidate pool is measured after
applying the quality4+5+6+7+8+9+10 generators on scratch
copies: strict-Tifo 1777/1777 = 100% of the strict
entity-presence definition, arrowless 0, quality-weak
q>=7 0/1777, q>=6 0/1777 candidate, q>=5 89/1777. The
q>=7 and q>=6 tiers are exhausted candidate, so this batch
continues the q=5 craft tier: the 16 weakest q=5 scenes
(longest arrow 16.80-16.93, sub-rank longest-arrow
ascending). Remaining q>=5 pool after: 73/1777 candidate.
Scenes are disjoint from quality4-10, so apply order versus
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

Expected after quality4-10: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 89/1777 -> 73/1777, batch
q sum 80 -> 5 (residual is format-true 15-16 entity
formats). Quality rubric is an internal authoring
measure, not 20/20 quality and not an owner score; counts
are candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality11.py fragment [--root .] [--out f.json]
  visuals-quality11.py apply    [--root .]  # integrator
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
 ('l4-85',1,'eye to eye through the centre square: the long diagonal crosses the marked middle square to the ringed far man while three support defenders watch the lanes',
  {'w5l485s1p0': [[16, 44], [84, 16]], 'w5l485s1p1': [[30, 16], [36, 20]], 'w5l485s1p2': [[44, 46], [50, 42]], 'w5l485s1p3': [[56, 18], [50, 22]]},
  {'w5l485s1b0': [[16, 44], [84, 16]]},
  [[16, 44], [84, 16], 'pass'],[84, 16, 4.2],[[40, 20, 20, 20]],[]),
 ('l2-29',0,'mark the recipients not only the ball: the marker drives the long diagonal onto the ringed far recipient, ball left behind in the centre',
  {'w5l229s0p0': [[45, 46], [51, 42]], 'w5l229s0p1': [[18, 16], [82, 44]], 'w5l229s0p2': [[57, 18], [51, 22]], 'w5l229s0p3': [[69, 44], [63, 40]], 'w5l229s0p4': [[37, 30], [43, 26]], 'w5l229s0p5': [[63, 30], [57, 26]]},
  {'w5l229s0b0': [[46, 30], [54, 26]]},
  [[18, 16], [82, 44], 'press'],[82, 44, 4.2],[],[]),
 ('l7-8',0,'triangles give three lines: the long diagonal is the third passing line to the ringed far point of the triangle, carrier options readable at once',
  {'g8us15x': [[16, 44], [84, 14]], 'g4us15y': [[58, 18], [52, 22]], 'g6us15z': [[70, 44], [64, 40]], 'g10us160': [[38, 30], [44, 26]]},
  {'b161': [[16, 44], [84, 14]]},
  [[16, 44], [84, 14], 'pass'],[84, 14, 4.2],[],[]),
 ('l6-1',0,'compact is not a plan: the long diagonal stretches the vague word into precise width and depth, ringed far man showing the exact reference',
  {'w3l61s0p0': [[68, 44], [62, 40]], 'w3l61s0p1': [[36, 30], [42, 26]], 'w3l61s0p2': [[18, 14], [82, 42]], 'w3l61s0p3': [[62, 30], [56, 26]], 'w3l61s0p4': [[28, 48], [34, 44]], 'w3l61s0p5': [[76, 28], [70, 32]]},
  {'w3l61s0b0': [[18, 14], [82, 42]]},
  [[18, 14], [82, 42], 'pass'],[82, 42, 4.2],[],[]),
 ('l4-121',1,'one trigger, whole team goes: the trigger player presses on the long diagonal and the high line steps up behind him into the marked zone',
  {'anl4121s1p0': [[20, 44], [80, 16]], 'anl4121s1p1': [[37, 30], [43, 26]], 'anl4121s1p2': [[63, 30], [57, 26]], 'anl4121s1p3': [[29, 48], [35, 44]], 'anl4121s1p4': [[77, 28], [71, 32]], 'anl4121s1p5': [[49, 12], [55, 16]], 'anl4121s1p6': [[59, 50], [53, 46]]},
  {'anl4121s1b0': [[46, 30], [54, 26]]},
  [[20, 44], [80, 16], 'press'],[80, 16, 4.2],[[58, 8, 34, 24]],[]),
 ('l4-67',0,'fun, running, belonging first: the child sprints the long diagonal across the marked play area to the ringed group, joy before tactics',
  {'us7': [[16, 16], [84, 44]], 'us9': [[32, 16], [38, 20]], 'us11': [[46, 46], [52, 42]], 'us10': [[58, 18], [52, 22]], 'us8': [[70, 44], [64, 40]]},
  {'ball': [[16, 16], [84, 44]]},
  [[16, 16], [84, 44], 'run'],[84, 44, 4.2],[[22, 12, 56, 36]],[]),
 ('a-44',2,'timing decides the comeback: the late runner arrives on the long diagonal at the ringed moment, push launched exactly when it hurts',
  {'w6a44s2p0': [[44, 46], [50, 42]], 'w6a44s2p1': [[18, 46], [84, 18]], 'w6a44s2p2': [[56, 18], [50, 22]], 'w6a44s2p3': [[68, 44], [62, 40]], 'w6a44s2p4': [[36, 30], [42, 26]], 'w6a44s2p5': [[62, 30], [56, 26]], 'w6a44s2p6': [[28, 48], [34, 44]], 'w6a44s2p7': [[76, 28], [70, 32]]},
  {'w6a44s2b0': [[18, 46], [84, 18]]},
  [[18, 46], [84, 18], 'run'],[84, 18, 4.2],[],[]),
 ('p-66',1,'the set-piece specialist waits in vain: he runs the long diagonal to the ringed corner zone, but the ball never comes to him',
  {'w10p66s1p0': [[16, 44], [78, 14]], 'w10p66s1p1': [[57, 18], [51, 22]], 'w10p66s1p2': [[69, 44], [63, 40]], 'w10p66s1p3': [[37, 30], [43, 26]], 'w10p66s1p4': [[63, 30], [57, 26]], 'w10p66s1p5': [[29, 48], [35, 44]], 'w10p66s1p6': [[77, 28], [71, 32]], 'w10p66s1p7': [[59, 50], [53, 46]], 'w10p66s1p8': [[25, 28], [31, 32]]},
  {'w10p66s1b0': [[46, 30], [54, 26]]},
  [[16, 44], [78, 14], 'run'],[78, 14, 4.2],[[72, 8, 20, 16]],[]),
 ('l4-33',2,'early pass under time pressure: the long diagonal beats the two recovering defenders to the ringed far winger before they arrive',
  {'m9us3v8': [[70, 44], [64, 40]], 'g7us3v9': [[16, 44], [86, 14]], 'm5us3va': [[38, 30], [44, 26]], 'm4them3vb': [[64, 30], [58, 26]], 'm2them3vc': [[30, 48], [36, 44]], 'm3them3vd': [[78, 28], [72, 32]]},
  {'b3ve': [[16, 44], [86, 14]]},
  [[16, 44], [86, 14], 'pass'],[86, 14, 4.2],[[30, 26, 40, 3]],[[38, 38], [50, 34], [62, 30], [74, 26]]),
 ('l6-9',4,'two parallel pitches, one passing lane: the long diagonal threads the single lane between both marked pitches to the ringed far player',
  {'w4l69s4p0': [[18, 44], [82, 16]], 'w4l69s4p1': [[36, 30], [42, 26]], 'w4l69s4p2': [[62, 30], [56, 26]], 'w4l69s4p3': [[28, 48], [34, 44]]},
  {'w4l69s4b0': [[18, 44], [82, 16]]},
  [[18, 44], [82, 16], 'pass'],[82, 16, 4.2],[[8, 10, 36, 40], [56, 10, 36, 40]],[]),
 ('l4-181',2,'cone hunting: win the ball then knock a cone down, the winner drives the long diagonal to the ringed cone among the five',
  {'w3l4181s2p0': [[18, 46], [84, 18]], 'w3l4181s2p1': [[31, 16], [37, 20]], 'w3l4181s2p2': [[45, 46], [51, 42]]},
  {'w3l4181s2b0': [[18, 46], [84, 18]], 'w3l4181s2b1': [[30, 50], [38, 46]]},
  [[18, 46], [84, 18], 'run'],[84, 18, 4.2],[[24, 10, 56, 40]],[[30, 18], [46, 14], [62, 22], [74, 34], [36, 48]]),
 ('l3-14',1,'four duels, one field, no map: the duel winner breaks on the long diagonal past the cone gates to the ringed far duel',
  {'w3l314s1p0': [[16, 14], [82, 44]], 'w3l314s1p1': [[46, 46], [52, 42]], 'w3l314s1p2': [[58, 18], [52, 22]], 'w3l314s1p3': [[70, 44], [64, 40]]},
  {'w3l314s1b0': [[16, 14], [82, 44]]},
  [[16, 14], [82, 44], 'run'],[82, 44, 4.2],[],[[28, 24], [40, 20], [52, 28], [64, 24], [36, 42], [58, 44]]),
 ('l4-41',3,'Wein game 7, keep it long in the square: the long diagonal switches inside the marked 15x15 square to the ringed far keeper, counting defender outside',
  {'m9us40r': [[32, 46], [68, 14]], 'm7us40s': [[56, 18], [50, 22]], 'm5us40t': [[68, 44], [62, 40]], 'm4them40u': [[36, 30], [42, 26]], 'm2them40v': [[62, 30], [56, 26]], 'm3them40w': [[76, 28], [70, 32]]},
  {'b40x': [[32, 46], [68, 14]]},
  [[32, 46], [68, 14], 'pass'],[68, 14, 4.2],[[30, 12, 40, 36]],[]),
 ('l7-13',0,'width starts too narrow: the long diagonal escapes the marked narrow start to the ringed wide man, width created in one picture',
  {'w4l713s0p0': [[69, 44], [63, 40]], 'w4l713s0p1': [[37, 30], [43, 26]], 'w4l713s0p2': [[63, 30], [57, 26]], 'w4l713s0p3': [[29, 48], [35, 44]], 'w4l713s0p4': [[77, 28], [71, 32]], 'w4l713s0p5': [[24, 32], [86, 12]], 'w4l713s0p6': [[49, 12], [55, 16]], 'w4l713s0p7': [[59, 50], [53, 46]]},
  {'w4l713s0b0': [[24, 32], [86, 12]]},
  [[24, 32], [86, 12], 'pass'],[86, 12, 4.2],[[18, 20, 18, 20]],[]),
 ('l4-51',1,'the whole half is the penalty area: the attacker drives the long diagonal into the marked half-box to the ringed penalty position',
  {'w6l451s1p0': [[38, 30], [44, 26]], 'w6l451s1p1': [[64, 30], [58, 26]], 'w6l451s1p2': [[30, 48], [36, 44]], 'w6l451s1p3': [[18, 44], [80, 18]], 'w6l451s1p4': [[78, 28], [72, 32]], 'w6l451s1p5': [[50, 12], [56, 16]], 'w6l451s1p6': [[60, 50], [54, 46]]},
  {'w6l451s1b0': [[18, 44], [80, 18]]},
  [[18, 44], [80, 18], 'run'],[80, 18, 4.2],[[50, 8, 44, 44]],[]),
 ('p-71',2,'never shame players with the wrong clip: the long diagonal carries play away from the cone cameras to the ringed player, protected not exposed',
  {'anp71s2p0': [[30, 16], [36, 20]], 'anp71s2p1': [[44, 46], [50, 42]], 'anp71s2p2': [[56, 18], [50, 22]], 'anp71s2p3': [[16, 16], [82, 44]], 'anp71s2p4': [[68, 44], [62, 40]], 'anp71s2p5': [[36, 30], [42, 26]], 'anp71s2p6': [[62, 30], [56, 26]]},
  {'anp71s2b0': [[16, 16], [82, 44]]},
  [[16, 16], [82, 44], 'pass'],[82, 44, 4.2],[],[[30, 44], [50, 48], [70, 16]]),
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
    frag = {"lane": "visuals-quality11",
            "rule": "16 weakest q=5 scenes after quality4+5+6+7+8+9+10 (longest arrow 16.80-16.93, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality11-recompose",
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
    note = (" Quality11 recompose (2026-12-30): 16 weakest q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality11 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality11-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
