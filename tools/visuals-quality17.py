#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 17, first q=4 batch (2026-12-30).

Base main 5a8295491f8508c88889b123fad9607782096c52 (tree
825718d30310120f1112203e911a64515d644543, verified live via
GitHub Trequo connector API-only, no tarball: recursive tree
3320 entries not truncated, no visuals-quality17 path at base;
content/scene-pitch.json 7924775 B blob b37d6931 +
curriculum.json 19834437 B blob ba403422 fetched as git
blobs, blob SHA verified; quality4-16 generator blobs fetched
and SHA-verified likewise).
Shared JSONs at base still carry the pre-quality4-16 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality17 generators on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777 candidate, q=4 277/1777 (quality17 created 6
new q=4 scenes, so the pool is 277 not the 271 measured
before it). This batch takes the first 16 q=4 scenes in
scene-pitch file order (b-04[1], b-07[0], p-59[2], p-61[0],
p-64[1], p-65[2], f-19[2], a-01[1], a-04[1], a-09[1],
a-15[0], a-15[2], a-25[1], a-33[2], p-48[0], p-49[2]).
Scenes are disjoint from quality4-16, so apply order versus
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

Expected after quality4-16: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777,
q>=4 277/1777 -> 261/1777, batch q sum 64 -> 1.
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality17.py fragment [--root .] [--out f.json]
  visuals-quality17.py apply    [--root .]  # integrator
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
HAND= [('b-04', 1, 'second ball after the save: the rebound drops on the long diagonal to the ringed player who attacks it first, first ball held, second ball owned', {'us1': [[18, 44], [24, 40]], 'us5': [[46, 32], [51, 34]], 'them9': [[78, 21], [84, 16]]}, {'ball': [[18, 44], [84, 16]]}, [[18, 44], [84, 16], 'pass'], [84, 16, 4.2], [], []), ('b-07', 0, 'corner against you late on: the delivery travels the full diagonal to the ringed first-contact winner, the first ball decided by who attacks it', {'us1': [[16, 14], [22, 18]], 'us4': [[75, 28], [78, 23]], 'us5': [[55, 15], [55, 8]], 'them9': [[16, 30], [11, 26]], 'them10': [[31, 45], [29, 51]], 'them7': [[76, 37], [82, 42]]}, {'ball': [[16, 14], [82, 42]]}, [[16, 14], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('p-59', 2, "opponent ten between the lines: the ringed six shifts on the long diagonal out of no-man's-land to screen the ten, no longer between two chairs", {'anp59s2p0': [[55, 48], [50, 44]], 'anp59s2p1': [[84, 32], [79, 36]], 'anp59s2p2': [[43, 27], [49, 29]], 'anp59s2p3': [[15, 28], [18, 23]], 'anp59s2p4': [[74, 45], [68, 45]], 'anp59s2p5': [[57, 28], [62, 27]], 'anp59s2p6': [[20, 46], [78, 14]]}, {'anp59s2b0': [[20, 46], [78, 14]]}, [[20, 46], [78, 14], 'run'], [78, 14, 4.2], [[66, 8, 24, 20]], []), ('p-61', 0, "the nine's run comes too early: the long diagonal run is timed to arrive ringed onside at the far side, depth held until the pass can go", {'us9': [[69, 32], [68, 39]], 'us8': [[43, 27], [47, 32]], 'them4': [[60, 45], [55, 49]], 'them5': [[27, 29], [32, 27]], 'them1': [[22, 16], [86, 40]]}, {'ball': [[22, 16], [86, 40]]}, [[22, 16], [86, 40], 'run'], [86, 40, 4.2], [], []), ('p-64', 1, 'depth without the ball: the winger makes the long diagonal run in behind and arrives ringed in the space, the run itself stretching the line', {'anp64s1p0': [[45, 31], [43, 25]], 'anp64s1p1': [[28, 45], [28, 39]], 'anp64s1p2': [[59, 30], [54, 33]], 'anp64s1p3': [[17, 15], [12, 15]], 'anp64s1p4': [[45, 46], [41, 50]], 'anp64s1p5': [[14, 40], [80, 12]]}, {'anp64s1b0': [[14, 40], [80, 12]]}, [[14, 40], [80, 12], 'run'], [80, 12, 4.2], [[68, 8, 24, 20]], []), ('p-65', 2, 'centre-back steps out to duel: the long diagonal step is matched by cover sliding behind, ringed where the duel is won without leaving a hole', {'anp65s2p0': [[84, 28], [81, 23]], 'anp65s2p1': [[70, 10], [76, 9]], 'anp65s2p2': [[47, 50], [52, 52]], 'anp65s2p3': [[46, 14], [42, 8]], 'anp65s2p4': [[27, 27], [23, 22]], 'anp65s2p5': [[13, 33], [12, 27]], 'anp65s2p6': [[18, 12], [76, 44]]}, {'anp65s2b0': [[18, 12], [76, 44]]}, [[18, 12], [76, 44], 'run'], [76, 44, 4.2], [[64, 34, 24, 20]], []), ('f-19', 2, 'one sentence carries the session: the single clear behaviour travels the long diagonal to the ringed player, one behaviour against one opponent', {'us9': [[16, 46], [22, 42]], 'us10': [[56, 29], [59, 34]], 'us7': [[28, 16], [32, 20]], 'us8': [[17, 33], [11, 31]], 'us6': [[60, 13], [62, 18]], 'them4': [[28, 45], [22, 44]], 'them5': [[44, 14], [50, 14]], 'them6': [[78, 25], [84, 20]]}, {'ball': [[16, 46], [84, 20]]}, [[16, 46], [84, 20], 'pass'], [84, 20, 4.2], [], []), ('a-01', 1, 'camera framing: the long diagonal reaches the ringed far half the tight frame was missing, the whole pitch back in view', {'us4': [[20, 14], [26, 18]], 'us5': [[13, 27], [11, 32]], 'us3': [[33, 28], [37, 32]], 'us7': [[43, 46], [49, 46]], 'us9': [[58, 49], [65, 47]], 'them2': [[82, 33], [88, 38]]}, {'ball': [[20, 14], [88, 38]]}, [[20, 14], [88, 38], 'pass'], [88, 38, 4.2], [[76, 28, 24, 20]], []), ('a-04', 1, 'pressing on every loss: the long diagonal press arrives ringed at the ball carrier, one trigger everyone recognises instead of a label', {'ana04s1p0': [[85, 30], [82, 25]], 'ana04s1p1': [[43, 50], [50, 50]], 'ana04s1p2': [[75, 10], [71, 15]], 'ana04s1p3': [[60, 16], [66, 13]], 'ana04s1p4': [[61, 50], [66, 52]], 'ana04s1p5': [[33, 32], [28, 34]], 'ana04s1p6': [[14, 18], [82, 46]]}, {'ana04s1b0': [[14, 18], [82, 46]]}, [[14, 18], [82, 46], 'run'], [82, 46, 4.2], [], []), ('a-09', 1, 'the late change: fresh legs make the long diagonal run early enough to matter, ringed where the game was already slipping', {'ana09s1p0': [[85, 32], [82, 37]], 'ana09s1p1': [[19, 14], [14, 11]], 'ana09s1p2': [[70, 13], [65, 10]], 'ana09s1p3': [[88, 50], [92, 45]], 'ana09s1p4': [[47, 14], [49, 19]], 'ana09s1p5': [[42, 33], [47, 31]], 'ana09s1p6': [[18, 42], [86, 14]]}, {'ana09s1b0': [[18, 42], [86, 14]]}, [[18, 42], [86, 14], 'run'], [86, 14, 4.2], [], []), ('a-15', 0, 'sprints without the ball: the long diagonal sprint finishes ringed at full speed, speed trained fresh so Saturday is actually faster', {'ana15s0p0': [[44, 14], [47, 8]], 'ana15s0p1': [[57, 28], [63, 31]], 'ana15s0p2': [[42, 31], [44, 37]], 'ana15s0p3': [[75, 31], [79, 36]], 'ana15s0p4': [[17, 27], [10, 26]], 'ana15s0p5': [[12, 16], [78, 44]]}, {'ana15s0b0': [[12, 16], [78, 44]]}, [[12, 16], [78, 44], 'run'], [78, 44, 4.2], [[66, 34, 24, 20]], []), ('a-15', 2, 'fresh or tired: the long diagonal sprint is placed first and finishes ringed at top speed, quickness never trained at the end', {'ana15s2p0': [[46, 44], [43, 40]], 'ana15s2p1': [[69, 10], [62, 10]], 'ana15s2p2': [[86, 46], [83, 52]], 'ana15s2p3': [[32, 46], [27, 50]], 'ana15s2p4': [[31, 32], [33, 37]], 'ana15s2p5': [[16, 44], [88, 18]]}, {'ana15s2b0': [[16, 44], [88, 18]]}, [[16, 44], [88, 18], 'run'], [88, 18, 4.2], [], []), ('a-25', 1, 'the striker who stopped shooting: the long diagonal pass finds him ringed in the box, first touch set to shoot again', {'us9': [[20, 12], [26, 16]], 'us11': [[14, 48], [21, 48]], 'them4': [[45, 28], [50, 26]], 'them1': [[78, 35], [84, 40]]}, {'ball': [[20, 12], [84, 40]]}, [[20, 12], [84, 40], 'pass'], [84, 40, 4.2], [], []), ('a-33', 2, 'leadership shared: the voice travels the long diagonal to the ringed leader, four voices carrying one message across the pitch', {'ana33s2p0': [[14, 42], [20, 38]], 'ana33s2p1': [[30, 16], [27, 22]], 'ana33s2p2': [[15, 28], [21, 24]], 'ana33s2p3': [[45, 30], [42, 34]], 'ana33s2p4': [[86, 29], [83, 24]], 'ana33s2p5': [[83, 49], [85, 43]], 'ana33s2p6': [[74, 21], [80, 16]]}, {'ana33s2b0': [[14, 42], [80, 16]]}, [[14, 42], [80, 16], 'pass'], [80, 16, 4.2], [], []), ('p-48', 0, 'ball won in midfield: the first pass after the regain travels the long diagonal to the ringed runner, three seconds deciding the game', {'us4': [[18, 16], [24, 20]], 'us5': [[74, 16], [78, 11]], 'us6': [[28, 44], [23, 40]], 'us10': [[47, 16], [43, 11]], 'us7': [[59, 11], [53, 11]], 'us9': [[89, 15], [87, 9]], 'them10': [[71, 31], [67, 25]], 'them4': [[74, 50], [68, 48]], 'them5': [[80, 39], [86, 44]]}, {'ball': [[18, 16], [86, 44]]}, [[18, 16], [86, 44], 'pass'], [86, 44, 4.2], [], []), ('p-49', 2, 'throw-in near goal: the long diagonal throw finds the ringed receiver in the box, the underrated set piece treated like a corner', {'us2': [[16, 46], [22, 42]], 'us10': [[41, 16], [42, 10]], 'us6': [[58, 31], [57, 26]], 'us9': [[56, 46], [53, 41]], 'us4': [[87, 31], [87, 37]], 'them3': [[75, 50], [82, 50]], 'them4': [[17, 33], [21, 30]], 'them1': [[76, 19], [82, 14]]}, {'ball': [[16, 46], [82, 14]]}, [[16, 46], [82, 14], 'pass'], [82, 14, 4.2], [], [])]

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
    frag = {"lane": "visuals-quality17",
            "rule": "first 16 q=4 scenes after quality4 through quality16 (q>=5 pool exhausted candidate, q=4 pool 277/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality17-recompose",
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
    note = (" Quality17 recompose (2026-12-30): first 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality17 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality17-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
