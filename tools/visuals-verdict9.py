#!/usr/bin/env python3
"""Hand verdict refill lane 9, remaining min-5-word subset (2026-12-29 ~13:40 CET).

Classification on main afd1e0e1 (train6, verdict7 landed; rescore
definition, denominator 1777 authored pitch scenes excl. 112 schematic
+ 49 spot): strict 1443/1777 = 81.2%, verdict 2-3 words 527/1777 =
29.7% landed (+80 verdict8 queued ready, not landed). Already-strict
2-label scenes whose shortest label is exactly 5 words = 170; minus
verdict8's 80 queued scenes = 90 (p 26, l3 19, l2 18, l6 7, a 6, f 6,
l1 3, l7 2, b 2, l4 1; pool grew past verdict8's remaining-80 estimate
as train6 landings made more scenes strict). This lane owns the next
80 disjoint scenes in prefix order p+l3+l2+l6+a+f-first-4, 0 overlap
with verdict8 queued or any landed verdict/arrowless lane. Remaining
min-5 pool after this lane = 10, then min-4-word and single-label
pools. Every new label pair is hand-written EN+DE at 2-3 words from
the scene's own labels/caption, same claim, nothing invented; no new
label contains a space-trigger word, so space_ok can only improve.
Zero shared-file edits; fragment lives in
content/lesson-visuals/fragments/ (not the scene-spec glob root);
integrator regenerates shared assets+pin once per train. Entities
carry no colour; the renderer owns the gold-on-violet board (deep
violet #201438, gold #E3C078, lavender #F3EDF8); exactly 2 board
styles, no copied Tifo geometry/assets.

Usage:
  visuals-verdict9.py fragment [--root .] [--out fragment.json]
  visuals-verdict9.py apply    [--root .]   # integrator, once/train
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
 ('p-25', 1, [('Style holds when trailing too', 'Style holds, trailing'), ('Stil gilt auch bei Rückstand', 'Stil gilt, Rückstand')]),
 ('p-43', 2, [('Friday rehearses, never teaches new', 'Rehearse, never teach'), ('Freitag probt, lehrt nichts Neues', 'Proben, nichts Neues')]),
 ('p-63', 1, [('Hohe Kette braucht hohen Torwart', 'Torwart steht hoch'), ('High line needs a high keeper', 'Keeper stands high')]),
 ('p-74', 0, [('Analysis must change the training week', 'Analysis changes training'), ('Analyse muss die Trainingswoche ändern', 'Analyse ändert Training')]),
 ('p-75', 2, [('Reread the plan, keep what holds', 'Reread, keep holds'), ('Plan neu lesen, Gültiges behalten', 'Gültiges behalten')]),
 ('p-76', 0, [('Tired legs, active recovery first', 'Recovery first'), ('Müde Beine, aktive Erholung zuerst', 'Erholung zuerst')]),
 ('p-76', 1, [('Activation wakes, never trains hard', 'Activation wakes'), ('Aktivierung weckt, trainiert nicht hart', 'Aktivierung weckt')]),
 ('p-77', 1, [('One hardest day, then taper', 'Hardest, then taper'), ('Ein härtester Tag, dann Abbau', 'Härtester, dann Abbau')]),
 ('p-77', 2, [('Matchday tests the whole week', 'Matchday tests week'), ('Spieltag prüft die ganze Woche', 'Spieltag prüft Woche')]),
 ('p-78', 0, [('Empty legs mean cut the load', 'Cut the load'), ('Leere Beine heißt Last streichen', 'Last streichen')]),
 ('p-78', 2, [('Fresh because the right things went', 'Fresh, right cuts'), ('Frisch, weil Richtiges gestrichen wurde', 'Frisch: Richtiges gestrichen')]),
 ('p-79', 0, [('Recovery needs content, not waiting', 'Recovery needs content'), ('Erholung braucht Inhalt, kein Warten', 'Erholung braucht Inhalt')]),
 ('p-81', 0, [('Half away, half has a plan', 'Half planned'), ('Hälfte weg, Hälfte hat Plan', 'Hälfte geplant')]),
 ('p-82', 0, [('Separate plans become shared plan', 'Plans become shared'), ('Getrennte Pläne werden gemeinsamer Plan', 'Pläne werden gemeinsam')]),
 ('p-82', 2, [('One question guides the week', 'One question guides'), ('Eine Frage führt die Woche', 'Eine Frage führt')]),
 ('p-87', 2, [('Manage it: keep ball, fouls cost', 'Ball kept, managed'), ('Verwalten: Ball halten, Fouls kosten', 'Ball halten, verwalten')]),
 ('p-93', 1, [('Does he fit our model?', 'Fits our model?'), ('Passt er in unser Modell?', 'Passt ins Modell?')]),
 ('p-96', 1, [('No unproven claim in the plan', 'No unproven claims'), ('Keine unbelegte Behauptung im Plan', 'Keine unbelegten Behauptungen')]),
 ('p-109', 1, [('Show the moment after the error', 'Show moment after'), ('Moment nach dem Fehler zeigen', 'Moment danach zeigen')]),
 ('p-110', 2, [('Silence lets him think aloud', 'Silence, thinking aloud'), ('Schweigen lässt ihn laut denken', 'Schweigen, laut denken')]),
 ('p-111', 0, [('A question returns the thinking', 'Question returns thinking'), ('Eine Frage gibt Denken zurück', 'Frage gibt Denken')]),
 ('p-111', 1, [('Answer with what do you see', 'You see what?'), ('Mit Was siehst du antworten', 'Was siehst du?')]),
 ('p-111', 2, [('Name what you learned yourself', 'Name your learning'), ('Selbst benennen, was du lerntest', 'Eigenes Lernen benennen')]),
 ('p-112', 2, [('Silence can be the right feedback', 'Silence is feedback'), ('Schweigen kann richtiges Feedback sein', 'Schweigen ist Feedback')]),
 ('p-115', 0, [('Three sentences for the board', 'Three sentences, board'), ('Drei Sätze für den Vorstand', 'Drei Sätze, Vorstand')]),
 ('p-117', 2, [('Measured closeness gives a direction', 'Closeness gives direction'), ('Gemessene Nähe gibt eine Richtung', 'Nähe gibt Richtung')]),
 ('l3-1', 0, [('Train what the game demands', 'Train game demands'), ('Trainieren, was das Spiel verlangt', 'Spiel verlangt Training')]),
 ('l3-1', 5, [('Simple to complex, one theme', 'Simple to complex'), ('Einfach zu komplex, ein Thema', 'Einfach zu komplex')]),
 ('l3-2', 0, [('Overload one side, isolate other', 'Overload, isolate other'), ('Eine Seite ueberladen, andere isolieren', 'Überladen, andere isolieren')]),
 ('l3-14', 0, [('One duel ends, next one starts', 'Next duel starts'), ('Ein Duell endet, nächstes beginnt', 'Nächstes Duell beginnt')]),
 ('l3-14', 3, [('Two games cross on one pitch', 'Two games cross'), ('Zwei Spiele kreuzen einen Platz', 'Zwei Spiele kreuzen')]),
 ('l3-15', 0, [('The save starts the attack', 'Save starts attack'), ('Die Parade startet den Angriff', 'Parade startet Angriff')]),
 ('l3-16', 0, [('The bench becomes a teammate', 'Bench becomes teammate'), ('Die Bank wird zum Mitspieler', 'Bank wird Mitspieler')]),
 ('l3-17', 2, [('Feint at pole, then explode', 'Feint, then explode'), ('Finte am Pfosten, dann explodieren', 'Finte, dann explodieren')]),
 ('l3-22', 1, [('Wing duel: cheap line, costly line', 'Cheap or costly'), ('Flügelduell: billige oder teure Linie', 'Billig oder teuer')]),
 ('l3-24', 0, [('One full sprint, then real recovery', 'Sprint, real recovery'), ('Ein Vollsprint, dann echte Erholung', 'Vollsprint, echte Erholung')]),
 ('l3-24', 1, [('Hear the call, turn, sprint again', 'Call, turn, sprint'), ('Ruf hören, drehen, wieder sprinten', 'Ruf, drehen, sprinten')]),
 ('l3-24', 2, [('First through gate earns the shot', 'First through shoots'), ('Erster durchs Tor darf schießen', 'Erster schießt')]),
 ('l3-25', 2, [('Fast regain: race to touch', 'Regain: race, touch'), ('Schnelle Eroberung: zum Ball sprinten', 'Eroberung: sprinten, berühren')]),
 ('l3-26', 0, [('Short bursts, ball always live', 'Short bursts, live'), ('Kurze Steigerungen, Ball bleibt live', 'Kurze Steigerungen, live')]),
 ('l3-27', 2, [('Wall as goal, keepers waiting', 'Wall goal, waiting'), ('Wand als Tor, Torwarte warten', 'Wandtor, Torwarte warten')]),
 ('l3-28', 2, [('Bench passes set up the direct shot', 'Bench passes, shot'), ('Bankpässe bereiten den Direktschuss vor', 'Bankpässe, Direktschuss')]),
 ('l3-37', 0, [('Through the neck, quickly now', 'Through neck, quickly'), ('Durch den Engpass, schnell jetzt', 'Durch Engpass, schnell')]),
 ('l3-37', 1, [('Corner zones invite the switch', 'Corners invite switch'), ('Eckzonen laden zur Verlagerung ein', 'Ecken laden Verlagerung')]),
 ('l3-37', 2, [('Through the diamond counts double', 'Diamond counts double'), ('Durch die Raute zaehlt doppelt', 'Raute zählt doppelt')]),
 ('l2-1', 3, [('Space is the only constant', 'Constant: the pitch'), ('Raum ist die einzige Konstante', 'Konstante: der Platz')]),
 ('l2-6', 1, [('Passing beats dribbling into traffic', 'Passing beats dribbling'), ('Passen schlägt Dribbeln in den Verkehr', 'Passen schlägt Dribbeln')]),
 ('l2-8', 1, [('The bolt before the chain', 'Bolt before chain'), ('Der Riegel vor der Kette', 'Riegel vor Kette')]),
 ('l2-8', 2, [('The spare man changes all', 'Spare man changes'), ('Der freie Mann verändert alles', 'Überzähliger verändert alles')]),
 ('l2-10', 0, [('Italy never stopped thinking in threes', 'Italy thinks threes'), ('Italien dachte immer in Dreien', 'Italien denkt Dreien')]),
 ('l2-13', 0, [('Kyiv counts what others feel', 'Kyiv counts'), ('Kyiv zaehlt, was andere fuehlen', 'Kyiv zählt')]),
 ('l2-14', 1, [('The imported idea failed on arrival', 'Imported idea failed'), ('Die importierte Idee scheiterte sofort', 'Importierte Idee scheiterte')]),
 ('l2-14', 2, [('Acclimatised, it became La Maquina', 'Acclimatised: La Maquina'), ('Angepasst wurde sie La Maquina', 'Angepasst: La Maquina')]),
 ('l2-17', 1, [('The bill arrives out wide', 'Bill arrives outside'), ('Die Rechnung kommt über außen', 'Rechnung kommt außen')]),
 ('l2-19', 0, [('Every machine keeps its ghost', 'Machines keep ghosts'), ('Jede Maschine behaelt ihren Geist', 'Maschinen behalten Geister')]),
 ('l2-19', 2, [('Break the lines, that is the job', 'Break lines: job'), ('Linien brechen ist die Aufgabe', 'Linien brechen: Aufgabe')]),
 ('l2-19', 3, [('The poacher fades, creators remain', 'Creators remain'), ('Der Knipser geht, Schoepfer bleiben', 'Schöpfer bleiben')]),
 ('l2-20', 0, [('One sweeper pass wakes four forwards', 'Sweeper wakes forwards'), ('Ein Libero-Pass weckt vier Stuermer', 'Libero-Pass weckt Stürmer')]),
 ('l2-20', 1, [('False nine hides between markers', 'False nine hides'), ('Falsche Neun versteckt sich dazwischen', 'Falsche Neun versteckt')]),
 ('l2-21', 0, [('Cat and mouse, learned abroad', 'Cat, mouse, abroad'), ('Katz und Maus, auswaerts gelernt', 'Katz, Maus, auswärts')]),
 ('l2-24', 0, [('The pass lost its crown', 'Pass lost crown'), ('Der Pass verlor die Krone', 'Pass verlor Krone')]),
 ('l2-29', 1, [('Stand between ball and receiver', 'Between ball, receiver'), ('Zwischen Ball und Empfaenger stehen', 'Empfängerweg zustellen')]),
 ('l2-29', 2, [('Regain buys time and space', 'Regain buys time'), ('Eroberung kauft Zeit und Raum', 'Eroberung kauft Zeit')]),
 ('l6-2', 0, [('Model is interpretation, not shape', 'Interpretation, not shape'), ('Modell ist Deutung, nicht Form', 'Deutung, nicht Form')]),
 ('l6-12', 1, [('Every lost attack teaches counter', 'Lost attack teaches'), ('Jeder Verlust lehrt den Konter', 'Verlust lehrt Konter')]),
 ('l6-12', 2, [('From the strip to the whole line', 'Strip to line'), ('Vom Streifen zur ganzen Linie', 'Streifen zur Linie')]),
 ('l6-13', 0, [('One six goes, the other holds', 'One goes, holds'), ('Ein Sechser geht, einer bleibt', 'Einer geht, bleibt')]),
 ('l6-24', 1, [('Dribble across, then play duel', 'Dribble across, duel'), ('Quer dribbeln, dann Duell spielen', 'Quer dribbeln, Duell')]),
 ('l6-25', 2, [('Close start, less time, same craft', 'Close, same craft'), ('Naher Start, weniger Zeit, gleiches', 'Nah, gleiches Handwerk')]),
 ('l6-34', 0, [('Dribble through gate to score', 'Through gate, score'), ('Durchs Tor dribbeln und punkten', 'Durchs Tor, punkten')]),
 ('a-04', 0, [('Too many tags, no pattern', 'Tags, no pattern'), ('Zu viele Tags, kein Muster', 'Tags, kein Muster')]),
 ('a-06', 2, [('They changed, plan B missing', 'Plan B missing'), ('Sie stellten um, Plan B fehlt', 'Plan B fehlt')]),
 ('a-13', 0, [('The match was the session', 'Match was session'), ('Das Spiel war die Einheit', 'Spiel war Einheit')]),
 ('a-15', 0, [('Speed needs ball and foe', 'Speed needs foe'), ('Tempo braucht Ball und Gegner', 'Tempo braucht Gegner')]),
 ('a-41', 1, [('Our corner becomes their counter', 'Corner becomes counter'), ('Unsere Ecke wird ihr Konter', 'Ecke wird Konter')]),
 ('a-41', 2, [('Three numbers become one task', 'Numbers become task'), ('Drei Zahlen werden eine Aufgabe', 'Zahlen werden Aufgabe')]),
 ('f-06', 2, [('Same note, week after week', 'Same note weekly'), ('Gleiche Notiz, Woche für Woche', 'Gleiche Notiz wöchentlich')]),
 ('f-07', 0, [('Kick-off: the ball moves, play begins', 'Play begins'), ('Anstoß: Ball rollt, Spiel beginnt', 'Spiel beginnt')]),
 ('f-08', 3, [('Watching striker commits no offence', 'Watching commits nothing'), ('Zusehender Stürmer begeht kein Vergehen', 'Zusehen begeht nichts')]),
 ('f-10', 1, [('Indirect free kick goes direct', 'Indirect goes direct'), ('Indirekter Freistoss geht direkt aufs Tor', 'Indirekter geht direkt')]),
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
    frag = {"lane": "visuals-verdict9",
            "rule": "80 already-strict 2-label scenes (p 26 + l3 19 + "
                    "l2 18 + l6 7 + a 6 + f 4) whose shortest label is "
                    "exactly 5 words; hand EN+DE verdict pairs at 2-3 "
                    "words from each scene's own labels/caption, no "
                    "space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] in ("p", "l3", "l2", "l6", "a", "f"), lid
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
        entry = {"id": lid, "scene": i, "kind": "verdict9-craft",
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
    note = (" Verdict9 refill batch (2026-12-29): 80 strict min-5-word "
            "p/l3/l2/l6/a/f scenes gained hand EN+DE verdict pairs at "
            "2-3 words from their own labels/caption; schematic/spot "
            "untouched.")
    if "Verdict9 refill batch" not in sp["note"]:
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
