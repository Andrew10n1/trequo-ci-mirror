#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 18, second q=4 batch (2026-12-30).

Base main 778d29121db80496e19a0ca6e227a974b894ece8 (tree
ae9159cef0ba56f99b57034d3ec3fdeb11f28f09, verified live via
GitHub Trequo connector API-only, no tarball: recursive tree
3324 entries not truncated, no visuals-quality18 path at base;
content/scene-pitch.json 7924775 B blob b37d6931 +
curriculum.json 19834437 B blob ba403422 fetched as git
blobs, blob SHA verified; quality4-17 generator blobs fetched
and SHA-verified likewise).
Shared JSONs at base still carry the pre-quality4-17 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality17 generators on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777 candidate, q=4 261/1777. This batch takes the
next 16 q=4 scenes in scene-pitch file order (p-58[1],
p-90[1], p-97[1], p-118[2], p-119[2], f-24[1], f-24[0],
f-37[2], f-40[1], f-43[2], f-44[3], f-45[0], f-45[2],
f-03[0], f-03[2], a-34[1]).
Scenes are disjoint from quality4-17, so apply order versus
them does not matter; q=4 asserted per scene either way.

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

Expected after quality4-17: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777,
q>=4 261/1777 -> 245/1777, batch q sum 64 -> 3.
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality18.py fragment [--root .] [--out f.json]
  visuals-quality18.py apply    [--root .]  # integrator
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
HAND= [('p-58', 1, 'minute 60 and plan A has failed: the pre-agreed plan B switch travels the long diagonal to the ringed winger, decided before kick-off not improvised', {'us1': [[12, 30], [16, 26]], 'us4': [[42, 22], [47, 27]], 'us5': [[44, 40], [49, 36]], 'us6': [[18, 14], [24, 18]], 'us3': [[28, 48], [34, 44]], 'us2': [[30, 12], [36, 16]], 'us7': [[76, 44], [84, 50]], 'them10': [[58, 28], [63, 24]], 'them9': [[66, 42], [71, 38]]}, {'ball': [[18, 14], [84, 50]]}, [[18, 14], [84, 50], 'pass'], [84, 50, 4.2], [[72, 38, 24, 20]], []), ('p-90', 1, 'protecting a lead late on: after the error the ball goes back on the long diagonal to the ringed six who holds and sorts instead of panicking', {'us6': [[27, 39], [20, 44]], 'us4': [[62, 30], [57, 35]], 'us5': [[55, 44], [60, 40]], 'us3': [[38, 18], [33, 23]], 'us2': [[44, 50], [50, 47]], 'us9': [[84, 16], [78, 21]], 'them9': [[70, 42], [75, 38]], 'them10': [[34, 34], [39, 30]]}, {'ball': [[84, 16], [20, 44]]}, [[84, 16], [20, 44], 'pass'], [20, 44, 4.2], [], []), ('p-97', 1, 'the waiting star brakes the model: the long diagonal finds him ringed and stationary while the support runs beyond, the data made visible', {'us9': [[74, 24], [82, 18]], 'us10': [[48, 30], [54, 26]], 'us8': [[58, 44], [64, 40]], 'us6': [[16, 42], [22, 38]], 'them4': [[66, 30], [71, 35]], 'them5': [[38, 16], [43, 20]], 'them6': [[30, 52], [36, 48]]}, {'ball': [[16, 42], [82, 18]]}, [[16, 42], [82, 18], 'pass'], [82, 18, 4.2], [], []), ('p-118', 2, 'the decomposition holds: the ten makes the long diagonal press onto their right centre-back, ringed at arrival, the weak link targeted', {'anp118s2p0': [[22, 44], [78, 20]], 'anp118s2p1': [[40, 30], [46, 34]], 'anp118s2p2': [[84, 16], [88, 21]], 'anp118s2p3': [[62, 42], [67, 38]], 'anp118s2p4': [[54, 14], [59, 18]], 'anp118s2p5': [[34, 16], [39, 12]], 'anp118s2p6': [[68, 50], [73, 46]]}, {'anp118s2b0': [[84, 16], [88, 21]]}, [[22, 44], [78, 20], 'press'], [78, 20, 4.2], [], []), ('p-119', 2, 'beaten but never dominated: the goalkeeper escapes the press with the long diagonal to the ringed full-back, the plan holding under pressure', {'anp119s2p0': [[14, 16], [19, 20]], 'anp119s2p1': [[48, 24], [53, 28]], 'anp119s2p2': [[58, 38], [63, 34]], 'anp119s2p3': [[66, 16], [71, 20]], 'anp119s2p4': [[72, 39], [80, 44]], 'anp119s2p5': [[36, 46], [42, 42]], 'anp119s2p6': [[30, 32], [35, 28]]}, {'anp119s2b0': [[14, 16], [80, 44]]}, [[14, 16], [80, 44], 'pass'], [80, 44, 4.2], [], []), ('f-24', 1, 'the session runs differently than planned: play is redirected on the long diagonal to the ringed neutral, plan meeting reality live', {'us4': [[18, 44], [24, 40]], 'us8': [[42, 30], [48, 34]], 'us9': [[58, 46], [64, 42]], 'neutral6': [[36, 14], [41, 18]], 'neutral10': [[76, 26], [84, 20]], 'them5': [[64, 28], [69, 24]], 'them4': [[50, 50], [55, 46]]}, {'ball': [[18, 44], [84, 20]]}, [[18, 44], [84, 20], 'pass'], [84, 20, 4.2], [], []), ('f-24', 0, 'the session on paper must answer one question: the ball returns on the long diagonal to the ringed defender where the problem is defined', {'us4': [[26, 37], [18, 42]], 'us8': [[52, 28], [47, 33]], 'us9': [[82, 14], [76, 19]], 'neutral6': [[62, 44], [57, 40]], 'neutral10': [[38, 18], [43, 14]], 'them5': [[68, 32], [73, 28]], 'them4': [[30, 52], [36, 48]]}, {'ball': [[82, 14], [18, 42]]}, [[82, 14], [18, 42], 'pass'], [18, 42, 4.2], [], []), ('f-37', 2, 'young brains learn in games: the long diagonal opens the full game space to the ringed winger, play instead of queues and lectures', {'us4': [[16, 18], [22, 22]], 'us8': [[40, 38], [46, 34]], 'us9': [[56, 20], [61, 25]], 'us7': [[76, 41], [84, 46]], 'them5': [[48, 50], [54, 46]], 'them6': [[66, 34], [71, 30]], 'them9': [[32, 52], [37, 48]], 'them1': [[88, 30], [92, 35]]}, {'ball': [[16, 18], [84, 46]]}, [[16, 18], [84, 46], 'pass'], [84, 46, 4.2], [], []), ('f-40', 1, 'our game, not fear, before the derby: the brave long diagonal through pressure finds the ringed winger, identity kept when it is hardest', {'anf40s1p0': [[46, 32], [52, 36]], 'anf40s1p1': [[20, 46], [26, 42]], 'anf40s1p2': [[60, 44], [65, 40]], 'anf40s1p3': [[70, 14], [75, 18]], 'anf40s1p4': [[38, 16], [43, 20]], 'anf40s1p5': [[54, 52], [59, 48]], 'anf40s1p6': [[78, 28], [86, 22]]}, {'anf40s1b0': [[20, 46], [86, 22]]}, [[20, 46], [86, 22], 'pass'], [86, 22, 4.2], [], []), ('f-43', 2, 'studying a foreign session: the long pass across the whole pitch to the ringed striker is the main exercise, protocolled not guessed', {'us4': [[14, 30], [20, 26]], 'us8': [[44, 16], [49, 20]], 'us9': [[78, 36], [86, 30]], 'neutral6': [[52, 44], [57, 40]], 'neutral10': [[66, 18], [71, 22]], 'them5': [[62, 34], [67, 38]], 'them4': [[34, 48], [39, 44]]}, {'ball': [[14, 30], [86, 30]]}, [[14, 30], [86, 30], 'pass'], [86, 30, 4.2], [], []), ('f-44', 3, 'ten events become one interpretation: the long diagonal lands ringed where the pattern repeats, data checking the reading afterwards', {'anf44s3p0': [[12, 44], [17, 40]], 'anf44s3p1': [[18, 14], [24, 18]], 'anf44s3p2': [[42, 28], [47, 33]], 'anf44s3p3': [[74, 37], [82, 42]], 'anf44s3p4': [[36, 50], [41, 46]], 'anf44s3p5': [[66, 20], [71, 24]], 'anf44s3p6': [[58, 48], [63, 44]]}, {'anf44s3b0': [[18, 14], [82, 42]]}, [[18, 14], [82, 42], 'pass'], [82, 42, 4.2], [[70, 32, 24, 20]], []), ('f-45', 0, 'six pushed high and blank behind: the long diagonal in behind finds the ringed runner, the problem the match hands the next session', {'us6': [[52, 26], [57, 30]], 'us5': [[44, 42], [49, 38]], 'us4': [[62, 18], [67, 22]], 'us2': [[70, 50], [75, 46]], 'us3': [[34, 50], [39, 46]], 'them9': [[76, 39], [84, 44]], 'them10': [[24, 16], [30, 20]]}, {'ball': [[24, 16], [84, 44]]}, [[24, 16], [84, 44], 'pass'], [84, 44, 4.2], [[72, 34, 24, 20]], []), ('f-45', 2, 'the design answers one sentence: the six drops back on the long diagonal into the ringed cover zone, six against six plus two', {'neutral1': [[14, 14], [19, 18]], 'neutral2': [[88, 48], [83, 44]], 'us6': [[78, 16], [22, 44]], 'us5': [[38, 20], [43, 24]], 'us4': [[52, 44], [57, 40]], 'us8': [[44, 32], [49, 28]], 'us9': [[68, 50], [73, 46]], 'us11': [[84, 28], [89, 24]], 'them10': [[64, 36], [70, 32]], 'them7': [[30, 52], [35, 48]], 'them3': [[58, 14], [63, 18]]}, {'ball': [[64, 36], [70, 32]]}, [[78, 16], [22, 44], 'run'], [22, 44, 4.2], [[10, 34, 24, 20]], []), ('f-03', 0, 'shown, then paired: the demonstration pass travels the long diagonal to the ringed striker before pairs copy it themselves', {'us8': [[18, 20], [24, 24]], 'us9': [[74, 39], [82, 44]], 'us7': [[42, 46], [47, 42]], 'us10': [[54, 24], [59, 28]], 'them5': [[64, 42], [69, 38]], 'them4': [[36, 34], [41, 30]]}, {'ball': [[18, 20], [82, 44]]}, [[18, 20], [82, 44], 'pass'], [82, 44, 4.2], [], []), ('f-03', 2, 'repetition nobody notices: the same long diagonal returns inside the game to the ringed winger, practice hidden in play', {'us8': [[56, 30], [51, 34]], 'us10': [[84, 42], [78, 38]], 'us9': [[66, 50], [71, 46]], 'us7': [[28, 21], [20, 16]], 'them6': [[42, 44], [47, 40]], 'them4': [[34, 28], [39, 24]], 'them5': [[58, 14], [63, 18]]}, {'ball': [[84, 42], [20, 16]]}, [[84, 42], [20, 16], 'pass'], [20, 16, 4.2], [], []), ('a-34', 1, 'ritual, not superstition: the calm first pass on the long diagonal to the ringed striker is the process goal made visible', {'us9': [[72, 24], [80, 18]], 'us10': [[46, 34], [51, 30]], 'us8': [[58, 48], [63, 44]], 'us6': [[16, 44], [22, 40]], 'them4': [[64, 28], [69, 24]], 'them5': [[34, 16], [39, 20]]}, {'ball': [[16, 44], [80, 18]]}, [[16, 44], [80, 18], 'pass'], [80, 18, 4.2], [], [])]

ARCS= {}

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
    frag = {"lane": "visuals-quality18",
            "rule": "next 16 q=4 scenes after quality4 through quality17 (q>=5 pool exhausted candidate, q=4 pool 261/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality18-recompose",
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
    note = (" Quality18 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality18 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality18-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
