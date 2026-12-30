#!/usr/bin/env python3
"""Hand verdict refill, next min-5-word subset (2026-12-29 ~12:35 CET).

Classification on main 10e123dd (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot): strict
1419/1777 = 79.9%, verdict 2-3 words 447/1777 = 25.2%. Already-strict
2-label scenes whose shortest label is exactly 5 words, excluding
landed verdict5 (82) / verdict7 (80) / verdict-craft (89) and claimed
arrowless2 (24): 244 (l4 136, p 45, l3 19, l2 18, l6 7, a 6, f 6,
l1 3, b 2, l7 2). This lane owns the next 80 disjoint scenes: first 80
remaining l4 in numeric lesson order (l4-2[3] .. l4-113[2]), 0 overlap
with verdict5/6/craft/arrowless2. Every new label pair is hand-written
EN+DE at 2-3 words from the scene's own labels/caption, same claim,
nothing invented; no new label contains a space-trigger word, so
space_ok can only improve. Zero shared-file edits; integrator
regenerates shared assets+pin once per train. Entities carry no
colour; the renderer owns the gold-on-violet board (deep violet
#201438, gold #E3C078, lavender #F3EDF8); exactly 2 board styles, no
copied Tifo geometry/assets.

Usage:
  visuals-verdict7.py fragment [--root .] [--out fragment.json]
  visuals-verdict7.py apply    [--root .]   # integrator, once/train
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
 ('l4-2', 3, [('Warm-up points return in the game', 'Warm-up points return'), ('Aufwärmpunkte kehren im Spiel wieder', 'Aufwärmpunkte kehren wieder')]),
 ('l4-17', 1, [('Points for reading, not tackling', 'Reading, not tackling'), ('Punkte fürs Lesen, nicht Tackling', 'Lesen, nicht Tackling')]),
 ('l4-18', 3, [('A season menu, not one league', 'Season menu, varied'), ('Ein Saisonmenue statt einer Liga', 'Saisonmenü statt Liga')]),
 ('l4-20', 0, [('Wider vision than the eyes', 'See beyond eyes'), ('Weiter sehen als die Augen', 'Weiter als Augen')]),
 ('l4-25', 0, [('Nobody waits in a queue', 'Nobody queues here'), ('Niemand wartet in der Schlange', 'Keine Schlange hier')]),
 ('l4-25', 3, [('From buddy to trusted guide', 'Buddy becomes guide'), ('Vom Kumpel zum vertrauten Fuehrer', 'Kumpel wird Führer')]),
 ('l4-27', 3, [('Beat him, beat the next, finish', 'Beat both, finish'), ('Ihn schlagen, nächsten schlagen, treffen', 'Beide schlagen, treffen')]),
 ('l4-34', 1, [('Offside only inside the zone', 'Offside only inside'), ('Abseits nur in der Zone', 'Abseits nur innen')]),
 ('l4-37', 1, [('Dribble through the gate to score', 'Dribble gate, score'), ('Durchs Tor dribbeln und treffen', 'Durchs Tor dribbeln')]),
 ('l4-37', 2, [('Score, and lose a player', 'Score, lose player'), ('Treffen, und einen Spieler verlieren', 'Treffen, Spieler verlieren')]),
 ('l4-38', 0, [('Through the gate, then shoot fast', 'Gate, then shoot'), ('Durchs Tor, dann schnell schießen', 'Tor, dann schießen')]),
 ('l4-39', 0, [('Goals that move, values that differ', 'Moving goals differ'), ('Tore wandern, Werte unterscheiden sich', 'Wandernde Tore, Werte')]),
 ('l4-39', 2, [('Through the gate to the man behind', 'Gate to teammate'), ('Durchs Tor zum Mann dahinter', 'Tor zum Mitspieler')]),
 ('l4-40', 0, [('Target striker shoots through the gate', 'Target striker shoots'), ('Zielstürmer schießt durch das Tor', 'Zielstürmer schießt')]),
 ('l4-42', 2, [('Carry wide, cross without stopping', 'Carry, cross moving'), ('Aussen tragen, ohne Stopp flanken', 'Tragen, ohne Stopp')]),
 ('l4-43', 2, [('Adjust to every pass, then save', 'Adjust, then save'), ('Jeden Pass mitgehen, dann halten', 'Mitgehen, dann halten')]),
 ('l4-47', 1, [('Race for the still ball', 'Race still ball'), ('Rennen um den ruhenden Ball', 'Rennen ruhender Ball')]),
 ('l4-49', 1, [('Keeper duel, five seconds to score', 'Keeper duel, timed'), ('Torwartduell, fünf Sekunden zum Tor', 'Torwartduell mit Zeit')]),
 ('l4-49', 2, [('Ten high balls, one winner', 'Ten high balls'), ('Zehn hohe Bälle, ein Sieger', 'Zehn hohe Bälle')]),
 ('l4-51', 0, [('Eight a side between boxes', 'Eight a side'), ('Acht gegen acht zwischen Strafraeumen', 'Acht gegen acht')]),
 ('l4-51', 2, [('Fluid roles: forwards, mids, libero', 'Fluid roles everywhere'), ('Fliessende Rollen im ganzen Team', 'Fließende Rollen überall')]),
 ('l4-54', 2, [('Four goals, always one open', 'Four goals await'), ('Vier Tore, immer eines offen', 'Vier Tore bereit')]),
 ('l4-54', 3, [('Cross early to the near post', 'Cross near post'), ('Früh flanken zum kurzen Pfosten', 'Zum kurzen Pfosten')]),
 ('l4-55', 0, [('Two defenders hunt four balls', 'Two hunt four'), ('Zwei Verteidiger jagen vier Baelle', 'Zwei jagen vier')]),
 ('l4-56', 1, [('Four goals, pairings decide play', 'Pairings decide play'), ('Vier Tore, Paarungen bestimmen Spiel', 'Paarungen bestimmen Spiel')]),
 ('l4-58', 0, [('Lighter ball, four small goals', 'Lighter ball, goals'), ('Leichterer Ball, vier kleine Tore', 'Leichter Ball, Tore')]),
 ('l4-58', 2, [('Fair play before the big field', 'Fair play first'), ('Fairplay vor dem grossen Feld', 'Fairplay zuerst immer')]),
 ('l4-60', 1, [('Open day brings new players', 'Trial day recruits'), ('Tag der offenen Tür lockt Spieler', 'Schnuppertag lockt Spieler')]),
 ('l4-62', 0, [('A fixed start routine for everyone', 'Fixed start routine'), ('Ein fester Startablauf für alle', 'Fester Startablauf gilt')]),
 ('l4-64', 0, [('Coach shows, players watch closely', 'Coach shows, watch'), ('Trainer zeigt, Spieler schauen genau', 'Trainer zeigt, zuschauen')]),
 ('l4-65', 1, [('One short hint beside pitch', 'One short hint'), ('Ein kurzer Hinweis am Rand', 'Ein kurzer Hinweis')]),
 ('l4-66', 0, [('Equal chances make comparison fair', 'Equal chances, fair'), ('Gleiche Chancen machen den Vergleich fair', 'Gleiche Chancen, fair')]),
 ('l4-66', 2, [('A joke that never hurts', 'Joke never hurts'), ('Ein Scherz, der niemals verletzt', 'Scherz verletzt nie')]),
 ('l4-68', 1, [('Fun first, so beginners stay', 'Fun first, stay'), ('Freude zuerst, damit Anfänger bleiben', 'Freude zuerst, bleiben')]),
 ('l4-68', 2, [('Methods wear out, children change', 'Methods wear out'), ('Methoden nutzen sich ab, Kinder verändern sich', 'Methoden nutzen ab')]),
 ('l4-69', 0, [('Explain, ask, or let them discover', 'Explain, ask, discover'), ('Erklären, fragen oder entdecken lassen', 'Erklären, fragen, entdecken')]),
 ('l4-69', 2, [('Alone today, with help tomorrow', 'Alone, then helped'), ('Heute allein, morgen mit Hilfe', 'Allein, dann Hilfe')]),
 ('l4-70', 1, [('A thinking pause is learning too', 'Thinking pause learns'), ('Eine Denkpause ist auch Lernen', 'Denkpause ist Lernen')]),
 ('l4-70', 2, [('From the swarm to positions', 'Swarm becomes positions'), ('Vom Schwarm zu den Positionen', 'Schwarm zu Positionen')]),
 ('l4-71', 1, [('Why this drill, and what for', 'Why this drill'), ('Warum diese Übung, und wozu', 'Warum diese Übung')]),
 ('l4-71', 2, [('Chosen freely, mixed in level', 'Chosen, mixed levels'), ('Freiwillig gewählt, gemischt im Niveau', 'Gewählt, gemischtes Niveau')]),
 ('l4-73', 2, [('Reason given for the task', 'Reason given clearly'), ('Grund für die Aufgabe genannt', 'Grund klar genannt')]),
 ('l4-75', 1, [('Partner counts hits, then swap roles', 'Count hits, swap'), ('Partner zählt Treffer, dann Rollentausch', 'Treffer zählen, tauschen')]),
 ('l4-76', 0, [('Plan the movement before starting', 'Plan movement first'), ('Bewegung vor dem Start planen', 'Bewegung zuerst planen')]),
 ('l4-79', 0, [('Sketch the plan before running', 'Sketch plan first'), ('Plan skizzieren vor dem Laufen', 'Plan zuerst skizzieren')]),
 ('l4-80', 1, [('Time belongs to active practice', 'Time for practice'), ('Zeit gehört dem aktiven Üben', 'Zeit fürs Üben')]),
 ('l4-81', 0, [('A dribbler needs a real opponent', 'Real opponent needed'), ('Ein Dribbler braucht echten Gegner', 'Echter Gegner nötig')]),
 ('l4-82', 0, [('Four cones frame the warm-up', 'Four cones frame'), ('Vier Hütchen rahmen das Warm-up', 'Vier Hütchen rahmen')]),
 ('l4-82', 1, [('Pass, then follow the ball', 'Pass, follow ball'), ('Passen, dann dem Ball folgen', 'Passen, Ball folgen')]),
 ('l4-83', 0, [('Knock the ball off the cone', 'Knock cone ball'), ('Den Ball vom Huetchen stossen', 'Vom Hütchen stoßen')]),
 ('l4-83', 3, [('Long passes across the inner square', 'Long passes across'), ('Lange Paesse ueber das Innenquadrat', 'Lange Pässe quer')]),
 ('l4-84', 0, [('Shouts silence the young dribbler', 'Shouts silence dribbler'), ('Rufe bremsen den jungen Dribbler', 'Rufe bremsen Dribbler')]),
 ('l4-85', 2, [('Score anywhere except own goal', 'Score almost anywhere'), ('Ueberall treffen ausser eigenes Tor', 'Fast überall treffen')]),
 ('l4-85', 3, [('Angled goal demands clean touch', 'Angled goal, touch'), ('Schraeges Tor verlangt saubere Annahme', 'Schräges Tor, Annahme')]),
 ('l4-87', 0, [('Finish the duel, weaker foot too', 'Finish, weaker foot'), ('Duell abschliessen, auch schwacher Fuss', 'Abschluss schwacher Fuß')]),
 ('l4-87', 2, [('A helper joins the duel', 'Helper joins duel'), ('Ein Helfer kommt ins Duell', 'Helfer ins Duell')]),
 ('l4-88', 1, [('One-two scores, then defend goals', 'One-two, then defend'), ('Doppelpass trifft, dann Tore hueten', 'Doppelpass, dann verteidigen')]),
 ('l4-88', 2, [('Race to ball, dribble to score', 'Race, dribble, score'), ('Zum Ball sprinten, dribbelnd treffen', 'Sprinten, dribbeln, treffen')]),
 ('l4-89', 2, [('Depth and width from three', 'Three make shape'), ('Tiefe und Breite zu dritt', 'Drei bilden Form')]),
 ('l4-90', 2, [('Lose it and swap with middle', 'Lose, swap middle'), ('Verlieren und mit Mitte tauschen', 'Verlieren, Mitte tauschen')]),
 ('l4-92', 0, [('Passing flow, both teams attack', 'Both teams attack'), ('Passfluss, beide Teams greifen an', 'Beide greifen an')]),
 ('l4-93', 0, [('Play your partner free through gate', 'Partner through gate'), ('Partner durchs Tor frei spielen', 'Partner durchs Tor')]),
 ('l4-93', 1, [('Goal counts after neutral touch', 'Neutral touch counts'), ('Tor zaehlt nach neutralem Kontakt', 'Neutraler Kontakt zählt')]),
 ('l4-93', 2, [('Pass outside, take his place', 'Pass outside, swap'), ('Nach aussen passen, Platz tauschen', 'Außen passen, tauschen')]),
 ('l4-93', 3, [('Through or around their shape', 'Through or around'), ('Durch oder um ihre Form', 'Durch oder herum')]),
 ('l4-94', 2, [('Guard the middle, counter to shoot', 'Guard middle, counter'), ('Mitte verteidigen, Konter zum Schuss', 'Mitte verteidigen, kontern')]),
 ('l4-95', 1, [('Jokers join, aim stays fixed', 'Jokers join in'), ('Joker kommen dazu, Ziel bleibt', 'Joker kommen dazu')]),
 ('l4-96', 4, [('A goal on every side', 'Goal every side'), ('Ein Tor auf jeder Seite', 'Tor jede Seite')]),
 ('l4-97', 0, [('End zones, reversed goal target', 'Reversed target goal'), ('Endzonen, Ziel am umgekehrten Tor', 'Umgekehrtes Tor Ziel')]),
 ('l4-97', 2, [('Magic square pulls play central', 'Magic square central'), ('Zauberquadrat zieht Spiel in Mitte', 'Zauberquadrat zieht Mitte')]),
 ('l4-98', 0, [('Staggered heights in the middle zone', 'Staggered heights inside'), ('Gestaffelte Höhen in der Mittelzone', 'Gestaffelte Höhen innen')]),
 ('l4-98', 2, [('Quarters: strong side, weak side, press', 'Quarters teach pressing'), ('Viertel: starke Seite, schwache, Pressing', 'Viertel lehren Pressing')]),
 ('l4-100', 1, [('Safe in body and mind', 'Safe body, mind'), ('Sicher an Körper und Geist', 'Sicher Körper, Geist')]),
 ('l4-101', 1, [('Kings once banned this game', 'Kings banned football'), ('Könige verboten einst dieses Spiel', 'Könige verboten Fußball')]),
 ('l4-104', 4, [('Both feet, slow then fast', 'Both feet, speed'), ('Beide Füße, langsam dann schnell', 'Beide Füße, Tempo')]),
 ('l4-107', 0, [('Dribble when it truly pays', 'Dribble when pays'), ('Nur dribbeln, wenn es lohnt', 'Dribbeln wenn lohnt')]),
 ('l4-108', 1, [('Soft foot, ball stays close', 'Soft foot, close'), ('Weicher Fuß, Ball bleibt nah', 'Weicher Fuß, nah')]),
 ('l4-109', 1, [('Two goals, any kick counts', 'Two goals count'), ('Zwei Tore, jeder Schuss zählt', 'Zwei Tore zählen')]),
 ('l4-109', 3, [('Everyone else guards the goal', 'Others guard goal'), ('Alle anderen hüten das Tor', 'Andere hüten Tor')]),
 ('l4-113', 2, [('Learning by trial and error', 'Trial and error'), ('Lernen durch Versuch und Irrtum', 'Versuch und Irrtum')]),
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
    frag = {"lane": "visuals-verdict7",
            "rule": "80 already-strict 2-label l4 scenes (first 80 remaining "
                    "in numeric order, l4-2[3]..l4-113[2]) whose shortest "
                    "label is exactly 5 words; hand EN+DE verdict pairs at "
                    "2-3 words from each scene's own labels/caption, no "
                    "space-trigger words in new labels",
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
            min(len(t.split()) for t in labels) == 5, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
        entry = {"id": lid, "scene": i, "kind": "verdict7-craft",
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
    note = (" Verdict7 refill batch (2026-12-29): 80 strict min-5-word "
            "l4 scenes gained hand EN+DE verdict pairs at "
            "2-3 words from their own labels/caption; schematic/spot "
            "untouched.")
    if "Verdict7 refill batch" not in sp["note"]:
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
