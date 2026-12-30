#!/usr/bin/env python3
"""Strict-failure redesign batch: last 15 scenes (2026-12-30).

Base main 3fc99386a7a7cf9bd7aec6472a76e164aba5d6d5 (tree
70f7c47a0cb047df1ff806b8671c75332e7b01ef): strict-Tifo
1762/1777 = 99.2%, arrowless 0 (verified live on exact-head
scene-pitch.json 7957310 B + curriculum.json 19802718 B).
The 15 remaining failures all have a SHORT arrow (2.3-9.6
units, huge floor is 15); 9 also lack a ring, 2 also lack a
zone (l4-8 questioning ladder, l4-47 keeper 1:1 space).
Verdict labels pass in all 15 and are preserved EN/DE.

NOT arrow-stretching: each scene is recomposed wholesale so
the one huge arrow IS the lesson action and the composition
keeps its football/concept truth:
- football scenes keep their structure (cover-shadow press
  into the lane, whole line shifting across together, chain
  sliding across as one vertical line, three standing bands,
  high block press, middle block compact with keeper high,
  deep block retreating, keeper sprinting out and stopping
  balanced in the judged space);
- concept scenes get exhibit grammar (questioning ladder
  narrowing broad->directed->closed, halftime dialogue
  circle joined, pregame clock timeline, detour to the
  unplanned, rest->repair stations, repetition stations,
  tomorrow's article written tonight at the desk zone).
Player ids/nums/teams and verdict labels preserved;
ball-less scenes stay ball-less (no fabricated ball);
keeper scene keeps its two goal cones. Entities carry no
colour; renderer owns gold #E3C078 on deep violet #201438,
exactly the existing 2 board styles, no Tifo assets.
Every player moves >=4.0 units.

Expected on base: strict 1762/1777 = 99.2% -> 1777/1777 =
100% of the strict entity-presence definition, arrowless
0 -> 0. Denominator 1777 never shrunk. Strict presence is
not 20/20 quality; this closes the strict gate only.

Usage:
  visuals-strict15.py fragment [--root .] [--out f.json]
  visuals-strict15.py apply    [--root .]  # integrator
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), idempotent, prints before/after.
Fragments only in the patch: zero shared-file edits;
integrator regenerates shared assets+pin once per train.
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, why, paths{entity:[[x,y],[x,y]]}, ball, arrow, ring, zones, cones
HAND = [
 ('l4-8',1,'questioning ladder narrowing: focal climbs from the broad open zone through the directed zone into the small closed zone, ringed where the question finally pins the answer',
  {'g4us3hf': [[20, 14], [24, 14]], 'g5us3hg': [[50, 18], [54, 18]],
   'g8us3hh': [[50, 42], [46, 42]], 'g9us3hi': [[20, 46], [80, 30]]},
  None,[[20, 46], [80, 30], 'run'],[80, 30, 4.2],
  [[8, 10, 24, 40], [38, 16, 24, 28], [68, 22, 24, 16]],[]),
 ('l1-2',2,'cover shadow: presser sprints on the long diagonal into the shadow zone between ball carrier and lane, ringed where the lane is cut, back line held behind',
  {'g8them08b': [[78, 16], [72, 20]], 'm6us08c': [[30, 42], [64, 26]],
   'g4us08d': [[24, 14], [28, 14]], 'g5us08e': [[16, 30], [20, 30]],
   'g2us08f': [[24, 50], [28, 50]], 'g10them08g': [[88, 44], [84, 44]],
   'g7them08h': [[84, 52], [88, 52]]},
  [[78, 16], [72, 20]],[[30, 42], [64, 26], 'press'],[64, 26, 4.2],
  [[58, 12, 30, 26]],[]),
 ('l6-37',2,'whole line shifts through together: every us figure slides across the pitch in the same direction at the same time, ball carrier ringed at the far side of the shift corridor',
  {'w10l637s2p0': [[86, 14], [82, 14]], 'w10l637s2p1': [[86, 28], [82, 28]],
   'w10l637s2p2': [[86, 42], [90, 42]], 'w10l637s2p3': [[36, 14], [32, 14]],
   'w10l637s2p4': [[20, 14], [16, 14]], 'w10l637s2p5': [[84, 50], [88, 50]],
   'w10l637s2p6': [[74, 54], [70, 54]], 'w10l637s2p7': [[20, 36], [24, 20]],
   'w10l637s2p8': [[20, 50], [24, 34]], 'w10l637s2p9': [[36, 42], [40, 26]],
   'w10l637s2p10': [[36, 54], [40, 38]], 'w10l637s2p11': [[52, 50], [56, 14]],
   'w10l637s2p12': [[68, 50], [72, 34]], 'w10l637s2p13': [[68, 36], [72, 20]]},
  [[52, 50], [56, 14]],[[52, 50], [56, 14], 'run'],[56, 14, 4.2],
  [[44, 8, 24, 44]],[]),
 ('l6-40',1,'chain slides across as one line: the four-man chain stays vertical and slides across the width together, leader ringed, halves zoned so the slide reads against the pitch split',
  {'w10l640s1p0': [[70, 54], [70, 36]], 'w10l640s1p1': [[70, 46], [70, 28]],
   'w10l640s1p2': [[70, 38], [70, 20]], 'w10l640s1p3': [[70, 30], [70, 12]],
   'w10l640s1p4': [[16, 16], [20, 16]], 'w10l640s1p5': [[28, 30], [32, 30]],
   'w10l640s1p6': [[16, 44], [20, 44]], 'w10l640s1p7': [[40, 16], [44, 16]],
   'w10l640s1p8': [[86, 16], [82, 16]], 'w10l640s1p9': [[86, 30], [90, 30]],
   'w10l640s1p10': [[86, 44], [82, 44]], 'w10l640s1p11': [[40, 44], [44, 44]]},
  [[28, 30], [32, 30]],[[70, 30], [70, 12], 'press'],[70, 12, 4.2],
  [[6, 10, 42, 40], [52, 10, 42, 40]],[]),
 ('l4-7',3,'halftime dialogue not monologue: focal leaves the far side and joins the dialogue circle in the middle, others turned in from the arc, ringed inside the conversation',
  {'fzl47s3p0': [[28, 12], [32, 12]], 'fzl47s3p1': [[28, 48], [32, 48]],
   'fzl47s3p2': [[50, 14], [54, 14]], 'fzl47s3p3': [[84, 42], [52, 30]]},
  None,[[84, 42], [52, 30], 'run'],[52, 30, 4.2],
  [[40, 18, 28, 24]],[]),
 ('l4-14',0,'pregame clock timeline: focal walks the long line from the eat-early station to the arrive-calm station, ringed on time, band mates held at the start',
  {'fzl414s0p0': [[22, 12], [26, 12]], 'fzl414s0p1': [[22, 48], [26, 48]],
   'fzl414s0p2': [[22, 30], [78, 30]]},
  None,[[22, 30], [78, 30], 'run'],[78, 30, 4.2],
  [[10, 20, 24, 20], [66, 20, 24, 20]],[]),
 ('l4-14',1,'expect the unplanned: focal detours off the planned low zone on one diagonal to the surprise zone above, ringed where the plan bends instead of breaking',
  {'fzl414s1p0': [[24, 43], [76, 18]], 'fzl414s1p1': [[24, 14], [28, 14]],
   'fzl414s1p2': [[50, 48], [54, 48]]},
  None,[[24, 43], [76, 18], 'run'],[76, 18, 4.2],
  [[12, 34, 26, 18], [62, 8, 28, 20]],[]),
 ('l7-7',0,'three places to stand: deep, middle and high bands zoned across the pitch, focal steps from the middle band into the high band and is ringed there, choice made together',
  {'fzl77s0p0': [[16, 30], [20, 30]], 'fzl77s0p1': [[44, 14], [48, 14]],
   'fzl77s0p2': [[44, 24], [48, 24]], 'fzl77s0p3': [[44, 36], [48, 36]],
   'fzl77s0p4': [[44, 46], [48, 46]], 'fzl77s0p5': [[52, 20], [56, 20]],
   'fzl77s0p6': [[52, 40], [56, 40]], 'fzl77s0p7': [[52, 30], [78, 30]],
   'fzl77s0p8': [[90, 14], [86, 14]]},
  [[90, 14], [86, 14]],[[52, 30], [78, 30], 'run'],[78, 30, 4.2],
  [[12, 12, 24, 36], [40, 12, 24, 36], [68, 12, 24, 36]],[]),
 ('l7-7',1,'high block press: line stands high in its zone, presser sprints from the block onto the ball carrier and is ringed on him, keeper advanced behind the high line',
  {'fzl77s1p0': [[28, 30], [44, 30]], 'fzl77s1p1': [[62, 12], [66, 12]],
   'fzl77s1p2': [[62, 22], [66, 22]], 'fzl77s1p3': [[62, 38], [66, 38]],
   'fzl77s1p4': [[62, 48], [66, 48]], 'fzl77s1p5': [[70, 18], [74, 18]],
   'fzl77s1p6': [[70, 42], [74, 42]], 'fzl77s1p7': [[58, 30], [80, 30]],
   'fzl77s1p8': [[90, 30], [86, 30]]},
  [[90, 30], [86, 30]],[[58, 30], [80, 30], 'press'],[80, 30, 4.2],
  [[56, 10, 38, 40]],[]),
 ('l7-7',2,'middle block compact, keeper high: block stays compact in its own-half zone while the keeper advances on the long line behind it, ringed high where he sweeps',
  {'fzl77s2p0': [[14, 30], [34, 30]], 'fzl77s2p1': [[40, 16], [44, 16]],
   'fzl77s2p2': [[40, 26], [44, 26]], 'fzl77s2p3': [[40, 36], [44, 36]],
   'fzl77s2p4': [[40, 46], [44, 46]], 'fzl77s2p5': [[52, 22], [56, 22]],
   'fzl77s2p6': [[52, 38], [56, 38]], 'fzl77s2p7': [[64, 30], [68, 30]],
   'fzl77s2p8': [[86, 30], [82, 30]]},
  [[86, 30], [82, 30]],[[14, 30], [34, 30], 'run'],[34, 30, 4.2],
  [[30, 14, 30, 32]],[]),
 ('l7-7',3,'deep block fallback: focal retreats on the long line back into the deep zone in front of goal, ringed there, whole block dropping with him as the ball comes on',
  {'fzl77s3p0': [[12, 30], [16, 30]], 'fzl77s3p1': [[36, 14], [24, 14]],
   'fzl77s3p2': [[58, 30], [28, 30]], 'fzl77s3p3': [[36, 46], [24, 46]],
   'fzl77s3p4': [[44, 38], [32, 38]], 'fzl77s3p5': [[52, 18], [40, 18]],
   'fzl77s3p6': [[52, 42], [40, 42]], 'fzl77s3p7': [[66, 30], [54, 30]],
   'fzl77s3p8': [[84, 30], [72, 30]]},
  [[84, 30], [72, 30]],[[58, 30], [28, 30], 'run'],[28, 30, 4.2],
  [[10, 10, 34, 40]],[]),
 ('l4-47',0,'keeper 1:1 outside the goal: keeper sprints out from between the goal cones on the long line and stops balanced in the judged space, ringed short of the attacker',
  {'fzl447s0p0': [[14, 30], [52, 30]], 'fzl447s0p1': [[84, 30], [66, 30]]},
  [[84, 30], [66, 30]],[[14, 30], [52, 30], 'press'],[52, 30, 4.2],
  [[46, 18, 28, 24]],[[8, 22], [8, 38]]),
 ('l7-6',1,'rest then repair: focal carries the ball from the rest station across the week to the repair station, ringed where Tuesday work begins, others held quiet',
  {'fzl76s1p0': [[22, 12], [26, 12]], 'fzl76s1p1': [[22, 30], [76, 30]],
   'fzl76s1p2': [[22, 48], [26, 48]], 'fzl76s1p3': [[50, 14], [54, 14]]},
  [[22, 30], [76, 30]],[[22, 30], [76, 30], 'run'],[76, 30, 4.2],
  [[10, 18, 26, 24], [64, 18, 26, 24]],[]),
 ('l7-6',2,'repeat the details: focal carries the ball through three repetition stations in one line, ringed at the last station where the detail is finally grooved',
  {'fzl76s2p0': [[22, 30], [78, 30]], 'fzl76s2p1': [[50, 14], [54, 14]],
   'fzl76s2p2': [[50, 46], [54, 46]]},
  [[22, 30], [78, 30]],[[22, 30], [78, 30], 'run'],[78, 30, 4.2],
  [[12, 20, 20, 20], [40, 20, 20, 20], [68, 20, 20, 20]],[]),
 ('l6-20',2,'write tomorrow tonight: focal crosses on the diagonal to the desk zone and is ringed there, tomorrow article written the night before instead of chased',
  {'fzl620s2p0': [[20, 14], [24, 14]], 'fzl620s2p1': [[44, 16], [48, 16]],
   'fzl620s2p2': [[44, 48], [48, 48]], 'fzl620s2p3': [[20, 44], [78, 30]]},
  None,[[20, 44], [78, 30], 'run'],[78, 30, 4.2],
  [[66, 18, 26, 24]],[]),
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
    for p in players:
        assert math.dist(p["path"][0], p["path"][-1]) >= 4.0, (lid, i, p.get("id"))

def redesigned(old_ents, paths, ball, arrow, ring, zones, cones):
    labels = [json.loads(json.dumps(x)) for x in old_ents if x["type"] == "label"]
    players = {x["id"]: x for x in old_ents if x["type"] == "player"}
    assert set(paths) == set(players), (sorted(paths), sorted(players))
    ents = labels
    ents += [{"type": "zone", "rect": z} for z in zones]
    ents += [{"type": "cone", "path": [c]} for c in cones]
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
    frag = {"lane": "visuals-strict15",
            "rule": "last 15 strict failures (short arrow, 9 ring, 2 zone) redesigned wholesale: one huge semantic arrow, ringed focal, football structure kept, verdict labels preserved, ball-less stay ball-less; no arrow-stretching",
            "scenes": []}
    for lid, i, why, paths, ball, arrow, ring, zones, cones in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        old = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        new = redesigned(old, paths, ball, arrow, ring, zones, cones)
        if old == new:
            continue  # already applied (idempotent re-run)
        assert scene_fails(old, cap), (lid, i, "not a strict failure on base")
        assert math.dist(arrow[0], arrow[1]) >= 15, (lid, i, arrow)
        assert not scene_fails(new, cap), (lid, i, scene_fails(new, cap))
        check_geometry(new, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "strict15-redesign",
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
        # crop from the old composition would clip players.
        e["anim"].pop("zoom", None)
        cscene["anim"].pop("zoom", None)
    after = counts(sp, cur)
    note = (" Strict15 redesign (2026-12-30): last 15 strict failures "
            "recomposed, one semantic huge arrow and ringed focal each; "
            "no arrow-stretching.")
    if "Strict15 redesign" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-strict15-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
