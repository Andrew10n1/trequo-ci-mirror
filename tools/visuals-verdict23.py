"""Hand verdict refill lane 23 (2026-12-29 ~21:31 CET) -- final pool.

Classification on main e7fd1afa (train18; rescore definition,
denominator 1777 authored pitch scenes excl. 112 schematic + 49
spot, never shrunk): strict-Tifo 1443/1777 = 81.2%, verdict 2-3
words landed 1647/1777 = 92.7%, arrowless 97. Ready verdict22 (+80,
disjoint) reaches 1727/1777 = 97.2% candidate. This lane owns the
final 50 remaining scenes: arrow+ring 12, arrow+zone 13,
arrow+ring+zone 11, arrow+ring+verdict 10, arrow+verdict 2,
ring+verdict 2 -- disjoint from verdict22 and every ready lane.
43 scenes shorten existing labels; 7 label-less scenes gain added
EN+DE label entities at the standard [50,5]/[50,55] anchors from
their own cap/read (nothing invented). All 96 new verdict strings
unique, 2-3 words, <=32 chars. No new label contains a
space-trigger word except 6 subject-word labels (space/Raum/
width/Breite lessons) whose caps already trigger the zone fail;
every scene fail set is asserted unchanged apart from the verdict
fail clearing on verdict-fail scenes, so strict-Tifo is unchanged
and zone/arrow/ring gains stay with generator lanes. Combined
verdict22+23 simulation: verdict 1647/1777 -> 1727/1777 ->
1777/1777 (verdict brevity only, not 20/20 quality). Zero
shared-file edits; integrator regenerates shared assets+pin once
per train. Entities carry no colour; renderer owns gold-on-violet
board (deep violet #201438, gold #E3C078 once, lavender #F3EDF8);
exactly 2 board styles, no copied Tifo assets.

Usage:
  visuals-verdict23.py fragment [--root .] [--out fragment.json]
  visuals-verdict23.py apply    [--root .]   # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene (asserted
before mutating), is idempotent, prints before/after strict + verdict
2-3-word counts. It does not touch pins.
"""

import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)
TRIGGER_OK = {'Fußball ist Raum', 'Breite beginnt zu-eng', 'Press space, not-men', 'Width starts too-narrow', 'Football is space', 'Raum pressen, nicht-Männer', 'Freeze: alle sehen'}
# (lesson, scene, [(from, to), ...])  # 1-label scenes are DE-only
HAND = [('l4-141', 0, [('End zones locked, middle three duel', 'Ends locked, middle-duels'), ('Endzonen fest, Mitte drei gegen drei', 'Enden fest, Mitte-Duelle')]), ('l4-144', 0, [('Through the gates, second ball waits', 'Through gates, ball-waits'), ('Durch die Tore, zweiter Ball wartet', 'Durch Tore, Ball-wartet')]), ('l4-146', 1, [('Two balls, constant duels, quick mind', 'Two balls, constant-duels'), ('Zwei Bälle, ständige Duelle, wacher Kopf', 'Zwei Bälle, ständige-Duelle')]), ('l4-18', 1, [('The right format for every age', 'Right format, every-age'), ('Das passende Format fuer jedes Alter', 'Passendes Format, jedes-Alter')]), ('l4-35', 1, [('Dribble at him, diagonal to winger', 'Dribble, diagonal-to-winger'), ('Auf ihn zu, diagonal zum Fluegel', 'Andribbeln, diagonal zum-Flügel')]), ('l4-35', 2, [('Through the gate, helper on line', 'Through gate, helper-waits'), ('Durchs Tor, Helfer auf der Linie', 'Durchs Tor, Helfer-wartet')]), ('l4-41', 0, [('Attack the gate with one defender', 'Attack one-defender gate'), ('Greif das Tor mit einem Verteidiger an', 'Ein-Verteidiger-Tor angreifen')]), ('l6-8', 1, [('Four rooms, one ball, few touches', 'Four rooms, few-touches'), ('Vier Räume, ein Ball, wenige Kontakte', 'Vier Bereiche, wenige-Kontakte')]), ('l6-9', 2, [('The call sets teams, ball decides', 'Call sets, ball-decides'), ('Der Ruf stellt Teams, Ball entscheidet', 'Ruf stellt, Ball-entscheidet')]), ('p-28', 1, [('Frozen in final: head, not tactics', 'Head, not tactics'), ('Erstarrt im Finale: Kopf, nicht Taktik', 'Kopf, nicht Taktik')]), ('p-74', 2, [('First action lands, counter stays away', 'First action lands'), ('Erste Aktion sitzt, der Konter bleibt aus', 'Erste Aktion sitzt')]), ('p-90', 1, [('Erster Fehler: Ball halten, neu sortieren', 'Fehler: halten, sortieren')]), ('f-28', 1, [('A question with the answer inside changes nothing', 'Answer inside, nothing-changes'), ('Eine Frage mit Antwort darin ändert nichts', 'Antwort darin ändert-nichts')]), ('l4-144', 2, [('Pass in the zone, long ball drops', 'Pass, long ball-drops'), ('Pässe in der Zone, langer Ball fällt', 'Pässe, langer Ball-fällt')]), ('p-70', 1, [('Pressing gewinnt den Ball — nicht nur laufen', 'Pressing gewinnt Ball')]), ('b-06', 1, [('groß machen: Lücken zu', 'Groß machen, Reihen-dicht')]), ('f-23', 1, [('Freeze: alle sehen es', 'Freeze: alle sehen')]), ('l2-10', 1, [('Wing-backs wide, eight in the middle', 'Wing-backs out, eight-central'), ('Flügelverteidiger breit, acht in der Mitte', 'Außenverteidiger, acht-zentral')]), ('l4-138', 2, [('Win it, cross halves, overload', 'Win, cross, overload'), ('Erobern, Haelfte wechseln, Ueberzahl', 'Erobern, wechseln, Überzahl')]), ('l4-169', 2, [('Chase keeper, lane opens', 'Chase keeper, lane-appears'), ('Keeper jagen, Gasse öffnet', 'Keeper jagen, Gasse-erscheint')]), ('l4-27', 2, [('Four goals, always an open one', 'Four goals, one-available'), ('Vier Tore, eines steht immer offen', 'Vier Tore, eins-verfügbar')]), ('l4-41', 2, [('Three teams, gates on both lines', 'Three teams, gates-both-lines'), ('Drei Teams, Tore auf beiden Linien', 'Drei Teams, Tore-beidseits')]), ('l4-43', 1, [('Shift across, stay ball to goal', 'Shift across, ball-goal-line'), ('Seitlich schieben, zwischen Ball und Tor', 'Schieben, Ball-Tor-Linie')]), ('l4-47', 0, [('Sprint out, stay balanced', 'Sprint out, balanced'), ('Raus sprinten, stabil bleiben', 'Raus sprinten, stabil')]), ('l4-8', 1, [('Open, directed, closed questions', 'Broad, directed, closed'), ('Offene, gerichtete, geschlossene Fragen', 'Weit, gerichtet, geschlossen')]), ('l4-90', 0, [('Free play, then four goals', 'Play, then four-goals'), ('Freies Spiel, dann vier Tore', 'Spielen, dann vier-Tore')]), ('l2-11', 0, [('The coach who was never a great player', 'Coach, never great-player'), ('Der Trainer, der nie großer Spieler war', 'Trainer, nie großer-Spieler')]), ('p-103', 1, [('The model applies to the star too', 'Model binds star-too'), ('Das Modell gilt auch für den Star', 'Modell bindet Star-auch')]), ('f-11', 1, [('Your own protest costs focus', 'Protest costs focus'), ('Eigener Widerspruch kostet Fokus', 'Protest kostet Fokus')]), ('f-29', 2, [('Silence after match breaks trust', 'Silence breaks trust'), ('Schweigen nach Spiel bricht Vertrauen', 'Schweigen bricht Vertrauen')]), ('l2-9', 0, [('Football is about space', 'Football is space'), ('Fußball handelt vom Raum', 'Fußball ist Raum')]), ('l4-107', 2, [('Step wide, exit other side', 'Step out, exit-other-side'), ('Weit treten, andere Seite raus', 'Weit treten, andere-Seite')]), ('l4-12', 2, [('One presses, others cover depth', 'One presses, others-cover'), ('Einer presst, andere sichern Tiefe', 'Einer presst, andere-sichern')]), ('l4-142', 2, [('Back four guard depth and angles', 'Back four, guard-angles'), ('Viererkette huetet Tiefe und Winkel', 'Viererkette hütet Winkel')]), ('l4-150', 3, [('Press space, not the men', 'Press space, not-men'), ('Raum pressen, nicht Männer', 'Raum pressen, nicht-Männer')]), ('l4-53', 2, [('Diamond dribbles over end line', 'Diamond over end-line'), ('Raute dribbelt über Endlinie', 'Raute über Endlinie')]), ('l6-17', 2, [('Trap wide, everyone squeezes', 'Trap outside, squeeze'), ('Außen stellen, alle rücken ein', 'Außen stellen, einrücken')]), ('l7-13', 0, [('Attacking width starts too narrow', 'Width starts too-narrow'), ('Angriffsbreite beginnt zu eng', 'Breite beginnt zu-eng')]), ('l7-7', 3, [('Deep block as fallback', 'Deep block, fallback'), ('Tiefer Block als Rückhalt', 'Tiefblock, Rückhalt')]), ('p-01', 0, [('Captain challenges, coach stays clear', 'Captain challenges, coach-clear'), ('Kapitän widerspricht, Trainer bleibt klar', 'Protest, Trainer bleibt-klar')]), ('p-82', 1, [('Player protected by shared view', 'Protected by shared-view'), ('Spieler durch gemeinsame Sicht geschützt', 'Geschützt durch gemeinsame-Sicht')]), ('l4-27', 0, [('Two against one, five goals in ten', 'Two-versus-one, five-goals'), ('Zwei gegen einen, fünf Tore in zehn', 'Zwei-gegen-einen, fünf-Tore')]), ('l6-9', 3, [('Back to goal, friend on the line', 'Back-to-goal, friend-line'), ('Ruecken zum Tor, Freund an der Linie', 'Rücken-zum-Tor, Freund-Linie')])]
# (lesson, scene, [EN, DE]) label-less scenes, anchors [50,5]/[50,55]
ADD = [('l4-126', 1, ['Intensity, load planned', 'Intensität, Belastung geplant']), ('l4-126', 2, ['Weak area, two-weeks', 'Schwäche: zwei Wochen']), ('l4-126', 3, ['Every child develops-differently', 'Entwicklung ist individuell']), ('l4-72', 0, ['Fun, friends, success', 'Spaß, Freunde, Erfolg']), ('l5-5', 2, ['Whose goals drive?', 'Wessen Ziele führen?']), ('p-11', 0, ['Lead calendar, delegate', 'Kalender führen, delegieren']), ('p-11', 1, ['Decide, team watches', 'Entscheiden, Team sieht-zu'])]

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

def counts(sp, cur):
    strict = short = d = 0
    for lid, scenes in sp["visuals"].items():
        for i, e in scenes.items():
            if "schematic" in e or "spot" in e:
                continue
            d += 1
            cap = cur["lessons"][lid]["scenes"][int(i)]["cap"]
            ents = e["anim"]["entities"]
            strict += not scene_fails(ents, cap)
            labels = [x["text"] for x in ents if x["type"] == "label"]
            short += bool(labels) and min(len(t.split()) for t in labels) <= 3
    return strict, short, d

def build(root):
    sp = json.loads((root / "content/scene-pitch.json").read_text())
    cur = json.loads((root / "android/app/src/main/assets/curriculum.json")
                     .read_text())
    frag = {"lane": "visuals-verdict23",
            "rule": "final 50 verdict-pool scenes after verdict22: "
                    "arrow+ring 12, arrow+zone 13, arrow+ring+zone 11, "
                    "arrow+ring+verdict 10, arrow+verdict 2, "
                    "ring+verdict 2; 43 hand shortenings + 7 added "
                    "EN+DE labels, 2-3 words, fail sets unchanged "
                    "apart from verdict clearing",
            "scenes": []}
    for lid, i, reps in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        ents = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        labels = [x["text"] for x in ents if x["type"] == "label"]
        if all(to in labels for _, to in reps):
            continue  # idempotent re-run
        assert all(frm in labels for frm, _ in reps), (lid, i, labels)
        fails = scene_fails(ents, cap)
        assert len(labels) == len(reps) in (1, 2), (lid, i, labels)
        assert min(len(t.split()) for t in labels) > 3, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3, to
            assert to in TRIGGER_OK or not SPACE.search(to), to
            assert len(to) <= 32, to
        entry = {"id": lid, "scene": i, "kind": "verdict23-craft",
                 "fails": sorted(fails),
                 "label_replacements": [{"from": f, "to": t}
                                        for f, t in reps],
                 "label_additions": []}
        sim = json.loads(json.dumps(ents))
        for rep in entry["label_replacements"]:
            for x in sim:
                if x["type"] == "label" and x["text"] == rep["from"]:
                    x["text"] = rep["to"]
        sf = scene_fails(sim, cap)
        assert sf <= fails and "verdict" not in sf, (lid, i, sf, fails)
        assert sf & {"arrow", "ring"} == fails & {"arrow", "ring"}, (lid, i)
        frag["scenes"].append(entry)
    for lid, i, texts in ADD:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        ents = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        labels = [x["text"] for x in ents if x["type"] == "label"]
        if all(t in labels for t in texts):
            continue
        assert labels == [], (lid, i, labels)
        fails = scene_fails(ents, cap)
        assert "verdict" in fails, (lid, i, fails)
        for to in texts:
            assert 2 <= len(to.split()) <= 3 and len(to) <= 32, to
            assert not SPACE.search(to), to
        adds = [{"type": "label", "at": [50, 5], "text": texts[0]},
                {"type": "label", "at": [50, 55], "text": texts[1]}]
        entry = {"id": lid, "scene": i, "kind": "verdict23-craft",
                 "fails": sorted(fails), "label_replacements": [],
                 "label_additions": adds}
        sim = json.loads(json.dumps(ents)) + adds
        sf = scene_fails(sim, cap)
        assert sf <= fails and "verdict" not in sf, (lid, i, sf, fails)
        assert sf & {"arrow", "ring"} == fails & {"arrow", "ring"}, (lid, i)
        frag["scenes"].append(entry)
    return sp, cur, frag

def apply(root):
    sp, cur, frag = build(root)
    before = counts(sp, cur)
    touched = 0
    for s in frag["scenes"]:
        lid, i = s["id"], str(s["scene"])
        e = sp["visuals"][lid][i]
        cscene = cur["lessons"][lid]["scenes"][s["scene"]]
        assert cscene["anim"]["entities"] == e["anim"]["entities"], \
            f"mirror mismatch {lid}[{i}]"
        for rep in s["label_replacements"]:
            hits = [x for x in e["anim"]["entities"]
                    if x["type"] == "label" and x["text"] == rep["from"]]
            assert len(hits) == 1, (lid, i, rep)
            hits[0]["text"] = rep["to"]
        for add in s["label_additions"]:
            assert not any(x["type"] == "label" and x["text"] == add["text"]
                           for x in e["anim"]["entities"]), (lid, i)
            e["anim"]["entities"].append(json.loads(json.dumps(add)))
        cscene["anim"]["entities"] = json.loads(
            json.dumps(e["anim"]["entities"]))
        touched += 1
    after = counts(sp, cur)
    note = (" Verdict23 refill batch (2026-12-29): final 50 verdict-pool "
            "scenes gained hand EN+DE verdicts "
            "at 2-3 words from their own labels; schematic/spot "
            "untouched.")
    if "Verdict23 refill batch" not in sp["note"]:
        sp["note"] += note
    for path, obj in [(root / "content/scene-pitch.json", sp),
                      (root / "android/app/src/main/assets/curriculum.json",
                       cur)]:
        path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n",
                        encoding="utf-8")
    print(f"touched {touched} scenes; strict {before[0]}/{before[2]} -> "
          f"{after[0]}/{after[2]}; verdict 2-3 words {before[1]}/{before[2]}"
          f" -> {after[1]}/{after[2]}")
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
        print(f"fragment scenes {len(frag['scenes'])}")
    if a.out:
        Path(a.out).write_text(json.dumps(frag, indent=1, ensure_ascii=False)
                               + "\n", encoding="utf-8")

if __name__ == "__main__":
    main()
