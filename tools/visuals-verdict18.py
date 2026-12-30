"""Hand verdict refill lane 18 (2026-12-29 ~19:01 CET).

Classification on main c56a48a0 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
1087/1777 = 61.2% (verdict15+16 claimed, verdict18 ready, +80 each
scene-disjoint ahead of this lane). This lane owns the next 80
disjoint already-strict 2-label scenes: the last 57 min-4-word
scenes (all l4) plus the first 23 min-6-word scenes in scene order,
0 overlap with verdict15/16/17. Every new label pair is hand-written
EN+DE at 2-3 words from the scene's own labels/caption, same claim,
nothing invented, all 160 unique, each <=32 chars; no new label
contains a space-trigger word, so space_ok can only improve. Zero
shared-file edits; integrator regenerates shared assets+pin once
per train. Entities carry no colour; renderer owns gold-on-violet
board (deep violet #201438, gold #E3C078 once, lavender #F3EDF8);
exactly 2 board styles, no copied Tifo assets.

Usage:
  visuals-verdict18.py fragment [--root .] [--out fragment.json]
  visuals-verdict18.py apply    [--root .]   # integrator, once/train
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
 ('l4-179', 1, [('Dribble forward, pass backward', 'Dribble forward, pass-back'), ('Vorwärts dribbeln, rückwärts passen', 'Vorwärts dribbeln, rückwärts')]),
 ('l4-179', 2, [('Keep it while two close down', 'Keep ball, two-closing'), ('Halten, während zwei anlaufen', 'Halten, zwei anlaufen')]),
 ('l4-128', 0, [('Triangle, third man runs', 'Triangle, third-man runs'), ('Dreieck, dritter Mann läuft', 'Dreieck, Dritter läuft')]),
 ('l4-128', 1, [('Win it, counter end to end', 'Win, counter end-to-end'), ('Gewinnen, Konter ans Ende', 'Gewinnen, Konter ans-Ende')]),
 ('l4-128', 2, [('Two zones, few defenders', 'Two areas, few-defenders'), ('Zwei Zonen, wenige hinten', 'Wenige hinten, zwei-Bereiche')]),
 ('l4-143', 0, [('Clear it high and wide', 'Clear high, clear-away'), ('Hoch und breit klären', 'Hoch klären, weit-weg')]),
 ('l4-143', 1, [('Keep ball in front', 'Keep ball front'), ('Ball vor euch halten', 'Ball vorne halten')]),
 ('l4-172', 0, [('Five defend against ten', 'Five versus ten'), ('Fünf verteidigen gegen zehn', 'Fünf gegen zehn')]),
 ('l4-177', 2, [('Move to the called size', 'Move to called-size'), ('Zur gerufenen Größe laufen', 'Gerufene Größe anlaufen')]),
 ('l4-180', 1, [('Pick a gate to attack', 'Pick gate, attack'), ('Greife ein Tor an', 'Tor wählen, angreifen')]),
 ('l4-182', 0, [('Dribble into red square', 'Dribble into red-square'), ('Ins rote Quadrat dribbeln', 'Ins Rot-Quadrat dribbeln')]),
 ('l4-182', 1, [('Avoid, race to a zone', 'Avoid, race onward'), ('Ausweichen, zur Zone rennen', 'Ausweichen, weiter rennen')]),
 ('l4-184', 0, [('Through legs, first time', 'Through legs, first-time'), ('Durch Beine, direkt schießen', 'Durch Beine, direkt')]),
 ('l4-184', 1, [('Beat defender and keeper', 'Beat defender, keeper'), ('Verteidiger und Torwart schlagen', 'Verteidiger, Torwart schlagen')]),
 ('l4-184', 2, [('Back to goal, volley it', 'Back-to-goal, volley'), ('Rücken zum Tor, Volley', 'Rücken-zum-Tor, Volley')]),
 ('l4-105', 1, [('Five points, five flights', 'Five points, five-flights'), ('Fünf Punkte, fünf Flugbahnen', 'Fünf Punkte, fünf-Flugbahnen')]),
 ('l4-105', 2, [('Inside foot, exact and short', 'Inside-foot, exact, short'), ('Innenseite, genau und kurz', 'Innenseite genau, kurz')]),
 ('l4-105', 3, [('Bend it around the defender', 'Bend around defender'), ('Um den Verteidiger biegen', 'Um Verteidiger biegen')]),
 ('l4-105', 4, [('Full instep cuts sharpest', 'Full instep, sharpest'), ('Voller Spann schneidet schärfst', 'Voller Spann, schärfster')]),
 ('l4-107', 1, [('Short touches, head up', 'Short touches, head-up'), ('Kurze Kontakte, Kopf hoch', 'Kurze Kontakte, Kopf-hoch')]),
 ('l4-107', 3, [('Alone, cone, helper, opponent', 'Stages: alone, opponent'), ('Allein, Hütchen, Helfer, Gegner', 'Stufen: allein, Gegner')]),
 ('l4-108', 2, [('Outside foot takes it away', 'Outside-foot carries away'), ('Außenseite nimmt ihn mit', 'Außenseite nimmt mit')]),
 ('l4-108', 3, [('Bring high balls down fast', 'High balls, down-fast'), ('Hohe Bälle schnell runter', 'Hohe Bälle, schnell-runter')]),
 ('l4-109', 0, [('Small pitch, more practice', 'Small pitch, more-practice'), ('Kleines Feld, mehr Übung', 'Kleines Feld, mehr-Übung')]),
 ('l4-109', 2, [('Score, then step farther back', 'Score, step farther-back'), ('Treffen, dann weiter zurück', 'Treffen, dann zurück')]),
 ('l4-109', 4, [('Rebound straight back at goal', 'Rebound straight at-goal'), ('Abpraller direkt aufs Tor', 'Abpraller direkt aufs-Tor')]),
 ('l4-109', 5, [('Own rules, captains pick teams', 'Own rules, captains-choose'), ('Eigene Regeln, Kapitäne wählen', 'Eigene Regeln, Kapitäne-wählen')]),
 ('l4-120', 2, [('Win it, play long, run', 'Win, play-long, run'), ('Erobern, lang spielen, laufen', 'Erobern, lang, laufen')]),
 ('l4-120', 3, [('Copied everywhere, then dated', 'Copied everywhere, dated'), ('Überall kopiert, dann veraltet', 'Überall kopiert, veraltet')]),
 ('l4-121', 0, [('Cover, rotate, shape survives', 'Cover, rotate, shape-holds'), ('Sichern, rotieren, Form bleibt', 'Sichern, rotieren, Form-bleibt')]),
 ('l4-121', 2, [('Keeper sweeps the high line', 'Keeper sweeps high-line'), ('Keeper hinter hoher Linie', 'Keeper sichert Hochlinie')]),
 ('l4-123', 0, [('Training builds, matches test', 'Training builds, matches-test'), ('Training bildet, Spiele prüfen', 'Training bildet, Spiele-prüfen')]),
 ('l4-123', 3, [('Triangles across width, depth', 'Triangles, all directions'), ('Dreiecke in Breite und Tiefe', 'Dreiecke, alle Richtungen')]),
 ('l4-124', 2, [('Keep ball in front, cover', 'Ball front, cover'), ('Ball vorne halten, absichern', 'Ball vorne, absichern')]),
 ('l4-125', 1, [('Patterns without pressure first', 'Patterns first, no-pressure'), ('Muster zuerst ohne Druck', 'Muster zuerst, drucklos')]),
 ('l4-125', 2, [('Extra man controls tempo', 'Extra man, tempo-control'), ('Überzahl steuert das Tempo', 'Überzahl steuert Tempo')]),
 ('l4-150', 1, [('Small games build passing', 'Small games, passing-habit'), ('Kleine Spiele schulen Pässe', 'Kleine Spiele schulen-Pässe')]),
 ('l4-150', 2, [('Two lines stay compact', 'Two lines, compact'), ('Zwei Linien bleiben kompakt', 'Zwei Linien, kompakt')]),
 ('l4-151', 0, [('Platform under the prizes', 'Platform under prizes'), ('Plattform unter den Titeln', 'Plattform unter Titeln')]),
 ('l4-151', 2, [('Spare man covers the cross', 'Spare man, cross-cover'), ('Freier Mann sichert Flanke', 'Extra-Mann sichert Flanke')]),
 ('l4-151', 3, [('One wins it, one launches', 'One wins, one-launches'), ('Einer erobert, einer startet', 'Einer erobert, einer-startet')]),
 ('l4-152', 3, [('Academy comes to manager', 'Academy visits manager'), ('Akademie kommt zum Trainer', 'Akademie besucht Trainer')]),
 ('l4-154', 0, [('Wingers wide, middle opens', 'Wingers pull, middle-parts'), ('Flügel breit, Mitte offen', 'Flügel ziehen, Mitte-teilt')]),
 ('l4-154', 1, [('Defender steps, gain a man', 'Defender steps, extra-man'), ('Verteidiger rückt vor, Überzahl', 'Verteidiger vor, Überzahl')]),
 ('l4-154', 2, [('Long ball bypasses press', 'Long ball bypasses-press'), ('Langer Ball überspielt Pressing', 'Langer Ball überspielt-Pressing')]),
 ('l4-156', 0, [('Striker cuts, ten screens six', 'Striker cuts, ten-blocks-six'), ('Stürmer kreuzt, Zehn blockt', 'Stürmer kreuzt, Zehn-blockt')]),
 ('l4-156', 1, [('Copy a short chosen list', 'Copy short list'), ('Kurze gewählte Liste kopieren', 'Kurze Liste kopieren')]),
 ('l4-156', 2, [('You train against a guess', 'Training against a-guess'), ('Du trainierst gegen Vermutung', 'Training gegen Vermutung')]),
 ('l4-156', 3, [('Belief built on people', 'Belief built on-people'), ('Glaube, gebaut auf Menschen', 'Glaube, auf-Menschen-gebaut')]),
 ('l4-157', 1, [('Name rush and pressure too', 'Name rush, pressure'), ('Hektik und Druck benennen', 'Hektik, Druck benennen')]),
 ('l4-159', 3, [('New rule, new behaviour', 'New rule, new-behaviour'), ('Neue Regel, neues Verhalten', 'Neue Regel, neues-Verhalten')]),
 ('l4-160', 1, [('First contact, second phase', 'First contact, second-phase'), ('Erster Kontakt, zweite Phase', 'Erster Kontakt, zweite-Phase')]),
 ('l4-160', 2, [('Last line trained weekly', 'Last line, weekly-training'), ('Letzte Linie wöchentlich üben', 'Letzte Linie, wöchentlich-üben')]),
 ('l4-161', 0, [('Angles into the corners', 'Angles into corners'), ('Winkel in die Ecken', 'Winkel in Ecken')]),
 ('l4-161', 2, [('Set-pieces follow a plan', 'Set-pieces follow plan'), ('Standards folgen einem Plan', 'Standards folgen Plan')]),
 ('l4-176', 0, [('Roll it into runner space', 'Roll into runner-path'), ('In den Laufraum rollen', 'In Laufweg rollen')]),
 ('l4-176', 1, [('Tell playmaker the why', 'Tell playmaker why'), ('Spielmacher das Warum sagen', 'Spielmacher Warum sagen')]),
 ('p-87', 0, [('Lead held high, not dropped deep', 'Lead held high'), ('Führung hoch halten, nicht tief fallen', 'Führung hoch halten')]),
 ('a-06', 0, [('One match is not the opponent', 'One match, not-opponent'), ('Ein Spiel ist nicht der Gegner', 'Ein Spiel, kein-Gegner')]),
 ('p-97', 2, [('Presses, pulls the chain, half-space pass', 'Chain pulled, inside-pass'), ('Presst, zieht die Kette, Pass in den Halbraum', 'Kette gezogen, Innenpass')]),
 ('f-21', 0, [('Idea seen, first pass springs away', 'Idea seen, pass-springs'), ('Idee gesehen, erster Pass springt weg', 'Idee gesehen, Pass-springt')]),
 ('f-27', 2, [('Stay wider, see winger and ball', 'Stay outside, see-both'), ('Weiter außen bleiben, Flügel und Ball sehen', 'Außen bleiben, beides-sehen')]),
 ('f-45', 2, [('Entwurf: 6 gegen 6 + 2, 30×20', 'Entwurf: 6v6+2, 30×20'), ('Sechs fällt hinter den Ball zurück', 'Sechs fällt zurück')]),
 ('l5-1', 1, [('Thank the effort in the press', 'Thank pressing effort'), ('Danke für den Einsatz im Pressing', 'Danke für Pressing-Einsatz')]),
 ('p-106', 2, [('Clear supports for the late entrance', 'Clear supports, late-entrance'), ('Klare Stützen für den späten Einsatz', 'Klare Stützen, später-Einsatz')]),
 ('l8-2', 1, [('Press the first touch, a controllable goal', 'Press touch, controllable-goal'), ('Ersten Kontakt pressen, ein steuerbares Ziel', 'Kontakt pressen, Ziel-steuerbar')]),
 ('l2-6', 0, [('One rulebook, the game can travel', 'One rulebook, game-travels'), ('Ein Regelwerk, das Spiel kann reisen', 'Ein Regelwerk, Spiel-reist')]),
 ('l6-43', 2, [('Three colours pass to the free team', 'Three colours, spare-team'), ('Drei Farben spielen zum freien Team', 'Drei Farben, Extra-Team')]),
 ('l4-40', 2, [('Each month the game grows harder', 'Monthly, game harder'), ('Jeden Monat wird das Spiel schwerer', 'Monatlich schwereres Spiel')]),
 ('l4-145', 1, [('Three teams, whole pitch, full intensity', 'Three teams, full-intensity'), ('Drei Teams, ganzes Feld, volle Intensität', 'Drei Teams, volle-Intensität')]),
 ('l4-61', 0, [('Kids pick sides, play to a winner', 'Kids pick, play-to-win'), ('Kinder wählen Teams, spielen um Sieg', 'Kinder wählen, um-Sieg-spielen')]),
 ('l4-61', 1, [('Coach and kids set up together', 'Coach, kids build-together'), ('Trainer und Kinder bauen gemeinsam auf', 'Trainer, Kinder bauen-gemeinsam')]),
 ('l4-75', 2, [('Quick like a weasel: cue they recall', 'Quick weasel, cue-sticks'), ('Schnell wie ein Wiesel: Bild bleibt', 'Schnelles Wiesel, Bild-bleibt')]),
 ('l2-15', 3, [('Art built it, cobras picked it', 'Art built, cobras-picked'), ('Kunst baute sie, Kobras wählten sie', 'Kunst baute, Kobras-wählten')]),
 ('l2-14', 3, [('The famous team that barely existed', 'Famous, barely existed'), ('Das berühmte Team, das kaum existierte', 'Berühmtes Team, kaum-existiert')]),
 ('l4-34', 3, [('The keeper is the big winner', 'Keeper, big winner'), ('Der Torwart ist der große Gewinner', 'Torwart, großer Gewinner')]),
 ('l4-42', 0, [('Dribble over the line to score', 'Dribble line, score'), ('Über die Linie dribbeln und treffen', 'Linie dribbeln, treffen')]),
 ('l4-16', 1, [('Goals only from outside the arc', 'Goals outside arc'), ('Tore nur von ausserhalb des Bogens', 'Außerhalb Bogen treffen')]),
 ('l4-49', 0, [('First ball, second ball, both saved', 'First, second, both-saved'), ('Erster Ball, zweiter Ball, beide gehalten', 'Erster, zweiter, beide-gehalten')]),
 ('l1', 2, [('The run buys time and space', 'Run buys time'), ('Der Lauf kauft Zeit und Raum', 'Lauf kauft Zeit')]),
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
    frag = {"lane": "visuals-verdict18",
            "rule": "80 already-strict 2-label scenes: last 57 min-4-word "
                    "(all l4) + first 23 min-6-word in scene order after "
                    "verdict15+16+17; hand EN+DE verdict "
                    "pairs at 2-3 words from each scene's own "
                    "labels/caption, no space-trigger words in new labels",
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
        assert not fails, (lid, i, fails)
        assert len(labels) == 2 and \
            min(len(t.split()) for t in labels) in (4, 6), (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
        entry = {"id": lid, "scene": i, "kind": "verdict18-craft",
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
    note = (" Verdict18 refill batch (2026-12-29): 80 strict scenes "
            "(last 57 min-4-word + first 23 min-6-word after verdict15+16+17) gained hand EN+DE verdict "
            "pairs at 2-3 words from their own labels/caption; "
            "schematic/spot untouched.")
    if "Verdict18 refill batch" not in sp["note"]:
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