#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 36, third q=3 batch (2026-12-31).

Base main 2e0380edcdb9395a2ce2eefcf44f7fd438364c13 (tree
b2fb83a1e548ad5811ea3189b5b2587efb05bb13, train72, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and android curriculum.json blob ba403422
19834437 B fetched as git blobs, SHA-verified; quality4-34
fragment blobs fetched and SHA-verified likewise; quality35
fragment/tools absent at base 404, rides train73 ready;
tools/visuals-quality36.py, tests/visuals-quality36.test.js
and the quality36 fragment absent at base, 404). Shared
JSONs at base still carry pre-quality4 scenes, so candidate
pool measured after applying quality4-34 fragments plus the
ready quality35 fragment on scratch copies: strict
1777/1777, arrowless 0/1777, q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777, q>=4 11/1777, q=3 244/1777, distribution
q0 847, q1 363, q2 312, q3 244, q4 11 (sum 1777),
reproducing the q35 candidate-after exactly (pristine
q>=6 63/1777, q>=5 200/1777, q>=4 470/1777).

q>=4 zero-target audit (all 11, per-scene proof in lane
REPORT): every remaining q=4 scene already scores 0 on
arrow length (45.3-79.6), multi-arrow, ring distance (0.0),
spacing, edge, zone area and median move; its q=4 is
exactly ents>=18 (+2, minimum preserved entity count
18-22) + players>=10 (+1, 10-13 players) + zones>=3
(+1, 3-5 zones). Dropping below 4 requires deleting a
player, zone, label, ball, ring or the one arrow, which
falsifies the captioned format (e.g. four corner zones,
three-zone 7v7+1, 5v5+two neutral wingers, four inner
squares, 8v4) or breaks strict-Tifo. None honestly
convertible; q>=4 floor is 11/1777, not zero. This batch
therefore continues the q=3 pool: the next sixteen
untouched q=3 scenes in file order (f-05[0], l4-71[0],
l4-168[1], l4-168[2], p-107[0], l4-74[2], l4-62[2],
l8-2[1], p-21[0], l4-69[2], l7-5[0], l4-68[1], p-36[2],
p-108[1], l4-102[2], l4-104[0]), disjoint from
quality4-35, order-independent. All sixteen drop to q=0.
Batch q sum 48 -> 0. Arrowless 0/1777 and strict 1777/1777
already at ceiling candidate; this is quality
recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow that is the caption action, ring on focal
figure at arrow head, quiet supporting figures spread full
pitch, every player moves >=4.0, no two scenes share
player-path geometry. Entities carry no colour; renderer
owns gold #E3C078 on deep violet #201438, exactly the
existing 2 board styles, no Tifo assets/geometry copied.

Expected after quality4-35: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 11/1777 -> 11/1777 (floor-locked, audited
above), q=3 244/1777 -> 228/1777, batch q sum 48 -> 0.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof. Checklist 9/11 = 82% proven-complete items (NOT
app quality), no checklist flip claimed. Deadline
2027-01-10.

Usage:
  visuals-quality36.py fragment [--root .] [--out f.json]
  visuals-quality36.py apply    [--root .]  # integrator
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), idempotent, prints before/after.
Fragments only in patch: zero shared-file edits; integrator
regenerates shared assets+pin once per train.
"""
import argparse, json, math, re, statistics
from pathlib import Path

CURRENT = None
SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, why, paths{entity:[[x,y],[x,y]]},
# balls{ball_id:path}, arrow, ring, zones, cones
HAND = [('f-05', 0, 'Wednesday 18:10, U11 is not U15: the long pass finds the ringed nine in the picture his age actually plays', {'us8': [[40, 42], [48, 41]], 'us10': [[45, 13], [48, 20]], 'us9': [[72, 22], [82, 18]], 'us7': [[32, 23], [38, 17]], 'them6': [[71, 11], [66, 13]], 'them4': [[24, 21], [20, 25]]}, {'ball': [[12, 46], [82, 18]]}, [[12, 46], [82, 18], 'pass'], [82, 18, 4.2], [], []), ('l4-71', 0, 'weak foot becomes the goal: the ringed eleven makes the long run into the zone on the foot he avoided', {'us11': [[72, 36], [82, 40]], 'us8': [[29, 34], [35, 32]], 'us9': [[47, 40], [48, 48]], 'us10': [[85, 10], [84, 17]], 'them2': [[41, 20], [37, 13]], 'them5': [[72, 27], [66, 27]]}, {'ball': [[67, 34], [77, 38]]}, [[14, 14], [82, 40], 'run'], [82, 40, 4.2], [[52, 26, 40, 28]], []), ('l4-168', 1, 'reading the decision: work closer first, then the ringed nine runs the long line and shoots', {'us7': [[44, 24], [37, 23]], 'us9': [[74, 24], [84, 20]], 'us10': [[10, 20], [18, 19]], 'us8': [[43, 52], [39, 46]], 'them2': [[47, 46], [48, 39]], 'them5': [[24, 42], [27, 36]]}, {'ball': [[69, 26], [79, 22]]}, [[16, 48], [84, 20], 'run'], [84, 20, 4.2], [], []), ('l4-168', 2, 'do not block everything: the long pass goes back to the ringed keeper, who finally sees the whole picture', {'us4': [[85, 19], [78, 19]], 'us5': [[71, 34], [66, 29]], 'us1': [[24, 20], [14, 16]], 'us6': [[77, 26], [85, 26]], 'them9': [[51, 17], [53, 9]], 'them10': [[25, 41], [23, 34]]}, {'ball': [[84, 44], [14, 16]]}, [[84, 44], [14, 16], 'pass'], [14, 16, 4.2], [], []), ('p-107', 0, 'Saturday, 0:1 at half-time, coach in the stand: the long pass finds the ringed captain, who speaks first', {'us4': [[72, 38], [82, 42]], 'us8': [[91, 24], [85, 25]], 'us10': [[36, 12], [32, 8]], 'us9': [[25, 24], [21, 17]], 'them6': [[49, 15], [44, 17]], 'them5': [[68, 11], [62, 11]]}, {'ball': [[12, 14], [82, 42]]}, [[12, 14], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('l4-74', 2, 'curiosity becomes understanding: the long pass reaches the ringed ten who looked, then understood', {'us10': [[72, 22], [82, 18]], 'us9': [[21, 22], [16, 17]], 'us11': [[61, 25], [59, 30]], 'us8': [[27, 34], [26, 39]], 'them6': [[45, 24], [41, 32]], 'them4': [[38, 10], [44, 8]]}, {'ball': [[14, 44], [82, 18]]}, [[14, 44], [82, 18], 'pass'], [82, 18, 4.2], [], []), ('l4-62', 2, 'reachable, not gifted: the ringed nine earns the long run to the challenge nobody handed him', {'us9': [[74, 38], [84, 42]], 'us11': [[86, 16], [86, 23]], 'us10': [[34, 15], [34, 23]], 'us8': [[91, 40], [89, 33]], 'them4': [[21, 23], [16, 26]], 'them5': [[20, 44], [16, 40]]}, {'ball': [[69, 36], [79, 40]]}, [[14, 12], [84, 42], 'run'], [84, 42, 4.2], [], []), ('l8-2', 1, 'match script, controllable goal: the ringed eleven presses the long line to the touch he controls', {'us11': [[74, 22], [84, 18]], 'us9': [[69, 36], [73, 29]], 'us10': [[20, 31], [19, 36]], 'us6': [[17, 43], [24, 44]], 'them2': [[79, 41], [80, 49]], 'them4': [[90, 30], [88, 37]]}, {'ball': [[69, 24], [79, 20]]}, [[16, 46], [84, 18], 'press'], [84, 18, 4.2], [], []), ('p-21', 0, 'the team plays well, nobody knows why: the long pass finds the ringed six who can name the why', {'us6': [[72, 40], [82, 44]], 'us8': [[70, 17], [70, 25]], 'us10': [[46, 13], [39, 18]], 'us9': [[21, 22], [20, 14]], 'them8': [[60, 15], [63, 20]], 'them4': [[52, 40], [45, 45]]}, {'ball': [[12, 16], [82, 44]]}, [[12, 16], [82, 44], 'pass'], [82, 44, 4.2], [], []), ('l4-69', 2, 'alone, then helped: the ringed eleven runs the long line from what he does alone into the helped zone', {'us11': [[72, 24], [82, 20]], 'us8': [[63, 40], [55, 40]], 'us10': [[46, 40], [38, 40]], 'us9': [[17, 17], [22, 16]], 'them2': [[78, 31], [72, 34]], 'them5': [[76, 12], [83, 9]]}, {'ball': [[67, 26], [77, 22]]}, [[14, 46], [82, 20], 'run'], [82, 20, 4.2], [[52, 6, 40, 28]], []), ('l7-5', 0, 'the week is three voices in conversation: the long pass finds the ringed ten where the voices meet', {'us6': [[34, 27], [33, 21]], 'us8': [[57, 19], [60, 11]], 'us10': [[72, 20], [82, 16]], 'us9': [[34, 14], [39, 17]], 'them8': [[20, 27], [16, 24]], 'them4': [[85, 21], [90, 19]]}, {'ball': [[12, 44], [82, 16]]}, [[12, 44], [82, 16], 'pass'], [82, 16, 4.2], [], []), ('l4-68', 1, 'first months decide: fun first, and the ringed nine makes the long run that makes him stay', {'us9': [[74, 36], [84, 40]], 'us7': [[26, 38], [32, 34]], 'us11': [[83, 28], [79, 22]], 'us8': [[65, 34], [73, 36]], 'them4': [[82, 19], [85, 11]], 'them5': [[15, 10], [14, 16]]}, {'ball': [[69, 34], [79, 38]]}, [[16, 14], [84, 40], 'run'], [84, 40, 4.2], [], []), ('p-36', 2, 'the individual plan nobody has: the long pass brings the ringed nine his own recovery plan', {'us9': [[72, 24], [82, 20]], 'us10': [[33, 41], [40, 40]], 'us11': [[44, 30], [39, 30]], 'us8': [[27, 31], [23, 28]], 'them4': [[72, 36], [79, 38]], 'them5': [[62, 32], [53, 31]]}, {'ball': [[12, 46], [82, 20]]}, [[12, 46], [82, 20], 'pass'], [82, 20, 4.2], [], []), ('p-108', 1, 'training runs, culture does not: the long pass finds the ringed eight who helps the next man up', {'us4': [[19, 12], [19, 20]], 'us5': [[64, 18], [67, 24]], 'us6': [[35, 27], [27, 26]], 'us8': [[72, 38], [82, 42]], 'us10': [[79, 27], [82, 32]], 'them9': [[30, 51], [24, 48]], 'them10': [[84, 15], [83, 8]]}, {'ball': [[14, 14], [82, 42]]}, [[14, 14], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('l4-102', 2, 'endurance, strength, speed, agility: the ringed eight runs the long line fitness is built for', {'us6': [[32, 13], [26, 8]], 'us8': [[74, 22], [84, 18]], 'us10': [[49, 50], [46, 45]], 'us9': [[20, 31], [26, 31]], 'us7': [[75, 43], [74, 51]], 'them4': [[10, 20], [8, 27]], 'them5': [[49, 21], [50, 12]], 'them1': [[17, 39], [12, 39]]}, {'ball': [[69, 24], [79, 20]]}, [[14, 48], [84, 18], 'run'], [84, 18, 4.2], [], []), ('l4-104', 0, 'ball feel comes only through practice: the long pass finds the ringed ten for one more repetition', {'us4': [[42, 40], [44, 47]], 'us5': [[21, 26], [27, 21]], 'us6': [[26, 36], [34, 37]], 'us8': [[14, 28], [21, 28]], 'us10': [[72, 36], [82, 40]], 'them9': [[48, 23], [44, 19]], 'them10': [[67, 21], [71, 15]]}, {'ball': [[12, 16], [82, 40]]}, [[12, 16], [82, 40], 'pass'], [82, 40, 4.2], [], [])]

FLOOR = set()

ARCS = {}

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
    frag = {"lane": "visuals-quality36",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality35 (q>=4 pool 11/1777 audited floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 244/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        assert quality_weak(old) == 3, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        if (lid, i) in FLOOR:
            assert quality_weak(new) == quality_weak(old) == 3, \
                (lid, i, quality_weak(old), quality_weak(new))
            old_arrow = max(math.dist(x["from"], x["to"])
                            for x in old if x["type"] == "arrow")
            assert math.dist(arrow[0], arrow[1]) > old_arrow, \
                (lid, i, old_arrow, arrow)
        else:
            assert quality_weak(new) < quality_weak(old), \
                (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality36-recompose",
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
    note = (" Quality36 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality36 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality36-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
