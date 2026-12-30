// B track (Phase 2, UEFA B) — 10 new lessons in 2 blocks (goalkeeping b-01–b-06,
// set pieces b-07–b-10). Authored in js/b/b-gk.js and js/b/b-set.js; this file
// only declares the track entry and the merge. Loaded together with the block
// files by tools/export-curriculum.js, tools/check-content-quality.js and
// tests/lesson-source-repairs.test.js (see docs/redesign/06-phase2-format-spec.md §4).
// Count assertions: 10 tracks, 402 lessons (344 existing + 48 Foundation + 10 B).
// The blueprint's B total is 95: 85 existing lessons are MAPPED to B in
// docs/redesign/b-track-mapping.md (triage pass, 4 Dec 2026) and move into this
// track in the later track-migration step that edits js/tracks.js; this track
// lists only the 10 new lessons, so every lesson still appears exactly once.
const B_TRACK = {
  id: "t10",
  num: 10,
  stage: "Application",
  name: "UEFA B — Torwart und Standards",
  purpose: "Von der Theorie in die Anwendung: Wer die 10 Lektionen dieses Tracks durchgearbeitet hat, integriert den Torwart in Abwehr und Aufbau, entscheidet Flanken, 1-gegen-1 und Verteilung nach klaren Regeln — und organisiert Standards (Ecken, Freistöße, Einwürfe) als Routinen mit erstem Ball, zweitem Ball und Absicherung, in beobachteten Einheiten geprüft.",
  source: "FA Education, UEFA B syllabus (FA Education course listings, eventspace.thefa.com); IFAB Laws of the Game 2026/27; UEFA Coaching Convention 2020 (Art. 11, Art. 24)",
  outcomes: [
    "Du integrierst den Torwart in die Abwehrkette: Stellung, Ansage und erster Pass sind trainierte Absprachen.",
    "Du entscheidest Flanken, Schüsse und 1-gegen-1 nach prüfbaren Regeln — und kennst die Grenzen aus Law 12.",
    "Du organisierst Ecken, Freistöße und Einwürfe als Routinen mit erstem Ball, zweitem Ball und Absicherung.",
    "Du belegst dein Können in beobachteten Einheiten: Die B-Prüfung bewertet eine praktische Einheit und einen Spielanalyse-Bericht (Convention 2020, Art. 11)."
  ],
  competencies: [
    "Torwart in Abwehr und Aufbau integrieren (Stellung, Ansage, erster Pass, Verteilung)",
    "Flanken, Schüsse und 1-gegen-1 nach prüfbaren Regeln entscheiden und trainieren",
    "Standards als Routinen organisieren (Ecken, Freistöße, Einwürfe — Angriff und Verteidigung)",
    "Beobachtete Einheiten halten und auswerten (B-Prüfung: praktische Einheit, Spielanalyse)"
  ],
  masteryCriteria: [
    "Alle 10 Lektionen auf Mastery 2 (Proficient) und mindestens 3 auf Mastery 3 (Mastered).",
    "Mindestens eine Lektion auf Mastery 3 in jedem der beiden Blöcke (Torwart, Standards).",
    "Mindestens eine beobachtete Einheit mit Torwart- oder Standard-Schwerpunkt, mit Nachgespräch und Entwicklungsplan."
  ],
  capstone: "Deine B-Probe-Einheit: eine beobachtete Einheit mit Torwart- oder Standard-Schwerpunkt (b-01–b-10), mit Spielanalyse-Bericht nach Convention 2020, Art. 11 — die Vorbereitung auf die B-Prüfung.",
  revision: "Nach dem Track: Wiederhole die Entscheidungsprotokolle aus b-02 (Flanken), b-03 (erster Pass) und b-07 (Ecken verteidigen) an echten Einheiten, bevor du in den A-Track gehst. Die B-Track-Mapping (docs/redesign/b-track-mapping.md) zeigt, welche 85 bestehenden Lektionen als Nächstes in diesen Track wandern.",
  evidenceBasis: "FA UEFA B syllabus (FA Education course listings, eventspace.thefa.com — Goalkeeping, Set plays); IFAB Laws of the Game 2026/27 (Law 12, 13, 15, 17); UEFA Coaching Convention 2020 (Art. 11 Assessment, Art. 24: UEFA B 120 Stunden).",
  prerequisites: ["t9"],
  lessons: [
    { id: "b-01", name: "Der Torwart als Teil der Abwehrkette" },
    { id: "b-02", name: "Flanken verteidigen: kommen oder bleiben" },
    { id: "b-03", name: "Ballbesitz vom Torwart aus: der erste Pass entscheidet" },
    { id: "b-04", name: "Schüsse halten: Stellungsspiel und zweite Bälle" },
    { id: "b-05", name: "Der Torwart als elfter Feldspieler" },
    { id: "b-06", name: "1-gegen-1 und die Entscheidung danach" },
    { id: "b-07", name: "Ecken verteidigen: erster Ball, zweiter Ball, Konter" },
    { id: "b-08", name: "Ecken angreifen: Routinen, zweiter Ball, Konterpressing" },
    { id: "b-09", name: "Freistöße: Mauer, Routinen, schnelle Ausführung" },
    { id: "b-10", name: "Einwürfe als Standardsituation" }
  ]
};
const B_LESSONS = Object.assign({},
  B_BLOCK_GK.lessons, B_BLOCK_SET.lessons);
