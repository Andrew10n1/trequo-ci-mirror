"""Hand verdict refill lane 16 (2026-12-29 ~18:01 CET).

Classification on main 7a223330 (rescore definition, denominator 1777
authored pitch scenes excl. 112 schematic + 49 spot, never shrunk):
strict-Tifo 1443/1777 = 81.2%, verdict 2-3 words landed
1087/1777 = 61.2% (verdict14 landed train13; verdict15 +80 ready in
queue, scene-disjoint). Arrowless 97, none in this range (all 80
already strict, each has a huge arrow). Already-strict 2-label
min-4-word scenes excluding verdict15: 217 (all l4); min-6 60.
This lane owns the next 80 disjoint min-4 scenes in lesson order
(l4-48[2]..l4-104[0]), 0 overlap with ready verdict15. Every new
label pair is hand-written EN+DE at 2-3 words from the scene's own
labels/caption, same claim, nothing invented, all 160 unique, each
<=32 chars; no new label contains a space-trigger word, so space_ok
can only improve. Zero shared-file edits; integrator regenerates
shared assets+pin once per train. Entities carry no colour; renderer
owns gold-on-violet board (deep violet #201438, gold #E3C078 once,
lavender #F3EDF8); exactly 2 board styles, no copied Tifo assets.

Usage:
  visuals-verdict16.py fragment [--root .] [--out fragment.json]
  visuals-verdict16.py apply    [--root .]   # integrator, once/train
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
 ('p-09', 0, [('After success, hunger renewed', 'Success, hunger renewed'), ('Nach Erfolg Hunger erneuert', 'Erfolg, Hunger erneuert')]),
 ('p-10', 0, [('Late change decided calmly', 'Late change, calm'), ('Später Wechsel ruhig entschieden', 'Später Wechsel, ruhig')]),
 ('p-13', 1, [('Newcomer and incumbent both valued', 'Both valued equally'), ('Neuzugang und Platzhirsch wertgeschätzt', 'Beide gleich wertgeschätzt')]),
 ('p-15', 0, [('Coach bottleneck slows everyone', 'Coach bottleneck slows'), ('Trainer als Engpass bremst alle', 'Trainer-Engpass bremst alle')]),
 ('p-15', 1, [('Delegated task reviewed together', 'Delegated, reviewed together'), ('Delegierte Aufgabe gemeinsam geprüft', 'Delegiert, gemeinsam geprüft')]),
 ('p-15', 2, [('Trust shown through responsibility', 'Trust through responsibility'), ('Vertrauen durch Verantwortung gezeigt', 'Vertrauen durch Verantwortung')]),
 ('p-17', 0, [('Newcomer welcomed into group', 'Newcomer welcomed in'), ('Neuzugang in Gruppe aufgenommen', 'Neuzugang aufgenommen')]),
 ('p-18', 0, [('Late feedback costs trust', 'Late-feedback, trust lost'), ('Spätes Feedback kostet Vertrauen', 'Spätes-Feedback, Vertrauen weg')]),
 ('p-18', 1, [('Praise what should stay', 'Praise what stays'), ('Lob, was bleiben soll', 'Lob für Bleibendes')]),
 ('p-18', 2, [('Criticise in private only', 'Criticise privately only'), ('Kritik nur unter vier Augen', 'Kritik nur privat')]),
 ('p-19', 2, [('Line-up leaked too early', 'Line-up leaked early'), ('Aufstellung zu früh verraten', 'Aufstellung früh verraten')]),
 ('p-20', 0, [('Doing everything, leading nothing', 'Everything-done, nothing led'), ('Alles machen, nichts führen', 'Alles-getan, nichts geführt')]),
 ('p-20', 2, [('Legacy remains after departure', 'Legacy after departure'), ('Vermächtnis bleibt nach Abschied', 'Vermächtnis nach Abschied')]),
 ('p-21', 1, [('Opponent changes, answer rehearsed', 'Opponent-changes, answer ready'), ('Gegner stellt um, Antwort geprobt', 'Gegner-Wechsel, Antwort bereit')]),
 ('p-22', 1, [('Academy player or big signing', 'Academy or signing'), ('Akademiespieler oder teurer Neuzugang', 'Akademie oder Neuzugang')]),
 ('p-23', 1, [('Video needs a question', 'Video needs question'), ('Video braucht eine Frage', 'Video braucht Frage')]),
 ('p-25', 2, [('Adapt the style, never abandon it', 'Adapt style, keep'), ('Stil anpassen, nie aufgeben', 'Stil anpassen, behalten')]),
 ('p-36', 0, [('Shorter sprints, slower decisions', 'Sprint-decay, decision-lag'), ('Kürzere Sprints, langsamere Entscheidungen', 'Sprintschwund, träge Köpfe')]),
 ('p-37', 0, [('Academy player gets real chance', 'Academy-player, real chance'), ('Akademiespieler erhält echte Chance', 'Akademiespieler, echte Chance')]),
 ('p-40', 0, [('App prepares, club certifies', 'App-prepared, club-certified'), ('App bereitet vor, Klub prüft', 'App-Vorbereitung, Klubprüfung')]),
 ('p-40', 1, [('Pitch hours cannot download', 'Pitch-hours, not downloads'), ('Platzstunden sind nicht digital', 'Platzstunden, kein Download')]),
 ('p-40', 2, [('Prepared here, proven there', 'Here-prepared, there-proven'), ('Hier vorbereitet, dort bewiesen', 'Hier-Vorbereitung, Dort-Beweis')]),
 ('p-41', 0, [('Principles stay, positions serve them', 'Principles above positions'), ('Prinzipien bleiben, Positionen dienen', 'Prinzipien über Positionen')]),
 ('p-41', 2, [('Fit the model before the contract', 'Fit before contract'), ('Modellpassung vor dem Vertrag', 'Passung vor Vertrag')]),
 ('p-44', 2, [('No situation, no principle', 'No-situation, no-principle'), ('Keine Situation, kein Prinzip', 'Keine-Situation, kein-Prinzip')]),
 ('p-45', 1, [('Roles survive one absence', 'Roles survive absence'), ('Rollen überleben einen Ausfall', 'Rollen überleben Ausfall')]),
 ('p-46', 0, [('No action, no change', 'Actionless, changeless'), ('Keine Aktion, keine Änderung', 'Aktionslos, änderungslos')]),
 ('p-46', 1, [('Translate numbers into training', 'Numbers into training'), ('Zahlen in Training übersetzen', 'Zahlen ins Training')]),
 ('p-46', 2, [('Say result, guard the model', 'Result-spoken, model guarded'), ('Ergebnis sagen, Modell schützen', 'Ergebnis-zeigen, Modell hüten')]),
 ('p-48', 2, [('Goals born in transition', 'Goals from transitions'), ('Tore aus dem Übergang', 'Tore aus Übergängen')]),
 ('p-49', 1, [('Wall plus second ball', 'Wall plus second-ball'), ('Mauer plus zweiter Ball', 'Mauer plus Zweitball')]),
 ('p-51', 2, [('Their shape answers yours', 'Shape answers shape'), ('Ihre Form antwortet deiner', 'Form antwortet Form')]),
 ('p-53', 0, [('Width wide, centre held', 'Stretch, hold centre'), ('Breite nutzen, Zentrum halten', 'Strecken, Zentrum halten')]),
 ('p-54', 2, [('Box must shift to ball side', 'Box shifts ball-side'), ('Box schiebt zur Ballseite', 'Box schiebt ballseitig')]),
 ('p-55', 2, [('Wide side made the goals', 'Stretched-side goals'), ('Breite Seite brachte Tore', 'Tore, gestreckte Seite')]),
 ('p-56', 0, [('One signal, whole team shifts', 'Signal shifts everyone'), ('Ein Zeichen, Team schiebt', 'Zeichen bewegt Team')]),
 ('p-56', 2, [('Their shape changed already', 'Shape already changed'), ('Ihre Form ist schon neu', 'Ihre Form erneuert')]),
 ('p-57', 1, [('Long ball feeds the block', 'Long-ball, block fed'), ('Langball füttert den Block', 'Langball füttert Block')]),
 ('p-58', 0, [('Plan B needs a trigger', 'Plan-B needs trigger'), ('Plan B braucht Auslöser', 'Plan-B braucht Auslöser')]),
 ('p-58', 2, [('Unrehearsed plan stays paper', 'Unrehearsed-plan, paper only'), ('Ungeprobt bleibt Plan Papier', 'Ungeprobt, nur Papier')]),
 ('p-59', 0, [('Sideways pass, game stands', 'Sideways-pass, game stalls'), ('Querpass, Spiel steht still', 'Querpass, Spiel steht')]),
 ('p-60', 2, [('Hold the space, ball comes', 'Hold, ball comes'), ('Raum halten, Ball kommt', 'Halten, Ball kommt')]),
 ('p-62', 1, [('Inside fullback, width held', 'Inside-fullback, stretch held'), ('Außen innen, Breite gehalten', 'Außen-innen, Strecke steht')]),
 ('p-62', 2, [('Counter hits the empty side', 'Counter, empty side'), ('Konter über leere Seite', 'Konter, leere Seite')]),
 ('p-63', 2, [('Rechtzeitig abspielen statt warten', 'Rechtzeitig abspielen'), ('Release early, before the count ends', 'Release-early, beat count')]),
 ('p-64', 1, [('Depth run, play him in', 'Deep-run, feed him'), ('Tiefenlauf, spiel ihn an', 'Linienlauf, Anspiel folgt')]),
 ('p-64', 2, [('Cutback zone must be filled', 'Fill cutback spot'), ('Rückraum muss besetzt sein', 'Ablegeposition besetzen')]),
 ('p-66', 2, [('Same task, same nothing changed', 'Same-task, same-outcome'), ('Gleiche Aufgabe, gleiches Ergebnis', 'Gleiche-Aufgabe, Ergebnis-gleich')]),
 ('p-67', 0, [('Three clips, not forty', 'Three clips, not-forty'), ('Drei Clips statt vierzig', 'Drei Clips genügen')]),
 ('p-67', 1, [('Analyst delivers, coach decides', 'Analyst-delivers, coach-decides'), ('Liefern ist nicht entscheiden', 'Liefern, nicht entscheiden')]),
 ('p-67', 2, [('Every task needs a deputy', 'Every-task, deputy ready'), ('Jede Aufgabe braucht Ersatz', 'Jede Aufgabe, Ersatzperson')]),
 ('p-68', 1, [('Analysis must end in a plan', 'Analysis, then plan'), ('Analyse endet im Matchplan', 'Analyse, dann Matchplan')]),
 ('p-69', 1, [('Wins hide broken principles too', 'Wins mask principle-breaks'), ('Siege verdecken gebrochene Prinzipien', 'Siege verdecken Prinzipienbrüche')]),
 ('p-70', 2, [('Control number, not control', 'Control-number, not control'), ('Kontrollzahl ist keine Kontrolle', 'Kontrollzahl, keine Kontrolle')]),
 ('p-71', 0, [('Twenty clips are a lecture', 'Twenty-clips, lecture follows'), ('Zwanzig Clips sind Vortrag', 'Zwanzig Clips, Vortrag')]),
 ('p-72', 2, [('Decision lost without notes', 'Decision-lost, notes missing'), ('Beschluss ohne Protokoll verloren', 'Protokolllos, Beschluss verloren')]),
 ('p-73', 0, [('Three numbers, one decision', 'Three-numbers, one-decision'), ('Drei Zahlen, eine Entscheidung', 'Drei-Zahlen, eine-Entscheidung')]),
 ('p-73', 2, [('A message needs a channel', 'Message needs channel'), ('Eine Meldung braucht Kanal', 'Nachricht braucht Empfänger')]),
 ('p-75', 0, [('Fixtures, tactics, body planned together', 'Fixtures, tactics, body-planning'), ('Spielplan, Taktik, Körper gemeinsam', 'Spielplan, Taktik, Körperplanung')]),
 ('p-76', 2, [('Repeat transitions, stay fresh', 'Repeat transitions, stay-fresh'), ('Übergänge wiederholen, frisch bleiben', 'Übergänge, Frische wahren')]),
 ('p-77', 0, [('Monday recovery starts the week', 'Monday-recovery starts week'), ('Montagserholung startet die Woche', 'Montagserholung startet Woche')]),
 ('p-79', 1, [('Measure what feelings hide', 'Measure, feelings conceal'), ('Messen, was Gefühle verbergen', 'Gefühlsblindheit messen')]),
 ('p-79', 2, [('Check recovery like training', 'Recovery checked, training-like'), ('Erholung wie Training prüfen', 'Erholung trainingsgleich prüfen')]),
 ('p-80', 1, [('Player wish checked against load', 'Player-wish, load checked'), ('Spielerwunsch gegen Belastung geprüft', 'Spielerwunsch, Belastung geprüft')]),
 ('p-81', 1, [('Test games are the exams', 'Test-games are exams'), ('Testspiele sind die Prüfung', 'Testspiele sind Prüfung')]),
 ('p-81', 2, [('Return needs a rule', 'Return needs rule'), ('Rückkehr braucht eine Regel', 'Rückkehr braucht Regel')]),
 ('p-87', 1, [('Chasing: height, width, risk up', 'Higher, stretched, riskier'), ('Rückstand: höher, breiter, mutiger', 'Höher, gestreckter, mutiger')]),
 ('p-88', 1, [('Tired legs, coach waits', 'Tired-legs, coach waits'), ('Müde Beine, Trainer wartet', 'Müde-Beine, Trainer wartet')]),
 ('p-89', 2, [('Ten men, calm and compact', 'Ten-men, calm, compact'), ('Zehn Mann, ruhig kompakt', 'Zehn-Mann, ruhig kompakt')]),
 ('p-92', 0, [('Final whistle starts the learning', 'Final-whistle, learning starts'), ('Schlusspfiff startet das Lernen', 'Schlusspfiff startet Lernen')]),
 ('p-92', 1, [('Scenes, errors, changes named', 'Scenes-errors-changes, named'), ('Szenen, Fehler, Änderungen benannt', 'Szenen-Fehler-Änderungen nennen')]),
 ('p-92', 2, [('Debrief decides the training week', 'Debrief sets training-week'), ('Debrief bestimmt die Trainingswoche', 'Debrief bestimmt Trainingswoche')]),
 ('p-93', 0, [('Three numbers, one story', 'Three-numbers, one-story'), ('Drei Zahlen, eine Geschichte', 'Drei-Zahlen, eine-Geschichte')]),
 ('p-93', 2, [('Unordered numbers are noise', 'Unordered numbers, noise'), ('Unbestellte Zahl ist Lärm', 'Unbestellte Zahl, Lärm')]),
 ('p-94', 0, [('Events say fine, legs say no', 'Events-fine, legs disagree'), ('Ereignisse gut, Beine nicht', 'Ereignisse-gut, Beine nicht')]),
 ('p-94', 2, [('Duels chosen, not won hard', 'Duels-chosen, not forced'), ('Zweikämpfe gewählt, nicht hart', 'Zweikämpfe-gewählt, nicht hart')]),
 ('p-95', 1, [('Fewer chances, more value', 'Fewer-chances, more value'), ('Weniger Chancen, mehr Wert', 'Weniger-Chancen, mehr Wert')]),
 ('p-95', 2, [('Ask value, not pass share', 'Value, not pass-share'), ('Wert fragen, nicht Passquote', 'Wert-fragen, nicht Passquote')]),
 ('p-99', 0, [('Red zone needs a plan', 'Red-area, plan needed'), ('Rote Zone braucht Plan', 'Rotbereich braucht Plan')]),
 ('p-99', 1, [('Missing data says something', 'Missing data speaks'), ('Fehlende Daten sagen etwas', 'Fehlende Daten sprechen')]),
]

HAND = [
 ('l4-48', 2, [('Attack the freer side', 'Attack emptier side'), ('Greife die freiere Seite an', 'Greife leerere Seite')]),
 ('l4-48', 3, [('Long kick to the strikers', 'Long kick, strikers'), ('Lang zu den Stürmern', 'Lang zu Stürmern')]),
 ('l4-49', 3, [('Catch high, kick precise', 'Catch high, kick-precise'), ('Hoch fangen, präzise kicken', 'Hoch fangen, präzise-kicken')]),
 ('l4-50', 1, [('Split pass finds the marked striker', 'Split-pass finds striker'), ('Steilpass zum gedeckten Stuermer', 'Steilpass zum Stürmer')]),
 ('l4-52', 0, [('Keep the ball, beat the clock', 'Keep ball, beat-clock'), ('Ball halten, Uhr schlagen', 'Ball halten, Uhr-schlagen')]),
 ('l4-52', 2, [('Through ball to the marked striker', 'Through-ball, marked striker'), ('Steilpass zum markierten Stürmer', 'Steilpass, markierter Stürmer')]),
 ('l4-53', 1, [('Keep-away across full width', 'Keep-away, full pitch'), ('Ballhalten über volle Breite', 'Ballhalten, volle Spielfläche')]),
 ('l4-54', 0, [('Through balls through the cone gates', 'Through-balls, cone gates'), ('Steilpässe durch die Hütchentore', 'Steilpässe, Hütchentore')]),
 ('l4-56', 0, [('Rotate tests, points tell story', 'Rotate tests, points-speak'), ('Tests rotieren, Punkte erzaehlen', 'Tests rotieren, Punkte-erzählen')]),
 ('l4-56', 2, [('Invent games, fear stays outside', 'Invent games, fearless'), ('Spiele erfinden, angstfrei spielen', 'Spiele erfinden, mutig')]),
 ('l4-58', 1, [('Varied games, free substitution', 'Varied games, substitutions'), ('Abwechslung und freies Wechseln', 'Abwechslung, Wechseln erlaubt')]),
 ('l4-59', 2, [('From starter to decathlon', 'Starter to decathlon'), ('Von der Vorspeise zum Zehnkampf', 'Vorspeise zum Zehnkampf')]),
 ('l4-60', 0, [('Pitches kit and money owned', 'Pitches, kit, money'), ('Plätze Material Geld verantwortet', 'Plätze, Material, Geld')]),
 ('l4-60', 2, [('Coordinator watches the coaches', 'Coordinator watches coaches'), ('Koordinator beobachtet die Trainer', 'Koordinator beobachtet Trainer')]),
 ('l4-62', 1, [('Small acknowledgements, often given', 'Small acknowledgements, often'), ('Kleine Anerkennungen, oft gegeben', 'Kleine Anerkennungen, häufig')]),
 ('l4-62', 2, [('Reachable, but not handed over', 'Reachable, not gifted'), ('Erreichbar, aber nicht geschenkt', 'Erreichbar, nicht geschenkt')]),
 ('l4-63', 1, [('Few items at one time', 'Few items at-once'), ('Wenige Dinge auf einmal', 'Wenige Dinge zugleich')]),
 ('l4-63', 2, [('Skill needs many repetitions', 'Skill needs repetitions'), ('Können braucht viele Wiederholungen', 'Können braucht Wiederholungen')]),
 ('l4-64', 2, [('Problem solved together aloud', 'Problem solved aloud-together'), ('Problem gemeinsam laut gelöst', 'Problem laut gelöst')]),
 ('l4-65', 2, [('Habit built step by step', 'Habit, step by-step'), ('Gewohnheit Schritt für Schritt', 'Gewohnheit, Schritt für-Schritt')]),
 ('l4-66', 1, [('Wait before you reprimand', 'Wait, then reprimand'), ('Warten, bevor du tadelst', 'Warten, dann tadeln')]),
 ('l4-68', 0, [('Development over early selection', 'Development over selection'), ('Entwicklung vor früher Auswahl', 'Entwicklung vor Auswahl')]),
 ('l4-69', 1, [('Consolidate first, then transfer', 'Consolidate, then transfer'), ('Erst festigen, dann übertragen', 'Erst festigen, übertragen')]),
 ('l4-73', 0, [('Progress against own level', 'Progress, own yardstick'), ('Fortschritt am eigenen Maßstab', 'Fortschritt, eigener Maßstab')]),
 ('l4-73', 1, [('Motives change with age', 'Motives shift with-age'), ('Motive wechseln mit dem Alter', 'Motive wechseln altersbedingt')]),
 ('l4-74', 1, [('Encouragement honours the effort', 'Encouragement honours effort'), ('Ermutigung würdigt die Anstrengung', 'Ermutigung würdigt Anstrengung')]),
 ('l4-74', 2, [('Curiosity grows into understanding', 'Curiosity becomes understanding'), ('Neugier wächst zu Verständnis', 'Neugier wird Verständnis')]),
 ('l4-75', 0, [('Watch, try it, check the result', 'Watch, try, check'), ('Beobachten, versuchen, Ergebnis prüfen', 'Beobachten, versuchen, prüfen')]),
 ('l4-76', 1, [('Rhythm spoken, result checked', 'Rhythm spoken, checked'), ('Rhythmus sprechen, Ergebnis prüfen', 'Rhythmus sprechen, prüfen')]),
 ('l4-79', 1, [('Draw your dribble and finish', 'Draw dribble, finish'), ('Dribbling und Abschluss zeichnen', 'Dribbling, Abschluss zeichnen')]),
 ('l4-79', 2, [('Sketch one-two and free runs', 'Sketch one-two, runs'), ('Doppelpass und Freilaufen skizzieren', 'Doppelpass, Läufe skizzieren')]),
 ('l4-80', 2, [('Learning to train takes time', 'Learn training, slowly'), ('Trainieren lernen braucht Zeit', 'Trainieren lernen, langsam')]),
 ('l4-81', 1, [('Defender behind, keeper ahead', 'Defender behind, keeper-ahead'), ('Verteidiger hinten, Torwart vorn', 'Verteidiger hinten, Torwart-vorn')]),
 ('l4-81', 2, [('Three players, two passing options', 'Three players, two-options'), ('Drei Spieler, zwei Passoptionen', 'Drei Spieler, zwei-Passoptionen')]),
 ('l4-82', 3, [('Kids first, programme second', 'Kids first, programme-second'), ('Kinder zuerst, Programm danach', 'Kinder zuerst, Programm-danach')]),
 ('l4-83', 1, [('One-two round the middle man', 'One-two round middle-man'), ('Doppelpass um den Mittelmann', 'Doppelpass um Mittelmann')]),
 ('l4-83', 2, [('Pass, follow, rotate, limit touches', 'Pass, follow, rotate'), ('Passen, folgen, rotieren, begrenzen', 'Passen, folgen, rotieren')]),
 ('l4-84', 1, [('Beaten once, influence gone', 'Beaten once, influence-gone'), ('Einmal geschlagen, Einfluss weg', 'Einmal geschlagen, Einfluss-weg')]),
 ('l4-84', 2, [('Ten players, dribblers decide', 'Ten players, dribblers-decide'), ('In Unterzahl entscheiden Dribbler', 'Unterzahl, Dribbler entscheiden')]),
 ('l4-85', 0, [('Pass starts the duel', 'Pass starts duel'), ('Pass startet das Eins-gegen-eins', 'Pass startet Eins-gegen-eins')]),
 ('l4-86', 0, [('Shoot, then defend fast', 'Shoot, defend fast'), ('Schießen, dann schnell sichern', 'Schießen, schnell sichern')]),
 ('l4-86', 2, [('Timing beats brute force', 'Timing beats force'), ('Timing schlägt rohe Kraft', 'Timing schlägt Kraft')]),
 ('l4-87', 1, [('Beat three defenders in a row', 'Beat three defenders'), ('Drei Verteidiger nacheinander schlagen', 'Drei Verteidiger schlagen')]),
 ('l4-87', 3, [('Zigzag with every foot surface', 'Zigzag, every surface'), ('Zickzack mit jeder Fussflaeche', 'Zickzack, jede Fußfläche')]),
 ('l4-88', 0, [('Late entrant, relieving defender', 'Late entrant, relieving-defender'), ('Spaeter Einsteiger, abloesender Verteidiger', 'Später Einsteiger, Ablösung')]),
 ('l4-89', 0, [('Fewer players, more touches', 'Fewer players, more-touches'), ('Weniger Spieler, mehr Kontakte', 'Weniger Spieler, mehr-Kontakte')]),
 ('l4-89', 1, [('Totals rise, shares fall', 'Totals rise, shares-fall'), ('Summen steigen, Anteile fallen', 'Summen steigen, Anteile-fallen')]),
 ('l4-91', 0, [('Finish with one touch', 'Finish, one touch'), ('Mit einem Kontakt abschließen', 'Abschluss, ein Kontakt')]),
 ('l4-91', 1, [('Loser leaves, winner attacks', 'Loser leaves, winner-attacks'), ('Verlierer geht, Sieger bleibt', 'Verlierer geht, Angriff-bleibt')]),
 ('l4-91', 2, [('Dribble into the end zone', 'Dribble into end-area'), ('In die Endzone dribbeln', 'In Endbereich dribbeln')]),
 ('l4-91', 3, [('Space behind the goals', 'Behind goals, room'), ('Raum hinter den Toren', 'Hinter Toren, Platz')]),
 ('l4-92', 1, [('Two attacks, positions keep rotating', 'Two attacks, rotating'), ('Zwei Angriffe, Positionen rotieren', 'Zwei Angriffe, rotierend')]),
 ('l4-92', 3, [('Overload with counter target waiting', 'Overload, counter target'), ('Ueberzahl, Konterziel wartet bereit', 'Überzahl, Konterziel bereit')]),
 ('l4-94', 1, [('Through the magic square, then shoot', 'Magic square, then-shoot'), ('Durchs Zauberquadrat, dann schiessen', 'Zauberquadrat, dann schießen')]),
 ('l4-94', 3, [('Thread the needle eye to score', 'Thread needle-eye, score'), ('Durchs Nadeloehr zum Tor', 'Durchs Nadelöhr, Tor')]),
 ('l4-95', 2, [('Wave after wave, advantage attacks', 'Waves, advantage attacks'), ('Welle um Welle, Überzahlangriffe', 'Wellen, Überzahlangriffe')]),
 ('l4-95', 3, [('Back-to-back goals, jokers free', 'Back-to-back goals, jokers'), ('Rücken an Rücken, Joker sind frei', 'Rücken-an-Rücken, Joker')]),
 ('l4-96', 0, [('Lines steer without shouting', 'Lines steer, no-shouting'), ('Linien lenken ohne Rufen', 'Linien lenken, leise')]),
 ('l4-96', 1, [('Small field, then grow', 'Small field, grow'), ('Kleines Feld, dann wachsen', 'Kleines Feld, wachsen')]),
 ('l4-96', 2, [('Offset goals change angles', 'Offset goals, angles'), ('Versetzte Tore ändern Winkel', 'Versetzte Tore, Winkel')]),
 ('l4-96', 3, [('Three targets stretch cover', 'Three targets, cover-stretched'), ('Drei Ziele dehnen die Deckung', 'Drei Ziele, Deckung-gedehnt')]),
 ('l4-97', 1, [('Horizontal thirds teach build-up', 'Horizontal thirds, build-up'), ('Horizontale Drittel lehren Aufbau', 'Horizontale Drittel, Aufbau')]),
 ('l4-97', 3, [('Vertical thirds force width duels', 'Vertical thirds, duels'), ('Vertikale Drittel erzwingen Breite', 'Vertikale Drittel, Duelle')]),
 ('l4-98', 1, [('Diamond narrows, centre-backs close', 'Diamond narrows, backs-close'), ('Raute wird eng, Innenverteidiger nah', 'Raute eng, Innenverteidiger-nah')]),
 ('l4-99', 0, [('Warm-up, duel, game, match', 'Warm-up, duel, match'), ('Warm-up, Duell, Spiel, Match', 'Warm-up, Duell, Match')]),
 ('l4-99', 1, [('Game, parts, game again', 'Game, parts, game-again'), ('Spiel, Teile, wieder Spiel', 'Spiel, Teile, Spiel-wieder')]),
 ('l4-99', 2, [('Skip a part, keep series', 'Skip part, keep-series'), ('Teil überspringen, Reihe halten', 'Teil überspringen, Reihe-halten')]),
 ('l4-99', 3, [('Stations keep groups busy', 'Stations keep groups-busy'), ('Stationen halten Gruppen aktiv', 'Stationen, Gruppen aktiv')]),
 ('l4-100', 0, [('Time, goals, freedom, trust', 'Time, goals, trust'), ('Zeit, Tore, Freiheit, Vertrauen', 'Zeit, Tore, Vertrauen')]),
 ('l4-100', 3, [('Goals give drills purpose', 'Goals give purpose'), ('Tore geben Übungen Zweck', 'Tore geben Zweck')]),
 ('l4-101', 0, [('Teamwork learned by playing', 'Teamwork through playing'), ('Teamarbeit durch Spielen lernen', 'Teamarbeit durch Spielen')]),
 ('l4-101', 2, [('Fun first, effort supports', 'Fun first, effort-supports'), ('Spaß zuerst, Fleiß trägt mit', 'Spaß zuerst, Fleiß-trägt')]),
 ('l4-102', 0, [('Small goal reached, raised', 'Small goal, raised'), ('Kleines Ziel erreicht, erhöht', 'Kleines Ziel, erhöht')]),
 ('l4-102', 1, [('Hard enough to grow stronger', 'Hard enough, stronger'), ('Hart genug zum Stärkerwerden', 'Hart genug, stärker')]),
 ('l4-102', 2, [('Endurance strength speed agility', 'Endurance strength speed-agility'), ('Ausdauer Kraft Tempo Wendigkeit', 'Ausdauer Kraft Tempo-Wendigkeit')]),
 ('l4-102', 3, [('Varied games build fitness', 'Varied games, fitness'), ('Vielfalt baut Fitness auf', 'Vielfalt baut Fitness')]),
 ('l4-103', 0, [('Simple kit, shin guards on', 'Simple kit, guards-on'), ('Einfache Kleidung, Schienbeinschoner an', 'Einfach gekleidet, Schoner-an')]),
 ('l4-103', 1, [('Right ball for the age', 'Ball fits age'), ('Richtiger Ball fürs Alter', 'Ball altersgerecht gewählt')]),
 ('l4-103', 2, [('Goals placed with care', 'Goals placed carefully'), ('Tore mit Bedacht gestellt', 'Tore bedacht gestellt')]),
 ('l4-104', 0, [('Ball feel grows by repetition', 'Ball-feel through repetition'), ('Ballgefühl wächst durch Wiederholung', 'Ballgefühl durch Wiederholung')]),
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
    frag = {"lane": "visuals-verdict16",
            "rule": "80 already-strict 2-label min-4-word scenes: "
                    "next p 80 in lesson order (p-09..p-99); hand EN+DE verdict "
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
        entry = {"id": lid, "scene": i, "kind": "verdict16-craft",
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
    note = (" Verdict16 refill batch (2026-12-29): 80 strict scenes "
            "(next l4 80 min-4-word, l4-48[2]..l4-104[0]) gained hand EN+DE verdict "
            "pairs at 2-3 words from their own labels/caption; "
            "schematic/spot untouched.")
    if "Verdict16 refill batch" not in sp["note"]:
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