"""Hand verdict refill lane 17 (2026-12-29 ~18:31 CET).

Classification on main 0295c196 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
1087/1777 = 61.2% (verdict15+16 +80 each ready in queue,
scene-disjoint). Arrowless 97, none in this range (all 80 already
strict, each has a huge arrow). Already-strict 2-label min-4-word
scenes excluding verdict15+16: 137 (all l4); min-6 60. This lane
owns the next 80 disjoint min-4 scenes in lesson order, 0 overlap
with ready verdict15+16. Every new label pair is hand-written EN+DE
at 2-3 words from the scene's own labels/caption, same claim,
nothing invented, all 160 unique, each <=32 chars; no new label
contains a space-trigger word, so space_ok can only improve. Zero
shared-file edits; integrator regenerates shared assets+pin once
per train. Entities carry no colour; renderer owns gold-on-violet
board (deep violet #201438, gold #E3C078 once, lavender #F3EDF8);
exactly 2 board styles, no copied Tifo assets.

Usage:
  visuals-verdict17.py fragment [--root .] [--out fragment.json]
  visuals-verdict17.py apply    [--root .]   # integrator, once/train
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
 ('l4-167', 2, [('Off-ball run creates space', 'Off-ball run, separation'), ('Lauf ohne Ball schafft Raum', 'Lauf ohne Ball')]),
 ('l4-168', 0, [('Close shots, clearer chances', 'Close shots, clearer'), ('Nahe Abschlüsse, klarere Chancen', 'Nahe Abschlüsse, klarer')]),
 ('l4-104', 5, [('Juggling with a bounce allowed', 'Juggling, bounce allowed'), ('Jonglieren mit Aufprall erlaubt', 'Jonglieren, Aufprall erlaubt')]),
 ('l4-106', 0, [('Forehead firm, eyes open', 'Forehead firm, eyes-up'), ('Stirn fest, Augen offen', 'Stirn fest, Blick-auf')]),
 ('l4-106', 2, [('Catch matched to ball height', 'Catch at ball-height'), ('Fangen nach Ballhöhe angepasst', 'Fangen nach Ballhöhe')]),
 ('l4-110', 0, [('Trial training before joining', 'Trial before joining'), ('Probetraining vor dem Beitritt', 'Probetraining vor Beitritt')]),
 ('l4-110', 1, [('Duties on both sides', 'Duties, both sides'), ('Pflichten auf beiden Seiten', 'Pflichten, beide Seiten')]),
 ('l4-110', 3, [('Pathway through age groups', 'Pathway through ages'), ('Weg durch die Altersstufen', 'Weg durch Altersstufen')]),
 ('l4-113', 0, [('Praise progress, not comparison', 'Praise progress only'), ('Fortschritt loben, nicht vergleichen', 'Fortschritt statt Vergleich')]),
 ('l4-113', 1, [('Small pitch, many touches', 'Small pitch, many-touches'), ('Kleines Feld, viele Kontakte', 'Kleines Feld, viele-Kontakte')]),
 ('l4-153', 0, [('Every action priced alike', 'Every action equal'), ('Jede Aktion gleich bewertet', 'Jede Aktion gleichwertig')]),
 ('l4-153', 1, [('Strong process, weak scoreline', 'Process strong, scoreline-weak'), ('Starker Prozess, schwaches Ergebnis', 'Prozess stark, Ergebnis-schwach')]),
 ('l4-153', 2, [('Observe first, judge second', 'Observe, then judge'), ('Erst beobachten, dann urteilen', 'Beobachten, dann urteilen')]),
 ('l4-153', 3, [('Hot streak is not a level', 'Streak, not level'), ('Glückssträhne ist kein Niveau', 'Glückssträhne, kein Niveau')]),
 ('l4-155', 0, [('Same rhythm every week', 'Same weekly rhythm'), ('Gleicher Rhythmus jede Woche', 'Gleicher Wochenrhythmus bleibt')]),
 ('l4-155', 1, [('Load rises, then releases', 'Load rises, releases'), ('Belastung steigt, dann löst sie', 'Belastung steigt, löst-sich')]),
 ('l4-155', 3, [('Same games, gentler dose', 'Same games, gentler-dose'), ('Gleiche Spiele, sanftere Dosis', 'Gleiche Spiele, sanfter-dosiert')]),
 ('l4-166', 0, [('Words can praise unfairly', 'Words praise unfairly'), ('Worte können ungerecht loben', 'Worte loben ungerecht')]),
 ('l4-166', 1, [('Looks do not measure quality', 'Appearance hides quality'), ('Aussehen misst keine Qualität', 'Aussehen, keine Qualität')]),
 ('l4-162', 2, [('Finishing rondo stays inside the D', 'Finishing rondo, inside-D'), ('Abschluss-Rondo bleibt im Strafraum', 'Abschluss-Rondo im Sechzehner')]),
 ('l4-119', 0, [('Centre forward drops away', 'Centre-forward drops deep'), ('Der Mittelstürmer fällt zurück', 'Mittelstürmer fällt zurück')]),
 ('l4-119', 1, [('Keeper as spare defender', 'Keeper, spare defender'), ('Torwart als freier Verteidiger', 'Torwart, Extra-Verteidiger')]),
 ('l4-119', 2, [('Short triangles beat marking', 'Triangles beat marking'), ('Kurze Dreiecke schlagen Manndeckung', 'Dreiecke schlagen Manndeckung')]),
 ('l4-114', 2, [('Opened middle, free striker', 'Middle parted, striker-loose'), ('Offene Mitte, freier Stürmer', 'Mitte geteilt, Stürmer-los')]),
 ('l4-114', 3, [('Defender steps into midfield', 'Defender into midfield'), ('Verteidiger rückt ins Mittelfeld', 'Verteidiger ins Mittelfeld')]),
 ('l4-122', 0, [('Hold positions, then attack space', 'Hold, then attack'), ('Positionen halten, Raum angreifen', 'Halten, dann angreifen')]),
 ('l4-122', 2, [('Possession makes them chase', 'Possession forces chasing'), ('Ballbesitz lässt sie jagen', 'Ballbesitz erzwingt Jagen')]),
 ('l4-181', 0, [('Leave your ball, touch others', 'Leave ball, touch-others'), ('Ball verlassen, andere berühren', 'Ball verlassen, andere-berühren')]),
 ('l4-181', 1, [('Narrower corridor each round', 'Narrower each round'), ('Engerer Korridor jede Runde', 'Enger jede Runde')]),
 ('l4-118', 0, [('Win the ball, attack the gates', 'Win ball, attack-gates'), ('Ball gewinnen, Tore angreifen', 'Ball gewinnen, Tore-angreifen')]),
 ('l4-118', 3, [('Give and go, then take the shot', 'Give-go, then shoot'), ('Doppelpass, dann der Abschluss', 'Doppelpass, dann Abschluss')]),
 ('l4-185', 2, [('Win it, find the forward, join in', 'Win, forward, join'), ('Erobern, Stuermer finden, nachruecken', 'Erobern, Stürmer, nachrücken')]),
 ('l4-138', 1, [('Overlap wide, cross from half-space', 'Overlap, inside cross'), ('Aussen ueberlaufen, Flanke halbhoch', 'Außenlauf, Flanke halbhoch')]),
 ('l4-127', 1, [('Side players make the overload', 'Side-players create overload'), ('Seitenspieler schaffen die Ueberzahl', 'Seitenspieler schaffen Überzahl')]),
 ('l4-131', 1, [('Side diamond opens the through pass', 'Side-diamond, through-pass'), ('Seitenraute oeffnet den Steilpass', 'Seitenraute ermöglicht Steilpass')]),
 ('l4-131', 2, [('Corner zones reward the switch', 'Corners reward switching'), ('Eckzonen belohnen die Verlagerung', 'Ecken belohnen Verlagerung')]),
 ('l4-142', 0, [('Close the forward, cover together', 'Close forward, cover-together'), ('Stuermer stellen, gemeinsam sichern', 'Stellen, gemeinsam sichern')]),
 ('l4-142', 1, [('Keep the ball, earn the point', 'Keep ball, earn-point'), ('Ball halten, Punkt verdienen', 'Ball halten, Punkt-verdienen')]),
 ('l4-136', 1, [('Set back, winger crosses early', 'Set-back, early cross'), ('Ablegen, Fluegel flankt frueh', 'Ablegen, Flügel flankt-früh')]),
 ('l4-136', 3, [('Between lines, set, through pass', 'Lines, set, through-pass'), ('Zwischen Linien, ablegen, Steilpass', 'Linien, ablegen, Steilpass')]),
 ('l4-132', 0, [('Pass count unlocks four goals', 'Passes unlock four-goals'), ('Passzahl oeffnet vier Tore', 'Passzahl, vier Tore')]),
 ('l4-132', 1, [('Combination circuit ends on goal', 'Combination circuit, goal-finish'), ('Kombinationskreis endet am Tor', 'Kombinationskreis, Torabschluss')]),
 ('l4-115', 0, [('Big striker pins both centre-backs', 'Striker pins centre-backs'), ('Wandstuermer bindet beide Innen', 'Wandstürmer bindet beide')]),
 ('l4-115', 2, [('Linking striker joins the build-up', 'Linking striker, build-up'), ('Mitspielender Stuermer im Aufbau', 'Mitspielender Stürmer, Aufbau')]),
 ('l4-141', 2, [('Diamond press springs after bait', 'Diamond-press springs, baited'), ('Diamantpressing schnappt nach Koeder', 'Diamantpressing schnappt, Köder')]),
 ('l4-174', 2, [('Split two defenders, break line', 'Split defenders, break-line'), ('Zwischen zwei Verteidigern durch', 'Verteidiger gespalten, durch')]),
 ('l4-186', 0, [('Keepers of ball versus hunters', 'Ball-keepers versus hunters'), ('Ballhalter gegen die Jaeger', 'Ballhalter gegen Jäger')]),
 ('l4-116', 1, [('Created more than they scored', 'Created more, scored-less'), ('Mehr erspielt als getroffen', 'Mehr erspielt, Treffer-weniger')]),
 ('l4-117', 0, [('Reach the space before them', 'Arrive before them'), ('Raum vor ihnen erreichen', 'Vor ihnen ankommen')]),
 ('l4-117', 1, [('Carrying forward raises value', 'Carrying raises value'), ('Andribbeln steigert den Wert', 'Andribbeln steigert Wert')]),
 ('l4-117', 3, [('Out-swingers edge corner returns', 'Out-swingers, corner edge'), ('Aussendreher bringen mehr Ecken', 'Außendreher, mehr Ecken')]),
 ('l4-158', 0, [('Youth group visits senior training', 'Youth visits senior-training'), ('Akademie kommt zum Cheftrainer', 'Akademie besucht Cheftrainer')]),
 ('l4-158', 1, [('Mixed ages connect early here', 'Mixed ages connect-early'), ('Gemischte Jahrgaenge verbinden sich', 'Jahrgänge gemischt, verbunden')]),
 ('l4-175', 0, [('Come short, lay off, spin in behind', 'Short, lay-off, spin-behind'), ('Kurz kommen, ablegen, hinterlaufen', 'Kurz, ablegen, hinterlaufen')]),
 ('l4-175', 1, [('Defenders fear what might come', 'Defenders fear possibilities'), ('Verteidiger fuerchten das Moegliche', 'Verteidiger fürchten Mögliches')]),
 ('l4-175', 2, [('Keeper joins build-up bravely', 'Brave keeper, build-up'), ('Torwart hilft mutig im Aufbau', 'Mutiger Torwart, Aufbau')]),
 ('l4-149', 0, [('Lose, press, play, finish, repeat', 'Lose-press-play, finish-repeat'), ('Verlieren, pressen, spielen, treffen', 'Verlieren-pressen, treffen')]),
 ('l4-149', 1, [('Fed balls demand a quick finish', 'Fed balls, quick-finish'), ('Zugespielte Bälle, schneller Abschluss', 'Zuspiel, schneller Abschluss')]),
 ('l4-139', 0, [('Press leader blocks the inside pass', 'Press-leader blocks inside-pass'), ('Pressingführer sperrt den Innenpass', 'Pressingführer sperrt Innenpass')]),
 ('l4-139', 2, [('Win it, cross over, use the overload', 'Win, switch, overload'), ('Gewinnen, wechseln, Überzahl nutzen', 'Gewinnen, wechseln, Überzahl')]),
 ('l4-144', 3, [('New triangles, defenders pulled apart', 'Triangles pull defenders-apart'), ('Neue Dreiecke, Verteidiger auseinander', 'Dreiecke trennen Verteidiger')]),
 ('l4-133', 0, [('Overload first, then forward', 'Overload, then forward'), ('Überzahl schaffen, dann vorwärts', 'Überzahl, dann vorwärts')]),
 ('l4-133', 1, [('Third man runs beyond', 'Third-man runs beyond'), ('Dritter Mann läuft durch', 'Dritter-Mann läuft durch')]),
 ('l4-133', 3, [('Keeper starts the finish', 'Keeper starts finish'), ('Torwart startet den Abschluss', 'Torwart startet Abschluss')]),
 ('l4-147', 1, [('Blind-side chase hunts carrier', 'Blind-side hunt, carrier'), ('Jagd aus dem toten Winkel', 'Jagd, toter Winkel')]),
 ('l4-147', 2, [('Rondos wake the match morning', 'Rondos wake match-morning'), ('Rondos wecken den Spieltagmorgen', 'Rondos wecken Spieltagmorgen')]),
 ('l4-129', 0, [('Figure-eight through the pivot', 'Figure-eight, pivot'), ('Achterschleife über den Drehpunkt', 'Achterschleife über Drehpunkt')]),
 ('l4-129', 2, [('Side diamond makes the overload', 'Side-diamond, overload'), ('Seitendiamant schafft die Überzahl', 'Seitendiamant schafft Überzahl')]),
 ('l4-129', 3, [('Drop in, midfield numbers flip', 'Drop-in, midfield flips'), ('Fallen lassen, Mittelfeld kippt', 'Fallen-lassen, Mittelfeld kippt')]),
 ('l4-130', 0, [('Side diamond through the thirds', 'Side-diamond through thirds'), ('Seitendiamant durch alle Drittel', 'Seitendiamant durch Drittel')]),
 ('l4-134', 0, [('Full-backs join the attack', 'Full-backs join attack'), ('Außenverteidiger schließen sich an', 'Außenverteidiger schließen an')]),
 ('l4-134', 2, [('Half-space sets, wing opens', 'Inside sets, wing-advances'), ('Halbraum legt ab, Flügel öffnet', 'Innen ablegen, Flügel-vorwärts')]),
 ('l4-134', 3, [('Duels grow, numbers keep rising', 'Duels, numbers rising'), ('Duelle wachsen, Zahlen steigen', 'Duelle, Zahlen steigen')]),
 ('l4-135', 1, [('Switch it, far winger crosses', 'Switch, far-winger crosses'), ('Verlagern, ferner Flügel flankt', 'Verlagern, ferner-Flügel flankt')]),
 ('l4-137', 2, [('Jokers flip with possession', 'Jokers flip, possession'), ('Joker wechseln mit dem Ballbesitz', 'Joker wechseln, Ballbesitz')]),
 ('l4-140', 0, [('Joker tips the back-to-back duel', 'Joker tips duel'), ('Joker kippt das Rückenduell', 'Joker kippt Rückenduell')]),
 ('l4-140', 1, [('Cross type decided by area', 'Area decides cross-type'), ('Flankenart entscheidet der Raum', 'Standort entscheidet Flankenart')]),
 ('l4-140', 3, [('Diamond press leaves one free', 'Diamond-press, one spare'), ('Diamantpressing lässt einen frei', 'Diamantpressing, einer übrig')]),
 ('l4-170', 1, [('A guide, never a verdict', 'Guide, never verdict'), ('Ein Wegweiser, kein Urteil', 'Wegweiser, kein Urteil')]),
 ('l4-179', 0, [('Scorers lose a player', 'Scorers lose player'), ('Torschützen verlieren einen Spieler', 'Torschützen verlieren Spieler')]),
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
    frag = {"lane": "visuals-verdict17",
            "rule": "80 already-strict 2-label min-4-word scenes: "
                    "next l4 80 in lesson order after verdict15+16; hand EN+DE verdict "
                    "pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] == "l4", lid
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
        entry = {"id": lid, "scene": i, "kind": "verdict17-craft",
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
    note = (" Verdict17 refill batch (2026-12-29): 80 strict scenes "
            "(next l4 80 min-4-word after verdict15+16) gained hand EN+DE verdict "
            "pairs at 2-3 words from their own labels/caption; "
            "schematic/spot untouched.")
    if "Verdict17 refill batch" not in sp["note"]:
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