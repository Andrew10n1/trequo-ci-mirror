#!/usr/bin/env python3
"""Hand verdict refill, next min-5-word subset (2026-12-29).

Classification on main a4b5cef5 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict
1230/1777 = 69.2%, verdict 2-3 words 196/1777 = 11.0%. Already-strict
2-label scenes whose shortest label is exactly 5 words: 358, of which
82 are the ready visuals-verdict5 scenes and 0 overlap the claimed
visuals-tifo-arrow-ball (158) / visuals-verdict-craft (89) fragments.
This lane owns the next 80 disjoint scenes: all l5 4 + l6 34 + l7 23 +
l8 2 + first 17 l4. Every new label pair is hand-written EN+DE at 2-3
words from the scene's own labels/caption, same claim, nothing
invented; no new label contains a space-trigger word, so space_ok can
only improve. Zero shared-file edits; integrator regenerates shared
assets+pin once per train. Entities carry no colour; the renderer owns
the gold-on-violet board (deep violet #201438, gold #E3C078, lavender
#F3EDF8); no copied Tifo geometry/assets.

Usage:
  visuals-verdict6.py fragment [--root .] [--out fragment.json]
  visuals-verdict6.py apply    [--root .]   # integrator, once/train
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
 ('l5-1', 0, [('Belonging cues in the first minutes', 'Belonging cues first'), ('Zugehörigkeit in den ersten Minuten', 'Zugehörigkeit zuerst')]),
 ('l5-2', 3, [('Leaders visibly serve the standard', 'Leaders serve standard'), ('Führung lebt den Standard sichtbar', 'Führung lebt Standard')]),
 ('l5-6', 1, [('Plan a second look, not a verdict', 'Second look planned'), ('Zweiten Blick planen, kein Urteil', 'Zweiter Blick geplant')]),
 ('l5-6', 2, [('Competence and confidence, not size', 'Competence, not size'), ('Kompetenz und Vertrauen, nicht Größe', 'Kompetenz, nicht Größe')]),
 ('l6-1', 4, [('Words become model, model trains', 'Words become model'), ('Worte werden Modell, Modell trainiert', 'Worte werden Modell')]),
 ('l6-4', 3, [('Technique returns to the game', 'Technique back in'), ('Technik kehrt ins Spiel zurück', 'Technik kehrt zurück')]),
 ('l6-6', 3, [('Let the game order the drill', 'Game orders drill'), ('Das Spiel ordnet die Übung', 'Spiel ordnet Übung')]),
 ('l6-8', 2, [('Defenders rotate on every mistake', 'Rotate on mistakes'), ('Verteidiger wechseln bei jedem Fehler', 'Wechseln bei Fehlern')]),
 ('l6-8', 3, [('From overload comfort to real positions', 'Comfort to positions'), ('Vom Überzahl-Komfort zur echten Position', 'Komfort zu Positionen')]),
 ('l6-11', 0, [('First touch in the wing zone', 'First touch, wing'), ('Erster Kontakt in der Flügelzone', 'Erster Kontakt, Flügel')]),
 ('l6-11', 2, [('Second ball, follow it in', 'Follow second ball'), ('Zweiter Ball, nachsetzen und treffen', 'Zweiten Ball nachsetzen')]),
 ('l6-11', 5, [('Through gates or pass it home', 'Gates or passes'), ('Durch Tore oder Pässe sammeln', 'Tore oder Pässe')]),
 ('l6-13', 2, [('Win it, open the field, play now', 'Win, play now'), ('Erobern, Feld oeffnen, sofort spielen', 'Erobern, sofort spielen')]),
 ('l6-15', 0, [('Read space, not the line', 'Game, not line'), ('Raum lesen, nicht die Linie', 'Spiel, nicht Linie')]),
 ('l6-17', 1, [('Near post short, far covers', 'Near-post short'), ('Naher Pfosten kurz, ferner sichert', 'Nahpfosten kurz')]),
 ('l6-19', 3, [('Forbidden zone, hole in middle', 'Tabu, middle hole'), ('Tabuzone, Loch in der Mitte', 'Tabu, Loch Mitte')]),
 ('l6-21', 2, [('Back to goal, finish anyway', 'Finish anyway'), ('Rücken zum Tor, trotzdem abschließen', 'Trotzdem abschließen')]),
 ('l6-23', 0, [('Dribble first, never static shot', 'Dribble first always'), ('Erst dribbeln, nie statisch schiessen', 'Erst dribbeln, immer')]),
 ('l6-23', 1, [('Two partners, one free lane', 'Two partners, lane'), ('Zwei Partner, eine freie Gasse', 'Zwei Partner, Gasse')]),
 ('l6-26', 0, [('Back to goal, feeder on line', 'Feeder on line'), ('Ruecken zum Tor, Zuspieler bereit', 'Zuspieler bereit')]),
 ('l6-26', 2, [('Back pair serves front pair', 'Back serves front'), ('Hinteres Paar bedient vorderes Paar', 'Hinten bedient vorne')]),
 ('l6-27', 0, [('Called number attacks at speed', 'Called number attacks'), ('Gerufene Nummer greift schnell an', 'Gerufene Nummer greift')]),
 ('l6-28', 1, [('Lay it off into the stride', 'Lay into stride'), ('Ablegen in den Lauf hinein', 'In Lauf ablegen')]),
 ('l6-30', 2, [('Patient, then dribble the gap', 'Patient, then dribble'), ('Geduldig, dann durch die Lücke', 'Geduldig, dann dribbeln')]),
 ('l6-32', 0, [('Through the thirds, keeper included', 'Through thirds, keeper'), ('Durch die Drittel, Torwart dabei', 'Durch Drittel, Torwart')]),
 ('l6-32', 1, [('Pass, follow, overload travels on', 'Pass, follow, overload'), ('Passen, folgen, Überzahl wandert mit', 'Passen, folgen, Überzahl')]),
 ('l6-39', 2, [('Check away, control, pass to cone', 'Check, control, pass'), ('Absetzen, annehmen, zum Hütchen passen', 'Absetzen, annehmen, passen')]),
 ('l6-40', 0, [('Flat pass splits the chain', 'Flat pass splits'), ('Flacher Pass teilt die Kette', 'Flacher Pass teilt')]),
 ('l6-40', 2, [('Disruptor hunts in their field', 'Disruptor hunts there'), ('Störer jagt im fremden Feld', 'Störer jagt dort')]),
 ('l6-41', 1, [('Central pivot keeps it moving', 'Central pivot moves'), ('Zentraler Drehpunkt hält es am Laufen', 'Zentraler Drehpunkt, Lauf')]),
 ('l6-41', 2, [('Twin fields, signal starts hunt', 'Signal starts hunt'), ('Zwei Felder, Signal startet die Jagd', 'Signal startet Jagd')]),
 ('l6-42', 1, [('Pass it, tap the cone, reset', 'Pass, tap, reset'), ('Passen, Hütchen tippen, neu stellen', 'Passen, tippen, stellen')]),
 ('l6-42', 2, [('Pass and switch your side', 'Pass, switch side'), ('Passen und die Seite wechseln', 'Passen, Seite wechseln')]),
 ('l6-43', 0, [('Two offence teams keep it together', 'Attack teams together'), ('Zwei Angriffsteams halten ihn gemeinsam', 'Angriffsteams halten gemeinsam')]),
 ('l6-47', 0, [('Every pass changes the target field', 'Pass changes field'), ('Jeder Pass wechselt das Zielfeld', 'Pass wechselt Zielfeld')]),
 ('l6-47', 1, [('Switch play through the middle zone', 'Switch through middle'), ('Spiel durch die Mittelzone verlagern', 'Durch Mitte verlagern')]),
 ('l6-49', 1, [('Shape holds against one chaser', 'Shape holds, chaser'), ('Form hält gegen einen Jäger', 'Form hält, Jäger')]),
 ('l6-49', 2, [('Open stance into the gap', 'Stance, then receive'), ('Offene Stellung in die Lücke', 'Stellung, dann annehmen')]),
 ('l7-2', 1, [('Attack with direction and support', 'Direction and support'), ('Angreifen mit Richtung und Hilfe', 'Richtung und Hilfe')]),
 ('l7-5', 0, [('Three voices write the week', 'Three voices, week'), ('Drei Stimmen schreiben die Woche', 'Drei Stimmen, Woche')]),
 ('l7-9', 3, [('Central, yet outside the block', 'Central, outside block'), ('Zentral, doch außerhalb des Blocks', 'Zentral, außerhalb Block')]),
 ('l7-10', 1, [('Two distances keep block compact', 'Two distances, compact'), ('Zwei Abstände halten Block kompakt', 'Zwei Abstände, kompakt')]),
 ('l7-10', 2, [('Block slides with the ball', 'Block slides together'), ('Block verschiebt mit dem Ball', 'Block verschiebt mit')]),
 ('l7-11', 0, [('Block leans toward the ball', 'Block leans ballwards'), ('Block neigt sich zum Ball', 'Block zum Ball')]),
 ('l7-12', 0, [('Deep block: secure, then switch', 'Secure, then switch'), ('Tiefer Block: sichern, dann verlagern', 'Sichern, dann verlagern')]),
 ('l7-12', 1, [('Middle block: forward at once', 'Forward at once'), ('Mittlerer Block: sofort nach vorn', 'Sofort nach vorn')]),
 ('l7-14', 1, [('They lose it, look wide', 'Look outside now'), ('Sie verlieren ihn, schau aussen', 'Schau jetzt aussen')]),
 ('l7-16', 0, [('Keep square, switch to other', 'Keep square, switch'), ('Quadrat halten, ins andere verlagern', 'Quadrat halten, verlagern')]),
 ('l7-17', 0, [('No return pass, find the third man', 'Find third man'), ('Kein Rückpass, dritten Mann finden', 'Dritten Mann finden')]),
 ('l7-17', 2, [('Use width, then attack wide together', 'Sides, then attack'), ('Breite nutzen, dann außen angreifen', 'Seiten, dann angreifen')]),
 ('l7-17', 3, [('Central channels first, goal rewards', 'Central first, goal'), ('Erst zentrale Kanäle, dann das Tor', 'Zentral zuerst, Tor')]),
 ('l7-18', 1, [('Same drill, full backs join the hunt', 'Full backs hunt'), ('Gleiche Übung, Außenverteidiger jagen mit', 'Außenverteidiger jagen mit')]),
 ('l7-18', 2, [('Win it, switch long to far winger', 'Long switch, winger'), ('Gewinnen, lang zum fernen Flügel', 'Lang verlagern, Flügel')]),
 ('l7-19', 0, [('Win it, wide, then break fast', 'Win, winger, break'), ('Gewinnen, breit, dann schnell kontern', 'Gewinnen, Flügel, kontern')]),
 ('l7-19', 2, [('Corner cleared, counter at speed', 'Corner cleared, counter'), ('Ecke geklärt, Konter mit Tempo', 'Ecke geklärt, Konter')]),
 ('l7-22', 0, [('Win middle, overload weak side', 'Win middle, overload'), ('Mitte gewinnen, schwache Seite überladen', 'Mitte gewinnen, überladen')]),
 ('l7-23', 0, [('Second ball won, attack at once', 'Second ball, attack'), ('Zweiter Ball gewonnen, sofort Angriff', 'Zweiter Ball, Angriff')]),
 ('l7-23', 1, [('Drop off, win it, break forward fast', 'Drop, win, break'), ('Fallen lassen, gewinnen, schnell kontern', 'Fallen, gewinnen, kontern')]),
 ('l7-23', 2, [('Win it, first pass goes forward', 'First pass forward'), ('Gewinnen, erster Pass nach vorn', 'Erster Pass vorwärts')]),
 ('l7-24', 1, [('Press the carrier, show him outside', 'Press, show outside'), ('Traeger pressen, nach aussen lenken', 'Pressen, aussen lenken')]),
 ('l7-24', 2, [('Two wingers stretch the press', 'Wingers stretch press'), ('Zwei Fluegel dehnen das Pressing', 'Flügel dehnen Pressing')]),
 ('l8-1', 0, [('Culture grows through daily coaching', 'Culture grows daily'), ('Kultur wächst durch tägliches Coaching', 'Kultur wächst täglich')]),
 ('l8-2', 3, [('Individuals onside, then the group', 'Individuals, then group'), ('Erst die Einzelnen, dann die Gruppe', 'Einzelne, dann Gruppe')]),
 ('l4-1', 0, [('Build the player, not the table', 'Player, not table'), ('Spieler aufbauen, nicht die Tabelle', 'Spieler, nicht Tabelle')]),
 ('l4-2', 1, [('Ball at the centre of warm-up', 'Ball centres warm-up'), ('Ball im Zentrum des Aufwärmens', 'Ball im Aufwärmen')]),
 ('l4-2', 2, [('Games, not laps, raise intensity', 'Games raise intensity'), ('Spiele statt Runden steigern Tempo', 'Spiele steigern Tempo')]),
 ('l4-5', 1, [('Four goals, each one closes', 'Four goals close'), ('Vier Tore, jedes schließt sich', 'Vier Tore schließen')]),
 ('l4-6', 2, [('Every player gets a shadow', 'Everyone gets shadow'), ('Jeder Spieler bekommt einen Schatten', 'Jeder bekommt Schatten')]),
 ('l4-6', 3, [('The forfeit ladder does the policing', 'Forfeit ladder polices'), ('Die Strafleiter übernimmt die Ordnung', 'Strafleiter schafft Ordnung')]),
 ('l4-8', 2, [('Uneven numbers set the difficulty', 'Uneven numbers, difficulty'), ('Ungleiche Zahlen stellen die Schwierigkeit', 'Ungleiche Zahlen, Schwierigkeit')]),
 ('l4-9', 1, [('Start where they can succeed', 'Start where succeeding'), ('Beginne, wo sie Erfolg haben', 'Beginne mit Erfolg')]),
 ('l4-10', 1, [('A keeper joins the picture', 'Keeper joins picture'), ('Ein Torwart kommt ins Bild', 'Torwart kommt dazu')]),
 ('l4-11', 2, [('One touch into the run', 'One touch, run'), ('Ein Kontakt in den Lauf', 'Ein Kontakt, Lauf')]),
 ('l4-11', 3, [('Meet the pass, never wait', 'Meet the pass'), ('Dem Pass entgegen, nie warten', 'Dem Pass entgegen')]),
 ('l4-12', 1, [('Read receiver, arrive with pass', 'Read receiver, arrive'), ('Empfänger lesen, mit Pass ankommen', 'Empfänger lesen, ankommen')]),
 ('l4-13', 1, [('Rolling, bouncing, then high catches', 'Rolling, bouncing, high'), ('Rollend, springend, dann hohe Bälle', 'Rollend, springend, hoch')]),
 ('l4-13', 2, [('Dive, land soft, then spring up', 'Dive, land, spring'), ('Hechten, weich landen, dann aufspringen', 'Hechten, landen, aufspringen')]),
 ('l4-13', 3, [('Keeper calls, line stays connected', 'Keeper calls, connected'), ('Torwart ruft, Linie bleibt verbunden', 'Torwart ruft, verbunden')]),
 ('l4-14', 3, [('Joy is built, not found', 'Joy is built'), ('Freude wird gebaut, nicht gefunden', 'Freude wird gebaut')]),
 ('l4-16', 0, [('Crossing on the dribble, traffic included', 'Crossing with traffic'), ('Flanken im Dribbling, mit Verkehr', 'Flanken mit Verkehr')]),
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
    frag = {"lane": "visuals-verdict6",
            "rule": "80 already-strict 2-label scenes (l5/l6/l7/l8 + first 17 l4) "
                    "whose shortest label is exactly 5 words; hand EN+DE "
                    "verdict pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] in ("l4", "l5", "l6", "l7", "l8"), lid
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
        entry = {"id": lid, "scene": i, "kind": "verdict6-craft",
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
    note = (" Verdict6 refill batch (2026-12-29): 80 strict min-5-word "
            "scenes (l5/l6/l7/l8 + first 17 l4) gained hand EN+DE verdict pairs at "
            "2-3 words from their own labels/caption; schematic/spot "
            "untouched.")
    if "Verdict6 refill batch" not in sp["note"]:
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
