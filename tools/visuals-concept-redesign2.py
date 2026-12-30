#!/usr/bin/env python3
"""Concept-scene redesign batch 2 (2026-12-30).

Base main 118f34f9 (train31+redfix74): strict-Tifo
1690/1777 = 95.1%, arrowless 72, failures 87 (verified live
on exact-head scene-pitch.json + curriculum.json). Batch 1
(16 scenes) has landed inside that 1690; this lane redesigns
16 of the remaining 72 arrowless concept scenes, disjoint
from the ready queue (content/data/proof only at authoring).
NOT bulk arrows: the templated generic ball-travel
composition is replaced wholesale per scene with Tifo
exhibit grammar, own geometry: pitch is the screen, one
ringed focal figure, one huge arrow that IS the concept
action (captain alone to the referee, turn back into the
training-answer zone, star brought back into the model ring,
dead principle carried out, late star joins the back of the
line, face the fans), quiet supporting figures as
audience/block, verdict labels preserved EN/DE, zone only
where the concept is a room/station/boundary/target.
Entities carry no colour; renderer owns gold #E3C078 on deep
violet #201438, exactly the existing 2 board styles, no Tifo
assets/likenesses. Player ids/nums/teams and verdict labels
are preserved; only composition/paths/arrow/ring/zone change.

Expected on base: strict 1690/1777 = 95.1% ->
1706/1777 = 96.0%, arrowless 72 -> 56. Denominator 1777
never shrunk. Strict entity-presence is not 20/20 quality;
remaining 56 arrowless concept scenes still need redesign
in further batches, not bulk arrows. The 15 short-arrow
failures stay refused (concept captions, block/chain shape,
keeper overshoot, cover shadow).

Usage:
  visuals-concept-redesign2.py fragment [--root .] [--out f.json]
  visuals-concept-redesign2.py apply    [--root .]  # integrator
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
 ("a-29",2,"hierarchy slows play: oldest takes the shot himself while the better shooter waits behind the arc, ringed at the strike",
  {"us4":[[34,44],[52,38]],"us10":[[22,52],[30,48]],
   "them6":[[62,20],[66,24]],"them8":[[72,40],[75,37]],
   "them7":[[60,50],[64,46]],"them1":[[94,26],[92,30]]},
  [[52,38],[93,28]],[[40,42],[88,29],"pass"],[88,29,3.4],[[84,18,14,22]]),
 ("a-33",1,"only the captain speaks: captain walks alone up to the referee, team held in a quiet arc far below",
  {"neutral0":[[52,10],[52,14]],"us10":[[52,48],[52,20]],
   "us4":[[28,52],[32,50]],"us8":[[40,54],[43,51]],
   "them9":[[76,46],[80,44]]},
  [[52,46],[52,22]],[[52,48],[52,18],"run"],[52,18,4.2],[]),
 ("p-74",1,"same error three times: focal figure turns back from the match side into the training-answer zone, not forward again",
  {"us10":[[78,18],[34,42]],"us6":[[66,44],[58,46]],
   "us9":[[84,36],[80,40]],"us8":[[70,10],[64,14]],
   "them6":[[18,14],[22,16]],"them9":[[90,52],[86,50]]},
  [[78,18],[34,42]],[[78,18],[34,42],"run"],[34,42,4.2],[[22,34,24,20]]),
 ("p-103",1,"model binds the star too: star is brought back down from above the group into the shared model ring",
  {"us10":[[52,8],[52,34]],"us9":[[34,44],[40,40]],
   "us11":[[70,44],[64,40]],"us8":[[52,52],[52,46]],
   "them5":[[16,18],[20,20]],"them6":[[88,18],[84,20]],
   "them4":[[88,50],[84,48]]},
  [[52,8],[52,34]],[[52,8],[52,34],"run"],[52,34,4.2],[[38,26,28,24]]),
 ("f-04",2,"who goes home how: children leave in one known line toward the home gate, coach counts at the end",
  {"us4":[[18,14],[62,44]],"us5":[[26,12],[54,40]],
   "us6":[[34,10],[46,36]],"us9":[[14,30],[20,34]],
   "them9":[[82,12],[80,16]],"them7":[[90,26],[87,29]],
   "them11":[[76,52],[80,50]]},
  [[18,14],[62,44]],[[18,14],[62,44],"run"],[62,44,4.2],[[62,40,24,16]]),
 ("p-50",1,"strike what never applied: dead principle is carried out of the model zone to the far edge and left there",
  {"us9":[[58,30],[14,30]],"us4":[[66,14],[70,18]],
   "us5":[[66,46],[70,42]],"us6":[[78,30],[82,30]],
   "them9":[[90,12],[88,16]],"them7":[[92,30],[88,30]],
   "them11":[[90,48],[88,44]]},
  [[58,30],[14,30]],[[58,30],[12,30],"run"],[12,30,4.2],[[50,16,34,28]]),
 ("p-69",0,"test the model first: after the loss the group turns back to the review plaque instead of walking away",
  {"us9":[[74,44],[30,16]],"us7":[[62,52],[48,34]],
   "us11":[[84,30],[66,24]],"us10":[[56,40],[44,28]],
   "them4":[[14,48],[18,46]],"them5":[[90,10],[86,14]],
   "them6":[[92,50],[88,48]]},
  [[74,44],[30,16]],[[74,44],[30,16],"run"],[30,16,4.2],[[18,6,24,20]]),
 ("p-112",1,"hard truths privately: one player is taken diagonally away from the dressing-room group into the private room",
  {"us9":[[36,18],[74,46]],"us4":[[20,14],[24,18]],
   "us5":[[16,30],[20,30]],"us6":[[24,44],[28,40]],
   "them9":[[56,10],[60,14]],"them7":[[88,18],[86,22]],
   "them11":[[48,52],[52,48]]},
  [[36,18],[74,46]],[[36,18],[74,46],"run"],[74,46,4.2],[[64,36,26,20]]),
 ("a-36",1,"diagnosis names the real problem: scattered figures orient to one diagnosis plaque, focal figure steps to it",
  {"us9":[[28,46],[68,16]],"us6":[[18,20],[28,26]],
   "us8":[[36,54],[44,46]],"us10":[[16,38],[24,36]],
   "them9":[[86,40],[83,43]],"them7":[[92,24],[89,27]],
   "them11":[[78,52],[75,49]]},
  [[28,46],[68,16]],[[28,46],[68,16],"run"],[68,16,4.2],[[60,6,24,20]]),
 ("p-02",2,"one decision clearly owned: staff converge but stop at distance, ring stays on the single decision owner",
  {"us9":[[50,28],[53,31]],"us6":[[16,12],[36,20]],
   "us8":[[16,48],[36,40]],"us10":[[88,12],[68,20]],
   "them9":[[88,48],[68,40]],"them7":[[52,54],[52,44]],
   "them11":[[10,30],[24,30]]},
  [[16,12],[52,30]],[[16,12],[46,26],"pass"],[52,30,4.6],[]),
 ("p-10",1,"outside noise kept away: team stays inside its boundary zone, noise figures held outside the far touchline",
  {"us9":[[30,30],[62,30]],"us4":[[24,16],[34,20]],
   "us5":[[24,44],[34,40]],"us6":[[44,48],[50,44]],
   "them9":[[84,8],[87,11]],"them7":[[92,20],[88,20]],
   "them11":[[84,52],[87,49]]},
  [[30,30],[62,30]],[[30,30],[62,30],"run"],[62,30,4.2],[[16,10,58,40]]),
 ("p-37",2,"reserve team valued: second-team figure is brought in from the far side into the main group circle",
  {"us10":[[88,30],[56,30]],"us9":[[36,16],[42,22]],
   "us11":[[36,44],[42,38]],"us7":[[24,30],[30,30]],
   "them4":[[92,10],[90,14]],"them5":[[92,50],[90,46]],
   "them6":[[70,52],[66,48]]},
  [[88,30],[56,30]],[[88,30],[56,30],"run"],[56,30,4.2],[[28,14,36,32]]),
 ("p-13",0,"conflict clarified, group united: one leader crosses the split to meet the other at the centre ring",
  {"us6":[[14,18],[46,28]],"us10":[[86,42],[60,34]],
   "us8":[[22,44],[30,40]],"us9":[[78,16],[70,20]],
   "them9":[[50,8],[50,12]],"them7":[[50,52],[50,48]],
   "them11":[[92,30],[88,30]]},
  [[14,18],[46,28]],[[14,18],[50,30],"run"],[53,31,4.6],[]),
 ("p-24",0,"star late, standard applies: late star joins the back of the same line, no shortcut to the front",
  {"us10":[[90,10],[34,44]],"us6":[[60,28],[63,31]],
   "us8":[[50,34],[53,37]],"us9":[[70,22],[73,25]],
   "them9":[[16,14],[20,16]],"them7":[[10,30],[14,30]],
   "them11":[[84,50],[81,47]]},
  [[90,10],[34,44]],[[90,10],[34,44],"run"],[34,44,4.2],[]),
 ("p-05",0,"face the fans, hide nothing: focal figure walks out toward the fans zone, team stands behind in one line",
  {"us9":[[34,30],[78,30]],"us4":[[24,12],[28,16]],
   "us5":[[20,24],[24,26]],"us6":[[20,38],[24,36]],
   "us8":[[24,50],[28,46]],"us10":[[38,52],[42,48]],
   "them9":[[92,14],[89,17]],"them6":[[92,46],[89,43]]},
  [[34,30],[78,30]],[[34,30],[78,30],"run"],[78,30,4.2],[[70,14,26,32]]),
 ("l4-72",0,"fun friends success: child moves across three station rooms, each reason given its own place",
  {"us9":[[16,42],[84,42]],"us7":[[22,14],[25,17]],
   "us8":[[50,14],[53,17]],"us10":[[78,14],[81,17]],
   "us11":[[38,52],[48,48]]},
  [[16,42],[84,42]],[[16,42],[84,42],"run"],[84,42,4.2],
  [[14,8,20,16],[42,8,20,16],[70,8,20,16]]),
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
    frag = {"lane": "visuals-concept-redesign2",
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
    note = (" Concept-scene redesign batch 2 (2026-12-30): 16 arrowless "
            "concept scenes recomposed to exhibit grammar, ringed focal "
            "figure and one semantic huge arrow each; no bulk arrows.")
    if "Concept-scene redesign batch 2" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals-concept2-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
