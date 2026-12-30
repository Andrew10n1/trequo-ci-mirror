#!/usr/bin/env python3
"""Concept-scene redesign batch 3 (2026-12-30).

Base main 87d2a4df (train32+redfix78): strict-Tifo
1706/1777 = 96.0%, arrowless 56, failures 71 (verified live
on exact-head scene-pitch.json + curriculum.json, tree
aeaa55a3). Batches 1+2 (32 scenes) have landed inside that
1706; this lane redesigns 16 of the remaining 56 arrowless
concept scenes, disjoint from the ready queue (german +
ui-redesign only at authoring; visuals refill-claim held).
NOT bulk arrows: the templated generic ball-travel
composition is replaced wholesale per scene with Tifo
exhibit grammar, own geometry: pitch is the screen, one
ringed focal figure, one huge arrow that IS the concept
action (task vanishes under only-questions, silent captain
walks off, last match carried into Monday zone, burden
carried out while tactics stays, claim brought back to
evidence, criticism spoken now, sorry walked across),
quiet supporting figures as audience/block, verdict labels
preserved EN/DE, zone only where the concept is a
room/station/boundary/target. Entities carry no colour;
renderer owns gold #E3C078 on deep violet #201438, exactly
the existing 2 board styles, no Tifo assets/likenesses.
Player ids/nums/teams and verdict labels are preserved;
only composition/paths/arrow/ring/zone change. Every
player moves >=4.0 units (movement floor).

Expected on base: strict 1706/1777 = 96.0% ->
1722/1777 = 96.9%, arrowless 56 -> 40. Denominator 1777
never shrunk. Strict entity-presence is not 20/20 quality;
remaining 40 arrowless concept scenes still need redesign
in further batches, not bulk arrows. The 15 short-arrow
failures stay refused (concept captions, block/chain shape,
keeper overshoot, cover shadow).

Usage:
  visuals-concept-redesign3.py fragment [--root .] [--out f.json]
  visuals-concept-redesign3.py apply    [--root .]  # integrator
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
 ("a-47",1,"only questions, task vanishes: focal player drifts away from the empty task zone while questioners stay put, ringed at the exit",
  {"a-47-s1-9us":[[46,30],[84,14]],"a-47-s1-6us":[[24,16],[28,20]],
   "a-47-s1-8us":[[24,44],[28,40]],"a-47-s1-8them":[[58,50],[62,46]],
   "a-47-s1-4them":[[14,30],[18,30]]},
  [[46,30],[84,14]],[[46,30],[84,14],"run"],[84,14,4.2],[[36,20,20,20]]),
 ("f-28",1,"answer already inside the question: focal steps straight to the predetermined answer plaque, nobody else moves toward thinking",
  {"f-28-s1-10us":[[18,48],[64,16]],"f-28-s1-8us":[[30,54],[34,50]],
   "f-28-s1-7us":[[14,20],[18,24]],"f-28-s1-8them":[[84,44],[80,40]],
   "f-28-s1-6them":[[90,16],[86,20]]},
  [[18,48],[64,16]],[[18,48],[64,16],"run"],[64,16,4.2],[[56,8,24,16]]),
 ("p-107",1,"silent captain, silent team: captain turns away from the group and walks off alone, team held in a quiet arc behind",
  {"us10":[[44,30],[86,48]],"us4":[[24,14],[28,18]],"us8":[[20,30],[24,30]],
   "us9":[[24,46],[28,42]],"them9":[[60,12],[64,16]],"them6":[[92,14],[88,18]]},
  [[44,30],[86,48]],[[44,30],[86,48],"run"],[86,48,4.2],[]),
 ("l7-5",1,"last match is Monday syllabus: focal carries the match lesson back into the Monday training zone",
  {"us10":[[82,16],[34,42]],"us6":[[66,48],[62,44]],"us9":[[90,38],[86,42]],
   "us8":[[70,10],[66,14]],"them6":[[16,14],[20,18]],"them9":[[92,52],[88,48]]},
  [[82,16],[34,42]],[[82,16],[34,42],"run"],[34,42,4.2],[[22,32,24,20]]),
 ("a-51",0,"feedback for one heard by one: single player taken down away from the group into the private room below",
  {"us9":[[40,14],[72,46]],"us6":[[20,16],[24,20]],"us8":[[16,32],[20,32]],
   "us10":[[24,48],[28,44]],"them9":[[56,10],[60,14]],"them7":[[90,18],[86,22]],
   "them11":[[48,52],[52,48]]},
  [[40,14],[72,46]],[[40,14],[72,46],"run"],[72,46,4.2],[[62,36,26,20]]),
 ("p-78",1,"keep tactics, cut burden: burden figure carried out and ringed at the far edge, tactics group stays in the centre",
  {"them11":[[52,30],[10,50]],"us6":[[40,20],[44,24]],"us8":[[40,40],[44,36]],
   "us10":[[62,18],[58,22]],"us9":[[64,42],[60,38]],"them9":[[86,14],[82,18]],
   "them7":[[88,48],[84,44]]},
  [[52,30],[10,50]],[[52,30],[10,50],"run"],[10,50,4.2],[]),
 ("p-96",2,"check every claim: claim figure brought back from the far side to the evidence plaque before it is spoken",
  {"us9":[[86,44],[38,18]],"us6":[[20,48],[24,44]],"us8":[[14,30],[18,30]],
   "us10":[[58,52],[62,48]],"them9":[[92,14],[88,18]],"them7":[[70,10],[66,14]],
   "them11":[[16,12],[20,16]]},
  [[86,44],[38,18]],[[86,44],[38,18],"run"],[38,18,4.2],[[28,8,24,20]]),
 ("p-110",1,"ask then direct: after the question the focal steps decisively out of the question zone toward the group",
  {"us9":[[22,16],[66,42]],"us7":[[16,44],[20,40]],"us11":[[36,52],[40,48]],
   "us10":[[78,16],[74,20]],"them4":[[88,34],[84,38]],"them5":[[60,10],[64,14]],
   "them6":[[90,52],[86,48]]},
  [[22,16],[66,42]],[[22,16],[66,42],"run"],[66,42,4.2],[[12,8,22,18]]),
 ("f-29",2,"silence breaks trust: coach finally walks across to the player waiting in the conversation room",
  {"us9":[[16,44],[70,20]],"us4":[[24,14],[28,18]],"us5":[[14,28],[18,28]],
   "us6":[[36,52],[40,48]],"them9":[[82,14],[86,18]],"them7":[[90,44],[86,40]],
   "them11":[[56,10],[60,14]]},
  [[16,44],[70,20]],[[16,44],[70,20],"run"],[73,21,4.6],[[62,10,26,22]]),
 ("a-11",0,"many numbers, no decision: focal walks past the scattered number figures to the empty decision ring",
  {"us10":[[14,50],[74,24]],"us6":[[30,14],[34,18]],"us8":[[44,44],[48,40]],
   "us9":[[56,12],[60,16]],"them9":[[88,48],[84,44]],"them7":[[90,12],[86,16]],
   "them11":[[24,32],[28,28]]},
  [[14,50],[74,24]],[[14,50],[74,24],"run"],[74,24,4.6],[]),
 ("p-09",1,"star standards addressed openly: star brought into the open standards zone in front of the watching group",
  {"us10":[[88,12],[52,34]],"us6":[[24,16],[28,20]],"us8":[[20,32],[24,32]],
   "us9":[[24,48],[28,44]],"them9":[[92,48],[88,44]],"them7":[[70,52],[66,48]],
   "them11":[[44,10],[48,14]]},
  [[88,12],[52,34]],[[88,12],[52,34],"run"],[52,34,4.2],[[40,22,26,24]]),
 ("p-82",1,"protected by shared view: player moved into the shared zone where both departments converge and stop",
  {"us9":[[18,30],[54,30]],"us6":[[76,12],[66,20]],"us8":[[76,48],[66,40]],
   "us10":[[30,12],[36,18]],"them9":[[30,48],[36,42]],"them7":[[90,30],[84,30]],
   "them11":[[54,54],[54,48]]},
  [[18,30],[54,30]],[[18,30],[54,30],"run"],[54,30,4.6],[[42,16,28,28]]),
 ("p-14",1,"criticism spoken not postponed: coach walks now, the long diagonal to the player who has waited months",
  {"us9":[[12,14],[76,44]],"us6":[[30,50],[34,46]],"us8":[[18,34],[22,30]],
   "us10":[[52,12],[56,16]],"them9":[[84,48],[88,44]],"them7":[[92,18],[88,22]],
   "them11":[[64,52],[68,48]]},
  [[12,14],[76,44]],[[12,14],[76,44],"run"],[80,45,4.6],[]),
 ("p-24",2,"two stars clear roles: focal star takes his role zone on the far side while the other star holds the near role",
  {"us10":[[34,30],[82,16]],"us9":[[30,46],[26,42]],"us7":[[18,16],[22,20]],
   "us11":[[52,50],[56,46]],"them4":[[90,44],[86,40]],"them5":[[64,10],[68,14]],
   "them6":[[14,52],[18,48]]},
  [[34,30],[82,16]],[[34,30],[82,16],"run"],[82,16,4.2],[[72,8,22,18],[18,36,22,18]]),
 ("l4-103",3,"rules agreed sorry said: fouler walks across the centre to the opponent to say sorry, rules zone between them",
  {"us9":[[20,42],[74,24]],"us4":[[16,16],[20,20]],"us5":[[30,54],[34,50]],
   "us6":[[44,10],[48,14]],"us8":[[60,52],[64,48]],"us10":[[88,44],[84,40]],
   "them6":[[80,20],[84,24]],"them9":[[92,12],[88,16]]},
  [[20,42],[74,24]],[[20,42],[74,24],"run"],[77,23,4.6],[[40,20,20,20]]),
 ("p-11",1,"decide team watches: decision owner steps forward alone ringed, team held in an arc far behind",
  {"us1":[[30,30],[74,30]],"us9":[[18,12],[22,16]],"us4":[[14,26],[18,26]],
   "us6":[[14,38],[18,38]],"us8":[[18,50],[22,46]]},
  [[30,30],[74,30]],[[30,30],[74,30],"run"],[74,30,4.6],[]),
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
    frag = {"lane": "visuals-concept-redesign3",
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
    note = (" Concept-scene redesign batch 3 (2026-12-30): 16 arrowless "
            "concept scenes recomposed to exhibit grammar, ringed focal "
            "figure and one semantic huge arrow each; no bulk arrows.")
    if "Concept-scene redesign batch 3" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-concept3-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
