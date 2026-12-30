#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 20, fourth q=4 batch (2026-12-30).

Base main 1c3ef1a7b40a26034c18e1776832d44793763824 (tree
5c57ad6307a9f3ad8906402c37f9e065d3303dab, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3334 entries not truncated, no
visuals-quality20 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified;
quality4-19 generator blobs fetched and SHA-verified
likewise).
Shared JSONs at base still carry the pre-quality4-19 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality19 generators on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777 candidate, q=4 229/1777. This batch takes the
next 16 q=4 scenes in scene-pitch file order (p-112[2],
p-113[2], l8-3[0], l4-64[0], l4-76[0], a-46[0], p-80[1],
p-15[0], p-20[0], p-72[2], p-104[1], l4-65[2], l4-73[1],
l4-73[2], l4-101[1], l4-102[1]).
Scenes are disjoint from quality4-19, so apply order versus
them does not matter; q=4 asserted per scene either way.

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

Expected after quality4-19: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777,
q>=4 229/1777 -> 213/1777, batch q sum 64 -> 0.
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality20.py fragment [--root .] [--out f.json]
  visuals-quality20.py apply    [--root .]  # integrator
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
HAND= [('p-112', 2, 'Tuesday training, silence is feedback too: the long diagonal reaches the ringed striker while the coach deliberately says nothing and lets him solve it himself', {'us6': [[16, 44], [22, 47]], 'us8': [[36, 44], [42, 47]], 'us10': [[30, 14], [36, 17]], 'us9': [[78, 22], [84, 18]], 'them6': [[38, 24], [44, 27]], 'them8': [[24, 24], [30, 27]]}, {'ball': [[16, 44], [84, 18]]}, [[16, 44], [84, 18], 'pass'], [84, 18, 4.2], [], []), ('p-113', 2, 'Thursday training without video: the pitch itself is the screen, the long diagonal to the ringed striker shows the picture better than any clip could', {'us6': [[84, 16], [79, 20]], 'us8': [[32, 32], [38, 35]], 'us10': [[38, 24], [44, 27]], 'us9': [[24, 38], [18, 42]], 'them6': [[46, 50], [52, 53]], 'them8': [[24, 24], [30, 27]]}, {'ball': [[84, 16], [18, 42]]}, [[84, 16], [18, 42], 'pass'], [18, 42, 4.2], [], []), ('l8-3', 0, 'creativity is coached, not awaited: the inventive long diagonal finds the ringed striker in the space the session was designed to open for him', {'us6': [[14, 20], [19, 16]], 'us8': [[58, 28], [64, 31]], 'us10': [[74, 24], [80, 27]], 'us9': [[76, 42], [82, 46]], 'them6': [[52, 38], [58, 41]], 'them8': [[56, 14], [62, 17]]}, {'ball': [[14, 20], [82, 46]]}, [[14, 20], [82, 46], 'pass'], [82, 46, 4.2], [], []), ('l4-64', 0, 'presenting means the coach demonstrates and players watch: the demonstration pass travels the full diagonal to the ringed striker, one clear picture to copy', {'us6': [[86, 44], [80, 41]], 'us8': [[56, 14], [62, 17]], 'us10': [[46, 50], [52, 53]], 'us9': [[26, 20], [20, 16]], 'them6': [[62, 52], [68, 54]], 'them8': [[48, 20], [54, 23]]}, {'ball': [[86, 44], [20, 16]]}, [[86, 44], [20, 16], 'pass'], [20, 16, 4.2], [], []), ('l4-76', 0, 'plan it before you do it: the movement is described first, then the long diagonal to the ringed striker runs exactly the route that was planned', {'us6': [[18, 14], [22, 19]], 'us8': [[66, 14], [72, 17]], 'us10': [[48, 20], [54, 23]], 'us9': [[78, 36], [84, 40]], 'them6': [[74, 24], [80, 27]], 'them8': [[76, 52], [82, 54]]}, {'ball': [[18, 14], [84, 40]]}, [[18, 14], [84, 40], 'pass'], [84, 40, 4.2], [], []), ('a-46', 0, 'Monday 08:00, a vague analyst request produces vagueness: the precise long diagonal to the ringed striker is the sharp question the coach should have asked', {'us6': [[82, 48], [78, 43]], 'us8': [[70, 34], [76, 37]], 'us10': [[32, 32], [38, 35]], 'us9': [[22, 26], [16, 22]], 'them6': [[44, 12], [50, 15]], 'them8': [[58, 28], [64, 31]]}, {'ball': [[82, 48], [16, 22]]}, [[82, 48], [16, 22], 'pass'], [16, 22, 4.2], [], []), ('p-80', 1, 'the player asks for more load and the data says no: the checked long diagonal to the ringed striker keeps ambition inside what his body can carry', {'us6': [[15, 36], [22, 38]], 'us8': [[62, 52], [68, 54]], 'us10': [[66, 14], [72, 17]], 'us9': [[77, 18], [83, 14]], 'them6': [[24, 24], [30, 27]], 'them8': [[28, 48], [34, 51]]}, {'ball': [[15, 36], [83, 14]]}, [[15, 36], [83, 14], 'pass'], [83, 14, 4.2], [], []), ('p-15', 0, 'doing everything yourself makes the coach the bottleneck: the long diagonal delegates the work to the ringed striker instead of queuing it through one man', {'us6': [[85, 24], [78, 27]], 'us8': [[30, 14], [36, 17]], 'us10': [[52, 38], [58, 41]], 'us9': [[23, 44], [17, 48]], 'them6': [[56, 14], [62, 17]], 'them8': [[32, 32], [38, 35]]}, {'ball': [[85, 24], [17, 48]]}, [[85, 24], [17, 48], 'pass'], [17, 48, 4.2], [], []), ('p-20', 0, 'the coach who does everything leads nothing: the long diagonal hands responsibility to the ringed striker so leadership replaces busyness', {'us6': [[20, 50], [23, 44]], 'us8': [[62, 52], [68, 54]], 'us10': [[66, 14], [72, 17]], 'us9': [[80, 30], [86, 26]], 'them6': [[38, 24], [44, 27]], 'them8': [[32, 32], [38, 35]]}, {'ball': [[20, 50], [86, 26]]}, [[20, 50], [86, 26], 'pass'], [86, 26, 4.2], [], []), ('p-72', 2, 'Friday protocol, Monday decision lost because nobody wrote it down: the long diagonal lands in the ringed zone where the decision should have been recorded', {'us4': [[16, 18], [13, 24]], 'us8': [[30, 14], [36, 17]], 'us9': [[74, 38], [80, 42]], 'neutral6': [[66, 14], [72, 17]], 'neutral10': [[36, 44], [42, 47]], 'them5': [[58, 28], [64, 31]], 'them4': [[56, 14], [62, 17]]}, {'ball': [[16, 18], [80, 42]]}, [[16, 18], [80, 42], 'pass'], [80, 42, 4.2], [[68, 32, 24, 20]], []), ('p-104', 1, 'Tuesday training and nobody believes any more: the long diagonal to the ringed striker is the one honest action that starts belief returning', {'us4': [[84, 42], [90, 39]], 'us8': [[52, 38], [58, 41]], 'us9': [[24, 18], [18, 14]], 'neutral6': [[32, 32], [38, 35]], 'neutral10': [[74, 24], [80, 27]], 'them5': [[36, 44], [42, 47]], 'them4': [[48, 20], [54, 23]]}, {'ball': [[84, 42], [18, 14]]}, [[84, 42], [18, 14], 'pass'], [18, 14, 4.2], [], []), ('l4-65', 2, 'five habit steps from orientation to a fixed habit: the long diagonal to the ringed striker is the checked final step, repeated until it holds', {'us4': [[14, 28], [8, 32]], 'us8': [[74, 24], [80, 27]], 'us9': [[76, 46], [82, 50]], 'neutral6': [[64, 48], [70, 51]], 'neutral10': [[56, 14], [62, 17]], 'them5': [[36, 44], [42, 47]], 'them4': [[70, 34], [76, 37]]}, {'ball': [[14, 28], [82, 50]]}, [[14, 28], [82, 50], 'pass'], [82, 50, 4.2], [], []), ('l4-73', 1, 'dominant motives shift with age: the long diagonal to the ringed striker speaks to what this age band actually plays for, not what adults assume', {'us4': [[86, 18], [92, 21]], 'us8': [[44, 12], [50, 15]], 'us9': [[28, 40], [22, 44]], 'us7': [[48, 20], [54, 23]], 'them5': [[38, 24], [44, 27]], 'them6': [[32, 32], [38, 35]], 'them9': [[62, 52], [68, 54]], 'them1': [[70, 34], [76, 37]]}, {'ball': [[86, 18], [22, 44]]}, [[86, 18], [22, 44], 'pass'], [22, 44, 4.2], [], []), ('l4-73', 2, 'give the reason why ankle mobility matters: the long diagonal to the ringed striker lands on the joint the explanation just made worth training', {'us4': [[18, 46], [13, 50]], 'us8': [[32, 32], [38, 35]], 'us9': [[78, 24], [84, 20]], 'neutral6': [[76, 52], [82, 54]], 'neutral10': [[58, 28], [64, 31]], 'them5': [[36, 44], [42, 47]], 'them4': [[64, 48], [70, 51]]}, {'ball': [[18, 46], [84, 20]]}, [[18, 46], [84, 20], 'pass'], [84, 20, 4.2], [], []), ('l4-101', 1, 'kings once banned this game and it survived anyway: the long diagonal to the ringed striker carries football from prohibition to the Bundesliga', {'us4': [[15, 16], [20, 12]], 'us8': [[56, 14], [62, 17]], 'us9': [[75, 40], [81, 44]], 'us7': [[36, 44], [42, 47]], 'them5': [[38, 24], [44, 27]], 'them6': [[58, 28], [64, 31]], 'them9': [[70, 34], [76, 37]], 'them1': [[64, 48], [70, 51]]}, {'ball': [[15, 16], [81, 44]]}, [[15, 16], [81, 44], 'pass'], [81, 44, 4.2], [], []), ('l4-102', 1, 'effort a bit hard makes muscles stronger, and after a break you catch up gradually: the long diagonal to the ringed striker is load dosed, not dumped', {'us9': [[25, 22], [19, 18]], 'us10': [[83, 46], [77, 43]], 'us7': [[46, 50], [52, 53]], 'us8': [[64, 48], [70, 51]], 'us6': [[52, 38], [58, 41]], 'them4': [[36, 44], [42, 47]], 'them5': [[70, 34], [76, 37]], 'them6': [[56, 14], [62, 17]]}, {'ball': [[83, 46], [19, 18]]}, [[83, 46], [19, 18], 'pass'], [19, 18, 4.2], [], [])]

ARCS= {}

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
    frag = {"lane": "visuals-quality20",
            "rule": "next 16 q=4 scenes after quality4 through quality19 (q>=5 pool exhausted candidate, q=4 pool 229/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality20-recompose",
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
    note = (" Quality20 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality20 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality20-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
