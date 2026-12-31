"""Quality-weakest scene recomposition batch 37, fourth q=3 batch (2026-12-31).

Base main 482abec06f29da203700c3f0cf623086f7829ac7 (tree
5b90237d03de2730031fbfacd324e7636c66b304, train74, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob 3f03e248
7677426 B and android curriculum.json blob cfdcac4b
19566343 B fetched as git blobs, SHA-verified; quality4-36
fragment blobs fetched and SHA-verified likewise;
tools/visuals-quality37.py, tests/visuals-quality37.test.js
and the quality37 fragment absent at base, 404). Shared
JSONs at base already carry quality4-36 applied (note tail
Quality36), so candidate pool is the base itself: strict
1777/1777, arrowless 0/1777, q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777, q>=4 11/1777, q=3 228/1777, distribution
q0 863, q1 363, q2 312, q3 228, q4 11 (sum 1777),
reproducing the q36 candidate-after exactly. Touched by
quality4-36: 520 scenes, of which 42 still q=3 on format
floors; untouched q=3 pool 186/1777.

q>=4 floor-locked, do not falsify (audited in q36, recount
exact here): all eleven remaining q=4 scenes score 0 on
arrow length, multi-arrow, ring distance, spacing, edge,
zone area and median move; q=4 is exactly ents>=18 (+2) +
players>=10 (+1) + zones>=3 (+1) under count preservation.
Dropping below 4 requires deleting a player, zone, label,
ball, ring or the one arrow, falsifying the captioned
format or breaking strict-Tifo. This batch therefore
continues the q=3 pool: the next sixteen untouched q=3
scenes in file order (l4-155[1], l4-63[0], l4-63[1],
l4-126[0], l2-6[1], l6-43[1], l6-43[2], l4-40[0],
l4-40[3], l4-145[0], l4-145[1], l4-145[2], l4-162[2],
l4-61[0], l6-6[1], l6-6[2]), disjoint from quality4-36,
order-independent. Nine drop to q=0, five to q=2 (format
floors: entities/zones/cones preserved), two stay q=3
(l6-43[1] and l6-43[2]: 18 entities +2 and 12 players +1
is the floor under count preservation, arrows lengthened
39.8->71.7 and 64.4->75.4, every other component 0).
Batch q sum 48 -> 16. Arrowless 0/1777 and strict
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
11/1777 -> 11/1777 (floor-locked), q=3 228/1777 ->
214/1777, batch q sum 48 -> 16. Internal authoring rubric,
not 20/20, not owner score; candidate-unproven until
integrator apply + exact-head proof. Checklist 9/11 = 82%
proven-complete items (NOT app quality), no checklist flip
claimed. Deadline 2027-01-10.

Usage:
  visuals-quality37.py fragment [--root .] [--out f.json]
  visuals-quality37.py apply    [--root .]  # integrator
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
HAND = [('l4-155', 1, 'four-week wave, low-medium to high then low: the ringed nine rides the long run as load rises, then releases', {'us9': [[74, 24], [84, 20]], 'us6': [[26, 42], [20, 41]], 'us8': [[50, 32], [55, 30]], 'us10': [[62, 22], [65, 17]], 'us7': [[26, 12], [18, 12]], 'them4': [[14, 32], [11, 26]], 'them5': [[38, 42], [37, 48]], 'them1': [[74, 12], [77, 8]]}, {'ball': [[69, 22], [79, 18]]}, [[14, 46], [84, 20], 'run'], [84, 20, 4.2], [], []), ('l4-63', 0, 'see it, hear it, do it together: the long pass crosses all three learning channels to the ringed ten', {'us10': [[72, 38], [82, 42]], 'us4': [[14, 32], [21, 32]], 'us5': [[38, 32], [42, 36]], 'us6': [[38, 12], [44, 11]], 'us9': [[26, 50], [19, 52]], 'us8': [[26, 22], [33, 18]], 'them6': [[50, 50], [50, 44]], 'them9': [[62, 32], [55, 31]]}, {'ball': [[12, 14], [82, 42]]}, [[12, 14], [82, 42], 'pass'], [82, 42, 4.2], [[8, 8, 24, 18], [38, 21, 24, 18], [68, 34, 24, 18]], []), ('l4-63', 1, 'working memory is small, few items at once: one long pass, one ringed eight, nothing else to hold', {'us8': [[74, 22], [84, 18]], 'us4': [[74, 42], [77, 35]], 'us5': [[26, 32], [23, 36]], 'us6': [[50, 12], [43, 13]], 'us10': [[50, 50], [55, 46]], 'them9': [[14, 50], [20, 50]], 'them10': [[38, 22], [42, 28]]}, {'ball': [[16, 48], [84, 18]]}, [[16, 48], [84, 18], 'pass'], [84, 18, 4.2], [], []), ('l4-126', 0, 'six themes rotate over six weeks beside the four-week physical cycle: the ringed ten runs the long line where the cycles meet', {'us10': [[72, 36], [82, 40]], 'us4': [[26, 42], [27, 35]], 'us6': [[50, 42], [56, 39]], 'us8': [[74, 12], [79, 13]], 'us9': [[50, 22], [45, 20]], 'us11': [[62, 50], [69, 50]]}, {'ball': [[67, 34], [77, 38]]}, [[14, 12], [82, 40], 'run'], [82, 40, 4.2], [], []), ('l2-6', 1, 'dribbling was the game, passing the heresy: the long pass beats the dribble and finds the ringed nine', {'us9': [[74, 38], [84, 42]], 'us7': [[14, 22], [12, 16]], 'us11': [[38, 22], [43, 26]], 'them4': [[50, 12], [42, 13]], 'them5': [[50, 32], [48, 38]], 'them6': [[74, 22], [76, 17]]}, {'ball': [[12, 14], [84, 42]]}, [[12, 14], [84, 42], 'pass'], [84, 42, 4.2], [], []), ('l6-43', 1, 'after a loss the tasks change at once: the ringed wall player presses the long line into his new task', {'third9': [[72, 22], [82, 18]], 'us1': [[62, 12], [55, 12]], 'us2': [[26, 42], [31, 43]], 'us3': [[50, 22], [43, 25]], 'us4': [[14, 50], [20, 49]], 'third10': [[50, 42], [56, 44]], 'third11': [[38, 12], [43, 16]], 'third12': [[14, 12], [8, 8]], 'them5': [[38, 32], [41, 38]], 'them6': [[38, 50], [33, 52]], 'them7': [[62, 42], [59, 35]], 'them8': [[26, 12], [29, 18]]}, {'ball': [[67, 20], [77, 16]]}, [[16, 46], [82, 18], 'press'], [82, 18, 4.2], [[14, 10, 72, 38]], []), ('l6-43', 2, 'four-colour game, three plus three plus three against three: the long pass finds the ringed spare-team neutral', {'neutral7': [[74, 36], [84, 40]], 'us1': [[38, 12], [34, 16]], 'us2': [[50, 32], [55, 37]], 'us3': [[74, 50], [78, 47]], 'third4': [[38, 32], [45, 31]], 'third5': [[26, 42], [21, 46]], 'third6': [[74, 22], [74, 17]], 'neutral8': [[26, 22], [19, 25]], 'neutral9': [[62, 32], [57, 27]], 'them10': [[62, 50], [57, 46]], 'them11': [[14, 12], [9, 17]], 'them12': [[14, 42], [10, 38]]}, {'ball': [[14, 12], [84, 40]]}, [[14, 12], [84, 40], 'pass'], [84, 40, 4.2], [[14, 10, 72, 38]], []), ('l4-40', 0, 'Wein steps 1-3: the ringed target striker runs the long line through the gate and shoots within three seconds', {'us9': [[76, 26], [86, 30]], 'us7': [[38, 32], [33, 35]], 'us5': [[38, 12], [44, 8]], 'them4': [[74, 12], [69, 8]], 'them1': [[50, 22], [54, 26]]}, {'ball': [[71, 24], [81, 28]]}, [[16, 12], [86, 30], 'run'], [86, 30, 4.2], [[80, 20, 14, 20]], [[58, 18], [58, 42]]), ('l4-40', 3, 'four goals spread the game across the width: the ringed nine runs the long diagonal to the far goal', {'us9': [[78, 42], [88, 46]], 'us7': [[38, 32], [32, 31]], 'us5': [[26, 42], [22, 46]], 'them4': [[74, 12], [80, 11]], 'them2': [[14, 42], [12, 36]], 'them6': [[38, 12], [43, 15]]}, {'ball': [[73, 40], [83, 44]]}, [[12, 12], [88, 46], 'run'], [88, 46, 4.2], [[4, 6, 14, 14], [4, 40, 14, 14], [82, 6, 14, 14], [82, 40, 14, 14]], []), ('l4-145', 0, 'gates game, four cone gates spread wide: the long pass travels to the ringed five at the free gate', {'us5': [[74, 38], [84, 42]], 'us2': [[26, 22], [32, 20]], 'us3': [[74, 22], [79, 18]], 'us4': [[62, 50], [57, 44]], 'them6': [[26, 50], [30, 47]], 'them7': [[38, 12], [32, 11]], 'them8': [[74, 50], [69, 46]], 'them9': [[50, 22], [53, 27]]}, {'ball': [[12, 14], [84, 42]]}, [[12, 14], [84, 42], 'pass'], [84, 42, 4.2], [[76, 34, 18, 16]], [[18, 12], [18, 24], [18, 38], [18, 50], [82, 12], [82, 24], [82, 38], [82, 50]]), ('l4-145', 1, 'three-team game over the whole pitch to end the session: the ringed nine presses the long line at full intensity', {'third9': [[74, 22], [84, 18]], 'us2': [[74, 42], [78, 46]], 'us3': [[26, 42], [30, 46]], 'us4': [[14, 22], [20, 23]], 'them6': [[50, 50], [51, 42]], 'them7': [[50, 12], [45, 16]], 'them8': [[14, 42], [8, 45]], 'third5': [[62, 50], [64, 44]], 'third10': [[26, 12], [19, 11]]}, {'ball': [[69, 20], [79, 16]]}, [[16, 46], [84, 18], 'press'], [84, 18, 4.2], [[6, 12, 26, 36], [37, 12, 26, 36], [68, 12, 26, 36]], []), ('l4-145', 2, 'a deep line cannot press wing-backs: the ringed centre-back steps up bravely on the long line and stays brave', {'them4': [[72, 24], [82, 20]], 'them2': [[38, 12], [45, 8]], 'them3': [[50, 42], [54, 38]], 'them5': [[62, 12], [57, 18]], 'them6': [[26, 32], [33, 35]], 'us7': [[74, 50], [81, 49]], 'us8': [[14, 42], [20, 42]], 'us9': [[62, 50], [67, 48]], 'us10': [[38, 42], [32, 47]]}, {'ball': [[67, 22], [77, 18]]}, [[14, 48], [82, 20], 'run'], [82, 20, 4.2], [], []), ('l4-162', 2, 'finishing rondo inside the D, coach feeds the balls: the ringed nine runs the long line onto the feed and finishes', {'us9': [[74, 26], [84, 30]], 'third1': [[26, 12], [32, 13]], 'us2': [[50, 12], [44, 16]], 'us3': [[14, 50], [8, 47]], 'us4': [[50, 50], [48, 42]]}, {'ball': [[69, 24], [79, 28]]}, [[14, 14], [84, 30], 'run'], [84, 30, 4.2], [[62, 10, 32, 40]], [[62, 24], [62, 36]]), ('l4-61', 0, 'street-football logic, kids pick the format and play to a winner: the ringed nine runs the long line to the goal they chose', {'us9': [[78, 26], [88, 30]], 'us7': [[14, 22], [21, 22]], 'them4': [[62, 42], [57, 47]], 'them5': [[74, 12], [67, 9]]}, {'ball': [[73, 24], [83, 28]]}, [[12, 14], [88, 30], 'run'], [88, 30, 4.2], [[16, 12, 68, 36], [6, 24, 8, 12], [86, 24, 8, 12]], [[16, 12], [16, 48], [84, 12], [84, 48]]), ('l6-6', 1, 'practicing, clean reps and dirty transfer: the long clean pass finds the ringed eight, transfer still unproven', {'m8us11i': [[74, 26], [84, 22]], 'm8us11j': [[50, 22], [44, 20]]}, {'b11k': [[14, 48], [84, 22]]}, [[14, 48], [84, 22], 'pass'], [84, 22, 4.2], [], []), ('l6-6', 2, 'playing, messy reps and living transfer: the long pass through the mess finds the ringed four where transfer lives', {'m4us11l': [[72, 36], [82, 40]], 'm5us11m': [[14, 42], [11, 35]], 'm9them11n': [[74, 22], [67, 21]]}, {'b11o': [[12, 12], [82, 40]]}, [[12, 12], [82, 40], 'pass'], [82, 40, 4.2], [], [])]

FLOOR = {('l6-43', 1), ('l6-43', 2)}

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
    frag = {"lane": "visuals-quality37",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality36 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 228/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality37-recompose",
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
    note = (" Quality37 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality37 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality37-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
