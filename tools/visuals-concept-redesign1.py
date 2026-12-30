#!/usr/bin/env python3
"""Concept-scene redesign batch 1 (2026-12-30).

Base main 50afc72b (train28): strict-Tifo 1634/1777 = 92.0%,
arrowless 95. Claimed visuals-0201 (+20, 7 arrowless authored)
and ready visuals-0202 (+20, no arrowless) derive arrowless 88
concept scenes. This lane redesigns 16 of those 88, disjoint
from both queued batches. NOT bulk arrows: the templated
generic ball-travel composition (7 figures, ball crosses the
pitch, ring on nobody in particular) is replaced wholesale per
scene with Tifo exhibit grammar, own geometry: pitch is the
screen, one ringed focal figure, one huge arrow that IS the
concept action (separate to the private room, coach goes first,
ask by turning back, borrow across the boundary, bench
separation, keeper makes himself big), quiet supporting
figures as audience/block, verdict labels preserved EN/DE,
zone only where the concept is a room/station/target.
Entities carry no colour; renderer owns gold #E3C078 on deep
violet #201438, exactly the existing 2 board styles, no Tifo
assets/likenesses. Player ids/nums/teams and verdict labels
are preserved; only composition/paths/arrow/ring/zone change.

Expected alone on base: strict 1634/1777 = 92.0% ->
1650/1777 = 92.9%, arrowless 95 -> 79. Combined after claimed
0201 + ready 0202 (disjoint, simulated): 1690/1777 = 95.1%,
arrowless 88 -> 72. Denominator 1777 never shrunk. Strict
entity-presence is not 20/20 quality; remaining 72 arrowless
concept scenes still need redesign, not bulk arrows.

Usage:
  visuals-concept-redesign1.py fragment [--root .] [--out f.json]
  visuals-concept-redesign1.py apply    [--root .]  # integrator
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), idempotent, prints before/after.
Apply after visuals-0201/0202 in the same train (disjoint).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, why, paths{entity:[[x,y],[x,y]]}, ball, arrow, ring, zones
HAND = [
 ("a-50",2,"private words: focal player leaves the group arc into a separate room zone, training continues far side",
  {"us6":[[22,18],[24,20]],"us8":[[18,30],[20,30]],"us10":[[22,42],[24,40]],
   "us9":[[30,30],[62,24]],"them9":[[70,44],[76,44]],"them7":[[78,38],[82,40]],
   "them11":[[70,52],[76,52]]},
  [[30,30],[62,24]],[[30,30],[62,24],"run"],[62,24,4.2],[[54,14,22,20]]),
 ("l5-2",0,"coach goes first: focal figure steps out ahead, group follows behind, opponents watch",
  {"us6":[[28,30],[58,30]],"us8":[[20,18],[38,22]],"us10":[[20,42],[38,38]],
   "us9":[[30,14],[42,18]],"them9":[[78,20],[76,22]],"them7":[[84,30],[82,30]],
   "them11":[[78,40],[76,38]]},
  [[28,30],[58,30]],[[28,30],[58,30],"run"],[58,30,4.2],[]),
 ("a-49",1,"one task no burden: single focal figure, everyone else quiet at the edges, one direction only",
  {"us9":[[26,30],[64,30]],"us6":[[16,12],[18,14]],"us8":[[16,48],[18,46]],
   "us10":[[44,10],[46,12]],"them9":[[82,14],[80,16]],"them7":[[88,30],[86,30]],
   "them11":[[82,46],[80,44]]},
  [[26,30],[64,30]],[[26,30],[64,30],"run"],[64,30,4.2],[]),
 ("p-44",0,"shared language: four staff figures converge from four corners on one central scene plaque",
  {"us6":[[18,14],[44,22]],"us8":[[18,46],[44,38]],"us10":[[86,14],[60,22]],
   "us9":[[86,46],[60,38]],"them9":[[50,8],[50,10]],"them7":[[50,52],[50,50]],
   "them11":[[92,30],[90,30]]},
  [[18,14],[52,30]],[[18,14],[52,30],"pass"],[52,30,4.2],[[42,20,20,20]]),
 ("p-27",0,"derby clarity: focal figure drives straight through the pressing block, support behind",
  {"us9":[[30,30],[66,30]],"us7":[[20,16],[34,20]],"us11":[[20,44],[34,40]],
   "us10":[[38,30],[50,30]],"them4":[[52,18],[56,24]],"them5":[[58,42],[60,36]],
   "them6":[[74,30],[78,34]]},
  [[30,30],[66,30]],[[30,30],[66,30],"run"],[66,30,4.2],[]),
 ("l4-64",1,"question posed: player explores alone into the answer zone, group observes from an arc",
  {"us9":[[24,44],[68,18]],"us6":[[18,18],[22,22]],"us8":[[30,12],[34,16]],
   "us10":[[18,34],[22,36]],"them9":[[82,36],[80,38]],"them7":[[88,24],[86,26]],
   "them11":[[76,48],[74,46]]},
  [[24,44],[68,18]],[[24,44],[68,18],"run"],[68,18,4.2],[[60,10,20,18]]),
 ("l4-76",2,"ask first: focal figure turns back toward the group before any correction forward",
  {"us6":[[62,30],[34,30]],"us8":[[22,18],[26,22]],"us10":[[22,42],[26,38]],
   "us9":[[14,30],[18,30]],"them9":[[82,18],[84,20]],"them7":[[88,30],[90,30]],
   "them11":[[82,42],[84,40]]},
  [[62,30],[34,30]],[[62,30],[34,30],"run"],[34,30,4.2],[]),
 ("a-11",2,"clear point: scattered figures align behind one focal direction",
  {"us9":[[20,30],[62,30]],"us7":[[16,10],[44,20]],"us11":[[16,50],[44,40]],
   "us10":[[30,44],[48,38]],"them4":[[84,12],[80,16]],"them5":[[88,30],[84,30]],
   "them6":[[84,48],[80,44]]},
  [[20,30],[62,30]],[[20,30],[62,30],"run"],[62,30,4.2],[]),
 ("p-01",0,"captain challenges: captain advances alone and stops clear before the group arc",
  {"us9":[[30,30],[58,30]],"us6":[[74,16],[72,20]],"us8":[[80,30],[78,30]],
   "us10":[[74,44],[72,40]],"them9":[[14,14],[16,16]],"them7":[[10,30],[12,30]],
   "them11":[[14,46],[16,44]]},
  [[58,30],[58,30]],[[30,30],[58,30],"run"],[58,30,4.2],[[66,10,24,40]]),
 ("l5-2",2,"purpose aims action: focal figure drives toward the far target zone, support oriented same way",
  {"us9":[[24,38],[72,20]],"us7":[[18,20],[36,24]],"us11":[[18,50],[36,42]],
   "us10":[[38,44],[54,34]],"them4":[[86,40],[84,42]],"them5":[[90,26],[88,28]],
   "them6":[[78,52],[76,50]]},
  [[24,38],[72,20]],[[24,38],[72,20],"run"],[72,20,4.2],[[64,10,22,20]]),
 ("l8-1",2,"borrow beyond football: focal figure crosses the boundary zone into the group inside",
  {"us9":[[8,30],[56,30]],"us7":[[66,18],[68,22]],"us11":[[66,42],[68,38]],
   "us10":[[76,30],[78,30]],"them4":[[88,14],[86,16]],"them5":[[92,30],[90,30]],
   "them6":[[88,46],[86,44]]},
  [[8,30],[56,30]],[[8,30],[56,30],"run"],[56,30,4.2],[[44,18,24,24]]),
 ("f-29",0,"benched player: focal figure separates to the bench zone while the team stays in play",
  {"us9":[[40,30],[76,48]],"us6":[[24,18],[30,22]],"us8":[[18,30],[24,30]],
   "us10":[[24,42],[30,38]],"them9":[[62,14],[66,18]],"them7":[[76,24],[80,26]],
   "them11":[[58,36],[62,34]]},
  [[40,30],[52,36]],[[40,30],[76,48],"run"],[76,48,4.2],[[66,40,24,16]]),
 ("p-39",0,"questions picture task: group arc faces the picture plaque, focal figure steps to it",
  {"us9":[[36,30],[68,30]],"us6":[[24,14],[32,20]],"us8":[[18,30],[28,30]],
   "us10":[[24,46],[32,40]],"them9":[[86,10],[84,12]],"them7":[[92,30],[90,30]],
   "them11":[[86,50],[84,48]]},
  [[36,30],[68,30]],[[36,30],[68,30],"run"],[68,30,4.2],[[62,18,24,24]]),
 ("l4-63",0,"see hear do: three station rooms across the top, focal figure does the action below",
  {"us4":[[23,15],[23,15]],"us5":[[51,15],[51,15]],"us6":[[79,15],[79,15]],
   "us9":[[23,40],[79,40]],"us8":[[36,48],[48,44]],"us10":[[58,48],[66,44]],
   "them6":[[14,52],[18,50]],"them9":[[90,52],[86,50]]},
  [[23,40],[79,40]],[[23,40],[79,40],"run"],[79,40,4.2],
  [[14,8,18,14],[42,8,18,14],[70,8,18,14]]),
 ("a-28",0,"penalty routine: run-up, one huge shot arrow to the framed target corner, keeper commits",
  {"us9":[[78,38],[86,29]],"them1":[[97,30],[94,24]],"them4":[[76,12],[80,16]],
   "us10":[[76,48],[80,44]]},
  [[88,30],[98,20]],[[82,36],[98,20],"pass"],[98,20,3.0],[[90,12,10,16]]),
 ("b-06",1,"keeper makes himself big: keeper advances out of the goal zone toward the striker, ringed",
  {"us1":[[4,30],[14,32]],"them9":[[26,36],[20,34]]},
  [[26,36],[15,33]],[[4,30],[20,34],"press"],[14,32,4.2],[[2,22,10,16]]),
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
        # tracked-scene gate: every player moves >=2.9 units; quiet
        # supporting figures still drift visibly (extend to 3.5).
        d = math.dist(path[0], path[-1])
        if d < 3.5:
            if d == 0:
                path = [path[0], [path[0][0] + 3.5, path[0][1]]]
            else:
                k = 3.5 / d
                path = [path[0], [round(path[0][0] + (path[-1][0]-path[0][0])*k, 2),
                                  round(path[0][1] + (path[-1][1]-path[0][1])*k, 2)]]
        p = players[eid]
        ents.append({"id": eid, "type": "player", "num": p["num"],
                     "team": p["team"], "path": path})
    ball_id = next(x["id"] for x in old_ents if x["type"] == "ball")
    ents.append({"id": ball_id, "type": "ball", "path": ball})
    return ents

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json").read_text())
    frag = {"lane": "visuals-concept-redesign1",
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
    after = counts(sp, cur)
    note = (" Concept-scene redesign batch 1 (2026-12-30): 16 arrowless "
            "concept scenes recomposed to exhibit grammar, ringed focal "
            "figure and one semantic huge arrow each; no bulk arrows.")
    if "Concept-scene redesign batch 1" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-concept1-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
