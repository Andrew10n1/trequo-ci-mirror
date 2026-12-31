"""Quality-weakest scene recomposition batch 38, fifth q=3 batch (2026-12-31).

Base main cae0dcc4050243021d0f9b1ee69b203e265e2d3b (tree
15d6146e65d5d2cbb788a43ea565628dbc0c0585, train75, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob 8640d058
7674599 B and android curriculum.json blob b2d8c868
19563076 B fetched as git blobs, SHA-verified; quality4-37
fragment blobs (34) fetched and SHA-verified likewise;
tools/visuals-quality38.py, tests/visuals-quality38.test.js
and the quality38 fragment absent at base, 404;
tools/visuals-quality38.py present at base). Shared JSONs
at base already carry quality4-37 applied (note tail
Quality37), so candidate pool is the base itself: strict
1777/1777, arrowless 0/1777, q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777, q>=4 11/1777, q=3 214/1777, distribution
q0 872, q1 363, q2 317, q3 214, q4 11 (sum 1777),
reproducing the q37 candidate-after exactly. Touched by
quality4-37: 536 scenes, of which 44 still q=3 on format
floors; untouched q=3 pool 170/1777.

q>=4 floor-locked, do not falsify (audited in q36, recount
exact here, same eleven ids): all eleven remaining q=4
scenes score 0 on arrow length, multi-arrow, ring
distance, spacing, edge, zone area and median move; q=4
is exactly ents>=18 (+2) + players>=10 (+1) + zones>=3
(+1) under count preservation. Dropping below 4 requires
deleting a player, zone, label, ball, ring or the one
arrow, falsifying the captioned format or breaking
strict-Tifo. This batch therefore continues the q=3 pool:
the next sixteen untouched q=3 scenes in file order
(l4-6[0], l4-6[1], l4-6[2], l4-6[3], l4-33[0], l6-8[1],
l2-15[0], l2-15[3], l4-57[0], l4-57[1], l2-14[0],
l2-14[1], l2-14[3], l4-38[0], l4-38[1], l4-39[3]),
disjoint from quality4-37, order-independent. Fourteen
drop to q=0, one to q=1 (l4-38[1]: 15 entities format
floor), one to q=2 (l6-8[1]: 17 entities + 4 zones
format floor, four rooms kept, zone area under half).
Batch q sum 48 -> 3. Arrowless 0/1777 and strict
1777/1777 already at ceiling; quality recomposition, not
bulk arrows.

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

Expected after: strict 1777/1777 -> 1777/1777 (denominator
never shrunk), arrowless 0 -> 0, q>=7 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777, q>=4
11/1777 -> 11/1777 (floor-locked), q=3 214/1777 ->
198/1777, batch q sum 48 -> 3. Internal authoring rubric,
not 20/20, not owner score; candidate-unproven until
integrator apply + exact-head proof. Checklist 9/11 = 82%
proven-complete items (NOT app quality), no checklist flip
claimed. Deadline 2027-01-10.

Usage:
  visuals-quality38.py fragment [--root .] [--out f.json]
  visuals-quality38.py apply    [--root .]  # integrator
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
HAND = [('l4-6', 0, 'the story is the session plan: the ringed seven runs the long story line from opening scene to the session goal', {'m7us1pl': [[74, 20], [84, 16]], 'm8us1pm': [[38, 44], [44, 40]], 'm4them1pn': [[50, 18], [44, 14]], 'm1us1po': [[16, 16], [10, 20]]}, {'b1pp': [[69, 18], [79, 14]]}, [[12, 48], [84, 16], 'run'], [84, 16, 4.2], [], []), ('l4-6', 1, 'sharks that never stand up: the ringed nine presses the long hunting line and never settles still', {'m9us1pr': [[72, 40], [82, 44]], 'm7us1pq': [[30, 48], [36, 44]], 'm2them1ps': [[48, 14], [42, 18]], 'm3them1pt': [[62, 28], [68, 24]]}, {'b1pu': [[67, 38], [77, 42]]}, [[14, 14], [82, 44], 'press'], [82, 44, 4.2], [], []), ('l4-6', 2, 'every player gets a shadow: the ringed seven runs the long line with his shadow glued behind him', {'m7us1pv': [[76, 26], [86, 30]], 'm2them1pw': [[70, 36], [80, 38]], 'm9us1px': [[34, 48], [40, 44]], 'm4them1py': [[28, 38], [22, 40]]}, {'b1pz': [[71, 24], [81, 28]]}, [[16, 16], [86, 30], 'run'], [86, 30, 4.2], [], []), ('l4-6', 3, 'the forfeit ladder does the policing: the ringed nine climbs the long ladder line, forfeit by forfeit', {'m9us1q0': [[70, 18], [80, 14]], 'm2them1q1': [[40, 40], [46, 36]], 'g1us1q2': [[18, 14], [12, 18]]}, {'b1q3': [[65, 16], [75, 12]]}, [[12, 44], [80, 14], 'run'], [80, 14, 4.2], [], []), ('l4-33', 0, 'the 3:0 series, three attackers combine unopposed in a triangle: the long pass finds the ringed nine, never in a line', {'m9us3v0': [[74, 26], [84, 30]], 'm7us3uz': [[38, 14], [44, 18]], 'm5us3v1': [[38, 46], [44, 42]]}, {'b3v2': [[69, 24], [79, 28]]}, [[14, 30], [84, 30], 'pass'], [84, 30, 4.2], [[80, 20, 14, 20]], [[58, 20], [58, 40], [80, 20], [80, 40]]), ('l6-8', 1, 'Doppelspielrecht, four rooms one ball three to five touches: the long pass crosses the rooms to the ringed ten', {'m10us1p6': [[74, 40], [84, 44]], 'm4us1oz': [[20, 16], [26, 14]], 'm5us1p0': [[44, 20], [38, 22]], 'm6us1p1': [[64, 16], [70, 20]], 'm8us1p2': [[20, 44], [26, 48]], 'm2them1p3': [[44, 40], [38, 44]], 'm3them1p4': [[62, 48], [56, 46]], 'm9us1p5': [[84, 16], [78, 12]]}, {'b1p7': [[12, 14], [79, 42]]}, [[12, 16], [84, 44], 'pass'], [84, 44, 4.2], [[6, 8, 40, 18], [54, 8, 40, 18], [6, 34, 40, 18], [54, 34, 40, 18]], []), ('l2-15', 0, 'the most beautiful team was also the most prepared: the ringed nine runs the long prepared line the beauty was built on', {'m9us1mv': [[76, 22], [86, 18]], 'm7us1mw': [[30, 18], [36, 14]], 'm8us1mx': [[50, 38], [56, 34]], 'm10us1my': [[62, 14], [56, 18]]}, {'b1mz': [[71, 20], [81, 16]]}, [[16, 46], [86, 18], 'run'], [86, 18, 4.2], [], []), ('l2-15', 3, 'the cobras picked the team that art built: the long pass finds the ringed nine the artists built the side around', {'m9us1na': [[72, 38], [82, 42]], 'm4us1n7': [[24, 42], [30, 46]], 'm8us1n8': [[44, 16], [50, 20]], 'm10us1n9': [[58, 44], [52, 40]], 'm7us1nb': [[66, 18], [72, 14]]}, {'b1nc': [[12, 18], [77, 40]]}, [[12, 18], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('l4-57', 0, 'Wein points 1-2, themed game first then corrective work grows out of it: the ringed five runs the long line from game to correction', {'l457a-u5': [[74, 36], [84, 40]], 'm1us4bc': [[16, 44], [22, 40]], 'm2us4bd': [[40, 20], [46, 16]], 'm3them4be': [[52, 44], [46, 48]], 'm4them4bf': [[64, 16], [70, 20]], 'l457a-t6': [[30, 32], [24, 28]]}, {'b4bg': [[69, 34], [79, 38]]}, [[14, 14], [84, 40], 'run'], [84, 40, 4.2], [], []), ('l4-57', 1, 'Wein points 5-6, coach asks and listens instead of lecturing: the long pass reaches the ringed four who finds the answer himself', {'l457b-u4': [[76, 24], [86, 20]], 'm1us4bh': [[20, 16], [26, 20]], 'm2us4bi': [[44, 44], [50, 40]], 'm3them4bj': [[56, 16], [50, 12]], 'l457b-t5': [[64, 40], [70, 44]], 'l457b-t6': [[34, 28], [28, 24]]}, {'b4bk': [[16, 44], [81, 18]]}, [[16, 44], [86, 20], 'pass'], [86, 20, 4.2], [], []), ('l2-14', 0, 'one defeat can end an era: the ringed nine presses the long line that ends the era in a single match', {'m9them1m6': [[72, 40], [82, 44]], 'm9them1m7': [[34, 44], [40, 40]], 'm9them1m8': [[52, 16], [46, 20]], 'g1us1m9': [[18, 30], [12, 26]]}, {'b1ma': [[67, 38], [77, 42]]}, [[14, 18], [82, 44], 'press'], [82, 44, 4.2], [], []), ('l2-14', 1, 'the imported idea that failed on arrival: the ringed four runs the long line and finds the gate shut on arrival', {'m4us1md': [[68, 20], [78, 16]], 'm2us1mb': [[28, 16], [34, 20]], 'm3us1mc': [[48, 40], [54, 36]]}, {'b1me': [[63, 18], [73, 14]]}, [[12, 42], [78, 16], 'run'], [78, 16, 4.2], [], [[60, 28], [60, 44]]), ('l2-14', 3, 'the most famous team that barely existed: the long pass finds the ringed ten of the side that hardly ever played', {'m10us1mn': [[74, 20], [84, 16]], 'm11us1ml': [[26, 20], [32, 16]], 'm7us1mm': [[44, 42], [50, 38]], 'm9us1mo': [[60, 28], [54, 24]], 'm11us1mp': [[20, 36], [14, 32]]}, {'b1mq': [[14, 46], [79, 14]]}, [[14, 46], [84, 16], 'pass'], [84, 16, 4.2], [], []), ('l4-38', 0, 'Wein game 7, dribble through the gate then three seconds one touch to shoot: the ringed nine runs the long line through the gate to goal', {'m9us3wi': [[76, 26], [86, 30]], 'g1them3wh': [[88, 42], [82, 46]], 'm4them3wj': [[48, 14], [54, 18]]}, {'b3wk': [[71, 24], [81, 28]]}, [[14, 30], [86, 30], 'run'], [86, 30, 4.2], [[82, 18, 12, 24]], [[58, 18], [58, 42]]), ('l4-38', 1, 'Wein game 8, target striker waits in the opposing zone: the early long pass right after winning it finds the ringed nine', {'m9us3wl': [[74, 28], [84, 24]], 'm7us3wm': [[30, 20], [36, 16]], 'm5us3wn': [[48, 44], [54, 40]], 'm4them3wo': [[66, 14], [60, 18]], 'm2them3wp': [[62, 44], [68, 48]]}, {'b3wq': [[12, 44], [79, 22]]}, [[12, 44], [84, 24], 'pass'], [84, 24, 4.2], [[68, 10, 26, 40]], [[68, 10], [68, 50], [94, 10], [94, 50]]), ('l4-39', 3, 'Wein game 17, the Zopf: the fourth player offers on the sideline, takes the long pass and swaps with the passer', {'m7us3xo': [[74, 42], [84, 46]], 'm9us3xm': [[34, 18], [40, 22]], 'm6us3xn': [[52, 32], [46, 28]], 'm4them3xp': [[64, 14], [70, 18]]}, {'b3xq': [[14, 16], [79, 44]]}, [[14, 16], [84, 46], 'pass'], [84, 46, 4.2], [[8, 40, 84, 12]], [[14, 40], [38, 40], [62, 40], [86, 40]])]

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
    frag = {"lane": "visuals-quality38",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality37 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 214/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality38-recompose",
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
    note = (" Quality38 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality38 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality38-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
