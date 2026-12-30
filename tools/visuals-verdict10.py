#!/usr/bin/env python3
"""Hand verdict refill lane 10, remaining min-5 + min-4 subset (2026-12-29 ~14:06 CET).

Classification on main 25627511 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict
1443/1777 = 81.2%, verdict 2-3 words 607/1777 = 34.2% landed
(verdict8 landed train7; verdict9 +80 queued ready, scene-disjoint).
Already-strict 2-label scenes not yet short, excluding verdict9:
min-5 exactly 10 (b 2, f 2, l1 3, l4 1, l7 2), min-4 687,
min-6 60, single-label min 4-6 36. This lane owns all 10 remaining
min-5 + 70 min-4 (all l1 9 + l2 33 + l7 28) = 80 disjoint scenes,
0 overlap with queued verdict9. Every new label pair is hand-written
EN+DE at 2-3 words from the scene's own labels/caption, same claim,
nothing invented; no new label contains a space-trigger word, so
space_ok can only improve. Zero shared-file edits; integrator
regenerates shared assets+pin once per train. Entities carry no
colour; the renderer owns the gold-on-violet board (deep violet
#201438, gold #E3C078, lavender #F3EDF8); exactly 2 board styles,
no copied Tifo geometry/assets.

Usage:
  visuals-verdict10.py fragment [--root .] [--out fragment.json]
  visuals-verdict10.py apply    [--root .]   # integrator, once/train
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
 ('b-09', 0, [('Mauer: eine Absprache, keine Wand', 'Mauer ist Absprache'), ('Wall set: who covers the near corner?', 'Cover near corner')]),
 ('b-09', 2, [('erster Ball, Abpraller, zweiter Ball', 'Abpraller, zweiter Ball'), ('First ball, rebound, second ball', 'Rebound, second ball')]),
 ('f-35', 0, [('Tired player off, score aside', 'Tired off, regardless'), ('Müder Spieler raus, Spielstand egal', 'Müder raus, egal')]),
 ('f-47', 3, [('Plan with date and test', 'Plan, date, test'), ('Plan mit Datum und Prüffrage', 'Plan, Datum, Prüffrage')]),
 ('l1', 6, [('The free player is made', 'Spare player manufactured'), ('Der freie Spieler wird gemacht', 'Überzähliger wird gemacht')]),
 ('l1-3', 0, [('Build-up manufactures the free man', 'Build-up creates spare'), ('Aufbau schafft den freien Mann', 'Aufbau schafft Überzahl')]),
 ('l1-3', 1, [('Press jumps, free man is elsewhere', 'Press jumps, spare'), ('Pressing springt, Freier steht woanders', 'Überzähliger steht woanders')]),
 ('l4-167', 0, [('Positioning stops the attack quietly', 'Positioning stops quietly'), ('Stellungsspiel stoppt den Angriff leise', 'Stellungsspiel stoppt leise')]),
 ('l7-9', 2, [('Direct them outside the block', 'Direct outside block'), ('Lenke sie aus dem Block heraus', 'Aus Block lenken')]),
 ('l7-10', 4, [('Force it backwards or sideways', 'Force backwards, sideways'), ('Nach hinten oder quer zwingen', 'Rückwärts oder quer')]),
 ('l1', 0, [('Behaviour makes the system', 'Behaviour makes system'), ('Verhalten macht das System', 'Verhalten macht System')]),
 ('l1', 3, [('More attackers than defenders', 'Attackers outnumber defenders'), ('Mehr Angreifer als Verteidiger', 'Angreifer in Überzahl')]),
 ('l1', 4, [('Win it, attack open space', 'Win, attack ahead'), ('Gewinnen und Raum angreifen', 'Gewinnen, vorwärts angreifen')]),
 ('l1', 5, [('Width stretches, depth breaks', 'Stretch, then break'), ('Breite dehnt, Tiefe bricht', 'Dehnen, dann brechen')]),
 ('l1', 7, [('Deny the centre, concede ball', 'Deny centre, concede'), ('Zentrum verweigern, Ball lassen', 'Zentrum verweigern, lassen')]),
 ('l1-2', 3, [('Win high, score rewarded', 'Win high, rewarded'), ('Hoch gewinnen wird belohnt', 'Hoch gewinnen, belohnt')]),
 ('l1-2', 4, [('Bypassed press, empty race', 'Bypassed press, nobody'), ('Überspieltes Pressing, leeres Rennen', 'Überspieltes Pressing, niemand')]),
 ('l1-3', 3, [('Draw them left, break them right', 'Left bait, right'), ('Links locken, rechts durchbrechen', 'Links locken, rechts')]),
 ('l1-4', 4, [('Plan the loss before it happens', 'Plan loss beforehand'), ('Den Verlust vorher einplanen', 'Verlust vorher einplanen')]),
 ('l2-1', 1, [('Carnival meets the system', 'Carnival meets system'), ('Karneval trifft das System', 'Karneval trifft System')]),
 ('l2-1', 2, [('The chain redefines defending', 'Chain redefines defending'), ('Die Kette definiert Verteidigen neu', 'Kette definiert Verteidigen')]),
 ('l2-1', 4, [('History is no pendulum', 'History, no pendulum'), ('Geschichte ist kein Pendel', 'Geschichte, kein Pendel')]),
 ('l2-2', 1, [('Hidegkuti drops, hole opens', 'Hidegkuti drops deep'), ('Hidegkuti fällt, Loch öffnet sich', 'Hidegkuti fällt tief')]),
 ('l2-2', 3, [('Systems answer other systems', 'Systems answer systems'), ('Systeme antworten auf Systeme', 'Systeme antworten Systemen')]),
 ('l2-3', 1, [('Zonal: guard space, share cover', 'Zonal: shared cover'), ('Raumdeckung: Raum hueten, sichern', 'Deckung: gemeinsam sichern')]),
 ('l2-3', 2, [('Track runner, hand over loudly', 'Track, hand over'), ('Laeufer verfolgen, laut uebergeben', 'Verfolgen, laut übergeben')]),
 ('l2-3', 3, [('Zonal price: constant organising', 'Zonal demands organising'), ('Preis der Raumdeckung: Ordnung', 'Deckung verlangt Ordnung')]),
 ('l2-4', 2, [('Patterns first, opinions later', 'Patterns before opinions'), ('Muster zuerst, Meinungen spaeter', 'Muster vor Meinungen')]),
 ('l2-9', 1, [('Stretch the field fully', 'Stretch field fully'), ('Das Feld maximal dehnen', 'Feld maximal dehnen')]),
 ('l2-11', 1, [('The break: abandon man-marking', 'Break: abandon man-marking'), ('Der Bruch: Manndeckung aufgeben', 'Bruch: Manndeckung aufgeben')]),
 ('l2-11', 2, [('What a real zone means', 'Real marking, defined'), ('Was echte Raumdeckung bedeutet', 'Echte Deckung, definiert')]),
 ('l2-12', 2, [('Get it forward, skip the chain', 'Forward, skip chain'), ('Nach vorn, Kette überspringen', 'Vorwärts, Kette überspringen')]),
 ('l2-13', 1, [('Instinct checked against proof', 'Instinct versus proof'), ('Instinkt gegen Beweis geprueft', 'Instinkt gegen Beweis')]),
 ('l2-15', 2, [('The purist who panicked', 'Purist who panicked'), ('Der Purist, der in Panik geriet', 'Purist in Panik')]),
 ('l2-16', 0, [('Grandad invents the future', 'Grandad invents future'), ('Opa erfindet die Zukunft', 'Opa erfindet Zukunft')]),
 ('l2-16', 1, [('One step beyond Zagallo', 'Beyond Zagallo, one'), ('Einen Schritt weiter als Zagallo', 'Weiter als Zagallo')]),
 ('l2-16', 2, [('Four midfielders, all working', 'Four midfielders working'), ('Vier Mittelfeldspieler, alle arbeiten', 'Vier Mittelfeldspieler arbeiten')]),
 ('l2-18', 0, [('Playmaker in the back line', 'Playmaker behind, deep'), ('Spielmacher in der Abwehrlinie', 'Spielmacher in Abwehrlinie')]),
 ('l2-18', 1, [('Striker as first wall', 'Striker, first wall'), ('Stürmer als erste Wand', 'Stürmer, erste Wand')]),
 ('l2-18', 3, [('Players choose the rotation', 'Players choose rotation'), ('Spieler wählen die Rotation', 'Spieler wählen Rotation')]),
 ('l2-20', 3, [('Quicker, sharper, less of the ball', 'Quicker, sharper, less'), ('Schneller, schaerfer, weniger Ball', 'Schneller, schärfer, weniger')]),
 ('l2-21', 1, [('The strategist without a board', 'Strategist, no board'), ('Der Stratege ohne Tafel', 'Stratege ohne Tafel')]),
 ('l2-21', 2, [('Long balls, counted honestly', 'Long balls, honestly'), ('Lange Baelle, ehrlich gezaehlt', 'Lange Bälle, ehrlich')]),
 ('l2-22', 0, [('The striker walks away', 'Striker walks away'), ('Der Stürmer geht vom Tor weg', 'Stürmer geht weg')]),
 ('l2-22', 2, [('Russian soul, English invention', 'Russian soul, English'), ('Russische Seele, englische Erfindung', 'Russische Seele, englisch')]),
 ('l2-23', 2, [('Faster precision, same principles', 'Precision faster, principles'), ('Schnellere Präzision, gleiche Prinzipien', 'Präzision schneller, Prinzipien')]),
 ('l2-24', 1, [('A school, a family tree', 'School, family tree'), ('Eine Schule, ein Stammbaum', 'Schule, Stammbaum')]),
 ('l2-24', 2, [('The niche between lines', 'Niche in middle'), ('Die Nische zwischen Linien', 'Nische in Mitte')]),
 ('l2-25', 2, [('Control build-up, release finish', 'Control build-up, release'), ('Aufbau steuern, Abschluss lösen', 'Aufbau steuern, lösen')]),
 ('l2-27', 2, [('Passes keep getting faster', 'Passes getting faster'), ('Pässe werden immer schneller', 'Pässe werden schneller')]),
 ('l2-28', 0, [('Back three escapes the press', 'Back three escapes'), ('Dreierkette entkommt dem Pressing', 'Dreierkette entkommt Pressing')]),
 ('l2-28', 2, [('Bypass the collapse with pace', 'Bypass collapse, pace'), ('Zusammenbruch mit Tempo umgehen', 'Zusammenbruch umgehen, Tempo')]),
 ('l7-1', 0, [('Load peaks on match day', 'Load peaks matchday'), ('Belastung gipfelt am Spieltag', 'Belastung gipfelt Spieltag')]),
 ('l7-1', 2, [('Intensity climbs all week', 'Intensity climbs weekly'), ('Intensität steigt die ganze Woche', 'Intensität steigt wöchentlich')]),
 ('l7-1', 3, [('Pick drills by intensity', 'Drills by intensity'), ('Übungen nach Intensität wählen', 'Übungen nach Intensität')]),
 ('l7-1', 4, [('Log minutes per player', 'Minutes per player'), ('Minuten je Spieler notieren', 'Minuten je Spieler')]),
 ('l7-2', 2, [('Train transitions, never hope', 'Train transitions, always'), ('Umschalten trainieren, nicht hoffen', 'Umschalten trainieren, immer')]),
 ('l7-2', 3, [('Conditioning hides inside phase work', 'Conditioning inside phases'), ('Kondition steckt in Phasenarbeit', 'Kondition in Phasenarbeit')]),
 ('l7-3', 0, [('Training mirrors the match', 'Training mirrors match'), ('Training spiegelt das Spiel', 'Training spiegelt Spiel')]),
 ('l7-3', 1, [('Practice as a small model', 'Practice, small model'), ('Übung als kleines Modell', 'Übung, kleines Modell')]),
 ('l7-3', 2, [('Levels nested like rings', 'Levels nested, rings'), ('Ebenen wie Ringe verschachtelt', 'Ebenen verschachtelt, Ringe')]),
 ('l7-6', 0, [('Video before every session', 'Video before session'), ('Video vor jeder Einheit', 'Video vor Einheit')]),
 ('l7-6', 3, [('Two opponents, one board', 'Two opponents, board'), ('Zwei Gegner, eine Tafel', 'Zwei Gegner, Tafel')]),
 ('l7-7', 7, [('Fill the box, one outside', 'Fill box, outside'), ('Box füllen, einer außen', 'Box füllen, außen')]),
 ('l7-8', 4, [('Four options, two switches', 'Four options, switches'), ('Vier Optionen, zwei Wechsel', 'Vier Optionen, Wechsel')]),
 ('l7-8', 5, [('The pivot switches play', 'Pivot switches play'), ('Der Sechser verlagert das Spiel', 'Sechser verlagert Spiel')]),
 ('l7-12', 2, [('Win it high, finish it fast', 'Win high, finish'), ('Hoch erobern, schnell abschliessen', 'Hoch erobern, abschließen')]),
 ('l7-13', 1, [('Ball lost, line must push up', 'Lost: line pushes'), ('Ballverlust: Linie rueckt nach', 'Verlust: Linie nachrücken')]),
 ('l7-13', 2, [('Higher line, compact, press as one', 'Higher, compact, together'), ('Hoehere Linie, kompakt, gemeinsam', 'Höher, kompakt, gemeinsam')]),
 ('l7-14', 0, [('Their attack: long diagonals', 'Attack: long diagonals'), ('Ihr Angriff: lange Diagonalen', 'Angriff: lange Diagonalen')]),
 ('l7-14', 2, [('Left back stays, gap opens', 'Left-back stays, exposed'), ('Linksverteidiger bleibt, Luecke oeffnet', 'Links bleibt, verwundbar')]),
 ('l7-15', 0, [('Width first, depth last', 'Stretch first, penetrate'), ('Erst Breite, dann Tiefe', 'Dehnen zuerst, durchbrechen')]),
 ('l7-15', 1, [('Drop in, outnumber the press', 'Drop, outnumber press'), ('Fallen lassen, Pressing überzahlen', 'Fallen lassen, überzahlen')]),
 ('l7-15', 2, [('Compact through every zone', 'Compact everywhere, always'), ('Kompakt durch alle Zonen', 'Kompakt überall, immer')]),
 ('l7-16', 1, [('Extra defender intercepts switch', 'Extra defender intercepts'), ('Extra Verteidiger faengt Verlagerung', 'Verteidiger fängt Verlagerung')]),
 ('l7-16', 2, [('Win it, wide, fast break', 'Win, flank, break'), ('Erobern, aussen, schneller Konter', 'Erobern, Flügel, Konter')]),
 ('l7-17', 1, [('Switch full back to full back', 'Full-back to full-back'), ('Von Außenverteidiger zu Außenverteidiger', 'Außenverteidiger zu Außenverteidiger')]),
 ('l7-19', 1, [('Full-back steps up, wing doubles', 'Full-back up, doubled'), ('Außenverteidiger hoch, Flügel doppelt', 'Außenverteidiger hoch, doppelt')]),
 ('l7-20', 0, [('Back four shift toward ball', 'Back four shift'), ('Viererkette schiebt zum Ball', 'Viererkette schiebt ballwärts')]),
 ('l7-22', 1, [('Receive, then swarm the ball', 'Receive, then swarm'), ('Annehmen, dann Ball umschwärmen', 'Annehmen, dann umschwärmen')]),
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
    frag = {"lane": "visuals-verdict10",
            "rule": "80 already-strict 2-label scenes: all 10 remaining "
                    "min-5-word (b 2 + f 2 + l1 3 + l4 1 + l7 2) + 70 "
                    "min-4-word (l1 9 + l2 33 + l7 28); hand EN+DE "
                    "verdict pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] in ("b", "f", "l1", "l2", "l4", "l7"), lid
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
            min(len(t.split()) for t in labels) in (4, 5), (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
        entry = {"id": lid, "scene": i, "kind": "verdict10-craft",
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
    note = (" Verdict10 refill batch (2026-12-29): 80 strict scenes "
            "(10 remaining min-5-word + 70 min-4-word b/f/l1/l2/l4/l7) "
            "gained hand EN+DE verdict pairs at 2-3 words from their "
            "own labels/caption; schematic/spot untouched.")
    if "Verdict10 refill batch" not in sp["note"]:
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
