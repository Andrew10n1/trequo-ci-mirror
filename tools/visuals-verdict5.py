#!/usr/bin/env python3
"""Hand verdict refill, min-5-word subset (2026-12-29).

Classification on main 62cd28a2 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict 686/1777 =
38.6%, verdict 2-3 words 195/1777. Already-strict 2-label scenes whose
shortest label is exactly 5 words: 204, disjoint (0 overlap) from all
791 scenes in the queued/claimed l, abfp, arrowless, arrow-ball and
verdict-craft fragments. This lane owns the a/f/l1/l2/l3 subset: 82
scenes (a 21, f 22, l1 4, l2 11, l3 24); the remaining 122 min-5 scenes
(l4 62, l5 4, l6 5, l7 12, l8 2, p 37) stay for the next refill. Every
new label pair is hand-written EN+DE at 2-3 words from the scene's own
labels/caption, same claim, nothing invented; no new label contains a
space-trigger word, so space_ok can only improve. Zero shared-file
edits; integrator regenerates shared assets+pin once per train.
Entities carry no colour; the renderer owns the gold-on-violet board
(deep violet #201438, gold #E3C078, lavender #F3EDF8); no copied Tifo
geometry/assets.

Usage:
  visuals-verdict5.py fragment [--root .] [--out fragment.json]
  visuals-verdict5.py apply    [--root .]   # integrator, once/train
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
 ('a-01', 2, [('Five clips, each one question', 'Five clips, questions'), ('Fünf Clips, je eine Frage', 'Fünf Clips, Fragen')]),
 ('a-05', 0, [('Brave forward, or only sideways?', 'Brave or sideways?'), ('Mutig nach vorn oder nur quer?', 'Mutig oder quer?')]),
 ('a-12', 0, [('One match is no proof', 'Match ≠ proof'), ('Ein Spiel ist kein Beweis', 'Spiel ≠ Beweis')]),
 ('a-14', 0, [('Load follows distance to the match', 'Load by distance'), ('Last folgt Abstand zum Spiel', 'Last nach Abstand')]),
 ('a-18', 0, [('Third injury is a pattern', 'Third injury, pattern'), ('Dritte Verletzung ist ein Muster', 'Dritte Verletzung, Muster')]),
 ('a-24', 2, [('Many voices inside, one out', 'Many voices, one'), ('Innen viele, außen eine Stimme', 'Viele Stimmen, eine')]),
 ('a-25', 0, [('Ask why before you punish', 'Ask why first'), ('Frag warum, bevor du strafst', 'Warum zuerst fragen')]),
 ('a-26', 1, [('A ritual and a target, not an apology', 'Target, not apology'), ('Ritual und Ziel statt Entschuldigung', 'Ziel statt Entschuldigung')]),
 ('a-35', 1, [('One clip, team finds error', 'Team finds error'), ('Ein Clip, Team findet Fehler', 'Team findet Fehler')]),
 ('a-36', 2, [('Report sets the next training', 'Report sets training'), ('Bericht bestimmt das nächste Training', 'Bericht bestimmt Training')]),
 ('a-39', 2, [('Warn less, train the answer', 'Warn less, train'), ('Weniger warnen, die Antwort trainieren', 'Weniger warnen, trainieren')]),
 ('a-40', 1, [('The break that explains everything', 'Break explains everything'), ('Ein Bruch erklärt das Ganze', 'Bruch erklärt alles')]),
 ('a-42', 0, [('Subs left but no plan ready', 'Subs, no plan'), ('Wechsel uebrig, doch kein Plan', 'Wechsel, kein Plan')]),
 ('a-45', 1, [('One calm cue turns it', 'Calm cue turns'), ('Ein ruhiger Cue dreht es', 'Ruhiger Cue dreht')]),
 ('a-46', 1, [('Answer unused helps no training', 'Unused answer, useless'), ('Ungenutzte Antwort hilft keinem Training', 'Ungenutzte Antwort, nutzlos')]),
 ('a-47', 0, [('Every pass called, nobody deciding', 'Nobody deciding'), ('Jeder Pass angesagt, keiner entscheidet', 'Keiner entscheidet')]),
 ('a-49', 0, [('Feedback while the moment lives', 'Feedback, moment alive'), ('Feedback, solange der Moment lebt', 'Feedback, Moment lebt')]),
 ('a-50', 0, [('Name the next action, not the blame', 'Action, not blame'), ('Nächste Aktion nennen, nicht Schuld', 'Aktion, nicht Schuld')]),
 ('a-50', 1, [('A doable task brings him back', 'Doable task, back'), ('Schaffbare Aufgabe holt ihn zurück', 'Aufgabe holt zurück')]),
 ('a-51', 1, [('Praise the group can copy', 'Praise they copy'), ('Lob, das die Gruppe kopieren kann', 'Lob zum Kopieren')]),
 ('a-52', 0, [('Assistant never heard the plan', 'Assistant without plan'), ('Co-Trainer kennt den Plan nicht', 'Co-Trainer ohne Plan')]),
 ('f-01', 0, [('See the bottleneck, change one lever', 'Bottleneck, one lever'), ('Engpass sehen, einen Hebel ändern', 'Engpass, ein Hebel')]),
 ('f-01', 1, [('Read performance, not only the score', 'Performance, not score'), ('Leistung lesen, nicht nur Ergebnis', 'Leistung, nicht Ergebnis')]),
 ('f-01', 2, [('Reflect, then plan the next session', 'Reflect, then plan'), ('Reflektieren, dann nächste Einheit planen', 'Reflektieren, dann planen')]),
 ('f-02', 2, [('Same page, new team learns', 'New team learns'), ('Gleiche Seite, neues Team lernt', 'Neues Team lernt')]),
 ('f-04', 0, [('A small game teaches the names', 'Small game, names'), ('Kleines Spiel lehrt die Namen', 'Kleines Spiel, Namen')]),
 ('f-04', 1, [('Split the group, keep everyone playing', 'Split, everyone playing'), ('Gruppe teilen, alle spielen weiter', 'Teilen, alle spielen')]),
 ('f-05', 2, [('Open body shape when receiving', 'Receiving body shape'), ('Offene Stellung bei der Annahme', 'Stellung bei Annahme')]),
 ('f-09', 1, [('Advantage nearly becomes a goal', 'Advantage nearly goal'), ('Vorteil wird fast zum Tor', 'Vorteil, fast Tor')]),
 ('f-10', 0, [('Keeper waits too long, punished', 'Keeper waited, punished'), ('Torwart wartet zu lang, bestraft', 'Torwart wartete, bestraft')]),
 ('f-11', 0, [('Captain asks, bench stays calm', 'Bench stays calm'), ('Kapitaen fragt, Bank bleibt ruhig', 'Bank bleibt ruhig')]),
 ('f-18', 1, [('Stay wide, hunt the second ball', 'Hunt second ball'), ('Breit bleiben, zweiten Ball jagen', 'Zweiten Ball jagen')]),
 ('f-21', 1, [('Perfect square, sideways in the game', 'Square, sideways game'), ('Perfektes Quadrat, quer im Spiel', 'Quadrat, quer gespielt')]),
 ('f-23', 0, [('Six behind the ball, watching', 'Six behind, watching'), ('Sechs hinter dem Ball, Zuschauer', 'Sechs hinten, Zuschauer')]),
 ('f-25', 0, [('Every pass called, nobody decides', 'Nobody decides'), ('Jeder Pass angesagt, niemand entscheidet', 'Niemand entscheidet')]),
 ('f-25', 1, [('Where was the free space?', 'Where exactly?'), ('Wo war der freie Raum?', 'Wo genau?')]),
 ('f-26', 1, [('Three points, one sentence each', 'Three points, sentences'), ('Drei Punkte, je ein Satz', 'Drei Punkte, Sätze')]),
 ('f-27', 0, [('Warm praise, same mistake again', 'Praise, mistake stays'), ('Nettes Lob, derselbe Fehler wieder', 'Lob, Fehler bleibt')]),
 ('f-29', 1, [('Clear talk brings player back', 'Talk brings back'), ('Klares Gespräch holt Spieler zurück', 'Gespräch holt zurück')]),
 ('f-35', 1, [('Growth changes coordination, not worth', 'Growth, not worth'), ('Wachstum verändert Koordination, nicht Wert', 'Wachstum, nicht Wert')]),
 ('f-37', 2, [('Small games for young brains', 'Young brains, games'), ('Kleine Spiele für junge Köpfe', 'Junge Köpfe, Spiele')]),
 ('f-42', 0, [('Tall wins headers, small sees', 'Height vs vision'), ('Groß köpft, klein sieht Pässe', 'Größe gegen Blick')]),
 ('f-43', 2, [('Second ball after long pass', 'Long pass, second'), ('Zweiter Ball nach langem Pass', 'Langer Pass, zweiter')]),
 ('l1-2', 1, [('The trigger starts the hunt', 'Trigger starts hunt'), ('Der Auslöser startet die Jagd', 'Auslöser startet Jagd')]),
 ('l1-3', 2, [('Short passes teach under pressure', 'Short passes, pressure'), ('Kurze Paesse lehren unter Druck', 'Kurze Pässe, Druck')]),
 ('l1-3', 4, [('Long ball needs second ball plan', 'Second-ball plan needed'), ('Langer Ball braucht zweiten Ball', 'Zweitball-Plan nötig')]),
 ('l1-4', 2, [('The switch is trained, not inspired', 'Switch is trained'), ('Umschalten ist trainiert, nicht Zufall', 'Umschalten ist trainiert')]),
 ('l2-12', 0, [('England without method or technique', 'No method, technique'), ('England ohne Methode und Technik', 'Keine Methode, Technik')]),
 ('l2-12', 1, [('Counting every attack by hand', 'Counting attacks manually'), ('Jeden Angriff von Hand zählen', 'Angriffe von Hand')]),
 ('l2-13', 3, [('The model becomes a match plan', 'Model becomes plan'), ('Das Modell wird zum Spielplan', 'Modell wird Spielplan')]),
 ('l2-15', 1, [('The remembered moments decided nothing', 'Memories decided nothing'), ('Die erinnerten Momente entschieden nichts', 'Erinnerungen entschieden nichts')]),
 ('l2-25', 0, [('Chance lives in most goals', 'Chance in goals'), ('Zufall steckt in den meisten Toren', 'Zufall in Toren')]),
 ('l2-27', 0, [('The line moves as one', 'Line moves together'), ('Die Linie bewegt sich als Einheit', 'Linie als Einheit')]),
 ('l2-4', 3, [('End with one clear action', 'End with action'), ('Mit einer klaren Aktion enden', 'Mit Aktion enden')]),
 ('l2-5', 1, [('Chapman adds the third back', 'Chapman, third back'), ('Chapman fuegt dritten Verteidiger hinzu', 'Chapman, dritter Verteidiger')]),
 ('l2-6', 3, [('Centre-half links defence and attack', 'Centre-half links both'), ('Mittelläufer verbindet Abwehr und Angriff', 'Mittelläufer verbindet beide')]),
 ('l2-7', 1, [('Sindelar, brains in his legs', 'Brains in legs'), ('Sindelar, Hirn in den Beinen', 'Hirn in Beinen')]),
 ('l2-7', 2, [('The gambeta crosses the ocean', 'Gambeta crosses ocean'), ('Die Gambeta überquert den Ozean', 'Gambeta überquert Ozean')]),
 ('l3-10', 0, [('Every shape asks a question', 'Shape asks question'), ('Jede Form stellt eine Frage', 'Form stellt Frage')]),
 ('l3-10', 1, [('Check away, come to the ball', 'Away, then ball'), ('Weglösen, dann zum Ball kommen', 'Weg, dann Ball')]),
 ('l3-10', 2, [('The one-two lives in the circle', 'One-two, circle'), ('Der Doppelpass lebt im Kreis', 'Doppelpass im Kreis')]),
 ('l3-11', 2, [('Full rest, then sprint again', 'Rest, then sprint'), ('Volle Pause, dann wieder sprinten', 'Pause, dann sprinten')]),
 ('l3-11', 3, [('A rival makes speed honest', 'Rival, honest speed'), ('Ein Gegner macht Tempo ehrlich', 'Gegner, ehrliches Tempo')]),
 ('l3-12', 3, [('Children are not small pros', 'Children, not pros'), ('Kinder sind keine kleinen Profis', 'Kinder, keine Profis')]),
 ('l3-18', 1, [('Turn, offer, spin toward goal', 'Turn, offer, spin'), ('Drehen, anbieten, zum Tor wenden', 'Drehen, anbieten, wenden')]),
 ('l3-19', 2, [('Each ball adds an opponent', 'Ball adds opponent'), ('Jeder Ball bringt einen Gegner', 'Ball bringt Gegner')]),
 ('l3-23', 2, [('Few hunters cut every lane', 'Hunters cut lanes'), ('Wenige Jaeger schneiden jede Bahn', 'Jäger schneiden Bahnen')]),
 ('l3-27', 0, [('Pairs move as one unit', 'Pairs, one unit'), ('Paare bewegen sich als Einheit', 'Paare, eine Einheit')]),
 ('l3-30', 0, [('Keeper pair pass and return', 'Keepers pass, return'), ('Torwartpaar passt und spielt zurueck', 'Torwartpaar passt zurück')]),
 ('l3-30', 2, [('Touch bar and post, turn, save', 'Bar, post, save'), ('Latte und Pfosten, drehen, halten', 'Latte, Pfosten, halten')]),
 ('l3-33', 2, [('Switch away from crowded side', 'Leave crowded side'), ('Weg von der vollen Seite spielen', 'Volle Seite verlassen')]),
 ('l3-35', 0, [('Coach ball restarts the duel', 'Coach ball restarts'), ('Trainerball startet das Duell neu', 'Trainerball, Duell neu')]),
 ('l3-36', 2, [('Fewer touches after every goal', 'Touches shrink, goals'), ('Weniger Kontakte nach jedem Tor', 'Kontakte sinken, Tore')]),
 ('l3-38', 0, [('Goal counts after team claps', 'Clap, then goal'), ('Tor zaehlt erst nach Teamklatschen', 'Klatschen, dann Tor')]),
 ('l3-38', 2, [('All back or concede double', 'All back, double'), ('Alle zurueck oder doppelt kassieren', 'Alle zurück, doppelt')]),
 ('l3-4', 1, [('Chains grow step by step', 'Chains grow gradually'), ('Ketten wachsen Schritt für Schritt', 'Ketten wachsen schrittweise')]),
 ('l3-4', 2, [('A rule stages the picture', 'Rule stages picture'), ('Eine Regel stellt das Bild', 'Regel stellt Bild')]),
 ('l3-6', 0, [('Dribbling scores like a goal', 'Dribbling, goal value'), ('Dribbling zählt wie ein Tor', 'Dribbling, Torwert')]),
 ('l3-6', 3, [('Few touches invite the duel', 'Few touches, duel'), ('Wenige Kontakte laden zum Duell', 'Wenige Kontakte, Duell')]),
 ('l3-7', 0, [('Seconds after the shot decide', 'After shot, seconds'), ('Sekunden nach dem Schuss entscheiden', 'Nach Schuss, Sekunden')]),
 ('l3-7', 2, [('Changing targets, minds stay on', 'Minds stay on'), ('Wechselnde Ziele, Köpfe bleiben an', 'Köpfe bleiben an')]),
 ('l3-8', 1, [('Tag with ball under pressure', 'Tag, ball, pressure'), ('Fangen mit Ball unter Druck', 'Fangen, Ball, Druck')]),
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
    frag = {"lane": "visuals-verdict5",
            "rule": "82 already-strict 2-label scenes (a/f/l1/l2/l3) whose "
                    "shortest label is exactly 5 words; hand EN+DE verdict "
                    "pairs at 2-3 words from each scene's own labels/"
                    "caption, no space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] in ("a", "f", "l1", "l2", "l3"), lid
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
            min(len(t.split()) for t in labels) == 5, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
        entry = {"id": lid, "scene": i, "kind": "verdict5-craft",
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
    note = (" Verdict5 refill batch (2026-12-29): 82 strict min-5-word "
            "scenes (a/f/l1/l2/l3) gained hand EN+DE verdict pairs at "
            "2-3 words from their own labels/caption; schematic/spot "
            "untouched.")
    if "Verdict5 refill batch" not in sp["note"]:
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
