// Gate: existing graded + specialist artefacts link topic-true lessons.
// Run: node --test tests/artefact-lesson-links.test.js
"use strict";
const test = require("node:test");
const assert = require("node:assert");
const path = require("node:path");
const load = (f) => require(path.join(__dirname, "..", "content", f));
const lessonIds = new Set(load("lessons.json").lessons.map((l) => l.id));
const graded = load("graded-artefacts.json").artefacts;
const spec = load("specialist-mini-tracks.json").artefacts;
const shipped = load("licence-pathway.json").specialistArtefacts;
const nextStep = load("lesson-next-step.json").lessons;

function checkLinks(artefacts, total, unique) {
  const seen = new Set();
  let links = 0;
  for (const a of artefacts) {
    assert.ok(Array.isArray(a.lessonLinks) && a.lessonLinks.length >= 2, a.id);
    assert.equal(new Set(a.lessonLinks).size, a.lessonLinks.length, a.id + " dupes");
    for (const id of a.lessonLinks) {
      assert.ok(lessonIds.has(id), a.id + " -> " + id);
      seen.add(id); links++;
    }
  }
  assert.equal(links, total);
  assert.equal(seen.size, unique);
  return seen;
}

test("graded artefacts: 8 existing, 52 links, 45/232 lessons", () => {
  assert.equal(graded.length, 8);
  checkLinks(graded, 52, 45);
});

test("specialist artefacts: 15 existing, all linked, copies identical", () => {
  assert.equal(spec.length, 15);
  checkLinks(spec, 49, 39);
  assert.deepEqual(shipped, spec);
});

test("graded + specialist union covers 81/232 lessons, no fake stretch", () => {
  const union = new Set([...graded, ...spec].flatMap((a) => a.lessonLinks));
  assert.equal(union.size, 81);
});

test("next-step reverse pointers exactly mirror artefact lessonLinks", () => {
  const reverse = (artefacts) => {
    const byLesson = {};
    for (const a of artefacts)
      for (const id of a.lessonLinks) (byLesson[id] ||= []).push(a.id);
    return byLesson;
  };
  const gradedBy = reverse(graded), specBy = reverse(spec);
  assert.equal(nextStep.length, 570);
  for (const l of nextStep) {
    assert.deepEqual(l.gradedArtefacts, gradedBy[l.id] || [], l.id + " graded");
    assert.deepEqual(l.specialistArtefacts, specBy[l.id] || [], l.id + " specialist");
  }
  assert.equal(nextStep.filter((l) => l.gradedArtefacts.length).length, 45);
  assert.equal(nextStep.filter((l) => l.specialistArtefacts.length).length, 39);
  assert.equal(nextStep.filter((l) =>
    l.gradedArtefacts.length || l.specialistArtefacts.length).length, 81);
});
