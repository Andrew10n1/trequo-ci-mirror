#!/usr/bin/env node
// Lane 6 fix-all (2026-12-24), additive source-tier content gaps. Benchmarks
// (Beltagy game/individual analysis, IFI data analytics, PFSA L1, Coursera
// Performance Technology) used for STRUCTURE only; all wording Trequo-authored,
// no course content copied. Emits, deterministically and fail-closed:
//  1. content/glossary.json — lane-G 27 terms + analysis vocabulary. Lesson
//     links DERIVED from lesson text; terms taught only in AnalysisLearn
//     modules (0 licence lessons, measured) link to those module ids instead
//     of claiming lesson coverage that does not exist.
//  2. content/lesson-next-step.json — forward chain for ALL 570 lessons:
//     232 licence lessons (lane G/6, authored fields) + 338 legacy lessons
//     (tracks t1-t8) derived deterministically from the shipped curriculum
//     asset's track order and each lesson's own title/teaching point/
//     practical task/transfer challenge, labelled derivedFrom per row.
//     No artefact, glossary link or graded link is invented for legacy
//     rows: glossaryTerms/gradedArtefacts stay empty there (both indexes
//     are licence-path only) instead of claiming coverage that is not
//     recorded on the other side.
//  3. content/graded-artefacts.json — opposition (pre/mid/post), individual
//     analysis and capstone artefacts: guided flow, template, rubric aligned
//     to FeedbackRubric's four axes + LearnHub pass thresholds, feedback
//     protocol, mastery gate. A rubric pass never sets a mastery level
//     (FeedbackRubric contract); human-assessor ceiling labelled, not faked.
//  4. content/quiz-explanations-audit.json — computed explanation coverage.
//     Legacy quiz lives in js/tracks.js, absent from this tree: its status is
//     reported UNKNOWN, never invented; no explanation is fabricated for a
//     question this tree cannot read.
// Usage: node build-content-gaps.js <repoRoot> <outDir>
"use strict";
const fs = require("node:fs");
const path = require("node:path");
const repo = process.argv[2], outDir = process.argv[3];
if (!repo || !outDir) { console.error("usage: build-content-gaps.js <repoRoot> <outDir>"); process.exit(1); }
const readJson = (p) => JSON.parse(fs.readFileSync(path.join(repo, p), "utf8"));
function loadJs(files, ret) {
  const src = files.map((f) => fs.readFileSync(path.join(repo, f), "utf8")).join("\n");
  return new Function("window", "document", "localStorage", src + "\n;return " + ret)(
    {}, {}, { getItem: () => null, setItem: () => {} });
}
const GROUPS = [
  [["js/foundation/f-a.js", "js/foundation/f-b.js", "js/foundation/f-c.js", "js/foundation/f-d.js",
    "js/foundation/f-e.js", "js/foundation/f-f.js", "js/foundation/f-g.js", "js/foundation/f-h.js",
    "js/tracks-foundation.js"], "{track:FOUNDATION_TRACK,lessons:FOUNDATION_LESSONS}"],
  [["js/b/b-gk.js", "js/b/b-set.js", "js/tracks-b.js"], "{track:B_TRACK,lessons:B_LESSONS}"],
  [["js/a/a-analysis.js", "js/a/a-comm.js", "js/a/a-data.js", "js/a/a-psych.js", "js/a/a-science.js",
    "js/tracks-a.js"], "{track:A_TRACK,lessons:A_LESSONS}"],
  [["js/p/p-club.js", "js/p/p-comm.js", "js/p/p-data.js", "js/p/p-depth.js", "js/p/p-lead.js",
    "js/p/p-model.js", "js/p/p-perf.js", "js/p/p-psych.js", "js/tracks-p.js"],
   "{track:P_TRACK,lessons:P_LESSONS}"],
];
const tracks = [], lessons = {};
for (const [files, ret] of GROUPS) {
  const d = loadJs(files, ret); tracks.push(d.track);
  for (const [id, l] of Object.entries(d.lessons)) {
    if (lessons[id]) throw new Error("duplicate lesson id " + id);
    lessons[id] = l;
  }
}
const meta = readJson("content/lessons.json").lessons;
const metaById = Object.fromEntries(meta.map((l) => [l.id, l]));
for (const id of Object.keys(lessons)) if (!metaById[id]) throw new Error("lesson missing from content/lessons.json: " + id);
for (const id of Object.keys(metaById)) if (!lessons[id]) throw new Error("content/lessons.json id not in js tracks: " + id);
const masterclasses = readJson("content/masterclasses.json").modules;
const levelSkills = readJson("content/level-descriptors.json").skills;
// AnalysisLearn module ids, verified against AnalysisLearn.java in this tree.
const analysisLearnSrc = fs.readFileSync(path.join(repo,
  "android/app/src/main/java/com/pitchcraft/coach/AnalysisLearn.java"), "utf8");
const ANALYSIS_MODULES = [...analysisLearnSrc.matchAll(/new Module\("([^"]+)"/g)].map((m) => m[1]);
if (ANALYSIS_MODULES.length !== 12) throw new Error("expected 12 AnalysisLearn modules, got " + ANALYSIS_MODULES.length);

// ---- 1. Glossary ----
const TERMS = [
["Pressing", "pressing", "Organisiertes Verteidigen nach vorn: Der ballnahe Spieler setzt den Ballführenden unter Druck, während Mitspieler Passwege zustellen — Ziel ist ein erzwungener Fehler oder ein Pass in eine vorbereitete Zone, nicht bloßes Hinterherlaufen.", []],
  ["Gegenpressing", "counterpressing", "Sofortiges Pressing in den ersten Sekunden nach Ballverlust, solange der Gegner noch unsortiert ist; gelingt es nicht, fällt die Mannschaft in ihre Verteidigungsordnung zurück.", []],
  ["Restverteidigung", "rest defence", "Die Absicherung hinter dem Ball während des eigenen Angriffs: Spieler, die so positioniert sind, dass ein Ballverlust nicht sofort zum Konter wird.", []],
  ["Halbraum", "half-space", "Der vertikale Korridor zwischen Zentrum und Flügel; wer dort den Ball erhält, kann nach innen oder außen weiterspielen und zwingt Verteidiger zu Entscheidungen.", []],
  ["Spielmodell", "game model", "Die schriftlich festgehaltenen Prinzipien einer Mannschaft für Angriff, Verteidigung und beide Umschaltmomente — der Maßstab, an dem Training und Spielbeobachtung ausgerichtet werden.", []],
  ["Spielprinzip", "playing principle", "Eine wiederkehrende Handlungsregel (z. B. 'nach Ballgewinn zuerst Tiefe suchen'), die unabhängig von Formation und Gegner gilt und trainierbar ist.", []],
  ["Umschalten", "transition", "Der Moment des Ballwechsels in beide Richtungen; die ersten Sekunden entscheiden, ob aus Ballgewinn ein Angriff und aus Ballverlust kein Gegentor wird.", []],
  ["Spielform", "game form / small-sided game", "Eine Trainingsform mit Gegner, Richtung und Toren, die ein Spielproblem in verkleinerter Form abbildet, statt Technik isoliert zu üben.", []],
  ["Periodisierung", "periodisation", "Die geplante Verteilung von Belastung und Erholung über Wochen und Saisonphasen, damit Leistung zum Wettkampfzeitpunkt verfügbar ist statt zufällig.", []],
  ["Belastungssteuerung", "load management", "Das Messen und Anpassen von Trainings- und Spielbelastung (Dauer, Intensität, Dichte) gegen die individuelle Belastbarkeit, um Anpassung statt Überlastung zu erzeugen.", []],
  ["Regeneration", "recovery", "Alle Maßnahmen und Zeiträume, in denen Körper und Kopf die Belastung verarbeiten — Schlaf, Ernährung, Ruhe und aktive Erholung gehören dazu.", []],
  ["Safeguarding", "safeguarding", "Der Schutz von Kindern und Jugendlichen vor Missbrauch, Vernachlässigung und Grenzverletzungen; umfasst Verhaltensregeln, Meldewege und eine Kultur, in der Bedenken ausgesprochen werden.", []],
  ["Portfolio", "portfolio", "Eine Sammlung echter Arbeitsnachweise (Einheiten, Beobachtungen, Reflexionen), die Können belegt statt es zu behaupten — Kern der Lizenzprüfungen.", []],
  ["Reflexion", "reflection", "Das strukturierte Nachdenken über eigenes Handeln: Was war geplant, was geschah, was ändere ich — schriftlich und zeitnah, nicht als Bauchgefühl Wochen später.", []],
  ["Feedback", "feedback", "Rückmeldung, die ein beobachtbares Verhalten benennt, seine Wirkung erklärt und einen nächsten Schritt anbietet; Lob ohne Information ist kein Feedback.", []],
  ["Trainingszyklus", "training cycle", "Eine Folge von Einheiten über mehrere Wochen, die ein Ziel aufbaut, überprüft und abschließt, statt jede Einheit isoliert zu planen.", []],
  ["Videoanalyse", "video analysis", "Das systematische Auswerten von Spielaufnahmen: Szenen auswählen, nach festen Fragen kodieren und daraus eine Entscheidung für Training oder Spielplan ableiten.", []],
  ["Scouting", "scouting", "Das planmäßige Beobachten und Bewerten von Spielern oder Gegnern nach vorher festgelegten Kriterien, dokumentiert in einem Bericht statt aus dem Gedächtnis.", []],
  ["Formation", "formation", "Die Grundaufstellung einer Mannschaft (z. B. 4-3-3); sie beschreibt Ausgangspositionen, nicht das Spielmodell — dieselbe Formation kann völlig verschieden spielen.", []],
  ["Abseits", "offside", "Regel, nach der ein Spieler den Ball nicht erhalten darf, wenn er beim Zuspiel näher zur gegnerischen Torlinie steht als Ball und vorletzter Gegner (mit Ausnahmen, z. B. Abstoß).", []],
  ["Standardsituation", "set piece", "Ruhender Ball: Eckstoß, Freistoß, Einwurf, Abstoß, Strafstoß — planbare Situationen mit einstudierten Abläufen in Angriff und Verteidigung.", []],
  ["Torwartspiel", "goalkeeping", "Alles, was der Torwart beiträgt: Schussabwehr, Strafraumbeherrschung, Mitspielen im Aufbau und Kommunikation — weit mehr als Bälle halten.", []],
  ["Kommunikation", "communication", "Der Austausch von Information im Team: auf dem Platz (Rufe, Gesten, Körpersprache), an der Linie und im Gespräch mit Spielern, Eltern und Verein.", []],
  ["Führung", "leadership", "Verantwortung für Richtung, Standards und Menschen: Entscheidungen treffen, sie erklären und ihre Folgen tragen — auch gegenüber Spielern, die nicht spielen.", []],
  ["Individualisierung", "individualisation", "Training und Betreuung an den einzelnen Spieler anpassen (Alter, Reife, Stärken, Baustellen) statt alle gleich zu behandeln.", []],
  ["Ernährung", "nutrition", "Essen und Trinken als Leistungsfaktor: Energie, Flüssigkeit und Timing rund um Training und Spiel, altersgerecht und ohne Diät-Kult.", []],
  ["Schlaf", "sleep", "Die wichtigste Regenerationsform; Dauer und Regelmäßigkeit beeinflussen Lernen, Stimmung und Verletzungsrisiko messbar.", []],
  // Analysis vocabulary (lane 6): the Beltagy/IFI/Coursera concept layer.
  ["Gegneranalyse", "opposition analysis", "Das planmäßige Zerlegen des nächsten Gegners — Stärken zuerst, dann Schwächen — aus mehreren Spielen, belegt mit Szenen und Zahlen statt aus einem Eindruck.", []],
  ["Einzelspieleranalyse", "individual analysis", "Die belegte Bewertung eines einzelnen Spielers in seiner Rolle: Aktionen mit und ohne Ball, über mehrere Spiele, gegen die Anforderungen der Position statt gegen Mitspieler.", []],
  ["Expected Goals (xG)", "expected goals", "Die geschätzte Torwahrscheinlichkeit eines Schusses aus Lage, Winkel und Entstehung; summiert zeigt xG Chancequalität, nicht Abschlussglück — ein einzelnes Spiel bleibt Stichprobe, kein Urteil.", ["read-xg", "chance-vs-finishing"]],
  ["PPDA", "passes per defensive action", "Wie viele Pässe der Gegner im Angriffsdrittel spielen darf, bevor eine Verteidigungsaktion kommt; niedriger heißt aggressiveres Pressing — immer gegen Spielstand und Gegnerstärke lesen.", ["pressing-ppda"]],
  ["Field Tilt", "field tilt", "Der Anteil der Ballaktionen im Angriffsdrittel, den eine Mannschaft gegenüber dem Gegner hat; misst Territorium, nicht Gefahr — erst mit Chancequalität zusammen aussagekräftig.", ["progression-tilt"]],
  ["Stichprobe", "sample size", "Die Menge beobachteter Ereignisse, auf der eine Aussage steht; kleine Stichproben schwanken stark, darum gehört zu jeder Kennzahl ihre Fallzahl und ein Unsicherheitsbereich.", ["sample-uncertainty"]],
  ["Unsicherheit", "uncertainty / confidence interval", "Der Bereich, in dem der wahre Wert plausibel liegt; wer nur den Punktwert berichtet, behauptet eine Genauigkeit, die die Daten nicht hergeben.", ["sample-uncertainty"]],
  ["Perzentil", "percentile", "Die Position eines Werts in einer Vergleichsgruppe: 80. Perzentil heißt besser als 80 Prozent der Gruppe — ohne benannte Vergleichsgruppe ist die Zahl wertlos.", ["benchmark-percentile"]],
  ["Trackingdaten", "tracking data", "Positionsdaten aller Spieler über die Zeit; sie zeigen Räume und Abstände, die Ereignisdaten nicht sehen — aber nur so gut wie ihre Erfassung und Zuordnung.", ["reading-tracking"]],
  ["Aktionswert (xT/VAEP)", "action value", "Modelle, die jeder Aktion einen Wert geben, je nachdem wie sie die Torwahrscheinlichkeit der eigenen Mannschaft verändert; nützlich zum Vergleichen, kein Naturgesetz.", ["action-value-xt-vaep"]],
  ["Datenanalyse", "data analysis", "Der Weg von der Frage über Erhebung und Prüfung zur Entscheidung: Frage zuerst, dann Daten — wer alles sammelt, beantwortet nichts und verwechselt Menge mit Erkenntnis.", ["read-xg", "sample-uncertainty", "cohort-pitfalls"]],
  ["Kohortenfehler", "cohort / selection bias", "Verzerrung, wenn die beobachtete Gruppe nicht die gemeinte ist — etwa nur Spieler, die es in die Akademie geschafft haben; Schlüsse gelten dann nur für diese Auswahl.", ["cohort-pitfalls"]],
  ["Gegnerbereinigung", "opponent adjustment", "Kennzahlen um Gegnerstärke und Spielstand korrigieren, bevor man vergleicht; rohe Werte belohnen sonst den leichteren Spielplan.", ["opponent-adjustment"]],
  ["Post-Shot-xG", "post-shot xG", "Torwahrscheinlichkeit nach dem Schuss, inklusive Platzierung; die Differenz zu xG trennt Abschlussqualität von Torwartleistung — in kleinen Stichproben nur als Tendenz.", ["gk-post-shot"]],
];
function lessonText(l) {
  let s = "";
  const walk = (v) => { if (typeof v === "string") s += v + " ";
    else if (Array.isArray(v)) v.forEach(walk);
    else if (v && typeof v === "object") Object.values(v).forEach(walk); };
  walk(l); return s.toLowerCase();
}
const texts = Object.fromEntries(Object.entries(lessons).map(([id, l]) => [id, lessonText(l)]));
const ALIASES = { Torwartspiel: ["torwart"], Individualisierung: ["individuel"],
  Standardsituation: ["standardsituation", "standard-situation"],
  "Expected Goals (xG)": ["xg"], "Aktionswert (xT/VAEP)": ["vaep", "aktionswert"],
  Trackingdaten: ["tracking"], Stichprobe: ["stichprobe"],
  Einzelspieleranalyse: ["einzelspieleranalyse"], Gegneranalyse: ["gegneranalyse"] };
// EN definitions: 27 from lane 3 (build-content-indexes), 14 analysis terms
// added at W4 integration. Fail-closed: every term must carry EN parity
// (LessonGlossary.definitionsParity + content-indexes test).
const DEFINITION_EN = {
  "Pressing": "Organised defending forwards: the player nearest the ball puts the ball carrier under pressure while teammates close passing lanes — the aim is a forced error or a pass into a prepared zone, not mere chasing.",
  "Gegenpressing": "Immediate pressing in the first seconds after losing the ball, while the opponent is still disorganised; if it fails, the team falls back into its defensive shape.",
  "Restverteidigung": "The cover behind the ball during your own attack: players positioned so that losing the ball does not immediately become a counter-attack.",
  "Halbraum": "The vertical corridor between centre and wing; whoever receives there can play inside or outside and forces defenders to make decisions.",
  "Spielmodell": "A team's written principles for attack, defence and both transition moments — the yardstick training and match observation are aligned to.",
  "Spielprinzip": "A recurring rule of action (e.g. 'after winning the ball, look for depth first') that holds regardless of formation and opponent and can be trained.",
  "Umschalten": "The moment possession changes in either direction; the first seconds decide whether a regain becomes an attack and a loss does not become a goal against.",
  "Spielform": "A training form with opponents, direction and goals that recreates a match problem at smaller scale instead of practising technique in isolation.",
  "Periodisierung": "The planned distribution of load and recovery across weeks and season phases, so performance is available on match day rather than by chance.",
  "Belastungssteuerung": "Measuring and adjusting training and match load (duration, intensity, density) against individual capacity, to produce adaptation instead of overload.",
  "Regeneration": "Everything that lets body and mind process load — sleep, nutrition, rest and active recovery all belong to it.",
  "Safeguarding": "Protecting children and young people from abuse, neglect and boundary violations; it covers codes of conduct, reporting routes and a culture where concerns are spoken aloud.",
  "Portfolio": "A collection of real evidence of work (sessions, observations, reflections) that proves ability instead of claiming it — the core of licence examinations.",
  "Reflexion": "Structured thinking about your own actions: what was planned, what happened, what will I change — written and prompt, not a gut feeling weeks later.",
  "Feedback": "A response that names an observable behaviour, explains its effect and offers a next step; praise without information is not feedback.",
  "Trainingszyklus": "A sequence of sessions over several weeks that builds towards a goal, checks it and closes it, instead of planning every session in isolation.",
  "Videoanalyse": "Systematically evaluating match footage: select scenes, code them against fixed questions and derive a decision for training or the match plan.",
  "Scouting": "Planned observation and assessment of players or opponents against criteria set in advance, documented in a report instead of from memory.",
  "Formation": "A team's basic shape (e.g. 4-3-3); it describes starting positions, not the game model — the same formation can play completely differently.",
  "Abseits": "The rule that a player may not receive the ball if, when it is played, they are nearer the opponents' goal line than the ball and the second-last opponent (with exceptions, e.g. a goal kick).",
  "Standardsituation": "A dead ball: corner, free kick, throw-in, goal kick, penalty — plannable situations with rehearsed routines in attack and defence.",
  "Torwartspiel": "Everything the goalkeeper contributes: shot-stopping, commanding the box, playing in build-up and communication — far more than holding balls.",
  "Kommunikation": "The exchange of information in the team: on the pitch (calls, gestures, body language), on the touchline and in conversation with players, parents and club.",
  "Führung": "Responsibility for direction, standards and people: making decisions, explaining them and carrying their consequences — including towards players who do not play.",
  "Individualisierung": "Adapting training and support to the individual player (age, maturity, strengths, work-ons) instead of treating everyone the same.",
  "Ernährung": "Food and drink as a performance factor: energy, fluids and timing around training and matches, age-appropriate and without diet culture.",
  "Schlaf": "The most important form of recovery; duration and regularity measurably influence learning, mood and injury risk.",
  "Gegneranalyse": "The planned dissection of the next opponent — strengths first, then weaknesses — across several matches, evidenced with scenes and numbers instead of a single impression.",
  "Einzelspieleranalyse": "The evidenced assessment of one player in their role: actions on and off the ball, across several matches, judged against the demands of the position rather than against teammates.",
  "Expected Goals (xG)": "The estimated scoring probability of a shot from its location, angle and creation; summed, xG shows chance quality, not finishing luck — one match remains a sample, not a verdict.",
  "PPDA": "How many passes the opponent may play in the attacking third before a defensive action occurs; lower means more aggressive pressing — always read it against score state and opponent strength.",
  "Field Tilt": "The share of ball actions in the attacking third that one team has relative to the opponent; it measures territory, not danger — only meaningful together with chance quality.",
  "Stichprobe": "The amount of observed events a claim stands on; small samples swing widely, so every metric belongs with its case count and an uncertainty range.",
  "Unsicherheit": "The range in which the true value plausibly lies; reporting only the point value claims a precision the data do not support.",
  "Perzentil": "The position of a value within a comparison group: the 80th percentile means better than 80 percent of the group — without a named comparison group the number is worthless.",
  "Trackingdaten": "Positional data for all players over time; they show spaces and distances that event data cannot see — but only as well as their capture and assignment allow.",
  "Aktionswert (xT/VAEP)": "Models that give every action a value according to how it changes the team's scoring probability; useful for comparison, not a law of nature.",
  "Datenanalyse": "The path from question through collection and checking to decision: question first, then data — collecting everything answers nothing and confuses volume with insight.",
  "Kohortenfehler": "Bias when the observed group is not the intended one — for example only players who made the academy; conclusions then hold only for that selection.",
  "Gegnerbereinigung": "Correcting metrics for opponent strength and score state before comparing; raw values otherwise reward the easier fixture list.",
  "Post-Shot-xG": "Scoring probability after the shot, including placement; the difference to xG separates finishing quality from goalkeeping — in small samples only as a tendency.",
};
const glossary = TERMS.map(([term, en, definition, modules]) => {
  const needles = [term.toLowerCase(), en.toLowerCase(), ...(ALIASES[term] || [])];
  // Word-ish match for short acronyms so "xg" does not hit inside other words.
  const hits = Object.keys(lessons).filter((id) => needles.some((n) =>
    n.length <= 3 ? new RegExp("(^|[^a-z])" + n + "([^a-z]|$)").test(texts[id])
                  : texts[id].includes(n))).sort();
  for (const m of modules || []) if (!ANALYSIS_MODULES.includes(m))
    throw new Error("glossary term " + term + " -> unknown AnalysisLearn module " + m);
  if (!hits.length && !(modules || []).length)
    throw new Error("glossary term occurs in no lesson and no module (drop or fix): " + term);
  const definitionEn = DEFINITION_EN[term];
  if (!definitionEn || definitionEn.split(/\s+/).length < 12)
    throw new Error("glossary term missing/thin EN definition (parity): " + term);
  return { term, en, definition, definitionEn,
    definitionSource: "Trequo-authored (lane G / lane 6, 2026-12-24), original wording",
    lessons: hits, analysisModules: modules || [],
    coverage: hits.length ? "taught-in-lessons" : "module-only-not-yet-in-lessons" };
});

// ---- 2. Graded artefacts (structure benchmarked, wording Trequo-authored) ----
const RUBRIC_AXES = [
  { axis: "observation", practiceKey: "evidence", observable: "Logged events only: minute, side, zone, count; no cause claimed in the observation." },
  { axis: "interpretation", practiceKey: "application", observable: "One claim tied to the observation, stated as a reading with its mechanism and trade-off." },
  { axis: "falsification", practiceKey: "reflection", observable: "A concrete observable that would show the reading wrong, checked after the event." },
  { axis: "principle", practiceKey: "specificity", observable: "The intended principle named, with the concrete action it produces next." },
];
const PASS_RULE = { interpretation: 7, observation: 7, principle: 6, falsification: 6,
  source: "LearnHub practice-assessor thresholds, reused via FeedbackRubric mapping; a pass is rubric feedback, never a mastery level." };
const LEVELS = {
  developing: "Evidence named but thin, single-match or uncounted; claim outruns the sample.",
  proficient: "Counted evidence over a stated sample, mechanism and trade-off named, falsification check actually run.",
  master: "Prediction made before the event, checked against it, misses explained and the next plan changed because of them.",
};
function artefact(id, title, benchmark, lessonLinks, modules, flow, template, criteria, masteryGate) {
  for (const l of lessonLinks) if (!lessons[l]) throw new Error(id + " -> unknown lesson " + l);
  for (const m of modules) if (!ANALYSIS_MODULES.includes(m)) throw new Error(id + " -> unknown module " + m);
  return { id, title, benchmarkStructure: benchmark, lessonLinks, analysisModules: modules,
    guidedFlow: flow, template, rubric: { axes: RUBRIC_AXES, criteria, levels: LEVELS, passRule: PASS_RULE },
    feedbackProtocol: [
      "Self-grade against the rubric before opening any model or data reveal (commit-before-reveal).",
      "Coach K / rubric scorer feedback is an AI estimate on the written artefact, labelled as such.",
      "Human mentor / assessor review is the ceiling this cannot fake: no accreditation, no observed-practice sign-off."],
    masteryGate,
    honesty: "Preparation evidence for the portfolio; Trequo does not grant licences and this artefact does not set a mastery level." };
}
const artefacts = [
  artefact("opposition-report", "Gegnerbericht: vor, während und nach dem Spiel",
    "PFSA opposition-report structure (pre/mid/post) + Beltagy game analysis; structure only",
    ["a-06", "a-36", "a-39", "p-26", "p-68", "p-96", "p-118"], ["opponent-adjustment", "pressing-ppda"],
    [{ phase: "pre", step: "Stärken zuerst: drei belegte Stärken des Gegners mit Szenen und Zählung aus mindestens zwei Spielen, dann zwei Schwächen mit dem Mechanismus dahinter." },
     { phase: "pre", step: "Vorhersage festlegen: Wie wird der Gegner auf unseren Plan reagieren? Schriftlich, vor dem Spiel, mit Falsifikations-Check." },
     { phase: "mid", step: "Halbzeit: nur drei Zahlen und eine Szene; eine Anpassung benennen und was sie kostet (Trade-off)." },
     { phase: "post", step: "Audit: Vorhersage gegen Wirklichkeit, Treffer und Fehlschlüsse getrennt, eine Änderung für die Trainingswoche." }],
    ["1 Seite Pre-Report (Stärken, Schwächen, Plan, Vorhersage)", "Halbzeit-Notiz (3 Zahlen, 1 Szene, 1 Anpassung)",
     "Post-Audit (Vorhersage vs. Wirklichkeit, Fehlschlüsse, Trainingsfolge)"],
    ["Sample stated (matches, minutes, events) on every claim", "Strengths before weaknesses",
     "Prediction committed before kick-off", "Post-audit names at least one miss"],
    "Unlocks after a-06 + a-36; counts as portfolio evidence toward the A capstone opposition component."),
  artefact("individual-unit-analysis", "Einzel- und Einheitenanalyse: Spieler und Linie belegen",
    "Beltagy individual analysis (unit + individual levels); structure only",
    ["a-07", "a-35", "p-69", "p-74"], ["benchmark-percentile", "cohort-pitfalls", "sample-uncertainty"],
    [{ phase: "baseline", step: "Rollenanforderung zuerst: Was muss diese Position in unserem Modell leisten — dann erst der Spieler dagegen." },
     { phase: "evidence", step: "Mindestens drei Spiele: Aktionen mit und ohne Ball gezählt, Perzentil nur mit benannter Vergleichsgruppe, Stichprobe ausgewiesen." },
     { phase: "unit", step: "Einheit (z. B. Abwehrlinie, Mittelfeld) als System: Abstände, gemeinsame Auslöser, was die Einheit dem Einzelnen abnimmt oder aufbürdet." },
     { phase: "plan", step: "Ein Entwicklungsziel, eine Trainingsform, ein Re-Test-Termin mit derselben Zählweise." },
     { phase: "retest", step: "Re-Test gegen Baseline; Veränderung nur behaupten, wenn sie die Unsicherheit der Stichprobe übersteigt." }],
    ["Rollenprofil (1 Absatz)", "Beleg-Tabelle (3+ Spiele, Zählung, Vergleichsgruppe)", "Einheiten-Lesart",
     "Entwicklungsziel + Trainingsform + Re-Test"],
    ["Role requirements precede player judgement", "Comparison group named for every percentile",
     "Unit effect separated from individual effect", "Re-test uses identical counting"],
    "Counts as portfolio evidence toward the Pro development-case component; safeguarding: youth reports stay developmental, never selection verdicts from one sample."),
  artefact("stats-ladder", "Statistik-Leiter: von der Zahl zur Entscheidung",
    "Coursera Performance Technology + IFI data-analytics ladder (descriptive -> uncertainty -> decision); structure only",
    ["a-02", "a-09", "a-11", "p-23"], ["read-xg", "chance-vs-finishing", "sample-uncertainty", "benchmark-percentile", "opponent-adjustment"],
    [{ phase: "describe", step: "Eine Kennzahl korrekt beschreiben: Definition, Fallzahl, Zeitraum — ohne Deutung." },
     { phase: "uncertainty", step: "Unsicherheitsbereich angeben und sagen, welche Unterschiede damit nicht entscheidbar sind." },
     { phase: "adjust", step: "Gegner- und Spielstand-Bereinigung anwenden oder begründen, warum sie hier fehlt." },
     { phase: "decide", step: "Eine Entscheidung aus der Zahl ableiten, mit der Beobachtung, die sie kippen würde." }],
    ["Kennzahl + Definition + Fallzahl", "Unsicherheit in einem Satz", "Bereinigung / Begründung", "Entscheidung + Kipp-Beobachtung"],
    ["No point value without sample size", "Uncertainty stated in plain words", "Adjustment or explicit omission reason"],
    "Prerequisite artefact before opposition/individual reports are graded above Developing."),
  artefact("coding-template", "Kodier-Vorlage: eigenes Kategoriensystem bauen und prüfen",
    "IFI/Beltagy coding-template training structure; structure only",
    ["a-01", "a-04", "a-35"], ["reading-tracking"],
    [{ phase: "define", step: "Kategorien mit Einschluss- und Ausschlussregeln definieren, je ein Beispiel und ein Gegenbeispiel." },
     { phase: "code", step: "Ein Spiel kodieren; jede Kategorie mit Zeitstempel, keine Kategorie ohne Belegszene." },
     { phase: "reliability", step: "Dieselbe Halbzeit nach 48 Stunden erneut kodieren; Übereinstimmung zählen und Abweichungen an der Definition reparieren, nicht am Ergebnis." },
     { phase: "use", step: "Eine Trainingsentscheidung aus der Kodierung ableiten und ihre Falsifikation benennen." }],
    ["Kategorienbuch (Definition, Beispiel, Gegenbeispiel)", "Kodier-Tabelle mit Zeitstempeln",
     "Reliabilitäts-Check (Übereinstimmung in %)", "Trainingsfolge"],
    ["Every category has an exclusion rule", "Re-code agreement measured, not assumed", "Decision follows from coded counts"],
    "Counts toward Analyse-hub guided completion; templates are reusable in Match Study tagging."),
  artefact("capstone-graded", "Capstone: Frage, Beleg, Eingriff, Prüfung",
    "Capstone/thesis artefact structure across benchmark courses; structure only",
    ["f-48", "a-54", "p-39", "p-72"], ["cohort-pitfalls", "sample-uncertainty"],
    [{ phase: "question", step: "Eine prüfbare Frage aus dem eigenen Spielmodell, mit Baseline-Zählung vor jedem Eingriff." },
     { phase: "intervention", step: "Ein Eingriff (Training, Plan oder Struktur) über mindestens drei Wochen, Änderungen protokolliert." },
     { phase: "evaluation", step: "Gleiche Zählweise danach; Effekt gegen Unsicherheit und Gegnerstärke lesen, Fehlschlüsse benennen." },
     { phase: "defence", step: "Verteidigung in fünf Fragen: Warum diese Frage, warum diese Zählung, was hätte dich widerlegt, was änderst du, was bleibt offen." }],
    ["Frage + Baseline", "Eingriffs-Protokoll (3+ Wochen)", "Auswertung mit Unsicherheit", "Verteidigung (5 Antworten)"],
    ["Baseline before intervention", "Identical counting before/after", "Misses and limits named without prompting"],
    "Sits on CapstoneProtocol unlock (transfer + proficient share); submission completeness there, graded quality here — still not a licence or human-assessor sign-off."),
];
const masterclassIds = masterclasses.map((m) => m.id);
if (!masterclassIds.length || !Object.keys(levelSkills).length) throw new Error("masterclasses/level-descriptors empty");

// ---- 3. Vocabulary depth inserts (authored EN/DE, applied as overlay field) ----
// Audit: Gegenpressing/Restverteidigung/Periodisierung/Trainingszyklus each in
// 1/232 lessons, Datenanalyse in 0. Inserts attach to relevant existing lessons
// as keyTerms + vocabularyNote at load (LicenceMigrationOverlay sibling route);
// authored lesson bodies are not rewritten.
const VOCAB_INSERTS = [
  { term: "Gegenpressing", en: "counterpressing", lessons: ["f-22", "a-09", "p-62"],
    de: "Gegenpressing ist kein Dauerzustand, sondern ein Zeitfenster: In den ersten Sekunden nach Ballverlust ist der Gegner unsortiert, also pressen die nächsten zwei Spieler den Ball und der dritte schließt den Rückpass. Gelingt das nicht sofort, ist der Rückzug in die Ordnung die richtige Entscheidung — wer weiter jagt, öffnet den Raum hinter sich.",
    enText: "Counterpressing is a time window, not a permanent state: in the first seconds after losing the ball the opponent is disorganised, so the nearest two players press the ball and the third screens the back pass. If it does not work immediately, dropping into shape is the right decision — chasing on opens the space behind you." },
  { term: "Restverteidigung", en: "rest defence", lessons: ["p-62", "a-06", "p-118"],
    de: "Restverteidigung entscheidet, ob ein Angriff mutig sein darf: Während die Mannschaft angreift, sichern die Spieler hinter dem Ball Zahl, Abstände und den Weg zum eigenen Tor. Faustregel im Training: Vor jedem Angriff laut benennen, wer absichert — sonst ist der Konter kein Pech, sondern Planungslücke.",
    enText: "Rest defence decides whether an attack may be brave: while the team attacks, the players behind the ball secure numbers, distances and the route to your own goal. Training rule: name who secures before every attack — otherwise the counter is not bad luck, it is a planning gap." },
  { term: "Periodisierung", en: "periodisation", lessons: ["p-30", "a-13", "f-44"],
    de: "Periodisierung heißt, Belastung zu verteilen statt sie zufällig zu sammeln: Harte und leichte Tage, Aufbau- und Entlastungswochen folgen dem Spielplan und dem Zieltermin. Wer jede Woche gleich trainiert, ist nie frisch und nie wirklich belastet — Anpassung braucht den Wechsel.",
    enText: "Periodisation means distributing load instead of collecting it at random: hard and light days, build and deload weeks follow the fixture list and the target date. Training the same every week leaves players never fresh and never truly loaded — adaptation needs the alternation." },
  { term: "Trainingszyklus", en: "training cycle", lessons: ["f-44", "p-30", "a-35"],
    de: "Ein Trainingszyklus verbindet Einheiten zu einem Bogen: ein Ziel, eine Steigerung über Wochen, eine Überprüfung am Ende. Ohne Zyklus ist jede Einheit ein Neustart; mit Zyklus weiß der Trainer, was heute aufgebaut und was nächste Woche geprüft wird.",
    enText: "A training cycle joins sessions into an arc: one goal, progression over weeks, a check at the end. Without a cycle every session restarts; with one, the coach knows what is being built today and what will be tested next week." },
  { term: "Datenanalyse", en: "data analysis", lessons: ["a-02", "a-09", "a-11", "p-23"],
    de: "Datenanalyse beginnt mit der Frage, nicht mit der Tabelle: Welche Entscheidung steht an, welche Zahl könnte sie ändern, welche Stichprobe trägt diese Zahl? Erst dann wird erhoben und geprüft. Wer alles sammelt, beantwortet nichts — und verwechselt am Ende Menge mit Erkenntnis.",
    enText: "Data analysis starts with the question, not the spreadsheet: which decision is pending, which number could change it, and what sample carries that number? Only then do you collect and check. Collecting everything answers nothing — and confuses volume with insight." },
];
for (const v of VOCAB_INSERTS) for (const l of v.lessons)
  if (!lessons[l]) throw new Error("vocab insert " + v.term + " -> unknown lesson " + l);

// ---- 4. Quiz explanations + difficulty metadata (computed, labelled) ----
const cred = readJson("content/credibility-report.json");
const predict = readJson("content/quiz-items.json").items;
let licenceQuiz = 0, licenceWhy = 0; const thinWhy = [], difficulty = [];
const STAGE_BASE = { C: 1, B: 2, A: 3, Pro: 4 };
for (const [id, l] of Object.entries(lessons)) {
  const stage = metaById[id].licenceStage;
  (l.quiz || []).forEach((q, i) => {
    licenceQuiz++;
    const why = String(q.why || q.explanation || "").trim();
    if (why) licenceWhy++;
    if (why.split(/\s+/).length < 15) thinWhy.push({ lessonId: id, index: i, words: why.split(/\s+/).length });
    // Derived default only: licence stage sets the band; a question whose
    // options are all long scenario statements sits one band up. NOT
    // calibrated against learner responses — labelled wherever shown.
    const optWords = (q.opts || q.options || []).map((o) => String(o).split(/\s+/).length);
    const stemWords = String(q.q || q.question || "").split(/\s+/).length;
    const scenario = stemWords >= 22 && optWords.length && Math.min(...optWords) >= 8;
    difficulty.push({ lessonId: id, index: i, licenceStage: stage,
      difficulty: Math.min(5, (STAGE_BASE[stage] || 2) + (scenario ? 1 : 0)),
      basis: "derived-default: licence stage band" + (scenario ? " + scenario options" : "") + "; not response-calibrated" });
  });
}
const notApproved = predict.filter((p) => String(p.approvalStatus || "").startsWith("NOT-APPROVED"))
  .map((p) => ({ id: p.id, lessonId: p.lessonId, approvalStatus: p.approvalStatus }));
const quizAudit = {
  totalQuizQuestionsLedger: cred.totals.quizQuestions,
  licencePath: { lessons: Object.keys(lessons).length, questions: licenceQuiz, withExplanation: licenceWhy,
    thinExplanationsUnder15Words: thinWhy },
  predictCommitReveal: { items: predict.length,
    withRevealAndModelAnswer: predict.filter((p) => p.reveal && p.reveal.anchorClaimExcerpt).length,
    notApprovedOwnerDecisions: notApproved },
  legacy: { questions: cred.totals.quizQuestions - licenceQuiz,
    status: "UNKNOWN in this tree: legacy quiz text lives in js/tracks.js, absent from the base tree; " +
      "sidecar replacements in content/lesson-improvements.json + lesson-revisions-*.json carry explanations, " +
      "but no explanation is fabricated here for a question this tree cannot read." },
  difficultyMetadata: { field: "difficulty (1-5)", count: difficulty.length,
    distribution: difficulty.reduce((a, d) => (a[d.difficulty] = (a[d.difficulty] || 0) + 1, a), {}),
    honesty: "Derived defaults for filtering/ordering only; no item-response calibration exists yet. " +
      "Replace per-item when learner response data exists; never present as measured difficulty.",
    items: difficulty },
};

// ---- 5. Next-step chain + glossary/artefact pointers ----
// Authored glossary links added 2026-12-25 (content-data lane) for the 13
// licence lessons whose text matches none of the 41 derived terms; encoded
// here so regeneration reproduces the shipped file instead of dropping them.
const GLOSSARY_OVERRIDES = {
  "f-12": ["Matchplan", "Halbzeitansprache", "Kommunikation"],
  "f-30": ["Führung", "Kommunikation", "Reflexion"],
  "a-18": ["Belastungssteuerung", "Regeneration", "Kinderschutz"],
  "a-27": ["Führung", "Kommunikation", "Reflexion"],
  "a-42": ["Matchplan", "Mannschaftstaktik", "Umschalten"],
  "a-46": ["Datenanalyse", "Videoanalyse", "Gegneranalyse"],
  "p-24": ["Führung", "Kommunikation", "Individualisierung"],
  "p-27": ["Gegneranalyse", "Matchplan", "Videoanalyse"],
  "p-29": ["Belastungssteuerung", "Regeneration", "Kinderschutz"],
  "p-39": ["Reflexion", "Videoanalyse", "Datenanalyse"],
  "p-45": ["Scouting", "Spielidee", "Mannschaftstaktik"],
  "p-88": ["Matchplan", "Mannschaftstaktik", "Umschalten"],
  "p-119": ["Gegneranalyse", "Matchplan", "Pressing"],
};
const order = [];
for (const t of tracks) for (const e of t.lessons || []) order.push({ track: t, id: typeof e === "string" ? e : e.id });
if (order.length !== Object.keys(lessons).length) throw new Error("track order != lessons");
const termsByLesson = {}, artefactsByLesson = {}, specialistByLesson = {};
// Reverse artefact pointers must mirror the CURRENT shipped lessonLinks
// (graded-artefacts.json + specialist-mini-tracks.json, H slice union
// 81/232), not this file's older hardcoded artefact list above: read the
// owned content files fail-closed so regeneration cannot revert the sync.
const currentGraded = readJson("content/graded-artefacts.json").artefacts;
const currentSpecialist = readJson("content/specialist-mini-tracks.json").artefacts;
if (!Array.isArray(currentGraded) || !currentGraded.length ||
    !Array.isArray(currentSpecialist) || !currentSpecialist.length)
  throw new Error("current artefact lessonLinks missing; refusing stale reverse pointers");
for (const g of glossary) for (const id of g.lessons) (termsByLesson[id] ||= []).push(g.term);
for (const v of VOCAB_INSERTS) for (const id of v.lessons)
  if (!(termsByLesson[id] ||= []).includes(v.term)) termsByLesson[id].push(v.term);
for (const [id, terms] of Object.entries(GLOSSARY_OVERRIDES)) {
  if (!lessons[id]) throw new Error("glossary override -> unknown lesson " + id);
  for (const t of terms) if (!(termsByLesson[id] ||= []).includes(t)) termsByLesson[id].push(t);
}
for (const a of currentGraded) for (const id of a.lessonLinks) (artefactsByLesson[id] ||= []).push(a.id);
for (const a of currentSpecialist) for (const id of a.lessonLinks) (specialistByLesson[id] ||= []).push(a.id);
const licenceNextStep = order.map((cur, i) => {
  const l = lessons[cur.id], m = metaById[cur.id], nxt = order[i + 1] || null;
  return { id: cur.id, track: cur.track.id, pathway: "licence", licenceStage: m.licenceStage,
    prerequisites: m.prerequisites,
    artefact: l.practicalTask, transferChallenge: l.transferChallenge, quizQuestions: (l.quiz || []).length,
    glossaryTerms: (termsByLesson[cur.id] || []).sort(), gradedArtefacts: artefactsByLesson[cur.id] || [],
    specialistArtefacts: specialistByLesson[cur.id] || [],
    feedbackPrompt: "Vergleiche deine Entscheidung in \"" + l.title + "\" mit dem ersten Lehrpunkt dieser Lektion (\"" +
      (l.teachingPoints || [])[0] + "\"): Nenne eine Übereinstimmung, eine Lücke und eine konkrete Korrektur für deine nächste Einheit.",
    next: nxt ? { id: nxt.id, track: nxt.track.id, kind: nxt.track.id === cur.track.id ? "next-lesson" : "next-track-first-lesson" }
              : { id: null, track: null, kind: "terminal-artefact",
                  note: "Last licence-path lesson: finish the capstone-graded artefact, then Analyse hub / masterclasses as unguided next step." } };
});

// Legacy lessons (tracks t1-t8, 338): previously no next pointer at all.
// Derivation is deterministic and labelled: sequence = shipped curriculum
// track order (android assets curriculum.json, read-only input here; the
// exporter owns that file), artefact/transfer/quiz = the lesson's own
// recorded fields, feedback prompt names its own title + first teaching
// point. Prerequisites are not recorded for legacy lessons, so the field
// stays empty rather than inventing a dependency. The last legacy lesson
// points at f-01, the first licence lesson, following shipped track
// numbering t1..t12; that is a sequence pointer, not a prerequisite claim.
// 170 legacy lessons are re-homed into t10/t11 at load by the migration
// overlay; those rows carry migrationTarget and their pointer still
// follows home-track sequence, which derivedFrom states explicitly.
const curriculum = readJson("android/app/src/main/assets/curriculum.json");
const migrationDoc = readJson("content/licence-migration.json");
const migrationTarget = {};
for (const [target, ids] of Object.entries(migrationDoc.moves || {}))
  for (const id of ids) {
    if (migrationTarget[id]) throw new Error("migration id in two targets: " + id);
    migrationTarget[id] = target;
  }
const legacyOrder = [];
for (const t of curriculum.tracks) {
  if (!/^t[1-8]$/.test(t.id)) continue;
  for (const e of t.lessons || []) legacyOrder.push({ track: t.id, id: e.id });
}
if (legacyOrder.length !== 338) throw new Error("expected 338 legacy lessons, got " + legacyOrder.length);
if (new Set(legacyOrder.map((e) => e.id)).size !== legacyOrder.length)
  throw new Error("duplicate legacy lesson id in curriculum asset");
const legacyNextStep = legacyOrder.map((cur, i) => {
  const l = curriculum.lessons[cur.id];
  if (!l || lessons[cur.id]) throw new Error("legacy id missing or licence overlap: " + cur.id);
  if (!l.title || !(l.teachingPoints || [])[0] || !l.practicalTask || !l.transferChallenge || !(l.quiz || []).length)
    throw new Error("legacy lesson missing title/teachingPoint/practicalTask/transfer/quiz: " + cur.id);
  const nxt = legacyOrder[i + 1] || null;
  const row = { id: cur.id, track: cur.track, pathway: "legacy", licenceStage: null,
    prerequisites: [],
    artefact: l.practicalTask, transferChallenge: l.transferChallenge, quizQuestions: l.quiz.length,
    glossaryTerms: [], gradedArtefacts: [], specialistArtefacts: [],
    feedbackPrompt: "Compare your decision in \"" + l.title + "\" with the first teaching point of this lesson (\"" +
      l.teachingPoints[0] + "\"): name one match, one gap and one concrete correction for your next session.",
    derivedFrom: "shipped curriculum track order + this lesson's own title, first teaching point, " +
      "practical task and transfer challenge; glossary/graded indexes are licence-path only, " +
      "so those pointers stay empty here rather than invented" +
      (migrationTarget[cur.id]
        ? "; re-homed into " + migrationTarget[cur.id] + " at load by the B/A migration overlay, " +
          "pointer follows home-track (" + cur.track + ") sequence"
        : ""),
    next: nxt ? { id: nxt.id, track: nxt.track, kind: nxt.track === cur.track ? "next-lesson" : "next-track-first-lesson" }
              : { id: licenceNextStep[0].id, track: licenceNextStep[0].track, kind: "next-track-first-lesson",
                  note: "Legacy tracks t1-t8 end here; the licence pathway (t9, UEFA C) begins with " +
                    licenceNextStep[0].id + ". Sequence pointer in shipped track order, not a prerequisite claim." } };
  if (migrationTarget[cur.id]) row.migrationTarget = migrationTarget[cur.id];
  return row;
});
for (const id of Object.keys(migrationTarget))
  if (!legacyNextStep.some((r) => r.id === id)) throw new Error("migration id not a legacy lesson: " + id);
const nextStep = [...legacyNextStep, ...licenceNextStep];
if (nextStep.length !== 570) throw new Error("expected 570 next-step rows, got " + nextStep.length);

// ---- 6. B/A migration mapping (runtime overlay data) ----
// The 85+85 mapped ids were filled from the owner's mapping source on
// 2026-12-24 and live in content/licence-migration.json. This generator
// preserves that file verbatim (validated) instead of re-emitting the
// empty placeholder it wrote before the mapping existed — regenerating
// must never silently un-migrate 170 lessons.
const migration = migrationDoc;
if (!migration.moves || (migration.moves.t10 || []).length !== 85 ||
    (migration.moves.t11 || []).length !== 85)
  throw new Error("licence-migration.json must carry 85+85 mapped ids; refusing to overwrite it");

fs.mkdirSync(outDir, { recursive: true });
const write = (name, doc) => fs.writeFileSync(path.join(outDir, name), JSON.stringify(doc, null, 1) + "\n", "utf8");
// Integration 2026-12-24: content/glossary.json (85 terms) and
// content/graded-artefacts.json (bilingual) are owned by the W1 premium
// merge (tools/build-premium-pathways.py); this generator's 41-term list
// still feeds the next-step glossary pointers below, but it must not
// overwrite the unified files.
write("lesson-next-step.json", { schemaVersion: 3, generatedBy: "tools/build-content-gaps.js (lane 6 + content-data-2 B)",
  note: "Forward pointer + artefact + feedback prompt for all 570 lessons in shipped track order t1-t12 " +
    "(338 legacy derived-and-labelled + 232 licence authored); glossary/graded/specialist pointers licence-path only " +
    "and exact reverse of artefact lessonLinks (graded 45/232, specialist 39/232, union 81/232); one terminal, no dead ends.",
  count: nextStep.length, legacyCount: legacyNextStep.length, licenceCount: licenceNextStep.length,
  lessons: nextStep });
// (graded-artefacts.json: see glossary note above.)
write("vocabulary-inserts.json", { schemaVersion: 1, generatedBy: "tools/build-content-gaps.js (lane 6)",
  note: "Authored EN/DE vocabulary depth inserts, applied at load as keyTerms/vocabularyNote overlay; lesson bodies unchanged. Checked for personal use.",
  count: VOCAB_INSERTS.length, inserts: VOCAB_INSERTS });
write("quiz-explanations-audit.json", { schemaVersion: 1, generatedBy: "tools/build-content-gaps.js (lane 6)", ...quizAudit });
write("licence-migration.json", migration);
console.log("PASS glossary=" + glossary.length + " nextStep=" + nextStep.length +
  " (legacy=" + legacyNextStep.length + " licence=" + licenceNextStep.length + ")" +
  " artefacts=" + artefacts.length + " quiz=" + licenceQuiz + "/" + licenceWhy +
  " predictNotApproved=" + notApproved.length +
  " tracks=" + tracks.map((t) => t.id + ":" + (t.lessons || []).length).join(","));
