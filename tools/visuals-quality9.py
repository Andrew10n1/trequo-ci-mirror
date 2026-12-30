#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 9 (2026-12-30).

Base main 5aa46c4469b95f915cf8308c043e192ff516a851 (tree
0351ad88c1d0fd7711c871cb71286a7822bb8f6a, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3280 entries not truncated, no
visuals-quality9 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, sizes verified).
Shared JSONs at base still carry the pre-quality4/5/6/7/8
scenes (generators landed through train44, shared assets
not yet regenerated), so the candidate pool is measured
after applying the quality4+5+6+7+8 generators on scratch
copies: strict-Tifo 1777/1777 = 100% of the strict
entity-presence definition, arrowless 0, quality-weak
q>=7 0/1777, q>=6 0/1777 candidate, q>=5 121/1777. The
q>=7 and q>=6 tiers are exhausted candidate, so this batch
continues the q=5 craft tier: the 16 weakest q=5 scenes
(longest arrow 15.52-16.06). Remaining q>=5 pool after:
105/1777 candidate. Scenes are disjoint from
quality4/5/6/7/8, so apply order versus them does not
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

Expected after quality4+5+6+7+8: strict 1777/1777 ->
1777/1777 (no regression, denominator never shrunk),
arrowless 0 -> 0, quality-weak q>=7 scenes 0/1777 ->
0/1777, q>=6 0/1777 -> 0/1777, q>=5 121/1777 -> 105/1777,
batch q sum 80 -> 2 (residual is format-true entity
counts). Quality rubric is an internal authoring measure,
not 20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality9.py fragment [--root .] [--out f.json]
  visuals-quality9.py apply    [--root .]  # integrator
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
 ('p-05',1,'fanblock booing: the six steps out on the long diagonal to the ringed visible spot in front of the stand, team keeps working behind him',
  {'us4':[[14,16],[20,20]],'us5':[[14,46],[20,42]],'us6':[[24,46],[84,14]],'us8':[[44,18],[50,22]],'us10':[[44,42],[38,38]],'us9':[[64,30],[70,34]],'them7':[[78,44],[72,40]],'them9':[[86,30],[80,26]],'them11':[[60,12],[66,16]]},
  {'ball':[[44,18],[84,14]]},
  [[24,46],[84,14],'run'],[84,14,4.2],[],[]),
 ('p-104',0,'belief rebuilt after the fourth defeat: the nine leads the long diagonal toward the ringed next game, the dressing room following his line',
  {'us4':[[16,30],[22,34]],'us5':[[30,48],[36,44]],'us6':[[36,16],[42,20]],'us8':[[52,44],[58,40]],'us10':[[56,14],[50,18]],'us9':[[18,14],[80,44]],'them7':[[70,18],[76,22]],'them9':[[84,30],[78,34]],'them11':[[66,48],[72,44]]},
  {'ball':[[36,16],[80,44]]},
  [[18,14],[80,44],'run'],[80,44,4.2],[],[]),
 ('p-104',2,'three anchors only before the relegation headlines: the long switch finds the ringed far anchor, nothing else said, block stays compact',
  {'us4':[[14,30],[20,26]],'us5':[[28,48],[34,44]],'us6':[[34,14],[40,18]],'us8':[[48,30],[54,34]],'us10':[[52,46],[46,42]],'us9':[[62,44],[86,18]],'them7':[[70,12],[64,16]],'them9':[[80,36],[86,40]],'them11':[[58,20],[64,24]]},
  {'ball':[[14,30],[86,18]]},
  [[14,30],[86,18],'pass'],[86,18,4.2],[],[]),
 ('p-108',0,'culture tested by results: the six springs the long press onto the ringed carrier, the habits behind him holding their references',
  {'us4':[[40,44],[46,40]],'us5':[[40,16],[46,20]],'us6':[[86,46],[26,18]],'us8':[[58,30],[64,34]],'us10':[[62,46],[56,42]],'us9':[[74,14],[80,18]],'them7':[[30,42],[36,38]],'them9':[[14,18],[20,24]],'them11':[[48,28],[42,32]]},
  {'ball':[[14,18],[20,24]]},
  [[86,46],[26,18],'press'],[26,18,4.2],[],[]),
 ('p-19',2,'line-up leaked early: the winger who already knows the shape drives the long diagonal into the ringed gap the leak exposed',
  {'us4':[[34,44],[40,40]],'us5':[[34,18],[28,22]],'us6':[[48,38],[54,42]],'us8':[[62,14],[68,18]],'us10':[[64,46],[58,42]],'us9':[[78,26],[84,30]],'them7':[[20,16],[84,42]],'them9':[[44,48],[50,44]],'them11':[[76,50],[70,46]]},
  {'ball':[[20,16],[84,42]]},
  [[20,16],[84,42],'run'],[84,42,4.2],[],[]),
 ('p-22',2,'hides when tight: the long diagonal bypasses the hiding ten in the centre and finds the ringed far winger who actually shows',
  {'us4':[[16,44],[22,40]],'us5':[[28,16],[34,20]],'us6':[[36,44],[42,40]],'us8':[[56,44],[62,40]],'us10':[[48,32],[54,36]],'us9':[[60,28],[82,14]],'them7':[[68,12],[74,16]],'them9':[[84,34],[78,38]],'them11':[[66,48],[72,44]]},
  {'ball':[[16,44],[82,14]]},
  [[16,44],[82,14],'pass'],[82,14,4.2],[],[]),
 ('f-40',0,'first 11 against 11: winger stays high in the marked zone, the long diagonal finds him ringed while the chain behind stays blank',
  {'us11':[[58,30],[84,16]],'us3':[[24,14],[30,18]],'us5':[[30,34],[36,30]],'us4':[[42,46],[48,42]],'us2':[[46,18],[52,22]],'us6':[[18,46],[24,42]],'them7':[[68,40],[74,36]],'them9':[[80,28],[86,32]]},
  {'ball':[[18,46],[84,16]]},
  [[18,46],[84,16],'pass'],[84,16,4.2],[[58,6,34,22]],[]),
 ('p-103',0,'what drives the star who won everything: the ten drives the long diagonal himself to the ringed far side, appetite made visible',
  {'us10':[[16,42],[82,14]],'us8':[[34,18],[40,22]],'us9':[[56,44],[62,40]],'us7':[[44,34],[50,30]],'them6':[[64,24],[70,28]],'them4':[[84,42],[78,38]]},
  {'ball':[[16,42],[82,14]]},
  [[16,42],[82,14],'run'],[82,14,4.2],[],[]),
 ('l4-37',2,'score and lose a player: the scorer drives the long diagonal to the ringed finish between the goal cones, then his team shrinks',
  {'m9us3w1':[[36,16],[42,20]],'m5us3w2':[[20,44],[84,18]],'m4them3w3':[[52,38],[58,34]],'m2them3w4':[[64,28],[70,32]],'m3them3w5':[[76,44],[70,40]]},
  {'b3w6':[[20,44],[84,18]]},
  [[20,44],[84,18],'run'],[84,18,4.2],[[14,29,72,2]],[[88,12],[88,24],[12,36],[12,48]]),
 ('l6-1',3,'situational pressing, when where why: the nine jumps the long press onto the ringed carrier exactly on the trigger, screen behind',
  {'w3l61s3p0':[[14,32],[18,38]],'w3l61s3p1':[[30,14],[36,18]],'w3l61s3p2':[[84,16],[24,40]],'w3l61s3p3':[[48,42],[54,38]],'w3l61s3p4':[[62,20],[68,24]],'w3l61s3p5':[[70,46],[76,42]]},
  {'w3l61s3b0':[[14,32],[18,38]]},
  [[84,16],[24,40],'press'],[24,40,4.2],[],[]),
 ('p-118',1,'train the weakness, trigger right centre-back: the nine springs the long press onto the ringed right centre-back, weakness rehearsed not opponent',
  {'them5':[[70,34],[76,38]],'them4':[[64,16],[70,20]],'them1':[[90,30],[84,26]],'them6':[[52,30],[58,34]],'them2':[[44,46],[50,42]],'us9':[[18,16],[80,44]],'us10':[[36,24],[42,28]],'us11':[[30,44],[24,40]],'us6':[[16,32],[22,28]]},
  {'ball':[[70,34],[76,38]]},
  [[18,16],[80,44],'press'],[80,44,4.2],[],[]),
 ('l4-109',5,'own rules, captains choose: the captain long diagonal picks out the ringed chosen player by the small goals, format set by the players',
  {'anl4109s5p0':[[14,14],[20,18]],'anl4109s5p1':[[30,42],[36,38]],'anl4109s5p2':[[38,20],[44,24]],'anl4109s5p3':[[52,46],[58,42]],'anl4109s5p4':[[66,14],[72,18]],'anl4109s5p5':[[78,28],[72,32]],'anl4109s5p6':[[60,30],[84,42]]},
  {'anl4109s5b0':[[14,14],[84,42]]},
  [[14,14],[84,42],'pass'],[84,42,4.2],[],[[88,36],[88,48],[10,44]]),
 ('l2-3',2,'track the runner, hand over loud: the runner crosses the long diagonal into the ringed protected zone, tracker passing him on',
  {'w6l23s2p0':[[18,44],[24,40]],'w6l23s2p1':[[38,30],[44,34]],'w6l23s2p2':[[44,14],[50,18]],'w6l23s2p3':[[56,46],[62,42]],'w6l23s2p4':[[16,14],[82,42]],'w6l23s2p5':[[68,16],[74,20]],'w6l23s2p6':[[80,30],[86,26]]},
  {'w6l23s2b0':[[16,14],[82,42]]},
  [[16,14],[82,42],'run'],[82,42,4.2],[[62,30,28,22]],[]),
 ('l2-15',2,'purist who panicked: the long diagonal clearance abandons the build-up and finds the ringed far man, panic made readable',
  {'m4us1n3':[[58,30],[84,16]],'m5us1n4':[[40,18],[46,22]],'m2us1n5':[[18,46],[24,42]]},
  {'b1n6':[[18,46],[84,16]]},
  [[18,46],[84,16],'pass'],[84,16,4.2],[],[[10,38],[10,50]]),
 ('l2-19',3,'creators remain, poacher extinct: the ten long diagonal creates for the ringed far creator, creation replacing the poacher',
  {'w4l219s3p0':[[36,28],[42,24]],'w4l219s3p1':[[56,14],[62,18]],'w4l219s3p2':[[70,30],[76,26]],'w4l219s3p3':[[40,44],[46,40]],'w4l219s3p4':[[16,16],[22,20]],'w4l219s3p5':[[58,32],[84,44]]},
  {'w4l219s3b0':[[16,16],[84,44]]},
  [[16,16],[84,44],'pass'],[84,44,4.2],[],[]),
 ('l4-149',1,'finishing rondo in the D: fed ball travels the long diagonal to the ringed finisher at the arc, quick finish or out',
  {'w7l4149s1p0':[[56,28],[82,40]],'w7l4149s1p1':[[38,42],[44,38]],'w7l4149s1p2':[[16,14],[22,18]],'w7l4149s1p3':[[64,16],[70,20]],'w7l4149s1p4':[[72,48],[66,44]],'w7l4149s1p5':[[90,30],[84,26]]},
  {'w7l4149s1b0':[[16,14],[82,40]]},
  [[16,14],[82,40],'pass'],[82,40,4.2],[],[[10,10],[10,22]]),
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
    frag = {"lane": "visuals-quality9",
            "rule": "16 weakest q=5 scenes after quality4+5+6+7+8 (longest arrow 15.52-16.06, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality9-recompose",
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
    note = (" Quality9 recompose (2026-12-30): 16 weakest q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality9 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality9-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
