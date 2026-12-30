// A track (Phase 2, UEFA A) — 55 new lessons in 5 blocks (data a-01–a-12,
// sports science a-13–a-24, psychology a-25–a-34, analysis & game management
// a-35–a-46, communication & feedback a-47–a-55). Authored in js/a/a-data.js,
// js/a/a-science.js, js/a/a-psych.js, js/a/a-analysis.js and js/a/a-comm.js; this file
// only declares the track entry and the merge. Loaded together with the block
// files by tools/export-curriculum.js, tools/check-content-quality.js and
// tests/lesson-source-repairs.test.js (see docs/redesign/06-phase2-format-spec.md §4).
// Count assertions: 11 tracks, 457 lessons (344 existing + 48 Foundation + 10 B + 55 A).
// The blueprint's A total is 140: 85 existing lessons are MAPPED to A in
// docs/redesign/a-track-mapping.md (triage pass, 4 Dec 2026) and move into this
// track in the later track-migration step that edits js/tracks.js; this track
// lists only the 55 new lessons, so every lesson still appears exactly once.
// NOTE (assembler, 4 Dec 2026): tracks-a-meta.json was written by the part-1 lane for
// 24 lessons / 2 blocks (name "UEFA A — Daten und Sportwissenschaft", purpose /
// masteryCriteria / capstone / revision all say 24). The meta's identity fields
// (t11, num 11, stage Mastery, prerequisites ["t10"]) are used verbatim; the prose
// below is adapted to 55 lessons / 5 blocks — name widened, purpose rewritten, two
// outcomes + two competencies added (psychology, communication), masteryCriteria /
// capstone / revision re-counted, evidenceBasis + source extended with FA CL422,
// IFAB Laws 3/11/12/15 and Abrahams. See MANIFEST.md for the before/after list.
const A_TRACK = {
  id: "t11",
  num: 11,
  stage: "Mastery",
  name: "UEFA A — Daten, Sportwissenschaft, Psychologie und Kommunikation",
  purpose: "Vom Anwenden zum Meistern: Wer die 55 Lektionen dieses Tracks durchgearbeitet hat, analysiert Spiele und Gegner mit Video, Ereignis- und Trackingdaten nach prüfbaren Regeln, steuert Belastung, Schnelligkeit, Kraft, Ausdauer, Verletzungsprävention, Return-to-Play, Regeneration, Ernährung und Monitoring als System, liest Motivation, Selbstvertrauen und Teamdynamik und führt über Coaching-Stile, Fragen und Feedback — in beobachteten Einheiten auf A-Niveau geprüft.",
  source: "FA Education, UEFA A syllabus (FA Education course listings, eventspace.thefa.com); FA UEFA A Licence CL422 (FA Education course listings, eventspace.thefa.com); UEFA Coaching Convention 2020 (Art. 11, Art. 24); IFAB Laws of the Game 2026/27 (Law 3, Law 11, Law 12, Law 13, Law 15, Law 17); Dan Abrahams, The Soccer Brain",
  outcomes: [
    "Du analysierst Spiele und Gegner mit Video, Ereignis- und Trackingdaten: Jede Zahl wird geprüft, bevor sie eine Entscheidung trägt.",
    "Du misst deine Spielidee und deine Standards: Jedes Prinzip bekommt eine Zahl, jede Routine einen Beleg.",
    "Du steuerst Belastung, Mikrozyklus, Schnelligkeit, Kraft und Ausdauer als System — mit Abstand zum Spiel.",
    "Du beugst Verletzungen vor, führst Spieler in Stufen zurück, planst Regeneration, Ernährung und Monitoring — und arbeitest mit Physio, Athletik und Arzt in festen Rollen.",
    "Du liest Motivation, Selbstvertrauen und Teamdynamik: 4C, Challenge-State und die 1%-Regel werden zu Gewohnheiten im Training, nicht zu Slogans — und nach dem Fehler entscheidet, was du sagst.",
    "Du führst über Kommunikation: Coaching-Stile, Fragen und Feedback nach klaren Regeln — konkret, zeitnah, eine Sache — und verwaltest Führung, Rückstand und Halbzeit nach den vier Prüfkriterien der A-Prüfung."
  ],
  competencies: [
    "Video-, Ereignis- und Trackingdaten lesen und in prüfbare Diagnosen übersetzen (Match Analysis)",
    "Gegner- und Einzelspieleranalyse mit Belegen schreiben und in Game Management übersetzen",
    "Belastung, Mikrozyklus, Schnelligkeit, Kraft und Ausdauer als System steuern (Fitness Programming)",
    "Prävention, Return-to-Play, Regeneration, Ernährung, Monitoring und Staff-Arbeit verantworten",
    "Motivation, Selbstvertrauen und Teamdynamik lesen und trainieren (4C, Challenge-State, 1%-Regel, Kapitän und Führungsspieler, mentale Spielvorbereitung)",
    "Kommunikation und Feedback strukturieren (Coaching-Stile, Fragen, Feedback-Regeln, Gruppe oder einzeln, Staff- und Stakeholder-Kommunikation)"
  ],
  masteryCriteria: [
    "Alle 55 Lektionen auf Mastery 2 (Proficient) und mindestens 6 auf Mastery 3 (Mastered).",
    "Mindestens eine Lektion auf Mastery 3 in jedem der fünf Blöcke (Daten, Sportwissenschaft, Psychologie, Analyse, Kommunikation).",
    "Mindestens eine beobachtete Einheit mit Daten-, Sportwissenschafts-, Psychologie-, Analyse- oder Kommunikations-Schwerpunkt, mit Nachgespräch und Entwicklungsplan."
  ],
  capstone: "Deine A-Probe-Einheit: eine beobachtete Einheit mit Daten-, Sportwissenschafts-, Psychologie-, Analyse- oder Kommunikations-Schwerpunkt (a-01–a-55), mit Analyse-Briefing und Belastungsplan nach Convention 2020, Art. 11 — die Vorbereitung auf die A-Prüfung.",
  revision: "Nach dem Track: Wiederhole die Entscheidungsprotokolle aus a-02 (Ereignisdaten), a-09 (Live-Analyse) und a-13 (Belastungssteuerung) an echten Einheiten, bevor du in den Pro-Track gehst. Die A-Gesamtzahl ist 140 Lektionen (Blueprint §2.3); dieser Track schreibt die 55 Lektionen der fünf A-Lücken (Daten ~12, Sportwissenschaft ~12, Psychologie 10, Analyse 12, Kommunikation 9) neu.",
  evidenceBasis: "FA UEFA A syllabus (FA Education course listings, eventspace.thefa.com — Theory: match analysis, principles & systems of play, fitness & diet; Practical: game management, set plays); FA UEFA A Licence CL422 (4 practical sessions; 4 assessment areas Organisation / Session Management / Diagnosis / Communication; pass 200 marks total); UEFA Coaching Convention 2020 (Art. 11 Assessment, Art. 24: UEFA A 180 Stunden); IFAB Laws of the Game 2026/27 (Law 3, Law 11, Law 12, Law 13, Law 15, Law 17); Dan Abrahams, The Soccer Brain (4 claims source-verified, Stage 2, 4 Dec 2026).",
  prerequisites: ["t10"],
  lessons: [
    { id: "a-01", name: "Videoanalyse: vom Spiel zum Clip — was du filmst und warum" },
    { id: "a-02", name: "Ereignisdaten lesen: xG, Passketten und PPDA richtig einordnen" },
    { id: "a-03", name: "Trackingdaten lesen: Laufleistung, Sprints und Positionsdaten" },
    { id: "a-04", name: "Taggen, was zählt: ein Kategoriensystem für deine Videoanalyse" },
    { id: "a-05", name: "Die eigene Spielidee messen: Prinzipien in Zahlen übersetzen" },
    { id: "a-06", name: "Gegneranalyse: Muster finden und Schwächen belegen" },
    { id: "a-07", name: "Einzelspieleranalyse: Stärken und Schwächen mit Video belegen" },
    { id: "a-08", name: "Standards analysieren: Ecken und Freistöße in Daten und Video" },
    { id: "a-09", name: "Live-Analyse am Spieltag: Halbzeit-Entscheidungen aus Daten" },
    { id: "a-10", name: "Analysten-Workflow: vom Rohvideo zum Trainerbriefing" },
    { id: "a-11", name: "Daten präsentieren: so dass Trainer und Spieler sie verstehen" },
    { id: "a-12", name: "Datenfehler und Grenzen: Stichprobe, Kontext und falsche Schlüsse" },
    { id: "a-13", name: "Belastungssteuerung: externe Last, interne Last und das Verhältnis" },
    { id: "a-14", name: "Der Mikrozyklus: eine Trainingswoche im Spielrhythmus planen" },
    { id: "a-15", name: "Schnelligkeit trainieren: Sprinten, Antritt und Richtungswechsel" },
    { id: "a-16", name: "Krafttraining für Fußballer: was wirkt und was den Sprint kostet" },
    { id: "a-17", name: "Ausdauer im Fußball: intermittierende Belastung und wiederholte Sprints" },
    { id: "a-18", name: "Verletzungen vorbeugen: Risikofaktoren erkennen und Screening nutzen" },
    { id: "a-19", name: "Return-to-Play: nach der Verletzung zurück in die Mannschaft" },
    { id: "a-20", name: "Regeneration und Schlaf: Erholung als Trainingsfaktor" },
    { id: "a-21", name: "Ernährung im Fußball: Energiebedarf und Makronährstoffe" },
    { id: "a-22", name: "Spieltag-Ernährung: Essen, Trinken und Timing rund ums Spiel" },
    { id: "a-23", name: "Monitoring: GPS, Herzfrequenz, RPE und Wellness-Fragebögen" },
    { id: "a-24", name: "Staff-Arbeit: Physio, Athletik und Arzt — Rollen, Übergaben, Entscheidungen" },
    { id: "a-25", name: "Motivation lesen: Was treibt diesen Spieler an?" },
    { id: "a-26", name: "Selbstvertrauen: kleine Siege, die tragen" },
    { id: "a-27", name: "4C im Training: vom Slogan zur Gewohnheit" },
    { id: "a-28", name: "Challenge oder Threat: Druck in Energie verwandeln" },
    { id: "a-29", name: "Rollen, Normen, Hierarchie: Wie Teams wirklich funktionieren" },
    { id: "a-30", name: "Konflikt im Team: ansprechen, klären, weitermachen" },
    { id: "a-31", name: "Die 1%-Regel: kleine Verbesserungen, die sich summieren" },
    { id: "a-32", name: "Nach dem Fehler: was du sagst, entscheidet, was passiert" },
    { id: "a-33", name: "Kapitän und Führungsspieler: Führung verteilen, nicht befehlen" },
    { id: "a-34", name: "Mentale Spielvorbereitung: Prozessziele statt Ergebnisfixierung" },
    { id: "a-35", name: "Videoanalyse: vom Clip zur Trainingsaktion" },
    { id: "a-36", name: "Der Spielanalyse-Bericht: eine Seite, die etwas ändert" },
    { id: "a-37", name: "Event-Daten lesen: was Pässe, Pressing und Abschlüsse wirklich sagen" },
    { id: "a-38", name: "Tracking-Daten: Raum, Tempo und Kompaktheit messen" },
    { id: "a-39", name: "Scouting: aus jedem Muster eine Maßnahme" },
    { id: "a-40", name: "Phasen-Review: wo das Spielmodell gebrochen ist" },
    { id: "a-41", name: "Standards auswerten: erster Ball, zweiter Ball, Konter" },
    { id: "a-42", name: "Wechsel als Steuerung: wann, wen, warum" },
    { id: "a-43", name: "Führung verwalten: 1:0 in den letzten zehn Minuten" },
    { id: "a-44", name: "Rückstand: Risiko erhöhen, ohne die Ordnung zu verlieren" },
    { id: "a-45", name: "Halbzeit: zwei bis drei Aktionen, ein ruhiger Cue" },
    { id: "a-46", name: "Mit dem Analysten arbeiten: Fragen stellen, die man beantworten kann" },
    { id: "a-47", name: "Coaching-Stile: wann du sagst, wann du fragst" },
    { id: "a-48", name: "Fragen, die denken lassen: statt Anweisung, eine Frage" },
    { id: "a-49", name: "Feedback, das ankommt: konkret, zeitnah, eine Sache" },
    { id: "a-50", name: "Feedback nach dem Fehler: Entscheidung kritisieren, nicht die Person" },
    { id: "a-51", name: "Gruppe oder einzeln: wo Feedback hingehört" },
    { id: "a-52", name: "Staff-Kommunikation: wer was weiß, bevor das Spiel beginnt" },
    { id: "a-53", name: "Stakeholder: Eltern, Vorstand, Presse — klar und ruhig" },
    { id: "a-54", name: "Die vier Prüfkriterien: woran die A-Prüfung dich misst" },
    { id: "a-55", name: "Der Review-Zyklus: beobachten, notieren, besprechen, ändern" }
  ]
};
const A_LESSONS = Object.assign({},
  A_BLOCK_DATA.lessons, A_BLOCK_SCIENCE.lessons, A_BLOCK_PSYCH.lessons,
  A_BLOCK_ANALYSIS.lessons, A_BLOCK_COMM.lessons);
