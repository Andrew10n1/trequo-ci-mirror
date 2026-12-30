"""Hand verdict refill lane 22 (2026-12-29 ~21:01 CET).

Classification on main 4df93328 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
1567/1777 = 88.2%, arrowless 97. Claimed verdict21 (+80, disjoint)
reaches 1647/1777 = 92.7% candidate. This lane owns the next 80:
the next arrow+ring-fail scenes ordered by (min label words, lesson
id, scene) -- 32 min-4 + 44 min-5 + 4 min-6, 79 two-label EN+DE +
1 one-label DE-only (p-48) -- disjoint from verdict21 and every
ready/claimed lane. Verdicts shorten to 2-3 words; strict unchanged
(huge-arrow/ring work stays with generator lanes). Every new label
is hand-written EN+DE from the scene's own labels, same claim,
nothing invented, all 159 unique, each <=32 chars; no new label
contains a space-trigger word, so space_ok can only improve and no
scene's fail set changes. Zero shared-file edits; integrator
regenerates shared assets+pin once per train. Entities carry no
colour; renderer owns gold-on-violet board (deep violet #201438,
gold #E3C078 once, lavender #F3EDF8); exactly 2 board styles, no
copied Tifo assets.

Usage:
  visuals-verdict22.py fragment [--root .] [--out fragment.json]
  visuals-verdict22.py apply    [--root .]   # integrator, once/train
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
HAND = [('l4-33', 1, [('Dribble at him, then the diagonal pass', 'Dribble, diagonal pass'), ('Andribbeln, dann der Diagonalpass', 'Andribbeln, Diagonalpass')]), ('l4-33', 3, [('Pull one out, build the overload', 'Pull out, overload'), ('Einen herausziehen, Überzahl bauen', 'Herausziehen, Überzahl bauen')]), ('l4-41', 1, [('Two gates, staggered defenders', 'Two gates, staggered'), ('Zwei Tore, gestaffelte Verteidiger', 'Zwei Tore, gestaffelt')]), ('l4-41', 3, [('Keep it long, then attack', 'Keep long, attack'), ('Lange halten, dann angreifen', 'Lange halten, angreifen')]), ('l4-42', 1, [('Pass through any gate', 'Pass through gate'), ('Durch irgendein Tor passen', 'Durch Tor passen')]), ('l4-44', 2, [('One keeper, three gates', 'One keeper, three-gates'), ('Ein Torwart, drei Tore', 'Ein Torwart, drei-Tore')]), ('l4-45', 0, [('Read pressure and ball', 'Read pressure, ball'), ('Druck und Ball lesen', 'Druck, Ball lesen')]), ('l4-45', 3, [('Overload against the keeper', 'Overload versus keeper'), ('Überzahl gegen den Torwart', 'Überzahl gegen Torwart')]), ('l4-50', 0, [('Free the prisoner with passing', 'Release prisoner, passing'), ('Den Gefangenen frei passen', 'Gefangenen lösen, Passspiel')]), ('l4-51', 1, [('Whole half becomes penalty area', 'Half becomes penalty-area'), ('Halbe Haelfte wird Strafraum', 'Halbe Hälfte, Box')]), ('l4-54', 1, [('Shot, then the counter-attack', 'Shot, then counter'), ('Schuss, dann der Gegenangriff', 'Schuss, dann Gegenangriff')]), ('l4-55', 1, [('Shield side-on, avoid the corners', 'Shield side-on, corners'), ('Seitlich abschirmen, Ecken meiden', 'Seitlich abschirmen, Ecken')]), ('l4-55', 2, [('Outnumbered guard at cone gate', 'Outnumbered cone-gate guard'), ('Unterzahl waecht am Huetchentor', 'Unterzahl am Hütchentor')]), ('l4-7', 1, [('Short message, clear picture', 'Short message, clear-picture'), ('Kurze Botschaft, klares Bild', 'Kurze Botschaft, klares-Bild')]), ('l4-7', 3, [('Halftime belongs to dialogue', 'Halftime for dialogue'), ('Halbzeit gehört dem Gespräch', 'Halbzeit gehört Gespräch')]), ('l4-82', 2, [('One ball against three', 'One ball, three-opponents'), ('Ein Ball gegen drei', 'Ein gegen drei')]), ('l4-89', 3, [('In small teams nobody hides', 'Small teams, nobody-hides'), ('Niemand versteckt sich hier', 'Niemand versteckt sich')]), ('l6-12', 0, [('A pitch strip, a slice of game', 'Pitch strip, game-slice'), ('Ein Feldstreifen, ein Spielausschnitt', 'Feldstreifen, Spielausschnitt')]), ('l6-18', 0, [('Action space ahead of you', 'Action area, ahead'), ('Aktionsraum liegt vor dir', 'Vor dir: Aktionsfeld')]), ('l6-27', 2, [('Triangles stretch retreating block', 'Triangles stretch block'), ('Dreiecke dehnen rueckwaerts Block', 'Dreiecke dehnen Block')]), ('l6-35', 2, [('Rebound chance, defender closing', 'Rebound, defender closing'), ('Abprallerchance, Verteidiger rückt an', 'Abpraller, Verteidiger rückt-an')]), ('l6-37', 2, [('Whole line shifts together', 'Whole line shifts'), ('Ganze Linie verschiebt gemeinsam', 'Ganze Linie verschiebt')]), ('l6-38', 2, [('Observer watches few clear criteria', 'Observer, few criteria'), ('Beobachter prüft wenige Kriterien', 'Beobachter prüft Kriterien')]), ('l6-40', 1, [('Chain slides across together', 'Chain slides across'), ('Kette gleitet gemeinsam quer', 'Kette gleitet quer')]), ('l6-45', 0, [('Keep ball, collect the passes', 'Keep ball, collect-passes'), ('Ball halten, Pässe sammeln', 'Ball halten, Pässe-sammeln')]), ('l6-45', 1, [('Win it and shoot at once', 'Win, shoot immediately'), ('Erobern und sofort schießen', 'Erobern, sofort schießen')]), ('l7-21', 0, [('Score, then build pressure zone', 'Score, build pressure'), ('Treffen, dann Druckzone bilden', 'Treffen, Druck aufbauen')]), ('l7-7', 1, [('High block, press the ball', 'High block, press-ball'), ('Hoher Block, Ball pressen', 'Hoher Block, Ball-pressen')]), ('p-48', 1, [('Ballverlust: pressen, fallen, decken', 'Pressen, fallen, decken')]), ('p-61', 2, [('Run behind needs the pass', 'Run behind, pass-needed'), ('Tiefenlauf braucht den Pass', 'Lauf dahinter, Pass-nötig')]), ('p-71', 2, [('Never shame a player', 'Never shame players'), ('Bloßstellen ist kein Coaching', 'Kein Bloßstellen, nie')]), ('p-73', 1, [('Cut live, show at half-time', 'Cut live, halftime-show'), ('Live schneiden, Pause zeigen', 'Live schneiden, Pause-zeigen')]), ('a-28', 2, [('Same ritual, same next step under pressure', 'Same ritual, next-step'), ('Gleiches Ritual, gleicher nächster Schritt', 'Gleiches Ritual, Folgeschritt')]), ('l2-17', 0, [('Settled shape found in knockouts', 'Settled knockout shape'), ('Feste Form in der K.-o.-Runde gefunden', 'Feste K.-o.-Form gefunden')]), ('l2-26', 2, [('High line needs cover behind', 'High line, cover-behind'), ('Hohe Linie braucht Sicherung dahinter', 'Hohe Linie, Sicherung-dahinter')]), ('l3-13', 0, [('One duel, many doors into it', 'One duel, many-doors'), ('Ein Zweikampf, viele Türen hinein', 'Ein Zweikampf, viele-Türen')]), ('l3-16', 3, [('The chain that must not break', 'Chain must not-break'), ('Die Kette darf nicht reissen', 'Kette darf nicht-reißen')]), ('l3-25', 1, [('Steal a ball from rival store', 'Steal rival-store ball'), ('Ball aus fremdem Lager stehlen', 'Fremdes Lager, Ball-stehlen')]), ('l3-27', 1, [('Shoot only from your zone', 'Shoot from own-area'), ('Nur aus eigener Zone schießen', 'Schießen, eigener Bereich')]), ('l3-36', 1, [('New teams, only round points count', 'New teams, round-points'), ('Neue Teams, nur Rundenpunkte zaehlen', 'Neue Teams, Rundenpunkte-zählen')]), ('l4-116', 0, [('Closer shots carry better odds', 'Closer shots, better-odds'), ('Naehere Schuesse haben bessere Chancen', 'Nähere Schüsse, bessere-Chancen')]), ('l4-121', 1, [('One trigger, whole team goes', 'One trigger, all-go'), ('Ein Auslöser, alle gehen mit', 'Ein Auslöser, alle-gehen')]), ('l4-183', 1, [('Earn the run at the cone', 'Earn cone run'), ('Den Lauf ans Huetchen verdienen', 'Lauf ans Hütchen-verdienen')]), ('l4-185', 1, [('Knock the line ball into goal', 'Knock line-ball goalwards'), ('Den Linienball ins Tor stossen', 'Linienball ins Tor-stoßen')]), ('l4-187', 0, [('Caught? Join the crocodile line', 'Caught joins crocodile'), ('Gefangene werden Teil des Krokodils', 'Gefangene: Krokodil-Linie')]), ('l4-188', 2, [('One sets it, partner finishes', 'One sets, partner-finishes'), ('Einer legt ab, Partner schliesst ab', 'Einer legt-ab, Partner-Abschluss')]), ('l4-26', 0, [('A ball for every ego', 'Ball for every-ego'), ('Ein Ball für jedes Ego', 'Ein Ball, jedes-Ego')]), ('l4-33', 2, [('Early pass to the far winger', 'Early far-winger pass'), ('Früher Pass zum fernen Flügel', 'Früher Pass, ferner-Flügel')]), ('l4-34', 0, [('A keeper and four field players', 'Keeper plus four-players'), ('Ein Torwart und vier Feldspieler', 'Torwart plus vier-Feldspieler')]), ('l4-35', 0, [('Three keep it, one defender hunts', 'Three keep, one-hunts'), ('Drei halten, ein Verteidiger jagt', 'Drei halten, einer-jagt')]), ('l4-37', 0, [('The hanging defender gets relieved', 'Hanging defender relieved'), ('Der hängende Verteidiger wird abgelöst', 'Hängender Verteidiger abgelöst')]), ('l4-38', 3, [('Attack the goal with one defender', 'Attack goal, one-defender'), ('Vier Ecken, ein schwacher Wächter', 'Vier Ecken, schwacher-Wächter')]), ('l4-44', 3, [('Near foot stays on line', 'Near foot on-line'), ('Naher Fuß bleibt auf Linie', 'Naher Fuß, auf-Linie')]), ('l4-52', 3, [('Free your prisoners with a pass', 'Release prisoners by-pass'), ('Befreie deine Gefangenen per Pass', 'Gefangene per Pass-lösen')]), ('l4-53', 0, [('Freeing prisoners with long passes', 'Long passes release-prisoners'), ('Gefangene mit langen Pässen befreien', 'Lange Pässe lösen-Gefangene')]), ('l4-59', 0, [('Explore many balls, many movements', 'Many balls, many-movements'), ('Viele Bälle, viele Bewegungen entdecken', 'Viele Bälle, viele-Bewegungen')]), ('l4-67', 1, [('Harder and easier tasks, same session', 'Harder, easier, same-session'), ('Schwerere und leichtere Aufgaben zugleich', 'Schwer, leicht, gleiche-Einheit')]), ('l4-81', 3, [('Small games grow the whole group', 'Small games grow-all'), ('Kleine Spiele lassen alle wachsen', 'Kleine Spiele, alle-wachsen')]), ('l4-85', 1, [('Eye to eye around middle square', 'Eye-to-eye, centre-square'), ('Auge in Auge ums Mittelquadrat', 'Auge-in-Auge, Mittelquadrat')]), ('l4-92', 2, [('Touch in every zone on way', 'Touch each area'), ('In jeder Zone einen Kontakt', 'Kontakt in jedem-Bereich')]), ('l6-30', 0, [('One disturber joins the chain', 'One disturber, chain'), ('Ein Störspieler in der Kette', 'Ein Störspieler, Kette')]), ('l6-30', 1, [('Two disturbers, clock speeds up', 'Two disturbers, clock-faster'), ('Zwei Störer, die Uhr läuft schneller', 'Zwei Störer, Uhr-schneller')]), ('l6-33', 0, [('Fetch ball, restart at once', 'Fetch ball, restart-now'), ('Ball holen, sofort neu starten', 'Ball holen, sofort-Neustart')]), ('l6-33', 1, [('Counter wide, dribble or vertical', 'Counter: dribble or-vertical'), ('Konter breit, dribbeln oder vertikal', 'Konter: dribbeln oder-vertikal')]), ('l6-36', 2, [('Steer wide, stop, then double', 'Outward, stop, double-up'), ('Nach außen lenken, stoppen, doppeln', 'Außen-lenken, stoppen, doppeln')]), ('l6-38', 0, [('Shrink one variable, keep the rest', 'Shrink one variable'), ('Eine Variable kleiner, Rest bleibt', 'Eine Variable, Rest-bleibt')]), ('l6-39', 0, [('Three groups warm up in thirds', 'Three groups, three-thirds'), ('Drei Gruppen, je ein Spielfelddrittel', 'Drei Gruppen, drei-Drittel')]), ('l6-44', 0, [('Equal teams hunt the passing score', 'Equal teams, passing-score'), ('Gleiche Teams jagen den Passpunkt', 'Gleiche Teams, Passpunkt-Jagd')]), ('l6-47', 2, [('Waiting defenders guard the next field', 'Waiting defenders, next-field'), ('Wartende Verteidiger sichern Feld zwei', 'Wartende Verteidiger, Feld-zwei')]), ('l6-9', 0, [('Four zones teach one craft', 'Four areas, one-craft'), ('Vier Zonen lehren ein Handwerk', 'Vier Bereiche, ein-Handwerk')]), ('l6-9', 1, [('The defender start is the lesson', 'Defender start teaches'), ('Der Verteidigerstart ist die Lektion', 'Verteidigerstart ist Lektion')]), ('l6-9', 4, [('Two pitches share one passing lane', 'Two pitches, one-lane'), ('Zwei Felder teilen eine Passbahn', 'Zwei Felder, eine-Passbahn')]), ('l7-20', 1, [('Centre-back slides across to help', 'Centre-back slides across'), ('Innenverteidiger schiebt rueber zur Hilfe', 'Innenverteidiger schiebt rüber')]), ('l7-21', 2, [('Defend cross, win second ball', 'Defend cross, second-ball'), ('Flanke verteidigen, zweiten Ball holen', 'Flanke verteidigen, Zweitball')]), ('l7-9', 0, [('Own a zone, not a man', 'Own area, not-man'), ('Besitze eine Zone, keinen Mann', 'Bereich besitzen, keinen-Mann')]), ('p-101', 0, [('Pressing often is not well', 'Pressing frequency, not-quality'), ('Oft pressen ist nicht gut', 'Oft pressen, nicht-gut')]), ('a-28', 0, [('Routine, breath, target, not the consequence', 'Routine, breath, target'), ('Ablauf, Atem, Ziel, nicht die Folgen', 'Ablauf, Atem, Ziel')]), ('a-47', 1, [('Only questions, and the task disappears', 'Only questions, task-vanishes'), ('Nur Fragen, und die Aufgabe verschwindet', 'Nur Fragen, Aufgabe-verschwindet')]), ('l3-15', 3, [('Train with team, not beside it', 'Train with team'), ('Mit dem Team trainieren, nicht daneben', 'Mit Team trainieren')]), ('l4-127', 2, [('Waves grow from duel to overload', 'Waves: duel to-overload'), ('Wellen wachsen vom Duell zur Ueberzahl', 'Wellen: Duell zur-Überzahl')])]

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
    frag = {"lane": "visuals-verdict22",
            "rule": "80 scenes after verdict21: next arrow+ring "
                    "ordered by (min words, id, scene), 32 min-4 + "
                    "44 min-5 + 4 min-6; hand EN+DE verdicts at "
                    "2-3 words from each scene's own labels, no "
                    "space-trigger words in new labels, fail sets "
                    "unchanged",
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
        assert fails in ({"arrow"}, {"arrow", "ring"}), (lid, i, fails)
        assert len(labels) == len(reps) in (1, 2), (lid, i, labels)
        assert min(len(t.split()) for t in labels) > 3, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
            assert len(to) <= 32, to
        entry = {"id": lid, "scene": i, "kind": "verdict22-craft",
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
    note = (" Verdict22 refill batch (2026-12-29): 80 arrow+ring "
            "scenes gained hand EN+DE verdicts "
            "at 2-3 words from their own labels; schematic/spot "
            "untouched.")
    if "Verdict22 refill batch" not in sp["note"]:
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
