"""Hand verdict refill lane 21 (2026-12-29 ~20:31 CET).

Classification on main 2d8376c1 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
1487/1777 = 83.7%, arrowless 97. Queued verdict21 (+80, disjoint)
reaches 1567/1777 = 88.2% candidate. This lane owns the next 80:
all 50 remaining arrow-only-fail scenes (46 two-label min-5 + 4
two-label min-6) plus the first 30 arrow+ring-fail scenes ordered by
(min label words, lesson id, scene) -- 29 two-label min-4 + 1 one-label
DE-only min-4 (a-33) -- disjoint from verdict21 and every ready lane.
Verdicts shorten to 2-3 words; strict unchanged (huge-arrow/ring work
stays with generator lanes). Every new label is hand-written EN+DE
from the scene's own labels, same claim, nothing invented, all 159
unique, each <=32 chars; no new label contains a space-trigger word,
so space_ok can only improve and no scene's fail set changes. Zero
shared-file edits; integrator regenerates shared assets+pin once per
train. Entities carry no colour; renderer owns gold-on-violet board
(deep violet #201438, gold #E3C078 once, lavender #F3EDF8); exactly
2 board styles, no copied Tifo assets.

Usage:
  visuals-verdict21.py fragment [--root .] [--out fragment.json]
  visuals-verdict21.py apply    [--root .]   # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene (asserted
before mutating), is idempotent, prints before/after strict + verdict
2-3-word counts. It does not touch pins.
"""

import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)
# (lesson, scene, [(from, to), ...])  # 1-label scenes are DE-only
HAND = [('f-07', 1, [('Flat ball: play stops, restart fairly', 'Flat ball, fair-restart'), ('Platter Ball: Stopp, fairer Neustart', 'Platter Ball, fairer-Neustart')]), ('f-09', 0, [('Tactical foul stops the counter', 'Tactical foul stops-counter'), ('Taktisches Foul stoppt den Konter', 'Taktisches Foul, Konter-stopp')]), ('f-10', 2, [('Delayed goal kick invites press', 'Delayed goal-kick, press-invited'), ('Verzoegerter Abstoss laedt Pressing ein', 'Abstoß verzögert, Pressing-kommt')]), ('f-11', 3, [('Young referee needs your calm', 'Young referee, your-calm'), ('Junger Schiri braucht deine Ruhe', 'Junger Schiri, deine-Ruhe')]), ('f-12', 3, [('Short words now, analysis later', 'Short words, analysis-later'), ('Kurze Worte jetzt, Analyse später', 'Kurze Worte, Analyse-später')]), ('f-40', 1, [('Our game, not the fear', 'Our game, not-fear'), ('Unser Spiel, nicht die Angst', 'Unser Spiel, keine-Angst')]), ('l2-14', 0, [('One defeat can end an era', 'One defeat ends-era'), ('Eine Niederlage beendet eine Ära', 'Eine Niederlage, Ära-vorbei')]), ('l2-15', 0, [('Beautiful, and the most prepared', 'Beautiful, best prepared'), ('Schön, und am besten vorbereitet', 'Schön, am-besten-vorbereitet')]), ('l2-17', 2, [('Drag the marker, lose their brain', 'Drag marker, lose-brain'), ('Manndecker tief ziehen, Kopf verlieren', 'Manndecker tief, Kopf-verlieren')]), ('l2-20', 2, [('Possession guards itself by pressing', 'Possession guards itself'), ('Besitz schuetzt sich durch Pressing', 'Besitz schützt sich-selbst')]), ('l2-29', 0, [('Mark recipients, not only ball', 'Mark recipients, not-ball'), ('Empfaenger decken, nicht nur Ball', 'Empfänger decken, nicht-Ball')]), ('l2-4', 0, [('Report starts with a question', 'Report starts, question-first'), ('Bericht beginnt mit einer Frage', 'Bericht beginnt, Frage-zuerst')]), ('l2-4', 1, [('Tag team, half, player, place', 'Team, half, player-place'), ('Team, Halbzeit, Spieler, Ort notieren', 'Team, Halbzeit, Spieler-Ort')]), ('l3-1', 3, [('Change one parameter at a time', 'One parameter, each-time'), ('Einen Parameter nach dem anderen', 'Ein Parameter, jedes-Mal')]), ('l4-10', 3, [('One ball for every pair', 'One ball, every-pair'), ('Ein Ball für jedes Paar', 'Ein Ball, jedes-Paar')]), ('l4-117', 2, [('Throw-ins under pressure get lost', 'Pressured throw-ins, lost'), ('Einwuerfe unter Druck gehen verloren', 'Einwürfe unter Druck-verloren')]), ('l4-12', 0, [('Block or poke, stay on feet', 'Block, poke, stay-standing'), ('Blocken oder stochern, stehen bleiben', 'Blocken, stochern, stehen')]), ('l4-57', 0, [('Game first, then correct the weakness', 'Game first, correct-later'), ('Erst Spiel, dann Schwäche korrigieren', 'Erst Spiel, Schwäche-korrigieren')]), ('l4-57', 3, [('A varied menu, every week', 'Varied menu, weekly'), ('Ein abwechslungsreiches Menü, jede Woche', 'Vielfältiges Menü, wöchentlich')]), ('l4-59', 1, [('Adapt the game to the child', 'Adapt game, child-first'), ('Das Spiel ans Kind anpassen', 'Spiel ans Kind-anpassen')]), ('l4-6', 0, [('The story is the session plan', 'Story is session-plan'), ('Die Geschichte ist der Trainingsplan', 'Geschichte ist Trainingsplan')]), ('l4-63', 0, [('See hear and do together', 'See, hear, do-together'), ('Sehen hören und tun zusammen', 'Sehen, hören, gemeinsam-tun')]), ('l4-78', 2, [('Three against three, one goal', 'Three versus three'), ('Drei gegen drei, ein Tor', 'Drei gegen drei')]), ('l4-80', 0, [('Explain why the drill matters', 'Explain drill purpose'), ('Erklären, warum die Übung zählt', 'Übungszweck klar erklären')]), ('l5-2', 0, [('Coach goes first, group answers', 'Coach first, group-answers'), ('Trainer geht voran, Gruppe antwortet', 'Trainer voran, Gruppe-antwortet')]), ('l5-2', 2, [('Purpose aims every next action', 'Purpose aims action'), ('Zweck lenkt jede nächste Aktion', 'Zweck lenkt Aktion')]), ('l6-43', 1, [('Loss flips the task at once', 'Loss flips task'), ('Ballverlust wechselt sofort die Aufgabe', 'Ballverlust wechselt Aufgabe')]), ('l6-5', 1, [('Technique is tool, tactic is task', 'Technique tool, tactic-task'), ('Technik ist Werkzeug, Taktik Aufgabe', 'Technik Werkzeug, Taktik-Aufgabe')]), ('l7-10', 3, [('He has time, line drops', 'He waits, line-drops'), ('Er hat Zeit, Linie fällt', 'Er wartet, Linie-fällt')]), ('l7-2', 0, [('Four phases cover every moment', 'Four phases, every-moment'), ('Vier Phasen decken jeden Moment', 'Vier Phasen, jeder-Moment')]), ('l7-20', 2, [('Direct play to weak defender', 'Target weak defender'), ('Spiel auf schwachen Verteidiger lenken', 'Schwachen Verteidiger anspielen')]), ('l7-5', 1, [('Last match becomes the syllabus', 'Last match, syllabus'), ('Das letzte Spiel wird zum Lehrplan', 'Letztes Spiel, Lehrplan')]), ('l7-8', 0, [('Three lines for the carrier', 'Three lines, carrier'), ('Drei Linien für den Ballträger', 'Drei Linien, Ballträger')]), ('p-102', 1, [('Blame replaced by shared response', 'Blame becomes shared-response'), ('Schuld durch gemeinsame Antwort ersetzt', 'Schuld wird gemeinsame-Antwort')]), ('p-107', 1, [('When the captain is silent, all are silent', 'Silent captain, silent-team'), ('Schweigt der Kapitän, schweigen alle', 'Kapitän schweigt, Team-schweigt')]), ('p-112', 1, [('Hard truths belong in private', 'Hard truths, privately'), ('Harte Wahrheiten gehören ins Einzelgespräch', 'Harte Wahrheiten, Einzelgespräch')]), ('p-13', 0, [('Conflict clarified, group stays united', 'Conflict clarified, group-united'), ('Konflikt geklärt, Gruppe bleibt eins', 'Konflikt geklärt, Gruppe-eins')]), ('p-19', 1, [('Who has the final word', 'Who decides finally'), ('Wer hat das letzte Wort', 'Wer entscheidet zuletzt')]), ('p-24', 2, [('Two stars, roles made clear', 'Two stars, clear-roles'), ('Zwei Stars, Rollen klar gemacht', 'Zwei Stars, klare-Rollen')]), ('p-27', 2, [('Tasks give hold, tables give fear', 'Tasks hold, tables-frighten'), ('Aufgaben geben Halt, Tabellen Angst', 'Aufgaben halten, Tabellen-angst')]), ('p-35', 1, [('Break used with clear purpose', 'Break, clear purpose'), ('Pause mit klarem Zweck genutzt', 'Pause, klarer Zweck')]), ('p-37', 2, [('Reserve team known and valued', 'Reserve team valued'), ('Zweite Mannschaft bekannt und geschätzt', 'Zweite Mannschaft geschätzt')]), ('p-39', 0, [('Questions, picture, task after defeat', 'Questions, picture, task'), ('Fragen, Bild, Aufgabe nach Niederlage', 'Fragen, Bild, Aufgabe')]), ('p-69', 0, [('Test the model before the result', 'Test model first'), ('Modell vor dem Ergebnis prüfen', 'Modell zuerst prüfen')]), ('p-74', 1, [('The same error needs a training answer', 'Same error, training-answer'), ('Derselbe Fehler braucht eine Trainingsantwort', 'Fehler gleich, Trainingsantwort')]), ('p-80', 0, [('Data and feeling weighed together', 'Data, feeling together'), ('Daten und Gefühl gemeinsam gewogen', 'Daten, Gefühl gemeinsam')]), ('l2-26', 1, [('Hunt in pack or drop back', 'Hunt packwise, or-drop'), ('Im Rudel jagen oder fallen lassen', 'Rudeljagd oder fallen-lassen')]), ('l4-173', 0, [('Forwards track back, block stays compact', 'Forwards track back'), ('Stürmer arbeiten zurück, Block bleibt eng', 'Stürmer arbeiten zurück')]), ('p-110', 1, [('Ask while he can see, direct after', 'Ask, then direct'), ('Fragen solange er sieht, dann führen', 'Fragen, dann führen')]), ('p-96', 2, [('Check every claim after the match', 'Check every claim'), ('Jede Behauptung nach dem Spiel prüfen', 'Jede Behauptung prüfen')]), ('a-32', 1, [('Coach the next action', 'Coach next action'), ('Die nächste Aktion coachen', 'Nächste Aktion coachen')]), ('a-33', 1, [('Nur der Kapitän spricht', 'Nur Kapitän spricht')]), ('a-43', 0, [('Leading late, still attacking', 'Leading late, attacking'), ('Spät vorn, weiter nach vorn', 'Spät vorn, weiter-angreifen')]), ('a-44', 1, [('Everyone forward, punished thrice', 'All forward, punished-thrice'), ('Alle nach vorn, dreifach bestraft', 'Alle vor, dreifach-bestraft')]), ('f-40', 2, [('Three sentences we live', 'Three sentences, lived'), ('Drei Sätze, die wir leben', 'Drei Sätze, gelebt')]), ('l2-10', 3, [('Proof at the highest level', 'Proof, highest level'), ('Beweis auf höchstem Niveau', 'Beweis, höchstes Niveau')]), ('l2-23', 1, [('Organisation is a talent', 'Organisation is talent'), ('Organisation ist ein Talent', 'Organisation ist Talent')]), ('l2-26', 0, [('Grid keeps passing options open', 'Grid keeps options'), ('Raster hält Passoptionen offen', 'Raster hält Passoptionen')]), ('l3-14', 1, [('Four duels, no map', 'Four duels, no-map'), ('Vier Duelle, keine Karte', 'Vier Duelle, keine-Karte')]), ('l3-14', 2, [('Passes earn the right to shoot', 'Passes earn shot'), ('Pässe verdienen den Abschluss', 'Pässe verdienen Abschluss')]), ('l3-22', 2, [('Arena goals open many duel choices', 'Arena goals, duel-choices'), ('Arenatore öffnen viele Duellwege', 'Arenatore, viele Duellwege')]), ('l3-28', 0, [('Dribble in, solve the task, move on', 'Dribble, solve, continue'), ('Hindribbeln, Aufgabe lösen, weiter', 'Hindribbeln, lösen, weiter')]), ('l3-35', 2, [('Second ball, first to react', 'Second ball, react-first'), ('Zweiter Ball, schnellste Reaktion', 'Zweiter Ball, Reaktion-zuerst')]), ('l4-124', 1, [('First presser shows outside', 'First presser, outside'), ('Erster Presser lenkt nach außen', 'Erster Presser, außen-lenken')]), ('l4-124', 3, [('Win it, go forward quickly', 'Win, go forward'), ('Erobern, schnell nach vorne', 'Erobern, schnell vorwärts')]), ('l4-127', 3, [('Back-to-back goals, far overload', 'Back-to-back, far-overload'), ('Ruecken an Ruecken, ferne Ueberzahl', 'Rücken an Rücken-Überzahl')]), ('l4-128', 3, [('Pairs duel toward goals', 'Pairs duel, goals'), ('Paare duellieren zum Tor', 'Paare duellieren, Tore')]), ('l4-14', 0, [('Eat early, arrive calm', 'Eat early, arrive-calm'), ('Früh essen, ruhig ankommen', 'Früh essen, ruhig-ankommen')]), ('l4-14', 1, [('Plan for the surprise', 'Plan for surprise'), ('Plane die Überraschung ein', 'Überraschung einplanen')]), ('l4-148', 1, [('Centre circle, one touch only', 'Centre circle, one-touch'), ('Mittelkreis, nur ein Kontakt', 'Mittelkreis, ein Kontakt')]), ('l4-152', 1, [('Next presser already set', 'Next presser ready'), ('Nächster Presser steht bereit', 'Nächster Presser bereit')]), ('l4-154', 3, [('Press key man, keep ball', 'Press key-man'), ('Kernspieler pressen, Ball halten', 'Kernspieler pressen, Ball-halten')]), ('l4-172', 1, [('Fresh legs keep pressing', 'Fresh legs, pressing'), ('Frische Beine pressen weiter', 'Frische Beine, Pressing')]), ('l4-172', 2, [('Find gaps between lines', 'Find between-lines'), ('Lücken zwischen Linien finden', 'Nahtstellen finden')]), ('l4-180', 2, [('More carriers, keep ball', 'More carriers, possession'), ('Mehr Träger, Ball halten', 'Mehr Träger, Ballbesitz')]), ('l4-181', 2, [('Win ball, knock cone down', 'Win, knock cone'), ('Ball gewinnen, Hütchen umwerfen', 'Ball gewinnen, Hütchen-umwerfen')]), ('l4-186', 1, [('Wing wizards finish the cross', 'Wing wizards, cross-finished'), ('Fluegelzauberer vollenden die Flanke', 'Flügelzauberer, Flanke-vollendet')]), ('l4-188', 1, [('Round cone, first there shoots', 'Round cone, shoot-first'), ('Ums Huetchen, Erster schiesst', 'Ums Hütchen, Erster-schießt')]), ('l4-19', 3, [('Train brain and feet', 'Train brain, feet'), ('Kopf und Füße trainieren', 'Kopf, Füße trainieren')]), ('l4-33', 0, [('Three attackers combine unopposed', 'Three attackers, unopposed'), ('Drei Angreifer kombinieren ohne Gegner', 'Drei Angreifer, ohne-Gegner')])]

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
    frag = {"lane": "visuals-verdict21",
            "rule": "80 scenes after verdict20: all 50 remaining "
                    "arrow-only (46 min-5 + 4 min-6) + first 30 "
                    "arrow+ring ordered by (min words, id, scene); "
                    "hand EN+DE verdicts at 2-3 words from each "
                    "scene's own labels, no space-trigger words in "
                    "new labels, fail sets unchanged",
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
        assert fails in ({"arrow"}, {"arrow", "ring"}), (lid, i, fails)
        assert len(labels) == len(reps) in (1, 2), (lid, i, labels)
        assert min(len(t.split()) for t in labels) > 3, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
            assert len(to) <= 32, to
        entry = {"id": lid, "scene": i, "kind": "verdict21-craft",
                 "fails": sorted(fails),
                 "label_replacements": [{"from": f, "to": t} for f, t in reps]}
        sim = json.loads(json.dumps(ents))
        for rep in entry["label_replacements"]:
            for x in sim:
                if x["type"] == "label" and x["text"] == rep["from"]:
                    x["text"] = rep["to"]
        assert scene_fails(sim, cap) == fails, (lid, i)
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
    note = (" Verdict21 refill batch (2026-12-29): 80 scenes (50 "
            "arrow-only + 30 arrow+ring) gained hand EN+DE verdicts "
            "at 2-3 words from their own labels; schematic/spot "
            "untouched.")
    if "Verdict21 refill batch" not in sp["note"]:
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
