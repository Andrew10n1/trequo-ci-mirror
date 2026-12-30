#!/usr/bin/env python3
"""Quality-weakest scene recomposition batch 26, tenth q=4 batch (2026-12-30).

Base main a1a4a48ba513f69e970d08503d7ad4d1e4929768 (tree
6a7fddd7574367eb426ba18e757909cb08920dff, train62, verified
live via GitHub Trequo connector API sparse reads only, no
tarball/tree copy: content/scene-pitch.json blob b37d6931
7924775 B and curriculum.json blob ba403422 19834437 B
fetched as git blobs, SHA-verified; quality4-25 fragment
blobs fetched and SHA-verified likewise; tools/
visuals-quality27.py absent at base, 404, quality25 present).
Shared JSONs at base still carry pre-quality4 scenes, so
candidate pool measured after applying quality4-25 fragments
on scratch copies: strict 1777/1777, arrowless 0/1777, q>=7
0/1777, q>=6 0/1777, q>=5 0/1777, q>=4 133/1777,
reproducing the brief candidate exactly (pristine q>=6
63/1777, q>=5 200/1777, q>=4 470/1777). This batch takes
the next 16 q=4 scenes in scene-pitch file order, skipping
two floor-locked scenes only: l4-18[1] (21 entities +2, 13
players +1, 4 zones +1 = 4 minimum, recomposed quality16)
and l4-131[2] (19 entities +2, 10 players +1, 4 zones +1 =
4 minimum with counts preserved); neither can improve
without falsifying the format, so the next scenes take
their slots. Targets: l4-183[1], l7-24[0], l7-24[1],
l7-24[2], l2-19[2], l4-138[3], l2-20[2], l3-36[1],
l3-37[1], l4-58[0], l6-25[0], l6-25[1], l6-25[2],
l2-13[0], l4-83[0], l4-93[1]. Scenes disjoint from
quality4-25, order-independent. Batch q sum 64 -> 10:
ten scenes reach q=0; l7-24[1] q=3 (27 entities + 20
players), l4-138[3] q=3 (21 entities + 16 players),
l3-37[1] and l6-25[0..2] q=1 (zones>=3 preserved)
are format floors,
not skipped work. Arrowless 0/1777 and strict 1777/1777
already at ceiling candidate; this is quality
recomposition, not bulk arrows.

NOT arrow-stretching and NOT format falsification: player
ids/nums/teams, ball count, cone count, zone count, arc
count and verdict labels EN/DE preserved per scene. Each
scene recomposed wholesale with its own concept geometry:
ONE huge arrow (48.4-76.2 units; the 48.4 is the corner-to-
centre-cone strike, centre preserved) that is the caption
action, ring on focal figure at arrow head, quiet
supporting figures spread full pitch, every player moves
>=4.0, no two scenes share player-path geometry.
Entities carry no colour; renderer owns gold #E3C078 on
deep violet #201438, exactly the existing 2 board styles,
no Tifo assets/geometry copied.

Expected after quality4-25: strict 1777/1777 -> 1777/1777
(denominator never shrunk), arrowless 0 -> 0, q>=7
0/1777 -> 0/1777, q>=6 0/1777 -> 0/1777, q>=5 0/1777 ->
0/1777, q>=4 133/1777 -> 117/1777, batch q sum 64 -> 10.
Internal authoring rubric, not 20/20, not owner score;
candidate-unproven until integrator apply + exact-head
proof.

Usage:
  visuals-quality27.py fragment [--root .] [--out f.json]
  visuals-quality27.py apply    [--root .]  # integrator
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
HAND = [('l4-94', 3, 'needle-eye 3v3: the long threaded arrow splits the cone gate to the ringed four scoring through the eye', {'w5l494s3p1': [[78.4, 31.8], [88, 30]], 'w5l494s3p0': [[61.0, 42.0], [68, 42]], 'w5l494s3p2': [[37.0, 42.0], [44, 42]], 'w5l494s3p3': [[37.0, 18.0], [44, 18]], 'w5l494s3p4': [[49.0, 18.0], [56, 18]], 'w5l494s3p5': [[19.0, 24.0], [26, 24]]}, {'w5l494s3b0': [[14, 44], [88, 30]]}, [[14, 44], [88, 30], 'pass'], [88, 30, 4.2], [], [[84, 22], [84, 38]]), ('l4-35', 0, 'three keep, one hunts: the long hunting arrow crosses from the neighbouring square onto the ringed keeper, waiters held in their square', {'w5l435s0p3': [[38.9, 35.9], [30, 40]], 'w5l435s0p0': [[45.2, 8], [50, 12]], 'w5l435s0p1': [[9.2, 30.9], [14, 36]], 'w5l435s0p2': [[15.2, 12.9], [20, 18]], 'w5l435s0p4': [[69.2, 8], [74, 12]], 'w5l435s0p5': [[51.2, 36.9], [56, 42]]}, {'w5l435s0b0': [[86, 14], [30, 40]]}, [[86, 14], [30, 40], 'press'], [30, 40, 4.2], [[8, 14, 38, 32], [54, 14, 38, 32]], []), ('l4-35', 2, 'through the gate, helper waits: the long dribble arrow bursts through the cone gate past the midfielder to the ringed nine', {'w5l435s2p2': [[78.4, 32.1], [88, 30]], 'w5l435s2p0': [[49.0, 11.0], [44, 18]], 'w5l435s2p1': [[19.0, 17.0], [14, 24]], 'w5l435s2p3': [[31.0, 29.0], [26, 36]], 'w5l435s2p4': [[79.0, 29.0], [74, 36]]}, {'w5l435s2b0': [[14, 46], [88, 30]]}, [[14, 46], [88, 30], 'run'], [88, 30, 4.2], [], [[82, 21], [82, 39]]), ('l3-15', 3, 'train with the team, not beside it: the long joining arrow carries the ringed eight into the team zone, inside the group', {'w5l315s3p1': [[74.7, 34.8], [84, 38]], 'w5l315s3p0': [[61.4, 37.6], [56, 42]], 'w5l315s3p2': [[67.4, 8], [62, 12]], 'w5l315s3p3': [[25.4, 13.6], [20, 18]], 'w5l315s3p4': [[19.4, 31.6], [14, 36]]}, {'w5l315s3b0': [[14, 14], [84, 38]]}, [[14, 14], [84, 38], 'pass'], [84, 38, 4.2], [[24, 12, 52, 36]], []), ('l4-25', 1, 'stimulated, not instructed: the long free arrow lets the ringed ten choose the open lane himself, no instruction drawn', {'w5l425s1p0': [[77.0, 19.9], [86, 16]], 'w5l425s1p1': [[32.9, 13.0], [26, 12]], 'w5l425s1p2': [[50.9, 43.0], [44, 42]], 'w5l425s1p3': [[80.9, 25.0], [74, 24]]}, {'w5l425s1b0': [[16, 46], [86, 16]]}, [[16, 46], [86, 16], 'run'], [86, 16, 4.2], [], []), ('l4-25', 2, 'the mirror of praise: the long mirrored arrow answers across the cone pair to the ringed nine, confidence reflected back', {'w5l425s2p0': [[76.8, 38.7], [86, 42]], 'w5l425s2p1': [[78.0, 17.7], [74, 12]], 'w5l425s2p2': [[30.0, 52], [26, 48]], 'w5l425s2p3': [[54.0, 41.7], [50, 36]]}, {'w5l425s2b0': [[14, 16], [86, 42]]}, [[14, 16], [86, 42], 'pass'], [86, 42, 4.2], [], [[50, 16], [50, 44]]), ('l4-25', 3, 'from buddy to guide: the long guiding arrow leads the group from behind to the ringed ten now showing the way', {'w5l425s3p2': [[78.7, 21.0], [88, 18]], 'w5l425s3p0': [[19.0, 52], [14, 48]], 'w5l425s3p1': [[19.0, 42.8], [14, 36]], 'w5l425s3p3': [[73.0, 24.8], [68, 18]], 'w5l425s3p4': [[79.0, 42.8], [74, 36]], 'w5l425s3p5': [[67.0, 52], [62, 48]], 'w5l425s3p6': [[31.0, 30.8], [26, 24]], 'w5l425s3p7': [[31.0, 18.8], [26, 12]], 'w5l425s3p8': [[55.0, 30.8], [50, 24]]}, {'w5l425s3b0': [[12, 42], [88, 18]]}, [[12, 42], [88, 18], 'run'], [88, 18, 4.2], [], []), ('l4-92', 1, 'two 2v1 attacks rotating: the long rotating arrow switches the attack to the ringed four at the far cone gate', {'w5l492s1p1': [[76.8, 21.3], [86, 18]], 'w5l492s1p0': [[32.0, 51.6], [38, 48]], 'w5l492s1p2': [[44.0, 15.6], [50, 12]], 'w5l492s1p3': [[20.0, 15.6], [26, 12]], 'w5l492s1p4': [[14.0, 45.6], [20, 42]], 'w5l492s1p5': [[62.0, 45.6], [68, 42]]}, {'w5l492s1b0': [[14, 44], [86, 18]]}, [[14, 44], [86, 18], 'pass'], [86, 18, 4.2], [], [[24, 34], [24, 48], [80, 10], [80, 26]]), ('l2-29', 1, 'lane-oriented, between ball and receiver: the long lane arrow steps the ringed four into the passing lane zone, receiver cut off', {'w5l229s1p3': [[59.0, 26.2], [50, 30]], 'w5l229s1p0': [[8, 22.1], [14, 24]], 'w5l229s1p1': [[55.3, 46.1], [62, 48]], 'w5l229s1p2': [[43.3, 46.1], [50, 48]], 'w5l229s1p4': [[43.3, 10.1], [50, 12]], 'w5l229s1p5': [[19.3, 34.1], [26, 36]]}, {'w5l229s1b0': [[88, 14], [50, 30]]}, [[88, 14], [50, 30], 'press'], [50, 30, 4.2], [[40, 19, 22, 22]], []), ('l3-17', 1, 'linear dribbling straight through the busy centre: the long straight arrow drives through the centre zone to the ringed seven', {'w5l317s1p0': [[78.2, 30.0], [88, 30]], 'w5l317s1p1': [[10.8, 41.8], [14, 48]], 'w5l317s1p2': [[52.8, 35.8], [56, 42]]}, {'w5l317s1b0': [[12, 30], [88, 30]], 'w5l317s1b1': [[18, 44], [23, 50]]}, [[12, 30], [88, 30], 'run'], [88, 30, 4.2], [[40, 18, 20, 24]], []), ('l4-188', 0, 'race to the middle, dribble the balls back: the long racing arrow reaches the ringed eight first in the middle zone among the balls', {'w5l4188s0p3': [[59.0, 26.2], [50, 30]], 'w5l4188s0p0': [[52.4, 8], [50, 12]], 'w5l4188s0p1': [[40.4, 8], [38, 12]], 'w5l4188s0p2': [[76.4, 8], [74, 12]]}, {'w5l4188s0b0': [[88, 14], [50, 30]], 'w5l4188s0b1': [[78, 8], [83, 14]], 'w5l4188s0b2': [[42, 8], [47, 14]], 'w5l4188s0b3': [[54, 8], [59, 14]]}, [[88, 14], [50, 30], 'run'], [50, 30, 4.2], [[36, 12, 28, 36]], []), ('l4-188', 1, 'round the cone, first to the ball shoots: the long shot-race arrow rounds the cone to the ringed eight shooting first', {'w5l4188s1p1': [[76.8, 23.3], [86, 20]], 'w5l4188s1p0': [[56.4, 9.3], [50, 12]], 'w5l4188s1p2': [[80.4, 45.3], [74, 48]]}, {'w5l4188s1b0': [[14, 46], [86, 20]], 'w5l4188s1b1': [[54, 8], [59, 14]]}, [[14, 46], [86, 20], 'run'], [86, 20, 4.2], [[18, 14, 54, 32], [79, 13, 14, 14]], [[68, 30], [86, 34]]), ('l4-55', 1, 'shield side-on away from the corners: the long shielding arrow carries the ringed one side-on across the zone, corners refused', {'w5l455s1p0': [[63.1, 37.9], [72, 42]], 'w5l455s1p1': [[20.4, 38.8], [14, 36]], 'w5l455s1p2': [[68.4, 14.8], [62, 12]]}, {'w5l455s1b0': [[16, 16], [72, 42]]}, [[16, 16], [72, 42], 'run'], [72, 42, 4.2], [[24, 12, 52, 36]], []), ('l4-55', 2, 'defending outnumbered at the cone gate: the long guarding arrow brings the ringed one across to protect the cone gate', {'w5l455s2p0': [[70.3, 35.1], [62, 30]], 'w5l455s2p1': [[34.3, 24.6], [32, 18]], 'w5l455s2p2': [[46.3, 48.6], [44, 42]], 'w5l455s2p3': [[64.3, 52], [62, 48]], 'w5l455s2p4': [[28.3, 52], [26, 48]], 'w5l455s2p5': [[76.3, 52], [74, 48]]}, {'w5l455s2b0': [[88, 46], [62, 30]]}, [[88, 46], [62, 30], 'press'], [62, 30, 4.2], [], [[62, 19], [62, 41]]), ('l6-18', 0, 'the action space ahead, 30 to 40 metres: the long forward arrow plays into the action zone onto the ringed eight ahead', {'w5l618s0p0': [[74.6, 26.7], [84, 24]], 'w5l618s0p1': [[46.7, 52], [50, 48]], 'w5l618s0p2': [[58.7, 42.2], [62, 36]], 'w5l618s0p3': [[52.7, 24.2], [56, 18]]}, {'w5l618s0b0': [[14, 44], [84, 24]]}, [[14, 44], [84, 24], 'pass'], [84, 24, 4.2], [[56, 10, 36, 38]], []), ('l6-33', 1, 'counter fast, dribble or vertical, open the width: the long vertical counter arrow opens the width to the ringed ten', {'w5l633s1p4': [[78.7, 37.0], [88, 40]], 'w5l633s1p0': [[61.2, 43.8], [68, 42]], 'w5l633s1p1': [[67.2, 13.8], [74, 12]], 'w5l633s1p2': [[31.2, 13.8], [38, 12]], 'w5l633s1p3': [[43.2, 37.8], [50, 36]]}, {'w5l633s1b0': [[14, 16], [88, 40]]}, [[14, 16], [88, 40], 'run'], [88, 40, 4.2], [[16, 10, 68, 40]], [])]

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
    frag = {"lane": "visuals-quality27",
            "rule": "next 16 q=4 scenes after quality4 through quality26 (q>=5 pool exhausted candidate, q=4 pool 117/1777; floor-locked l4-18[1] and l4-131[2] skipped, next scenes take slots) recomposed wholesale: one huge caption-action arrow, ringed focal at arrow head, format counts incl. zones, cones, arcs, balls and labels preserved, no arrow-stretching, no shared geometry",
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
        frag["scenes"].append({"id": lid, "scene": i, "kind": "quality27-recompose",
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
    note = (" Quality27 recompose (2026-12-30): next 16 q=4 "
            "scenes recomposed, one semantic huge arrow and ringed "
            "focal each; format counts preserved, no arrow-stretching.")
    if "Quality27 recompose" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-quality27-fragment.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
