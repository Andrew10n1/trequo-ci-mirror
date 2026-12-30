#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 23, seventh q=4 batch (2026-12-30).

Base main 4527bb9601698ca83e459789e586fb46ce96efc5 (tree
0cee190deba919f0ea7d63a3304698b2d3383d56, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3350 entries not truncated, no
visuals-quality23 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified;
quality4-22 fragment blobs fetched and SHA-verified
likewise).
Shared JSONs at base still carry the pre-quality4-22 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality22 fragments on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777 candidate, q=4 181/1777. This batch takes the
next 16 q=4 scenes in scene-pitch file order (l2-10[2],
l2-10[3], l4-9[3], l4-59[0], l4-27[1], l3-9[2], l4-20[3],
l2-8[0], l2-8[1], l2-8[2], l4-119[0], l4-119[1],
l4-119[3], l4-30[2], l7-8[1], l2-9[0]).
Scenes are disjoint from quality4-22, so apply order versus
them does not matter; q=4 asserted per scene either way.
Every recomposed scene has at most 14 entities, so batch
q sum 64 -> 0, every scene below q=4. One scene (l2-10[3])
is ball-less in the source format and stays ball-less.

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

Expected after quality4-22: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777,
q>=4 181/1777 -> 165/1777, batch q sum 64 -> 0.
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality23.py fragment [--root .] [--out f.json]
  visuals-quality23.py apply    [--root .]  # integrator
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
HAND = [('l2-10', 2, "Blazevic's Dinamo, the system as surprise: the long diagonal springs the ringed playmaker free where the system hid him, surprising the lone striker's markers", {'m8us0t9': [[18, 44], [23, 42]], 'm10us0ta': [[78, 12], [82, 16]], 'g1us0t5': [[14, 30], [9, 33]], 'g2us0t6': [[34, 18], [38, 22]], 'g3us0t7': [[42, 42], [38, 38]], 'g4us0t8': [[56, 28], [62, 29]], 'g9them0tb': [[68, 44], [62, 42]]}, {'b0tc': [[18, 44], [82, 16]]}, [[18, 44], [82, 16], 'pass'], [82, 16, 4.2], [], []), ('l2-10', 3, "Denmark's proof at the highest level: the whole team surges the length of the pitch in one long run arrow to the ringed winger, proof the system travelled", {'g1us0td': [[16, 18], [11, 21]], 'g11us0tl': [[90, 43], [84, 42]], 'g2us0te': [[30, 34], [34, 38]], 'g3us0tf': [[38, 14], [34, 10]], 'g4us0tg': [[48, 30], [54, 31]], 'm6us0th': [[56, 46], [50, 44]], 'm8us0ti': [[62, 18], [67, 21]], 'm7us0tj': [[70, 32], [65, 29]], 'g9us0tk': [[40, 50], [45, 48]]}, None, [[16, 18], [84, 42], 'run'], [84, 42, 4.2], [], []), ('l4-9', 3, 'whole, part, whole again: the long return arrow leaves the isolated part and rejoins the ringed team-mate in the whole game', {'g6us3ib': [[20, 16], [24, 20]], 'g7us3ic': [[74, 42], [80, 44]], 'g8them3id': [[46, 20], [42, 16]], 'g9them3ie': [[58, 42], [64, 43]]}, {'b3if': [[20, 16], [80, 44]]}, [[20, 16], [80, 44], 'pass'], [80, 44, 4.2], [], []), ('l4-59', 0, 'sports kindergarten, many balls and movements: the long dribble threads the two cones and reaches the ringed child, one more ball type explored', {'m1us4ck': [[18, 40], [14, 36]], 'm3us4cm': [[87, 23], [82, 20]], 'm2us4cl': [[48, 46], [54, 47]]}, {'b4cn': [[18, 40], [82, 20]]}, [[18, 40], [82, 20], 'run'], [82, 20, 4.2], [], [[42, 34], [62, 26]]), ('l4-27', 1, 'win it, launch the counter: the long launch arrow flies from the regain through the cone gate to the ringed counter runner before the defence resets', {'g7us3ug': [[22, 44], [28, 45]], 'g8us3uh': [[81, 15], [86, 18]], 'm4them3ui': [[50, 30], [44, 28]], 'g9them3uj': [[66, 44], [71, 47]]}, {'b3uk': [[22, 44], [86, 18]]}, [[22, 44], [86, 18], 'pass'], [86, 18, 4.2], [], [[80, 10], [80, 26], [38, 50], [38, 36]]), ('l3-9', 2, 'high defending, not hopeful chasing: the long press arrow squeezes the whole block up onto the ringed striker, patient and together', {'m4us0yu': [[20, 18], [14, 16]], 'm9them0yy': [[87, 38], [82, 40]], 'm5us0yv': [[36, 40], [41, 43]], 'm6us0yw': [[48, 24], [43, 21]], 'm8us0yx': [[62, 48], [67, 46]]}, {'b0yz': [[20, 18], [82, 40]]}, [[20, 18], [82, 40], 'press'], [82, 40, 4.2], [], []), ('l4-20', 3, 'transitions are decided in the first second: the long first pass beats the recovering defence to the ringed runner before the second ticks over', {'m8us3q8': [[18, 42], [23, 45]], 'm10us3q9': [[79, 23], [84, 20]], 'g5them3qa': [[44, 18], [39, 15]], 'g6them3qb': [[56, 40], [61, 38]], 'g4them3qc': [[68, 28], [63, 31]]}, {'b3qd': [[18, 42], [84, 20]]}, [[18, 42], [84, 20], 'pass'], [84, 20, 4.2], [], []), ('l2-8', 0, 'catenaccio, the door chain: the long clearance arrow travels the chain of defenders and ends on the ringed sweeper who locks the door', {'g4us0r0': [[20, 42], [15, 39]], 'g5us0r2': [[86, 22], [82, 18]], 'g1us0qy': [[14, 24], [19, 22]], 'g2us0qz': [[36, 20], [31, 23]], 'g3us0r1': [[52, 44], [56, 48]], 'm9them0r3': [[66, 30], [62, 26]]}, {'b0r4': [[20, 42], [82, 18]]}, [[20, 42], [82, 18], 'pass'], [82, 18, 4.2], [], []), ('l2-8', 1, "Rappan's verrou, the bolt before the chain: the long diagonal slides the bolt across to the ringed full-back, locking the far side first", {'g1us0r5': [[18, 20], [23, 18]], 'g8us0ra': [[78, 38], [82, 42]], 'g2us0r6': [[34, 42], [29, 45]], 'g3us0r7': [[46, 18], [50, 22]], 'm5us0r8': [[58, 34], [54, 30]], 'g6us0r9': [[68, 16], [74, 17]]}, {'b0rb': [[18, 20], [82, 42]]}, [[18, 20], [82, 42], 'pass'], [82, 42, 4.2], [], []), ('l2-8', 2, 'the spare man changes everything: the long pass finds the ringed spare man alone in his zone, the extra defender turned attacker', {'g1us0rc': [[20, 44], [15, 47]], 'g5us0rf': [[90, 19], [84, 18]], 'g2us0rd': [[38, 22], [42, 26]], 'g3us0re': [[52, 40], [48, 36]], 'm7them0rg': [[62, 28], [68, 29]], 'm9them0rh': [[72, 46], [66, 44]]}, {'b0ri': [[20, 44], [84, 18]]}, [[20, 44], [84, 18], 'pass'], [84, 18, 4.2], [[66, 8, 30, 26]], []), ('l4-119', 0, 'Hungary 1953, the centre-forward drops away: the long ball back to the ringed dropping nine leaves the back three with nobody to mark', {'g8us4wk': [[82, 30], [86, 34]], 'm9us4wg': [[18, 30], [24, 32]], 'g4them4wh': [[64, 16], [60, 12]], 'g5them4wi': [[70, 30], [76, 31]], 'g3them4wj': [[64, 44], [58, 42]], 'g10us4wl': [[44, 46], [49, 49]]}, {'b4wm': [[82, 30], [24, 32]]}, [[82, 30], [24, 32], 'pass'], [24, 32, 4.2], [], []), ('l4-119', 1, 'the keeper as spare defender: the long distribution from behind the line reaches the ringed wide defender, the sweeper-keeper starting play', {'m1us4wn': [[16, 30], [12, 26]], 'g6us4wq': [[89, 17], [84, 14]], 'g4us4wo': [[36, 44], [42, 45]], 'g5us4wp': [[50, 22], [44, 20]], 'g9them4wr': [[64, 40], [69, 43]], 'g10them4ws': [[74, 28], [69, 25]]}, {'b4wt': [[16, 30], [84, 14]]}, [[16, 30], [84, 14], 'pass'], [84, 14, 4.2], [[6, 8, 26, 44]], []), ('l4-119', 3, 'advancing in a five, the extra man: the long diagonal joins the five-man advance at the ringed far winger beyond the three defenders', {'g7us4x1': [[16, 46], [22, 47]], 'g11us4x5': [[79, 13], [84, 16]], 'g8us4x2': [[32, 24], [26, 22]], 'g9us4x3': [[46, 40], [51, 43]], 'g10us4x4': [[58, 20], [53, 17]], 'g4them4x6': [[66, 42], [71, 40]], 'g5them4x7': [[74, 30], [69, 33]], 'g6them4x8': [[88, 44], [92, 48]]}, {'b4x9': [[16, 46], [84, 16]]}, [[16, 46], [84, 16], 'pass'], [84, 16, 4.2], [], []), ('l4-30', 2, 'dribble the far gate, finish, then keep goal: the long dribble crosses the cone gate and ends ringed past the keeper who must now guard the goal', {'m7us3ty': [[18, 38], [86, 22]], 'm1them3tz': [[80, 40], [85, 43]]}, {'b3u0': [[18, 38], [86, 22]]}, [[18, 38], [86, 22], 'run'], [86, 22, 4.2], [], [[72, 14], [72, 30], [30, 12], [30, 26]]), ('l7-8', 1, 'build from the goalkeeper and make the pitch big: the long first pass stretches to the ringed wide player, the whole team spread across the full width', {'g1us162': [[14, 30], [19, 33]], 'g3us166': [[77, 51], [82, 48]], 'g4us163': [[30, 16], [25, 13]], 'g5us164': [[38, 42], [43, 40]], 'g2us165': [[48, 26], [43, 29]], 'g6us167': [[56, 48], [60, 52]], 'g8us168': [[62, 14], [58, 10]], 'g10us169': [[70, 32], [76, 33]], 'g9us16a': [[44, 12], [38, 10]]}, {'b16b': [[14, 30], [82, 48]]}, [[14, 30], [82, 48], 'pass'], [82, 48, 4.2], [], []), ('l2-9', 0, 'a simple sentence that changed football, the game is about space: the long pass crosses the pitch into the ringed striker standing alone in the space zone', {'m4us0rx': [[18, 18], [13, 15]], 'm9us0rz': [[88, 48], [84, 44]], 'g1us0rw': [[14, 38], [19, 36]], 'm8us0ry': [[50, 20], [45, 23]]}, {'b0s0': [[18, 18], [84, 44]]}, [[18, 18], [84, 44], 'pass'], [84, 44, 4.2], [[64, 32, 32, 24]], [])]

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
    frag = {"lane": "visuals-quality23",
            "rule": "next 16 q=4 scenes after quality4 through quality22 (q>=5 pool exhausted candidate, q=4 pool 181/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality23-recompose",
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
    note = (" Quality23 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality23 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality23-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
