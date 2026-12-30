#!/usr/bin/env python3
"""Wire-all W1 (2026-12-24): merge laneA-uefa + laneB-tactical + fixall
lane6 glossary41/graded-artefacts into canonical content/*.json with full
EN+DE parity. Structure/standard only from the benchmark courses; every
wording is Trequo-authored (translations added here where a source lane
carried one language only; native DE review 0).

Usage: build-premium-pathways.py <laneA/content> <laneB/content> <lane6/content> <out content dir>
The merged content/*.json are the canonical repo files; this script is the
reproducible record of how they were built from the lane sources.
"""
import json, os, re, sys

def load(p):
    with open(p, encoding="utf-8") as f: return json.load(f)

def bi(en, de): return {"en": en, "de": de}

# --- EN definitions for glossary41 (source definitions are DE) -------------
GLOSS_EN = {
 "Pressing": "Organised defending forwards: the nearest player pressures the ball carrier while team-mates close passing lanes — the aim is a forced error or a pass into a prepared zone, not mere chasing.",
 "Gegenpressing": "Immediate pressing in the first seconds after losing the ball, while the opponent is still disorganised; if it fails, the team falls back into its defensive shape.",
 "Restverteidigung": "The cover behind the ball during your own attack: players positioned so that losing the ball does not immediately become a counter-attack.",
 "Halbraum": "The vertical corridor between centre and wing; receiving there lets a player play inwards or outwards and forces defenders to decide.",
 "Spielmodell": "A team's written principles for attack, defence and both transition moments — the standard training and match observation are aligned to.",
 "Spielprinzip": "A recurring rule of action (e.g. 'after winning the ball, look for depth first') that holds regardless of formation and opponent and can be trained.",
 "Umschalten": "The moment possession changes, in both directions; the first seconds decide whether a regain becomes an attack and a loss does not become a goal against.",
 "Spielform": "A training form with opponents, direction and goals that recreates a game problem at smaller scale instead of practising technique in isolation.",
 "Periodisierung": "The planned distribution of load and recovery across weeks and season phases, so performance is available on match day rather than by chance.",
 "Belastungssteuerung": "Measuring and adjusting training and match load (duration, intensity, density) against individual capacity, to produce adaptation instead of overload.",
 "Regeneration": "All measures and periods in which body and mind process the load — sleep, nutrition, rest and active recovery belong to it.",
 "Safeguarding": "Protecting children and young people from abuse, neglect and boundary violations; it includes codes of conduct, reporting routes and a culture where concerns are spoken aloud.",
 "Portfolio": "A collection of real evidence of work (sessions, observations, reflections) that proves ability instead of claiming it — the core of licence assessment.",
 "Reflexion": "Structured thinking about your own actions: what was planned, what happened, what do I change — written and prompt, not a gut feeling weeks later.",
 "Feedback": "A response that names an observable behaviour, explains its effect and offers a next step; praise without information is not feedback.",
 "Trainingszyklus": "A sequence of sessions over several weeks that builds, checks and closes one objective instead of planning every session in isolation.",
 "Videoanalyse": "Systematically evaluating match footage: select scenes, code them against fixed questions, and derive a decision for training or the match plan.",
 "Scouting": "Planned observation and assessment of players or opponents against criteria fixed in advance, documented in a report rather than from memory.",
 "Formation": "A team's basic shape (e.g. 4-3-3); it describes starting positions, not the game model — the same formation can play completely differently.",
 "Abseits": "The rule that a player may not receive the ball if, when it is played, they are nearer the opponents' goal line than the ball and the second-last opponent (with exceptions, e.g. goal kick).",
 "Standardsituation": "Dead-ball situations: corner, free kick, throw-in, goal kick, penalty — plannable situations with rehearsed routines in attack and defence.",
 "Torwartspiel": "Everything the goalkeeper contributes: shot-stopping, commanding the box, playing in build-up and communication — far more than saving shots.",
 "Kommunikation": "Exchanging information in the team: on the pitch (calls, gestures, body language), on the touchline and in conversation with players, parents and club.",
 "Führung": "Responsibility for direction, standards and people: making decisions, explaining them and carrying their consequences — including towards players who do not play.",
 "Individualisierung": "Adapting training and support to the individual player (age, maturity, strengths, work-ons) instead of treating everyone the same.",
 "Ernährung": "Eating and drinking as a performance factor: energy, fluids and timing around training and matches, age-appropriate and without diet cult.",
 "Schlaf": "The most important form of recovery; duration and regularity measurably influence learning, mood and injury risk.",
 "Gegneranalyse": "Planned dissection of the next opponent — strengths first, then weaknesses — from several matches, evidenced with scenes and numbers instead of one impression.",
 "Einzelspieleranalyse": "Evidenced assessment of one player in their role: actions with and without the ball, over several matches, against the position's demands rather than against team-mates.",
 "Expected Goals (xG)": "The estimated scoring probability of a shot from location, angle and creation; summed, xG shows chance quality, not finishing luck — one match stays a sample, not a verdict.",
 "PPDA": "How many passes the opponent may play in the attacking third before a defensive action comes; lower means more aggressive pressing — always read against game state and opponent strength.",
 "Field Tilt": "A team's share of ball actions in the attacking third versus the opponent; it measures territory, not danger — only meaningful together with chance quality.",
 "Stichprobe": "The set of observed events a claim stands on; small samples swing strongly, so every metric needs its count and an uncertainty range.",
 "Unsicherheit": "The range in which the true value plausibly lies; reporting only the point value claims an accuracy the data do not support.",
 "Perzentil": "A value's position in a comparison group: the 80th percentile means better than 80 percent of the group — without a named group the number is worthless.",
 "Trackingdaten": "Position data of all players over time; they show spaces and distances event data cannot see — but only as good as their capture and assignment.",
 "Aktionswert (xT/VAEP)": "Models that give every action a value according to how it changes the team's scoring probability; useful for comparison, not a law of nature.",
 "Datenanalyse": "The path from question through collection and checking to decision: question first, then data — collecting everything answers nothing and confuses volume with insight.",
 "Kohortenfehler": "Bias when the observed group is not the intended one — for example only players who made the academy; conclusions then hold only for that selection.",
 "Gegnerbereinigung": "Adjusting metrics for opponent strength and game state before comparing; raw values otherwise reward the easier fixture list.",
 "Post-Shot-xG": "Scoring probability after the shot, including placement; the difference to xG separates finishing quality from goalkeeping — in small samples only a tendency.",
}

# --- DE for laneB module outcomes/flows (source EN) ------------------------
MODULE_DE = {
 "tb-01": (["Eine Spielidee in einem Satz sagen, den ein Spieler wiederholen kann",
            "Identität, Prinzipien und Formation trennen",
            "Benennen, was das Modell sich weigert zu tun"],
           ["Festlegen: Schreib deine Spielidee in einem Satz, bevor du ein Beispiel liest",
            "Aufdecken: Prüfe sie an drei Spielmomenten — entscheidet sie etwas?",
            "Anwenden: Umschreiben, bis sie mindestens eine verlockende Option verbietet"]),
 "tb-02": (["Prinzipien nach Ebene und Phase sortieren",
            "Sub-Prinzipien als beobachtbare Verhaltensweisen schreiben",
            "Zwei Prinzipien auflösen, die sich widersprechen"],
           ["Festlegen: Ordne deine fünf Prinzipien danach, was einen schlechten Tag überlebt",
            "Aufdecken: Prüfe jedes auf beobachtbares Verhalten und Trade-off",
            "Anwenden: Baue den Hierarchie-Baum für eine Phase"]),
 "tb-03": (["Breite/Tiefe nutzen, um einen Block zu dehnen",
            "Den freien Spieler durch Struktur finden, nicht durch Glück",
            "Rotieren, ohne die Restverteidigung zu leeren"],
           ["Festlegen: Markiere am Board, wo der freie Spieler gegen ein 4-4-2 erscheinen soll",
            "Aufdecken: Vergleiche mit der Überzahl, die ihn geschaffen hat",
            "Anwenden: Entwirf die Rotation und ihre Absicherungsregel"]),
 "tb-04": (["Numerischen, positionellen und qualitativen Vorteil unterscheiden",
            "Druck anziehen, um die ferne Seite zu befreien",
            "Den Angriff mit Restverteidigung schützen"],
           ["Festlegen: Benenne den Vorteiltyp in drei Clips, bevor du das Ergebnis beschriftest",
            "Aufdecken: Wurde der Vorteil geschaffen oder durch einen Fehler geschenkt?",
            "Anwenden: Plane ein Anziehungsmuster und seinen Ausgang"]),
 "tb-05": (["Jedes Prinzip in ein Tag mit Definition verwandeln",
            "Intervalle und Einheitenabstände kodieren, nicht nur Ereignisse",
            "Die eigene Kodier-Reliabilität blind prüfen"],
           ["Festlegen: Definiere ein Tag so, dass ein zweiter Kodierer übereinstimmen würde",
            "Aufdecken: Kodiere dieselben 10 Minuten nach einer Woche blind erneut",
            "Anwenden: Tags nach Übereinstimmung behalten, zusammenführen oder streichen, nicht nach Gewohnheit"]),
 "tb-06": (["Spieler-, Einheiten- und Teamverhalten getrennt prüfen",
            "Die kleinste Ebene wählen, die das Problem erklärt",
            "Jedes Fundament mit einer Trainingsaufgabe verbinden"],
           ["Festlegen: Klassifiziere zehn wiederkehrende Situationen nach Ebene",
            "Aufdecken: Welche waren Einheitenprobleme, die als Einzelfehler gecoacht wurden?",
            "Anwenden: Schreibe eine Fundament-Karte pro Ebene, in deinen Worten"]),
 "tb-07": (["Aufgaben entwerfen, in denen das gewünschte Verhalten die leichte Lösung ist",
            "Raum, Zahlen, Regeln und Wertung bewusst verändern",
            "Komplexität steigern, ohne das Prinzip zu ändern"],
           ["Festlegen: Sage das Verhalten, das die Aufgabe wahrscheinlich machen muss",
            "Aufdecken: Zähle, wie oft es in 6 Minuten wirklich vorkam",
            "Anwenden: Ändere nur eine Bedingung und zähle erneut"]),
 "tb-08": (["Die Woche am Spieltag verankern, nicht am Wochentag",
            "Die dominante Belastung über die Tage alternieren",
            "Jeden Tag spezifisch zum Spielmodell halten"],
           ["Festlegen: Skizziere deine Woche, bevor du Belastungszahlen ansiehst",
            "Aufdecken: Prüfe die Alternation — gleiche Belastung zweimal hintereinander?",
            "Anwenden: Gib jedem Tag ein Prinzip und einen Belastungstyp"]),
 "tb-09": (["Die Woche komprimieren, ohne das volle Muster zu kopieren",
            "Entwicklungsminuten und Erholung in Jugendwochen schützen",
            "Nichtstartern einen echten Reiz geben, keine Reste"],
           ["Festlegen: Entscheide, was du in einer Drei-Spiele-Woche zuerst streichst",
            "Aufdecken: Was hat die Streichung das Spielmodell gekostet?",
            "Anwenden: Schreibe die Varianten mit 2 und 3 Einheiten"]),
 "tb-10": (["Aus dem eigenen Modell plus Gegnerbelegen vorbereiten",
            "Die Halbzeit auf wenige, entschiedene Botschaften begrenzen",
            "Vorhersagen nach dem Spiel prüfen"],
           ["Festlegen: Schreibe zwei Vorhersagen mit Falsifikatoren vor Anpfiff",
            "Aufdecken: Halbzeit — drei Zahlen, eine Szene, eine Änderung",
            "Anwenden: Das Post-Audit trennt Glück vom Modellversagen"]),
 "tb-11": (["Eine lebende Akte pro Spieler führen: Rolle, Belege, nächster Schritt",
            "Individuelle Arbeit mit Einheiten- und Teamprinzipien verbinden",
            "Im Rhythmus prüfen, nicht nach einem schlechten Spiel"],
           ["Festlegen: Schreibe den nächsten Schritt des Spielers als beobachtbares Verhalten",
            "Aufdecken: Stützen die Belege in der Akte ihn?",
            "Anwenden: Plane die Prüfung und die Aufgabe, die ihn trainiert"]),
 "tb-12": (["Modell, Woche, Aufgaben und Belege als ein Argument präsentieren",
            "Das stärkste Gegenargument ehrlich beantworten",
            "Grenzen benennen: Kader, Niveau, Zeit, Daten"],
           ["Festlegen: Schreibe den Einwand, der dein Modell am ehesten schlägt",
            "Aufdecken: Beantworte ihn mit Belegen, nicht mit Adjektiven",
            "Anwenden: Finales Verteidigungsdokument plus 4-Wochen-Tagebuch"]),
}
FLOW_DE = {"flow-build-model": "Baue dein Spielmodell",
           "flow-design-week": "Entwirf deine Musterwoche",
           "flow-observe": "Beobachte wie ein Analyst",
           "flow-positional": "Lehre Positionsspiel"}
TACT_ART_DE = {
 "game-model-defence": (["Spielidee in einem Satz", "Prinzipienhierarchie für alle Phasen",
                         "Was das Modell sich weigert", "Stärkstes Gegenargument und Antwort",
                         "Grenzen: Kader, Niveau, Zeit, Daten"],
                        ["Den Einwand zuerst festlegen", "Belege pro Phase präsentieren",
                         "Antworten, dann ein Prinzip überarbeiten"],
                        "Nächster Schritt: Verteidige das überarbeitete Modell in der nächsten Morphozyklus-Woche und protokolliere, was sich geändert hat."),
 "morphocycle-diary": (["Musterwoche am Spieltag verankert", "Tägliche Belastungs-Alternation",
                        "Geplante vs. tatsächliche Belastung", "Variante für Englische Woche/Jugend/Nichtstarter",
                        "Wöchentlicher Revisions-Eintrag"],
                       ["Woche vor Zahlen skizzieren", "Ist-Werte täglich protokollieren",
                        "Muster überarbeiten, Prinzip behalten"],
                       "Nächster Schritt: Wiederhole das Tagebuch in einer Englischen Woche und vergleiche die Alternation."),
 "observation-codebook": (["Tags aus eigenen Prinzipien abgeleitet", "Definition, Beispiel, Ausschluss pro Tag",
                           "Blinde Neu-Kodierung desselben Segments", "Übereinstimmungszählung und Tag-Entscheidungen",
                           "Grenze für Halbzeit-Botschaften"],
                          ["Definieren vor Kodieren", "Nach einer Woche blind erneut kodieren",
                           "Schwache Tags streichen oder zusammenführen"],
                          "Nächster Schritt: Wende das Codebuch auf den nächsten Gegner an und prüfe die Halbzeit-Botschaften."),
 "positional-task-lab": (["Ziel-Vorteil benannt", "Aufgabe mit Raum/Zahlen/Regeln/Wertung",
                          "Vorkommenszählung in 6 Minuten", "Eine Bedingung ändern und erneut zählen",
                          "Absicherungsregel der Restverteidigung"],
                         ["Verhalten zuerst benennen", "Zählen, nicht nach Eindruck urteilen",
                          "Nur eine Bedingung ändern"],
                         "Nächster Schritt: Übertrage die gezählte Aufgabe in die Musterwoche und zähle im Spiel erneut."),
 "fundamentals-audit": (["Zehn wiederkehrende Situationen nach Ebene klassifiziert", "Eine Fundament-Karte pro Ebene",
                         "Nächster Schritt in der Spielerakte pro Rolle", "Aufgaben-Link pro Fundament",
                         "Prüf-Rhythmus"],
                        ["Klassifizieren vor Coachen", "Die kleinste erklärende Ebene gewinnt",
                         "Die Prüfung terminieren"],
                        "Nächster Schritt: Prüfe die Fundament-Karten nach vier Wochen gegen neue Situationen."),
}
TACT_ART_NEXT_EN = {
 "game-model-defence": "Next step: defend the revised model through the next morphocycle week and log what changed.",
 "morphocycle-diary": "Next step: repeat the diary in a congested week and compare the alternation.",
 "observation-codebook": "Next step: apply the codebook to the next opponent and audit the half-time messages.",
 "positional-task-lab": "Next step: carry the counted task into the pattern week and re-count in the match.",
 "fundamentals-audit": "Next step: re-check the fundamental cards against new situations after four weeks.",
}
CEILING_TACT_DE = "Selbstbewertet in Trequo; kein menschlicher Mentor, keine Akkreditierung und keine Schul-Zertifizierung werden behauptet."
SCALE_TACT_DE = "0–10 pro Achse, selbstbewertet gegen beobachtbare Deskriptoren in der Vorlage"

# --- graded artefacts (lane6): EN fills + DE rubric/feedback fills ---------
GRADED_EN = {
 "opposition-report": ("Opposition report: before, during and after the match",
   ["Strengths first: three evidenced opponent strengths with scenes and counts from at least two matches, then two weaknesses with the mechanism behind them.",
    "Commit the prediction: how will the opponent react to our plan? In writing, before the match, with a falsification check.",
    "Half-time: only three numbers and one scene; name one adjustment and what it costs (trade-off).",
    "Audit: prediction against reality, hits and misses separated, one change for the training week."],
   ["1-page pre-report (strengths, weaknesses, plan, prediction)", "Half-time note (3 numbers, 1 scene, 1 adjustment)",
    "Post-audit (prediction vs reality, misses, training consequence)"],
   "Unlocks after a-06 + a-36; counts as portfolio evidence toward the A capstone opposition component.",
   "Next step: run the same report on the next opponent and compare prediction quality."),
 "individual-unit-analysis": ("Individual and unit analysis: evidence for player and line",
   ["Role demand first: what must this position deliver in our model — only then the player against it.",
    "At least three matches: actions with and without the ball counted, percentiles only with a named comparison group, sample stated.",
    "The unit (e.g. back line, midfield) as a system: distances, shared triggers, what the unit takes off or loads onto the individual.",
    "One development objective, one training form, one re-test date with the same counting method.",
    "Re-test against the baseline; claim change only if it exceeds the sample's uncertainty."],
   ["Role profile (1 paragraph)", "Evidence table (3+ matches, counts, comparison group)", "Unit reading",
    "Development objective + training form + re-test"],
   "Counts as portfolio evidence toward the Pro development-case component; safeguarding: youth reports stay developmental, never selection verdicts from one sample.",
   "Next step: re-test on the agreed date with identical counting and update the player file."),
 "stats-ladder": ("Statistics ladder: from number to decision",
   ["Describe one metric correctly: definition, count, period — without interpretation.",
    "State the uncertainty range and say which differences it cannot decide.",
    "Apply opponent and game-state adjustment, or justify why it is missing here.",
    "Derive one decision from the number, with the observation that would overturn it."],
   ["Metric + definition + count", "Uncertainty in one sentence", "Adjustment / justification",
    "Decision + overturning observation"],
   "Prerequisite artefact before opposition/individual reports are graded above Developing.",
   "Next step: climb the ladder on the metric your next match plan depends on."),
 "coding-template": ("Coding template: build and test your own category system",
   ["Define categories with inclusion and exclusion rules, one example and one counter-example each.",
    "Code one match; every category with a timestamp, no category without an evidence scene.",
    "Re-code the same half after 48 hours; count agreement and repair disagreements in the definition, not in the result.",
    "Derive one training decision from the coding and name its falsification."],
   ["Category book (definition, example, counter-example)", "Coding table with timestamps",
    "Reliability check (agreement in %)", "Training consequence"],
   "Counts toward Analyse-hub guided completion; templates are reusable in Match Study tagging.",
   "Next step: reuse the template in Match Study tagging on the next match."),
 "capstone-graded": ("Capstone: question, evidence, intervention, evaluation",
   ["A testable question from your own game model, with a baseline count before any intervention.",
    "One intervention (training, plan or structure) over at least three weeks, changes logged.",
    "Same counting method afterwards; read the effect against uncertainty and opponent strength, name the misses.",
    "Defence in five questions: why this question, why this counting, what would have refuted you, what do you change, what stays open."],
   ["Question + baseline", "Intervention log (3+ weeks)", "Evaluation with uncertainty", "Defence (5 answers)"],
   "Sits on the CapstoneProtocol unlock (transfer + proficient share); submission completeness there, graded quality here — still not a licence or human-assessor sign-off.",
   "Next step: defend the revised model in the tactical pathway and start the next question."),
}
GRADED_NEXT_DE = {
 "opposition-report": "Nächster Schritt: Denselben Bericht beim nächsten Gegner laufen lassen und die Vorhersagequalität vergleichen.",
 "individual-unit-analysis": "Nächster Schritt: Zum vereinbarten Termin mit identischer Zählweise erneut testen und die Spielerakte aktualisieren.",
 "stats-ladder": "Nächster Schritt: Die Leiter an der Kennzahl erklimmen, von der dein nächster Matchplan abhängt.",
 "coding-template": "Nächster Schritt: Die Vorlage im Match-Study-Tagging beim nächsten Spiel wiederverwenden.",
 "capstone-graded": "Nächster Schritt: Das überarbeitete Modell im taktischen Pfad verteidigen und die nächste Frage starten.",
}
AXIS_DE = {
 "observation": "Nur protokollierte Ereignisse: Minute, Seite, Zone, Zählung; keine Ursache in der Beobachtung behauptet.",
 "interpretation": "Eine Behauptung an der Beobachtung, als Lesart mit Mechanismus und Trade-off formuliert.",
 "falsification": "Ein konkretes Beobachtbares, das die Lesart als falsch zeigen würde, nach dem Ereignis geprüft.",
 "principle": "Das gemeinte Prinzip benannt, mit der konkreten Handlung, die es als Nächstes erzeugt.",
}
LEVELS_DE = {
 "developing": "Belege benannt, aber dünn, aus einem Spiel oder ungezählt; die Behauptung überläuft die Stichprobe.",
 "proficient": "Gezählte Belege über eine benannte Stichprobe, Mechanismus und Trade-off benannt, Falsifikations-Check wirklich gelaufen.",
 "master": "Vorhersage vor dem Ereignis gemacht, dagegen geprüft, Fehlschlüsse erklärt und der nächste Plan ihretwegen geändert.",
}
FEEDBACK_DE = ["Gegen die Rubrik selbst bewerten, bevor ein Modell oder Daten-Reveal geöffnet wird (Festlegen vor Aufdecken).",
 "Coach-K-/Rubrik-Scorer-Feedback ist eine KI-Schätzung zum geschriebenen Artefakt und als solche gekennzeichnet.",
 "Menschliche Mentor-/Assessor-Prüfung ist die Decke, die dies nicht vortäuschen kann: keine Akkreditierung, keine beobachtete Praxis-Abnahme."]
HONESTY_EN = "Preparation evidence for the portfolio; Trequo does not grant licences and this artefact does not set a mastery level."
CRITERIA_DE = {
 "Sample stated (matches, minutes, events) on every claim": "Stichprobe (Spiele, Minuten, Ereignisse) bei jeder Behauptung ausgewiesen",
 "Strengths before weaknesses": "Stärken vor Schwächen",
 "Prediction committed before kick-off": "Vorhersage vor Anpfiff festgelegt",
 "Post-audit names at least one miss": "Post-Audit benennt mindestens einen Fehlschluss",
 "Role requirements precede player judgement": "Rollenanforderungen vor Spielerurteil",
 "Comparison group named for every percentile": "Vergleichsgruppe für jedes Perzentil benannt",
 "Unit effect separated from individual effect": "Einheiteneffekt vom Einzeleffekt getrennt",
 "Re-test uses identical counting": "Re-Test nutzt identische Zählweise",
 "No point value without sample size": "Kein Punktwert ohne Fallzahl",
 "Uncertainty stated in plain words": "Unsicherheit in klaren Worten benannt",
 "Adjustment or explicit omission reason": "Bereinigung oder ausdrücklicher Weglass-Grund",
 "Every category has an exclusion rule": "Jede Kategorie hat eine Ausschlussregel",
 "Re-code agreement measured, not assumed": "Übereinstimmung der Neu-Kodierung gemessen, nicht angenommen",
 "Decision follows from coded counts": "Entscheidung folgt aus kodierten Zählungen",
 "Baseline before intervention": "Baseline vor Eingriff",
 "Identical counting before/after": "Identische Zählweise vorher/nachher",
 "Misses and limits named without prompting": "Fehlschlüsse und Grenzen ohne Aufforderung benannt",
}

# --- licence planner check labels + template field labels ------------------
CHECK_LABELS = {
 "safeguardingInDate": bi("Safeguarding certificate in date", "Kinderschutz-Nachweis gültig"),
 "firstAidInDate": bi("First-aid certificate in date", "Erste-Hilfe-Nachweis gültig"),
 "activeTeamOrAccess": bi("Active team or team access", "Aktive Mannschaft oder Mannschaftszugang"),
 "clubMembership": bi("Club membership", "Vereinsmitgliedschaft"),
 "validC": bi("Valid C licence held", "Gültige C-Lizenz vorhanden"),
 "monthsCoaching>=6 (FA 12)": bi("Coaching experience ≥6 months (FA: 12)", "Trainererfahrung ≥6 Monate (FA: 12)"),
 "activeTeamSeasonCompetition": bi("Active team in season-long competition", "Aktive Mannschaft im Saison-Wettbewerb"),
 "validB>=1yr": bi("B licence held ≥1 year", "B-Lizenz seit ≥1 Jahr"),
 "months11v11AfterB>=12": bi("≥12 months 11v11 coaching after B", "≥12 Monate 11-gegen-11 nach B"),
 "active11v11Team": bi("Active 11v11 team", "Aktive 11-gegen-11-Mannschaft"),
 "clubSupportLetter": bi("Club support letter", "Unterstützungsschreiben des Vereins"),
 "validA>=1yr": bi("A licence held ≥1 year", "A-Lizenz seit ≥1 Jahr"),
 "headCoachEliteYouthOrSeniorAmateurOrProAssistant>=1yr": bi("≥1 year head coach (elite youth / senior amateur) or pro assistant", "≥1 Jahr Cheftrainer (Top-Nachwuchs / Senioren-Amateur) oder Profi-Assistent"),
 "fullTimeProExperienceFA": bi("Full-time professional experience (FA route)", "Vollzeit-Erfahrung im Profibereich (FA-Weg)"),
 "validB": bi("Valid B licence held", "Gültige B-Lizenz vorhanden"),
 "youthTeamAccess": bi("Youth team access", "Zugang zu einer Jugendmannschaft"),
 "validYouthB+1yr OR validA": bi("Youth B held ≥1 year, or valid A", "Youth B seit ≥1 Jahr oder gültige A-Lizenz"),
 "eliteYouthAccess": bi("Elite youth team access", "Zugang zu Top-Nachwuchs-Mannschaft"),
 "validC OR nationalGkCert+Cmodules": bi("Valid C, or national GK certificate + C modules", "Gültige C-Lizenz oder nationales Torwart-Zertifikat + C-Module"),
 "gkAccess": bi("Goalkeeper group access", "Zugang zu einer Torwartgruppe"),
 "gkBIfHostRequires": bi("GK B held if the host requires it", "Torwart-B vorhanden, falls der Ausrichter es verlangt"),
 "validC OR nationalFutsalCert": bi("Valid C, or national futsal certificate", "Gültige C-Lizenz oder nationales Futsal-Zertifikat"),
 "futsalTeamAccess": bi("Futsal team access", "Zugang zu einer Futsal-Mannschaft"),
}
FIELD_LABELS = {
 "objective": bi("Objective", "Ziel"), "ageGroup": bi("Age group", "Altersgruppe"),
 "gameForms[]": bi("Game forms", "Spielformen"), "coachingPoints[]": bi("Coaching points", "Coachingpunkte"),
 "variants": bi("Easier/harder variants", "Leichtere/schwerere Varianten"), "safety": bi("Safety", "Sicherheit"),
 "reflection": bi("Reflection", "Reflexion"), "oneChange": bi("One change", "Eine Änderung"),
 "players[]": bi("Players", "Spieler"), "baseline": bi("Baseline", "Baseline"),
 "targets[]": bi("Targets", "Ziele"), "actions[]": bi("Actions", "Maßnahmen"),
 "reviewDate": bi("Review date", "Prüfdatum"), "playerVoice": bi("Player voice", "Spielerstimme"),
 "evidence": bi("Evidence", "Belege"), "ageBand": bi("Age band", "Altersband"),
 "maturationNotes": bi("Maturation notes", "Reifungs-Notizen"), "loadAdjustments": bi("Load adjustments", "Belastungs-Anpassungen"),
 "playingTimeFairness": bi("Playing-time fairness", "Spielzeit-Fairness"), "parentComms": bi("Parent communication", "Elternkommunikation"),
 "opponentEvidence": bi("Opponent evidence", "Gegnerbelege"), "ownPrinciples": bi("Own principles", "Eigene Prinzipien"),
 "triggers[]": bi("Triggers", "Auslöser"), "staffMessages": bi("Staff messages", "Staff-Botschaften"),
 "review": bi("Review", "Prüfung"), "seasonPlan": bi("Season plan", "Saisonplan"),
 "staffRoles": bi("Staff roles", "Staff-Rollen"), "mdTeamRhythm": bi("Matchday team rhythm", "Spieltags-Rhythmus des Teams"),
 "mediaSim": bi("Media simulation", "Medien-Simulation"), "boardUpdate": bi("Board update", "Vorstands-Update"),
 "technicalFocus": bi("Technical focus", "Technischer Fokus"), "teamPhase": bi("Team phase", "Teamphase"),
 "loadCap": bi("Load cap", "Belastungsgrenze"), "distributionReview": bi("Distribution review", "Prüfung des Aufbauspiels"),
 "rotations": bi("Rotations", "Rotationen"), "restarts": bi("Restarts", "Standards / Wiederbeginn"),
 "flyGkTrigger": bi("Fly-GK trigger", "Fly-GK-Auslöser"), "safeguardingExpiry": bi("Safeguarding expiry", "Kinderschutz-Ablaufdatum"),
 "firstAidExpiry": bi("First-aid expiry", "Erste-Hilfe-Ablaufdatum"), "reportingRoute": bi("Reporting route", "Meldeweg"),
 "emergencyPlan": bi("Emergency plan", "Notfallplan"), "renewalDate": bi("Renewal date", "Verlängerungsdatum"),
}
# DE for single-language laneA notes (dfb/fa names, trequo notes, pillars)
NOTE_DE = {
 "47 licence lessons audited laneG; D-Jugend 64 drills support Profil Kinder/Jugend":
   "47 Lizenz-Lektionen geprüft (Lane G); 64 D-Jugend-Drills stützen die Profile Kinder/Jugend",
 "10/95 migrated; 85 mapped legacy lessons pending tracks.js (fixall partial) — biggest licence gap":
   "10/95 migriert; 85 zugeordnete Alt-Lektionen warten auf tracks.js (Fixall-Teilstand) — größte Lizenzlücke",
 "No dedicated Youth B track; D-Jugend is younger age band. GAP.":
   "Kein eigener Youth-B-Track; D-Jugend ist ein jüngeres Altersband. LÜCKE.",
 "55/140 migrated; 85 pending — second licence gap":
   "55/140 migriert; 85 ausstehend — zweite Lizenzlücke",
 "No Elite Youth A track. GAP (partially covered by Pro youth lessons — unverified mapping).":
   "Kein Elite-Youth-A-Track. LÜCKE (teilweise durch Pro-Jugendlektionen gedeckt — Zuordnung ungeprüft).",
 "120 lessons audited; preparation field only 43/120 (laneG) — depth uneven":
   "120 Lektionen geprüft; Vorbereitungsfeld nur 43/120 (Lane G) — Tiefe ungleichmäßig",
 "Masterclass exists; no GK B/A structured track or GK-specific rubric before this lane. GAP.":
   "Masterclass vorhanden; kein strukturierter Torwart-B/A-Track und keine Torwart-Rubrik vor dieser Lane. LÜCKE.",
 "GAP — see GK artefacts/rubric in this lane":
   "LÜCKE — siehe Torwart-Artefakte/Rubrik in dieser Lane",
 "No futsal content identified. GAP — low priority for owner's D-Jugend/11v11 focus, named not hidden.":
   "Kein Futsal-Inhalt gefunden. LÜCKE — niedrige Priorität für den D-Jugend-/11-gegen-11-Fokus des Owners, benannt statt versteckt.",
 "Leadership/communication lessons + glossary Führung/Kommunikation; no observed-coaching assessment before this lane":
   "Führungs-/Kommunikationslektionen + Glossar Führung/Kommunikation; keine beobachtete Coaching-Bewertung vor dieser Lane",
 "IDP (PlayerIdp), individual/unit artefact (lane6), D-Jugend individualisation; maturation/PHV thin":
   "IDP (PlayerIdp), Einzel-/Einheiten-Artefakt (Lane 6), D-Jugend-Individualisierung; Reifung/PHV dünn",
 "SessionDesign, 64 D-Jugend drills, board; session-plan rubric added this lane":
   "SessionDesign, 64 D-Jugend-Drills, Board; Trainingsplan-Rubrik in dieser Lane ergänzt",
 "Analyse hub, opposition artefact (lane6), match engines surfaced fixall lane3; match-plan rubric added this lane":
   "Analyse-Hub, Gegner-Artefakt (Lane 6), Match-Engines in Fixall-Lane 3 sichtbar gemacht; Matchplan-Rubrik in dieser Lane ergänzt",
}
FA_DE = {
 "UEFA C Diploma (blended, ~16-20 weeks; after Introduction to Coaching Football + safeguarding + first aid)":
   "UEFA-C-Diplom (Blended Learning, ~16–20 Wochen; nach Introduction to Coaching Football + Kinderschutz + Erste Hilfe)",
 "UEFA B Diploma (~9-12 months, active team in season-long competition)":
   "UEFA-B-Diplom (~9–12 Monate, aktive Mannschaft im Saison-Wettbewerb)",
 "Advanced Youth Award sits alongside pathway (EPPP academy coaches) — not identical to Youth B":
   "Advanced Youth Award steht neben dem Pfad (EPPP-Akademietrainer) — nicht identisch mit Youth B",
 "UEFA A Diploma (12 days / 6 residential modules over 12 months, St George's Park + in-situ coach developer)":
   "UEFA-A-Diplom (12 Tage / 6 Präsenzmodule über 12 Monate, St George's Park + In-situ-Begleitung)",
 "No direct FA equivalent named on pathway pages checked; AYA is nearest youth specialist":
   "Kein direktes FA-Äquivalent auf den geprüften Pfadseiten; AYA ist der nächste Jugend-Spezialist",
 "UEFA Pro Diploma (18 months, 7 modules, >=6 one-to-one coach-development visits, overseas study visit)":
   "UEFA-Pro-Diplom (18 Monate, 7 Module, ≥6 Eins-zu-eins-Besuche, Auslands-Hospitation)",
 "UEFA Goalkeeping B Diploma (analysis, youth development, psychological coaching)":
   "UEFA-Torwart-B-Diplom (Analyse, Jugendförderung, psychologisches Coaching)",
 "UEFA A Goalkeeping (Level 4 family)": "UEFA-A-Torwart (Level-4-Familie)",
 "Futsal stream on England Football Learning": "Futsal-Strang bei England Football Learning",
}
DFB_EN = {
 "C-Lizenz (Profile Kinder/Jugend/Erwachsene/Futsal; Basis-Coach 40 LE + 80 LE Profil = 120 LE)":
   "C licence (profiles children/youth/adults/futsal; Basis-Coach 40 units + 80 profile units = 120 units)",
 "B-Lizenz (120 LE, Module Leistung I/II, Profile Jugend/Erwachsene)":
   "B licence (120 units, performance modules I/II, youth/adult profiles)",
 "B+-Lizenz (160 LE, DFB-Akademie, Talentförderung/NLZ)":
   "B+ licence (160 units, DFB Academy, talent development/academies)",
 "A-Lizenz (360 LE, 9 Präsenz-/Anwendungsphasen, ~6-10 Monate)":
   "A licence (360 units, 9 presence/application phases, ~6–10 months)",
 "A+-Lizenz (540 LE, ~10-11 Monate, Top-Nachwuchs)":
   "A+ licence (540 units, ~10–11 months, elite youth)",
 "Pro Lizenz (700+ LE, 12 Monate, DFB-Campus, Hospitationen, Assessment/Aufnahmeverfahren)":
   "Pro licence (700+ units, 12 months, DFB Campus, study visits, assessment/admission process)",
 "Torwarttrainer Basis/C/B routes via Landesverbände/DFB (new GK licences in reform)":
   "Goalkeeper-coach Basis/C/B routes via regional associations/DFB (new GK licences in the reform)",
 "Torwart A route (DFB)": "Goalkeeper A route (DFB)",
 "Futsal C-Profil / Futsal B-Lizenz (Reform)": "Futsal C profile / Futsal B licence (reform)",
}
DELIVERED_EN = {"Landesverbände": "Regional associations", "DFB-Akademie": "DFB Academy",
                "DFB": "DFB", "Landesverbände/DFB": "Regional associations/DFB"}
MISCONCEPTION_DE = {}  # filled below from laneB vocab ids
MISCONCEPTION_DE = {
 "spielidee": "Ein Slogan, der nichts verbietet, entscheidet nichts.",
 "spielmodell": "Eine Formation ist ein Startbild, kein Modell.",
 "makroprinzip": "Wenn es sich jede Woche ändert, ist es nicht makro.",
 "mesoprinzip": "Mesoprinzipien müssen die Einheit benennen, der sie gehören.",
 "mikroprinzip": "Nicht beobachtbare Mikroprinzipien lassen sich nicht coachen oder kodieren.",
 "positionsspiel": "Ballbesitz ohne Progression ist kein Positionsspiel.",
 "halbraum": "Im Halbraum zu stehen ist nicht, ihn zu nutzen; die Körperorientierung entscheidet.",
 "dritter-mann": "Der dritte Mann muss sich vor dem Klatschen bewegen, nicht danach.",
 "vorteil": "Ein Gegnerfehler ist ein geschenkter Vorteil; trainiere ihn nicht als geschaffen.",
 "ueberzahl": "Eine Überzahl, die niemanden befreit, ist nur Gedränge.",
 "restverteidigung": "Restverteidigung steht vor dem Angriff, sie wird nach dem Verlust nicht improvisiert.",
 "morphozyklus": "Elite-Tageslabels ohne eigenen Kalender und Kader zu kopieren ist Dekoration.",
 "mikrozyklus": "Eine Woche zusammenhangloser Einheiten ist kein Mikrozyklus.",
 "horizontale-alternation": "Alternation meint den Belastungstyp, nicht nur Hart-/Leicht-Labels.",
 "spezifitaet": "Wie Fußball auszusehen reicht nicht; die Entscheidung muss dieselbe sein.",
 "neigungskontext": "Müssen Spieler bei jeder Wiederholung angewiesen werden, lehrt der Kontext nicht.",
 "komplexe-progression": "Schwerer ist nicht komplexer; mehr Entscheidungen ist es.",
 "codebuch": "Ein Tag, über das zwei Kodierer sich nicht einigen, misst die Kodierer, nicht das Team.",
 "intervall": "Kompaktheit sind Intervalle über Zeit, nicht ein Screenshot.",
 "funktionale-einheit": "Einheiten bilden und lösen sich; coache die wiederkehrenden.",
 "konstellation": "Gleiche Formation, andere Konstellation, anderes Problem.",
 "fundament": "Ein Fundament ist ein Standard mit Ausgängen, kein Drehbuch.",
 "spielerakte": "Eine Akte, die vor der Aufstellung niemand öffnet, ist Archiv, keine Entwicklung.",
 "reflexionsjournal": "Das Gedächtnis editiert sich selbst; das Journal nicht.",
 "belastungssteuerung": "Eine Belastungszahl ohne Entscheidungsregel ist Trivia.",
 "regeneration": "Regeneration, in Reste gequetscht, ist nicht geplant.",
 "individualisierung": "Individuelle Arbeit, die die Einheit ignoriert, schafft Solisten.",
}
NEXT_LEVEL = {"uefa-c": "uefa-b", "uefa-b": "uefa-a", "uefa-a": "uefa-pro", "uefa-pro": None,
              "uefa-youth-b": "uefa-elite-youth-a", "uefa-elite-youth-a": None,
              "uefa-gk-b": "uefa-gk-a", "uefa-gk-a": None, "uefa-futsal-b": None}

def slug(s):
    s = s.lower().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
    return re.sub(r"[^a-z0-9]+", "-", s).strip("-")

def main():
    lane_a, lane_b, lane_6, out = sys.argv[1:5]
    os.makedirs(out, exist_ok=True)
    cmap = load(os.path.join(lane_a, "curriculum-map.json"))
    rubrics = load(os.path.join(lane_a, "assessment-rubrics.json"))
    lic_art = load(os.path.join(lane_a, "licence-artefacts.json"))
    planner = load(os.path.join(lane_a, "pathway-planner.json"))
    vocab_a = load(os.path.join(lane_a, "vocabulary-licence.json"))
    pathway = load(os.path.join(lane_b, "tactical-pathway.json"))
    tact_art = load(os.path.join(lane_b, "tactical-artefacts.json"))
    flows = load(os.path.join(lane_b, "tactical-guided-flows.json"))
    vocab_b = load(os.path.join(lane_b, "tactical-vocabulary.json"))
    glossary = load(os.path.join(lane_6, "glossary.json"))
    graded = load(os.path.join(lane_6, "graded-artefacts.json"))

    gates = {g["level"]: g["checks"] for g in planner["readinessGates"]}
    levels = []
    for lv in cmap["levels"]:
        note = lv["trequo"]["note"]
        levels.append({
            "id": lv["id"], "title": bi(lv["en"], lv["de"]),
            "minHours": lv["minHours"], "classroom": lv["classroom"], "practice": lv["practice"],
            "entry": lv["entry"], "focus": lv["focus"],
            "dfb": {"name": bi(DFB_EN[lv["dfb"]["name"]], lv["dfb"]["name"]),
                    "le": lv["dfb"]["le"],
                    "deliveredBy": bi(DELIVERED_EN[lv["dfb"]["deliveredBy"]], lv["dfb"]["deliveredBy"])},
            "fa": {"name": bi(lv["fa"]["name"], FA_DE[lv["fa"]["name"]])},
            "trequo": {"lessons": lv["trequo"]["lessons"],
                       "targetLessons": lv["trequo"].get("targetLessons"),
                       "track": lv["trequo"]["track"],
                       "note": bi(note, NOTE_DE[note])},
            "checks": [{"id": slug(c), "label": CHECK_LABELS[c]} for c in gates[lv["id"]]],
            "nextLevelId": NEXT_LEVEL[lv["id"]],
        })
    licence = {
        "schemaVersion": 1,
        "note": bi("UEFA/DFB/FA ladder, rubrics, artefacts and pathway planner. Structure and standard only; no course content copied. Self-assessment in Trequo, not a licence.",
                   "UEFA-/DFB-/FA-Leiter, Rubriken, Artefakte und Pfad-Planer. Nur Struktur und Standard; kein Kursinhalt kopiert. Selbstbewertung in Trequo, keine Lizenz."),
        "pillars": [{"id": p["id"], "title": bi(p["en"], p["de"]),
                     "trequo": bi(p["trequo"], NOTE_DE[p["trequo"]])} for p in cmap["pillars"]],
        "models": {"dfb": cmap["dfbModel"], "fa": cmap["faModel"],
                   "assessment": cmap["assessmentStandard"], "cpd": cmap["cpdNote"],
                   "ceiling": cmap["ceiling"], "licenceValidityYears": cmap["licenceValidityYears"]},
        "levels": levels,
        "rubrics": [{"id": r["id"], "levels": r["levels"], "title": r["title"],
                     "evidence": r["evidence"], "passRule": r["passRule"],
                     "criteria": r["criteria"], "ceiling": r["ceiling"]} for r in rubrics["rubrics"]],
        "artefacts": [{"id": a["id"], "levels": a["levels"], "title": a["title"],
                       "flow": a["guidedFlow"],
                       "template": [FIELD_LABELS[f] for f in a["templateFields"]],
                       "rubricId": a["rubricId"], "nextStep": a["nextStep"],
                       "ceiling": a["ceiling"]} for a in lic_art["artefacts"]],
        "planner": {"purpose": planner["purpose"],
                    "hoursLogFields": planner["hoursLogFields"],
                    "renewalLogFields": planner["renewalLogFields"],
                    "ceiling": planner["ceiling"]},
    }

    modules = []
    for m in pathway["modules"]:
        outcomes_de, flow_de = MODULE_DE[m["id"]]
        modules.append({
            "id": m["id"], "order": m["order"], "title": bi(m["titleEn"], m["titleDe"]),
            "focus": m["focus"],
            "outcomes": [bi(en, de) for en, de in zip(m["outcomesEn"], outcomes_de)],
            "flow": [{"step": g["step"], "prompt": bi(g["promptEn"], de)}
                     for g, de in zip(m["guidedFlow"], flow_de)],
            "artefactId": m["artefactId"], "vocabularyIds": m["vocabularyIds"],
            "lessonLinks": m["lessonLinks"], "nextModuleId": m["nextModuleId"],
            "terminalArtefactId": m["terminalArtefactId"],
        })
    tactical = {
        "schemaVersion": 1,
        "note": bi("Tactical pathway: game model, positional play, morphocycle, observation. Structure and standard only; no school content, taxonomy or branding copied.",
                   "Taktischer Pfad: Spielmodell, Positionsspiel, Morphozyklus, Beobachtung. Nur Struktur und Standard; kein Schulinhalt, keine Taxonomie und kein Branding kopiert."),
        "modules": modules,
        "flows": [{"id": f["id"], "title": bi(f["titleEn"], FLOW_DE[f["id"]]),
                   "steps": f["steps"], "nextAfterTerminal": f["nextAfterTerminal"]}
                  for f in flows["flows"]],
        "artefacts": [{
            "id": a["id"], "title": bi(a["titleEn"], a["titleDe"]), "focus": a["focus"],
            "template": [bi(en, de) for en, de in zip(a["template"], TACT_ART_DE[a["id"]][0])],
            "flow": [bi(en, de) for en, de in zip(a["guidedFlow"], TACT_ART_DE[a["id"]][1])],
            "rubric": {"axes": a["rubric"]["axes"], "passThresholds": a["rubric"]["passThresholds"],
                       "scale": bi(a["rubric"]["scale"], SCALE_TACT_DE)},
            "ceiling": bi(a["ceiling"], CEILING_TACT_DE),
            "moduleLinks": a["moduleLinks"],
            "nextStep": bi(TACT_ART_NEXT_EN[a["id"]], TACT_ART_DE[a["id"]][2]),
        } for a in tact_art["artefacts"]],
    }

    # Glossary merge: lane6 41 + laneA 24 + laneB 27, deduped by DE/EN term.
    terms, seen = [], {}
    def add_term(tid, term_de, term_en, definition, misconception, lessons, source):
        keys = {slug(term_de), slug(term_en)}
        for k in keys:
            if k in seen:
                t = seen[k]
                t["lessons"] = sorted(set(t["lessons"]) | set(lessons))
                if misconception and not t["misconception"]: t["misconception"] = misconception
                if source not in t["source"]: t["source"] += "+" + source
                return
        t = {"id": tid, "termDe": term_de, "termEn": term_en, "definition": definition,
             "misconception": misconception, "lessons": sorted(set(lessons)), "source": source}
        terms.append(t)
        for k in keys: seen[k] = t
    for t in glossary["terms"]:
        add_term(slug(t["term"]), t["term"], t["en"],
                 bi(GLOSS_EN[t["term"]], t["definition"]), None, t["lessons"], "lane6")
    for t in vocab_a["terms"]:
        add_term(slug(t["term"]), t["term"], t["en"],
                 bi(t["definitionEn"], t["definitionDe"]), None, [], "laneA")
    for t in vocab_b["terms"]:
        add_term(t["id"], t["termDe"], t["termEn"],
                 bi(t["definitionEn"], t["definitionDe"]),
                 bi(t["misconceptionEn"], MISCONCEPTION_DE[t["id"]]),
                 t["lessonLinks"], "laneB")
    terms.sort(key=lambda t: t["termDe"].lower())
    glossary_out = {"schemaVersion": 1,
        "note": bi("Merged glossary: lane6 41 + licence vocabulary 24 + tactical vocabulary 27, deduped. Trequo-authored EN+DE, native review 0.",
                   "Zusammengeführtes Glossar: Lane 6 (41) + Lizenz-Vokabular (24) + taktisches Vokabular (27), dedupliziert. Trequo-verfasst EN+DE, native Prüfung 0."),
        "terms": terms}

    graded_out = {"schemaVersion": 1,
        "note": bi("Graded analysis artefacts. Benchmark structure only; wording Trequo-authored EN+DE. Mentor/accreditation ceiling named in every artefact.",
                   "Bewertete Analyse-Artefakte. Nur Benchmark-Struktur; Wortlaut Trequo-verfasst EN+DE. Mentor-/Akkreditierungs-Decke in jedem Artefakt benannt."),
        "artefacts": []}
    for a in graded["artefacts"]:
        title_en, flow_en, template_en, mastery_en, next_en = GRADED_EN[a["id"]]
        r = a["rubric"]
        graded_out["artefacts"].append({
            "id": a["id"], "title": bi(title_en, a["title"]),
            "benchmark": bi(a["benchmarkStructure"], a["benchmarkStructure"]),
            "lessonLinks": a["lessonLinks"], "analysisModules": a["analysisModules"],
            "flow": [{"phase": g["phase"], "step": bi(en, g["step"])}
                     for g, en in zip(a["guidedFlow"], flow_en)],
            "template": [bi(en, de) for en, de in zip(template_en, a["template"])],
            "rubric": {
                "criteria": [bi(c, CRITERIA_DE[c]) for c in r["criteria"]],
                "axes": [{"axis": x["axis"], "observable": bi(x["observable"], AXIS_DE[x["axis"]])}
                         for x in r["axes"]],
                "levels": {k: bi(r["levels"][k], LEVELS_DE[k]) for k in r["levels"]},
                "passThresholds": {k: r["passRule"][k] for k in
                                   ("observation", "interpretation", "falsification", "principle")},
            },
            "feedback": [bi(en, de) for en, de in zip(a["feedbackProtocol"], FEEDBACK_DE)],
            "masteryGate": bi(mastery_en, a["masteryGate"]),
            "honesty": bi(HONESTY_EN, a["honesty"]),
            "nextStep": bi(next_en, GRADED_NEXT_DE[a["id"]]),
        })

    for name, data in [("licence-pathway.json", licence), ("tactical-pathway.json", tactical),
                       ("glossary.json", glossary_out), ("graded-artefacts.json", graded_out)]:
        with open(os.path.join(out, name), "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False, indent=1)
            f.write("\n")
        print(name, os.path.getsize(os.path.join(out, name)))
    print("glossary terms", len(terms), "levels", len(levels),
          "rubrics", len(licence["rubrics"]), "licence artefacts", len(licence["artefacts"]),
          "modules", len(modules), "tactical artefacts", len(tactical["artefacts"]),
          "graded", len(graded_out["artefacts"]))

if __name__ == "__main__":
    main()
