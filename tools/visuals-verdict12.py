#!/usr/bin/env python3
"""Hand verdict refill lane 12, min-4 a-rest+f subset (2026-12-29 ~16:01 CET).

Classification on main a57421e3 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict
1443/1777 = 81.2%, verdict 2-3 words 767/1777 = 43.2% landed
(verdict10 landed train9; verdict12 +80 ready in queue for train10,
scene-disjoint: its l3 63 + first a 17). Already-strict 2-label
min-4-word scenes excluding verdict12: a-rest 48, f 40, l4 269,
l6 66, p 107, l8 5, l5 2 (537 total); min-6 60, single-label 36.
This lane owns the next 80 disjoint min-4 scenes: all a-rest 48 +
first f 32, 0 overlap with queued verdict12. Every new label pair
is hand-written EN+DE at 2-3 words from the scene's own
labels/caption, same claim, nothing invented; no new label
contains a space-trigger word, so space_ok can only improve.
Zero shared-file edits; integrator regenerates shared assets+pin
once per train. Entities carry no colour; the renderer owns the
gold-on-violet board (deep violet #201438, gold #E3C078 once,
lavender #F3EDF8); exactly 2 board styles, no copied Tifo
geometry/assets.

Usage:
  visuals-verdict12.py fragment [--root .] [--out fragment.json]
  visuals-verdict12.py apply    [--root .]   # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene (asserted
before mutating), is idempotent, prints before/after strict + verdict
2-3-word counts. It does not touch pins.
"""

import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)
# (lesson, scene, [(EN from, to), (DE from, to)])
HAND = [
 ('a-10', 0, [('Unread briefing helps nobody', 'Unread briefing, useless'), ('Ungelesenes Briefing hilft nicht', 'Ungelesenes Briefing, nutzlos')]),
 ('a-10', 2, [('Same routine, always on time', 'Same routine, punctual'), ('Gleicher Ablauf, immer pünktlich', 'Gleicher Ablauf, pünktlich')]),
 ('a-11', 1, [('Unclear briefing changes nothing', 'Unclear briefing, ineffective'), ('Unklares Briefing ändert nichts', 'Unklares Briefing, wirkungslos')]),
 ('a-13', 1, [('Same session, different cost', 'Same session, costlier'), ('Gleiche Einheit, andere Kosten', 'Gleiche Einheit, Kostenfrage')]),
 ('a-13', 2, [('Less load, fresher Saturday', 'Less load, fresher'), ('Weniger Last, frischer Samstag', 'Weniger Last, frischer')]),
 ('a-14', 1, [('Recovery is training too', 'Recovery counts too'), ('Regeneration ist auch Training', 'Regeneration zählt mit')]),
 ('a-14', 2, [('Hardest far from matchday', 'Hardest, farthest matchday'), ('Am härtesten fern vom Spieltag', 'Härteste Einheit, spielfern')]),
 ('a-16', 0, [('Heavy legs, slower first step', 'Heavy legs, slow'), ('Schwere Beine, langsamer Antritt', 'Schwere Beine, langsam')]),
 ('a-16', 1, [('Small dose, faster start', 'Small dose, quicker'), ('Kleine Dosis, schneller Antritt', 'Kleine Dosis, schneller')]),
 ('a-16', 2, [('Light work, fresh legs', 'Light work, freshness'), ('Leichte Arbeit, frische Beine', 'Leichte Arbeit, Frische')]),
 ('a-18', 1, [('Screen before the season', 'Screen early, save'), ('Frühes Screening rettet Saison', 'Frühes Screening, Rettung')]),
 ('a-18', 2, [('Ask the quiet player', 'Ask quiet player'), ('Frag den stillen Spieler', 'Stillen Spieler fragen')]),
 ('a-20', 0, [('Poor sleep, reduced load', 'Poor sleep, reduce'), ('Schlechter Schlaf, weniger Last', 'Schlechter Schlaf, reduzieren')]),
 ('a-20', 1, [('Recovery is half training', 'Recovery, half training'), ('Erholung ist halbes Training', 'Erholung, halbes Training')]),
 ('a-20', 2, [('Ask about sleep daily', 'Ask sleep daily'), ('Frag täglich nach dem Schlaf', 'Täglich Schlaf erfragen')]),
 ('a-21', 0, [('Empty tank, tired winger', 'Empty tank, tired'), ('Leerer Tank, müder Flügel', 'Leerer Tank, müde')]),
 ('a-21', 1, [('Half the plate fuels work', 'Half plate, fuel'), ('Halber Teller gibt Energie', 'Halber Teller, Energie')]),
 ('a-21', 2, [('Eat soon after full time', 'Eat after full-time'), ('Iss bald nach Abpfiff', 'Nach Abpfiff essen')]),
 ('a-22', 1, [('Drink before thirst arrives', 'Drink before thirst'), ('Trink, bevor Durst kommt', 'Vor Durst trinken')]),
 ('a-22', 2, [('Plan the meal after', 'Plan post-match meal'), ('Plane das Essen danach', 'Essen danach planen')]),
 ('a-23', 0, [('Four signals, single verdict', 'Four signals, verdict'), ('Vier Signale, ein Urteil', 'Vier Signale, Urteil')]),
 ('a-23', 1, [('Three signals expose hiding', 'Signals expose hiding'), ('Drei Signale entlarven ihn', 'Signale entlarven Verstecken')]),
 ('a-23', 2, [('Morning check, thirty seconds', 'Morning check, seconds'), ('Morgencheck in dreißig Sekunden', 'Morgencheck, dreißig Sekunden')]),
 ('a-24', 0, [('Three opinions, no decider', 'Three opinions, undecided'), ('Drei Meinungen, kein Entscheider', 'Drei Meinungen, unentschieden')]),
 ('a-24', 1, [('Handover in one sentence', 'Handover, one sentence'), ('Übergabe als ein klarer Satz', 'Übergabe, ein Satz')]),
 ('a-33', 0, [('Armband needs a voice', 'Armband needs voice'), ('Die Binde braucht Stimme', 'Binde braucht Stimme')]),
 ('a-33', 2, [('Four voices, one team', 'Four voices, team'), ('Vier Stimmen, ein Team', 'Vier Stimmen, Mannschaft')]),
 ('a-34', 0, [('First action, not the trophy', 'First action matters'), ('Erste Aktion statt Pokal', 'Erste Aktion zählt')]),
 ('a-35', 0, [('Showing everything shows nothing', 'Showing everything, nothing'), ('Alles zeigen heißt nichts zeigen', 'Alles zeigen, nichts')]),
 ('a-35', 2, [('Right clip, right moment', 'Right clip, moment'), ('Richtiger Clip, richtiger Moment', 'Richtiger Clip, Moment')]),
 ('a-36', 0, [('Unread report helps nobody', 'Unread report, useless'), ('Ungelesener Bericht hilft niemandem', 'Ungelesener Bericht, nutzlos')]),
 ('a-37', 0, [('Safe passes, no danger', 'Safe passes, harmless'), ('Sichere Pässe, keine Gefahr', 'Sichere Pässe, harmlos')]),
 ('a-37', 1, [('Check what was counted', 'Check counted what'), ('Prüf, was gezählt wurde', 'Gezähltes prüfen')]),
 ('a-38', 0, [('High line leaves space behind', 'High line, exposed'), ('Hohe Kette, Raum dahinter', 'Hohe Kette, verwundbar')]),
 ('a-38', 1, [('Compact team, shorter pitch', 'Compact team, shorter'), ('Kompaktes Team, kürzerer Platz', 'Kompaktes Team, kürzer')]),
 ('a-38', 2, [('Start early, arrive first', 'Start early, first'), ('Früh starten, zuerst da sein', 'Früh starten, erster')]),
 ('a-39', 0, [('One pattern, one measure', 'One pattern, measure'), ('Ein Muster, eine Maßnahme', 'Ein Muster, Maßnahme')]),
 ('a-41', 0, [('Third corner, second goal conceded', 'Third corner, conceded'), ('Dritte Ecke, zweites Gegentor', 'Dritte Ecke, Gegentor')]),
 ('a-43', 2, [('Sitting deep invites defeat', 'Sitting deep, defeat'), ('Tief stehen lädt zur Niederlage', 'Tief stehen, Niederlage')]),
 ('a-44', 0, [('Behind yet playing unchanged', 'Behind, unchanged approach'), ('Hinten und trotzdem unveraendert', 'Hinten, unveränderter Ansatz')]),
 ('a-45', 0, [('Say less, keep more', 'Say less, retain'), ('Weniger sagen, mehr behalten', 'Weniger sagen, behalten')]),
 ('a-45', 2, [('Ask team, hear diagnosis', 'Ask team, diagnosis'), ('Frag Team, hör Diagnose', 'Team fragen, Diagnose')]),
 ('a-46', 0, [('Vague request, vague analysis', 'Vague request, vagueness'), ('Vage Anfrage, vage Analyse', 'Vage Anfrage, Unklarheit')]),
 ('a-48', 0, [('Question too big, silence', 'Question too big'), ('Frage zu groß, Stille', 'Frage zu groß')]),
 ('a-48', 2, [('Coach answers his own question', 'Coach answers himself'), ('Trainer beantwortet sich selbst', 'Trainer antwortet selbst')]),
 ('a-49', 2, [('Shoulder check before receiving', 'Shoulder check first'), ('Schulterblick vor dem Annehmen', 'Schulterblick zuerst')]),
 ('a-52', 1, [('All talk, nobody writes', 'All talk, unwritten'), ('Alle reden, niemand schreibt', 'Alle reden, ungeschrieben')]),
 ('a-55', 1, [('Review, note, change one thing', 'Review, change one'), ('Prüfen, notieren, eins ändern', 'Prüfen, eins ändern')]),
 ('f-02', 0, [('Philosophy written before pressure', 'Philosophy before pressure'), ('Philosophie vor dem Druck notiert', 'Philosophie vor Druck')]),
 ('f-02', 1, [('Behind, yet principles still guide', 'Behind, principles guide'), ('Rückstand, Prinzipien führen weiter', 'Rückstand, Prinzipien führen')]),
 ('f-03', 2, [('Repetition hidden inside the game', 'Repetition inside game'), ('Wiederholung, versteckt im Spiel', 'Wiederholung im Spiel')]),
 ('f-06', 0, [('Three questions, one notebook', 'Three questions, notebook'), ('Drei Fragen, ein Heft', 'Drei Fragen, Heft')]),
 ('f-06', 1, [('Notes beat the first feeling', 'Notes beat feeling'), ('Notizen schlagen das Gefühl', 'Notizen schlagen Gefühl')]),
 ('f-07', 3, [('Seven left: compact, cover, continue', 'Seven left, compact'), ('Sieben übrig: kompakt weiter', 'Sieben übrig, kompakt')]),
 ('f-08', 1, [('Post rebound keeps offside alive', 'Post rebound, offside'), ('Pfostenabpraller hält Abseits lebendig', 'Pfostenabpraller, Abseits lebt')]),
 ('f-09', 3, [('Handball that never was one', "Handball that wasn't"), ('Handspiel, das keines war', 'Handspiel, keines gewesen')]),
 ('f-10', 3, [('Throw-in switches the opponent', 'Throw-in switches opponent'), ('Einwurf wechselt den Gegner aus', 'Einwurf wechselt Gegner')]),
 ('f-12', 1, [('The planned change, ready early', 'Planned change, early'), ('Geplanter Wechsel, früh bereit', 'Geplanter Wechsel, früh')]),
 ('f-12', 2, [('Compact, braver, roles clear', 'Compact, braver, clear'), ('Kompakt, mutiger, Rollen klar', 'Kompakt, mutiger, klar')]),
 ('f-17', 2, [('Principles, not the shape', 'Principles over shape'), ('Prinzipien statt der Form', 'Prinzipien statt Form')]),
 ('f-18', 2, [('Lone pressing gets played around', 'Lone pressing, bypassed'), ('Allein pressen wird ausgespielt', 'Alleinpressing, ausgespielt')]),
 ('f-19', 2, [('One problem, one behaviour', 'One problem, behaviour'), ('Ein Problem, ein Verhalten', 'Ein Problem, Verhalten')]),
 ('f-22', 1, [('Sideways, then into depth', 'Sideways, then forward'), ('Quer, dann in die Tiefe', 'Quer, dann vorwärts')]),
 ('f-23', 2, [('One error, everyone freezes', 'One error, standstill'), ('Ein Fehler, alle frieren ein', 'Ein Fehler, Erstarren')]),
 ('f-24', 0, [('Which problem does it solve', 'Which problem solved?'), ('Welches Problem löst sie', 'Welches Problem gelöst?')]),
 ('f-24', 2, [('Rule rewards the wrong pass', 'Rule rewards wrong'), ('Regel belohnt den Querpass', 'Regel belohnt Falsches')]),
 ('f-26', 0, [('Seven points, nothing sticks', 'Seven points, forgotten'), ('Sieben Punkte, nichts bleibt', 'Sieben Punkte, vergessen')]),
 ('f-27', 1, [('Name the behaviour, see it repeated', 'Name behaviour, repeat'), ('Verhalten nennen, Wiederholung sehen', 'Verhalten nennen, wiederholen')]),
 ('f-28', 2, [('Ask where he stood', 'Ask his position'), ('Frag, wo er stand', 'Seine Position erfragen')]),
 ('f-30', 0, [('No behaviour, no slogan', 'No behaviour, slogan'), ('Kein Verhalten, kein Slogan', 'Kein Verhalten, Slogan')]),
 ('f-37', 0, [('Many touches, little talk', 'Many touches, quiet'), ('Viele Kontakte, wenig Reden', 'Viele Kontakte, ruhig')]),
 ('f-37', 1, [('Clear task, not substitution', 'Clear task matters'), ('Klare Aufgabe statt Auswechslung', 'Klare Aufgabe zählt')]),
 ('f-39', 1, [('Criteria before the squad', 'Criteria before squad'), ('Kriterien vor dem Kader', 'Kriterien vor Kader')]),
 ('f-39', 2, [('Next ball, forward again', 'Next ball, forward'), ('Nächster Ball, wieder vor', 'Nächster Ball, vorwärts')]),
 ('f-41', 1, [('Bench truth, face to face', 'Bench truth, directly'), ('Bankwahrheit, Auge in Auge', 'Bankwahrheit, direkt gesagt')]),
 ('f-42', 1, [('Birth months on the list', 'Birth months listed'), ('Geburtsmonate auf der Liste', 'Geburtsmonate aufgelistet')]),
 ('f-43', 0, [('Watch with a question ready', 'Watch, question ready'), ('Schauen mit klarer Frage', 'Schauen, Frage bereit')]),
 ('f-43', 3, [('Judge by clear criteria', 'Judge by criteria'), ('Bewerten nach klaren Kriterien', 'Nach Kriterien bewerten')]),
 ('f-44', 0, [('Log events, judge nothing yet', 'Log events, unjudged'), ('Notieren, noch nicht deuten', 'Ereignisse notieren, unbewertet')]),
 ('f-44', 2, [('Note the chance, not the blame', 'Chance, not blame'), ('Chance notieren, nicht Schuld', 'Chance statt Schuld')]),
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
    frag = {"lane": "visuals-verdict12",
            "rule": "80 already-strict 2-label min-4-word scenes: "
                    "all a-rest 48 + first f 32; hand EN+DE verdict "
                    "pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] in ("a", "f"), lid
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        ents = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        labels = [x["text"] for x in ents if x["type"] == "label"]
        if all(to in labels for _, to in reps):
            continue  # idempotent re-run
        assert all(frm in labels for frm, _ in reps), (lid, i, labels)
        fails = scene_fails(ents, cap)
        assert not fails, (lid, i, fails)
        assert len(labels) == 2 and \
            min(len(t.split()) for t in labels) == 4, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
        entry = {"id": lid, "scene": i, "kind": "verdict12-craft",
                 "fails": [],
                 "label_replacements": [{"from": f, "to": t} for f, t in reps]}
        sim = json.loads(json.dumps(ents))
        for rep in entry["label_replacements"]:
            for x in sim:
                if x["type"] == "label" and x["text"] == rep["from"]:
                    x["text"] = rep["to"]
        assert not scene_fails(sim, cap), (lid, i)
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
        cscene["anim"]["entities"] = json.loads(
            json.dumps(e["anim"]["entities"]))
        touched += 1
    after = counts(sp, cur)
    note = (" Verdict12 refill batch (2026-12-29): 80 strict scenes "
            "(48 a-rest + 32 f min-4-word) gained hand EN+DE verdict "
            "pairs at 2-3 words from their own labels/caption; "
            "schematic/spot untouched.")
    if "Verdict12 refill batch" not in sp["note"]:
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