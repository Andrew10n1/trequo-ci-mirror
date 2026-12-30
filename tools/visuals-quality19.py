#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 19, third q=4 batch (2026-12-30).

Base main 304417682aa1ebfac27373828fec9e6b399bdf0c (tree
f03e20e2e3fcc874484b60b7c81626c317231573, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3330 entries not truncated, no
visuals-quality19 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified;
quality4-18 generator blobs fetched and SHA-verified
likewise).
Shared JSONs at base still carry the pre-quality4-18 scenes
(generators landed, shared assets not yet regenerated), so
the candidate pool is measured after applying the quality4
through quality18 generators on scratch copies: strict-Tifo
1777/1777 = 100% of the strict entity-presence definition,
arrowless 0, quality-weak q>=7 0/1777, q>=6 0/1777,
q>=5 0/1777 candidate, q=4 245/1777. This batch takes the
next 16 q=4 scenes in scene-pitch file order (l5-1[3],
f-05[2], l4-66[0], l4-163[2], l4-164[2], f-01[0], f-04[0],
a-14[1], a-49[0], p-75[1], p-76[0], p-76[1], p-77[0],
p-78[0], p-79[0], p-111[0]).
Scenes are disjoint from quality4-18, so apply order versus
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

Expected after quality4-18: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 0/1777 -> 0/1777,
q>=4 245/1777 -> 229/1777, batch q sum 64 -> 0.
Quality rubric is an internal authoring measure, not
20/20 quality and not an owner score; counts are
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality19.py fragment [--root .] [--out f.json]
  visuals-quality19.py apply    [--root .]  # integrator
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
HAND= [('l5-1', 3, 'the catchphrase travels the full width of the pitch to the ringed striker: one shared sentence every player can carry into any match', {'us9': [[78, 35], [86, 30]], 'us11': [[28, 12], [33, 15]], 'us7': [[46, 45], [42, 49]], 'us10': [[14, 30], [20, 26]], 'them4': [[60, 17], [66, 15]], 'them5': [[67, 52], [62, 49]]}, {'ball': [[14, 30], [86, 30]]}, [[14, 30], [86, 30], 'pass'], [86, 30, 4.2], [], []), ('f-05', 2, 'receiving body shape on Sunday: the long diagonal arrives into the ringed zone where the striker opens his body to see pitch and goal at once', {'us6': [[16, 46], [22, 42]], 'us8': [[47, 43], [43, 47]], 'us10': [[56, 20], [62, 18]], 'us9': [[74, 23], [82, 18]], 'them9': [[68, 50], [63, 47]], 'them4': [[63, 35], [67, 40]]}, {'ball': [[16, 46], [82, 18]]}, [[16, 46], [82, 18], 'pass'], [82, 18, 4.2], [[70, 8, 24, 20]], []), ('l4-66', 0, 'fair comparison means equal starting conditions: the contest pass crosses the whole pitch to the ringed winger, same chance for everyone', {'us9': [[57, 18], [63, 16]], 'us10': [[84, 14], [78, 18]], 'us8': [[69, 48], [64, 45]], 'us7': [[26, 41], [18, 46]], 'them4': [[34, 53], [38, 48]], 'them5': [[64, 33], [58, 35]], 'them6': [[30, 38], [33, 33]]}, {'ball': [[84, 14], [18, 46]]}, [[84, 14], [18, 46], 'pass'], [18, 46, 4.2], [], []), ('l4-163', 2, 'half pitch, our way: the press travels the long diagonal onto the ringed opponent, suffocating him with organisation in extra work', {'us9': [[70, 51], [65, 48]], 'us10': [[35, 51], [39, 46]], 'us7': [[65, 36], [59, 38]], 'us6': [[84, 46], [78, 42]], 'them4': [[26, 19], [18, 14]], 'them5': [[26, 36], [29, 31]], 'them6': [[52, 26], [49, 20]]}, {'ball': [[24, 10], [29, 6]]}, [[84, 46], [18, 14], 'press'], [18, 14, 4.2], [], []), ('l4-164', 2, 'the cutback beats the hopeful cross: from the byline the ball is pulled back on the long diagonal to the ringed ten arriving at the edge', {'us7': [[86, 12], [80, 16]], 'us10': [[46, 33], [38, 38]], 'us9': [[36, 54], [40, 49]], 'us8': [[66, 34], [60, 36]], 'them2': [[53, 29], [56, 24]], 'them4': [[28, 13], [25, 19]], 'them1': [[60, 18], [65, 21]]}, {'ball': [[86, 12], [38, 38]]}, [[86, 12], [38, 38], 'pass'], [38, 38, 4.2], [], []), ('f-01', 0, 'first look at the pitch on Tuesday: one lever at the bottleneck, the long diagonal to the ringed striker is the single change that matters', {'us6': [[16, 14], [22, 18]], 'us8': [[62, 32], [56, 34]], 'us10': [[28, 37], [31, 32]], 'us9': [[72, 39], [80, 44]], 'them6': [[47, 44], [44, 38]], 'them8': [[56, 16], [61, 19]]}, {'ball': [[16, 14], [80, 44]]}, [[16, 14], [80, 44], 'pass'], [80, 44, 4.2], [], []), ('f-04', 0, 'names instead of numbers in the first small game: the pass travels back across the full width to the ringed six who is called by name', {'us6': [[24, 35], [16, 30]], 'us8': [[50, 30], [53, 25]], 'us10': [[84, 30], [78, 26]], 'us9': [[30, 14], [27, 8]], 'them6': [[57, 19], [62, 22]], 'them8': [[69, 49], [65, 45]]}, {'ball': [[84, 30], [16, 30]]}, [[84, 30], [16, 30], 'pass'], [16, 30, 4.2], [], []), ('a-14', 1, 'the day after the match regeneration is training: the calm long diagonal to the ringed winger keeps rhythm without adding load', {'us6': [[18, 44], [24, 40]], 'us8': [[51, 28], [48, 22]], 'us10': [[31, 12], [36, 15]], 'us9': [[76, 21], [84, 16]], 'them9': [[44, 45], [40, 49]], 'them7': [[58, 17], [64, 15]], 'them11': [[70, 52], [65, 49]]}, {'ball': [[18, 44], [84, 16]]}, [[18, 44], [84, 16], 'pass'], [84, 16, 4.2], [], []), ('a-49', 0, 'feedback while the moment is alive: the message travels the long diagonal back to the ringed six immediately, one concrete thing only', {'us6': [[28, 23], [20, 18]], 'us8': [[45, 43], [50, 46]], 'us10': [[82, 46], [76, 42]], 'us9': [[59, 20], [55, 24]], 'them6': [[66, 50], [72, 48]], 'them8': [[66, 35], [61, 32]]}, {'ball': [[82, 46], [20, 18]]}, [[82, 46], [20, 18], 'pass'], [20, 18, 4.2], [], []), ('p-75', 1, 'October English week, data says ease off: the long diagonal to the ringed striker replaces load with clarity, plan yielding to evidence', {'us6': [[14, 18], [20, 22]], 'us8': [[46, 46], [42, 50]], 'us10': [[60, 18], [66, 16]], 'us9': [[70, 43], [78, 48]], 'them9': [[62, 33], [57, 30]], 'them7': [[28, 38], [32, 43]], 'them11': [[29, 12], [23, 14]]}, {'ball': [[14, 18], [78, 48]]}, [[14, 18], [78, 48], 'pass'], [78, 48, 4.2], [], []), ('p-76', 0, 'Monday after the match, recovery first: the ball returns on the long diagonal to the ringed six and the two-game week starts by restoring', {'us6': [[30, 39], [22, 44]], 'us8': [[56, 16], [62, 14]], 'us10': [[86, 18], [80, 22]], 'us9': [[68, 51], [63, 48]], 'them9': [[38, 51], [42, 46]], 'them7': [[63, 36], [57, 38]], 'them11': [[30, 15], [33, 10]]}, {'ball': [[86, 18], [22, 44]]}, [[86, 18], [22, 44], 'pass'], [22, 44, 4.2], [], []), ('p-76', 1, 'Tuesday activation should wake, not tire: the rising diagonal to the ringed striker is sharp and short on load, freshness the whole point', {'us6': [[69, 49], [64, 46]], 'us8': [[16, 30], [22, 26]], 'us10': [[34, 54], [38, 49]], 'us9': [[76, 19], [84, 14]], 'them6': [[64, 34], [58, 36]], 'them8': [[30, 34], [33, 29]]}, {'ball': [[16, 30], [84, 14]]}, [[16, 30], [84, 14], 'pass'], [84, 14, 4.2], [], []), ('p-77', 0, 'Monday recovery starts the Saturday week: the long diagonal back to the ringed six sets the rhythm before any hard work is planned', {'us6': [[26, 23], [18, 18]], 'us8': [[35, 52], [39, 47]], 'us10': [[84, 42], [78, 38]], 'us9': [[65, 32], [59, 34]], 'them9': [[26, 37], [29, 32]], 'them7': [[52, 27], [49, 21]], 'them11': [[32, 16], [37, 19]]}, {'ball': [[84, 42], [18, 18]]}, [[84, 42], [18, 18], 'pass'], [18, 18, 4.2], [], []), ('p-78', 0, 'third English week, cut the load: what remains is the one long diagonal to the ringed winger, everything expendable stripped away', {'us6': [[20, 48], [26, 44]], 'us8': [[66, 35], [60, 37]], 'us10': [[27, 35], [30, 30]], 'us9': [[78, 25], [86, 20]], 'them9': [[53, 30], [50, 24]], 'them7': [[28, 14], [33, 17]], 'them11': [[46, 42], [42, 46]]}, {'ball': [[20, 48], [86, 20]]}, [[20, 48], [86, 20], 'pass'], [86, 20, 4.2], [], []), ('p-79', 0, 'recovery needs content, not hope: the planned long diagonal to the ringed six is regeneration with a task, not lying on a bench guessing', {'us6': [[22, 37], [14, 42]], 'us8': [[28, 38], [31, 33]], 'us10': [[86, 30], [80, 26]], 'us9': [[54, 28], [51, 22]], 'them9': [[29, 12], [34, 15]], 'them7': [[47, 45], [43, 49]], 'them11': [[68, 52], [74, 50]]}, {'ball': [[86, 30], [14, 42]]}, [[86, 30], [14, 42], 'pass'], [14, 42, 4.2], [], []), ('p-111', 0, 'the question returns thinking to the team: in video analysis the long diagonal to the ringed striker is the answer players find themselves', {'us6': [[18, 16], [24, 20]], 'us8': [[50, 26], [47, 20]], 'us10': [[48, 43], [53, 46]], 'us9': [[74, 37], [82, 42]], 'them6': [[69, 50], [65, 46]], 'them8': [[34, 50], [40, 48]]}, {'ball': [[18, 16], [82, 42]]}, [[18, 16], [82, 42], 'pass'], [82, 42, 4.2], [], [])]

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
    frag = {"lane": "visuals-quality19",
            "rule": "next 16 q=4 scenes after quality4 through quality18 (q>=5 pool exhausted candidate, q=4 pool 245/1777) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality19-recompose",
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
    note = (" Quality19 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality19 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality19-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
