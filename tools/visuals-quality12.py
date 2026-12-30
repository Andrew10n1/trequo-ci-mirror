#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 12 (2026-12-30).

Base main 6da18d21cfa314e5489261227f617f21e9b1622e (tree
5ccef0c3e6d98601ca11009e1a4d3826693f6528, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3294 entries not truncated, no
visuals-quality12 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified).
Shared JSONs at base still carry the pre-quality4-11 scenes
(generators landed through train47, shared assets not yet
regenerated), so the candidate pool is measured after
applying the quality4+5+6+7+8+9+10+11 generators on scratch
copies: strict-Tifo 1777/1777 = 100% of the strict
entity-presence definition, arrowless 0, quality-weak
q>=7 0/1777, q>=6 0/1777 candidate, q>=5 73/1777. The
q>=7 and q>=6 tiers are exhausted candidate, so this batch
continues the q=5 craft tier: the 16 weakest q=5 scenes
(longest arrow 16.97-17.09, sub-rank longest-arrow
ascending). Remaining q>=5 pool after: 57/1777 candidate.
Scenes are disjoint from quality4-11, so apply order versus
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

Expected after quality4-11: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 73/1777 -> 57/1777, batch
q sum 80 -> 0. Quality rubric is an internal authoring
measure, not 20/20 quality and not an owner score; counts
are candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality12.py fragment [--root .] [--out f.json]
  visuals-quality12.py apply    [--root .]  # integrator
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
 ('f-43', 0, 'watch with the question ready: the analyst gaze travels the long diagonal from laptop corner to the ringed moment, pen question formed before judging', {'us4': [[27, 14], [33, 18]], 'us6': [[41, 44], [35, 40]], 'us8': [[53, 16], [59, 12]], 'us10': [[16, 16], [84, 44]], 'us9': [[65, 42], [59, 46]], 'them6': [[33, 28], [27, 24]], 'them4': [[59, 28], [65, 32]], 'them5': [[25, 46], [31, 42]]}, {'ball': [[46, 30], [54, 26]]}, [[16, 16], [84, 44], 'pass'], [84, 44, 4.2], [], []),
 ('f-43', 3, 'judge by criteria after the video ends: the long diagonal carries the eye from final frame to the ringed criterion, verdict earned not felt', {'us4': [[56, 46], [50, 42]], 'us6': [[44, 18], [50, 14]], 'us8': [[18, 44], [82, 14]], 'us10': [[32, 44], [26, 48]], 'us9': [[64, 30], [58, 26]], 'them6': [[38, 30], [44, 34]], 'them4': [[72, 48], [78, 44]], 'them5': [[24, 28], [18, 32]]}, {'ball': [[46, 30], [54, 26]]}, [[18, 44], [82, 14], 'pass'], [82, 14, 4.2], [], []),
 ('f-46', 2, 'stop and check the shape: the press arrow drives to the ringed hole behind the ball inside the marked zone, diagnosis before the next repetition', {'us6': [[59, 44], [65, 40]], 'us8': [[71, 18], [65, 22]], 'us9': [[20, 16], [80, 44]], 'us5': [[39, 32], [33, 28]], 'them10': [[65, 32], [71, 36]], 'them7': [[31, 14], [37, 10]]}, {'ball': [[46, 30], [54, 26]]}, [[20, 16], [80, 44], 'press'], [80, 44, 4.2], [[56, 34, 36, 20]], []),
 ('l4-153', 0, 'one currency for every action: the long horizontal pass prices the whole pitch in one line to the ringed far action, scoring chance the only coin', {'us4': [[67, 43], [61, 47]], 'us6': [[35, 29], [29, 25]], 'us8': [[61, 29], [67, 33]], 'us10': [[14, 30], [86, 30]], 'us9': [[27, 47], [33, 43]], 'them6': [[75, 27], [69, 31]], 'them4': [[48, 11], [54, 15]], 'them5': [[58, 49], [52, 45]]}, {'ball': [[14, 30], [86, 30]]}, [[14, 30], [86, 30], 'pass'], [86, 30, 4.2], [], []),
 ('l4-153', 2, 'observe first, judge second: the long diagonal separates seeing from verdict, ringed far player judged only on what was actually seen', {'us4': [[66, 31], [60, 27]], 'us6': [[16, 44], [78, 12]], 'us8': [[40, 31], [46, 35]], 'us10': [[74, 49], [80, 45]], 'us9': [[26, 29], [20, 33]], 'them6': [[53, 13], [59, 17]], 'them4': [[43, 51], [37, 47]], 'them5': [[77, 29], [83, 33]]}, {'ball': [[46, 30], [54, 26]]}, [[16, 44], [78, 12], 'pass'], [78, 12, 4.2], [], []),
 ('l4-166', 0, 'words praise unfairly: the commentary arrow lands on the ringed praised figure far from the quiet work, praise exposed as noise', {'us4': [[60, 28], [66, 32]], 'us6': [[26, 10], [32, 6]], 'us8': [[74, 30], [68, 34]], 'us10': [[47, 46], [53, 50]], 'us9': [[57, 8], [51, 4]], 'them6': [[23, 30], [29, 34]], 'them4': [[28, 42], [34, 46]], 'them5': [[18, 14], [84, 42]]}, {'ball': [[46, 30], [54, 26]]}, [[18, 14], [84, 42], 'pass'], [84, 42, 4.2], [], []),
 ('l4-166', 1, 'appearance hides quality: the quality run breaks the long diagonal past first impressions to the ringed player who actually delivers', {'us4': [[29, 48], [35, 44]], 'us6': [[77, 28], [71, 32]], 'us8': [[50, 12], [56, 16]], 'us10': [[60, 50], [54, 46]], 'us9': [[22, 46], [86, 18]], 'them6': [[26, 28], [32, 32]], 'them4': [[31, 16], [37, 20]], 'them5': [[45, 46], [39, 42]]}, {'ball': [[22, 46], [86, 18]]}, [[22, 46], [86, 18], 'run'], [86, 18, 4.2], [], []),
 ('l4-60', 2, 'coordinator watches the coaches: the long sight-line crosses the whole session to the ringed coach, teaching quality linked to planning', {'us4': [[16, 30], [84, 14]], 'us6': [[21, 30], [15, 34]], 'us8': [[48, 14], [54, 18]], 'us10': [[38, 52], [32, 48]], 'us9': [[72, 30], [78, 34]], 'them6': [[67, 18], [73, 22]], 'them4': [[53, 48], [47, 44]], 'them5': [[41, 20], [47, 16]]}, {'ball': [[46, 30], [54, 26]]}, [[16, 30], [84, 14], 'pass'], [84, 14, 4.2], [], []),
 ('p-06', 1, 'profile before highlights: the scout report travels the long diagonal to the ringed profile fit, highlight reel left behind in the centre', {'us4': [[49, 47], [55, 51]], 'us6': [[59, 9], [53, 5]], 'us8': [[18, 42], [80, 16]], 'us10': [[25, 31], [31, 35]], 'us9': [[30, 43], [36, 47]], 'them6': [[44, 13], [38, 9]], 'them4': [[56, 41], [62, 37]], 'them5': [[68, 15], [62, 19]]}, {'ball': [[46, 30], [54, 26]]}, [[18, 42], [80, 16], 'pass'], [80, 16, 4.2], [], []),
 ('p-100', 0, 'charts nobody can use: the analyst arrow crosses twenty diagrams to the ringed board question, money answer missing at the far end', {'us4': [[62, 51], [56, 47]], 'us6': [[28, 29], [34, 33]], 'us8': [[33, 17], [39, 21]], 'us10': [[14, 16], [82, 44]], 'us9': [[47, 47], [41, 43]], 'them6': [[59, 19], [65, 15]], 'them4': [[71, 45], [65, 49]], 'them5': [[39, 31], [33, 27]]}, {'ball': [[46, 30], [54, 26]]}, [[14, 16], [82, 44], 'pass'], [82, 44, 4.2], [], []),
 ('p-19', 0, 'the signing nobody chose: the new player arrives on the long diagonal to the ringed spot, three deciders nowhere near the decision', {'us4': [[74, 26], [80, 30]], 'us6': [[69, 14], [75, 18]], 'us8': [[55, 44], [49, 40]], 'us10': [[43, 16], [49, 12]], 'us9': [[20, 18], [86, 40]], 'them6': [[31, 42], [25, 46]], 'them4': [[63, 28], [57, 24]], 'them5': [[37, 28], [43, 32]]}, {'ball': [[20, 18], [86, 40]]}, [[20, 18], [86, 40], 'run'], [86, 40, 4.2], [], []),
 ('p-22', 0, 'live, not video: the scout run goes the long diagonal to the ringed live sighting, screen judgement left behind', {'us4': [[32, 44], [38, 48]], 'us6': [[46, 14], [40, 10]], 'us8': [[58, 42], [64, 38]], 'us10': [[70, 16], [64, 20]], 'us9': [[16, 38], [84, 20]], 'them6': [[38, 30], [32, 26]], 'them4': [[64, 30], [70, 34]], 'them5': [[30, 12], [36, 8]]}, {'ball': [[16, 38], [84, 20]]}, [[16, 38], [84, 20], 'run'], [84, 20, 4.2], [], []),
 ('p-72', 1, 'numbers against gut feeling: the data press drives the long diagonal onto the ringed gut call, argument settled by evidence', {'us4': [[42, 48], [36, 44]], 'us6': [[18, 20], [78, 46]], 'us8': [[54, 20], [60, 16]], 'us10': [[66, 46], [60, 50]], 'us9': [[34, 32], [28, 28]], 'them6': [[60, 32], [66, 36]], 'them4': [[26, 50], [32, 46]], 'them5': [[74, 30], [68, 34]]}, {'ball': [[46, 30], [54, 26]]}, [[18, 20], [78, 46], 'press'], [78, 46, 4.2], [], []),
 ('l4-57', 3, 'varied weekly menu without skipping stages: the long diagonal steps through the whole session menu to the ringed progression point', {'m1us4bp': [[16, 16], [82, 40]], 'm2us4bq': [[45, 17], [51, 13]], 'm3us4br': [[33, 43], [27, 47]], 'm4them4bs': [[65, 29], [59, 25]], 'm5them4bt': [[39, 29], [45, 33]], 'm6them4bu': [[73, 47], [79, 43]]}, {'b4bv': [[16, 16], [82, 40]]}, [[16, 16], [82, 40], 'pass'], [82, 40, 4.2], [], []),
 ('l7-20', 1, 'centre-back slides across to make three against three: the long diagonal crosses both marked halves to the ringed far duel, numbers levelled', {'w5l720s1p0': [[65, 17], [59, 21]], 'w5l720s1p1': [[33, 31], [27, 27]], 'w5l720s1p2': [[59, 31], [65, 35]], 'w5l720s1p3': [[25, 13], [31, 9]], 'w5l720s1p4': [[73, 33], [67, 37]], 'w5l720s1p5': [[30, 14], [70, 46]]}, {'w5l720s1b0': [[46, 30], [54, 26]]}, [[30, 14], [70, 46], 'run'], [70, 46, 4.2], [[14, 8, 72, 20], [14, 32, 72, 20]], []),
 ('l4-167', 2, 'off-ball run creates separation: the runner leaves the ball behind and breaks the long diagonal into the marked separation zone, ringed free man', {'us11': [[18, 44], [84, 18]], 'us10': [[36, 28], [30, 24]], 'us9': [[62, 28], [68, 32]], 'us8': [[28, 46], [34, 42]], 'them2': [[76, 26], [70, 30]], 'them5': [[49, 10], [55, 14]], 'them6': [[59, 48], [53, 44]]}, {'ball': [[46, 30], [54, 26]]}, [[18, 44], [84, 18], 'run'], [84, 18, 4.2], [[56, 8, 36, 24]], []),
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
    frag = {"lane": "visuals-quality12",
            "rule": "16 weakest q=5 scenes after quality4+5+6+7+8+9+10+11 (longest arrow 16.97-17.09, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality12-recompose",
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
    note = (" Quality12 recompose (2026-12-30): 16 weakest q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality12 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality12-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
