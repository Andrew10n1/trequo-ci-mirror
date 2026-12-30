#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 7 (2026-12-30).

Base main b0b7d0b2ec8cf99dc58f5db0d278ee3a574a468b (tree
abe2a4bb19959dbb2d0b7e8d7b2c0149ea826232, verified live via
GitHub Trequo connector API-only, no tarball: commit tree
match, recursive tree 3270 entries not truncated, no
visuals-quality7 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified).
Shared JSONs at base still carry the pre-quality4/5/6 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the
quality4+5+6 fragments on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q=6 15/1777
candidate. This batch takes all 15 remaining q=6 scenes
(longest arrow 17.7-24.0). Remaining q=6 pool after:
0/1777 candidate. Scenes are disjoint from quality4/5/6,
so apply order versus them does not matter; q=6 asserted
per scene either way.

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

Expected after quality4+5+6: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777, q>=6
scenes 15/1777 -> 0/1777, batch q sum 90 -> 38 (residual
is format-true entity/zone/player counts). Quality rubric
is an internal authoring measure, not 20/20 quality and
not an owner score; counts are candidate-unproven until
integrator apply + exact-head proof.

Usage:
  visuals-quality7.py fragment [--root .] [--out f.json]
  visuals-quality7.py apply    [--root .]  # integrator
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
 ('l4-185',1,'snookered: the pass strikes the line ball in the far corner box and knocks it goalwards, ringed at the corner, defender stranded mid-pitch',
  {'w4l4185s1p0':[[36,48],[42,44]],'w4l4185s1p1':[[52,20],[58,26]],'w4l4185s1p2':[[18,44],[24,40]]},
  {'w4l4185s1b0':[[84,14],[90,10]],'w4l4185s1b1':[[18,44],[84,14]]},
  [[18,44],[84,14],'pass'],[84,14,4.2],
  [[16,12,68,36],[78,12,6,6],[78,42,6,6],[16,12,6,6],[16,42,6,6]],[]),
 ('l6-38',0,'progress by shrinking one variable: the same game in the big field left and the shrunk field right, the long pass into the ringed player proving the smaller space still plays',
  {'w8l638s0p0':[[14,16],[20,20]],'w8l638s0p1':[[24,34],[18,38]],'w8l638s0p2':[[34,18],[40,14]],'w8l638s0p3':[[38,42],[32,46]],'w8l638s0p4':[[48,28],[42,24]],'w8l638s0p5':[[28,24],[34,28]],'w8l638s0p6':[[44,44],[50,40]],'w8l638s0p7':[[18,46],[24,42]],'w8l638s0p8':[[76,24],[82,30]],'w8l638s0p9':[[62,38],[68,34]],'w8l638s0p10':[[66,16],[60,20]],'w8l638s0p11':[[88,42],[82,46]],'w8l638s0p12':[[70,26],[64,30]],'w8l638s0p13':[[86,18],[80,14]],'w8l638s0p14':[[64,46],[70,42]],'w8l638s0p15':[[90,32],[84,36]]},
  {'w8l638s0b0':[[14,16],[82,30]]},
  [[14,16],[82,30],'pass'],[82,30,4.2],
  [[10,10,44,40],[58,16,34,28]],[]),
 ('l3-1',1,'5v3 on mini goals: the overload keeps the ball moving until the free man is found beyond the three, ringed at the mini goal',
  {'w3l31s1p0':[[18,30],[24,26]],'w3l31s1p1':[[30,16],[36,20]],'w3l31s1p2':[[38,38],[32,42]],'w3l31s1p3':[[24,46],[30,42]],'w3l31s1p4':[[78,22],[84,16]],'w3l31s1p5':[[56,24],[50,20]],'w3l31s1p6':[[58,40],[64,44]],'w3l31s1p7':[[68,30],[62,26]]},
  {'w3l31s1b0':[[24,46],[48,34],[84,16]]},
  [[24,46],[84,16],'pass'],[84,16,4.2],
  [],[[88,24],[88,36],[12,24],[12,36]]),
 ('l6-40',2,'one disruptor goes into the attackers field: he leaves the chain and hunts the long diagonal across, ringed as he arrives on the ball side',
  {'w10l640s2p0':[[62,14],[68,18]],'w10l640s2p1':[[66,30],[72,26]],'w10l640s2p2':[[62,46],[68,42]],'w10l640s2p3':[[84,44],[28,20]],'w10l640s2p4':[[16,18],[22,14]],'w10l640s2p5':[[20,42],[26,46]],'w10l640s2p6':[[36,16],[30,12]],'w10l640s2p7':[[34,34],[40,30]],'w10l640s2p8':[[78,16],[84,12]],'w10l640s2p9':[[80,30],[86,34]],'w10l640s2p10':[[78,44],[72,48]],'w10l640s2p11':[[90,22],[84,26]]},
  {'w10l640s2b0':[[16,18],[28,20]]},
  [[84,44],[28,20],'press'],[28,20,4.2],
  [[8,12,40,36],[52,12,40,36]],[]),
 ('l4-141',2,'8v9 diamond press: the bait is taken, then the ACM springs the long press onto the ringed ball carrier, diamond locked behind him',
  {'w6l4141s2p0':[[88,30],[82,34]],'w6l4141s2p1':[[70,14],[76,18]],'w6l4141s2p2':[[70,46],[76,42]],'w6l4141s2p3':[[58,30],[64,26]],'w6l4141s2p4':[[48,16],[42,20]],'w6l4141s2p5':[[48,44],[42,40]],'w6l4141s2p6':[[36,30],[42,34]],'w6l4141s2p7':[[80,22],[74,18]],'w6l4141s2p8':[[68,44],[37,23]],'w6l4141s2p9':[[52,36],[58,40]],'w6l4141s2p10':[[24,24],[30,18]]},
  {'w6l4141s2b0':[[80,22],[52,36],[30,18]]},
  [[68,44],[30,18],'press'],[30,18,4.2],
  [],[]),
 ('p-87',0,'lead held high at 1:0: instead of sinking, the team stays up and plays the long pass to the ringed winger, line high behind the ball',
  {'us1':[[12,30],[18,34]],'us2':[[34,14],[40,10]],'us4':[[32,26],[38,22]],'us5':[[32,38],[38,42]],'us3':[[34,50],[40,46]],'us8':[[52,18],[84,14]],'us6':[[36,38],[30,44]],'us10':[[52,42],[58,46]],'them6':[[70,30],[64,34]],'them8':[[72,16],[66,12]],'them10':[[72,44],[66,48]],'them9':[[62,24],[56,28]]},
  {'ball':[[36,38],[84,14]]},
  [[36,38],[84,14],'pass'],[84,14,4.2],
  [],[]),
 ('l7-17',3,'four zones, pole gates for one, large goal for two: circulation through the zones ends with the long pass to the ringed striker at the large goal',
  {'w7l717s3p0':[[20,30],[26,26]],'w7l717s3p1':[[38,18],[44,22]],'w7l717s3p2':[[40,42],[34,46]],'w7l717s3p3':[[80,36],[86,30]],'w7l717s3p4':[[58,24],[52,20]],'w7l717s3p5':[[60,40],[66,44]],'w7l717s3p6':[[72,18],[66,14]]},
  {'w7l717s3b0':[[20,30],[86,30]]},
  [[20,30],[86,30],'pass'],[86,30,4.2],
  [[12,12,17,36],[31,12,17,36],[50,12,17,36],[69,12,17,36],[86,24,8,12],[69,14,6,6],[69,40,6,6]],
  [[72,16],[72,20],[72,40],[72,44]]),
 ('l6-34',1,'three offset gates per side, central gate worth more: the long dribble goes through the central gate, ringed beyond it for double',
  {'w3l634s1p0':[[66,20],[60,16]],'w3l634s1p1':[[34,42],[90,30]],'w3l634s1p2':[[44,18],[50,14]]},
  {'w3l634s1b0':[[34,42],[90,30]]},
  [[34,42],[90,30],'run'],[90,30,4.2],
  [[14,12,72,36]],
  [[20,12],[20,16],[16,28],[16,32],[20,44],[20,48],[80,12],[80,16],[84,28],[84,32],[80,44],[80,48]]),
 ('l6-36',0,'open the build-up through the full-back: the long diagonal switches play to the ringed full-back in his sector, winger pinning ahead of him',
  {'w10l636s0p0':[[88,32],[82,36]],'w10l636s0p1':[[76,22],[70,18]],'w10l636s0p2':[[76,42],[70,46]],'w10l636s0p3':[[54,20],[48,24]],'w10l636s0p4':[[62,34],[56,30]],'w10l636s0p5':[[42,14],[36,18]],'w10l636s0p6':[[22,46],[28,42]],'w10l636s0p7':[[16,44],[22,40]],'w10l636s0p8':[[72,18],[78,14]],'w10l636s0p9':[[38,36],[44,40]],'w10l636s0p10':[[86,12],[80,8]],'w10l636s0p11':[[64,46],[70,42]]},
  {'w10l636s0b0':[[16,44],[78,14]]},
  [[16,44],[78,14],'pass'],[78,14,4.2],
  [[12,12,76,36]],[[30,10],[70,50]]),
 ('l6-34',0,'dribble through a gate to score: the carrier drives the long diagonal through the top gate, ringed beyond it, defender beaten inside',
  {'w3l634s0p0':[[62,28],[56,24]],'w3l634s0p1':[[58,44],[64,48]],'w3l634s0p2':[[30,46],[88,14]],'w3l634s0p3':[[42,20],[48,16]]},
  {'w3l634s0b0':[[30,46],[88,14]]},
  [[30,46],[88,14],'run'],[88,14,4.2],
  [[14,12,72,36]],
  [[18,10],[18,14],[22,26],[22,30],[18,42],[18,46],[82,10],[82,14],[78,26],[78,30],[82,42],[82,46]]),
 ('l4-183',2,'magic ball: pass round the edge of the cube, then the long shot past the defender into the ringed far side',
  {'w4l4183s2p0':[[30,14],[36,18]],'w4l4183s2p1':[[34,46],[28,42]],'w4l4183s2p2':[[18,14],[24,10]],'w4l4183s2p3':[[72,34],[78,40]],'w4l4183s2p4':[[64,16],[70,12]]},
  {'w4l4183s2b0':[[36,18],[42,22]],'w4l4183s2b1':[[78,40],[84,44]],'w4l4183s2b2':[[28,42],[34,38]],'w4l4183s2b3':[[18,14],[86,38]]},
  [[18,14],[86,38],'pass'],[86,38,4.2],
  [[14,12,72,36]],[[46,26],[54,26],[46,34],[54,34]]),
 ('l4-185',0,'corner ball: the long pass into the far corner box, ringed receiver in the corner, ball coming straight back out',
  {'w4l4185s0p0':[[38,20],[44,16]],'w4l4185s0p1':[[42,40],[36,44]],'w4l4185s0p2':[[56,30],[50,26]],'w4l4185s0p3':[[52,16],[58,20]],'w4l4185s0p4':[[60,44],[66,40]],'w4l4185s0p5':[[80,20],[86,14]],'w4l4185s0p6':[[28,44],[34,40]]},
  {'w4l4185s0b0':[[28,44],[86,14],[40,36]]},
  [[28,44],[86,14],'pass'],[86,14,4.2],
  [[14,12,72,36],[80,12,6,6],[80,42,6,6],[14,12,6,6],[14,42,6,6]],[]),
 ('l6-30',1,'two disturbers, more pressure, less time: both hunt into the build-up field, the long press arrow onto the ringed carrier, second disturber locking the lane',
  {'w10l630s1p0':[[62,14],[68,18]],'w10l630s1p1':[[64,34],[70,30]],'w10l630s1p2':[[70,14],[38,26]],'w10l630s1p3':[[70,46],[33,23]],'w10l630s1p4':[[18,30],[24,34]],'w10l630s1p5':[[20,12],[26,18]],'w10l630s1p6':[[22,48],[28,44]],'w10l630s1p7':[[42,38],[48,42]],'w10l630s1p8':[[84,16],[90,12]],'w10l630s1p9':[[84,44],[90,48]],'w10l630s1p10':[[76,24],[82,20]],'w10l630s1p11':[[76,38],[82,42]]},
  {'w10l630s1b0':[[20,12],[26,18]]},
  [[70,46],[26,18],'press'],[26,18,4.2],
  [[8,12,40,36],[52,12,40,36]],[]),
 ('l6-14',1,'the borrowed block, Costa Rica 5-4-1: five, four and the lone nine shift together as the long pass is played into the ringed screen and absorbed',
  {'g1us2hh':[[14,26],[20,30]],'m2us2hi':[[34,12],[40,16]],'m3us2hj':[[34,48],[40,44]],'m4us2hk':[[32,22],[38,26]],'m5us2hl':[[30,34],[36,30]],'m6us2hm':[[32,42],[38,38]],'m8us2hn':[[50,16],[56,20]],'m7us2ho':[[50,44],[56,40]],'m10us2hp':[[46,32],[52,26]],'m11us2hq':[[48,38],[54,34]],'m9us2hr':[[68,34],[74,30]],'m11them2hs':[[88,38],[82,42]]},
  {'b2ht':[[88,38],[52,26]]},
  [[88,38],[52,26],'pass'],[52,26,4.2],
  [[28,14,32,32]],[]),
 ('l6-30',0,'one disturber joins the chain: he breaks from the chain on the long diagonal into the build-up field, ringed on arrival at the carrier',
  {'w10l630s0p0':[[62,12],[68,16]],'w10l630s0p1':[[64,26],[70,22]],'w10l630s0p2':[[64,40],[70,44]],'w10l630s0p3':[[72,14],[35,37]],'w10l630s0p4':[[18,26],[24,22]],'w10l630s0p5':[[22,14],[28,18]],'w10l630s0p6':[[22,48],[28,42]],'w10l630s0p7':[[40,32],[46,36]],'w10l630s0p8':[[84,14],[90,18]],'w10l630s0p9':[[84,46],[90,42]],'w10l630s0p10':[[76,24],[82,28]],'w10l630s0p11':[[76,38],[82,34]]},
  {'w10l630s0b0':[[22,48],[28,42]]},
  [[72,14],[28,42],'press'],[28,42,4.2],
  [[8,12,40,36],[52,12,40,36]],[]),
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
    frag = {"lane": "visuals-quality7",
            "rule": "all 15 remaining q=6 scenes after quality4+5+6 (longest arrow 17.7-24.0) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality7-recompose",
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
    note = (" Quality7 recompose (2026-12-30): all 15 remaining "
            "q=6 scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality7 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality7-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
