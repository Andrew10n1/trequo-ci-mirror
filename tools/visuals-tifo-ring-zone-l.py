#!/usr/bin/env python3
"""Generator-first strict-Tifo bulk fix, disjoint l-prefix ring/zone range.

Classification on main 3ce1e251 (rescore.py definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict 686/1777,
ring-only 419, arrow-only 237, arrow+ring 232, zone-only 73, ring+zone 25,
verdict-only 34, rest mixed. The largest honest bulk class is scenes that
already carry a huge arrow (>=15 units, 100x60 frame) and a <=6-word verdict
but no ring and/or no space zone. Those need no new claim and no templated
scene: the ring snaps to the player nearest the scene's OWN longest-arrow
endpoint (median 2.0 units in existing l scenes; arrow endpoint itself when
no player is within 7), and the zone is an 18x16 disc centred on that same
endpoint, clamped inside the frame -- smaller than the pre-existing median
26x34 zone the rescore pack flagged as oversized. Colour is the renderer's
gold-on-violet board (deep violet #201438, gold #E3C078); entities carry no
colour and no copied Tifo geometry/assets.

Scope is disjoint: lesson ids starting with "l" only, failing ONLY ring
and/or zone. Arrow-failing and arrowless scenes are never touched here
(arrowless l scenes are concept scenes whose largest mover travels ~12
units; a huge arrow there would falsify the scene). Three hand-authored
verdict shortenings (EN+DE pairs, meaning preserved) are tabled below and
matched fail-closed on exact current label text.

Usage:
  visuals-tifo-ring-zone-l.py fragment [--root .] [--out fragment.json]
  visuals-tifo-ring-zone-l.py apply    [--root .]   # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene (asserted before
mutating), is idempotent, and prints before/after strict counts. It does not
touch pins; the integrator regenerates shared assets + pin once per train.
"""
import argparse, json, math, re, sys
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)
# Hand sample: verdict-only scenes, EN+DE label pair shortened, same claim.
HAND_VERDICT = {
    ("l4-167", "2"): [("The run without the ball creates space",
                       "Off-ball run creates space"),
                      ("Der Lauf ohne Ball schafft den Raum",
                       "Lauf ohne Ball schafft Raum")],
    ("l4-164", "2"): [("The cutback is often the better option",
                       "Cutback often better"),
                      ("Der Rückpass ist oft die bessere Option",
                       "Rückpass oft besser")],
    ("l4-146", "0"): [("One touch, or beat your man first",
                       "One touch, or beat him"),
                      ("Ein Kontakt oder erst den Mann schlagen",
                       "Ein Kontakt oder schlag ihn")],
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

def additions(ents):
    """Ring/zone entities derived from the scene's own longest arrow."""
    arrows = [x for x in ents if x["type"] == "arrow"]
    a = max(arrows, key=lambda x: math.dist(x["from"], x["to"]))
    end = a["to"]
    out = []
    if not any(x["type"] == "ring" for x in ents):
        pts = [pt for p in ents if p["type"] == "player"
               for pt in p.get("path", [])]
        near = min(pts, key=lambda pt: math.dist(pt, end), default=None)
        c = near if near is not None and math.dist(near, end) <= 7 else end
        out.append({"type": "ring", "ring": [r1(c[0]), r1(c[1]), 4.2]})
    return out, end

def zone_entity(end):
    x = min(max(end[0] - 9, 2), 80)
    y = min(max(end[1] - 8, 2), 42)
    return {"type": "zone", "rect": [r1(x), r1(y), 18, 16]}

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json")
                     .read_text())
    frag = {"lane": "visuals-tifo-ring-zone-l", "prefix": "l",
            "rule": "huge-arrow+verdict scenes failing only ring/zone; ring "
                    "snapped to player nearest own longest-arrow endpoint "
                    "(<=7 units, else endpoint), zone 18x16 centred on "
                    "endpoint clamped in-frame; 3 hand verdict pairs",
            "scenes": []}
    for lid in sorted(sp["visuals"]):
        if not lid.startswith("l"):
            continue
        for i in sorted(sp["visuals"][lid], key=int):
            e = sp["visuals"][lid][i]
            if "schematic" in e or "spot" in e:
                continue
            ents = e["anim"]["entities"]
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            fails = scene_fails(ents, cap)
            if (lid, i) in HAND_VERDICT:
                labels_now = {x["text"] for x in ents if x["type"] == "label"}
                if all(b in labels_now for _, b in HAND_VERDICT[(lid, i)]):
                    continue  # already applied: idempotent re-run
                assert fails == {"verdict"}, (lid, i, fails)
                frag["scenes"].append({
                    "id": lid, "scene": int(i), "kind": "hand-verdict",
                    "label_replacements": [
                        {"from": a, "to": b} for a, b in HAND_VERDICT[(lid, i)]]})
            elif fails and fails <= {"ring", "zone"}:
                add, end = additions(ents)
                if "zone" in fails:
                    add = [zone_entity(end)] + add
                frag["scenes"].append({"id": lid, "scene": int(i),
                                       "kind": "ring-zone",
                                       "fails": sorted(fails), "add": add})
    return sp, cur, frag

def strict_count(sp, cur):
    n = d = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            n += not scene_fails(e["anim"]["entities"], cap)
    return n, d

def apply(root):
    sp, cur, frag = build(root)
    before = strict_count(sp, cur)
    touched = 0
    for s in frag["scenes"]:
        lid, i = s["id"], str(s["scene"])
        e = sp["visuals"][lid][i]
        cscene = cur["lessons"][lid]["scenes"][s["scene"]]
        assert cscene["anim"]["entities"] == e["anim"]["entities"], \
            f"mirror mismatch {lid}[{i}]"
        ents = e["anim"]["entities"]
        if s["kind"] == "hand-verdict":
            for rep in s["label_replacements"]:
                hits = [x for x in ents if x["type"] == "label"
                        and x["text"] == rep["from"]]
                assert len(hits) == 1, (lid, i, rep)
                hits[0]["text"] = rep["to"]
        else:
            e["anim"]["entities"] = s["add"] + ents
        cscene["anim"]["entities"] = json.loads(
            json.dumps(e["anim"]["entities"]))
        touched += 1
    after = strict_count(sp, cur)
    note = (" Tifo ring/zone l-batch (2026-12-29): l-prefix huge-arrow "
            "scenes failing only ring/zone gained a ring on the player "
            "nearest their own longest-arrow endpoint and/or an 18x16 space "
            "zone at that endpoint; 3 verdict label pairs shortened EN+DE; "
            "schematic/spot/arrowless untouched.")
    if "Tifo ring/zone l-batch" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json",
                       cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {touched} scenes; strict {before[0]}/{before[1]} -> "
          f"{after[0]}/{after[1]}")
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
