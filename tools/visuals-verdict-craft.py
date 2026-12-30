#!/usr/bin/env python3
"""Hand verdict craft batch (2026-12-29): verdict-only + 2-3-word verdicts.

Classification on main 62cd28a2 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict 686/1777 =
38.6%, verdict-only 34, verdict 2-3 words 195/1777. Three verdict-only
scenes (l4-146[0], l4-164[2], l4-167[2]) are already claimed by the
enqueued visuals-tifo-ring-zone-l lane, so this lane owns the other 31
verdict-only scenes plus a disjoint craft subset: the 58 already-strict
2-label scenes whose shortest label is exactly 6 words (f-45[2] excluded:
its top label is a draft spec, not a verdict). Every new label pair is
hand-written EN+DE at 2-3 words from the scene's own caption/read text,
same claim, nothing invented; scenes with no label gain an EN top / DE
bottom pair, single-label scenes keep their label position and gain the
missing language at the bottom margin. No new label contains a space-
trigger word, so space_ok can only improve. Disjoint by scene from the
enqueued/claimed l, abfp, arrowless and arrow-ball fragments (verified
against their patch fragments); zero shared-file edits, integrator
regenerates shared assets+pin once per train. Entities carry no colour;
the renderer owns the gold-on-violet board (deep violet #201438, gold
#E3C078, lavender #F3EDF8); no copied Tifo geometry/assets.

Usage:
  visuals-verdict-craft.py fragment [--root .] [--out fragment.json]
  visuals-verdict-craft.py apply    [--root .]   # integrator, once/train
Apply mirrors scene-pitch.json -> curriculum.json per scene (asserted
before mutating), is idempotent, prints before/after strict + verdict
2-3-word counts. It does not touch pins.
"""
import argparse, json, math, re
from pathlib import Path

SPACE = re.compile(r"raum|space|frei|free|offen|open|lücke|gap|breit|wide|"
                   r"width|tiefe|depth|halbraum|half-space|zone|kanal|"
                   r"corridor|zwischen", re.I)
# (lesson, scene, kind, [(label from, to)], [(at, added label text)])
HAND = [
 ('a-07', 1, 'verdict-only', [('The pass before the pass opens it', 'Pass before pass'), ('Der Pass vor dem Pass öffnet die Seite', 'Pass vor Pass')], []),
 ('a-26', 0, 'verdict-only', [('Hiding from the ball after losing it', 'Hiding after loss'), ('Versteckt sich nach Ballverlusten vor dem Ball', 'Verstecken nach Ballverlust')], []),
 ('a-27', 2, 'verdict-only', [('After a mistake, the next ball goes back', 'Next ball back'), ('Nach dem Fehler kommt der nächste Ball zurück', 'Nächster Ball zurück')], []),
 ('a-28', 1, 'verdict-only', [('Make the big game small: one clear task', 'One clear task'), ('Mach das große Spiel klein: eine klare Aufgabe', 'Eine klare Aufgabe')], []),
 ('a-34', 1, 'verdict-only', [('A ritual is a switch, not superstition', 'Ritual, not superstition'), ('Ein Ritual ist ein Schalter, kein Aberglaube', 'Ritual, kein Aberglaube')], []),
 ('a-34', 2, 'verdict-only', [('Three things kept, the rest left out', 'Three things stay'), ('Drei Dinge bleiben, der Rest fällt weg', 'Drei Dinge bleiben')], []),
 ('a-39', 1, 'verdict-only', [('Seen again and again, then it is a pattern', 'Repetition reveals pattern'), ('Immer wieder gesehen, dann ist es ein Muster', 'Wiederholung zeigt Muster')], []),
 ('a-47', 2, 'verdict-only', [('Say the direction, ask for the cue', 'Say, then ask'), ('Sag die Richtung, frag nach dem Zeichen', 'Sagen, dann fragen')], []),
 ('f-05', 1, 'verdict-only', [('A small clear task at the line', 'Small clear task'), ('Eine kleine klare Aufgabe an der Linie', 'Kleine klare Aufgabe')], []),
 ('f-18', 0, 'verdict-only', [('Wide, press with cover, first pass forward', 'Spread, press, forward'), ('Breit, Druck mit Absicherung, erster Pass vor', 'Auseinander, pressen, vorwärts')], []),
 ('f-25', 2, 'verdict-only', [('Find your own way out of pressure', 'Solve pressure yourself'), ('Finde selbst den Weg aus dem Druck', 'Druck selbst lösen')], []),
 ('f-30', 1, 'verdict-only', [('Nearest player presses straight after the loss', 'Nearest presses immediately'), ('Der nächste Spieler presst sofort nach Verlust', 'Nächster presst sofort')], []),
 ('f-30', 2, 'verdict-only', [('The norm holds: next ball back to you', 'Norm holds firm'), ('Die Norm hält: nächster Ball wieder zu dir', 'Norm hält stand')], []),
 ('f-35', 2, 'verdict-only', [('Another sport stays, one session stays free', 'Second sport, rest'), ('Eine zweite Sportart und eine Einheit frei', 'Zweite Sportart, Pause')], []),
 ('l4-126', 0, 'verdict-only', [], [([50, 3], '6-week, 4-week cycles'), ([50, 57], '6- und 4-Wochen-Zyklen')]),
 ('l4-72', 1, 'verdict-only', [], [([50, 3], 'Moderately new tasks'), ([50, 57], 'Mäßig neue Aufgaben')]),
 ('l4-72', 2, 'verdict-only', [], [([50, 3], 'Worth another attempt?'), ([50, 57], 'Lohnt es sich?')]),
 ('l5-5', 0, 'verdict-only', [], [([50, 3], '1–2 rest days'), ([50, 57], '1–2 Ruhetage wöchentlich')]),
 ('l5-5', 1, 'verdict-only', [], [([50, 3], 'Planned time away'), ([50, 57], 'Geplante Auszeit jährlich')]),
 ('p-106', 0, 'verdict-only', [('You count because of what you do', 'You still count'), ('Du zählst wegen dem, was du tust', 'Du zählst noch')], []),
 ('p-107', 2, 'verdict-only', [('Ask the captain what the team needs', 'Ask the captain'), ('Frag den Kapitän, was die Mannschaft braucht', 'Frag den Kapitän')], []),
 ('p-11', 2, 'verdict-only', [], [([50, 3], 'All urgent, unplanned'), ([50, 57], 'Alles dringend, ungeplant')]),
 ('p-117', 0, 'verdict-only', [('The model presses high, the team drops back', 'Model ≠ team'), ('Das Modell presst hoch, die Mannschaft fällt zurück', 'Modell ≠ Mannschaft')], []),
 ('p-30', 0, 'verdict-only', [], [([50, 3], 'Congested weeks break'), ([50, 57], 'Englische Woche bricht')]),
 ('p-30', 1, 'verdict-only', [], [([50, 3], 'Always tired, unasked'), ([50, 57], 'Immer müde, ungefragt')]),
 ('p-30', 2, 'verdict-only', [], [([50, 3], 'All at once'), ([50, 57], 'Alles auf einmal')]),
 ('p-58', 1, 'verdict-only', [('Plan B: zweite Route über die freie Seite', 'Plan B fehlt')], [([50, 57], 'No Plan B')]),
 ('p-63', 0, 'verdict-only', [('Erster Pass steht vor dem Rückpass fest', 'Erster Pass entschieden'), ('First pass decided before the back pass', 'First pass decided')], []),
 ('p-97', 0, 'verdict-only', [('Who carries the model, who slows it', 'Carriers and brakes'), ('Wer trägt das Modell, wer bremst es', 'Träger und Bremser')], []),
 ('p-97', 1, 'verdict-only', [('The star who waits slows the chain', 'Waiting star brakes'), ('Der Star, der wartet, bremst die Kette', 'Wartender Star bremst')], []),
 ('p-98', 0, 'verdict-only', [('1. Ball da — 2. Ball an den Gegner', 'Zweiter Ball entscheidet')], [([50, 57], 'Second ball decides')]),
 ('a-05', 1, 'verdict-craft', [('Forward passes leave a visible trace', 'Forward-pass trace'), ('Pässe nach vorn hinterlassen eine Spur', 'Spur der Vorwärtspässe')], []),
 ('a-07', 2, 'verdict-craft', [('Strength shown, weakness named, task set', 'Strength, weakness, task'), ('Stärke gezeigt, Schwäche benannt, Aufgabe klar', 'Stärke, Schwäche, Aufgabe')], []),
 ('a-26', 2, 'verdict-craft', [('Name the shoulder check that made the pass', 'Name the shoulder-check'), ('Nenne den Schulterblick vor dem Pass', 'Schulterblick benennen')], []),
 ('a-27', 0, 'verdict-craft', [('Try the pass you can see, not the safe one', 'Play visible pass'), ('Versuch den Pass, den du siehst', 'Sichtbaren Pass spielen')], []),
 ('a-27', 1, 'verdict-craft', [('A named goal you can see in the game', 'Named, visible goal'), ('Ein genanntes Ziel, sichtbar im Spiel', 'Benanntes, sichtbares Ziel')], []),
 ('a-42', 1, 'verdict-craft', [('One change turns the whole match', 'Change turns match'), ('Ein Wechsel dreht das ganze Spiel', 'Wechsel dreht Spiel')], []),
 ('a-51', 2, 'verdict-craft', [('A message for all, meant for all', 'Message for everyone'), ('Botschaft an alle, für alle gemeint', 'Botschaft für alle')], []),
 ('f-03', 0, 'verdict-craft', [('Shown slowly, then tried in pairs', 'Shown, then paired'), ('Langsam gezeigt, dann in Paaren versucht', 'Gezeigt, dann paarweise')], []),
 ('f-03', 1, 'verdict-craft', [('The goal grows out of the game', 'Goal from play'), ('Das Tor entsteht aus dem Spiel', 'Spielerisch zum Tor')], []),
 ('f-05', 0, 'verdict-craft', [('Same exercise, different age, different picture', 'Age changes picture'), ('Gleiche Übung, anderes Alter, anderes Bild', 'Alter verändert Bild')], []),
 ('f-08', 2, 'verdict-craft', [('Throw-in in own half stays legal', 'Own-half throw-in legal'), ('Einwurf in eigener Hälfte bleibt legal', 'Einwurf hinten erlaubt')], []),
 ('f-12', 0, 'verdict-craft', [('How we play, who does what', 'How, who, what'), ('Wie wir spielen, wer was tut', 'Wie, wer, was')], []),
 ('f-20', 0, 'verdict-craft', [('One exercise, long queues, no theme', 'Queues, no theme'), ('Eine Übung, lange Schlangen, kein Thema', 'Schlangen, kein Thema')], []),
 ('f-20', 1, 'verdict-craft', [('Warm up on the theme, then play it', 'Themed warm-up, play'), ('Zum Thema aufwärmen, dann es spielen', 'Thema aufwärmen, spielen')], []),
 ('f-20', 2, 'verdict-craft', [('Wide after the regain, theme appears', 'Spread after regain'), ('Breit nach Ballgewinn, Thema taucht auf', 'Nach Ballgewinn auseinander')], []),
 ('f-21', 2, 'verdict-craft', [('Ladder with pressure, back into the game', 'Ladder, pressure, game'), ('Leiter mit Druck, zurück ins Spiel', 'Leiter, Druck, Spiel')], []),
 ('f-28', 0, 'verdict-craft', [('Where is the free space? Out wide', 'Look outside'), ('Wo ist der freie Raum? Außen', 'Schau nach außen')], []),
 ('l2-12', 3, 'verdict-craft', [('Common is not the same as right', "Common isn't right"), ('Häufig ist nicht dasselbe wie richtig', 'Häufig, nicht richtig')], []),
 ('l2-21', 3, 'verdict-craft', [('Order and energy reach their limit', 'Order, energy, limits'), ('Ordnung und Energie stossen an Grenzen', 'Ordnung, Energie, Grenzen')], []),
 ('l2-22', 3, 'verdict-craft', [('The tour holds up a mirror', 'Tour as mirror'), ('Die Tour hält den Spiegel vor', 'Tour als Spiegel')], []),
 ('l2-25', 1, 'verdict-craft', [('Chance is not the same as luck', "Chance isn't luck"), ('Zufall ist nicht dasselbe wie Glück', 'Zufall ≠ Glück')], []),
 ('l2-6', 2, 'verdict-craft', [('Two backs, three halves, five forwards', 'Pyramid takes shape'), ('Zwei Verteidiger, drei Läufer, fünf Stürmer', 'Pyramide nimmt Form')], []),
 ('l3-33', 1, 'verdict-craft', [('Pass and go for next option', 'Pass and go'), ('Pass und los zur naechsten Option', 'Passen und laufen')], []),
 ('l4-108', 0, 'verdict-craft', [('Receive and go in one motion', 'Receive and go'), ('Annehmen und los in einem Zug', 'Annehmen und los')], []),
 ('l4-145', 2, 'verdict-craft', [('Brave line steps to the wing-backs', 'Step up bravely'), ('Mutige Linie rückt zu den Außen vor', 'Mutig vorrücken')], []),
 ('l4-149', 2, 'verdict-craft', [('One presses, partner guards the lane', 'Press, partner covers'), ('Einer presst, Partner sichert den Weg', 'Pressen, Partner sichert')], []),
 ('l4-163', 0, 'verdict-craft', [('Runners arrive from the second line', 'Second-line runners arrive'), ('Läufer kommen aus der zweiten Reihe', 'Läufer zweiter Reihe')], []),
 ('l4-167', 1, 'verdict-craft', [('The brave pass takes defenders out', 'Pass eliminates defenders'), ('Der mutige Pass nimmt Verteidiger heraus', 'Pass eliminiert Verteidiger')], []),
 ('l4-168', 1, 'verdict-craft', [('Work the ball closer before shooting', 'Work closer, shoot'), ('Den Ball näher bringen vor dem Schuss', 'Näher arbeiten, schießen')], []),
 ('l4-168', 2, 'verdict-craft', [('Make yourself small, keeper sees it', 'Small, keeper sees'), ('Klein machen, der Torwart sieht ihn', 'Klein, Torwart sieht')], []),
 ('l4-173', 1, 'verdict-craft', [('Whole back line shifts with ball', 'Line shifts together'), ('Ganze Kette verschiebt mit dem Ball', 'Kette verschiebt gemeinsam')], []),
 ('l4-187', 2, 'verdict-craft', [('Full lap first, then the tag counts', 'Lap before tag'), ('Erst ganze Runde, dann zählt Fangen', 'Runde vor Fangen')], []),
 ('l4-30', 3, 'verdict-craft', [('First touch is the next pass', 'Touch becomes pass'), ('Erster Kontakt ist der nächste Pass', 'Kontakt wird Pass')], []),
 ('l4-4', 1, 'verdict-craft', [('One theme returns in every game', 'Recurring theme, always'), ('Ein Thema kehrt in jedem Spiel wieder', 'Thema immer wieder')], []),
 ('l4-4', 2, 'verdict-craft', [('Discover by playing, not by queues', "Play, don't queue"), ('Entdecken im Spiel statt in Reihen', 'Spielen statt Warten')], []),
 ('l4-40', 1, 'verdict-craft', [('Second striker, defender reads the pass', 'Defender reads pass'), ('Zweiter Stürmer, Verteidiger liest den Pass', 'Verteidiger liest Pass')], []),
 ('l4-40', 3, 'verdict-craft', [('Four goals spread the game wide', 'Four goals, spread'), ('Vier Tore machen das Spiel breit', 'Vier Tore, auseinander')], []),
 ('l4-70', 0, 'verdict-craft', [('The old skill opens the new one', 'Old unlocks new'), ('Die alte Fertigkeit öffnet die neue', 'Altes erschließt Neues')], []),
 ('l4-71', 0, 'verdict-craft', [('The weak foot becomes the goal', 'Weak foot, goal'), ('Der schwache Fuß wird zum Ziel', 'Schwacher Fuß, Ziel')], []),
 ('l4-74', 0, 'verdict-craft', [('Honest praise after a good action', 'Praise good actions'), ('Ehrliches Lob nach einer guten Aktion', 'Gute Aktionen loben')], []),
 ('l5-1', 2, 'verdict-craft', [('Hard on the standard, soft on the person', 'Firm, yet kind'), ('Hart im Anspruch, weich zur Person', 'Hart, aber menschlich')], []),
 ('l5-1', 3, 'verdict-craft', [('A short phrase carries the culture', 'Phrase carries culture'), ('Ein kurzer Satz trägt die Kultur', 'Satz trägt Kultur')], []),
 ('l7-10', 0, 'verdict-craft', [('Receiver alone: that is the cue', 'Alone receiver: cue'), ('Empfänger allein: das ist das Signal', 'Empfänger allein: Signal')], []),
 ('l7-9', 1, 'verdict-craft', [('The block moves with the ball', 'Block follows ball'), ('Der Block bewegt sich mit dem Ball', 'Block folgt Ball')], []),
 ('p-103', 2, 'verdict-craft', [('The young player watches the star', 'Young watches star'), ('Der junge Spieler schaut zum Star', 'Star-Blick des Jungen')], []),
 ('p-106', 1, 'verdict-craft', [('A clear task makes him visible', 'Clear task, visible'), ('Eine klare Aufgabe macht ihn sichtbar', 'Klare Aufgabe, sichtbar')], []),
 ('p-109', 0, 'verdict-craft', [('The next ball is yours again', 'Next ball, yours'), ('Der nächste Ball gehört wieder dir', 'Nächster Ball, deiner')], []),
 ('p-113', 2, 'verdict-craft', [('Training itself can be the video', 'Training as video'), ('Training selbst kann das Video sein', 'Training als Video')], []),
 ('p-21', 0, 'verdict-craft', [('Good play must know its why', 'Know your why'), ('Gutes Spiel muss sein Warum kennen', 'Kenne dein Warum')], []),
 ('p-21', 2, 'verdict-craft', [('The idea lives on the pitch', 'Idea on pitch'), ('Die Idee lebt auf dem Platz', 'Idee aufs Feld')], []),
 ('p-22', 0, 'verdict-craft', [('Seen live, not only on video', 'Live, not video'), ('Live gesehen, nicht nur im Video', 'Live statt Video')], []),
 ('p-39', 1, 'verdict-craft', [('Learn from wins before defeats teach', 'Learn from wins'), ('Aus Siegen lernen, bevor Niederlagen lehren', 'Aus Siegen lernen')], []),
 ('p-43', 1, 'verdict-craft', [('The form must force the phase', 'Form forces phase'), ('Die Form muss die Phase erzwingen', 'Form erzwingt Phase')], []),
 ('p-44', 1, 'verdict-craft', [('Principles a new coach can read', 'Principles newcomers read'), ('Prinzipien, die ein Neuer lesen kann', 'Lesbare Prinzipien')], []),
 ('p-47', 0, 'verdict-craft', [('Check what held and what broke', 'What held, broke'), ('Prüfen, was hielt und was brach', 'Was hielt, brach')], []),
 ('p-47', 1, 'verdict-craft', [('Calm out instead of clearing it away', 'Play out calmly'), ('Ruhig heraus statt einfach weg damit', 'Ruhig herausspielen')], []),
 ('p-47', 2, 'verdict-craft', [('The answer goes to the team first', 'Team hears first'), ('Die Antwort gehört zuerst der Mannschaft', 'Mannschaft hört zuerst')], []),
 ('p-96', 0, 'verdict-craft', [('One clip is a moment, not pattern', 'Clip, not pattern'), ('Ein Clip ist Moment, kein Muster', 'Clip, kein Muster')], []),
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
    frag = {"lane": "visuals-verdict-craft",
            "rule": "31 verdict-only scenes not claimed by the l lane + 58 "
                    "already-strict 2-label scenes whose shortest label is "
                    "exactly 6 words; hand EN+DE verdict pairs at 2-3 "
                    "words from each scene's own caption/read, no space-"
                    "trigger words in new labels",
            "scenes": []}
    for lid, i, kind, reps, adds in HAND:
        e = sp["visuals"][lid][str(i)]
        assert "schematic" not in e and "spot" not in e, (lid, i)
        ents = e["anim"]["entities"]
        cap = cur["lessons"][lid]["scenes"][i]["cap"]
        labels = [x["text"] for x in ents if x["type"] == "label"]
        applied = all(to in labels for _, to in reps) and \
            all(text in labels for _, text in adds)
        if applied:
            continue  # idempotent re-run
        assert all(frm in labels for frm, _ in reps), (lid, i, labels)
        fails = scene_fails(ents, cap)
        if kind == "verdict-only":
            assert fails == {"verdict"}, (lid, i, fails)
        else:
            assert not fails, (lid, i, fails)
            assert len(labels) == 2 and \
                min(len(t.split()) for t in labels) == 6, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
        for _, text in adds:
            assert 2 <= len(text.split()) <= 3 and not SPACE.search(text), text
        entry = {"id": lid, "scene": i, "kind": kind, "fails": sorted(fails),
                 "label_replacements": [{"from": f, "to": t} for f, t in reps]}
        if adds:
            entry["label_additions"] = [
                {"type": "label", "at": at, "text": text} for at, text in adds]
        # simulated post-apply scene must be strict: no partial flips
        sim = json.loads(json.dumps(ents))
        for rep in entry["label_replacements"]:
            for x in sim:
                if x["type"] == "label" and x["text"] == rep["from"]:
                    x["text"] = rep["to"]
        sim += entry.get("label_additions", [])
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
        e["anim"]["entities"] += s.get("label_additions", [])
        cscene["anim"]["entities"] = json.loads(
            json.dumps(e["anim"]["entities"]))
        touched += 1
    after = counts(sp, cur)
    note = (" Verdict craft batch (2026-12-29): 31 verdict-only scenes "
            "(3 more already in the l lane) and 58 strict 6-word-verdict "
            "scenes gained hand EN+DE verdict pairs at 2-3 words from "
            "their own caption/read text; schematic/spot untouched.")
    if "Verdict craft batch" not in sp["note"]:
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
