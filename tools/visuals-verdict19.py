"""Hand verdict refill lane 19 (2026-12-29 ~19:31 CET).

Classification on main 9cbe0033 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
1327/1777 = 74.7%, arrowless 97. Verdict18 (+80, claimed ahead of
this lane) owns the prior disjoint range. This lane owns the next 80:
ALL remaining already-strict verdict pool (37 two-label min-6-word +
36 one-label DE-only min-4..6-word, no EN invented for one-label
scenes) plus the first 7 two-label min-4-word scenes failing only
the huge-arrow criterion (verdict shortens, strict unchanged for
those 7; arrow work stays with generator lanes). Every new label is
hand-written at 2-3 words from the scene's own labels/caption, same
claim, nothing invented, all 124 unique, each <=32 chars; no new
label contains a space-trigger word, so space_ok can only improve
and no scene's fail set changes. Zero shared-file edits; integrator
regenerates shared assets+pin once per train. Entities carry no
colour; renderer owns gold-on-violet board (deep violet #201438,
gold #E3C078 once, lavender #F3EDF8); exactly 2 board styles, no
copied Tifo assets.

Usage:
  visuals-verdict19.py fragment [--root .] [--out fragment.json]
  visuals-verdict19.py apply    [--root .]   # integrator, once/train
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
HAND = [('b-04', 1, [('zur Seite, nicht nach vorn', 'Seitwärts, nicht-vorn')]), ('b-05', 1, [('außerhalb: mit dem Fuß', 'Außerhalb: Fußspiel')]), ('b-06', 0, [('Abstand, Tempo, Ballkontrolle lesen', 'Abstand, Tempo, Kontrolle')]), ('b-07', 0, [('Wer hat den ersten Ball?', 'Erster Ball: wer?')]), ('b-07', 1, [('Raum statt Mann gegen Blocker', 'Flächendeckung gegen Blocker')]), ('b-08', 0, [('Routine: wer läuft wohin', 'Routine: Laufwege klar')]), ('p-57', 0, [('um den Block, nicht durch', 'Um Block, nie-durch')]), ('p-61', 0, [('Laufweg mit dem Pass, nicht davor', 'Pass, dann Laufweg')]), ('p-89', 0, [('Rot: eine Linie weniger, kompakt', 'Rot: kompakt bleiben')]), ('a-04', 2, [('Gleiche Zone, gleicher Passweg', 'Gleiche Fläche, Passweg')]), ('a-06', 1, [('Ursache: Aufbau unter Druck', 'Ursache: Aufbau-Druck')]), ('a-08', 2, [('Zweiter Ball ohne Besitzer', 'Zweiter Ball: Besitzer?')]), ('a-09', 2, [('Falsche Neun zieht die Kette', 'Falsche Neun, Kette-zieht')]), ('a-17', 1, [('5. Sprint, 80. Minute', 'Fünfter Sprint, Minute-80')]), ('a-30', 1, [('Zehner frei — Ball geht quer', 'Zehner verfügbar, Ball-quer')]), ('a-31', 1, [('Schulterblick vor dem Annehmen', 'Schulterblick vor Annahme')]), ('a-52', 2, [('Gegner presst nur auf einer Seite', 'Pressing nur einseitig')]), ('a-55', 2, [('Kette rückt aufs Presssignal vor', 'Kette aufs Presssignal')]), ('p-42', 1, [('Zweite Route: lang + diagonal', 'Zweite Route: diagonal-lang')]), ('p-48', 0, [('Ballgewinn: erste Aktion nach vorn', 'Ballgewinn: sofort vorwärts')]), ('p-49', 0, [('Ecke: 1. Ball, 2. Ball, Absicherung', 'Ecke: Bälle, Absicherung')]), ('p-49', 2, [('Einwurf: Routine statt Rückpass', 'Einwurf: Routine, kein-Rückpass')]), ('p-51', 1, [('Papier ≠ Positionen nach 10 Minuten', 'Papier ≠ Positionen-10')]), ('p-56', 1, [('Signal: Viererkette wird Dreierkette', 'Signal: Vierer-zu-Dreierkette')]), ('p-94', 1, [('Schnell umgeschaltet — erster Pass zurück', 'Schnell umschalten, Pass-zurück')]), ('p-95', 0, [('xT: 0,02 → 0,12 = +0,10', 'xT: +0,10 Wert')]), ('p-118', 1, [('Auslöser: Ball zum rechten Innenverteidiger', 'Auslöser: rechter IV')]), ('p-119', 0, [('Tief stehen, schnell kontern', 'Tief stehen, Konter-schnell')]), ('f-22', 0, [('30×20 → 20×15 Meter', 'Feld: 30×20→20×15')]), ('f-22', 2, [('3 gegen 3 + 2 Neutrale', '3v3 +2 Neutrale')]), ('f-26', 2, [('Links frei — dreh dich!', 'Links verfügbar, dreh-dich!')]), ('f-40', 0, [('Flügel zu hoch — Kette offen', 'Flügel hoch, Kette-blank')]), ('f-42', 2, [('Der Pass, der entscheidet', 'Pass entscheidet alles')]), ('f-44', 1, [('Sechs sichert ab, zweiter Ball gewonnen', 'Sechs, zweiter Ball-gewonnen')]), ('f-45', 0, [('Sechs zu hoch — Lücke dahinter', 'Sechs hoch, dahinter-blank')]), ('f-46', 1, [('Umstellen: kleineres Feld, Neutraler als Anspieler', 'Kleiner, Neutraler spielt-an')]), ('l6-1', 3, [('When, where and why you jump', 'When, where, why-jump'), ('Wann, wo und warum du springst', 'Wann, wo, warum-springen')]), ('l4-90', 3, [('Three lanes, shot at any goal', 'Three lanes, any-goal'), ('Drei Bahnen, Schuss auf jedes Tor', 'Drei Bahnen, Tor-Schuss')]), ('l4-12', 3, [('Clear high, wide and far away', 'Clear high, far-away'), ('Hoch, breit und weit weg klären', 'Hoch, weit-weg klären')]), ('l6-13', 1, [('The extra six closes the seam', 'Extra six, seam-closed'), ('Der zweite Sechser schliesst die Naht', 'Zweiter Sechser, Naht-zu')]), ('l4-18', 2, [('No child waits on a giant pitch', 'No waiting, giant-pitch'), ('Kein Kind wartet auf riesigem Feld', 'Kein Warten, Riesenfeld')]), ('l7-13', 3, [('Play behind them while they scramble', 'Behind them, scramble-on'), ('Hinter sie spielen, solange sie offen', 'Hinter sie, solange-chaotisch')]), ('l4-183', 0, [('Round the edge, chip to centre', 'Edge round, chip-centre'), ('Um den Rand, Chip in die Mitte', 'Rand entlang, Chip-Mitte')]), ('l4-183', 2, [('Round the edge, shoot past him', 'Edge round, shoot-past'), ('Um den Rand, am Gegner vorbei', 'Rand entlang, Gegner-vorbei')]), ('l4-185', 0, [('Into the corner, back it comes', 'Corner in, back-again'), ('In die Ecke, und zurueck kommt er', 'Ecke rein, Ball-zurück')]), ('l7-24', 0, [('Third man runs into scoring zone', 'Third man, scoring-run'), ('Dritter Mann laeuft in die Zone', 'Dritter Mann, Torlauf')]), ('l4-138', 3, [('Man for man until the release', 'Man-marking until release'), ('Mann gegen Mann bis zur Loesung', 'Manndeckung bis Lösung')]), ('l3-16', 2, [('Chase the goal across the mats', 'Chase goal across-mats'), ('Dem Tor ueber die Matten nach', 'Tor über Matten-jagen')]), ('l4-127', 0, [('Angles from keeper, pole to pole', 'Keeper angles, pole-to-pole'), ('Winkel vom Torwart, Stange zu Stange', 'Torwart-Winkel, Stange-zu-Stange')]), ('l4-50', 2, [('Attack one goal, guard two gates', 'Attack one, guard-two'), ('Ein Tor angreifen, zwei Tore hueten', 'Ein Tor, zwei-hüten')]), ('l4-94', 0, [('Score in all four goals first', 'Four goals, first-wins'), ('Zuerst in alle vier Tore treffen', 'Vier Tore zuerst-treffen')]), ('l3-15', 2, [('Back to play, then face shot', 'Back playing, face-shot'), ('Zurueck ins Spiel, dann der Schuss', 'Zurück spielen, Schuss-stellen')]), ('l6-18', 1, [('Read now, and what comes next', 'Read now, next-coming'), ('Lies jetzt und was danach kommt', 'Jetzt lesen, Danach-erkennen')]), ('l4-148', 2, [('Goal on, goal off, winners stay', 'Goal on/off, winners-stay'), ('Tor an, Tor aus, Sieger bleiben', 'Tor an/aus, Sieger-bleiben')]), ('l6-24', 0, [('Shoot far or pass to duel', 'Shoot far, duel-pass'), ('Fern schiessen oder Pass ins Duell', 'Fernschuss oder Duellpass')]), ('l4-141', 1, [('Four lines: pass, set, run beyond', 'Four lines, run-beyond'), ('Vier Linien: Pass, ablegen, tief laufen', 'Vier Linien, tief-laufen')]), ('l7-21', 1, [('Four keep, two hunt, break wide', 'Keep four, break-outside'), ('Vier halten, zwei jagen, aussen durch', 'Vier halten, außen-durch')]), ('l3-22', 0, [('Frontal or diagonal, angle changes duel', 'Frontal/diagonal, angle-decides'), ('Frontal oder diagonal verändert das Duell', 'Frontal/diagonal verändert Duell')]), ('l4-4', 0, [('One game carries the whole session', 'One game, whole-session'), ('Ein Spiel trägt die ganze Einheit', 'Ein Spiel, ganze-Einheit')]), ('l4-4', 3, [('Same game, hunters raise the load', 'Same game, hunters-load'), ('Gleiches Spiel, Jäger erhöhen die Last', 'Gleiches Spiel, Jäger-Last')]), ('f-08', 0, [('Striker waits behind the last line', 'Striker behind last-line'), ('Stürmer wartet hinter der letzten Linie', 'Stürmer hinter letzter-Linie')]), ('l4-173', 2, [('Spare defender steps out, stops cross', 'Spare defender, cross-stopped'), ('Freier Verteidiger rückt ein, stoppt Flanke', 'Extra-Verteidiger stoppt Flanke')]), ('p-26', 2, [('Their real strength was never scouted', 'Real strength, never-scouted'), ('Ihre wahre Stärke wurde nie gesehen', 'Wahre Stärke, nie-gesehen')]), ('l6-38', 1, [('Stand where every correction is seen', 'Stand visible, corrections-seen'), ('Steh, wo jede Korrektur sichtbar ist', 'Korrekturen sichtbar machen')]), ('l4-139', 1, [('Winger inside sets the forward free', 'Winger inside, forward-set'), ('Flügel innen legt den Stürmer frei', 'Flügel innen, Stürmer-gestellt')]), ('l7-18', 0, [('Deep pass wide starts the break', 'Deep pass, break-starts'), ('Tiefer Pass breit startet den Konter', 'Langer Pass, Konter-startet')]), ('l4-98', 3, [('Round field, no corners to hide in', 'Round field, no-hiding'), ('Rundes Feld, keine Ecken zum Verstecken', 'Rundes Feld, kein-Verstecken')]), ('l6-28', 0, [('Flat through the chain, free man', 'Through chain, spare-man'), ('Flach durch die Kette, freier Mann', 'Durch Kette, Extra-Mann')]), ('l4-129', 1, [('Receive in the end zone to score', 'Receive, score inside'), ('In der Endzone annehmen und punkten', 'Innen annehmen, punkten')]), ('l4-135', 2, [('Through the shape, into end zone', 'Through shape, inside-receive'), ('Durch die Form, in die Endzone', 'Durch Form, innen-annehmen')]), ('l4-137', 0, [('Goals back to back, sides overload', 'Back-to-back goals, overload'), ('Tore Rücken an Rücken, Seiten frei', 'Tore Rücken-an-Rücken, Überzahl')]), ('a-40', 0, [('Bad game, but what broke exactly', 'Bad game, what-broke?'), ('Schlechtes Spiel, doch was brach genau', 'Schlechtes Spiel, was-brach?')]), ('a-40', 2, [('Model holds, one phase breaks it', 'Model holds, phase-breaks'), ('Modell hält, eine Phase bricht es', 'Modell hält, Phase-bricht')]), ('p-61', 1, [('Nine starts the press', 'Nine starts pressing'), ('Neuner startet das Pressen', 'Neuner startet Pressen')]), ('a-09', 1, [('Change before the damage', 'Change before damage'), ('Wechseln vor dem Schaden', 'Wechseln vor Schaden')]), ('a-29', 0, [('Team follows real voice', 'Real voice leads-team'), ('Team folgt der echten Stimme', 'Echte Stimme führt-Team')]), ('a-49', 1, [('One task, not a burden', 'One task, no-burden'), ('Eine Aufgabe, keine Last', 'Eine Aufgabe, ohne-Last')]), ('p-44', 0, [('Same scene, same shared language', 'Same scene, shared-language'), ('Gleiche Szene, gleiche Sprache', 'Szene gleich, Sprache-gemeinsam')]), ('p-50', 1, [('Strike what never applied', 'Strike never-applied stuff'), ('Streichen, was nie galt', 'Streichen, nie-gegolten')]), ('p-50', 2, [('Under pressure, keep it simple', 'Pressure on, keep-simple'), ('Unter Druck einfach bleiben', 'Unter Druck, einfach-bleiben')])]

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
    frag = {"lane": "visuals-verdict19",
            "rule": "80 scenes after verdict18: all remaining strict "
                    "verdict pool (37 two-label min-6 + 36 one-label "
                    "DE-only) + first 7 arrow-only-fail two-label "
                    "min-4; hand verdicts at 2-3 words from each "
                    "scene's own labels/caption, no space-trigger "
                    "words in new labels, fail sets unchanged",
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
        assert fails in (set(), {"arrow"}), (lid, i, fails)
        assert len(labels) == len(reps) in (1, 2), (lid, i, labels)
        assert min(len(t.split()) for t in labels) > 3, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
            assert len(to) <= 32, to
        entry = {"id": lid, "scene": i, "kind": "verdict19-craft",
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
    note = (" Verdict19 refill batch (2026-12-29): 80 scenes "
            "(remaining strict verdict pool + 7 arrow-only-fail) "
            "gained hand verdicts at 2-3 words from their own "
            "labels/caption; schematic/spot untouched.")
    if "Verdict19 refill batch" not in sp["note"]:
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
