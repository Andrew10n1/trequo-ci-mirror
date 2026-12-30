"use strict";
const test = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const { mergeQuiz, stable } = require("../tools/quiz-phase4-merge.js");

const item = (id, extra = {}) => ({ id, lessonId: id.split("-predict")[0], stage: "foundation",
  licenceStage: "C", order: 1, mode: "predict", format: "predict-commit-reveal",
  prompt: "P?", commitField: "free-text decision + reason",
  reveal: { anchorClaimExcerpt: "SECRET-EXCERPT", sourceLinks: ["https://example.org"] },
  choices: null, correctChoiceIndex: null,
  answerKeyStatus: "check-needed-not-authored", checkNeeded: false,
  approvalStatus: "CHECKED_PERSONAL_USE", ...extra });
const key = (id, extra = {}) => ({ id, lessonId: id.split("-predict")[0],
  answerKeyStatus: "authored-rubric-from-final-claim", checkNeeded: false,
  approvalStatus: "CHECKED_PERSONAL_USE",
  rubric: { modelAnswer: "MODEL", sourceUrl: "https://example.org", exactQuote: "q",
    synthesisLabelled: true, phase4Status: "SUPPORTED-NOT-APPROVED",
    approvalStatus: "CHECKED_PERSONAL_USE" }, ...extra });
const docs = (items, keys) => [{ schemaVersion: 1, count: 999, items }, { schemaVersion: 1, items: keys }];

test("merge: status from key, count fixed, no rubric in authoring items", () => {
  const [i, k] = docs([item("f-01-predict-1")], [key("f-01-predict-1")]);
  const r = mergeQuiz(i, k);
  assert.equal(r.itemsDoc.count, 1);
  assert.equal(r.itemsDoc.items[0].answerKeyStatus, "authored-rubric-from-final-claim");
  assert.ok(!stable(r.itemsDoc).includes("MODEL"), "modelAnswer must not enter authoring items");
});

test("no leakage: export prompt section has neither modelAnswer nor excerpt", () => {
  const [i, k] = docs([item("f-01-predict-1")], [key("f-01-predict-1")]);
  const r = mergeQuiz(i, k);
  const prompts = JSON.stringify(r.exportDoc.items);
  assert.ok(!prompts.includes("MODEL") && !prompts.includes("SECRET-EXCERPT"));
  assert.equal(r.exportDoc.rubrics["f-01-predict-1"].modelAnswer, "MODEL");
});

test("checkNeeded OR: preserved in authoring, excluded from export (load-drop gate)", () => {
  for (const [a, b, want] of [[true, false, true], [false, true, true], [true, true, true], [false, false, false]]) {
    const [i, k] = docs([item("f-01-predict-1", { checkNeeded: a })], [key("f-01-predict-1", { checkNeeded: b })]);
    const r = mergeQuiz(i, k);
    assert.equal(r.itemsDoc.items[0].checkNeeded, want);
    assert.equal(r.exportDoc.items.length, want ? 0 : 1);
    assert.equal(r.stats.excludedNotApproved, want ? 1 : 0);
    assert.equal(r.stats.checkNeeded, 0);
  }
});

test("blocker/NOT-APPROVED: kept in authoring, never exported", () => {
  const na = { approvalStatus: "NOT-APPROVED-BLOCKER" };
  const [i, k] = docs([item("a-21-predict-1", na)],
    [key("a-21-predict-1", { ...na, answerKeyStatus: "authored-rubric-blocker-pending-owner-approval",
      rubric: { modelAnswer: "MODEL", approvalStatus: "NOT-APPROVED-BLOCKER" } })]);
  const r = mergeQuiz(i, k);
  assert.equal(r.itemsDoc.count, 1);
  assert.deepEqual(r.exportDoc.items, []);
  assert.deepEqual(r.exportDoc.rubrics, {});
  assert.deepEqual(r.exportDoc.excludedIds, ["a-21-predict-1"]);
  assert.equal(r.stats.blockers, 0);
});

test("fails closed: missing/extra/duplicate/lesson-mismatch/empty modelAnswer/unknown status", () => {
  const cases = [
    docs([item("f-01-predict-1")], []),
    docs([], [key("f-01-predict-1")]),
    docs([item("f-01-predict-1"), item("f-01-predict-1")], [key("f-01-predict-1")]),
    docs([item("f-01-predict-1")], [key("f-01-predict-1", { lessonId: "f-99" })]),
    docs([item("f-01-predict-1")], [key("f-01-predict-1", { rubric: { modelAnswer: "  " } })]),
    docs([item("f-01-predict-1")], [key("f-01-predict-1", { answerKeyStatus: "made-up" })]),
    docs([item("f-01-predict-1", { approvalStatus: "made-up" })],
      [key("f-01-predict-1", { approvalStatus: "made-up",
        rubric: { modelAnswer: "MODEL", approvalStatus: "made-up" } })]),
    docs([item("f-01-predict-1")],
      [key("f-01-predict-1", { approvalStatus: "NOT-APPROVED-BLOCKER" })]),
  ];
  for (const [i, k] of cases) assert.throws(() => mergeQuiz(i, k));
});

test("idempotent: merging merged output is byte-identical", () => {
  const [i, k] = docs([item("f-01-predict-1", { checkNeeded: true })], [key("f-01-predict-1")]);
  const once = mergeQuiz(i, k);
  const twice = mergeQuiz(JSON.parse(stable(once.itemsDoc)), k);
  assert.equal(stable(twice.itemsDoc), stable(once.itemsDoc));
  assert.equal(stable(twice.exportDoc.items), stable(once.exportDoc.items));
});

// Real-data check against the repo content/ (skipped only if absent).
const tree = path.join(__dirname, "..", "content");
test("real content: 231 authoring, 225 exported, 6 NOT-APPROVED excluded, load-drop 0", { skip: !fs.existsSync(path.join(tree, "quiz-answer-keys.json")) }, () => {
  const i = require(path.join(tree, "quiz-items.json"));
  const k = require(path.join(tree, "quiz-answer-keys.json"));
  const r = mergeQuiz(i, k);
  // Owner removed f-31-predict-1 2026-12-24; do not restore. The 6 below stay
  // in authoring files as pending owner decisions, out of the shipped asset.
  assert.deepEqual(r.stats, { items: 231, exported: 225, excludedNotApproved: 6, checkNeeded: 0, blockers: 0 });
  assert.equal(r.itemsDoc.count, 231);
  assert.deepEqual(r.exportDoc.excludedIds, ["a-21-predict-1", "a-27-predict-1", "a-28-predict-1",
    "a-31-predict-1", "a-34-predict-1", "a-54-predict-1"]);
  assert.ok(!r.exportDoc.items.some((x) => x.lessonId === "f-31"));
  // Load-drop gate: nothing QuizPredictStore would drop reaches the asset.
  for (const x of r.exportDoc.items) {
    assert.equal(x.checkNeeded, false, x.id);
    assert.equal(x.accrualExcluded, false, x.id);
    assert.equal(x.approvalStatus, "CHECKED_PERSONAL_USE", x.id);
    assert.ok(r.exportDoc.rubrics[x.id]?.modelAnswer?.trim(), x.id);
  }
  assert.equal(Object.keys(r.exportDoc.rubrics).length, r.exportDoc.items.length);
});
