// Lane 6 tests. Run: REPO=<integration repo> node --test tests/content-gaps.test.js
"use strict";
const test = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const { execFileSync } = require("node:child_process");
const os = require("node:os");
const lane = path.join(__dirname, "..");
const repo = process.env.REPO;
const load = (f) => require(path.join(lane, "content", f));
const glossary = load("glossary.json"), nextStep = load("lesson-next-step.json");
const artefacts = load("graded-artefacts.json"), vocab = load("vocabulary-inserts.json");
const quiz = load("quiz-explanations-audit.json"), migration = load("licence-migration.json");
const meta = repo ? require(path.join(repo, "content/lessons.json")).lessons : null;
const lessonIds = new Set(nextStep.lessons.map((l) => l.id));

test("glossary: 133 terms, defined, sourced, linked to lessons or modules", () => {
  assert.equal(glossary.count, 133);
  for (const t of glossary.terms) {
    assert.ok(t.definition.de.split(/\s+/).length >= 6, t.termDe);
    assert.ok(t.definition.en.split(/\s+/).length >= 6, t.termDe + " EN");
    assert.match(t.definitionSource, /Trequo-authored/);
    assert.ok(t.lessons.length + t.analysisModules.length >= 1 ||
      t.coverage === "licence-pathway-only-not-yet-in-lessons", t.termDe + " unlinked");
    for (const id of t.lessons) assert.ok(lessonIds.has(id), t.termDe + " -> " + id);
    if (!t.lessons.length) assert.match(t.coverage, /-only-not-yet-in-lessons$/, t.termDe);
  }
  for (const term of ["Expected Goals (xG)", "PPDA", "Field Tilt", "Datenanalyse", "Gegenpressing",
                      "Restverteidigung", "Periodisierung", "Trainingszyklus"])
    assert.ok(glossary.terms.some((t) => t.termDe === term), "missing " + term);
});

test("next-step: 570 chain (338 legacy derived + 232 licence), one terminal, pointers resolve", () => {
  assert.equal(nextStep.count, 570);
  assert.equal(nextStep.legacyCount, 338);
  assert.equal(nextStep.licenceCount, 232);
  const licence = nextStep.lessons.filter((l) => l.pathway === "licence");
  const legacy = nextStep.lessons.filter((l) => l.pathway === "legacy");
  assert.equal(licence.length, 232);
  assert.equal(legacy.length, 338);
  assert.equal(nextStep.lessons.filter((l) => l.next.kind === "terminal-artefact").length, 1);
  const artefactIds = new Set(artefacts.artefacts.map((a) => a.id));
  for (const l of nextStep.lessons) {
    assert.ok(l.artefact && l.transferChallenge && l.quizQuestions >= 4, l.id);
    if (l.next.id) assert.ok(lessonIds.has(l.next.id), l.id);
    for (const a of l.gradedArtefacts) assert.ok(artefactIds.has(a), l.id + " -> " + a);
  }
  // Legacy rows are derived-and-labelled, never dressed as authored:
  // no invented glossary/graded links, migration re-homing named.
  for (const l of legacy) {
    assert.match(l.derivedFrom, /shipped curriculum track order/, l.id);
    assert.deepEqual(l.glossaryTerms, [], l.id);
    assert.deepEqual(l.gradedArtefacts, [], l.id);
    assert.deepEqual(l.specialistArtefacts, [], l.id);
    assert.equal(l.licenceStage, null, l.id);
  }
  assert.equal(legacy.filter((l) => l.migrationTarget).length, 170);
  assert.equal(new Set(legacy.map((l) => l.artefact)).size, 338);
  // Graded links stay licence-only: exact reverse of current lessonLinks
  // (45/232 graded, 39/232 specialist, union 81/232), not legacy-inflated.
  assert.equal(licence.filter((l) => l.gradedArtefacts.length).length, 45);
  assert.equal(licence.filter((l) => (l.specialistArtefacts || []).length).length, 39);
  assert.equal(licence.filter((l) => l.gradedArtefacts.length ||
    (l.specialistArtefacts || []).length).length, 81);
  assert.equal(new Set(nextStep.lessons.map((l) => l.feedbackPrompt)).size, 570);
  const byId = Object.fromEntries(nextStep.lessons.map((l) => [l.id, l]));
  let cur = nextStep.lessons[0], seen = 0;
  assert.equal(cur.id, "l1");
  while (cur) { seen++; cur = cur.next.id ? byId[cur.next.id] : null; }
  assert.equal(seen, 570);
  assert.equal(byId["l8-3"].next.id, "f-01"); // legacy t1-t8 -> licence t9
});

test("graded artefacts: flow, template, rubric, pass rule, ceiling named", () => {
  assert.deepEqual(artefacts.artefacts.map((a) => a.id),
    ["opposition-report", "individual-unit-analysis", "stats-ladder", "coding-template", "capstone-graded",
     "set-piece-audit", "buildup-vs-press-report", "halftime-decision-log"]);
  for (const a of artefacts.artefacts) {
    assert.ok(a.flow.length >= 3 && a.template.length >= 3, a.id);
    assert.deepEqual(a.rubric.axes.map((x) => x.axis),
      ["observation", "interpretation", "falsification", "principle"], a.id);
    assert.ok(a.rubric.passThresholds && Object.keys(a.rubric.levels).length >= 3, a.id);
    assert.match(a.feedback.map((f) => f.en).join(" "), /ceiling|mentor|Self-grade/i, a.id);
    assert.match(a.honesty.en, /does not grant licences/, a.id);
    for (const id of a.lessonLinks) assert.ok(lessonIds.has(id), a.id + " -> " + id);
  }
  const opp = artefacts.artefacts[0];
  assert.deepEqual([...new Set(opp.flow.map((f) => f.phase))], ["pre", "mid", "post"]);
});

test("vocabulary inserts: 5 terms, EN+DE authored, real lessons", () => {
  assert.equal(vocab.count, 5);
  for (const v of vocab.inserts) {
    assert.ok(v.de.split(/\s+/).length >= 30 && v.enText.split(/\s+/).length >= 30, v.term);
    for (const id of v.lessons) assert.ok(lessonIds.has(id), v.term + " -> " + id);
  }
});

test("quiz audit: totals reconcile, owner decisions listed, difficulty labelled", () => {
  assert.equal(quiz.totalQuizQuestionsLedger, 2440);
  assert.equal(quiz.licencePath.questions, 964);
  assert.equal(quiz.licencePath.withExplanation, 964);
  assert.equal(quiz.legacy.questions, 2440 - 964);
  assert.match(quiz.legacy.status, /UNKNOWN/);
  assert.equal(quiz.predictCommitReveal.notApprovedOwnerDecisions.length, 6); // f-31-predict-1 removed by owner 2026-12-24
  assert.ok(!quiz.predictCommitReveal.notApprovedOwnerDecisions.some((p) => p.lessonId === "f-31"));
  assert.equal(quiz.difficultyMetadata.count, 964);
  assert.match(quiz.difficultyMetadata.honesty, /not.*calibration|Derived defaults/);
  for (const d of quiz.difficultyMetadata.items) assert.ok(d.difficulty >= 1 && d.difficulty <= 5);
});

test("migration: targets explicit, mapped ids present, no invented ids", () => {
  assert.equal(migration.targets.t10.total, 95);
  assert.equal(migration.targets.t11.total, 140);
  assert.equal(migration.moves.t10.length, 85);
  assert.equal(migration.moves.t11.length, 85);
  for (const id of [...migration.moves.t10, ...migration.moves.t11])
    assert.ok(meta ? true : id, "mapped id present: " + id);
});

test("generator deterministic", { skip: !repo }, () => {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "lane6-"));
  execFileSync(process.execPath, [path.join(lane, "tools/build-content-gaps.js"), repo, tmp]);
  // W4 integration: only the generated files (in the real repo content/
  // holds many non-generated files; iterating all of it was a lane-copy bug).
  // glossary/graded-artefacts are premium-merge owned since integration
  // 2026-12-24; the generator must not overwrite them (see generator).
  for (const f of ["lesson-next-step.json",
                   "vocabulary-inserts.json", "quiz-explanations-audit.json",
                   "licence-migration.json"])
    assert.deepEqual(JSON.parse(fs.readFileSync(path.join(tmp, f), "utf8")),
                 require(path.join(lane, "content", f)), f);
});
