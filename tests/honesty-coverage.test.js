"use strict";
const test = require("node:test");
const assert = require("node:assert");
const { buildHonestyLabels, loadData } = require("../tools/build-honesty-labels");
const { auditHonesty, BASELINE } = require("../tools/check-honesty-coverage");

const data = loadData();
const clone = (v) => JSON.parse(JSON.stringify(v));
// Shallow-copy data and deep-clone only the small registries; the 13 MB
// curriculum is shared read-only unless a test clones the one lesson it edits.
const mutatedData = () => ({
  ...data,
  anchors: clone(data.anchors),
  quizAudit: clone(data.quizAudit),
  studyResources: clone(data.studyResources),
  credibility: clone(data.credibility),
  reconciliation: clone(data.reconciliation),
  registry: clone(data.registry),
  specialistQuiz: clone(data.specialistQuiz),
});
const withLesson = (mutated, id, edit) => {
  const lesson = clone(mutated.curriculum.lessons[id]);
  edit(lesson);
  mutated.curriculum = { ...mutated.curriculum, lessons: { ...mutated.curriculum.lessons, [id]: lesson } };
  return mutated;
};
// Mutations that change derived coverage must also rebuild the registry,
// otherwise the staleness check (correctly) fires first and masks the
// specific rule under test.
const withRegistry = (mutated) => {
  mutated.registry = buildHonestyLabels(mutated);
  return mutated;
};

test("honesty gate passes on the shipped tree with honest coverage", () => {
  const { errors, summary } = auditHonesty(data);
  assert.deepEqual(errors, []);
  assert.equal(summary.denominatorLessons, 570);
  assert.equal(summary.anchors.verified, 54);
  assert.equal(summary.anchors.partial, 5);
  assert.equal(summary.anchors.unanchoredHypothetical, 516);
  assert.equal(summary.claimNoteCoverage.authoredInAssetLessons, 6);
  assert.equal(summary.claimNoteCoverage.learnerFacingClaimNoteLessons, 290);
  assert.equal(summary.editorialTypeLessons, 216);
  assert.equal(summary.editorialLedger.editoriallyReviewedClaims, 594);
  assert.equal(summary.editorialLedger.pendingClaims, 0);
  assert.equal(summary.difficulty.count, 964);
  assert.equal(summary.difficulty.calibrated, false);
  assert.equal(summary.studyResourceLinks.lessons, 156);
  assert.equal(summary.studyResourceLinks.links, 191);
});

test("registry is the exact deterministic derivation (no hand-edited coverage)", () => {
  assert.deepEqual(buildHonestyLabels(data), data.registry);
});

test("unevidenced shipped anchor fails", () => {
  const mutated = mutatedData();
  const id = Object.keys(mutated.curriculum.lessons).find(
    (k) => !mutated.curriculum.lessons[k].realMatchAnchor,
  );
  withLesson(mutated, id, (lesson) => {
    lesson.realMatchAnchor = { match: "Invented 1-0 Example", date: "2020-01-01", score: "1-0" };
  });
  const { errors } = auditHonesty(withRegistry(mutated));
  assert.ok(errors.some((e) => e.includes("unevidenced anchor")), errors.join("; "));
});

test("anchor without source/date evidence fails; partial cannot pose as verified", () => {
  const mutated = mutatedData();
  const id = Object.keys(mutated.anchors.verified)[0];
  mutated.anchors.verified[id].source = "";
  mutated.anchors.verified[id].date = "sometime in 2018";
  const partialId = Object.keys(mutated.anchors.partial)[0];
  mutated.anchors.verified[partialId] = clone(mutated.anchors.verified[id]);
  const { errors } = auditHonesty(withRegistry(mutated));
  assert.ok(errors.some((e) => e.includes("missing source")), errors.join("; "));
  assert.ok(errors.some((e) => e.includes("not ISO")), errors.join("; "));
  assert.ok(errors.some((e) => e.includes("both verified and partial")), errors.join("; "));
});

test("dropping below anchor/study ratchets fails", () => {
  const mutated = mutatedData();
  delete mutated.anchors.verified[Object.keys(mutated.anchors.verified)[0]];
  mutated.anchors.coverage.counts.verified -= 1;
  delete mutated.studyResources.lessonLinks[Object.keys(mutated.studyResources.lessonLinks)[0]];
  const { errors } = auditHonesty(withRegistry(mutated));
  assert.ok(errors.some((e) => e.includes(`below ratchet ${BASELINE.minVerifiedAnchors}`)), errors.join("; "));
  assert.ok(errors.some((e) => e.includes(`below ratchet ${BASELINE.minStudyLinkLessons}`)), errors.join("; "));
});

test("unlabelled editorial claim (missing claimType) fails", () => {
  const mutated = mutatedData();
  const id = Object.keys(mutated.curriculum.lessons)[0];
  withLesson(mutated, id, (lesson) => { lesson.sourceReferences[0].claimType = ""; });
  const { errors } = auditHonesty(withRegistry(mutated));
  assert.ok(errors.some((e) => e.includes("unlabelled claim")), errors.join("; "));
});

test("editorial ledger growth or pending claims fail the ratchet", () => {
  const mutated = mutatedData();
  mutated.credibility.totals.editoriallyReviewedClaims += 1;
  mutated.credibility.totals.claims += 1;
  mutated.reconciliation.editoriallyReviewedClaims += 1;
  mutated.reconciliation.ledgerClaims += 1;
  const { errors } = auditHonesty(withRegistry(mutated));
  assert.ok(errors.some((e) => e.includes("above ratchet")), errors.join("; "));

  const pending = mutatedData();
  pending.credibility.totals.pendingClaims = 1;
  pending.reconciliation.pendingClaims = 1;
  const pendingErrors = auditHonesty(withRegistry(pending)).errors;
  assert.ok(pendingErrors.some((e) => e.includes("pending claims")), pendingErrors.join("; "));
});

test("derived difficulty without its not-calibrated basis fails", () => {
  const mutated = mutatedData();
  mutated.quizAudit.difficultyMetadata.items[0].basis = "measured from learner responses";
  const { errors } = auditHonesty(withRegistry(mutated));
  assert.ok(errors.some((e) => e.includes("not response-calibrated")), errors.join("; "));

  const shipped = mutatedData();
  const id = Object.keys(shipped.curriculum.lessons).find(
    (k) => (shipped.curriculum.lessons[k].quiz || []).length,
  );
  withLesson(shipped, id, (lesson) => { lesson.quiz[0].difficulty = 3; });
  const shippedErrors = auditHonesty(withRegistry(shipped)).errors;
  assert.ok(shippedErrors.some((e) => e.includes("difficulty field")), shippedErrors.join("; "));
});

test("study link presented as a lesson source fails", () => {
  const mutated = mutatedData();
  const links = Object.values(mutated.studyResources.lessonLinks)[0];
  links[0].pairing = "source for this lesson";
  const { errors } = auditHonesty(withRegistry(mutated));
  assert.ok(errors.some((e) => e.includes("extra reading")), errors.join("; "));
});

test("removing overlay claim-label derivation fails (coverage cannot silently collapse)", () => {
  const mutated = mutatedData();
  mutated.overlaySource = mutated.overlaySource.replaceAll("not measured constants", "measured constants");
  const { errors } = auditHonesty(mutated);
  assert.ok(errors.some((e) => e.includes("no longer derives")), errors.join("; "));
});

test("stale registry fails instead of shipping uncounted coverage", () => {
  const mutated = mutatedData();
  mutated.registry.anchors.verified = 570;
  const { errors } = auditHonesty(mutated);
  assert.ok(errors.some((e) => e.includes("does not match its in-repo derivation")), errors.join("; "));
});
