#!/usr/bin/env python3
"""Hand-authored arrowless batch (2026-12-29): 24 tactical scenes only.

Arrowless = 145/1777 authored pitch scenes on main 62cd28a2 (strict-Tifo
686/1777 = 38.6%). Most arrowless p/a/f scenes are leadership/concept scenes
whose ball travels a templated ~36 units while the lesson is about staff,
culture or communication; drawing a huge arrow there would falsify the
scene, so they are deliberately NOT touched. This batch hand-picks only
scenes where the movement IS the lesson (press, keeper release, throw-in
routine, false nine, set piece, substitution run, ...). Every arrow traces
an existing entity's own path segment (asserted endpoint-exact, >=15 units
in the 100x60 frame); ring sits on the arrow endpoint where missing; an
18x16 zone is added only where the scene names space and has none; two
verdict label pairs are shortened EN+DE, meaning preserved. Entities carry
no colour: the renderer owns the gold-on-violet board (deep violet
#201438, gold #E3C078, lavender #F3EDF8); no copied Tifo geometry/assets,
exactly the existing 2 board styles, denominator never shrunk.

Usage:
  visuals-arrowless-hand.py fragment [--root .] [--out fragment.json]
  visuals-arrowless-hand.py apply    [--root .]   # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene (asserted
before mutating), is idempotent, prints before/after strict + arrowless.
It does not touch pins; integrator regenerates shared assets + pin once.
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)
# (lesson, scene, entity id, path from-idx, path to-idx, style, hand reason)
HAND = [
 ("p-89",0,"us7",0,4,"run","red card: wide player drops into the compact line"),
 ("p-63",2,"ball",0,4,"pass","keeper releases early before the 8s count ends"),
 ("p-63",1,"us1",0,4,"run","high line needs the keeper advancing behind it"),
 ("p-95",0,"ball",0,4,"pass","xT pass into the higher-value zone"),
 ("p-56",1,"us2",0,4,"run","signal: full-back steps up, back four becomes three"),
 ("p-94",1,"ball",2,4,"pass","first pass back after the switch of play"),
 ("p-49",2,"ball",0,3,"pass","throw-in routine instead of the back pass"),
 ("p-118",1,"ball",2,4,"pass","pressing trigger: ball to the right centre-back"),
 ("p-97",2,"us17",0,4,"press","sub presses, pulls the chain, half-space opens"),
 ("p-117",1,"us7",0,4,"run","train the trigger run, not the whole model"),
 ("p-106",2,"ball",0,2,"pass","clear support pass for the late substitute"),
 ("a-09",2,"ball",0,4,"pass","false nine drags the chain, ball into the gap"),
 ("a-03",2,"ball",0,4,"pass","ball through the measured 8m gap"),
 ("a-15",1,"them8",0,4,"press","first two metres after the turnover"),
 ("a-30",1,"ball",0,4,"pass","ten free, ball goes across to him"),
 ("a-55",2,"us4",0,4,"run","chain steps up on the press signal"),
 ("f-22",0,"ball",0,4,"pass","small-sided game: ball to the free player"),
 ("f-35",0,"us8",0,4,"run","tired player comes off, substitute on"),
 ("f-21",0,"us7",0,4,"run","idea seen: winger springs into the space"),
 ("b-02",0,"ball",0,3,"pass","high ball from wide: keeper decision"),
 ("b-09",2,"ball",0,3,"pass","free kick: first ball, rebound, second ball"),
 ("b-06",0,"ball",0,3,"pass","striker through: keeper out or stay"),
 ("b-07",0,"ball",0,3,"pass","corner: who attacks the first ball"),
 ("b-09",0,"ball",0,3,"pass","free kick into the wall side / near corner"),
]
HAND_VERDICT = {
 ("p-117",1):[("Train the trigger, not the whole model",
               "Train the trigger, not everything"),
              ("Trainiere den Auslöser, nicht das ganze Modell",
               "Auslöser trainieren, nicht alles")],
 ("f-35",0):[("The tired player comes off, score aside",
              "Tired player off, score aside"),
             ("Der müde Spieler geht raus, Spielstand egal",
              "Müder Spieler raus, Spielstand egal")],
}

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

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json")
                     .read_text())
    frag = {"lane": "visuals-arrowless-0931",
            "rule": "hand-picked tactical arrowless scenes only; arrow "
                    "traces the named entity's own path segment (>=15), "
                    "ring on arrow endpoint if missing, 18x16 zone only "
                    "where space is named and absent, 2 verdict pairs; "
                    "concept/leadership arrowless scenes untouched",
            "scenes": []}
    for lid, i, eid, a, b, style, why in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        ents = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        src = [x for x in ents if x.get("id") == eid]
        assert len(src) == 1, (lid, i, eid)
        frm, to = src[0]["path"][a], src[0]["path"][b]
        assert math.dist(frm, to) >= 15, (lid, i, frm, to)
        arrow = {"type": "arrow", "from": frm, "to": to,
                 "style": style, "phase": [0, 1]}
        if arrow in ents:
            continue  # already applied: idempotent re-run
        assert not [x for x in ents if x["type"] == "arrow"], (lid, i)
        fails = scene_fails(ents, cap)
        assert "arrow" in fails, (lid, i, fails)
        add = []
        if "zone" in fails:
            add.append(zone_entity(to))
        if "ring" in fails:
            add.append({"type": "ring", "ring": [r1(to[0]), r1(to[1]), 4.2]})
        add.append(arrow)
        entry = {"id": lid, "scene": i, "kind": "hand-arrow",
                 "source_entity": eid, "path_segment": [a, b],
                 "why": why, "fails": sorted(fails), "add": add}
        if (lid, i) in HAND_VERDICT:
            labels_now = {x["text"] for x in ents if x["type"] == "label"}
            assert all(x in labels_now for x, _ in HAND_VERDICT[(lid, i)]), (lid, i)
            entry["label_replacements"] = [
                {"from": x, "to": y} for x, y in HAND_VERDICT[(lid, i)]]
        # simulated post-apply scene must be strict: no partial flips
        sim = json.loads(json.dumps(ents))
        for rep in entry.get("label_replacements", []):
            for x in sim:
                if x["type"] == "label" and x["text"] == rep["from"]:
                    x["text"] = rep["to"]
        assert not scene_fails(add + sim, cap), (lid, i, scene_fails(add + sim, cap))
        frag["scenes"].append(entry)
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
        ents = e["anim"]["entities"]
        for rep in s.get("label_replacements", []):
            hits = [x for x in ents if x["type"] == "label"
                    and x["text"] == rep["from"]]
            assert len(hits) == 1, (lid, i, rep)
            hits[0]["text"] = rep["to"]
        e["anim"]["entities"] = s["add"] + ents
        cscene["anim"]["entities"] = json.loads(
            json.dumps(e["anim"]["entities"]))
    after = counts(sp, cur)
    note = (" Arrowless hand batch (2026-12-29): 24 hand-picked tactical "
            "arrowless scenes gained an arrow tracing their own entity "
            "path segment, ring/zone where missing, 2 verdict pairs; "
            "concept arrowless scenes untouched.")
    if "Arrowless hand batch" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json",
                       cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {len(frag['scenes'])} scenes; strict "
          f"{before[0]}/{before[1]} -> {after[0]}/{after[1]}; "
          f"arrowless {before[2]} -> {after[2]}")
    return frag

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("cmd", choices=["fragment", "apply"])
    ap.add_argument("--root", default=".")
    ap.add_argument("--out")
    a = ap.parse_args()
    root = Path(a.root)
    if a.cmd == "apply":
        frag = apply(root)
    else:
        _, _, frag = build(root)
        print(f"fragment scenes: {len(frag['scenes'])}")
    if a.out:
        Path(a.out).write_text(json.dumps(frag, indent=1, ensure_ascii=False)
                               + "\n", encoding="utf-8")

if __name__ == "__main__":
    main()
