#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 8 (2026-12-30).

Base main 509d746025ac647401030a81527b4f7cd759867d (tree
cf33f37c6c8c8f83cfd83a827373b81d51919681, verified live via
GitHub Trequo connector API-only, no tarball: commit tree
match, recursive tree 3274 entries not truncated, no
visuals-quality8 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified).
Shared JSONs at base still carry the pre-quality4/5/6/7
scenes (generators landed in train43 and earlier, shared
assets not yet regenerated), so the candidate pool is
measured after applying the quality4+5+6+7 generators on
scratch copies: strict-Tifo 1777/1777 = 100% of the strict
entity-presence definition, arrowless 0, quality-weak
q>=7 0/1777, q>=6 0/1777 candidate, q=5 137/1777. The
q>=7 and q>=6 tiers are exhausted candidate, so this batch
opens the next craft tier: the 16 weakest q=5 scenes
(longest arrow 15.1-15.5). Remaining q=5 pool after:
121/1777 candidate. Scenes are disjoint from
quality4/5/6/7, so apply order versus them does not
matter; q=5 asserted per scene either way.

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

Expected after quality4+5+6+7: strict 1777/1777 ->
1777/1777 (no regression, denominator never shrunk),
arrowless 0 -> 0, quality-weak q>=7 scenes 0/1777 ->
0/1777, q>=6 0/1777 -> 0/1777, q>=5 137/1777 -> 121/1777,
batch q sum 80 -> 6 (residual is format-true entity
counts). Quality rubric is an internal authoring measure,
not 20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality8.py fragment [--root .] [--out f.json]
  visuals-quality8.py apply    [--root .]  # integrator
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
 ('l2-17',3,'back three, same shape different tone: the middle man steps out on the long diagonal into midfield, ringed beyond the line, wingers holding width',
  {'w3l217s3p0':[[16,30],[22,26]],'w3l217s3p1':[[30,12],[36,16]],'w3l217s3p2':[[30,48],[36,44]],'w3l217s3p3':[[28,44],[84,16]],'w3l217s3p4':[[62,18],[68,22]],'w3l217s3p5':[[62,42],[56,38]],'w3l217s3p6':[[78,10],[72,14]],'w3l217s3p7':[[84,48],[78,44]]},
  {'w3l217s3b0':[[62,18],[84,16]]},
  [[28,44],[84,16],'run'],[84,16,4.2],[],[]),
 ('p-117',1,'train the gap, not the model: the winger sprints the long diagonal into the ringed gap zone, the dragged-out defender stranded behind him',
  {'them4':[[80,34],[74,30]],'them5':[[80,48],[86,44]],'them1':[[92,30],[86,30]],'them3':[[64,12],[58,16]],'us7':[[18,44],[82,14]],'us9':[[58,28],[64,24]],'us6':[[44,36],[50,32]],'us4':[[28,16],[34,20]],'us5':[[28,50],[22,46]]},
  {'ball':[[44,36],[82,14]]},
  [[18,44],[82,14],'run'],[82,14,4.2],[[66,6,26,18]],[]),
 ('f-09',3,'the handball that was not: the long diagonal finds the ringed far winger clean, no hand near it, defence turned',
  {'w6f09s3p0':[[40,30],[46,34]],'w6f09s3p1':[[24,44],[30,40]],'w6f09s3p2':[[36,50],[42,46]],'w6f09s3p3':[[14,30],[20,34]],'w6f09s3p4':[[58,34],[86,14]]},
  {'w6f09s3b0':[[24,44],[86,14]]},
  [[24,44],[86,14],'pass'],[86,14,4.2],[],[]),
 ('l4-27',3,'beat him, beat the next, finish: the carrier drives the long diagonal past both staggered defenders to the ringed finish at the goal',
  {'g4them3uq':[[46,38],[52,42]],'g6them3ur':[[68,26],[62,22]],'m7us3us':[[18,46],[88,16]],'g9us3ut':[[30,20],[36,16]]},
  {'b3uu':[[18,46],[88,16]]},
  [[18,46],[88,16],'run'],[88,16,4.2],[],[[92,24],[92,34],[14,42],[14,50]]),
 ('l4-51',0,'Football 8 between the penalty areas: the long diagonal switch inside the marked field finds the ringed runner at the movable goal',
  {'w6l451s0p0':[[16,30],[22,26]],'w6l451s0p1':[[26,46],[32,42]],'w6l451s0p2':[[58,44],[64,40]],'w6l451s0p3':[[70,28],[84,16]],'w6l451s0p4':[[66,18],[60,22]],'w6l451s0p5':[[78,38],[84,42]],'w6l451s0p6':[[44,20],[38,24]]},
  {'w6l451s0b0':[[26,46],[84,16]]},
  [[26,46],[84,16],'pass'],[84,16,4.2],[[22,10,56,40]],[[46,10],[54,10]]),
 ('l2-11',2,'a real zone: the extra man springs the long press onto the ringed carrier inside the marked zone, the line holding its references behind',
  {'g2us0u4':[[52,12],[58,16]],'g3us0u5':[[52,48],[58,44]],'m6us0u6':[[84,14],[40,34]],'m8us0u7':[[66,36],[60,40]],'m9them0u8':[[26,44],[34,40]]},
  {'b0u9':[[26,44],[34,40]]},
  [[84,14],[40,34],'press'],[40,34,4.2],[[24,30,28,22]],[]),
 ('p-99',2,'red zone at minute 70: the ringed player walks the long diagonal off to the touchline, change made on data not feeling',
  {'anp99s2p0':[[70,28],[18,50]],'anp99s2p1':[[36,16],[42,20]],'anp99s2p2':[[36,46],[30,42]],'anp99s2p3':[[78,16],[72,20]],'anp99s2p4':[[78,44],[84,40]],'anp99s2p5':[[58,36],[64,40]]},
  {'anp99s2b0':[[58,36],[64,40]]},
  [[70,28],[18,50],'run'],[18,50,4.2],[],[[30,14],[44,20],[58,26]]),
 ('l6-13',1,'double six: one six springs the long diagonal to close the seam, ringed on the carrier, the other six stays screening',
  {'w4l613s1p0':[[58,36],[64,40]],'w4l613s1p1':[[76,16],[82,10]],'w4l613s1p2':[[16,48],[72,16]],'w4l613s1p3':[[44,44],[38,40]],'w4l613s1p4':[[30,14],[36,10]],'w4l613s1p5':[[56,50],[62,46]]},
  {'w4l613s1b0':[[76,16],[82,10]]},
  [[16,48],[72,16],'press'],[72,16,4.2],[[38,18,30,24]],[]),
 ('l3-13',1,'defending as a raid: the raider crosses from the home zone on the long diagonal into the ringed raid zone, pack locked behind the cone trigger',
  {'m7us1o9':[[20,46],[82,18]],'m8us1oa':[[34,18],[40,14]],'m9us1ob':[[42,38],[48,42]],'m10us1oc':[[28,28],[34,24]],'m4them1od':[[70,44],[76,40]],'m5them1oe':[[86,42],[80,46]],'m6them1of':[[66,26],[60,22]],'m11them1og':[[88,14],[84,10]]},
  {'b1oh':[[88,14],[84,10]]},
  [[20,46],[82,18],'press'],[82,18,4.2],[[8,12,30,36],[62,12,30,36]],[[50,30]]),
 ('l7-2',3,'conditioning inside the phase: the long switch across the coned phase area finds the ringed runner, work hidden in the game',
  {'w6l72s3p0':[[22,44],[28,40]],'w6l72s3p1':[[38,18],[44,14]],'w6l72s3p2':[[58,42],[52,38]],'w6l72s3p3':[[72,34],[78,38]],'w6l72s3p4':[[64,28],[80,16]],'w6l72s3p5':[[42,38],[48,34]]},
  {'w6l72s3b0':[[22,44],[80,16]]},
  [[22,44],[80,16],'pass'],[80,16,4.2],[],[[18,12],[18,48],[82,12],[82,48]]),
 ('l4-33',1,'3:1 attack: striker dribbles at the defender then the long diagonal pass finds the ringed far winger for the direct finish',
  {'m9us3v3':[[30,46],[44,34]],'g7us3v4':[[18,24],[24,20]],'m5us3v5':[[62,44],[86,14]],'m4them3v6':[[52,30],[46,26]]},
  {'b3v7':[[30,46],[44,34],[86,14]]},
  [[30,46],[86,14],'pass'],[86,14,4.2],[[14,28,72,2]],[[18,10],[22,10],[78,10],[82,10]]),
 ('a-17',2,'small, intensive, with ball: the long diagonal switch out of the coned small game finds the ringed runner, engine work at full stretch',
  {'ana17s2p0':[[16,16],[22,20]],'ana17s2p1':[[52,18],[58,22]],'ana17s2p2':[[64,42],[58,38]],'ana17s2p3':[[40,36],[46,40]],'ana17s2p4':[[18,46],[24,42]],'ana17s2p5':[[68,26],[84,14]],'ana17s2p6':[[78,34],[84,38]]},
  {'ana17s2b0':[[18,46],[84,14]]},
  [[18,46],[84,14],'pass'],[84,14,4.2],[],[[34,14],[50,46],[66,14]]),
 ('l4-82',3,'warm-up squares, kids first: the carrier drives the long diagonal across the square to the ringed far corner, programme follows the play',
  {'anl482s3p0':[[28,30],[34,26]],'anl482s3p1':[[54,16],[60,20]],'anl482s3p2':[[66,30],[60,34]],'anl482s3p3':[[44,44],[50,40]],'anl482s3p4':[[36,48],[30,44]],'anl482s3p5':[[72,44],[78,40]],'anl482s3p6':[[16,14],[82,44]]},
  {'anl482s3b0':[[16,14],[82,44]]},
  [[16,14],[82,44],'run'],[82,44,4.2],[],[[30,18],[30,42],[70,18]]),
 ('l6-12',2,'from the strip to the whole line: the long diagonal leaves the marked strip and finds the ringed runner beyond the line',
  {'w4l612s2p0':[[18,48],[24,44]],'w4l612s2p1':[[36,20],[42,16]],'w4l612s2p2':[[66,28],[84,14]],'w4l612s2p3':[[58,42],[64,46]],'w4l612s2p4':[[72,36],[66,32]]},
  {'w4l612s2b0':[[18,48],[84,14]]},
  [[18,48],[84,14],'pass'],[84,14,4.2],[[42,8,16,44]],[]),
 ('f-10',2,'delayed goal kick, press invited: the striker springs the long press onto the ringed keeper area, bait taken exactly as planned',
  {'w5f10s2p0':[[14,30],[20,26]],'w5f10s2p1':[[36,14],[42,10]],'w5f10s2p2':[[36,46],[42,50]],'w5f10s2p3':[[84,44],[22,34]],'w5f10s2p4':[[64,18],[58,22]]},
  {'w5f10s2b0':[[14,30],[20,26]]},
  [[84,44],[22,34],'press'],[22,34,4.2],[],[]),
 ('f-37',1,'U16 clear task: the long diagonal switch beats the compact block to the ringed far winger, every task readable at a glance',
  {'us4':[[38,16],[44,20]],'us5':[[38,44],[44,40]],'us6':[[50,30],[44,26]],'us8':[[60,18],[66,14]],'us10':[[60,42],[54,38]],'us9':[[72,30],[66,34]],'them7':[[18,14],[24,18]],'them9':[[52,48],[58,44]],'them11':[[68,32],[84,44]]},
  {'ball':[[18,14],[84,44]]},
  [[18,14],[84,44],'pass'],[84,44,4.2],[],[]),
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
    frag = {"lane": "visuals-quality8",
            "rule": "16 weakest q=5 scenes after quality4+5+6+7 (longest arrow 15.1-15.5, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality8-recompose",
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
    note = (" Quality8 recompose (2026-12-30): 16 weakest q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality8 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality8-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
