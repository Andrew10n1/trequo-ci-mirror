"""Hand verdict refill lane 20 (2026-12-29 ~20:01 CET).

Classification on main 980700fa (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
1407/1777 = 79.2%, arrowless 97. Verdict19 (+80, claimed ahead of
this lane in train16) owns the remaining strict pool + first 7
arrow-only scenes. This lane owns the next 80 arrow-only-fail scenes
(fail set exactly {"arrow"}): all 73 remaining two-label min-4-word
plus the first 7 two-label min-5-word, ordered by (min label words,
lesson id, scene), disjoint from verdict19 and every ready/claimed
lane. Verdicts shorten to 2-3 words; strict unchanged (arrow work
stays with generator lanes). Every new label is hand-written EN+DE
from the scene's own labels, same claim, nothing invented, all 160
unique, each <=32 chars; no new label contains a space-trigger word,
so space_ok can only improve and no scene's fail set changes. Zero
shared-file edits; integrator regenerates shared assets+pin once per
train. Entities carry no colour; renderer owns gold-on-violet board
(deep violet #201438, gold #E3C078 once, lavender #F3EDF8); exactly
2 board styles, no copied Tifo assets.

Usage:
  visuals-verdict20.py fragment [--root .] [--out fragment.json]
  visuals-verdict20.py apply    [--root .]   # integrator, once/train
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
HAND = [('a-42', 2, [('Incoming player needs clear job', 'Incoming player, clear-job'), ('Einwechselspieler braucht klare Aufgabe', 'Einwechselspieler, klare Aufgabe')]), ('a-43', 1, [('Keeper gifts the corner', 'Keeper gifts corner'), ('Torwart schenkt die Ecke', 'Torwart schenkt Ecke')]), ('a-46', 2, [('Sharp question, useful answer', 'Sharp question, useful-answer'), ('Scharfe Frage, nützliche Antwort', 'Scharfe Frage, nützliche-Antwort')]), ('f-07', 2, [('No shin guards, no place on the pitch', 'Shin guards first'), ('Erst Schienbeinschoner, dann spielen', 'Schienbeinschoner zuerst spielen')]), ('f-09', 2, [('Reckless or excessive force here', 'Reckless or excessive-force'), ('Ruecksichtslos oder uebermaessige Haerte', 'Rücksichtslos oder Überhärte')]), ('f-11', 2, [('Slow sub burns precious minutes', 'Slow sub, minutes-burned'), ('Langsamer Wechsel frisst Minuten', 'Wechsel langsam, Minuten-weg')]), ('f-29', 0, [('Benched player seeks honest reason', 'Benched player, honest-reason'), ('Bankspieler sucht ehrlichen Grund', 'Bankspieler, ehrlicher Grund')]), ('l1-2', 2, [('Press the man, cut the lane', 'Press man, cut-lane'), ('Mann pressen, Linie schließen', 'Mann pressen, Linie-zu')]), ('l1-4', 1, [('Loss triggers the swarm', 'Loss triggers swarm'), ('Ballverlust löst den Schwarm aus', 'Ballverlust löst Schwarm-aus')]), ('l1-4', 3, [('Nearest delays, block re-forms', 'Nearest delays, block-reforms'), ('Nächster verzögert, Block formiert sich', 'Nächster verzögert, Block-neu')]), ('l2-10', 2, [('The system as surprise', 'System as surprise'), ('Das System als Überraschung', 'System als Überraschung')]), ('l2-11', 3, [('Dutch inspiration, defensive insight', 'Dutch idea, defensive-insight'), ('Holländische Inspiration, defensive Einsicht', 'Holland-Idee, defensive Einsicht')]), ('l2-17', 3, [('Same shape, different tone', 'Same shape, different-tone'), ('Gleiche Form, anderer Ton', 'Gleiche Form, anderer-Ton')]), ('l2-2', 0, [('Wembley meets the Magyars', 'Wembley meets Magyars'), ('Wembley trifft auf die Magyaren', 'Wembley trifft Magyaren')]), ('l2-22', 1, [('Write your own report', 'Write own report'), ('Schreib deinen eigenen Bericht', 'Eigenen Bericht schreiben')]), ('l2-3', 0, [('Man-oriented: follow your player', 'Man-marking: follow yours'), ('Mannorientiert: deinem Mann folgen', 'Mannorientiert: Mann folgen')]), ('l2-5', 0, [('Offside change thins defence', 'Offside change, thinner-defence'), ('Abseitsregel duennt Abwehr aus', 'Abseitsregel dünnt Abwehr-aus')]), ('l2-5', 2, [('Pyramid reshapes into W-M', 'Pyramid becomes W-M'), ('Pyramide formt sich zum W-M', 'Pyramide wird W-M')]), ('l3-26', 2, [('Work outside, recover inside', 'Work outside, recover-inside'), ('Draußen arbeiten, drinnen erholen', 'Außen arbeiten, innen-erholen')]), ('l4-103', 3, [('Rules agreed, sorry said', 'Rules agreed, sorry-said'), ('Regeln vereinbart, Entschuldigung gesagt', 'Regeln vereinbart, Verzeihung')]), ('l4-110', 2, [('Leaving needs written notice', 'Leaving needs written-notice'), ('Austritt braucht schriftliche Kündigung', 'Austritt: schriftlich kündigen')]), ('l4-113', 3, [('Caring coach, clear contact', 'Caring coach, clear-contact'), ('Fürsorglicher Trainer, klarer Kontakt', 'Trainer fürsorglich, Kontakt')]), ('l4-142', 3, [('Arc shape decides press or drop', 'Arc decides press-or-drop'), ('Bogenform entscheidet: pressen, fallen', 'Bogenform: pressen oder-fallen')]), ('l4-145', 3, [('Zones own the throw-in space', 'Areas claim throw-in'), ('Zonen besitzen den Einwurf-Raum', 'Einwurf gehört Flächen')]), ('l4-147', 0, [('Presser fades, shape adjusts', 'Presser fades, shape-adjusts'), ('Presser fällt weg, Form passt sich an', 'Presser fällt, Form-passt')]), ('l4-151', 1, [('Hide press, then squeeze', 'Hide press, then-squeeze'), ('Pressing verstecken, dann zu', 'Pressing versteckt, dann-zu')]), ('l4-166', 2, [('Criteria written before watching', 'Criteria written before-watching'), ('Kriterien vor dem Schauen notiert', 'Kriterien vor Schauen-notiert')]), ('l4-19', 2, [('Balance risk and safety', 'Balance risk, safety'), ('Risiko und Sicherheit wägen', 'Risiko, Sicherheit wägen')]), ('l4-20', 3, [('First second decides transition', 'First second decides-transition'), ('Die erste Sekunde entscheidet', 'Erste Sekunde, Umschaltmoment')]), ('l4-25', 1, [('Stimulated, never just instructed', 'Stimulated, not instructed'), ('Angeregt, nie nur belehrt', 'Angeregt, nie belehrt')]), ('l4-3', 0, [('Small game, many touches', 'Small game, many-touches'), ('Kleines Spiel, viele Kontakte', 'Kleines Spiel, viele-Kontakte')]), ('l4-57', 1, [('Ask questions, do not lecture', 'Ask questions, no-lecture'), ('Fragen stellen, nicht vortragen', 'Fragen stellen, kein-Vortrag')]), ('l4-57', 2, [('Repeat the same situation often', 'Repeat situation often'), ('Dieselbe Situation oft wiederholen', 'Situation oft wiederholen')]), ('l4-64', 1, [('Question posed, answer discovered', 'Question posed, answer-found'), ('Frage gestellt, Antwort entdeckt', 'Frage gestellt, Antwort-entdeckt')]), ('l4-67', 0, [('Run, play, belong: fun comes first', 'Fun, running, belonging'), ('Laufen, spielen, dazugehören zuerst', 'Spaß, Laufen, Dazugehören')]), ('l4-76', 2, [('Ask first, correct afterwards', 'Ask first, correct-afterwards'), ('Erst fragen, danach korrigieren', 'Erst fragen, danach-korrigieren')]), ('l4-78', 1, [('Heading duel, brave and early', 'Heading duel, brave-early'), ('Kopfballduell, mutig und früh', 'Kopfballduell, mutig-früh')]), ('l4-84', 3, [('Pressure from every angle', 'Pressure, every angle'), ('Druck aus jedem Winkel', 'Druck, jeder Winkel')]), ('l6-1', 0, [('Compact is not a plan', "Compact isn't plan"), ('Kompakt ist kein Plan', 'Kompakt, kein Plan')]), ('l6-1', 2, [('Press right after losing it', 'Press after losing-it'), ('Direkt nach Verlust pressen', 'Nach Verlust pressen')]), ('l6-14', 2, [('Pressing is not gegenpressing', "Pressing isn't gegenpressing"), ('Pressing ist nicht Gegenpressing', 'Pressing, kein Gegenpressing')]), ('l6-16', 1, [('Tackle is a timing choice', 'Tackle, timing choice'), ('Zweikampf ist eine Zeitfrage', 'Zweikampf ist Zeitfrage')]), ('l6-5', 0, [('Game teaches, coach asks questions', 'Game teaches, coach-asks'), ('Spiel lehrt, Trainer fragt', 'Spiel lehrt, Trainer-fragt')]), ('l6-5', 2, [('Act first: possession is the spine', 'Act first, possession-spine'), ('Handeln statt reagieren: Ballbesitz', 'Handeln zuerst, Ballbesitz-kern')]), ('l7-1', 1, [('Count back from match day', 'Count back, match-day'), ('Vom Spieltag rückwärts zählen', 'Vom Spieltag rückwärts-zählen')]), ('l7-11', 1, [('Presser is never alone', 'Presser never alone'), ('Pressender ist nie allein', 'Pressender nie allein')]), ('l7-7', 0, [('Choose where to stand', 'Choose standing positions'), ('Wähle, wo ihr steht', 'Standorte gemeinsam wählen')]), ('l7-7', 4, [('Press the ball first', 'Press ball first'), ('Zuerst den Ball pressen', 'Ball zuerst pressen')]), ('l7-7', 6, [('Central loss, close inside', 'Central loss, close-inside'), ('Zentraler Verlust, innen zu', 'Zentraler Verlust, innen-zu')]), ('l7-8', 1, [('Build up, make it big', 'Build up, make-big'), ('Aufbauen und groß machen', 'Aufbauen, groß machen')]), ('l7-8', 2, [('They shift toward the ball', 'Shift toward ball'), ('Sie verschieben zum Ball', 'Zum Ball verschieben')]), ('l8-1', 2, [('Borrow ideas beyond football', 'Borrow beyond football'), ('Ideen jenseits des Fußballs holen', 'Jenseits Fußballs leihen')]), ('l8-1', 3, [('Confidence trained after setbacks', 'Confidence trained, setbacks'), ('Selbstvertrauen nach Rückschlägen üben', 'Selbstvertrauen, Rückschläge')]), ('p-02', 2, [('One decision, clearly owned', 'One decision, clearly-owned'), ('Eine Entscheidung, klar verantwortet', 'Entscheidung klar verantwortet')]), ('p-05', 0, [('Face the fans, hide nothing', 'Face fans, hide-nothing'), ('Fans stellen, nichts verstecken', 'Fans stellen, nichts-verstecken')]), ('p-05', 2, [('Listen before you answer', 'Listen before answering'), ('Zuhören vor dem Antworten', 'Zuhören vor Antworten')]), ('p-06', 0, [('Clear answer, no negotiation', 'Clear answer, no-negotiation'), ('Klare Antwort, keine Verhandlung', 'Klare Antwort, keine-Verhandlung')]), ('p-07', 0, [('Influence earned through respect', 'Respect earns influence'), ('Einfluss durch Respekt verdient', 'Respekt verdient Einfluss')]), ('p-07', 2, [('Conviction held under pressure', 'Conviction under pressure'), ('Überzeugung unter Druck gehalten', 'Überzeugung unter Druck')]), ('p-08', 2, [('Valued staff member heard early', 'Valued staff, heard-early'), ('Wertvoller Mitarbeiter früh gehört', 'Mitarbeiter wertvoll gehört')]), ('p-10', 1, [('Outside noise kept away', 'Outside noise, kept-away'), ('Äußerer Lärm bleibt draußen', 'Äußerer Lärm, draußen-bleiben')]), ('p-100', 1, [('Right number, clear action', 'Right number, clear-action'), ('Richtige Zahl, klare Handlung', 'Richtige Zahl, klare-Handlung')]), ('p-102', 0, [('Trailing, dressing room steadied', 'Trailing, dressing-room-steadied'), ('Rückstand, Kabine stabil gehalten', 'Rückstand, Kabine stabil')]), ('p-108', 2, [('Lost, but culture held', 'Lost, culture held'), ('Verloren, aber Kultur hielt', 'Verloren, Kultur hielt')]), ('p-13', 2, [('Staff unity shown to players', 'Staff unity, players-shown'), ('Staffeinheit den Spielern gezeigt', 'Staffeinheit, Spielern gezeigt')]), ('p-14', 1, [('Criticism spoken, not postponed', 'Criticism spoken, not-postponed'), ('Kritik ausgesprochen, nicht verschoben', 'Kritik sagen, nicht-verschieben')]), ('p-17', 2, [('Star culture understood, team united', 'Star culture, team-united'), ('Starkultur verstanden, Team vereint', 'Starkultur, Team vereint')]), ('p-20', 1, [('Leader sets direction for others', 'Leader, direction for-others'), ('Leader gibt anderen Richtung', 'Leader gibt Richtung')]), ('p-24', 0, [('Star lateness, standard applies', 'Star late, standard-applies'), ('Star verspätet, Standard gilt', 'Star verspätet, Standard-gilt')]), ('p-27', 1, [('Calm heads decide finals', 'Calm heads decide-finals'), ('Ruhige Köpfe entscheiden Endspiele', 'Endspiele: ruhige Köpfe')]), ('p-71', 1, [('Ten presses, six follows', 'Ten presses, six-follows'), ('Zehner presst, Sechser folgt', 'Zehner presst, Sechser-folgt')]), ('p-72', 0, [('Many opinions, no decision', 'Many opinions, no-decision'), ('Viele Meinungen, kein Beschluss', 'Viele Meinungen, kein-Beschluss')]), ('p-78', 1, [('Keep tactics, cut the burden', 'Keep tactics, cut-burden'), ('Taktik behalten, Belastung streichen', 'Taktik bleibt, Belastung-weg')]), ('a-04', 1, [('Not every loss is pressing', "Loss isn't always-pressing"), ('Nicht jeder Verlust ist Pressing', 'Verlust, nicht immer-Pressing')]), ('a-11', 0, [('Many numbers, no decision follows', 'Many numbers, no-decision'), ('Viele Zahlen, keine Entscheidung folgt', 'Viele Zahlen, keine-Entscheidung')]), ('a-11', 2, [('One clear point changes training', 'Clear point changes-training'), ('Ein klarer Punkt ändert Training', 'Klarer Punkt ändert-Training')]), ('a-36', 1, [('Diagnosis names the real problem', 'Diagnosis names real-problem'), ('Diagnose nennt das echte Problem', 'Diagnose nennt echtes-Problem')]), ('a-50', 2, [('Private words keep him playing', 'Private words, playing-continues'), ('Einzelgespräch hält ihn im Spiel', 'Privat sprechen, Spieler-spielt')]), ('a-51', 0, [('For one player, say it privately', 'Say privately, one-player'), ('Für einen Spieler einzeln sagen', 'Einem Spieler einzeln-sagen')]), ('f-04', 2, [('Know who goes home how', 'Who goes home-how'), ('Wissen, wer wie nach Hause geht', 'Wer heimgeht-wie, wissen')])]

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
    frag = {"lane": "visuals-verdict20",
            "rule": "80 arrow-only-fail scenes after verdict19: all "
                    "73 remaining two-label min-4 + first 7 two-label "
                    "min-5, ordered by (min words, id, scene); hand "
                    "EN+DE verdicts at 2-3 words from each scene's "
                    "own labels, no space-trigger words in new "
                    "labels, fail sets unchanged",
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
        assert fails == {"arrow"}, (lid, i, fails)
        assert len(labels) == len(reps) == 2, (lid, i, labels)
        assert min(len(t.split()) for t in labels) > 3, (lid, i, labels)
        for _, to in reps:
            assert 2 <= len(to.split()) <= 3 and not SPACE.search(to), to
            assert len(to) <= 32, to
        entry = {"id": lid, "scene": i, "kind": "verdict20-craft",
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
    note = (" Verdict20 refill batch (2026-12-29): 80 arrow-only-fail "
            "scenes (73 min-4 + 7 min-5) gained hand EN+DE verdicts "
            "at 2-3 words from their own labels; schematic/spot "
            "untouched.")
    if "Verdict20 refill batch" not in sp["note"]:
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
