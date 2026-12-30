#!/usr/bin/env python3
"""Strict-Tifo hand re-author lane 2 (2026-12-29 ~23:14 CET).

Base main dfcafd26 (train22): strict-Tifo 1497/1777 = 84.2%,
verdict 1777/1777 = 100%, arrowless 97, denominator 1777 authored
pitch scenes (excl. 112 schematic + 49 spot, never shrunk).
Ready lane visuals-refill-2252 (+17, segment 12.5-15) rides
train23 -> derived 1514/1777 = 85.2%. This lane is the next
disjoint hand batch: segment 11.0-12.5 tactical scenes only,
caption-checked, movement IS the lesson. Classification at base:
111 strict failures have a player/ball segment in 11.0-12.5, but
most are concept/leadership scenes (p 45, a 8, f 5) with templated
ball travel / generic runner entities -- extending those would
falsify the scene, so they are refused, as are arrowless 97.
20 tactical scenes hand re-authored: endpoint extended 4.3-5.8
units along its own authored direction into open space
(coincident ball/receiver points move with it, asserted), huge
arrow traces the full movement (length ~16.8). Two candidates
dropped on the spacing guard (l6-16[1] tackle lands 0.36 from
the tackled player, l6-5[3] receiver lands 1.20 from a teammate).
Ring/zone only where that fail present. No templated geometry,
no denominator shrink, entities carry no colour (renderer owns
gold #E3C078 on deep violet #201438, lavender #F3EDF8), exactly
2 board styles, no Tifo assets.
Expected alone on base: 1497/1777 -> 1517/1777 = 85.4%;
combined with visuals-2252 (disjoint scenes): 1534/1777 = 86.3%.

Usage:
  visuals-tifo-hand-extend2.py fragment [--root .] [--out fragment.json]
  visuals-tifo-hand-extend2.py apply    [--root .]  # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene
(asserted before mutating), is idempotent, prints before/after
strict + arrowless. It does not touch pins. Apply after
visuals-2252 in the same train (disjoint scenes, order-safe).
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)

# id, scene, entity, step, extension units, arrow style, why (caption-checked)
HAND = [
 ("l4-188",2,"w5l4188s2b0",0,4.3,"pass","set ball travels further to the partner who finishes"),
 ("l4-33",2,"m5us3va",0,4.4,"run","far winger runs further to the far side for the early pass"),
 ("l7-20",2,"w5l720s2b0",0,4.5,"pass","play directed further onto the weak centre-back to trap the pass"),
 ("l4-181",2,"w3l4181s2p1",0,4.6,"run","ball winner carries further to knock the cone down"),
 ("l7-7",4,"fzl77s4p0",0,4.8,"press","first job after the loss: presser closes further onto the ball"),
 ("l4-172",2,"fzl4172s2p3",0,4.8,"run","between-lines runner goes further through the opponent gap"),
 ("l4-144",2,"w8l4144s2b0",0,5.1,"pass","long ball after six middle passes drops further in"),
 ("l4-35",0,"w5l435s0b0",1,5.1,"pass","keep-ball pass travels further away from the hunting defender"),
 ("l6-8",1,"b1p7",0,5.1,"pass","pass into the next room travels further, few touches"),
 ("l7-21",2,"w6l721s2p9",0,5.3,"run","defender steps further out to win the second ball after the cross"),
 ("l7-13",0,"w4l713s0b0",0,5.4,"pass","switch travels further wide, width no longer too narrow"),
 ("l7-10",3,"w3l710s3p3",0,5.4,"run","line drops further when the man on the ball has time"),
 ("l4-172",1,"fzl4172s1p2",0,5.5,"press","fresh legs press further and harder"),
 ("l6-14",2,"m7us2hw",0,5.5,"press","pressing run closes further, distinct from gegenpressing"),
 ("l4-53",0,"w3l453s0b0",1,5.5,"pass","release pass travels further, well over the ten-metre count"),
 ("l4-146",1,"w8l4146s1p1",0,5.5,"run","one-v-one carrier drives further at his man"),
 ("l4-152",1,"anl4152s1b0",0,5.6,"pass","pass escapes further past the missed first presser"),
 ("l4-35",1,"w5l435s1b0",1,5.7,"pass","diagonal ball to the winger travels further in the quick attack"),
 ("l6-47",2,"w7l647s2b0",0,5.7,"pass","ball played further toward the waiting defenders field"),
 ("l6-45",0,"fzl645s0b0",0,5.8,"pass","keep-ball pass travels further to collect the next pass"),
]

def r1(v):
    v = round(v, 1)
    return int(v) if v == int(v) else v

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

def zone_entity(end):
    x = min(max(end[0] - 9, 2), 80)
    y = min(max(end[1] - 8, 2), 42)
    return {"type": "zone", "rect": [r1(x), r1(y), 18, 16]}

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

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json").read_text())
    frag = {"lane": "visuals-tifo-hand-extend2-2314",
            "rule": "20 hand re-authored tactical strict failures (segment "
                    "11.0-12.5): authored run/pass/shot endpoint extended "
                    "4.3-5.8 units along its "
                    "own direction into open space (coincident ball/receiver "
                    "points move with it), huge arrow traces the full "
                    "movement, ring/zone only where that fail present; "
                    "concept-scene templated ball travel and arrowless 97 "
                    "untouched, no bulk direct-pass arrows",
            "scenes": []}
    for lid, i, eid, step, ext, style, why in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        ents = json.loads(json.dumps(e["anim"]["entities"]))
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        fails = scene_fails(ents, cap)
        src = next(x for x in ents if x.get("id") == eid)
        frm, end = src["path"][step], src["path"][step + 1]
        seg = math.dist(frm, end)
        if not fails and seg >= 15:
            continue  # already applied (idempotent re-run)
        assert "arrow" in fails, (lid, i, fails)
        assert 11.0 <= seg < 12.5, (lid, i, seg)
        ux, uy = (end[0] - frm[0]) / seg, (end[1] - frm[1]) / seg
        new_end = [r1(end[0] + ux * ext), r1(end[1] + uy * ext)]
        assert math.dist(frm, new_end) >= 15, (lid, i)
        moves = []
        for x in ents:
            for j, pt in enumerate(x.get("path", [])):
                if math.dist(pt, end) < 0.6:
                    moves.append({"entity": x.get("id"), "point": j,
                                  "from": pt, "to": new_end})
                    x["path"][j] = new_end
        assert any(m["entity"] == eid and m["point"] == step + 1 for m in moves)
        add = [{"type": "arrow", "from": frm, "to": new_end,
                "style": style, "phase": [0, 1]}]
        if "ring" in fails:
            add.append({"type": "ring", "ring": [new_end[0], new_end[1], 4.2]})
        if "zone" in fails:
            add.append(zone_entity(new_end))
        assert not scene_fails(add + ents, cap), (lid, i)
        check_geometry(ents, lid, i)
        frag["scenes"].append({"id": lid, "scene": i, "kind": "hand-extend",
                               "source_entity": eid, "step": step,
                               "extension": ext, "why": why,
                               "fails": sorted(fails), "move": moves,
                               "add": add})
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
        for m in s["move"]:
            for ents in (e["anim"]["entities"], cscene["anim"]["entities"]):
                ent = next(x for x in ents if x.get("id") == m["entity"])
                assert ent["path"][m["point"]] == m["from"], (lid, i, m)
                ent["path"][m["point"]] = json.loads(json.dumps(m["to"]))
        e["anim"]["entities"] = s["add"] + e["anim"]["entities"]
        cscene["anim"]["entities"] = json.loads(json.dumps(e["anim"]["entities"]))
    after = counts(sp, cur)
    note = (" Hand-extend strict batch 2 (2026-12-29): 20 tactical scenes "
            "re-authored, run/pass/shot endpoint extended along its own "
            "direction with a huge arrow tracing the full movement; "
            "concept scenes untouched.")
    if "Hand-extend strict batch 2" not in sp["note"]:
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
            root / "content/lesson-visuals/fragments/visuals2314-fragment.json"
        out.write_text(json.dumps(frag, indent=1, ensure_ascii=False) + "\n",
                       encoding="utf-8")
        print(f"fragment {len(frag['scenes'])} scenes -> {out}")
    else:
        apply(root)

if __name__ == "__main__":
    main()
