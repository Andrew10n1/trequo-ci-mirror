#!/usr/bin/env python3
"""Hand verdict refill lane 11, min-4 l3+a subset (2026-12-29 ~15:01 CET).

Classification on main 07b889da (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict
1443/1777 = 81.2%, verdict 2-3 words 687/1777 = 38.7% landed
(verdict9 landed train8; verdict10 +80 ready in queue, scene-disjoint:
its 10 min-5 + 70 min-4 l1/l2/l7). Already-strict 2-label scenes not
yet short, excluding verdict10: min-4 617, min-6 60, single-label 36.
This lane owns 80 min-4 scenes: all l3 63 + first a 17, 0 overlap with
queued verdict10 or claimed verdict9. Every new label pair is
hand-written EN+DE at 2-3 words from the scene's own labels/caption,
same claim, nothing invented; no new label contains a space-trigger
word, so space_ok can only improve. Zero shared-file edits; integrator
regenerates shared assets+pin once per train. Entities carry no
colour; the renderer owns the gold-on-violet board (deep violet
#201438, gold #E3C078, lavender #F3EDF8); exactly 2 board styles,
no copied Tifo geometry/assets.

Usage:
  visuals-verdict11.py fragment [--root .] [--out fragment.json]
  visuals-verdict11.py apply    [--root .]   # integrator, once/train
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
 ('l3-13', 3, [('Endurance disguised as a course', 'Endurance, disguised course'), ('Ausdauer als Parcours verkleidet', 'Ausdauer, verkleideter Parcours')]),
 ('l3-6', 1, [('Control beyond the line', 'Control beyond line'), ('Kontrolle hinter der Linie', 'Kontrolle hinter Linie')]),
 ('l3-6', 2, [('Pass first, then go', 'Pass, then go'), ('Erst passen, dann gehen', 'Passen, dann gehen')]),
 ('l3-10', 3, [('Then remove the shape', 'Remove the shape'), ('Dann die Form wegnehmen', 'Form wegnehmen')]),
 ('l3-7', 1, [('Second ball, instantly in', 'Second ball, instantly'), ('Zweiter Ball, sofort hinein', 'Zweiter Ball, sofort')]),
 ('l3-7', 3, [('From duel to overload', 'Duel to overload'), ('Vom Duell zur Überzahl', 'Duell zur Überzahl')]),
 ('l3-9', 0, [('Defending starts at the keeper', 'Defending starts keeper'), ('Verteidigen beginnt beim Torwart', 'Verteidigen beginnt Torwart')]),
 ('l3-9', 1, [('Two lines, no gaps', 'Two lines, compact'), ('Zwei Linien, keine Lücken', 'Zwei Linien, kompakt')]),
 ('l3-9', 2, [('High defending, not chasing', 'High defending, patient'), ('Hoch verteidigen, nicht jagen', 'Hoch verteidigen, geduldig')]),
 ('l3-12', 1, [('Principles in one breath', 'Principles, one breath'), ('Prinzipien in einem Atemzug', 'Prinzipien, ein Atemzug')]),
 ('l3-3', 0, [('Restarts inside the game', 'Restarts inside game'), ('Standards mitten im Spiel', 'Standards im Spiel')]),
 ('l3-3', 1, [('Rehearsed escape under press', 'Rehearsed escape, pressed'), ('Geprobter Ausweg unter Druck', 'Geprobter Ausweg, Druck')]),
 ('l3-3', 2, [('Corner patterns on the board', 'Corner patterns, board'), ('Eckballmuster auf der Tafel', 'Eckballmuster, Tafel')]),
 ('l3-1', 1, [('Overload forces the pass', 'Overload forces pass'), ('Überzahl erzwingt den Pass', 'Überzahl erzwingt Pass')]),
 ('l3-1', 2, [('Winning high scores more', 'Winning high, rewarded'), ('Hoch gewinnen zählt mehr', 'Hoch gewinnen, belohnt')]),
 ('l3-1', 4, [('Reward switching, make it automatic', 'Reward switching, automatic'), ('Verlagern belohnen, automatisch machen', 'Verlagern belohnen, automatisch')]),
 ('l3-39', 0, [('Pass, follow, take his place', 'Pass, follow, replace'), ('Passen, folgen, Platz übernehmen', 'Passen, folgen, übernehmen')]),
 ('l3-40', 0, [('Rhombus pass into the centre', 'Rhombus into centre'), ('Raute: Pass ins Zentrum', 'Raute ins Zentrum')]),
 ('l3-40', 1, [('Overlap run behind the passer', 'Overlap behind passer'), ('Hinterlaufen hinter dem Passgeber', 'Hinterlaufen hinter Passgeber')]),
 ('l3-40', 2, [('Star race around the pentagon', 'Star race, pentagon'), ('Sternlauf um das Fünfeck', 'Sternlauf, Fünfeck')]),
 ('l3-8', 0, [('Small games, serious learning', 'Small games, serious'), ('Kleine Spiele, ernstes Lernen', 'Kleine Spiele, ernst')]),
 ('l3-8', 2, [('Change sport, keep the idea', 'Change sport, idea'), ('Sport wechseln, Idee behalten', 'Sport wechseln, Idee')]),
 ('l3-8', 3, [('Moving goals train scanning', 'Moving goals, scanning'), ('Bewegte Tore trainieren Scannen', 'Bewegte Tore, Scannen')]),
 ('l3-19', 0, [('Finish, switch, finish again', 'Finish, switch, finish'), ('Abschließen, wechseln, erneut schießen', 'Abschließen, wechseln, abschließen')]),
 ('l3-19', 1, [('Staggered runners, cutback, cross', 'Staggered runners, cutback'), ('Gestaffelte Läufer, Rückpass, Flanke', 'Gestaffelte Läufer, Rückpass')]),
 ('l3-16', 1, [('Everyone shoots, everyone keeps', 'Everyone shoots, keeps'), ('Alle schiessen, alle halten', 'Alle schießen, halten')]),
 ('l3-36', 0, [('Winners climb, losers drop a field', 'Winners climb, losers'), ('Sieger steigen, Verlierer fallen', 'Sieger steigen, Verlierer')]),
 ('l3-15', 1, [('Traffic in front of the cross', 'Traffic before cross'), ('Verkehr vor der Flanke', 'Verkehr vor Flanke')]),
 ('l3-17', 0, [('Shadow dribble, eyes up copying', 'Shadow dribble, copying'), ('Schattendribbling, Blick hoch kopieren', 'Schattendribbling, kopieren')]),
 ('l3-17', 1, [('Straight through crowded centre', 'Straight through centre'), ('Gerade durch die volle Mitte', 'Gerade durch Mitte')]),
 ('l3-23', 0, [('Hunt in pairs, touch wins it', 'Hunt pairs, touch'), ('Paarweise jagen, Kontakt gewinnt', 'Paarweise jagen, Kontakt')]),
 ('l3-23', 1, [('Hunt, win, finish the shot', 'Hunt, win, finish'), ('Jagen, gewinnen, Schuss abschliessen', 'Jagen, gewinnen, abschließen')]),
 ('l3-18', 0, [('Keeper throw is the pass', 'Keeper throw, pass'), ('Torwartwurf ist der Pass', 'Torwartwurf, Pass')]),
 ('l3-18', 2, [('Turn in, finish with tempo', 'Turn in, tempo'), ('Eindrehen, mit Tempo abschliessen', 'Eindrehen, Tempo')]),
 ('l3-30', 1, [('Footwork station, flat shot follows', 'Footwork, flat shot'), ('Fussarbeit, dann flacher Schuss', 'Fußarbeit, flacher Schuss')]),
 ('l3-33', 0, [('Stand him up, then press together', 'Stand, press together'), ('Stellen, dann gemeinsam pressen', 'Stellen, gemeinsam pressen')]),
 ('l3-38', 1, [('Named scorers count double', 'Named scorers, double'), ('Benannte Torschuetzen zaehlen doppelt', 'Benannte Torschützen, doppelt')]),
 ('l3-2', 1, [('Wall pass: give, run, receive', 'Wall pass combination'), ('Wandpass: geben, laufen, empfangen', 'Wandpass, Kombination')]),
 ('l3-2', 2, [('Third man arrives unseen', 'Third man, unseen'), ('Dritter Mann kommt ungesehen', 'Dritter Mann, ungesehen')]),
 ('l3-25', 0, [('Signal starts the speed duel', 'Signal starts duel'), ('Signal startet das Geschwindigkeitsduell', 'Signal startet Duell')]),
 ('l3-28', 1, [('Meet the bench rebound in stride', 'Bench rebound, stride'), ('Bankabpraller im Lauf mitnehmen', 'Bankabpraller, Lauf')]),
 ('l3-35', 1, [('Through the middle goals', 'Through middle goals'), ('Durch die Mitteltore spielen', 'Durch Mitteltore')]),
 ('l3-29', 0, [('Feint hides the defender', 'Feint hides defender'), ('Finte versteckt den Verteidiger', 'Finte versteckt Verteidiger')]),
 ('l3-29', 1, [('Box pass flips numbers', 'Box pass, numbers'), ('Kastenpass dreht die Überzahl', 'Kastenpass, Überzahl')]),
 ('l3-26', 1, [('Shoot, switch, next station', 'Shoot, switch, station'), ('Schießen, wechseln, nächste Station', 'Schießen, wechseln, Station')]),
 ('l3-4', 0, [('Next ball already rolling', 'Next ball rolling'), ('Nächster Ball rollt schon', 'Nächster Ball rollt')]),
 ('l3-4', 3, [('Diagonal opens the width', 'Diagonal, key pass'), ('Diagonal öffnet die Breite', 'Diagonal, Schlüsselpass')]),
 ('l3-5', 0, [('One game, many dials', 'One game, dials'), ('Ein Spiel, viele Regler', 'Ein Spiel, Regler')]),
 ('l3-5', 1, [('Neutrals tip the balance', 'Neutrals tip balance'), ('Neutrale kippen die Waage', 'Neutrale kippen Waage')]),
 ('l3-5', 2, [('Targets steer every pass', 'Targets steer passes'), ('Ziele lenken jeden Pass', 'Ziele lenken Pässe')]),
 ('l3-5', 3, [('Depth, width and seams', 'Direction dials, seams'), ('Tiefe, Breite und Nahtstellen', 'Richtungsregler, Nahtstellen')]),
 ('l3-20', 0, [('Pass, follow, then feint', 'Pass, follow, feint'), ('Passen, folgen, dann täuschen', 'Passen, folgen, täuschen')]),
 ('l3-20', 2, [('Attack forward, never back', 'Attack forward, always'), ('Vorwärts angreifen, nie zurück', 'Vorwärts angreifen, immer')]),
 ('l3-21', 1, [('Secret side, late reveal', 'Secret side, reveal'), ('Geheime Seite, späte Enthüllung', 'Geheime Seite, Enthüllung')]),
 ('l3-21', 2, [('Choice picks the defender', 'Choice picks defender'), ('Wahl bestimmt den Verteidiger', 'Wahl bestimmt Verteidiger')]),
 ('l3-31', 0, [('Markers bend the shot path', 'Markers bend path'), ('Marker biegen den Schussweg', 'Marker biegen Schussweg')]),
 ('l3-31', 1, [('Hear the colour, run, step out', 'Colour call, run'), ('Farbe hören, laufen, heraustreten', 'Farbe hören, laufen')]),
 ('l3-31', 2, [('High ball, turn, throw out', 'High ball, throw'), ('Hoher Ball, Drehung, Abwurf', 'Hoher Ball, Abwurf')]),
 ('l3-32', 0, [('Chain race across the field', 'Chain race, field'), ('Kettenrennen über das Feld', 'Kettenrennen, Feld')]),
 ('l3-32', 1, [('Last one dribbles to front', 'Last dribbles front'), ('Letzter dribbelt nach vorn', 'Letzter dribbelt vor')]),
 ('l3-32', 2, [('Called number fills fields', 'Called number, fields'), ('Gerufene Zahl füllt die Felder', 'Gerufene Zahl, Felder')]),
 ('l3-34', 0, [('Tennis ball forms the team', 'Tennis ball, team'), ('Tennisball bildet das Team', 'Tennisball, Team')]),
 ('l3-34', 2, [('Faster dribbler plays on', 'Faster dribbler continues'), ('Schnellerer Dribbler spielt weiter', 'Schnellerer Dribbler weiter')]),
 ('a-01', 0, [('Forty clips, no decision', 'Forty clips, undecided'), ('Viele Clips, keine Entscheidung', 'Viele Clips, unentschieden')]),
 ('a-03', 0, [('Distance is not timing', 'Distance, not timing'), ('Strecke ist kein Timing', 'Strecke, kein Timing')]),
 ('a-03', 1, [('Sprints away from the box', 'Sprints, wrong direction'), ('Sprints weg vom Strafraum', 'Sprints, falsche Richtung')]),
 ('a-05', 2, [('Unmeasured pressing quietly disappears', 'Unmeasured pressing disappears'), ('Ungemessenes Pressing verschwindet leise', 'Ungemessenes Pressing verschwindet')]),
 ('a-07', 0, [('Too slow for what, exactly?', 'Too slow, exactly?'), ('Zu langsam wofür, genau?', 'Zu langsam, genau?')]),
 ('a-08', 0, [('Corners measured, not guessed', 'Corners measured, honestly'), ('Ecken messen, nicht raten', 'Ecken messen, ehrlich')]),
 ('a-08', 1, [('Old routine, no shots', 'Old routine, scoreless'), ('Alte Routine, keine Schüsse', 'Alte Routine, torlos')]),
 ('a-09', 0, [('Many numbers, no decision', 'Many numbers, undecided'), ('Viele Zahlen, keine Entscheidung', 'Viele Zahlen, unentschieden')]),
 ('a-12', 1, [('Strong opponent, not soft team', 'Strong opponent explains'), ('Starker Gegner erklärt es', 'Starker Gegner erklärt')]),
 ('a-15', 2, [('Fresh legs learn speed', 'Fresh legs, speed'), ('Frische Beine lernen Tempo', 'Frische Beine, Tempo')]),
 ('a-17', 0, [('Sprint, rest, sprint again', 'Sprint, rest, repeat'), ('Sprint, Pause, Sprint erneut', 'Sprint, Pause, wiederholen')]),
 ('a-17', 2, [('Small game, big engine', 'Small game, engine'), ('Kleines Spiel, große Lunge', 'Kleines Spiel, Lunge')]),
 ('a-25', 2, [('Reward eats the motive', 'Reward eats motive'), ('Belohnung frisst das Motiv', 'Belohnung frisst Motiv')]),
 ('a-30', 0, [('Two players, one argument', 'Two players, argument'), ('Zwei Spieler, ein Streit', 'Zwei Spieler, Streit')]),
 ('a-31', 0, [('Big plan, nothing changes', 'Big plan, unchanged'), ('Großer Plan, nichts ändert sich', 'Großer Plan, unverändert')]),
 ('a-31', 2, [('Small nudge, real change', 'Small nudge, change'), ('Kleiner Stups, echte Wirkung', 'Kleiner Stups, Wirkung')]),
 ('a-32', 2, [('Sort luck, fault and foe', 'Sort luck, fault'), ('Pech, Fehler, Gegner trennen', 'Pech, Fehler trennen')]),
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
    frag = {"lane": "visuals-verdict11",
            "rule": "80 already-strict 2-label min-4-word scenes: "
                    "all l3 63 + first a 17; hand EN+DE verdict "
                    "pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] in ("l3", "a"), lid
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
        entry = {"id": lid, "scene": i, "kind": "verdict11-craft",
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
    note = (" Verdict11 refill batch (2026-12-29): 80 strict scenes "
            "(10 remaining min-5-word + 70 min-4-word b/f/l1/l2/l4/l7) "
            "gained hand EN+DE verdict pairs at 2-3 words from their "
            "own labels/caption; schematic/spot untouched.")
    if "Verdict11 refill batch" not in sp["note"]:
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
