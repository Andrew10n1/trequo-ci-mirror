#!/usr/bin/env python3
"""Concept-scene redesign batch 5 (2026-12-30).

Base main dcbec33b: strict-Tifo 1738/1777 = 97.8%,
arrowless 24 (verified live on exact-head scene-pitch.json
7946337 B + curriculum.json 19775616 B, tree f8428f6e).
Batches 1-4 (64 scenes) have landed inside that 1738; this
lane redesigns ALL remaining 24 arrowless concept scenes,
disjoint from the ready queue (ui-redesign + proof at
authoring; visuals refill-claim held by refill-coord-dcbe).
Fragments only: zero shared-file edits in this patch.
Classification of the 24: 15 arrow-only with ball, 5
arrow+ring with ball (l5-5, p-11, l4-126 x3), 4 ball-less
(l2-22, l2-23, l4-18, l3-16) - ball-less scenes stay
ball-less, no fabricated ball; l4-18 keeps its four stage
format boxes, l2-23 its two organised bands, l3-16 its
hall zone and five-link chain.
NOT bulk arrows: the templated generic ball-travel
composition is replaced wholesale per scene with Tifo
exhibit grammar, own geometry: pitch is the screen, one
ringed focal figure, one huge arrow that IS the concept
action (star into the united room, leader setting
direction, calm carried back, blame shared, one decider,
decision after opinions, number to action, culture held,
listen first, exit with written notice, criteria before
watching, own goals, ladder climbed, chain held), quiet
supporting figures as audience/block, verdict labels
preserved EN/DE, zone only where the concept is a
room/station/boundary/target/format. Entities carry no
colour; renderer owns gold #E3C078 on deep violet #201438,
exactly the existing 2 board styles, no Tifo
assets/likenesses. Player ids/nums/teams and verdict
labels are preserved; only composition/paths/arrow/ring/
zone change. Every player moves >=4.0 units.

Expected on base: strict 1738/1777 = 97.8% ->
1762/1777 = 99.2%, arrowless 24 -> 0. Denominator 1777
never shrunk. Strict entity-presence is not 20/20 quality;
the remaining 15/1777 strict failures have arrows and fail
ring/zone/verdict - a different lane, not bulk arrows.

Usage:
  visuals-concept-redesign5.py fragment [--root .] [--out f.json]
  visuals-concept-redesign5.py apply    [--root .]  # integrator
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), idempotent, prints before/after.
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, why, paths{entity:[[x,y],[x,y]]}, ball, arrow, ring, zones
HAND = [
 ('p-17',2,'star culture team united: the star is brought from isolation straight into the united team room, ringed inside it instead of orbiting outside',
  {'us9': [[16, 30], [76, 30]], 'us6': [[28, 8], [32, 8]], 'us8': [[50, 8], [54, 8]], 'us10': [[72, 8], [68, 8]], 'them9': [[88, 12], [84, 12]], 'them7': [[12, 48], [16, 48]], 'them11': [[28, 52], [32, 52]]},
  [[16, 30], [76, 30]],[[16, 30], [76, 30], 'run'],[76, 30, 4.2],[[64, 20, 24, 20]]),
 ('p-20',1,'leader gives direction: focal leads the long diagonal to the direction plaque, the others follow behind the line he sets',
  {'us10': [[18, 46], [74, 16]], 'us9': [[50, 52], [54, 52]], 'us7': [[72, 52], [68, 52]], 'us11': [[88, 48], [84, 48]], 'them4': [[12, 30], [16, 30]], 'them5': [[88, 30], [84, 30]], 'them6': [[12, 12], [16, 12]]},
  [[18, 46], [74, 16]],[[18, 46], [74, 16], 'run'],[74, 16, 4.2],[[62, 6, 26, 20]]),
 ('p-102',0,'trailing dressing room steadied: focal returns from the scoreboard end into the steady room, calm carried back to the group',
  {'us6': [[84, 14], [38, 42]], 'us4': [[72, 52], [68, 52]], 'us5': [[88, 48], [84, 48]], 'us9': [[12, 30], [16, 30]], 'them9': [[88, 30], [84, 30]], 'them7': [[12, 12], [16, 12]], 'them11': [[28, 8], [32, 8]]},
  [[84, 14], [38, 42]],[[84, 14], [38, 42], 'run'],[38, 42, 4.2],[[26, 32, 24, 20]]),
 ('p-102',1,'blame becomes shared response: focal crosses from the blame corner to the shared response zone, nobody left holding it alone',
  {'us8': [[20, 14], [72, 44]], 'us6': [[72, 8], [68, 8]], 'us10': [[88, 12], [84, 12]], 'us9': [[12, 48], [16, 48]], 'them9': [[28, 52], [32, 52]], 'them7': [[50, 52], [54, 52]], 'them11': [[88, 48], [84, 48]]},
  [[20, 14], [72, 44]],[[20, 14], [72, 44], 'run'],[72, 44, 4.2],[[60, 34, 26, 20]]),
 ('p-19',1,'who decides finally: one focal figure steps to the decision plaque while every other opinion stays at the edges',
  {'us10': [[16, 44], [70, 18]], 'us4': [[88, 12], [84, 12]], 'us5': [[28, 52], [32, 52]], 'us6': [[50, 52], [54, 52]], 'us8': [[72, 52], [68, 52]], 'us9': [[88, 48], [84, 48]], 'them6': [[12, 30], [16, 30]], 'them9': [[88, 30], [84, 30]]},
  [[16, 44], [70, 18]],[[16, 44], [70, 18], 'run'],[70, 18, 4.2],[[58, 8, 26, 20]]),
 ('p-72',0,'many opinions no decision: focal leaves the opinion crowd on one straight line into the decision zone, meeting ends with a call',
  {'us6': [[24, 30], [82, 30]], 'us4': [[28, 52], [32, 52]], 'us5': [[50, 52], [54, 52]], 'us8': [[72, 52], [68, 52]], 'us9': [[88, 48], [84, 48]], 'us10': [[12, 12], [16, 12]], 'them6': [[28, 8], [32, 8]], 'them9': [[50, 8], [54, 8]]},
  [[24, 30], [82, 30]],[[24, 30], [82, 30], 'run'],[82, 30, 4.2],[[70, 20, 24, 20]]),
 ('p-100',1,'right number clear action: focal carries the number down to the action zone so the staff see what to do, not just the figure',
  {'us10': [[18, 16], [76, 42]], 'us9': [[72, 8], [68, 8]], 'us7': [[88, 12], [84, 12]], 'us8': [[12, 48], [16, 48]], 'us6': [[28, 52], [32, 52]], 'them4': [[50, 52], [54, 52]], 'them5': [[88, 48], [84, 48]], 'them6': [[12, 30], [16, 30]]},
  [[18, 16], [76, 42]],[[18, 16], [76, 42], 'run'],[76, 42, 4.2],[[64, 32, 26, 20]]),
 ('p-108',2,'lost culture held: after the defeat focal walks back up to the culture zone, standards held when the result went',
  {'us9': [[84, 46], [36, 20]], 'us4': [[12, 12], [16, 12]], 'us5': [[28, 8], [32, 8]], 'us6': [[50, 8], [54, 8]], 'us8': [[72, 8], [68, 8]], 'us10': [[88, 12], [84, 12]], 'them9': [[12, 48], [16, 48]], 'them6': [[28, 52], [32, 52]]},
  [[84, 46], [36, 20]],[[84, 46], [36, 20], 'run'],[36, 20, 4.2],[[24, 10, 26, 20]]),
 ('p-05',2,'listen before answering: focal comes down to the listening zone first, answer only after the fan has been heard',
  {'us8': [[78, 16], [34, 44]], 'us4': [[12, 30], [16, 30]], 'us5': [[88, 30], [84, 30]], 'us6': [[12, 12], [16, 12]], 'us9': [[28, 8], [32, 8]], 'us10': [[50, 8], [54, 8]], 'them6': [[12, 48], [16, 48]], 'them9': [[50, 52], [54, 52]]},
  [[78, 16], [34, 44]],[[78, 16], [34, 44], 'run'],[34, 44, 4.2],[[22, 34, 26, 20]]),
 ('l4-65',0,'role model talked through: focal takes the conversation to the role model station, short talk instead of a lecture',
  {'us10': [[20, 42], [74, 18]], 'us4': [[28, 8], [32, 8]], 'us5': [[50, 8], [54, 8]], 'us6': [[88, 12], [84, 12]], 'us8': [[50, 52], [54, 52]], 'us9': [[72, 52], [68, 52]], 'them6': [[88, 48], [84, 48]], 'them9': [[12, 30], [16, 30]]},
  [[20, 42], [74, 18]],[[20, 42], [74, 18], 'run'],[74, 18, 4.2],[[62, 8, 26, 20]]),
 ('l4-110',2,'leaving needs written notice: the leaving player is walked out to the exit corner, notice in writing before he goes',
  {'us9': [[36, 30], [88, 48]], 'us4': [[12, 30], [16, 30]], 'us5': [[88, 30], [84, 30]], 'us6': [[12, 12], [16, 12]], 'us8': [[28, 8], [32, 8]], 'us10': [[50, 8], [54, 8]], 'them9': [[72, 8], [68, 8]], 'them6': [[88, 12], [84, 12]]},
  [[36, 30], [88, 48]],[[36, 30], [88, 48], 'run'],[88, 48, 4.2],[]),
 ('l4-113',3,'caring coach clear contact: focal crosses to the parent contact zone, care shown by showing up where parents are',
  {'us6': [[16, 18], [72, 44]], 'us4': [[88, 48], [84, 48]], 'us5': [[88, 30], [84, 30]], 'us8': [[28, 8], [32, 8]], 'us9': [[50, 8], [54, 8]], 'us10': [[72, 8], [68, 8]], 'them6': [[88, 12], [84, 12]], 'them9': [[12, 48], [16, 48]]},
  [[16, 18], [72, 44]],[[16, 18], [72, 44], 'run'],[72, 44, 4.2],[[60, 34, 26, 20]]),
 ('l4-166',2,'criteria written before watching: focal goes to the criteria plaque first, written before any player is watched or judged',
  {'us10': [[14, 46], [68, 14]], 'us9': [[88, 48], [84, 48]], 'us7': [[12, 30], [16, 30]], 'us8': [[88, 30], [84, 30]], 'us6': [[12, 12], [16, 12]], 'them4': [[28, 8], [32, 8]], 'them5': [[50, 8], [54, 8]], 'them6': [[88, 12], [84, 12]]},
  [[14, 46], [68, 14]],[[14, 46], [68, 14], 'run'],[68, 14, 4.2],[[56, 4, 26, 18]]),
 ('l4-80',0,'explain drill purpose: focal carries the why up to the purpose station before the drill starts, children know the reason',
  {'us8': [[22, 48], [78, 20]], 'us4': [[50, 52], [54, 52]], 'us5': [[72, 52], [68, 52]], 'us6': [[88, 48], [84, 48]], 'us9': [[12, 30], [16, 30]], 'us10': [[88, 30], [84, 30]], 'them6': [[12, 12], [16, 12]], 'them9': [[28, 8], [32, 8]]},
  [[22, 48], [78, 20]],[[22, 48], [78, 20], 'run'],[78, 20, 4.2],[[66, 10, 26, 20]]),
 ('p-06',0,'clear answer no negotiation: one straight line to the boundary zone, the answer is given once and held',
  {'us9': [[20, 30], [80, 30]], 'us4': [[72, 8], [68, 8]], 'us5': [[88, 12], [84, 12]], 'us6': [[12, 48], [16, 48]], 'us8': [[28, 52], [32, 52]], 'us10': [[50, 52], [54, 52]], 'them6': [[72, 52], [68, 52]], 'them9': [[88, 48], [84, 48]]},
  [[20, 30], [80, 30]],[[20, 30], [80, 30], 'run'],[80, 30, 4.2],[[68, 20, 24, 20]]),
 ('l5-5',2,'whose goals drive: the young player takes his own straight path to his goals zone, adult pullers held at the edges',
  {'us9': [[22, 30], [78, 30]], 'them4': [[28, 52], [32, 52]], 'them6': [[50, 52], [54, 52]]},
  [[22, 30], [78, 30]],[[22, 30], [78, 30], 'run'],[78, 30, 4.2],[[66, 20, 26, 20]]),
 ('p-11',0,'lead calendar delegate: focal leads up to the calendar plaque and leaves the task crowd behind, delegated not carried',
  {'us1': [[18, 44], [72, 18]], 'them4': [[50, 52], [54, 52]], 'them6': [[72, 52], [68, 52]], 'them8': [[88, 48], [84, 48]], 'them10': [[12, 30], [16, 30]], 'us9': [[88, 30], [84, 30]]},
  [[18, 44], [72, 18]],[[18, 44], [72, 18], 'run'],[72, 18, 4.2],[[60, 8, 26, 20]]),
 ('l4-126',1,'intensity load planned: focal enters the planned intensity zone inside a low load week, agreed time and area not improvised',
  {'us10': [[20, 44], [70, 20]], 'us4': [[12, 30], [16, 30]], 'us6': [[88, 30], [84, 30]], 'us8': [[12, 12], [16, 12]], 'us9': [[28, 8], [32, 8]], 'us11': [[50, 8], [54, 8]]},
  [[20, 44], [70, 20]],[[20, 44], [70, 20], 'run'],[70, 20, 4.2],[[60, 10, 24, 20]]),
 ('l4-126',2,'weak area two weeks: focal returns to the weak area zone and stays there, plan survives two weeks without chasing results',
  {'us8': [[82, 16], [38, 42]], 'us4': [[50, 52], [54, 52]], 'us6': [[72, 52], [68, 52]], 'us9': [[88, 48], [84, 48]], 'us10': [[12, 30], [16, 30]], 'us11': [[88, 30], [84, 30]]},
  [[82, 16], [38, 42]],[[82, 16], [38, 42], 'run'],[38, 42, 4.2],[[26, 32, 26, 20]]),
 ('l4-126',3,'every child develops differently: focal takes his own long diagonal at his own pace to his development zone, no two paths alike',
  {'us11': [[16, 16], [76, 46]], 'us4': [[12, 48], [16, 48]], 'us6': [[28, 52], [32, 52]], 'us8': [[50, 52], [54, 52]], 'us9': [[12, 30], [16, 30]], 'us10': [[88, 30], [84, 30]]},
  [[16, 16], [76, 46]],[[16, 16], [76, 46], 'run'],[76, 46, 4.2],[[64, 36, 26, 20]]),
 ('l2-22',1,'write own report: focal leaves the group line for the report desk zone, own judgement written down not borrowed',
  {'m4us1wa': [[20, 30], [78, 30]], 'm5us1wb': [[28, 8], [32, 8]], 'm6us1wc': [[50, 8], [54, 8]], 'm8us1wd': [[72, 8], [68, 8]], 'm10us1we': [[88, 12], [84, 12]], 'm9us1wf': [[12, 48], [16, 48]]},
  None,[[20, 30], [78, 30], 'run'],[78, 30, 4.2],[[66, 20, 26, 20]]),
 ('l2-23',1,'organisation is talent: focal crosses the two organised bands on one diagonal and is ringed inside the structure, organisation itself the talent',
  {'m9us1x9': [[18, 46], [74, 18]], 'm4us1x4': [[24, 40], [28, 40]], 'm5us1x5': [[44, 44], [48, 44]], 'm6us1x6': [[64, 40], [60, 40]], 'm8us1x7': [[28, 20], [32, 20]], 'm10us1x8': [[88, 44], [84, 44]]},
  None,[[18, 46], [74, 18], 'run'],[74, 18, 4.2],[[14, 12, 72, 16], [14, 34, 72, 16]]),
 ('l4-18',1,'right format every age: four stage format boxes grow across the pitch and the focal child climbs the ladder diagonal into the oldest format, ringed there',
  {'w4l418s1p0': [[10, 22], [14, 22]], 'w4l418s1p1': [[16, 34], [20, 34]], 'w4l418s1p2': [[10, 42], [14, 42]], 'w4l418s1p3': [[32, 22], [36, 22]], 'w4l418s1p4': [[38, 34], [42, 34]], 'w4l418s1p5': [[32, 42], [36, 42]], 'w4l418s1p6': [[54, 22], [58, 22]], 'w4l418s1p7': [[60, 34], [64, 34]], 'w4l418s1p8': [[54, 42], [58, 42]], 'w4l418s1p9': [[76, 20], [80, 20]], 'w4l418s1p10': [[84, 28], [88, 28]], 'w4l418s1p11': [[76, 40], [80, 40]], 'w4l418s1p12': [[70, 46], [88, 18]]},
  None,[[14, 46], [88, 18], 'run'],[88, 18, 4.2],[[6, 14, 20, 34], [28, 14, 20, 34], [50, 14, 20, 34], [72, 14, 22, 34]]),
 ('l3-16',3,'chain must not break: five links hold one unbroken diagonal chain across the hall zone, last link ringed where the chain must hold',
  {'w4l316s3p0': [[24, 42], [28, 42]], 'w4l316s3p1': [[38, 36], [42, 36]], 'w4l316s3p2': [[52, 30], [56, 30]], 'w4l316s3p3': [[66, 24], [70, 24]], 'w4l316s3p4': [[76, 22], [82, 16]]},
  None,[[24, 42], [82, 16], 'run'],[82, 16, 4.2],[[16, 8, 76, 44]]),
]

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

def redesigned(old_ents, paths, ball, arrow, ring, zones):
    labels = [json.loads(json.dumps(x)) for x in old_ents if x["type"] == "label"]
    players = {x["id"]: x for x in old_ents if x["type"] == "player"}
    assert set(paths) == set(players), (sorted(paths), sorted(players))
    ents = labels
    ents += [{"type": "zone", "rect": z} for z in zones]
    ents.append({"type": "arrow", "from": arrow[0], "to": arrow[1],
                 "style": arrow[2], "phase": [0, 1]})
    ents.append({"type": "ring", "ring": ring})
    for eid, path in paths.items():
        p = players[eid]
        ents.append({"id": eid, "type": "player", "num": p["num"],
                     "team": p["team"], "path": path})
    if ball is not None:
        ball_id = next(x["id"] for x in old_ents if x["type"] == "ball")
        ents.append({"id": ball_id, "type": "ball", "path": ball})
    else:
        assert not [x for x in old_ents if x["type"] == "ball"], "ball-less only"
    return ents

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json").read_text())
    frag = {"lane": "visuals-concept-redesign5",
            "rule": "24 arrowless concept scenes redesigned wholesale to Tifo exhibit grammar: ringed focal figure, one huge semantic arrow, quiet supporting figures, verdict labels preserved, zone only as room/station/target; no bulk arrows, no generic ball travel",
            "scenes": []}
    for lid, i, why, paths, ball, arrow, ring, zones in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        old = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        new = redesigned(old, paths, ball, arrow, ring, zones)
        if old == new:
            continue  # already applied (idempotent re-run)
        assert not [x for x in old if x["type"] == "arrow"], (lid, i, "not arrowless")
        assert math.dist(arrow[0], arrow[1]) >= 15, (lid, i, arrow)
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "concept-redesign",
                               "why": why, "fails_before": sorted(scene_fails(old, cap)),
                               "entities": new})
    assert len(frag["scenes"]) in (len(HAND), 0), len(frag["scenes"])
    return sp, cur, frag

def counts(sp, cur):
    n = d = arrowless = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            ents = e["anim"]["entities"]
            arrowless += not [x for x in ents if x["type"] == "arrow"]
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(ents, cap)
    return n, d, arrowless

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
        # New compositions span the full pitch; an authored zoom
        # crop from the old composition would clip players
        # (PlayerBoundsOnlyTest a-29/a-33, Sengi run77).
        e["anim"].pop("zoom", None)
        cscene["anim"].pop("zoom", None)
    after = counts(sp, cur)
    note = (" Concept-scene redesign batch 5 (2026-12-30): 24 arrowless "
            "concept scenes recomposed to exhibit grammar, ringed focal "
            "figure and one semantic huge arrow each; no bulk arrows.")
    if "Concept-scene redesign batch 5" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json", cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict {before[0]}/{before[1]}"
          f" -> {after[0]}/{after[1]}; arrowless {before[2]} -> {after[2]}")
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
            root / "content/lesson-visuals/fragments/visuals-concept5-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
