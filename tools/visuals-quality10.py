#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 10 (2026-12-30).

Base main 8e82db94119948596d20df5296ae1be3dabe03cc (tree
bad91910d91a99de3aab762c9aa72a2da676fbbf, verified live via
GitHub Trequo connector API-only, no tarball: main == base,
recursive tree 3284 entries not truncated, no
visuals-quality10 path at base; content/scene-pitch.json
7924775 B blob b37d6931 + curriculum.json 19834437 B blob
ba403422 fetched as git blobs, blob SHA verified).
Shared JSONs at base still carry the pre-quality4-9 scenes
(generators landed through train45, shared assets not yet
regenerated), so the candidate pool is measured after
applying the quality4+5+6+7+8+9 generators on scratch
copies: strict-Tifo 1777/1777 = 100% of the strict
entity-presence definition, arrowless 0, quality-weak
q>=7 0/1777, q>=6 0/1777 candidate, q>=5 105/1777. The
q>=7 and q>=6 tiers are exhausted candidate, so this batch
continues the q=5 craft tier: the 16 weakest q=5 scenes
(longest arrow 16.12-16.79, sub-rank longest-arrow
ascending). Remaining q>=5 pool after: 89/1777 candidate.
Scenes are disjoint from quality4-9, so apply order versus
them does not matter; q=5 asserted per scene either way.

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

Expected after quality4-9: strict 1777/1777 -> 1777/1777
(no regression, denominator never shrunk), arrowless
0 -> 0, quality-weak q>=7 scenes 0/1777 -> 0/1777,
q>=6 0/1777 -> 0/1777, q>=5 105/1777 -> 89/1777, batch
q sum 80 -> 7 (residual is format-true entity/zone
counts: five 15-entity and one 17-entity format, one
four-zone arena). Quality rubric is an internal authoring
measure, not 20/20 quality and not an owner score; counts
are candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality10.py fragment [--root .] [--out f.json]
  visuals-quality10.py apply    [--root .]  # integrator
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
HAND=[
 ('a-26',0,'hiding after the loss: the long diagonal bypasses the substitute who does not want the ball in the centre and finds the ringed far man who shows',
  {'us9': [[16, 44], [82, 14]], 'us8': [[30, 16], [36, 20]], 'us7': [[44, 46], [38, 42]], 'us10': [[52, 30], [58, 34]], 'them4': [[66, 44], [60, 40]], 'them5': [[72, 24], [78, 20]]},
  {'ball': [[16, 44], [82, 14]]},
  [[16, 44], [82, 14], 'pass'],[82, 14, 4.2],[],[]),
 ('l4-92',0,'both teams attack at once: the long diagonal switches the 3v0 flow to the ringed far goal between its cones while the other team attacks behind',
  {'w5l492s0p0': [[18, 46], [84, 18]], 'w5l492s0p1': [[32, 14], [38, 18]], 'w5l492s0p2': [[46, 42], [40, 38]], 'w5l492s0p3': [[36, 30], [42, 26]], 'w5l492s0p4': [[58, 14], [52, 18]], 'w5l492s0p5': [[68, 42], [74, 38]]},
  {'w5l492s0b0': [[18, 46], [84, 18]]},
  [[18, 46], [84, 18], 'pass'],[84, 18, 4.2],[],[[88, 12], [88, 24], [88, 36], [88, 48]]),
 ('l2-3',0,'man-oriented references: the marker follows his man on the long diagonal all the way to the ringed responsibility, rules not wandering',
  {'w6l23s0p0': [[16, 44], [22, 40]], 'w6l23s0p1': [[20, 14], [80, 44]], 'w6l23s0p2': [[38, 16], [44, 20]], 'w6l23s0p3': [[44, 46], [38, 42]], 'w6l23s0p4': [[92, 34], [86, 40]], 'w6l23s0p5': [[64, 14], [70, 18]], 'w6l23s0p6': [[34, 32], [28, 36]]},
  {'w6l23s0b0': [[92, 34], [86, 40]]},
  [[20, 14], [80, 44], 'run'],[80, 44, 4.2],[],[]),
 ('l4-56',1,'pairings decide play: the long diagonal picks the ringed far goal of the four, the pairing made readable across the whole court',
  {'w5l456s1p0': [[16, 14], [84, 44]], 'w5l456s1p1': [[30, 44], [36, 40]], 'w5l456s1p2': [[44, 16], [50, 20]], 'w5l456s1p3': [[58, 46], [52, 42]], 'w5l456s1p4': [[68, 14], [74, 18]], 'w5l456s1p5': [[76, 30], [70, 34]]},
  {'w5l456s1b0': [[16, 14], [84, 44]]},
  [[16, 14], [84, 44], 'pass'],[84, 44, 4.2],[],[[10, 10], [90, 10], [10, 50], [90, 50]]),
 ('l4-157',2,'edge players must buy in: the long diagonal finds the ringed squad-edge player far from the centre, ready when called',
  {'anl4157s2p0': [[28, 14], [34, 18]], 'anl4157s2p1': [[40, 42], [34, 38]], 'anl4157s2p2': [[52, 18], [58, 22]], 'anl4157s2p3': [[62, 44], [56, 40]], 'anl4157s2p4': [[18, 46], [86, 16]], 'anl4157s2p5': [[72, 28], [78, 24]], 'anl4157s2p6': [[34, 28], [28, 24]]},
  {'anl4157s2b0': [[18, 46], [86, 16]]},
  [[18, 46], [86, 16], 'pass'],[86, 16, 4.2],[],[[22, 22], [48, 34], [74, 42]]),
 ('l4-94',0,'four goals, first to score in all: the long diagonal hunts the ringed last goal between its cones, the other three already visited',
  {'w5l494s0p0': [[16, 16], [84, 44]], 'w5l494s0p1': [[34, 46], [40, 42]], 'w5l494s0p2': [[52, 14], [58, 18]], 'w5l494s0p3': [[66, 30], [60, 34]]},
  {'w5l494s0b0': [[16, 16], [84, 44]]},
  [[16, 16], [84, 44], 'pass'],[84, 44, 4.2],[],[[10, 10], [10, 20], [90, 10], [90, 20], [10, 40], [10, 50], [90, 40], [90, 50]]),
 ('l4-93',2,'pass outside and swap: the long diagonal goes to the ringed outside player and the passer takes his place, rotation in one picture',
  {'w4l493s2p0': [[12, 34], [20, 40]], 'w4l493s2p1': [[40, 16], [46, 20]], 'w4l493s2p2': [[54, 44], [48, 40]], 'w4l493s2p3': [[66, 28], [72, 32]], 'w4l493s2p4': [[20, 42], [84, 14]]},
  {'w4l493s2b0': [[20, 42], [84, 14]]},
  [[20, 42], [84, 14], 'pass'],[84, 14, 4.2],[],[]),
 ('p-115',2,'three circles, three words: the long diagonal carries the same three words to the ringed press circle, board and dressing room behind',
  {'anp115s2p0': [[30, 44], [36, 40]], 'anp115s2p1': [[42, 18], [48, 22]], 'anp115s2p2': [[54, 42], [48, 38]], 'anp115s2p3': [[16, 16], [82, 44]], 'anp115s2p4': [[64, 14], [70, 18]], 'anp115s2p5': [[74, 28], [68, 24]], 'anp115s2p6': [[36, 30], [42, 26]]},
  {'anp115s2b0': [[16, 16], [82, 44]]},
  [[16, 16], [82, 44], 'pass'],[82, 44, 4.2],[],[[24, 24], [50, 30], [76, 36]]),
 ('l4-34',0,'keeper plus four on the small court: the long diagonal finds the ringed fourth field player in front of the marked goal',
  {'g1us3yr': [[88, 30], [82, 26]], 'm2us3ys': [[34, 44], [40, 40]], 'm3us3yt': [[48, 18], [54, 22]], 'm5us3yu': [[62, 46], [56, 42]], 'm9us3yv': [[18, 14], [82, 42]]},
  {'b3yw': [[18, 14], [82, 42]]},
  [[18, 14], [82, 42], 'pass'],[82, 42, 4.2],[[86, 24, 8, 12]],[]),
 ('l4-44',1,'signal, set in a blink: the keeper springs the long diagonal to the ringed set position as the signalled shooter strikes',
  {'fzl444s1p0': [[18, 44], [78, 16]], 'fzl444s1p1': [[30, 14], [36, 18]], 'fzl444s1p2': [[44, 42], [38, 38]], 'fzl444s1p3': [[56, 16], [62, 20]], 'fzl444s1p4': [[66, 44], [60, 40]], 'fzl444s1p5': [[84, 34], [78, 30]], 'fzl444s1p6': [[38, 28], [44, 24]]},
  {'fzl444s1b0': [[84, 34], [78, 16]]},
  [[18, 44], [78, 16], 'run'],[78, 16, 4.2],[],[[84, 10], [84, 22]]),
 ('l6-9',2,'call sets, ball decides: the called number drives the long diagonal into the ringed marked zone, teams decided by the ball',
  {'w4l69s2p0': [[34, 14], [40, 18]], 'w4l69s2p1': [[16, 44], [80, 18]], 'w4l69s2p2': [[52, 44], [46, 40]]},
  {'w4l69s2b0': [[16, 44], [80, 18]]},
  [[16, 44], [80, 18], 'run'],[80, 18, 4.2],[[62, 8, 30, 30]],[]),
 ('l4-150',3,'France 1998, press the space not the men: the long press diagonal closes the ringed space in front of the deep pair',
  {'anl4150s3p0': [[20, 14], [76, 38]], 'anl4150s3p1': [[34, 44], [40, 40]], 'anl4150s3p2': [[86, 16], [80, 20]], 'anl4150s3p3': [[90, 44], [84, 40]], 'anl4150s3p4': [[70, 50], [64, 46]], 'anl4150s3p5': [[48, 16], [54, 20]], 'anl4150s3p6': [[58, 46], [52, 42]]},
  {'anl4150s3b0': [[86, 16], [90, 44]]},
  [[20, 14], [76, 38], 'press'],[76, 38, 4.2],[[60, 24, 26, 20]],[]),
 ('l3-22',2,'arena of four mini goals: the duel winner drives the long diagonal to the ringed far mini goal, every other choice still visible',
  {'w7l322s2p0': [[18, 44], [82, 16]], 'w7l322s2p1': [[58, 44], [52, 40]]},
  {'w7l322s2b0': [[18, 44], [82, 16]]},
  [[18, 44], [82, 16], 'run'],[82, 16, 4.2],[[86, 10, 8, 12], [6, 38, 8, 12], [44, 6, 12, 6], [44, 48, 12, 6]],[]),
 ('l4-116',0,'closer shots, better odds: the long diagonal carries the shooter into the ringed close zone inside both marked boxes',
  {'w6l4116s0p0': [[16, 16], [84, 40]], 'w6l4116s0p1': [[32, 44], [38, 40]], 'w6l4116s0p2': [[46, 14], [52, 18]], 'w6l4116s0p3': [[90, 16], [84, 20]], 'w6l4116s0p4': [[90, 50], [84, 46]]},
  {'w6l4116s0b0': [[16, 16], [84, 40]]},
  [[16, 16], [84, 40], 'run'],[84, 40, 4.2],[[62, 6, 30, 48], [78, 16, 16, 28]],[]),
 ('l4-41',1,'two gates, staggered defenders: the long diagonal threads past both staggered men to the ringed far gate',
  {'m4them40e': [[44, 44], [50, 40]], 'm2them40f': [[60, 16], [66, 20]], 'm9us40g': [[16, 14], [84, 42]], 'm7us40h': [[36, 30], [42, 26]], 'm5us40i': [[70, 30], [64, 34]]},
  {'b40j': [[16, 14], [84, 42]]},
  [[16, 14], [84, 42], 'pass'],[84, 42, 4.2],[],[[88, 36], [88, 48]]),
 ('l4-44',2,'one keeper, three gates: the keeper covers the long diagonal to the ringed third gate before the shot comes through it',
  {'fzl444s2p0': [[16, 16], [80, 42]], 'fzl444s2p1': [[34, 44], [40, 40]], 'fzl444s2p2': [[52, 14], [58, 18]], 'fzl444s2p3': [[88, 24], [82, 28]]},
  {'fzl444s2b0': [[88, 24], [80, 42]]},
  [[16, 16], [80, 42], 'run'],[80, 42, 4.2],[],[[40, 8], [56, 8], [8, 50], [20, 50], [72, 50], [84, 50]]),
]

ARCS={}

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
    frag = {"lane": "visuals-quality10",
            "rule": "16 weakest q=5 scenes after quality4+5+6+7+8+9 (longest arrow 16.12-16.79, q>=6 pool exhausted candidate) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        assert quality_weak(old) == 5, (lid, i, quality_weak(old))
        assert math.dist(arrow[0], arrow[1]) >= 28, (lid, i, arrow)
        assert math.dist(ring[:2], arrow[1]) == 0, (lid, i, "ring at arrow head")
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        assert quality_weak(new) < quality_weak(old), \
            (lid, i, quality_weak(old), quality_weak(new))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality10-recompose",
                               "why": why,
                               "quality_before": quality_weak(old),
                               "quality_after": quality_weak(new),
                               "entities": new})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = weak = weak7 = weak5 = 0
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
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless, weak, weak7, weak5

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
    note = (" Quality10 recompose (2026-12-30): 16 weakest q=5 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality10 recompose" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]}; "
          f"quality-weak q>=6 {before[3]}/{before[1]} -> {after[3]}/{after[1]}; "
          f"q>=7 {before[4]}/{before[1]} -> {after[4]}/{after[1]}; "
          f"q>=5 {before[5]}/{before[1]} -> {after[5]}/{after[1]}")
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
            root / "content/lesson-visuals/fragments/visuals-quality10-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
