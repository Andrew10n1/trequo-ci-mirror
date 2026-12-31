#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 35, second q=3 batch (2026-12-31).

Base main da6e93d650dc18c050976c880ff5b96b7dc7c67c (tree
dded3e400e31aafb7fc5efdfa1a2578893fed101, train71, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and android curriculum.json blob ba403422
19834437 B fetched as git blobs, SHA-verified; quality4-34
fragment blobs fetched and SHA-verified likewise; tools/
visuals-quality35.py, tests/visuals-quality35.test.js and
the quality35 fragment absent at base, 404, quality35
present). Shared JSONs at base still carry pre-quality4
scenes, so candidate pool measured after applying
quality4-34 fragments on scratch copies: strict 1777/1777,
arrowless 0/1777, q>=7 0/1777, q>=6 0/1777, q>=5 0/1777,
q>=4 11/1777, q=3 260/1777, distribution q0 831, q1 363,
q2 312, q3 260, q4 11 (sum 1777), reproducing the q34
candidate-after exactly (pristine q>=6 63/1777, q>=5
200/1777, q>=4 470/1777). All eleven remaining q>=4
scenes are format-floor locked under count preservation,
so no further q>=4 drop is possible without falsifying
formats; this batch continues the q=3 pool. Targets: the
next sixteen untouched q=3 scenes in file order (p-48[1],
p-49[0], p-70[1], p-94[0], p-94[1], p-117[0], p-117[2],
f-21[1], f-23[2], f-28[2], f-40[2], f-43[1], f-03[1],
a-34[2], l5-1[0], l5-1[2]), disjoint from quality4-34,
order-independent. All sixteen drop to q=0. Batch q sum
48 -> 0. Arrowless 0/1777 and strict 1777/1777 already at
ceiling candidate; this is quality recomposition, not
bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene (two
competing arrows in f-40[2] become the one caption arrow,
as the rubric requires). Each scene recomposed wholesale
with its own concept geometry: ONE huge arrow that is the
caption action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry. Entities
carry no colour; renderer owns gold #E3C078 on deep violet
#201438, exactly the existing 2 board styles, no Tifo
assets/geometry copied.

Expected after quality4-34: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 11/1777 -> 11/1777 (floor-locked, unchanged),
q=3 260/1777 -> 244/1777, batch q sum 48 -> 0.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof. Checklist 9/11 = 82% proven-complete items (NOT
app quality), no checklist flip claimed. Deadline
2027-01-10.

Usage:
  visuals-quality35.py fragment [--root .] [--out f.json]
  visuals-quality35.py apply    [--root .]  # integrator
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
HAND = [('p-48', 1, 'ball lost, team watches: the counter runs the full pitch to the ringed nine while the rest stand and watch it happen', {'them9': [[72, 22], [82, 18]], 'us4': [[53, 30], [60, 31]], 'us5': [[50, 36], [43, 35]], 'us9': [[14, 32], [18, 35]], 'us10': [[55, 44], [53, 50]], 'us6': [[44, 11], [38, 12]], 'us2': [[23, 14], [18, 16]], 'them6': [[33, 48], [32, 42]]}, {'ball': [[14, 44], [82, 18]]}, [[14, 44], [82, 18], 'pass'], [82, 18, 4.2], [], []), ('p-49', 0, 'corner in the 88th, routine nobody knows: the long delivery finally finds the ringed nine attacking the far side', {'us9': [[70, 26], [80, 22]], 'us7': [[51, 46], [51, 52]], 'us10': [[61, 52], [60, 46]], 'us6': [[11, 36], [17, 34]], 'us4': [[17, 8], [18, 13]], 'them1': [[39, 40], [36, 46]], 'them4': [[50, 23], [44, 19]], 'them5': [[66, 8], [66, 13]]}, {'ball': [[10, 52], [80, 22]]}, [[10, 52], [80, 22], 'pass'], [80, 22, 4.2], [], []), ('p-70', 1, 'PPDA flatters, pressing must be real: the ringed nine jumps the long press run and wins the ball himself', {'us9': [[70, 38], [80, 42]], 'them1': [[73, 52], [65, 54]], 'them4': [[35, 50], [33, 45]], 'them3': [[9, 30], [15, 35]], 'them6': [[40, 19], [46, 18]], 'us7': [[45, 51], [51, 51]], 'us6': [[24, 9], [21, 14]], 'us4': [[49, 47], [46, 40]], 'us5': [[30, 33], [26, 30]]}, {'ball': [[64, 36], [75, 39]]}, [[14, 14], [80, 42], 'press'], [80, 42, 4.2], [], []), ('p-94', 0, 'events fine, legs disagree: tracking shows the ringed nine sprinting the long diagonal the event data never saw', {'anp94s0p0': [[72, 24], [82, 20]], 'anp94s0p1': [[63, 35], [70, 35]], 'anp94s0p2': [[47, 46], [51, 51]], 'anp94s0p3': [[46, 39], [41, 36]], 'anp94s0p4': [[40, 20], [45, 18]], 'anp94s0p5': [[32, 49], [30, 54]]}, {'anp94s0b0': [[66, 26], [77, 23]]}, [[12, 46], [82, 20], 'run'], [82, 20, 4.2], [], []), ('p-94', 1, 'the analyst is right: switch quickly and the long pass finds the ringed ten free inside the zone', {'us10': [[72, 22], [82, 18]], 'us6': [[28, 11], [22, 12]], 'us7': [[20, 53], [26, 53]], 'us9': [[11, 30], [17, 34]], 'us4': [[40, 46], [35, 42]], 'us5': [[48, 52], [54, 54]], 'them8': [[54, 46], [49, 43]], 'them4': [[70, 45], [74, 49]], 'them5': [[34, 27], [27, 28]]}, {'ball': [[14, 44], [82, 18]]}, [[14, 44], [82, 18], 'pass'], [82, 18, 4.2], [[52, 6, 40, 28]], []), ('p-117', 0, 'model is not the team: the ball travels back across the whole pitch to the ringed six, away from the model', {'us6': [[24, 20], [14, 16]], 'us9': [[21, 26], [18, 33]], 'us10': [[33, 49], [33, 43]], 'us4': [[80, 46], [75, 47]], 'us5': [[56, 52], [51, 54]], 'them9': [[70, 28], [68, 35]], 'them10': [[47, 46], [50, 42]], 'them7': [[75, 18], [70, 12]]}, {'ball': [[82, 42], [14, 16]]}, [[82, 42], [14, 16], 'pass'], [14, 16, 4.2], [], []), ('p-117', 2, 'closeness gives direction: the long pass reaches the ringed nine inside the zone the team now knows it owns', {'us9': [[72, 38], [82, 42]], 'us7': [[21, 24], [26, 28]], 'us6': [[48, 51], [54, 51]], 'us10': [[31, 46], [36, 44]], 'us8': [[64, 15], [67, 10]], 'them3': [[61, 47], [65, 51]], 'them4': [[40, 12], [35, 9]], 'them6': [[22, 31], [15, 34]]}, {'ball': [[12, 16], [82, 42]]}, [[12, 16], [82, 42], 'pass'], [82, 42, 4.2], [[52, 26, 40, 28]], []), ('f-21', 1, 'technique sits, decisions missing: the ringed ten finally runs forward into the zone instead of playing square', {'f-21-s1-10us': [[70, 22], [80, 18]], 'f-21-s1-6us': [[75, 41], [75, 48]], 'f-21-s1-8us': [[9, 37], [15, 33]], 'f-21-s1-9us': [[46, 52], [52, 52]], 'f-21-s1-4them': [[21, 52], [26, 53]], 'f-21-s1-5them': [[46, 36], [48, 41]]}, {'f-21-s1-ball': [[64, 24], [75, 21]]}, [[14, 46], [80, 18], 'run'], [80, 18, 4.2], [[50, 6, 40, 28]], []), ('f-23', 2, 'fourth freeze in ten minutes: let it run and the long pass finds the ringed ten inside the zone, no standstill', {'anf23s2p3': [[72, 36], [82, 40]], 'anf23s2p0': [[60, 49], [56, 45]], 'anf23s2p1': [[64, 49], [72, 50]], 'anf23s2p2': [[22, 52], [28, 52]], 'anf23s2p4': [[52, 18], [47, 20]], 'anf23s2p5': [[19, 22], [22, 16]], 'anf23s2p6': [[9, 38], [15, 33]]}, {'anf23s2b0': [[12, 14], [82, 40]]}, [[12, 14], [82, 40], 'pass'], [82, 40, 4.2], [[52, 26, 40, 28]], []), ('f-28', 2, 'ask the one who never answers: the ringed seven makes the long run from his own position and speaks with it', {'us7': [[74, 24], [84, 20]], 'us6': [[40, 38], [44, 33]], 'us9': [[42, 19], [48, 18]], 'them8': [[45, 53], [51, 53]], 'them4': [[9, 31], [16, 34]]}, {'ball': [[68, 26], [79, 23]]}, [[16, 48], [84, 20], 'run'], [84, 20, 4.2], [], []), ('f-40', 2, 'identity, three sentences lived: the long pass finds the ringed ten in the zone where the identity is played', {'anf40s2p3': [[72, 24], [82, 20]], 'anf40s2p0': [[48, 40], [43, 36]], 'anf40s2p1': [[69, 26], [69, 33]], 'anf40s2p2': [[54, 50], [57, 44]], 'anf40s2p4': [[25, 39], [26, 32]], 'anf40s2p5': [[60, 22], [60, 29]], 'anf40s2p6': [[28, 49], [34, 46]]}, {'anf40s2b0': [[12, 44], [82, 20]]}, [[12, 44], [82, 20], 'pass'], [82, 20, 4.2], [[52, 6, 40, 28]], []), ('f-43', 1, 'warm-up eats the main drill: the ringed ten breaks into the long run the session was actually built for', {'us10': [[74, 39], [84, 44]], 'us4': [[26, 8], [21, 13]], 'us5': [[17, 34], [24, 30]], 'us6': [[62, 48], [64, 53]], 'us8': [[43, 8], [36, 8]], 'them9': [[65, 18], [68, 13]], 'them10': [[49, 33], [42, 33]]}, {'ball': [[68, 38], [79, 41]]}, [[14, 12], [84, 44], 'run'], [84, 44, 4.2], [], []), ('f-03', 1, 'goal that comes from play: seen, tried, repeated, and the long pass finds the ringed nine to finish it', {'us9': [[74, 25], [84, 22]], 'us4': [[23, 39], [27, 32]], 'us6': [[66, 44], [64, 51]], 'us11': [[27, 47], [28, 52]], 'us7': [[63, 38], [62, 31]], 'them9': [[72, 18], [68, 13]], 'them5': [[36, 35], [43, 36]], 'them1': [[66, 33], [72, 34]]}, {'ball': [[12, 46], [84, 22]]}, [[12, 46], [84, 22], 'pass'], [84, 22, 4.2], [], []), ('a-34', 2, 'preparation too long, three things stay: the long pass finds the ringed ten and the process becomes simple', {'us10': [[70, 20], [80, 16]], 'us8': [[39, 42], [46, 42]], 'us9': [[50, 46], [53, 53]], 'us6': [[20, 50], [26, 50]], 'them6': [[49, 35], [43, 32]], 'them4': [[69, 49], [75, 49]]}, {'ball': [[14, 44], [80, 16]]}, [[14, 44], [80, 16], 'pass'], [80, 16, 4.2], [], []), ('l5-1', 0, 'belonging cues first: the long pass brings the ringed eight into the group in the first minutes, felt not said', {'us8': [[72, 38], [82, 42]], 'us10': [[57, 50], [63, 50]], 'us9': [[48, 50], [49, 44]], 'us7': [[44, 38], [41, 32]], 'them6': [[33, 52], [28, 50]], 'them4': [[29, 9], [35, 9]]}, {'ball': [[12, 14], [82, 42]]}, [[12, 14], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('l5-1', 2, 'hard on the standard, soft on the person: the ringed nine makes the long run the standard demands, backed not blamed', {'us9': [[74, 22], [84, 18]], 'us8': [[35, 52], [36, 45]], 'us10': [[17, 20], [19, 15]], 'us6': [[12, 35], [18, 33]], 'them6': [[39, 39], [47, 41]], 'them4': [[64, 20], [67, 13]]}, {'ball': [[68, 24], [79, 21]]}, [[16, 46], [84, 18], 'run'], [84, 18, 4.2], [], [])]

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
    frag = {"lane": "visuals-quality35",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality34 (q>=4 pool 11/1777 all format-floor locked, q=3 pool 260/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality35-recompose",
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
    note = (" Quality35 recompose (2026-12-31): first 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality35 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality35-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
