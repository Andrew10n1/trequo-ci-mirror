#!/usr/bin/env python3
"""Concept-scene redesign batch 4 (2026-12-30).

Base main a846d68a (train33+redfix81): strict-Tifo
1722/1777 = 96.9%, arrowless 40 (verified live on exact-head
scene-pitch.json + curriculum.json, tree 43240a2b). Batches
1-3 (48 scenes) have landed inside that 1722; this lane
redesigns 16 of the remaining 40 arrowless concept scenes,
disjoint from the ready queue (empty at authoring; visuals
refill-claim held by refill-coord-a846). Fragments only:
zero shared-file edits in this patch.
NOT bulk arrows: the templated generic ball-travel
composition is replaced wholesale per scene with Tifo
exhibit grammar, own geometry: pitch is the screen, one
ringed focal figure, one huge arrow that IS the concept
action (simple plan through pressure, calm head into the
final zone, return to tasks, words reaching the far corner,
heard early before the exit, departure walked out), quiet
supporting figures as audience/block, verdict labels
preserved EN/DE, zone only where the concept is a
room/station/boundary/target. Entities carry no colour;
renderer owns gold #E3C078 on deep violet #201438, exactly
the existing 2 board styles, no Tifo assets/likenesses.
Player ids/nums/teams and verdict labels are preserved;
only composition/paths/arrow/ring/zone change. Every
player moves >=4.0 units (movement floor).

Expected on base: strict 1722/1777 = 96.9% ->
1738/1777 = 97.8%, arrowless 40 -> 24. Denominator 1777
never shrunk. Strict entity-presence is not 20/20 quality;
remaining 24 arrowless concept scenes still need redesign
in further batches, not bulk arrows.

Usage:
  visuals-concept-redesign4.py fragment [--root .] [--out f.json]
  visuals-concept-redesign4.py apply    [--root .]  # integrator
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
 ('p-50',2,'pressure on keep simple: focal carries the simple plan straight through the pressure zone while the noise stays at the edges, ringed beyond it',
  {'us9': [[20, 30], [78, 30]], 'us6': [[28, 8], [32, 8]], 'us8': [[28, 52], [32, 52]], 'us10': [[50, 8], [50, 12]], 'them9': [[50, 52], [50, 48]], 'them7': [[72, 8], [68, 8]], 'them11': [[72, 52], [68, 52]]},
  [[20, 30], [78, 30]],[[20, 30], [78, 30], 'run'],[78, 30, 4.2],[[42, 20, 20, 20]]),
 ('p-27',1,'calm heads decide finals: focal rises diagonally out of the final chaos into the calm decision zone, group held low behind',
  {'us10': [[18, 48], [72, 18]], 'us6': [[12, 12], [16, 12]], 'us8': [[88, 48], [84, 48]], 'us9': [[28, 8], [32, 8]], 'them9': [[72, 52], [68, 52]], 'them7': [[88, 30], [84, 30]], 'them11': [[50, 8], [50, 12]]},
  [[18, 48], [72, 18]],[[18, 48], [72, 18], 'run'],[72, 18, 4.2],[[62, 8, 24, 20]]),
 ('p-27',2,'tasks hold tables frighten: focal turns away from the table end and returns to the task zone, everybody else stays with the fear',
  {'us6': [[84, 14], [36, 42]], 'us4': [[12, 12], [16, 12]], 'us5': [[28, 8], [32, 8]], 'us9': [[88, 48], [84, 48]], 'them9': [[12, 30], [16, 30]], 'them7': [[72, 52], [68, 52]], 'them11': [[12, 48], [16, 48]]},
  [[84, 14], [36, 42]],[[84, 14], [36, 42], 'run'],[36, 42, 4.2],[[24, 32, 24, 20]]),
 ('p-112',0,'dressing room words reach everyone: the word travels the long diagonal to the far corner of the room, ringed where it lands on the wrong man',
  {'us9': [[16, 14], [74, 44]], 'us6': [[88, 12], [84, 12]], 'us8': [[12, 48], [16, 48]], 'us10': [[72, 8], [68, 8]], 'them9': [[28, 52], [32, 52]], 'them7': [[50, 8], [50, 12]], 'them11': [[88, 30], [84, 30]]},
  [[16, 14], [74, 44]],[[16, 14], [74, 44], 'run'],[74, 44, 4.2],[[60, 34, 28, 20]]),
 ('f-12',3,'short words analysis later: focal leaves the defeat group for the later analysis station, tonight stays short and quiet',
  {'us9': [[24, 42], [82, 16]], 'us4': [[12, 12], [16, 12]], 'us5': [[88, 48], [84, 48]], 'us6': [[28, 8], [32, 8]], 'them9': [[72, 52], [68, 52]], 'them7': [[50, 8], [50, 12]], 'them11': [[50, 52], [50, 48]]},
  [[24, 42], [82, 16]],[[24, 42], [82, 16], 'run'],[82, 16, 4.2],[[70, 6, 24, 18]]),
 ('l8-1',3,'confidence trained through setbacks: focal crosses the whole pitch from setback corner to the trained self-belief zone',
  {'us10': [[16, 16], [76, 46]], 'us6': [[88, 12], [84, 12]], 'us8': [[72, 8], [68, 8]], 'us9': [[12, 48], [16, 48]], 'them9': [[28, 52], [32, 52]], 'them7': [[50, 8], [50, 12]], 'them11': [[88, 30], [84, 30]]},
  [[16, 16], [76, 46]],[[16, 16], [76, 46], 'run'],[76, 46, 4.2],[[64, 36, 26, 20]]),
 ('a-46',2,'sharp question useful answer: the one question travels alone to the answer plaque, no analyst crowd around it',
  {'us9': [[14, 46], [68, 14]], 'us7': [[88, 48], [84, 48]], 'us11': [[72, 52], [68, 52]], 'us10': [[12, 12], [16, 12]], 'them4': [[88, 30], [84, 30]], 'them5': [[28, 8], [32, 8]], 'them6': [[50, 52], [50, 48]]},
  [[14, 46], [68, 14]],[[14, 46], [68, 14], 'run'],[68, 14, 4.2],[[58, 6, 24, 18]]),
 ('p-02',1,'matchday roles known by everyone: focal steps to his named role station in front of the watching staff, no guessing left',
  {'us9': [[20, 14], [78, 42]], 'us7': [[12, 48], [16, 48]], 'us11': [[88, 12], [84, 12]], 'us10': [[28, 52], [32, 52]], 'them4': [[72, 8], [68, 8]], 'them5': [[50, 52], [50, 48]], 'them6': [[50, 8], [50, 12]]},
  [[20, 14], [78, 42]],[[20, 14], [78, 42], 'run'],[78, 42, 4.2],[[66, 32, 26, 20]]),
 ('p-07',0,'respect earns influence: focal walks back across to the experienced co-trainer zone instead of pulling rank from distance',
  {'us8': [[84, 46], [34, 18]], 'us6': [[12, 48], [16, 48]], 'us10': [[28, 52], [32, 52]], 'us9': [[88, 12], [84, 12]], 'them9': [[72, 8], [68, 8]], 'them7': [[12, 30], [16, 30]], 'them11': [[12, 12], [16, 12]]},
  [[84, 46], [34, 18]],[[84, 46], [34, 18], 'run'],[34, 18, 4.2],[[22, 8, 24, 20]]),
 ('p-07',2,'conviction under pressure: focal holds the long diagonal line under board pressure, ringed alone at the far end',
  {'us9': [[22, 50], [74, 14]], 'us4': [[12, 12], [16, 12]], 'us5': [[88, 48], [84, 48]], 'us6': [[28, 8], [32, 8]], 'them9': [[72, 52], [68, 52]], 'them7': [[12, 30], [16, 30]], 'them11': [[88, 30], [84, 30]]},
  [[22, 50], [74, 14]],[[22, 50], [74, 14], 'run'],[74, 14, 4.2],[]),
 ('p-08',2,'valued staff heard early: the valued man is brought back from the exit edge into the listening room before he leaves',
  {'us6': [[88, 18], [40, 44]], 'us8': [[12, 12], [16, 12]], 'us10': [[28, 8], [32, 8]], 'us9': [[12, 30], [16, 30]], 'them9': [[12, 48], [16, 48]], 'them7': [[50, 8], [50, 12]], 'them11': [[88, 48], [84, 48]]},
  [[88, 18], [40, 44]],[[88, 18], [40, 44], 'run'],[40, 44, 4.2],[[28, 34, 24, 20]]),
 ('p-09',2,'winning run standards protected: focal returns to the standards zone while the winning group celebrates behind him',
  {'us10': [[18, 44], [72, 20]], 'us9': [[88, 48], [84, 48]], 'us7': [[12, 12], [16, 12]], 'us11': [[72, 52], [68, 52]], 'them4': [[28, 8], [32, 8]], 'them5': [[50, 52], [50, 48]], 'them6': [[50, 8], [50, 12]]},
  [[18, 44], [72, 20]],[[18, 44], [72, 20], 'run'],[72, 20, 4.2],[[60, 10, 26, 20]]),
 ('p-35',1,'break clear purpose: focal crosses the empty break to the purpose station, the wasted days left behind',
  {'us9': [[16, 18], [80, 40]], 'us6': [[12, 48], [16, 48]], 'us8': [[88, 12], [84, 12]], 'us10': [[28, 52], [32, 52]], 'them9': [[72, 8], [68, 8]], 'them7': [[50, 52], [50, 48]], 'them11': [[50, 8], [50, 12]]},
  [[16, 18], [80, 40]],[[16, 18], [80, 40], 'run'],[80, 40, 4.2],[[68, 30, 24, 20]]),
 ('p-80',0,'data and feeling together: focal brings the players feeling up to the data plaque so both are read in one zone',
  {'us8': [[20, 48], [70, 22]], 'us6': [[12, 12], [16, 12]], 'us10': [[28, 8], [32, 8]], 'us9': [[88, 48], [84, 48]], 'them9': [[72, 52], [68, 52]], 'them7': [[50, 8], [50, 12]], 'them11': [[88, 12], [84, 12]]},
  [[20, 48], [70, 22]],[[20, 48], [70, 22], 'run'],[70, 22, 4.2],[[58, 12, 26, 20]]),
 ('p-13',2,'staff unity shown to players: one straight unified line into the players view zone, no split staff behind it',
  {'us9': [[14, 30], [76, 30]], 'us7': [[28, 8], [32, 8]], 'us11': [[28, 52], [32, 52]], 'us10': [[50, 8], [50, 12]], 'them4': [[50, 52], [50, 48]], 'them5': [[72, 8], [68, 8]], 'them6': [[72, 52], [68, 52]]},
  [[14, 30], [76, 30]],[[14, 30], [76, 30], 'run'],[76, 30, 4.2],[[64, 20, 24, 20]]),
 ('p-14',0,'departure explained with honesty: the departing player is walked out and ringed at the exit, told plainly before he goes',
  {'us9': [[36, 30], [88, 48]], 'us4': [[88, 12], [84, 12]], 'us5': [[72, 8], [68, 8]], 'us6': [[12, 12], [16, 12]], 'them9': [[12, 48], [16, 48]], 'them7': [[50, 8], [50, 12]], 'them11': [[12, 30], [16, 30]]},
  [[36, 30], [88, 48]],[[36, 30], [88, 48], 'run'],[88, 48, 4.2],[]),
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
    ball_id = next(x["id"] for x in old_ents if x["type"] == "ball")
    ents.append({"id": ball_id, "type": "ball", "path": ball})
    return ents

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json").read_text())
    frag = {"lane": "visuals-concept-redesign4",
            "rule": "16 arrowless concept scenes redesigned wholesale to Tifo exhibit grammar: ringed focal figure, one huge semantic arrow, quiet supporting figures, verdict labels preserved, zone only as room/station/target; no bulk arrows, no generic ball travel",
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
    note = (" Concept-scene redesign batch 4 (2026-12-30): 16 arrowless "
            "concept scenes recomposed to exhibit grammar, ringed focal "
            "figure and one semantic huge arrow each; no bulk arrows.")
    if "Concept-scene redesign batch 4" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-concept4-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
