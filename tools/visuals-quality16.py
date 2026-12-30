#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 16, final q>=5 batch (2026-12-30).

Base main fd9fdd1dba9461fe2201d7facf14a7cd5d206eaf (tree
83472a8727b9aa86cafd46d9f5b5c50c7228ea19, verified live via
GitHub Trequo connector API-only, no tarball: recursive tree
3314 entries not truncated, no visuals-quality16 path at base;
content/scene-pitch.json 7924775 B blob b37d6931 +
curriculum.json 19834437 B blob ba403422 fetched as git
blobs, blob SHA verified; quality4-15 generator blobs fetched
and SHA-verified likewise).
Shared JSONs at base still carry the pre-quality4-15 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality15 generators on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777
candidate, q>=5 9/1777. This final batch takes the whole
remaining q>=5 pool: all 9 q=5 scenes (a-08[2], l4-131[2],
l4-144[0], l4-129[3], l4-130[3], l6-46[2], l6-39[0],
l6-45[3], l4-18[1]; note l4-144 has 2 balls + 1 arc and
l4-18 has 0 balls, both preserved). Scenes are disjoint
from quality4-15, so apply order versus them does not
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

Expected after quality4-15: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 9/1777 -> 0/1777, batch
q sum 45 -> 30 (residual q is format size only: entity/
player/zone counts preserved, e.g. 16-player and 4-zone
formats cannot reach q=0 without falsifying the format).
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality16.py fragment [--root .] [--out f.json]
  visuals-quality16.py apply    [--root .]  # integrator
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
HAND= [('a-08', 2, 'second ball after the corner: the long delivery drops beyond the crowded box to the ringed owner who has claimed the clearance before it lands', {'us7': [[94, 8], [89, 11]], 'us9': [[70, 46], [62, 38]], 'us4': [[78, 18], [72, 20]], 'them5': [[84, 34], [79, 30]], 'them8': [[66, 14], [72, 17]], 'them1': [[90, 30], [86, 35]]}, {'ball': [[94, 8], [62, 38]]}, [[94, 8], [62, 38], 'pass'], [62, 38, 4.2], [], []), ('l4-131', 2, 'corner end-zone game: the switch travels from the left-bottom corner zone to the ringed receiver alone in the far corner zone, play flipped in one pass', {'w4l4131s2p0': [[30, 14], [36, 16]], 'w4l4131s2p1': [[30, 46], [35, 42]], 'w4l4131s2p2': [[46, 20], [41, 24]], 'w4l4131s2p3': [[46, 40], [52, 38]], 'w4l4131s2p4': [[62, 14], [56, 17]], 'w4l4131s2p5': [[62, 46], [67, 41]], 'w4l4131s2p6': [[54, 30], [48, 27]], 'w4l4131s2p7': [[70, 30], [75, 34]], 'w4l4131s2p8': [[17, 44], [23, 41]], 'w4l4131s2p9': [[75, 24], [83, 16]]}, {'w4l4131s2b0': [[17, 44], [83, 16]]}, [[17, 44], [83, 16], 'pass'], [83, 16, 4.2], [[8, 8, 18, 16], [74, 8, 18, 16], [8, 36, 18, 16], [74, 36, 18, 16]], []), ('l4-144', 0, 'nine against seven toward one goal: the run threads the middle cone gate on the long diagonal to the ringed finisher, second ball still waiting behind play', {'w8l4144s0p0': [[18, 12], [24, 14]], 'w8l4144s0p1': [[18, 48], [23, 44]], 'w8l4144s0p2': [[30, 20], [25, 24]], 'w8l4144s0p3': [[30, 40], [24, 38]], 'w8l4144s0p4': [[38, 30], [43, 35]], 'w8l4144s0p5': [[56, 14], [51, 17]], 'w8l4144s0p6': [[56, 46], [51, 42]], 'w8l4144s0p7': [[24, 30], [86, 18]], 'w8l4144s0p8': [[44, 12], [47, 18]], 'w8l4144s0p9': [[66, 20], [60, 22]], 'w8l4144s0p10': [[66, 40], [61, 36]], 'w8l4144s0p11': [[76, 12], [81, 16]], 'w8l4144s0p12': [[76, 30], [82, 27]], 'w8l4144s0p13': [[76, 48], [81, 43]], 'w8l4144s0p14': [[86, 38], [80, 35]], 'w8l4144s0p15': [[60, 30], [65, 24]]}, {'w8l4144s0b0': [[24, 30], [86, 18]], 'w8l4144s0b1': [[18, 48], [23, 44]]}, [[24, 30], [86, 18], 'run'], [86, 18, 4.2], [], [[48, 12], [48, 17], [48, 27], [48, 32], [48, 43], [48, 48]]), ('l4-129', 3, 'three-zone build-up: the defensive midfielder drops on the long diagonal into the middle third, ringed where the midfield flips from three against four to four against three', {'w10l4129s3p0': [[14, 30], [20, 27]], 'w10l4129s3p1': [[26, 16], [31, 20]], 'w10l4129s3p2': [[26, 44], [32, 42]], 'w10l4129s3p3': [[38, 24], [33, 28]], 'w10l4129s3p4': [[84, 12], [50, 42]], 'w10l4129s3p5': [[66, 14], [60, 17]], 'w10l4129s3p6': [[66, 46], [71, 42]], 'w10l4129s3p7': [[84, 34], [78, 31]], 'w10l4129s3p8': [[74, 24], [79, 28]], 'w10l4129s3p9': [[88, 46], [83, 42]], 'w10l4129s3p10': [[52, 46], [58, 43]]}, {'w10l4129s3b0': [[26, 16], [32, 20]]}, [[84, 12], [50, 42], 'run'], [50, 42, 4.2], [[6, 13, 27, 34], [36, 13, 27, 34], [66, 13, 27, 34]], []), ('l4-130', 3, 'keeper plus two against one: the long pass out of the back third finds the ringed spare man in midfield, the 2-3-3 spare player the press cannot cover', {'w10l4130s3p0': [[14, 42], [20, 40]], 'w10l4130s3p1': [[28, 14], [34, 17]], 'w10l4130s3p2': [[28, 48], [33, 43]], 'w10l4130s3p3': [[40, 30], [34, 33]], 'w10l4130s3p4': [[70, 44], [78, 16]], 'w10l4130s3p5': [[62, 12], [57, 16]], 'w10l4130s3p6': [[84, 48], [78, 45]], 'w10l4130s3p7': [[86, 26], [81, 30]], 'w10l4130s3p8': [[72, 18], [74, 25]], 'w10l4130s3p9': [[88, 40], [82, 36]], 'w10l4130s3p10': [[52, 46], [57, 42]]}, {'w10l4130s3b0': [[14, 42], [78, 16]]}, [[14, 42], [78, 16], 'pass'], [78, 16, 4.2], [[5, 13, 28, 34], [36, 13, 27, 34], [66, 13, 28, 34]], []), ('l6-46', 2, 'centre player inside the small field: the long pass from the wide left finds the ringed centre player alone inside the inner field, the pivot every attack turns on', {'w10l646s2p0': [[14, 46], [20, 44]], 'w10l646s2p1': [[30, 18], [36, 20]], 'w10l646s2p2': [[84, 16], [78, 19]], 'w10l646s2p3': [[82, 44], [77, 40]], 'w10l646s2p4': [[24, 32], [30, 29]], 'w10l646s2p5': [[58, 38], [50, 30]], 'w10l646s2p6': [[36, 44], [41, 40]], 'w10l646s2p7': [[68, 16], [62, 20]], 'w10l646s2p8': [[76, 32], [71, 27]], 'w10l646s2p9': [[56, 46], [62, 43]], 'w10l646s2p10': [[40, 14], [45, 18]], 'w10l646s2p11': [[62, 24], [56, 27]]}, {'w10l646s2b0': [[14, 46], [50, 30]]}, [[14, 46], [50, 30], 'pass'], [50, 30, 4.2], [[12, 14, 76, 32], [39, 20, 22, 20]], []), ('l6-39', 0, 'warm-up in three zones: the diagonal pass crosses all three thirds from the first group to the ringed receiver in the far group, groups linked in one action', {'w7l639s0p0': [[14, 44], [20, 42]], 'w7l639s0p1': [[14, 18], [20, 21]], 'w7l639s0p2': [[26, 32], [21, 36]], 'w7l639s0p3': [[26, 46], [23, 40]], 'w7l639s0p4': [[42, 16], [48, 18]], 'w7l639s0p5': [[42, 44], [47, 40]], 'w7l639s0p6': [[56, 30], [50, 33]], 'w7l639s0p7': [[56, 46], [51, 42]], 'w7l639s0p8': [[72, 44], [78, 41]], 'w7l639s0p9': [[72, 18], [77, 22]], 'w7l639s0p10': [[74, 24], [84, 16]], 'w7l639s0p11': [[88, 42], [82, 39]]}, {'w7l639s0b0': [[14, 44], [84, 16]]}, [[14, 44], [84, 16], 'pass'], [84, 16, 4.2], [[6, 13, 27, 34], [36, 13, 27, 34], [67, 13, 27, 34]], []), ('l6-45', 3, 'goal zones and a pass zone, eight against four: the long diagonal through the pass zone reaches the ringed attacker in the far goal zone, patience rewarded', {'fzl645s3p0': [[14, 14], [20, 16]], 'fzl645s3p1': [[14, 44], [20, 41]], 'fzl645s3p2': [[34, 16], [40, 19]], 'fzl645s3p3': [[34, 44], [39, 40]], 'fzl645s3p4': [[64, 16], [58, 19]], 'fzl645s3p5': [[64, 44], [59, 40]], 'fzl645s3p6': [[78, 36], [86, 42]], 'fzl645s3p7': [[86, 44], [80, 41]], 'fzl645s3p8': [[44, 26], [38, 29]], 'fzl645s3p9': [[54, 36], [60, 33]], 'fzl645s3p10': [[44, 40], [49, 36]], 'fzl645s3p11': [[54, 20], [49, 24]]}, {'fzl645s3b0': [[14, 14], [86, 42]]}, [[14, 14], [86, 42], 'pass'], [86, 42, 4.2], [[8, 12, 12, 36], [24, 12, 52, 36], [80, 12, 12, 36]], []), ('l4-18', 1, 'stage formats by age: the long run climbs through every age stage from the youngest format to the ringed oldest stage, one pathway across the pitch', {'w4l418s1p0': [[12, 20], [18, 22]], 'w4l418s1p1': [[12, 38], [17, 34]], 'w4l418s1p2': [[20, 46], [15, 43]], 'w4l418s1p3': [[34, 18], [40, 21]], 'w4l418s1p4': [[34, 38], [39, 34]], 'w4l418s1p5': [[42, 46], [36, 44]], 'w4l418s1p6': [[56, 18], [51, 22]], 'w4l418s1p7': [[56, 38], [62, 35]], 'w4l418s1p8': [[64, 46], [59, 42]], 'w4l418s1p9': [[78, 38], [84, 35]], 'w4l418s1p10': [[88, 30], [82, 33]], 'w4l418s1p11': [[78, 46], [83, 42]], 'w4l418s1p12': [[14, 48], [86, 14]]}, None, [[14, 48], [86, 14], 'run'], [86, 14, 4.2], [[6, 14, 20, 32], [28, 14, 20, 32], [50, 14, 20, 32], [72, 14, 22, 32]], [])]

ARCS= {('l4-144', 0): [[88, 30, 8, 'left']]}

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
    frag = {"lane": "visuals-quality16",
            "rule": "final 9 q=5 scenes after quality4 through quality15 (whole remaining q>=5 pool, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls (l4-144 two balls, l4-18 none) and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality16-recompose",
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
    note = (" Quality16 recompose (2026-12-30): final 9 q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality16 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality16-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
