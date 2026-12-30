#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 22, sixth q=4 batch (2026-12-30).

Base main 0b4183c683431252089709bfb72df277d01303ae (tree
db9e1aa9b08adc158b0920f794d1cef13ae72ef0, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3344 entries not truncated, no
visuals-quality22 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified;
quality4-21 fragment blobs fetched and SHA-verified
likewise).
Shared JSONs at base still carry the pre-quality4-21 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality21 fragments on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777 candidate, q=4 197/1777. This batch takes the
next 16 q=4 scenes in scene-pitch file order (l3-13[0],
l4-54[0], l4-54[1], l4-57[2], l4-11[4], l4-78[0],
l4-78[1], l4-78[2], l2-11[0], l2-11[3], l4-8[3],
l4-34[1], l4-34[2], l4-39[0], l6-14[2], l4-42[0]).
Scenes are disjoint from quality4-21, so apply order versus
them does not matter; q=4 asserted per scene either way.
Two scenes keep 15 entities after recomposition, so their
q floor is 1 from entity count alone; batch q sum 64 -> 2,
every scene below q=4.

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

Expected after quality4-21: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777,
q>=4 197/1777 -> 181/1777, batch q sum 64 -> 2.
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality22.py fragment [--root .] [--out f.json]
  visuals-quality22.py apply    [--root .]  # integrator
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
HAND = [('l3-13', 0, 'one duel, many doors into it: the long dribble arrow threads the cone doors and ends on the ringed defender, the door the attacker chose', {'m9us1o6': [[18, 42], [22, 39]], 'm2them1o7': [[77, 20], [82, 18]]}, {'b1o8': [[18, 42], [82, 18]]}, [[18, 42], [82, 18], 'run'], [82, 18, 4.2], [], [[36, 38], [36, 28], [60, 30], [60, 20]]), ('l4-54', 0, 'through balls from midfield to cone gates behind the end line: the long pass splits the four defenders and finds the ringed runner at the gate', {'m1us497': [[22, 38], [27, 36]], 'm2us498': [[38, 46], [43, 45]], 'm3us499': [[48, 16], [54, 13]], 'm4us49a': [[79, 22], [84, 20]], 'm5them49b': [[58, 38], [63, 37]], 'm6them49c': [[66, 24], [72, 21]], 'm7them49d': [[40, 28], [45, 26]], 'm8them49e': [[74, 46], [79, 45]]}, {'b49f': [[22, 38], [84, 20]]}, [[22, 38], [84, 20], 'pass'], [84, 20, 4.2], [], [[89, 13], [89, 27]]), ('l4-54', 1, 'shot, then counter: the long arrow is the counter-attack breaking back the other way to the ringed runner, away from the keeper and the cone goal', {'g1them49g': [[88, 30], [82, 28]], 'm2us49h': [[23, 17], [18, 16]], 'm3us49i': [[52, 36], [48, 33]], 'm4us49j': [[82, 42], [76, 40]], 'm5them49k': [[62, 16], [57, 15]]}, {'b49l': [[82, 42], [18, 16]]}, [[82, 42], [18, 16], 'pass'], [18, 16, 4.2], [], [[91, 23], [91, 37]]), ('l4-57', 2, 'repeat the same situation often at match speed: the long diagonal is the situation run again, landing on the ringed attacker every repetition', {'m1us4bl': [[20, 16], [25, 18]], 'm2us4bm': [[40, 38], [45, 41]], 'm3them4bn': [[58, 20], [64, 21]], 'l457c-u4': [[77, 40], [82, 42]], 'l457c-t5': [[66, 46], [71, 49]], 'l457c-t6': [[34, 50], [40, 51]]}, {'b4bo': [[20, 16], [82, 42]]}, [[20, 16], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('l4-11', 4, 'stretch is a decision, not a formation: the long switch crosses the whole width to the ringed wide player holding the far touchline channel', {'g7us3jq': [[16, 30], [20, 33]], 'g8us3jr': [[48, 10], [52, 14]], 'g10us3js': [[79, 48], [84, 50]], 'g6them3jt': [[58, 30], [62, 33]], 'g5them3ju': [[72, 14], [76, 18]]}, {'b3jv': [[16, 30], [84, 50]]}, [[16, 30], [84, 50], 'pass'], [84, 50, 4.2], [[12, 38, 76, 14]], []), ('l4-78', 0, 'shooting duel, winner stays: the long shot arrow passes the keeper standing in the middle and ends on the ringed duel winner', {'m1us4d1': [[28, 40], [33, 38]], 'm2them4d2': [[65, 23], [70, 22]], 'm3them4d3': [[49, 31], [55, 28]]}, {'b4d4': [[28, 40], [70, 22]]}, [[28, 40], [70, 22], 'pass'], [70, 22, 4.2], [], []), ('l4-78', 1, 'heading duel, brave and early: the long flight of the thrown-up ball drops on the ringed header who attacks it first', {'m1us4d5': [[30, 14], [34, 17]], 'm2them4d6': [[67, 34], [72, 38]]}, {'b4d7': [[30, 14], [72, 38]]}, [[30, 14], [72, 38], 'pass'], [72, 38, 4.2], [], []), ('l4-78', 2, 'three versus three on one goal: the long diagonal attacks the goal and finds the ringed third attacker beyond the three defenders', {'m1us4d8': [[18, 30], [23, 31]], 'm2us4d9': [[42, 14], [47, 16]], 'm3us4da': [[76, 30], [82, 30]], 'm4them4db': [[60, 42], [65, 43]], 'm5them4dc': [[68, 18], [73, 20]], 'm6them4dd': [[88, 46], [94, 46]]}, {'b4de': [[18, 30], [82, 30]]}, [[18, 30], [82, 30], 'pass'], [82, 30, 4.2], [], []), ('l2-11', 0, 'Sacchi, the coach who was never a great player: the long arrow is his idea travelling through the team to the ringed player it made great', {'m4us0tr': [[18, 44], [22, 41]], 'm5us0ts': [[38, 24], [43, 22]], 'm6us0tt': [[52, 42], [58, 38]], 'm8us0tu': [[78, 21], [82, 18]], 'g9them0tv': [[66, 30], [71, 28]]}, {'b0tw': [[18, 44], [82, 18]]}, [[18, 44], [82, 18], 'pass'], [82, 18, 4.2], [], []), ('l2-11', 3, 'Dutch idea, defensive insight: the long diagonal is the defensive line stepping up together, ringed at its far end where the insight bites', {'m9us0ua': [[16, 20], [21, 21]], 'm7us0ub': [[36, 46], [41, 48]], 'm8us0uc': [[50, 16], [56, 16]], 'm4us0ud': [[62, 42], [67, 43]], 'm5us0ue': [[79, 22], [84, 24]], 'g10them0uf': [[72, 50], [78, 50]]}, {'b0ug': [[16, 20], [84, 24]]}, [[16, 20], [84, 24], 'pass'], [84, 24, 4.2], [], []), ('l4-8', 3, 'activities beat drills because the ball stays live: the long pass keeps the game flowing to the ringed receiver instead of stopping for a drill', {'g6us3hp': [[18, 40], [23, 38]], 'g7us3hq': [[77, 17], [82, 16]], 'g8them3hr': [[56, 36], [62, 33]], 'g9them3hs': [[70, 46], [75, 44]]}, {'b3ht': [[18, 40], [82, 16]]}, [[18, 40], [82, 16], 'pass'], [82, 16, 4.2], [], []), ('l4-34', 1, 'offside only inside the zone: the long pass travels from open play into the ringed attacker standing inside the far offside zone', {'g1them3yx': [[12, 30], [17, 32]], 'm4them3yy': [[34, 46], [39, 49]], 'm2them3yz': [[52, 18], [58, 19]], 'm9us3z0': [[22, 18], [27, 20]], 'm7us3z1': [[79, 35], [84, 38]]}, {'b3z2': [[22, 18], [84, 38]]}, [[22, 18], [84, 38], 'pass'], [84, 38, 4.2], [[6, 10, 18, 40], [76, 10, 18, 40]], []), ('l4-34', 2, 'every basic situation more often, 1:1 to 3:3: the long diagonal crosses the cone-marked situation grid to the ringed attacker', {'m9us3z3': [[18, 42], [23, 40]], 'm7us3z4': [[42, 24], [47, 23]], 'm5us3z5': [[78, 23], [84, 20]], 'm4them3z6': [[58, 42], [63, 40]], 'm2them3z7': [[68, 14], [73, 13]]}, {'b3z8': [[18, 42], [84, 20]]}, [[18, 42], [84, 20], 'pass'], [84, 20, 4.2], [[30, 10, 40, 40]], [[34, 12], [34, 48], [62, 12], [62, 48]]), ('l4-39', 0, 'moving goals with unequal values narrow the space and redirect attacks: the long arrow redirects to the ringed attacker at the moved cone goal', {'m9us3x8': [[20, 18], [25, 20]], 'm7us3x9': [[75, 39], [80, 42]], 'm4them3xa': [[48, 36], [54, 37]], 'm2them3xb': [[62, 16], [67, 18]]}, {'b3xc': [[20, 18], [80, 42]]}, [[20, 18], [80, 42], 'pass'], [80, 42, 4.2], [[40, 8, 24, 44]], [[12, 12], [12, 24], [89, 36], [89, 48]]), ('l6-14', 2, 'pressing is not gegenpressing: the long arrow is the whole team squeezing up to the ringed presser, a planned press, not a reaction to losing the ball', {'m10them2hu': [[58, 30], [62, 27]], 'm8us2hv': [[20, 44], [25, 42]], 'm7us2hw': [[40, 16], [46, 12]], 'm9us2hx': [[78, 21], [82, 18]], 'm6us2hy': [[66, 46], [71, 44]]}, {'b2hz': [[20, 44], [82, 18]]}, [[20, 44], [82, 18], 'press'], [82, 18, 4.2], [], []), ('l4-42', 0, 'dribble over the whole end line to score: the long straight dribble arrow crosses the offside line and ends ringed beyond the cone end line', {'m4them415': [[56, 42], [61, 42]], 'm2them416': [[66, 18], [72, 19]], 'm3them417': [[74, 46], [81, 45]], 'm9us418': [[81, 30], [86, 30]], 'm7us419': [[44, 14], [50, 15]], 'm5us41a': [[18, 30], [25, 29]]}, {'b41b': [[18, 30], [86, 30]]}, [[18, 30], [86, 30], 'run'], [86, 30, 4.2], [], [[91, 18], [91, 42]])]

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
    frag = {"lane": "visuals-quality22",
            "rule": "next 16 q=4 scenes after quality4 through quality21 (q>=5 pool exhausted candidate, q=4 pool 197/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality22-recompose",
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
    note = (" Quality22 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality22 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality22-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
