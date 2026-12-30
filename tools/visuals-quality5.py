#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 5 (2026-12-30).

Base main dbd4a51ad86a52baea268051c64e39fbf714f2c8 (tree
300595cebbdb05b9bb87be9ceae9126b48d95946, verified live via
GitHub Trequo connector API-only, no tarball: commit tree
match, recursive tree 3256 entries not truncated, no
visuals-quality5 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified).
Shared JSONs at base still carry the pre-quality4 scenes
(generator landed train40, shared assets not yet
regenerated), so the candidate pool is measured after
applying tools/visuals-quality5.py on scratch copies:
strict-Tifo 1777/1777 = 100% of the strict entity-presence
definition, arrowless 0, quality-weak q>=7 0/1777, q=6
47/1777 candidate. This batch takes the 16 weakest of
those 47 sub-ranked by longest arrow ascending, then ring
detachment descending, then entity count descending: the
11 remaining tied 16.5-unit detached-ring template scenes
(p-76 with its zone first, then p-09/102/109/114/20/35/
39/43/69/78) plus the 5 concrete scenes at 16.6-16.8
units (organised chaos, 2-zone transition, release of
prisoners, chase the keeper, quick attack). Remaining
q=6 pool after: 31/1777 candidate. Scenes are disjoint
from quality4, so apply order versus quality4 does not
matter; q=6 asserted per scene either way.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, arc count and
verdict labels are preserved per scene. Each scene is
recomposed wholesale with its own concept geometry so
the ONE huge arrow is the caption action, ring on the
focal figure at the arrow head, quiet supporting figures,
every player moves >=4.0 units. No two scenes share
player-path geometry. Entities carry no colour; renderer
owns gold #E3C078 on deep violet #201438, exactly the
existing 2 board styles, no Tifo assets.

Expected after quality4: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777, q>=6
scenes 47/1777 -> 31/1777, batch q sum 96 -> 4. Quality
rubric is an internal authoring measure, not 20/20
quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality5.py fragment [--root .] [--out f.json]
  visuals-quality5.py apply    [--root .]  # integrator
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
 ('p-76',2,'Friday transitions, stay fresh: one last sharp transition rehearsal, the long switch to the ringed far winger at match speed while the load stays light and the rest hold their lanes',
  {'us6':[[16,44],[22,40]],'us9':[[56,36],[62,32]],'us7':[[40,50],[46,46]],'us11':[[76,20],[84,16]],'them4':[[70,44],[65,40]],'them5':[[72,28],[67,31]],'them8':[[50,22],[45,25]]},
  {'ball':[[22,40],[84,16]]},[[22,40],[84,16],'pass'],[84,16,4.2],[[14,12,76,36]],[]),
 ('p-09',0,'after the title the team goes satisfied: hunger renewed by the long diagonal to the ringed runner attacking the far post like it is the first final again, support arriving behind',
  {'us6':[[14,16],[20,20]],'us9':[[58,24],[64,20]],'us7':[[36,44],[42,40]],'us11':[[78,42],[86,46]],'them4':[[72,18],[67,22]],'them5':[[74,34],[69,31]],'them8':[[50,34],[45,37]]},
  {'ball':[[20,20],[86,46]]},[[20,20],[86,46],'pass'],[86,46,4.2],[],[]),
 ('p-102',2,'derby nerves made smaller: one simple long outlet to the ringed wide man shrinks the pressure, every other role plain and spread so nobody carries the whole derby alone',
  {'us6':[[18,30],[24,26]],'us9':[[52,42],[58,46]],'us7':[[42,14],[48,18]],'us11':[[80,12],[88,10]],'them4':[[66,36],[61,33]],'them5':[[70,20],[65,24]],'them8':[[48,32],[43,35]]},
  {'ball':[[24,26],[88,10]]},[[24,26],[88,10],'pass'],[88,10,4.2],[],[]),
 ('p-109',0,'minute 23, the centre-back misplaces the pass and the goal falls: next ball yours, the ringed defender steps in on the long recovery diagonal and wins the next duel cleanly',
  {'us6':[[30,48],[36,44]],'us9':[[54,18],[60,14]],'us7':[[44,34],[50,38]],'us11':[[24,14],[80,40]],'them4':[[86,24],[82,28]],'them5':[[88,50],[84,46]],'them8':[[78,34],[84,34]]},
  {'ball':[[84,34],[86,24]]},[[24,14],[80,40],'press'],[80,40,4.2],[],[]),
 ('p-114',1,'training gains purpose: the player now knows what the work is for, the long diagonal to the ringed teammate he has been rehearsing all week, roles connected end to end',
  {'us6':[[12,52],[18,48]],'us9':[[48,28],[54,24]],'us7':[[32,16],[38,20]],'us11':[[74,14],[82,12]],'them4':[[64,42],[59,39]],'them5':[[68,26],[63,29]],'them8':[[44,44],[49,47]]},
  {'ball':[[18,48],[54,24],[82,12]]},[[18,48],[82,12],'pass'],[82,12,4.2],[],[]),
 ('p-20',2,'the farewell, what remains when you go: the structure outlives the coach, the long switch still finds the ringed far man because the principles were taught, not borrowed',
  {'us6':[[16,20],[22,16]],'us9':[[60,44],[66,48]],'us7':[[38,36],[44,32]],'us11':[[78,48],[86,52]],'them4':[[70,24],[65,27]],'them5':[[72,38],[67,35]],'them8':[[50,18],[45,21]]},
  {'ball':[[22,16],[86,52]]},[[22,16],[86,52],'pass'],[86,52,4.2],[],[]),
 ('p-35',2,'the season end prepared early: the long diagonal to the ringed successor already rehearsed before the old season closes, succession spread across the whole pitch not improvised',
  {'us6':[[20,48],[26,52]],'us9':[[44,18],[50,14]],'us7':[[58,40],[64,36]],'us11':[[82,18],[88,14]],'them4':[[74,34],[69,37]],'them5':[[76,48],[71,45]],'them8':[[52,30],[47,33]]},
  {'ball':[[26,52],[88,14]]},[[26,52],[88,14],'pass'],[88,14,4.2],[],[]),
 ('p-39',1,'the win nobody learns from: learn from wins too, the long switch to the ringed weak-side man repeats what worked on purpose instead of trusting the scoreline',
  {'us6':[[14,36],[20,32]],'us9':[[62,16],[68,20]],'us7':[[34,52],[40,48]],'us11':[[76,44],[84,48]],'them4':[[68,32],[63,35]],'them5':[[70,48],[75,44]],'them8':[[48,26],[43,29]]},
  {'ball':[[20,32],[84,48]]},[[20,32],[84,48],'pass'],[84,48,4.2],[],[]),
 ('p-43',1,'form forces the phase: the shape itself creates the next phase, the long diagonal out of the compact block to the ringed outlet the form was built to free',
  {'us6':[[24,24],[30,20]],'us9':[[46,40],[52,44]],'us7':[[36,48],[42,44]],'us11':[[80,24],[88,28]],'them4':[[64,16],[59,19]],'them5':[[66,36],[61,33]],'them8':[[52,26],[47,29]]},
  {'ball':[[30,20],[88,28]]},[[30,20],[88,28],'pass'],[88,28,4.2],[[18,14,34,32]],[]),
 ('p-69',1,'won 3:0 and analysis cancelled because all was good: wins mask principle-breaks, the long switch to the ringed man shows the broken rest-defence the score hid',
  {'us6':[[18,14],[24,18]],'us9':[[56,48],[62,44]],'us7':[[40,28],[46,24]],'us11':[[78,50],[86,54]],'them4':[[72,20],[67,23]],'them5':[[74,36],[69,33]],'them8':[[50,40],[45,43]]},
  {'ball':[[24,18],[86,54]]},[[24,18],[86,54],'pass'],[86,54,4.2],[],[]),
 ('p-78',2,'third match, fresh because the right things were cut: the long diagonal to the ringed sprinter at full speed, freshness spent on the one action that matters',
  {'us6':[[12,28],[18,24]],'us9':[[54,14],[60,18]],'us7':[[36,44],[42,48]],'us11':[[72,40],[84,36]],'them4':[[66,24],[61,27]],'them5':[[68,50],[63,47]],'them8':[[46,32],[41,35]]},
  {'ball':[[18,24],[84,36]]},[[18,24],[84,36],'pass'],[84,36,4.2],[],[]),
 ('l4-148',3,'organised chaos fills the box: the four highest central players leave their base to flood the box, the long diagonal to the ringed far-post runner while the keeper guards the arc',
  {'w5l4148s3p0':[[18,16],[24,20]],'w5l4148s3p1':[[16,44],[22,40]],'w5l4148s3p2':[[34,30],[40,26]],'w5l4148s3p3':[[46,16],[52,20]],'w5l4148s3p4':[[44,46],[50,42]],'w5l4148s3p5':[[72,18],[84,24]],'w5l4148s3p6':[[62,34],[57,31]],'w5l4148s3p7':[[68,48],[63,45]],'w5l4148s3p8':[[92,36],[88,32]]},
  {'w5l4148s3b0':[[24,20],[84,24]]},[[24,20],[84,24],'pass'],[84,24,4.2],[[14,12,40,36]],[]),
 ('l4-138',2,'win, cross, overload: the reds win it in one zone and transition the long diagonal into the other half, ringed receiver creating the five-against-two overload beyond the cones',
  {'w4l4138s2p0':[[16,46],[22,42]],'w4l4138s2p1':[[30,18],[36,22]],'w4l4138s2p2':[[42,38],[48,34]],'w4l4138s2p3':[[54,16],[60,20]],'w4l4138s2p4':[[74,42],[84,46]],'w4l4138s2p5':[[64,30],[59,33]],'w4l4138s2p6':[[70,14],[65,17]],'w4l4138s2p7':[[88,24],[84,20]]},
  {'w4l4138s2b0':[[22,42],[84,46]]},[[22,42],[84,46],'pass'],[84,46,4.2],[[12,12,80,36]],[[50,12],[50,48]]),
 ('l4-50',0,'release the prisoner by passing: ten passes earn the release, the long diagonal to the ringed partner waiting in the far corner gate while the centre partner keeps the count alive',
  {'w4l450s0p0':[[24,44],[30,40]],'w4l450s0p1':[[48,24],[43,27]],'w4l450s0p2':[[78,14],[86,12]],'w4l450s0p3':[[62,44],[57,41]]},
  {'w4l450s0b0':[[30,40],[52,30],[86,12]]},[[30,40],[86,12],'pass'],[86,12,4.2],[[16,10,76,40]],[[12,10],[12,50],[90,10],[90,50]]),
 ('l4-169',2,'chase the keeper, the lane appears: the forward curves his press at the keeper on the long sprint, forcing the ball into the ringed lane where the midfielder waits to intercept',
  {'anl4169s2p0':[[22,50],[78,18]],'anl4169s2p1':[[36,22],[42,18]],'anl4169s2p2':[[58,40],[63,37]],'anl4169s2p3':[[66,26],[61,29]],'anl4169s2p4':[[86,42],[82,38]],'anl4169s2p5':[[48,48],[54,44]],'anl4169s2p6':[[30,34],[36,30]]},
  {'anl4169s2b0':[[82,38],[78,18]]},[[22,50],[78,18],'press'],[78,18,4.2],[[14,12,40,40]],[[90,14],[90,30],[90,46]]),
 ('l4-52',1,'quick attack in opposite directions: four against two at speed, the long diagonal to the ringed far attacker while the neutral keeper and two defenders are stretched between both goals',
  {'g1them47t':[[92,30],[88,34]],'m2them47u':[[64,20],[59,23]],'m3them47v':[[66,42],[61,39]],'m4us47w':[[18,18],[24,22]],'m5us47x':[[38,44],[44,40]],'m6us47y':[[52,24],[58,20]],'m7us47z':[[76,44],[84,48]]},
  {'b480':[[24,22],[84,48]]},[[24,22],[84,48],'pass'],[84,48,4.2],[],[[8,24],[8,36]]),
]
ARCS={('l4-148',3):[[82,32,8,'left']]}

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
    frag = {"lane": "visuals-quality5",
            "rule": "16 weakest remaining q=6 scenes after quality4 (longest arrow 16.5-16.8) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. arcs and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality5-recompose",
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
    note = (" Quality5 recompose (2026-12-30): 16 weakest remaining "
            "q=6 scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality5 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality5-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
