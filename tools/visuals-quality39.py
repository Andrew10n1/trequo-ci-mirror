"""Quality-weakest scene recomposition batch 39, sixth q=3 batch (2026-12-31).

Base main 96f29d07237c9d65bc88e0deee482a94e11ddb96 (tree
37a14a74ea9f0c8dbc39b72d77b5e4a7f9786025, train76, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob 464072ab
7670203 B and android curriculum.json blob 932f14ed
19558464 B fetched as git blobs, SHA-verified; quality4-38
fragment blobs (35) fetched and SHA-verified likewise;
tools/visuals-quality39.py, tests/visuals-quality39.test.js
and the quality39 fragment absent at base, 404;
tools/visuals-quality39.py present at base). Shared JSONs
at base already carry quality4-38 applied (note tail
Quality39), so candidate pool is the base itself: strict
1777/1777, arrowless 0/1777, q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777, q>=4 11/1777, q=3 198/1777, distribution
q0 886, q1 364, q2 318, q3 198, q4 11 (sum 1777),
reproducing the q38 candidate-after exactly. Touched by
quality4-38: 552 scenes, of which 44 still q=3 on format
floors; untouched q=3 pool 154/1777.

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
(l4-16[3], l4-49[1], l2-16[0], l2-7[3], l3-7[1],
l7-9[0], l7-9[2], l7-9[3], l7-9[4], l2-22[2], l2-1[4],
l7-8[2], l7-8[4], l1[4], l2-18[0], l2-9[2]),
disjoint from quality4-38, order-independent. Fifteen
drop to q=0, one to q=2 (l2-7[3]: 16 entities + 11
players format floor, square-to-diamond formation kept).
Batch q sum 48 -> 2. Arrowless 0/1777 and strict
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
11/1777 -> 11/1777 (floor-locked), q=3 198/1777 ->
182/1777, batch q sum 48 -> 2. Internal authoring rubric,
not 20/20, not owner score; candidate-unproven until
integrator apply + exact-head proof. Checklist 9/11 = 82%
proven-complete items (NOT app quality), no checklist flip
claimed. Deadline 2027-01-10.

Usage:
  visuals-quality39.py fragment [--root .] [--out f.json]
  visuals-quality39.py apply    [--root .]  # integrator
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
HAND = [["l4-16", 3, "passing with a purpose through the window: the long pass penetrates midfield to the ringed nine beyond the line", {"g4us3mi": [[61, 31], [64, 24]], "g6us3mj": [[18, 14], [20, 20]], "g7us3mk": [[44, 14], [48, 20]], "g9us3ml": [[74, 22], [84, 18]]}, {"b3mm": [[20, 44], [79, 20]]}, [[14, 46], [84, 18], "pass"], [84, 18, 4.2], [], []], ["l4-49", 1, "keeper duel against the clock: the long shot races in and the ringed keeper secures it in hand before five seconds die", {"g1us45u": [[35, 33], [24, 30]], "g2them45v": [[44, 16], [50, 12]]}, {"b45w": [[78, 44], [29, 31]]}, [[84, 46], [24, 30], "pass"], [24, 30, 4.2], [[16, 13, 68, 34]], [[16, 20], [16, 40], [84, 20], [84, 40]]], ["l2-16", 0, "Grandad invents the future: the long pass finds the ringed nine where the modern game is heading", {"g1us1nh": [[49, 43], [54, 40]], "m4us1ni": [[82, 13], [86, 17]], "m5us1nj": [[64, 12], [71, 15]], "m6us1nk": [[32, 30], [26, 35]], "m8us1nl": [[13, 31], [18, 36]], "m9us1nm": [[76, 38], [86, 42]]}, {"b1nn": [[20, 16], [81, 40]]}, [[14, 14], [86, 42], "pass"], [86, 42, 4.2], [], []], ["l2-7", 3, "square becomes diamond becomes 4-2-4: the ringed ten drops to the diamond tip and turns the shape forward", {"g1us0qj": [[31, 43], [36, 46]], "g2us0qk": [[28, 27], [33, 29]], "g3us0ql": [[15, 29], [19, 24]], "g4us0qm": [[77, 46], [83, 44]], "g5us0qn": [[77, 14], [71, 14]], "m6us0qo": [[52, 14], [47, 20]], "m8us0qp": [[18, 44], [15, 39]], "g7us0qq": [[20, 13], [26, 13]], "g9us0qr": [[45, 28], [48, 35]], "g10us0qs": [[61, 30], [72, 30]], "g11us0qt": [[45, 48], [49, 42]]}, None, [[14, 30], [72, 30], "run"], [72, 30, 4.2], [[44, 14, 32, 32]], []], ["l3-7", 1, "second ball played in instantly: the coach's long pass reaches the ringed nine before the defence can reset", {"m9us0xh": [[76, 24], [86, 20]], "m4us0xi": [[29, 32], [35, 35]], "m5them0xj": [[46, 48], [52, 43]]}, {"b0xk": [[18, 46], [81, 22]]}, [[12, 48], [86, 20], "pass"], [86, 20, 4.2], [], []], ["l7-9", 0, "zone defence, own an area not a man: the ringed six steps across to own his zone as the ball travels in", {"g4us175": [[48, 45], [54, 46]], "g5us176": [[76, 45], [70, 46]], "g6us177": [[48, 26], [38, 30]], "m7them178": [[52, 11], [56, 17]], "g10them179": [[20, 11], [20, 17]]}, {"b17a": [[78, 16], [43, 28]]}, [[84, 14], [38, 30], "run"], [38, 30, 4.2], [[8, 10, 34, 18], [8, 32, 34, 18]], []], ["l7-9", 2, "directing the opponent outside the block: the long pass is shepherded wide to the ringed two, away from the centre", {"g4us17g": [[83, 33], [81, 39]], "g5us17h": [[60, 17], [52, 18]], "g6us17i": [[20, 48], [24, 41]], "m8us17j": [[46, 46], [51, 49]], "g5them17k": [[28, 33], [35, 29]], "g6them17l": [[34, 17], [41, 18]], "g2them17m": [[75, 15], [86, 12]], "g7them17n": [[18, 14], [12, 19]]}, {"b17o": [[22, 30], [81, 13]]}, [[16, 32], [86, 12], "pass"], [86, 12, 4.2], [], []], ["l7-9", 3, "central channel but outside the block: the long pass threads the middle lane to the ringed five beyond the block", {"g4us17p": [[50, 43], [46, 38]], "g5us17q": [[16, 17], [21, 14]], "g6us17r": [[16, 49], [10, 49]], "g8us17s": [[67, 11], [74, 14]], "g2them17t": [[48, 17], [41, 16]], "g5them17u": [[73, 31], [84, 28]]}, {"b17v": [[20, 45], [79, 29]]}, [[14, 46], [84, 28], "pass"], [84, 28, 4.2], [], []], ["l7-9", 4, "letting them in on purpose to press together: the ringed four springs the trap on the long press line", {"m4us17w": [[52, 33], [42, 38]], "m5us17x": [[50, 14], [48, 20]], "m6us17y": [[29, 27], [29, 33]], "m8us17z": [[36, 11], [30, 10]], "g6them180": [[78, 16], [85, 12]]}, {"b181": [[83, 15], [46, 36]]}, [[88, 12], [42, 38], "press"], [42, 38, 4.2], [], []], ["l2-22", 2, "the Russian soul inside the English invention: the long pass finds the ringed ten carrying the idea across the pitch", {"m8us1wg": [[64, 49], [65, 41]], "m10us1wh": [[74, 40], [84, 44]], "m9us1wi": [[31, 48], [24, 45]], "m7us1wj": [[18, 30], [14, 36]], "m11us1wk": [[77, 13], [70, 16]]}, {"b1wl": [[18, 18], [79, 42]]}, [[12, 16], [84, 44], "pass"], [84, 44, 4.2], [[16, 13, 68, 34]], []], ["l2-1", 4, "history is not a pendulum: the ringed nine runs the long line forward, ideas answering ideas, never swinging back", {"m9us033": [[76, 20], [86, 16]], "g4us034": [[51, 47], [45, 44]], "g5us035": [[20, 13], [16, 17]], "g2them036": [[61, 32], [63, 27]], "g3them037": [[30, 48], [38, 49]], "g6them038": [[64, 49], [70, 44]]}, {"b039": [[20, 42], [81, 18]]}, [[14, 44], [86, 16], "run"], [86, 16, 4.2], [], []], ["l7-8", 2, "the opponent shifts compactly toward the ball: the ringed six leads the whole block across on the long shift line", {"g3us16c": [[33, 48], [38, 44]], "m4them16e": [[65, 16], [60, 19]], "m5them16f": [[16, 27], [24, 27]], "m6them16g": [[46, 21], [36, 16]], "g10us16h": [[65, 48], [59, 48]]}, {"b16d": [[83, 43], [40, 18]]}, [[88, 46], [36, 16], "run"], [36, 16, 4.2], [], []], ["l7-8", 4, "four options on the ball and two switch play: the long switch finds the ringed nine free on the far side", {"g10us16o": [[80, 47], [88, 50]], "g9us16q": [[76, 19], [86, 14]], "g8us16r": [[49, 11], [47, 16]], "g11us16s": [[64, 33], [57, 29]], "g4them16t": [[15, 14], [14, 22]], "g5them16u": [[35, 33], [30, 29]]}, {"b16p": [[23, 45], [82, 16]]}, [[18, 48], [86, 14], "pass"], [86, 14, 4.2], [], []], ["l1", 4, "win the ball and attack the open space ahead: the ringed nine sprints the long transition line into the space", {"m9us06i": [[78, 23], [88, 20]], "m7us06j": [[30, 47], [36, 42]], "g8us06k": [[33, 30], [30, 23]], "g4us06l": [[48, 14], [41, 16]], "g5them06m": [[18, 14], [11, 17]], "g2them06n": [[67, 46], [63, 39]], "g6them06o": [[50, 46], [42, 46]]}, {"b06p": [[22, 42], [83, 22]]}, [[16, 44], [88, 20], "run"], [88, 20, 4.2], [[62, 10, 28, 22]], []], ["l2-18", 0, "the playmaker moved to the back line: the long pass comes back deep to the ringed four who now starts everything", {"g1us1rc": [[13, 17], [17, 12]], "g2us1rd": [[82, 43], [84, 49]], "g3us1re": [[61, 31], [55, 32]], "m4us1rf": [[39, 33], [28, 30]], "g5us1rg": [[36, 13], [30, 11]], "m10them1rh": [[60, 17], [54, 16]], "g8them1ri": [[65, 49], [70, 42]], "g6them1rj": [[32, 45], [35, 39]]}, {"b1rk": [[80, 44], [33, 31]]}, [[86, 46], [28, 30], "pass"], [28, 30, 4.2], [], []], ["l2-9", 2, "out of possession, shrink it again together: the ringed six squeezes across on the long line and the team shrinks with him", {"g2us0s8": [[66, 30], [62, 23]], "g3us0s9": [[79, 33], [84, 32]], "m6us0sa": [[48, 32], [38, 36]], "m8us0sb": [[29, 13], [30, 20]], "m9them0sc": [[68, 49], [75, 44]]}, {"b0sd": [[83, 16], [43, 34]]}, [[88, 14], [38, 36], "press"], [38, 36, 4.2], [], []]]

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
    frag = {"lane": "visuals-quality39",
            "rule": "next 16 untouched q=3 scenes in file order after quality4 through quality38 (q>=4 pool 11/1777 floor-locked: ents>=18 + players>=10 + zones>=3, all else 0; q=3 pool 198/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality39-recompose",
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
    note = (" Quality39 recompose (2026-12-31): next 16 untouched q=3 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality39 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality39-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
