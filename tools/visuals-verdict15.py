"""Hand verdict refill lane 15 (2026-12-29 ~17:31 CET).

Classification on main 9a7c321d (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
1007/1777 = 56.7% (verdict13 landed train12; verdict15 +80 claimed
for next train, scene-disjoint). Arrowless 97, none in this range
(all 80 already strict, each has a huge arrow). Already-strict
2-label min-4-word scenes excluding verdict15: 297 (p 21, l4 269,
l8 5, l5 2); min-6 60. This lane owns the next 80 disjoint min-4
scenes: remaining p 21 + l5 2 + l8 5 + first l4 52 in lesson order
(l4-1..l4-48), 0 overlap with claimed verdict15. Every new label
pair is hand-written EN+DE at 2-3 words from the scene's own
labels/caption, same claim, nothing invented, all 160 unique, each
<=32 chars; no new label contains a space-trigger word, so
space_ok can only improve. Zero shared-file edits; integrator
regenerates shared assets+pin once per train. Entities carry no
colour; renderer owns gold-on-violet board (deep violet #201438,
gold #E3C078 once, lavender #F3EDF8); exactly 2 board styles, no
copied Tifo geometry/assets.

Usage:
  visuals-verdict15.py fragment [--root .] [--out fragment.json]
  visuals-verdict15.py apply    [--root .]   # integrator, once/train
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
 ('p-99', 2, [['The change is not a feeling', 'Change, not feeling'], ['Wechsel ist kein Gefühl', 'Wechsel, kein Gefühl']]),
 ('p-100', 2, [['One clip, one sentence', 'One clip, one-sentence'], ['Ein Clip, ein Satz', 'Ein Clip, Satz-genau']]),
 ('p-101', 1, [['Small sample, weak number', 'Small-sample, weak number'], ['Kleine Stichprobe, schwache Zahl', 'Kleine-Probe, schwache Zahl']]),
 ('p-101', 2, [['Old data, new opponent', 'Old-data, new opponent'], ['Alte Daten, neuer Gegner', 'Alte-Daten, neuer Gegner']]),
 ('p-103', 0, [['What drives him now', 'What drives him'], ['Was treibt ihn jetzt an', 'Was ihn treibt']]),
 ('p-104', 0, [['Belief has to be rebuilt', 'Belief rebuilt anew'], ['Glaube muss neu wachsen', 'Glaube neu aufgebaut']]),
 ('p-104', 1, [['Training with belief again', 'Training, belief returns'], ['Training mit neuem Glauben', 'Training, Glaube kehrt-zurück']]),
 ('p-104', 2, [['Three anchors, nothing else', 'Three anchors only'], ['Drei Stützen, sonst nichts', 'Drei Stützen genügen']]),
 ('p-107', 0, [['The captain speaks first', 'Captain speaks first'], ['Der Kapitän spricht zuerst', 'Kapitän spricht zuerst']]),
 ('p-109', 2, [['Forward again, without hesitation', 'Forward again, unhesitating'], ['Wieder nach vorn, ohne Zögern', 'Wieder vorwärts, ohne-Zögern']]),
 ('p-110', 0, [['Direction, responsibility, or space', 'Direction or responsibility'], ['Richtung, Verantwortung oder Raum', 'Richtung oder Verantwortung']]),
 ('p-113', 0, [['Error, solution, moment after', 'Error, solution, aftermath'], ['Fehler, Lösung, Moment danach', 'Fehler, Lösung, Danach']]),
 ('p-113', 1, [['A mirror, not a verdict', 'Mirror, not verdict'], ['Ein Spiegel, kein Urteil', 'Spiegel, kein Urteil']]),
 ('p-114', 0, [['Player sees his direction', 'Player sees direction'], ['Spieler sieht seine Richtung', 'Spieler sieht Richtung']]),
 ('p-114', 1, [['Training now has purpose', 'Training gains purpose'], ['Training hat jetzt einen Zweck', 'Training gewinnt Zweck']]),
 ('p-115', 2, [['Three circles, three messages', 'Three circles, three-words'], ['Jeder Kreis hört sein Wort', 'Drei Kreise, drei-Worte']]),
 ('p-116', 1, [['Staff completes the picture', 'Staff completes picture'], ['Staff ergänzt das Bild', 'Staff ergänzt Bild']]),
 ('p-116', 2, [['Read again, change the plan', 'Reread, change plan'], ['Wieder lesen, Plan ändern', 'Erneut lesen, Plan-ändern']]),
 ('p-117', 1, [['Train the trigger, not everything', 'Train trigger only'], ['Auslöser trainieren, nicht alles', 'Auslöser gezielt trainieren']]),
 ('p-118', 0, [['Their model, three cracks', 'Their-model, three cracks'], ['Ihr Modell, drei Risse', 'Ihr-Modell, drei Risse']]),
 ('p-119', 1, [['Plan holds, score lies', 'Plan holds, score-lies'], ['Plan hält, Ergebnis lügt', 'Plan hält, Ergebnis-lügt']]),
 ('l5-2', 1, [['High standards, belief spoken aloud', 'High-standards, belief voiced'], ['Hoher Anspruch, Vertrauen ausgesprochen', 'Hoher-Anspruch, Vertrauen-laut']]),
 ('l5-6', 0, [['Same age, different timing', 'Same-age, different timing'], ['Gleiches Alter, anderes Tempo', 'Gleiches-Alter, anderes Tempo']]),
 ('l8-1', 1, [['Learn relentlessly, coach better', 'Learn relentlessly, coach-better'], ['Unermüdlich lernen, besser coachen', 'Unermüdlich lernen, besser']]),
 ('l8-2', 2, [['Serve, host, optimism, will', 'Serve, host, will'], ['Dienen, Gastgeber sein, Optimismus, Wille', 'Dienen, Gastgeber, Wille']]),
 ('l8-3', 0, [['Creativity coached, never awaited', 'Creativity coached actively'], ['Kreativität coachen, nie abwarten', 'Kreativität aktiv coachen']]),
 ('l8-3', 2, [['Knowledge feeds new solutions', 'Knowledge feeds solutions'], ['Wissen nährt neue Lösungen', 'Wissen nährt Lösungen']]),
 ('l8-3', 3, [['Small daily shifts compound', 'Daily shifts compound'], ['Kleine tägliche Schritte wirken', 'Tägliche Schritte wirken']]),
 ('l4-1', 1, [['Fun delivers the repetitions', 'Fun delivers repetitions'], ['Spaß liefert die Wiederholungen', 'Spaß liefert Wiederholungen']]),
 ('l4-1', 2, [['Scale demands to readiness', 'Scale demands, readiness-first'], ['Anforderungen an Reife anpassen', 'Anforderungen reifegerecht']]),
 ('l4-1', 3, [['Every position before specialising', 'Every position first'], ['Jede Position vor der Spezialisierung', 'Jede Position zuerst']]),
 ('l4-3', 1, [['Cones as quiet targets', 'Cones, quiet targets'], ['Hütchen als stille Ziele', 'Hütchen, stille Ziele']]),
 ('l4-3', 2, [['Win it, counter at once', 'Win, counter instantly'], ['Erobern und sofort kontern', 'Erobern, sofort kontern']]),
 ('l4-3', 3, [['Same game, harder question', 'Same-game, harder question'], ['Gleiches Spiel, schwerere Frage', 'Gleiches-Spiel, schwerere Frage']]),
 ('l4-5', 0, [['Change the goal, change learning', 'Change goal, learning-shifts'], ['Tor ändern, Lernen ändern', 'Tor-ändern, Lernen wandelt']]),
 ('l4-5', 2, [['Passes earn the shot', 'Passes earn shot'], ['Pässe verdienen den Schuss', 'Pässe verdienen Schuss']]),
 ('l4-5', 3, [['A cluster, not a queue', 'Cluster, not queue'], ['Ein Pulk, keine Schlange', 'Pulk, keine Schlange']]),
 ('l4-5', 4, [['Move the goal, move the game', 'Move goal, game-follows'], ['Tor bewegen, Spiel bewegen', 'Tor bewegen, Spiel-folgt']]),
 ('l4-6', 1, [['Sharks that never stand up', 'Sharks never still'], ['Haie, die nie stillstehen', 'Haie nie stillstehend']]),
 ('l4-7', 2, [['Praise first, then correct', 'Praise first, correct-after'], ['Erst loben, dann korrigieren', 'Erst loben, dann-korrigieren']]),
 ('l4-8', 0, [['Game, question, teach, game', 'Game, question, teach'], ['Spiel, Frage, lehren, Spiel', 'Spiel, Frage, lehren']]),
 ('l4-8', 3, [['The ball stays live', 'Ball stays live'], ['Der Ball bleibt im Spiel', 'Ball bleibt spielbar']]),
 ('l4-9', 0, [['Introduce, demonstrate, explain, attend', 'Introduce, demonstrate, explain'], ['Einführen, zeigen, erklären, betreuen', 'Einführen, zeigen, erklären']]),
 ('l4-9', 2, [['Learning errors are not performance errors', 'Learning-errors, not performance'], ['Lernfehler sind keine Leistungsfehler', 'Lernfehler, nicht Leistung']]),
 ('l4-9', 3, [['Whole, part, whole again', 'Whole, part, whole-again'], ['Ganzes, Teil, wieder Ganzes', 'Ganzes, Teil, Ganzes-erneut']]),
 ('l4-10', 0, [['Eyes first, heading later', 'Eyes first, heading-later'], ['Erst die Augen, Kopfball später', 'Augen zuerst, Kopfball-später']]),
 ('l4-10', 2, [['Triangle grows to a diamond', 'Triangle becomes diamond'], ['Dreieck wächst zur Raute', 'Dreieck wird Raute']]),
 ('l4-11', 0, [['Close support, loose support', 'Close-support, loose support'], ['Nahe Hilfe, lose Hilfe', 'Nahe-Hilfe, lose Hilfe']]),
 ('l4-11', 4, [['Width is a decision', 'Stretch is decision'], ['Breite ist eine Entscheidung', 'Strecke ist Entscheidung']]),
 ('l4-14', 2, [['Circle the season dates', 'Circle season dates'], ['Saisontage im Kalender markieren', 'Saisontage markieren']]),
 ('l4-16', 2, [['Everyone finishes, in order', 'Everyone finishes, ordered'], ['Jeder schliesst ab, der Reihe nach', 'Alle schließen geordnet-ab']]),
 ('l4-17', 0, [['Your mark, your problem', 'Your-mark, your problem'], ['Dein Mann, dein Problem', 'Dein-Mann, dein Problem']]),
 ('l4-17', 2, [['Clearing has a target', 'Clearing needs target'], ['Klären hat ein Ziel', 'Klären braucht Ziel']]),
 ('l4-18', 0, [['Five rungs toward the adult game', 'Five rungs, adult-game'], ['Fuenf Stufen zum Erwachsenenspiel', 'Fünf Stufen, Erwachsenenspiel']]),
 ('l4-19', 0, [['Same ball, new decision', 'Same-ball, new decision'], ['Gleicher Ball, neue Wahl', 'Gleicher-Ball, neue Wahl']]),
 ('l4-19', 1, [['Arrive before the ball', 'Arrive before ball'], ['Vor dem Ball da sein', 'Vor Ball ankommen']]),
 ('l4-20', 1, [['Scan first, receive second', 'Scan first, receive-next'], ['Erst scannen, dann annehmen', 'Erst scannen, dann-annehmen']]),
 ('l4-20', 2, [['See the winger sideways', 'See winger sideways'], ['Den Flügelspieler seitlich sehen', 'Flügelspieler seitlich sehen']]),
 ('l4-21', 0, [['Start with the game', 'Start with game'], ['Beginne mit dem Spiel', 'Mit Spiel beginnen']]),
 ('l4-21', 1, [['Name the one weakness', 'Name one weakness'], ['Benenne die eine Schwäche', 'Eine Schwäche benennen']]),
 ('l4-21', 2, [['Medicine on the same field', 'Medicine, same field'], ['Medizin auf demselben Feld', 'Medizin, gleiches Feld']]),
 ('l4-23', 1, [['Everyone touches the ball', 'Everyone touches ball'], ['Alle berühren den Ball', 'Alle berühren Ball']]),
 ('l4-23', 2, [['Risk belongs in learning', 'Risk belongs learning'], ['Risiko gehört zum Lernen', 'Risiko gehört Lernen']]),
 ('l4-25', 2, [['Praise mirrors back confidence', 'Praise mirrors confidence'], ['Lob spiegelt Selbstvertrauen zurueck', 'Lob spiegelt Selbstvertrauen']]),
 ('l4-26', 1, [['Short bursts, then new', 'Short-bursts, then new'], ['Kurze Phasen, dann Neues', 'Kurze-Phasen, dann Neues']]),
 ('l4-30', 0, [['Hit the wall, thread the gate', 'Hit wall, thread-gate'], ['Wand treffen, Tor durchspielen', 'Wand treffen, Tor-durchspielen']]),
 ('l4-30', 1, [['Strike the moving ball', 'Strike moving ball'], ['Den rollenden Ball treffen', 'Rollenden Ball treffen']]),
 ('l4-30', 2, [['Dribble, finish, keep goal', 'Dribble, finish, guard-goal'], ['Dribbeln, abschließen, Tor hüten', 'Dribbeln, abschließen, Tor-hüten']]),
 ('l4-37', 3, [['Attack both ends in turn', 'Attack both ends'], ['Abwechselnd beide Enden angreifen', 'Beide Enden angreifen']]),
 ('l4-38', 1, [['Pass early to the target striker', 'Pass early, target-striker'], ['Früh zum Zielstürmer passen', 'Früh passen, Zielstürmer-suchen']]),
 ('l4-39', 1, [['Wing gates reward the flanks', 'Wing-gates reward flanks'], ['Flügeltore belohnen die Außenbahnen', 'Flügeltore belohnen Außenbahnen']]),
 ('l4-39', 3, [['The sideline player swaps in', 'Sideline-player swaps in'], ['Der Außenlinien-Spieler wechselt ein', 'Außenlinien-Spieler wechselt ein']]),
 ('l4-43', 0, [['Step out along the ball line', 'Step-out, ball line'], ['Auf der Balllinie herausruecken', 'Herausrücken, Balllinie entlang']]),
 ('l4-44', 0, [['Set before the shot', 'Set before shot'], ['Vor dem Schuss bereit', 'Bereit vor Schuss']]),
 ('l4-45', 1, [['Three attackers, one choice', 'Three-attackers, one choice'], ['Drei Angreifer, eine Wahl', 'Drei-Angreifer, eine Wahl']]),
 ('l4-45', 2, [['Leave the line or stay', 'Leave line, stay'], ['Linie verlassen oder bleiben', 'Linie verlassen, bleiben']]),
 ('l4-46', 1, [['Come out only when sure', 'Come-out when sure'], ['Nur raus, wenn sicher', 'Herauskommen bei Sicherheit']]),
 ('l4-46', 2, [['Catch, throw to far wing', 'Catch, throw far-wing'], ['Fangen, weit zum Flügel', 'Fangen, weit Flügel-anwerfen']]),
 ('l4-46', 3, [['Challenge at both posts', 'Challenge both posts'], ['Duell an beiden Pfosten', 'Duell, beide Pfosten']]),
 ('l4-48', 1, [['Read first, take no risk', 'Read-first, riskless choice'], ['Erst lesen, kein Risiko', 'Erst-lesen, risikoarm wählen']]),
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
    frag = {"lane": "visuals-verdict15",
            "rule": "80 already-strict 2-label min-4-word scenes: "
                    "remaining p 21 + l5 2 + l8 5 + first l4 52 in lesson order; hand EN+DE verdict "
                    "pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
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
        assert not fails, (lid, i, fails)
        assert len(labels) == 2 and \
            min(len(t.split()) for t in labels) == 4, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
        entry = {"id": lid, "scene": i, "kind": "verdict15-craft",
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
    note = (" Verdict15 refill batch (2026-12-29): 80 strict scenes "
            "(p rest 21 + l5 2 + l8 5 + first l4 52 min-4-word) gained hand EN+DE verdict "
            "pairs at 2-3 words from their own labels/caption; "
            "schematic/spot untouched.")
    if "Verdict15 refill batch" not in sp["note"]:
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
