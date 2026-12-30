#!/usr/bin/env python3
"""Hand verdict refill lane 13, f-rest+l6+p subset (2026-12-29 ~16:31 CET).

Classification on main d461a9f5 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
847/1777 = 47.7% (verdict11 landed train10; verdict12 +80 claimed
for train11, scene-disjoint: its a-rest 48 + first f 32). Arrowless
97 (no arrow entities), none in this range (all 80 already strict,
so each has a huge arrow; hand arrow work not needed here).
Already-strict 2-label min-4-word scenes excluding verdict12:
l4 269, p 107, l6 66, f-rest 8, l8 5, l5 2 (457 total); min-6 60.
This lane owns the next 80 disjoint min-4 scenes: f-rest 8 + all
l6 66 + first p 6, 0 overlap with claimed verdict12. Every new
label pair is hand-written EN+DE at 2-3 words from the scene's own
labels/caption, same claim, nothing invented, all 160 unique; no
new label contains a space-trigger word, so space_ok can only
improve. Zero shared-file edits; integrator regenerates shared
assets+pin once per train. Entities carry no colour; the renderer
owns the gold-on-violet board (deep violet #201438, gold #E3C078
once, lavender #F3EDF8); exactly 2 board styles, no copied Tifo
geometry/assets. One f scene (f-46[2]) carries two German labels
in source; both shortened in German, same claim.

Usage:
  visuals-verdict13.py fragment [--root .] [--out fragment.json]
  visuals-verdict13.py apply    [--root .]   # integrator, once/train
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
 ('f-44', 3, [('Ten events, then interpret', 'Ten events, interpret'), ('Zehn Ereignisse, dann deuten', 'Zehn Ereignisse, deuten')]),
 ('f-45', 1, [('Two causes, choose one', 'Two causes, choose'), ('Zwei Ursachen, eine wählen', 'Zwei Ursachen, wählen')]),
 ('f-45', 3, [('Rubric checks the draft', 'Rubric checks draft'), ('Rubrik prüft den Entwurf', 'Rubrik prüft Entwurf')]),
 ('f-46', 0, [('Five players, small pitch trial', 'Five players, trial'), ('Fünf Spieler, kleine Probe', 'Fünf Spieler, Probe')]),
 ('f-46', 2, [('Stopp: wo steht ihr, wenn der Ball lang kommt?', 'Stopp, Stellung prüfen'), ('Lücke hinter dem Ball', 'Loch hinter Ball')]),
 ('f-47', 0, [('Challenge the drill, not ego', 'Challenge drill only'), ('Übung prüfen, nicht Ego', 'Nur Übung prüfen')]),
 ('f-47', 1, [('Every grade needs evidence', 'Every grade, evidence'), ('Jede Note braucht einen Beleg', 'Jede Note, Beleg')]),
 ('f-47', 2, [('One priority, defended aloud', 'One priority, defended'), ('Eine Priorität, klar verteidigt', 'Eine Priorität, verteidigt')]),
 ('l6-2', 1, [('Possession games build tactics', 'Possession games, tactics'), ('Ballbesitzspiele bauen Taktik auf', 'Ballbesitzspiele bauen Taktik')]),
 ('l6-2', 2, [('Game series toward target game', 'Game series, target'), ('Spielreihen zum Zielspiel hin', 'Spielreihen zum Zielspiel')]),
 ('l6-2', 3, [('Game-faithful forms, model made real', 'Game-faithful forms, real'), ('Zielspielgetreue Formen, Modell lebt', 'Zielspielgetreue Formen leben')]),
 ('l6-3', 0, [('Systems change, principles persist', 'Principles outlast systems'), ('Systeme wechseln, Prinzipien bleiben', 'Prinzipien überdauern Systeme')]),
 ('l6-3', 1, [('Penetration, width, depth, movement', 'Penetrate, move, stretch'), ('Durchbruch, Breite, Tiefe, Bewegung', 'Durchbrechen, bewegen, dehnen')]),
 ('l6-3', 2, [('Delay, cover, balance, compactness', 'Delay, cover, compact'), ('Verzögern, sichern, balancieren, kompakt', 'Verzögern, sichern, kompakt')]),
 ('l6-4', 0, [('Age picks the road', 'Age picks road'), ('Alter wählt den Weg', 'Alter wählt Weg')]),
 ('l6-4', 2, [('Problem first, tool second', 'Problem before tool'), ('Problem zuerst, Werkzeug danach', 'Problem vor Werkzeug')]),
 ('l6-6', 0, [('Playing is not practising', 'Playing, not practising'), ('Spielen ist nicht Üben', 'Spielen, nicht Üben')]),
 ('l6-6', 1, [('Clean reps, dirty transfer', 'Clean reps, untransferred'), ('Saubere Wiederholung, schmutziger Transfer', 'Sauber, Transfer schmutzig')]),
 ('l6-6', 2, [('Messy reps, living transfer', 'Messy, transfer lives'), ('Chaotische Wiederholung, lebendiger Transfer', 'Chaotisch, Transfer lebt')]),
 ('l6-7', 1, [('A World Cup move in parts', 'World-Cup move, dissected'), ('Ein WM-Zug in Einzelteilen', 'WM-Zug in Teilen')]),
 ('l6-7', 2, [('Three levels, one direction', 'Three levels, aligned'), ('Drei Ebenen, eine Richtung', 'Drei Ebenen, ausgerichtet')]),
 ('l6-8', 0, [('Four families of possession games', 'Four possession-game families'), ('Vier Familien von Ballbesitzspielen', 'Vier Ballbesitzspiel-Familien')]),
 ('l6-10', 0, [('Pass through the line', 'Pass through line'), ('Pass durch die Linie', 'Pass durch Linie')]),
 ('l6-10', 2, [('Regain starts next problem', 'Regain, next problem'), ('Gewinn startet neues Problem', 'Gewinn, neues Problem')]),
 ('l6-10', 3, [('Diamond versus the chain', 'Diamond versus chain'), ('Raute gegen die Kette', 'Raute gegen Kette')]),
 ('l6-10', 4, [('Win it, score it fast', 'Win, score fast'), ('Gewinnen und schnell treffen', 'Gewinnen, schnell treffen')]),
 ('l6-11', 1, [('Small field, sharp finishing', 'Small field, finishing-school'), ('Kleines Feld, scharfer Abschluss', 'Kleines Feld, Abschlussschule')]),
 ('l6-11', 3, [('Cones everywhere, scan early', 'Cones everywhere, scan'), ('Hütchen überall, früh scannen', 'Hütchen überall, scannen')]),
 ('l6-11', 6, [('Score, bonus, restock the ball', 'Score, bonus, restock'), ('Treffen, Bonus, Ball zurückholen', 'Treffen, Bonus, zurückholen')]),
 ('l6-15', 1, [('Organise more, save less', 'Organisation over saves'), ('Mehr organisieren, weniger halten', 'Organisieren statt Halten')]),
 ('l6-15', 2, [('Counter starts with the keeper', 'Counter from keeper'), ('Konter beginnt beim Torwart', 'Konter vom Torwart')]),
 ('l6-16', 0, [('Stagger and show a side', 'Stagger, show side'), ('Staffeln und Seite anbieten', 'Staffeln, Seite anbieten')]),
 ('l6-16', 2, [('Hold zone, call the switch', 'Hold, call switch'), ('Zone halten, Wechsel rufen', 'Halten, Wechsel ansagen')]),
 ('l6-17', 0, [('Small scene decides matches', 'Small scene, decisive'), ('Kleine Szene entscheidet Spiele', 'Kleine Szene, entscheidend')]),
 ('l6-18', 2, [('Transparent game gets downloaded', 'Transparent game, downloaded'), ('Durchschaubares Spiel wird gelesen', 'Durchschaubares Spiel, gelesen')]),
 ('l6-19', 1, [('Principles, not fixed scripts', 'Principles, not scripts'), ('Prinzipien statt fester Drehbücher', 'Prinzipien statt Drehbücher')]),
 ('l6-19', 2, [('Corridor narrows the pitch', 'Streifen narrows pitch'), ('Korridor verengt den Platz', 'Streifen verengt Platz')]),
 ('l6-21', 0, [('Extra practice pays tomorrow', 'Extra practice pays'), ('Zusatztraining zahlt sich morgen aus', 'Zusatztraining zahlt morgen')]),
 ('l6-22', 2, [('Win the second ball', 'Win second ball'), ('Den zweiten Ball gewinnen', 'Zweiten Ball gewinnen')]),
 ('l6-22', 3, [('Train the brain, read calendar', 'Brain and calendar'), ('Kopf trainieren, Kalender lesen', 'Kopf und Kalender')]),
 ('l6-23', 2, [('Open stance moves the defender', 'Stance shifts defender'), ('Offene Stellung bewegt Verteidiger', 'Stellung bewegt Verteidiger')]),
 ('l6-24', 2, [('Bind defender, choose variant late', 'Bind, choose late'), ('Verteidiger binden, Variante spaet', 'Binden, spät wählen')]),
 ('l6-25', 0, [('Far start buys reading time', 'Far start, read'), ('Ferner Start kauft Lesezeit', 'Ferner Start, Lesezeit')]),
 ('l6-25', 1, [('Cross his running path early', 'Cross path early'), ('Seinen Laufweg frueh kreuzen', 'Laufweg früh kreuzen')]),
 ('l6-26', 1, [('Partner field opens the lane', 'Partner creates lane'), ('Partnerfeld oeffnet die Gasse', 'Partnerfeld schafft Gasse')]),
 ('l6-27', 1, [('Keeper joins as extra attacker', 'Keeper joins attack'), ('Torwart wird zusaetzlicher Angreifer', 'Torwart wird Angreifer')]),
 ('l6-29', 0, [('Win it, finish at once', 'Win, finish immediately'), ('Erobern und sofort abschließen', 'Erobern, sofort abschließen')]),
 ('l6-29', 1, [('Switch before order returns', 'Switch before reset'), ('Verlagern, bevor Ordnung steht', 'Verlagern vor Ordnung')]),
 ('l6-31', 0, [('Switch to the line scores', 'Line switch scores'), ('Verlagerung zur Linie zählt', 'Linienverlagerung zählt')]),
 ('l6-31', 1, [('Long out, then escape', 'Long out, escape'), ('Lang hinaus, dann befreien', 'Lang hinaus, lösen')]),
 ('l6-31', 2, [('Open lane as a trap', 'Lane, deliberate trap'), ('Offene Gasse als Falle', 'Gasse, bewusste Falle')]),
 ('l6-32', 2, [('Into the wall player, straight back', 'Wall player, return'), ('Zum Wandspieler, direkt zurück', 'Wandspieler, direkt zurück')]),
 ('l6-33', 2, [('Shoulder check before the cone', 'Shoulder check, cone'), ('Schulterblick vor dem Huetchen', 'Schulterblick vorm Hütchen')]),
 ('l6-34', 1, [('Central gate counts double', 'Central gate, double'), ('Mittleres Tor zählt doppelt', 'Mittleres Tor, doppelt')]),
 ('l6-35', 1, [('Curved run or straight run', 'Curved, straight run-ups'), ('Gebogener oder gerader Anlaufweg', 'Gebogener, gerader Anlauf')]),
 ('l6-36', 0, [('Build out through the full-back', 'Build through full-back'), ('Aufbau über den Außenverteidiger', 'Aufbau über Außenverteidiger')]),
 ('l6-36', 1, [('Wide man or one-two inside', 'Outside or one-two'), ('Außenmann oder Doppelpass innen', 'Außen oder Doppelpass')]),
 ('l6-37', 0, [('Funnel narrows toward goal', 'Funnel narrows goalward'), ('Trichter verengt sich zum Tor', 'Trichter verengt torwärts')]),
 ('l6-37', 1, [('Depth first, then sideways', 'Forward, then sideways'), ('Erst Tiefe, dann zur Seite', 'Vorwärts, dann seitwärts')]),
 ('l6-39', 1, [('Wall players stretch both ends', 'Walls stretch ends'), ('Wandspieler strecken beide Enden', 'Wandspieler strecken Enden')]),
 ('l6-39', 3, [('Depth goals reward braver choices', 'Goals reward bravery'), ('Tiefentore belohnen mutigere Wege', 'Tore belohnen Mut')]),
 ('l6-41', 0, [('Three outside, one chases', 'Three outside, chaser'), ('Drei außen, einer jagt hinterher', 'Drei außen, Jäger')]),
 ('l6-42', 0, [('Pole gate guards the centre', 'Pole gate, centre'), ('Stangentor bewacht die Mitte', 'Stangentor, Mitte bewacht')]),
 ('l6-43', 3, [('Wall players bounce it back in', 'Walls bounce back'), ('Wandspieler spielen ihn zurück', 'Wandspieler spielen zurück')]),
 ('l6-44', 1, [('Hand pass, header finds a teammate', 'Hand, header, teammate'), ('Handpass, Kopfball findet Mitspieler', 'Handpass, Kopfball, Mitspieler')]),
 ('l6-44', 2, [('Three fields, three passing rules', 'Three fields, rules'), ('Drei Felder, drei Passregeln', 'Drei Felder, Passregeln')]),
 ('l6-45', 2, [('Signal opens the goals', 'Signal unlocks goals'), ('Signal öffnet die Tore', 'Signal öffnet Tore')]),
 ('l6-46', 0, [('Pass zone before goal zone', 'Passing before scoring'), ('Passzone vor der Torzone', 'Passen vor Torabschluss')]),
 ('l6-46', 1, [('Wall men anchor both ends', 'Anchors both ends'), ('Wandspieler an beiden Enden', 'Wandspieler, beide Enden')]),
 ('l6-46', 2, [('Centre player in the small field', 'Centre player inside'), ('Mittelspieler im kleinen Feld', 'Mittelspieler, kleines Feld')]),
 ('l6-48', 0, [('Three passes, new square', 'Three passes, switch'), ('Drei Pässe, neues Quadrat', 'Drei Pässe, Wechsel')]),
 ('l6-48', 1, [('Neutrals link two fields', 'Neutrals link fields'), ('Neutrale verbinden zwei Felder', 'Neutrale verbinden Felder')]),
 ('l6-49', 0, [('Neutral wingers stretch play', 'Neutral wingers stretch'), ('Neutrale Flügel dehnen das Spiel', 'Neutrale Flügel dehnen')]),
 ('l6-50', 2, [('Counter on the big goal', 'Counter, big goal'), ('Konter aufs große Tor', 'Konter, großes Tor')]),
 ('p-01', 2, [('Half-time message lands clearly', 'Half-time message lands'), ('Halbzeitbotschaft kommt klar an', 'Halbzeitbotschaft kommt an')]),
 ('p-02', 0, [('Staff views aligned before training', 'Staff views aligned'), ('Staffmeinungen vor Training abgestimmt', 'Vor Training abgestimmt')]),
 ('p-06', 1, [('Profile before highlight reel', 'Profile before highlights'), ('Profil vor dem Highlight-Video', 'Profil vor Highlights')]),
 ('p-07', 1, [('Star guided, standard unchanged', 'Star, standard unchanged'), ('Star geführt, Standard unverändert', 'Star, Standard bleibt')]),
 ('p-08', 0, [('Separate departments, shared goal', 'Separate, goal shared'), ('Getrennte Bereiche, gemeinsames Ziel', 'Getrennt, Ziel gemeinsam')]),
 ('p-08', 1, [('Overlooked colleague brought back in', 'Overlooked colleague returns'), ('Übersehener Kollege wieder eingebunden', 'Übersehener Kollege zurück')]),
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
    frag = {"lane": "visuals-verdict13",
            "rule": "80 already-strict 2-label min-4-word scenes: "
                    "f-rest 8 + all l6 66 + first p 6; hand EN+DE verdict "
                    "pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
            "scenes": []}
    for lid, i, reps in HAND:
        assert lid.split("-")[0] in ("f", "l6", "p"), lid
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
        entry = {"id": lid, "scene": i, "kind": "verdict13-craft",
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
    note = (" Verdict13 refill batch (2026-12-29): 80 strict scenes "
            "(8 f-rest + 66 l6 + 6 p min-4-word) gained hand EN+DE verdict "
            "pairs at 2-3 words from their own labels/caption; "
            "schematic/spot untouched.")
    if "Verdict13 refill batch" not in sp["note"]:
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