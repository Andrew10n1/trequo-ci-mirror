"use strict";
// Quiz claim-fragment German guard (2026-12-25 german lane B): model
// answers are German learner-facing text. English claim labels
// ("Trequo synthesis (labelled)", "DFB-supported", "Historical/undated
// FA Register listing only", "Law N") were translated in every claim
// mirror; this guard keeps them out and keeps modelAnswer == claim.text
// parity (231/231) so the mirrors cannot drift apart again. Quoted
// source titles and exactQuote fields stay English by design and are
// not asserted here.
const test = require("node:test");
const assert = require("node:assert/strict");
const keys = require("../content/quiz-answer-keys.json").items;
const lessons = require("../content/lessons.json").lessons;
const claimById = new Map(lessons.map((l) => [l.id, l.claim.text]));

const ENGLISH_FRAGMENTS = [
  /Trequo synthesis/,
  /DFB-supported/,
  /Historical\/undated/,
  /no external page/,
  /listing only/,
  /\bLaw \d/,
  /\(labelled/,
];

test("quiz model answers carry no English claim fragments", () => {
  assert.equal(keys.length, 231);
  for (const k of keys) {
    for (const re of ENGLISH_FRAGMENTS) {
      assert.ok(!re.test(k.rubric.modelAnswer), `${k.id}: ${re} in modelAnswer`);
    }
  }
});

test("modelAnswer stays identical to the lesson claim text", () => {
  for (const k of keys) {
    assert.equal(k.rubric.modelAnswer, claimById.get(k.lessonId), k.id);
  }
});
