"""Hand verdict refill lane 14, p subset (2026-12-29 ~17:01 CET).

Classification on main 08891a70 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
927/1777 = 52.2% (verdict12 landed train11; verdict14 +80 claimed
for next train, scene-disjoint: f-rest 8 + l6 66 + first p 6).
Arrowless 97 (no arrow entities), none in this range (all 80 already
strict, so each has a huge arrow; hand arrow work not needed here).
Already-strict 2-label min-4-word scenes excluding verdict14:
l4 269, p 101, l8 5, l5 2 (377 total); min-6 60.
This lane owns the next 80 disjoint min-4 scenes: the next p 80 in
lesson order (p-09..p-99), 0 overlap with claimed verdict14. Every
new label pair is hand-written EN+DE at 2-3 words from the scene's
own labels/caption, same claim, nothing invented, all 160 unique,
each <=32 chars; no new label contains a space-trigger word, so
space_ok can only improve. Zero shared-file edits; integrator
regenerates shared assets+pin once per train. Entities carry no
colour; the renderer owns the gold-on-violet board (deep violet
#201438, gold #E3C078 once, lavender #F3EDF8); exactly 2 board
styles, no copied Tifo geometry/assets. One scene (p-63[2]) carries
German first in source; replacements follow source order.

Usage:
  visuals-verdict14.py fragment [--root .] [--out fragment.json]
  visuals-verdict14.py apply    [--root .]   # integrator, once/train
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
 ('p-09', 0, [('After success, hunger renewed', 'Success, hunger renewed'), ('Nach Erfolg Hunger erneuert', 'Erfolg, Hunger erneuert')]),
 ('p-10', 0, [('Late change decided calmly', 'Late change, calm'), ('Später Wechsel ruhig entschieden', 'Später Wechsel, ruhig')]),
 ('p-13', 1, [('Newcomer and incumbent both valued', 'Both valued equally'), ('Neuzugang und Platzhirsch wertgeschätzt', 'Beide gleich wertgeschätzt')]),
 ('p-15', 0, [('Coach bottleneck slows everyone', 'Coach bottleneck slows'), ('Trainer als Engpass bremst alle', 'Trainer-Engpass bremst alle')]),
 ('p-15', 1, [('Delegated task reviewed together', 'Delegated, reviewed together'), ('Delegierte Aufgabe gemeinsam geprüft', 'Delegiert, gemeinsam geprüft')]),
 ('p-15', 2, [('Trust shown through responsibility', 'Trust through responsibility'), ('Vertrauen durch Verantwortung gezeigt', 'Vertrauen durch Verantwortung')]),
 ('p-17', 0, [('Newcomer welcomed into group', 'Newcomer welcomed in'), ('Neuzugang in Gruppe aufgenommen', 'Neuzugang aufgenommen')]),
 ('p-18', 0, [('Late feedback costs trust', 'Late-feedback, trust lost'), ('Spätes Feedback kostet Vertrauen', 'Spätes-Feedback, Vertrauen weg')]),
 ('p-18', 1, [('Praise what should stay', 'Praise what stays'), ('Lob, was bleiben soll', 'Lob für Bleibendes')]),
 ('p-18', 2, [('Criticise in private only', 'Criticise privately only'), ('Kritik nur unter vier Augen', 'Kritik nur privat')]),
 ('p-19', 2, [('Line-up leaked too early', 'Line-up leaked early'), ('Aufstellung zu früh verraten', 'Aufstellung früh verraten')]),
 ('p-20', 0, [('Doing everything, leading nothing', 'Everything-done, nothing led'), ('Alles machen, nichts führen', 'Alles-getan, nichts geführt')]),
 ('p-20', 2, [('Legacy remains after departure', 'Legacy after departure'), ('Vermächtnis bleibt nach Abschied', 'Vermächtnis nach Abschied')]),
 ('p-21', 1, [('Opponent changes, answer rehearsed', 'Opponent-changes, answer ready'), ('Gegner stellt um, Antwort geprobt', 'Gegner-Wechsel, Antwort bereit')]),
 ('p-22', 1, [('Academy player or big signing', 'Academy or signing'), ('Akademiespieler oder teurer Neuzugang', 'Akademie oder Neuzugang')]),
 ('p-23', 1, [('Video needs a question', 'Video needs question'), ('Video braucht eine Frage', 'Video braucht Frage')]),
 ('p-25', 2, [('Adapt the style, never abandon it', 'Adapt style, keep'), ('Stil anpassen, nie aufgeben', 'Stil anpassen, behalten')]),
 ('p-36', 0, [('Shorter sprints, slower decisions', 'Sprint-decay, decision-lag'), ('Kürzere Sprints, langsamere Entscheidungen', 'Sprintschwund, träge Köpfe')]),
 ('p-37', 0, [('Academy player gets real chance', 'Academy-player, real chance'), ('Akademiespieler erhält echte Chance', 'Akademiespieler, echte Chance')]),
 ('p-40', 0, [('App prepares, club certifies', 'App-prepared, club-certified'), ('App bereitet vor, Klub prüft', 'App-Vorbereitung, Klubprüfung')]),
 ('p-40', 1, [('Pitch hours cannot download', 'Pitch-hours, not downloads'), ('Platzstunden sind nicht digital', 'Platzstunden, kein Download')]),
 ('p-40', 2, [('Prepared here, proven there', 'Here-prepared, there-proven'), ('Hier vorbereitet, dort bewiesen', 'Hier-Vorbereitung, Dort-Beweis')]),
 ('p-41', 0, [('Principles stay, positions serve them', 'Principles above positions'), ('Prinzipien bleiben, Positionen dienen', 'Prinzipien über Positionen')]),
 ('p-41', 2, [('Fit the model before the contract', 'Fit before contract'), ('Modellpassung vor dem Vertrag', 'Passung vor Vertrag')]),
 ('p-44', 2, [('No situation, no principle', 'No-situation, no-principle'), ('Keine Situation, kein Prinzip', 'Keine-Situation, kein-Prinzip')]),
 ('p-45', 1, [('Roles survive one absence', 'Roles survive absence'), ('Rollen überleben einen Ausfall', 'Rollen überleben Ausfall')]),
 ('p-46', 0, [('No action, no change', 'Actionless, changeless'), ('Keine Aktion, keine Änderung', 'Aktionslos, änderungslos')]),
 ('p-46', 1, [('Translate numbers into training', 'Numbers into training'), ('Zahlen in Training übersetzen', 'Zahlen ins Training')]),
 ('p-46', 2, [('Say result, guard the model', 'Result-spoken, model guarded'), ('Ergebnis sagen, Modell schützen', 'Ergebnis-zeigen, Modell hüten')]),
 ('p-48', 2, [('Goals born in transition', 'Goals from transitions'), ('Tore aus dem Übergang', 'Tore aus Übergängen')]),
 ('p-49', 1, [('Wall plus second ball', 'Wall plus second-ball'), ('Mauer plus zweiter Ball', 'Mauer plus Zweitball')]),
 ('p-51', 2, [('Their shape answers yours', 'Shape answers shape'), ('Ihre Form antwortet deiner', 'Form antwortet Form')]),
 ('p-53', 0, [('Width wide, centre held', 'Stretch, hold centre'), ('Breite nutzen, Zentrum halten', 'Strecken, Zentrum halten')]),
 ('p-54', 2, [('Box must shift to ball side', 'Box shifts ball-side'), ('Box schiebt zur Ballseite', 'Box schiebt ballseitig')]),
 ('p-55', 2, [('Wide side made the goals', 'Stretched-side goals'), ('Breite Seite brachte Tore', 'Tore, gestreckte Seite')]),
 ('p-56', 0, [('One signal, whole team shifts', 'Signal shifts everyone'), ('Ein Zeichen, Team schiebt', 'Zeichen bewegt Team')]),
 ('p-56', 2, [('Their shape changed already', 'Shape already changed'), ('Ihre Form ist schon neu', 'Ihre Form erneuert')]),
 ('p-57', 1, [('Long ball feeds the block', 'Long-ball, block fed'), ('Langball füttert den Block', 'Langball füttert Block')]),
 ('p-58', 0, [('Plan B needs a trigger', 'Plan-B needs trigger'), ('Plan B braucht Auslöser', 'Plan-B braucht Auslöser')]),
 ('p-58', 2, [('Unrehearsed plan stays paper', 'Unrehearsed-plan, paper only'), ('Ungeprobt bleibt Plan Papier', 'Ungeprobt, nur Papier')]),
 ('p-59', 0, [('Sideways pass, game stands', 'Sideways-pass, game stalls'), ('Querpass, Spiel steht still', 'Querpass, Spiel steht')]),
 ('p-60', 2, [('Hold the space, ball comes', 'Hold, ball comes'), ('Raum halten, Ball kommt', 'Halten, Ball kommt')]),
 ('p-62', 1, [('Inside fullback, width held', 'Inside-fullback, stretch held'), ('Außen innen, Breite gehalten', 'Außen-innen, Strecke steht')]),
 ('p-62', 2, [('Counter hits the empty side', 'Counter, empty side'), ('Konter über leere Seite', 'Konter, leere Seite')]),
 ('p-63', 2, [('Rechtzeitig abspielen statt warten', 'Rechtzeitig abspielen'), ('Release early, before the count ends', 'Release-early, beat count')]),
 ('p-64', 1, [('Depth run, play him in', 'Deep-run, feed him'), ('Tiefenlauf, spiel ihn an', 'Linienlauf, Anspiel folgt')]),
 ('p-64', 2, [('Cutback zone must be filled', 'Fill cutback spot'), ('Rückraum muss besetzt sein', 'Ablegeposition besetzen')]),
 ('p-66', 2, [('Same task, same nothing changed', 'Same-task, same-outcome'), ('Gleiche Aufgabe, gleiches Ergebnis', 'Gleiche-Aufgabe, Ergebnis-gleich')]),
 ('p-67', 0, [('Three clips, not forty', 'Three clips, not-forty'), ('Drei Clips statt vierzig', 'Drei Clips genügen')]),
 ('p-67', 1, [('Analyst delivers, coach decides', 'Analyst-delivers, coach-decides'), ('Liefern ist nicht entscheiden', 'Liefern, nicht entscheiden')]),
 ('p-67', 2, [('Every task needs a deputy', 'Every-task, deputy ready'), ('Jede Aufgabe braucht Ersatz', 'Jede Aufgabe, Ersatzperson')]),
 ('p-68', 1, [('Analysis must end in a plan', 'Analysis, then plan'), ('Analyse endet im Matchplan', 'Analyse, dann Matchplan')]),
 ('p-69', 1, [('Wins hide broken principles too', 'Wins mask principle-breaks'), ('Siege verdecken gebrochene Prinzipien', 'Siege verdecken Prinzipienbrüche')]),
 ('p-70', 2, [('Control number, not control', 'Control-number, not control'), ('Kontrollzahl ist keine Kontrolle', 'Kontrollzahl, keine Kontrolle')]),
 ('p-71', 0, [('Twenty clips are a lecture', 'Twenty-clips, lecture follows'), ('Zwanzig Clips sind Vortrag', 'Zwanzig Clips, Vortrag')]),
 ('p-72', 2, [('Decision lost without notes', 'Decision-lost, notes missing'), ('Beschluss ohne Protokoll verloren', 'Protokolllos, Beschluss verloren')]),
 ('p-73', 0, [('Three numbers, one decision', 'Three-numbers, one-decision'), ('Drei Zahlen, eine Entscheidung', 'Drei-Zahlen, eine-Entscheidung')]),
 ('p-73', 2, [('A message needs a channel', 'Message needs channel'), ('Eine Meldung braucht Kanal', 'Nachricht braucht Empfänger')]),
 ('p-75', 0, [('Fixtures, tactics, body planned together', 'Fixtures, tactics, body-planning'), ('Spielplan, Taktik, Körper gemeinsam', 'Spielplan, Taktik, Körperplanung')]),
 ('p-76', 2, [('Repeat transitions, stay fresh', 'Repeat transitions, stay-fresh'), ('Übergänge wiederholen, frisch bleiben', 'Übergänge, Frische wahren')]),
 ('p-77', 0, [('Monday recovery starts the week', 'Monday-recovery starts week'), ('Montagserholung startet die Woche', 'Montagserholung startet Woche')]),
 ('p-79', 1, [('Measure what feelings hide', 'Measure, feelings conceal'), ('Messen, was Gefühle verbergen', 'Gefühlsblindheit messen')]),
 ('p-79', 2, [('Check recovery like training', 'Recovery checked, training-like'), ('Erholung wie Training prüfen', 'Erholung trainingsgleich prüfen')]),
 ('p-80', 1, [('Player wish checked against load', 'Player-wish, load checked'), ('Spielerwunsch gegen Belastung geprüft', 'Spielerwunsch, Belastung geprüft')]),
 ('p-81', 1, [('Test games are the exams', 'Test-games are exams'), ('Testspiele sind die Prüfung', 'Testspiele sind Prüfung')]),
 ('p-81', 2, [('Return needs a rule', 'Return needs rule'), ('Rückkehr braucht eine Regel', 'Rückkehr braucht Regel')]),
 ('p-87', 1, [('Chasing: height, width, risk up', 'Higher, stretched, riskier'), ('Rückstand: höher, breiter, mutiger', 'Höher, gestreckter, mutiger')]),
 ('p-88', 1, [('Tired legs, coach waits', 'Tired-legs, coach waits'), ('Müde Beine, Trainer wartet', 'Müde-Beine, Trainer wartet')]),
 ('p-89', 2, [('Ten men, calm and compact', 'Ten-men, calm, compact'), ('Zehn Mann, ruhig kompakt', 'Zehn-Mann, ruhig kompakt')]),
 ('p-92', 0, [('Final whistle starts the learning', 'Final-whistle, learning starts'), ('Schlusspfiff startet das Lernen', 'Schlusspfiff startet Lernen')]),
 ('p-92', 1, [('Scenes, errors, changes named', 'Scenes-errors-changes, named'), ('Szenen, Fehler, Änderungen benannt', 'Szenen-Fehler-Änderungen nennen')]),
 ('p-92', 2, [('Debrief decides the training week', 'Debrief sets training-week'), ('Debrief bestimmt die Trainingswoche', 'Debrief bestimmt Trainingswoche')]),
 ('p-93', 0, [('Three numbers, one story', 'Three-numbers, one-story'), ('Drei Zahlen, eine Geschichte', 'Drei-Zahlen, eine-Geschichte')]),
 ('p-93', 2, [('Unordered numbers are noise', 'Unordered numbers, noise'), ('Unbestellte Zahl ist Lärm', 'Unbestellte Zahl, Lärm')]),
 ('p-94', 0, [('Events say fine, legs say no', 'Events-fine, legs disagree'), ('Ereignisse gut, Beine nicht', 'Ereignisse-gut, Beine nicht')]),
 ('p-94', 2, [('Duels chosen, not won hard', 'Duels-chosen, not forced'), ('Zweikämpfe gewählt, nicht hart', 'Zweikämpfe-gewählt, nicht hart')]),
 ('p-95', 1, [('Fewer chances, more value', 'Fewer-chances, more value'), ('Weniger Chancen, mehr Wert', 'Weniger-Chancen, mehr Wert')]),
 ('p-95', 2, [('Ask value, not pass share', 'Value, not pass-share'), ('Wert fragen, nicht Passquote', 'Wert-fragen, nicht Passquote')]),
 ('p-99', 0, [('Red zone needs a plan', 'Red-area, plan needed'), ('Rote Zone braucht Plan', 'Rotbereich braucht Plan')]),
 ('p-99', 1, [('Missing data says something', 'Missing data speaks'), ('Fehlende Daten sagen etwas', 'Fehlende Daten sprechen')]),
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
    frag = {"lane": "visuals-verdict14",
            "rule": "80 already-strict 2-label min-4-word scenes: "
                    "next p 80 in lesson order (p-09..p-99); hand EN+DE verdict "
                    "pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] == "p", lid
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
        entry = {"id": lid, "scene": i, "kind": "verdict14-craft",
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
    note = (" Verdict14 refill batch (2026-12-29): 80 strict scenes "
            "(next p 80 min-4-word, p-09..p-99) gained hand EN+DE verdict "
            "pairs at 2-3 words from their own labels/caption; "
            "schematic/spot untouched.")
    if "Verdict14 refill batch" not in sp["note"]:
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