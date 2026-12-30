#!/usr/bin/env python3
"""Hand verdict refill lane 8, next min-5-word subset (2026-12-29 ~13:07 CET).

Classification on main 6cb46c0d (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict
1443/1777 = 81.2%, verdict 2-3 words 447/1777 = 25.2% landed
(+80 verdict8 queued, not landed). Already-strict 2-label scenes whose
shortest label is exactly 5 words, excluding verdict5 (82) / verdict6
(80) / verdict-craft (89) / verdict8 (80, queued) / arrowless (24) /
arrowless2 (24, landed): 160 (l4 56, p 44, l3 19, l2 18, l6 7, a 6,
f 5, l1 3, l7 2; verdict8's remaining-164 estimate included 4
arrowless-lane scenes b-09[0], b-09[2], f-35[0], p-63[1], excluded
here for scene-disjointness). This lane owns the next 80 disjoint
scenes: all 56 remaining l4 (l4-114[0]..l4-188[0]) + first 24 p
(p-06[2]..p-75[1]) in numeric order, 0 overlap with
verdict5/6/7/craft/arrowless/arrowless2. Every new label pair is
hand-written EN+DE at 2-3 words from the scene's own labels/caption,
same claim, nothing invented; no new label contains a space-trigger
word, so space_ok can only improve. Zero shared-file edits;
integrator regenerates shared assets+pin once per train. Entities
carry no colour; the renderer owns the gold-on-violet board (deep
violet #201438, gold #E3C078, lavender #F3EDF8); exactly 2 board
styles, no copied Tifo geometry/assets.

Usage:
  visuals-verdict8.py fragment [--root .] [--out fragment.json]
  visuals-verdict8.py apply    [--root .]   # integrator, once/train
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
 ('l4-114', 0, [('Width pins markers, middle opens', 'Touchline pins markers'), ('Breite bindet Manndecker, Mitte öffnet', 'Außenlinie bindet Manndecker')]),
 ('l4-114', 1, [('Free man behind the presser', 'Spare man behind'), ('Freier Mann hinter dem Pressenden', 'Mann hinter Pressenden')]),
 ('l4-115', 1, [('False nine drags a defender out', 'False nine pulls'), ('Falsche Neun zieht Verteidiger heraus', 'Falsche Neun zieht')]),
 ('l4-116', 3, [('Block the shot, skip the tackle', "Block, don't tackle"), ('Schuss blocken statt zu graetschen', 'Blocken statt Grätschen')]),
 ('l4-118', 1, [('Receive between lines facing goal', 'Receive facing goal'), ('Zwischen den Linien offen empfangen', 'Empfangen mit Torblick')]),
 ('l4-118', 2, [('Combine through the spine, then press', 'Combine, then press'), ('Durch die Mitte kombinieren, pressen', 'Kombinieren, dann pressen')]),
 ('l4-119', 3, [('Five advance, one extra man', 'Five advance, extra'), ('Fünf rücken vor, einer mehr', 'Fünf vor, Überzahl')]),
 ('l4-120', 0, [('One spare man behind three', 'Spare behind three'), ('Ein freier Mann hinter dreien', 'Libero hinter Dreien')]),
 ('l4-120', 1, [('Two tight banks, one bolt', 'Two banks, bolt'), ('Zwei enge Reihen, ein Riegel', 'Zwei Reihen, Riegel')]),
 ('l4-122', 1, [('Every pass asks a question', 'Passes ask questions'), ('Jeder Pass stellt eine Frage', 'Jeder Pass fragt')]),
 ('l4-122', 3, [('Long ball to the free winger', 'Long ball, winger'), ('Langer Ball zum freien Flügel', 'Langer Ball, Flügel')]),
 ('l4-123', 2, [('Fair minutes for every kid', 'Fair minutes, all'), ('Faire Minuten für jedes Kind', 'Faire Minuten, alle')]),
 ('l4-125', 3, [('One choice shapes the day', 'Choice shapes day'), ('Eine Wahl formt den Tag', 'Wahl formt Tag')]),
 ('l4-130', 2, [('Two zones, two different battles', 'Two areas, battles'), ('Zwei Zonen, zwei verschiedene Kämpfe', 'Zwei Kämpfe, getrennt')]),
 ('l4-130', 3, [('Keeper plus two against two', 'Keeper plus two'), ('Torwart plus zwei gegen zwei', 'Torwart plus zwei')]),
 ('l4-131', 3, [('One pattern for every type', 'Pattern per type'), ('Ein Muster fuer jeden Typ', 'Muster pro Typ')]),
 ('l4-132', 2, [('Overload wide, cross for runners', 'Overload, cross, runners'), ('Aussen ueberladen, Flanke fuer Laeufer', 'Außen überladen, Flanke')]),
 ('l4-135', 0, [('Even numbers, pattern creates edge', 'Pattern creates edge'), ('Gleiche Zahl, Muster schafft Vorteil', 'Muster schafft Vorteil')]),
 ('l4-136', 0, [('Wait low, then overload wide', 'Wait, then overload'), ('Tief warten, dann aussen ueberladen', 'Warten, dann überladen')]),
 ('l4-136', 2, [('Deep runs behind their line', 'Deep runs behind'), ('Tiefe Laeufe hinter ihre Linie', 'Läufe hinter Linie')]),
 ('l4-137', 1, [('Forward blocked, stay level wide', 'Blocked: stay level'), ('Vorwärts zu, außen auf gleicher Höhe', 'Vorwärts zu, Höhe')]),
 ('l4-137', 3, [('Trap funnels play one side', 'Trap funnels play'), ('Falle zwingt das Spiel eine Seite', 'Falle lenkt Spiel')]),
 ('l4-138', 0, [('First trigger starts the chain', 'Trigger starts chain'), ('Erster Ausloeser startet die Kette', 'Auslöser startet Kette')]),
 ('l4-139', 3, [('Overloads grow, one goal decides', 'Overloads grow, goal'), ('Überzahl wächst, ein Tor entscheidet', 'Überzahl wächst, Tor')]),
 ('l4-140', 2, [('Three passes, then press on', 'Three passes, press'), ('Drei Pässe, dann weiter pressen', 'Drei Pässe, pressen')]),
 ('l4-141', 3, [('Keep ball in front, block through pass', 'Ball front, blocked'), ('Ball vorn halten, Passweg schliessen', 'Ball vorn halten')]),
 ('l4-144', 1, [('Pass to centre-back: everyone jumps', 'Centre-back pass: jump'), ('Pass zum Innenverteidiger: alle springen', 'Pass innen: springen')]),
 ('l4-145', 0, [('Pass travels to the free gate', 'Pass finds gate'), ('Pass geht zum freien Tor', 'Pass findet Tor')]),
 ('l4-146', 0, [('One touch, or beat him', 'One touch, outplay'), ('Ein Kontakt oder schlag ihn', 'Ein Kontakt, ausspielen')]),
 ('l4-146', 2, [('Trap arrives from changing angles', 'Trap, changing angles'), ('Falle kommt aus wechselnden Winkeln', 'Falle, wechselnde Winkel')]),
 ('l4-146', 3, [('Outside space always covered by someone', 'Outside always covered'), ('Außenraum immer von jemandem gedeckt', 'Außen immer gedeckt')]),
 ('l4-147', 3, [('Long throw, second ball plan', 'Second ball plan'), ('Langer Einwurf, zweiter Ball zählt', 'Zweiter Ball zählt')]),
 ('l4-148', 0, [('Rondo size keeps everyone moving', 'Rondo size, movement'), ('Rondogroesse haelt alle in Bewegung', 'Rondogröße hält Bewegung')]),
 ('l4-148', 3, [('Organised chaos fills the box', 'Chaos fills box'), ('Organisiertes Chaos fuellt den Strafraum', 'Chaos füllt Box')]),
 ('l4-149', 3, [('Less work today, fresher legs tomorrow', 'Less, fresher legs'), ('Weniger Arbeit, frischere Beine morgen', 'Weniger, frischere Beine')]),
 ('l4-152', 2, [('Squeeze pitch, no clean exit', 'Squeeze, no exit'), ('Feld eng, kein sauberer Ausweg', 'Eng, kein Ausweg')]),
 ('l4-158', 2, [('Habits and space before receiving', 'Habits before receiving'), ('Gewohnheiten und Raum vor Annahme', 'Gewohnheiten vor Annahme')]),
 ('l4-158', 3, [('New exercises tested in lab', 'Tested in lab'), ('Neue Uebungen im Labor getestet', 'Im Labor getestet')]),
 ('l4-159', 0, [('All past halfway to score', 'All past halfway'), ('Alle über Mitte zum Tor', 'Alle über Mitte')]),
 ('l4-159', 1, [('Gate opens second scoring way', 'Gate, second way'), ('Tor in Mitte, zweiter Weg', 'Tor, zweiter Weg')]),
 ('l4-162', 0, [('Between, beside, behind the lines', 'Between, beside, behind'), ('Zwischen, neben, hinter den Linien', 'Neben und hinter')]),
 ('l4-163', 1, [('Recovery with smiles and interaction', 'Recovery, smiles, interaction'), ('Erholung mit Lachen und Miteinander', 'Erholung, Lachen, Miteinander')]),
 ('l4-163', 2, [('Half pitch, suffocate with organisation', 'Suffocate with organisation'), ('Halber Platz, ersticken mit Organisation', 'Ersticken mit Organisation')]),
 ('l4-164', 0, [('Cross after cross, little return', 'Crosses, little return'), ('Flanke um Flanke, wenig Ertrag', 'Flanken, wenig Ertrag')]),
 ('l4-164', 1, [('Definition first, then the number', 'Definition before number'), ('Erst die Definition, dann die Zahl', 'Definition vor Zahl')]),
 ('l4-169', 0, [('Deep block, more than numbers', 'Block beyond numbers'), ('Tiefer Block, mehr als Zahlen', 'Block über Zahlen')]),
 ('l4-170', 0, [('Expected goals from shots taken', 'xG from shots'), ('Erwartete Tore aus echten Schüssen', 'xG aus Schüssen')]),
 ('l4-170', 2, [('Line steps, flag stays late', 'Flag stays late'), ('Linie rückt vor, Fahne bleibt spät', 'Fahne bleibt spät')]),
 ('l4-171', 0, [('Two forwards face five backs', 'Two against five'), ('Zwei Stuermer gegen fuenf Verteidiger', 'Zwei gegen fünf')]),
 ('l4-171', 1, [('Stay a metre off strong striker', 'Strong striker, distance'), ('Abstand zum starken Stuermer halten', 'Starker Stürmer, Abstand')]),
 ('l4-171', 2, [('Fresh legs protect the lead', 'Fresh legs protect'), ('Frische Beine schuetzen die Fuehrung', 'Frische Beine schützen')]),
 ('l4-174', 0, [('Compact block leaves little room', 'Compact block, squeezed'), ('Kompakter Block laesst wenig Raum', 'Kompakter Block, eng')]),
 ('l4-174', 1, [('Draw them over, switch to space', 'Draw over, switch'), ('Rueberlocken, dann in freien Raum', 'Rüberlocken, dann wechseln')]),
 ('l4-178', 1, [('Race into the other half', 'Race, other half'), ('Rennen in die andere Hälfte', 'Rennen, andere Hälfte')]),
 ('l4-187', 1, [('Leave the ball, touch colour, recover', 'Leave, touch, recover'), ('Ball lassen, Farbe berühren, holen', 'Lassen, berühren, holen')]),
 ('l4-188', 0, [('Race to middle, dribble balls back', 'Middle, balls back'), ('Zur Mitte sprinten, Baelle zurueck', 'Mitte, Bälle zurück')]),
 ('p-06', 2, [('Role offered, not only money', 'Role, not money'), ('Rolle angeboten, nicht nur Geld', 'Rolle, nicht Geld')]),
 ('p-14', 2, [('Hot emotions cooled before talk', 'Emotions cooled first'), ('Heiße Emotionen vor Gespräch gekühlt', 'Emotionen kühlen zuerst')]),
 ('p-17', 1, [('Young and veteran learn together', 'Young, veteran, together'), ('Jung und erfahren lernen gemeinsam', 'Jung, erfahren, gemeinsam')]),
 ('p-22', 2, [('Hides when it gets tight', 'Hides when tight'), ('Versteckt sich, wenn es eng wird', 'Versteckt bei Enge')]),
 ('p-23', 0, [('Forty pages are an archive', 'Forty pages, archive'), ('Vierzig Seiten sind ein Archiv', 'Vierzig Seiten, Archiv')]),
 ('p-23', 2, [('Data plus eye is analysis', 'Data plus eye'), ('Daten plus Auge ist Analyse', 'Daten plus Auge')]),
 ('p-24', 1, [('Private burden met with support', 'Support carries burden'), ('Private Last mit Unterstützung getragen', 'Unterstützung trägt Last')]),
 ('p-25', 0, [('One style, chosen and owned', 'Style chosen, owned'), ('Ein Stil, gewählt und vertreten', 'Stil gewählt, vertreten')]),
 ('p-26', 0, [('Read as a possession side, pressed deep', 'Possession, pressed deep'), ('Als Ballbesitz-Team gelesen, tief gepresst', 'Ballbesitz, tief gepresst')]),
 ('p-26', 1, [('The plan dies early, adapt prepared', 'Plan dies, adapt'), ('Plan stirbt früh, Anpassung vorbereitet', 'Plan stirbt, anpassen')]),
 ('p-28', 2, [('Penalty lost in head before shot', 'Lost in head'), ('Elfmeter im Kopf schon verloren', 'Im Kopf verloren')]),
 ('p-36', 1, [('Sleep is part of recovery', 'Sleep is recovery'), ('Schlaf ist Teil der Erholung', 'Schlaf ist Erholung')]),
 ('p-36', 2, [('Each player, his own recovery plan', 'Recovery plan, personal'), ('Jeder Spieler, sein eigener Erholungsplan', 'Jeder eigener Plan')]),
 ('p-39', 2, [('Plan the week from the match', 'Plan from match'), ('Woche aus dem Spiel planen', 'Aus Spiel planen')]),
 ('p-41', 1, [('Every clip tests a principle', 'Every clip tests'), ('Jeder Clip prüft ein Prinzip', 'Jeder Clip prüft')]),
 ('p-43', 0, [('One phase, one question daily', 'Phase, question, daily'), ('Eine Phase, eine Frage täglich', 'Phase, Frage, täglich')]),
 ('p-45', 0, [('Buy the gap, not the name', 'Need, not name'), ('Lücke kaufen, nicht den Namen', 'Bedarf, nicht Name')]),
 ('p-45', 2, [('Strengths the model truly needs', 'What model needs'), ('Stärken, die das Modell braucht', 'Was Modell braucht')]),
 ('p-50', 0, [('Opponents read it, add a route', 'Read: add route'), ('Gegner lesen es, Route ergänzen', 'Gelesen: Route ergänzen')]),
 ('p-53', 2, [('They gave us the wings', 'They gave wings'), ('Sie gaben uns die Flügel', 'Sie gaben Flügel')]),
 ('p-66', 0, [('Joker arrives without a brief', 'Joker, no brief'), ('Joker kommt ohne klare Aufgabe', 'Joker, keine Aufgabe')]),
 ('p-68', 2, [('Read three games, not one', 'Read three games'), ('Drei Spiele lesen, nicht eins', 'Drei Spiele lesen')]),
 ('p-69', 2, [('Few scenes, each with a decision', 'Few scenes, decisions'), ('Wenige Szenen, jede mit Entscheidung', 'Wenige Szenen, Entscheidungen')]),
 ('p-75', 1, [('When data says ease off, ease off', 'Data: ease off'), ('Sagen Daten Entlastung, dann entlasten', 'Daten: Entlastung jetzt')]),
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
    frag = {"lane": "visuals-verdict8",
            "rule": "80 already-strict 2-label scenes (all 56 remaining l4 "
                    "l4-114[0]..l4-188[0] + first 24 p p-06[2]..p-75[1]) "
                    "whose shortest "
                    "label is exactly 5 words; hand EN+DE verdict pairs at "
                    "2-3 words from each scene's own labels/caption, no "
                    "space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] in ("l4", "p"), lid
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
        entry = {"id": lid, "scene": i, "kind": "verdict8-craft",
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
    note = (" Verdict8 refill batch (2026-12-29): 80 strict min-5-word "
            "l4+p scenes gained hand EN+DE verdict pairs at "
            "2-3 words from their own labels/caption; schematic/spot "
            "untouched.")
    if "Verdict8 refill batch" not in sp["note"]:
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
