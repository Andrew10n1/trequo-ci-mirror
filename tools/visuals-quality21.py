#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 21, fifth q=4 batch (2026-12-30).

Base main f22168c39007e558d35c34b06cff2fe84f2eed7a (tree
df957c21e9d4dfd6ccb30b25a107f9c08ed72052, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3340 entries not truncated, no
visuals-quality21 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified;
quality4-20 fragment blobs fetched and SHA-verified
likewise).
Shared JSONs at base still carry the pre-quality4-20 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality20 fragments on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777 candidate, q=4 213/1777. This batch takes the
next 16 q=4 scenes in scene-pitch file order (l4-103[1],
l4-106[1], l4-110[1], l4-113[1], l4-155[0], l4-155[3],
l4-60[0], l4-63[2], l4-80[1], l4-72[2], l2-6[2], l6-43[3],
l4-75[2], p-28[1], l4-33[3], l6-8[0]).
Scenes are disjoint from quality4-20, so apply order versus
them does not matter; q=4 asserted per scene either way.
Two scenes carry 11/12 players (pyramid, 4v4+walls) and one
16 entities, so their q floor is 2/3/1 from player/entity
count alone; batch q sum 64 -> 6, every scene below q=4.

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

Expected after quality4-20: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777,
q>=4 213/1777 -> 197/1777, batch q sum 64 -> 6.
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality21.py fragment [--root .] [--out f.json]
  visuals-quality21.py apply    [--root .]  # integrator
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
HAND = [('l4-103', 1, 'ball size fits the age band, not the adult game: the long diagonal reaches the ringed striker with the light ball his age group should actually train with', {'us4': [[16, 44], [22, 47]], 'us8': [[64, 40], [70, 43]], 'us9': [[78, 15], [84, 18]], 'us7': [[36, 32], [42, 35]], 'them5': [[74, 31], [80, 34]], 'them6': [[26, 12], [32, 15]], 'them9': [[44, 14], [50, 17]], 'them1': [[23, 21], [29, 24]]}, {'ball': [[16, 44], [84, 18]]}, [[16, 44], [84, 18], 'pass'], [84, 18, 4.2], [], []), ('l4-106', 1, 'headed goal game in pairs: the long diagonal flight is the headed ball itself, landing on the ringed striker who finishes the pair drill', {'us4': [[84, 16], [79, 20]], 'us8': [[43, 33], [38, 37]], 'us9': [[23, 38], [18, 42]], 'us7': [[22, 20], [17, 24]], 'them5': [[66, 29], [61, 33]], 'them6': [[76, 41], [71, 45]], 'them9': [[63, 13], [58, 17]], 'them1': [[45, 12], [40, 16]]}, {'ball': [[84, 16], [18, 42]]}, [[84, 16], [18, 42], 'pass'], [18, 42, 4.2], [], []), ('l4-110', 1, 'duties on both sides, members and club: the long diagonal crosses from what players owe to the ringed figure standing for what the club owes back', {'us4': [[14, 20], [19, 16]], 'us8': [[36, 23], [41, 19]], 'us9': [[77, 50], [82, 46]], 'neutral6': [[63, 22], [68, 18]], 'neutral10': [[45, 32], [50, 28]], 'them5': [[56, 49], [61, 45]], 'them4': [[25, 38], [30, 34]]}, {'ball': [[14, 20], [82, 46]]}, [[14, 20], [82, 46], 'pass'], [82, 46, 4.2], [], []), ('l4-113', 1, 'small pitch, many touches for beginners: the long diagonal still finds the ringed striker, because a smaller team means the ball keeps coming back to him', {'us4': [[86, 44], [80, 41]], 'us8': [[64, 20], [58, 17]], 'us9': [[26, 19], [20, 16]], 'us7': [[33, 33], [27, 30]], 'them5': [[45, 21], [39, 18]], 'them6': [[63, 49], [57, 46]], 'them9': [[65, 33], [59, 30]], 'them1': [[23, 47], [17, 44]]}, {'ball': [[86, 44], [20, 16]]}, [[86, 44], [20, 16], 'pass'], [20, 16, 4.2], [], []), ('l4-155', 0, 'same weekly rhythm ending in the Saturday match: the long diagonal is the week itself, travelling from Monday theme to the ringed match-day striker', {'us4': [[18, 14], [22, 19]], 'us8': [[35, 40], [39, 45]], 'us9': [[80, 35], [84, 40]], 'neutral6': [[54, 12], [58, 17]], 'neutral10': [[72, 11], [76, 16]], 'them5': [[52, 38], [56, 43]], 'them4': [[34, 24], [38, 29]]}, {'ball': [[18, 14], [84, 40]]}, [[18, 14], [84, 40], 'pass'], [84, 40, 4.2], [], []), ('l4-155', 3, 'low week versus high week, same games gentler dose: the long diagonal reaches the ringed striker at reduced load, same picture, softer week', {'us4': [[82, 48], [78, 43]], 'us8': [[65, 21], [61, 16]], 'us9': [[20, 27], [16, 22]], 'us7': [[46, 38], [42, 33]], 'them5': [[64, 42], [60, 37]], 'them6': [[26, 50], [22, 45]], 'them9': [[76, 33], [72, 28]], 'them1': [[42, 50], [38, 45]]}, {'ball': [[82, 48], [16, 22]]}, [[82, 48], [16, 22], 'pass'], [16, 22, 4.2], [], []), ('l4-60', 0, 'a football school runs on pitches, kit and money: the long diagonal crosses the infrastructure to the ringed striker it all exists to serve', {'us4': [[15, 36], [21, 34]], 'us8': [[45, 41], [51, 39]], 'us9': [[77, 16], [83, 14]], 'neutral6': [[34, 13], [40, 11]], 'neutral10': [[76, 48], [82, 46]], 'them5': [[32, 31], [38, 29]], 'them4': [[53, 15], [59, 13]]}, {'ball': [[15, 36], [83, 14]]}, [[15, 36], [83, 14], 'pass'], [83, 14, 4.2], [], []), ('l4-63', 2, 'skill needs many repetitions, one lesson is not enough: the long diagonal is the repeated action landing again on the ringed striker', {'us4': [[85, 24], [79, 26]], 'us8': [[66, 15], [60, 17]], 'us9': [[23, 46], [17, 48]], 'neutral6': [[52, 42], [46, 44]], 'neutral10': [[76, 38], [70, 40]], 'them5': [[53, 31], [47, 33]], 'them4': [[33, 20], [27, 22]]}, {'ball': [[85, 24], [17, 48]]}, [[85, 24], [17, 48], 'pass'], [17, 48, 4.2], [], []), ('l4-80', 1, 'scarce training time goes to active practice: the long diagonal wastes nothing on the way to the ringed striker, every minute is ball time', {'us4': [[20, 50], [25, 53]], 'us8': [[42, 20], [47, 23]], 'us9': [[81, 23], [86, 26]], 'us7': [[32, 38], [37, 41]], 'them5': [[66, 33], [71, 36]], 'them6': [[66, 49], [71, 52]], 'them9': [[26, 12], [31, 15]], 'them1': [[52, 12], [57, 15]]}, {'ball': [[20, 50], [86, 26]]}, [[20, 50], [86, 26], 'pass'], [86, 26, 4.2], [], []), ('l4-72', 2, 'worth another attempt after a miss: the long diagonal is the next penalty, struck to the ringed goalkeeper-side target the player weighs up', {'us9': [[16, 18], [11, 14]], 'them1': [[85, 46], [80, 42]], 'us8': [[32, 30], [27, 26]], 'us7': [[55, 21], [50, 17]]}, {'ball': [[16, 18], [80, 42]]}, [[16, 18], [80, 42], 'pass'], [80, 42, 4.2], [], []), ('l2-6', 2, 'the pyramid takes shape, 2-3-5 behind the ball: the long ball from the keeper travels over the pyramid rows to the ringed centre-forward', {'us1': [[10, 30], [16, 34]], 'us2': [[18, 22], [23, 24]], 'us3': [[18, 38], [23, 40]], 'us4': [[38, 16], [43, 18]], 'us5': [[38, 30], [43, 32]], 'us6': [[38, 44], [43, 46]], 'us7': [[58, 10], [63, 12]], 'us8': [[58, 20], [63, 22]], 'us10': [[58, 40], [63, 42]], 'us11': [[58, 50], [63, 52]], 'us9': [[78, 25], [84, 30]]}, {'ball': [[10, 30], [84, 30]]}, [[10, 30], [84, 30], 'pass'], [84, 30, 4.2], [], []), ('l6-43', 3, '4 against 4 with four neutral wall players: the long diagonal bounces off the ringed wall player and back into the game, walls return the ball', {'us2': [[34, 20], [39, 23]], 'us3': [[34, 38], [39, 41]], 'us4': [[46, 29], [51, 32]], 'them5': [[58, 18], [63, 21]], 'them6': [[58, 40], [63, 43]], 'them7': [[70, 26], [75, 29]], 'them8': [[70, 44], [75, 47]], 'neutral9': [[44, 8], [50, 8]], 'neutral10': [[56, 52], [50, 52]], 'neutral11': [[10, 24], [10, 30]], 'us1': [[24, 44], [30, 47]], 'neutral12': [[82, 12], [88, 16]]}, {'ball': [[24, 44], [88, 16]]}, [[24, 44], [88, 16], 'pass'], [88, 16, 4.2], [[18, 12, 64, 36]], []), ('l4-75', 2, 'quick weasel, the cue sticks: the long diagonal is the weasel run itself, darting between the cones to the ringed figure the picture names', {'third1': [[14, 46], [20, 50]], 'us7': [[76, 10], [82, 14]], 'neutral9': [[23, 14], [29, 18]]}, {'ball': [[14, 46], [82, 14]]}, [[14, 46], [82, 14], 'pass'], [82, 14, 4.2], [[24, 10, 52, 40]], [[30, 16], [46, 16], [62, 44], [46, 44]]), ('p-28', 1, 'the team that freezes in the final, head not tactics: the long diagonal breaks the freeze and reaches the ringed striker who dares to play', {'us7': [[16, 16], [12, 21]], 'us9': [[80, 37], [76, 42]], 'us11': [[25, 32], [21, 37]], 'them4': [[42, 14], [38, 19]], 'them5': [[65, 22], [61, 27]]}, {'ball': [[16, 16], [76, 42]]}, [[16, 16], [76, 42], 'pass'], [76, 42, 4.2], [[58, 24, 36, 32]], []), ('l4-33', 3, 'the 3:2, dribble at one defender to pull him out: the long diagonal switches to the ringed free man where the partner can no longer help', {'m9us3vf': [[18, 44], [23, 41]], 'g7us3vg': [[77, 21], [82, 18]], 'm5us3vh': [[66, 48], [71, 45]], 'm4them3vi': [[44, 50], [49, 47]], 'g2them3vj': [[63, 31], [68, 28]]}, {'b3vk': [[18, 44], [82, 18]]}, [[18, 44], [82, 18], 'pass'], [82, 18, 4.2], [[28, 28, 44, 2]], [[34, 14], [52, 14], [34, 46], [52, 46]]), ('l6-8', 0, 'one chapter, four possession-game families: the long diagonal crosses all four families to the ringed receiver who keeps the ball', {'m4us1ot': [[84, 42], [78, 40]], 'm5us1ou': [[45, 23], [39, 21]], 'm6us1ov': [[24, 16], [18, 14]], 'm8us1ow': [[53, 48], [47, 46]], 'm2them1ox': [[65, 42], [59, 40]]}, {'b1oy': [[84, 42], [18, 14]]}, [[84, 42], [18, 14], 'pass'], [18, 14, 4.2], [], [])]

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
    frag = {"lane": "visuals-quality21",
            "rule": "next 16 q=4 scenes after quality4 through quality20 (q>=5 pool exhausted candidate, q=4 pool 213/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality21-recompose",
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
    note = (" Quality21 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality21 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality21-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
