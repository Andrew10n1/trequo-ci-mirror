"use strict";
/**
 * Honesty-coverage gate (lane E, 2026-12-25). Fails closed so that
 * unlabelled editorial claims, derived quiz difficulty, invented match
 * anchors, or unlabelled study-resource links cannot ship silently.
 *
 * Ratchets (raise/lower only deliberately, in the same patch, with the
 * reason in the commit message — never to make a red gate green):
 *   verified anchors      >= 54   (coverage may only grow, with evidence)
 *   study-link lessons    >= 73   (coverage may only grow)
 *   editorially reviewed  <= 594  (editorial-only review may only shrink;
 *                                  new claims must be source-verified or
 *                                  the baseline change must be justified)
 *   pending claims        == 0
 */
const { buildHonestyLabels, loadData, EDITORIAL_TYPES } = require("./build-honesty-labels");

const BASELINE = {
  minVerifiedAnchors: 54,
  minStudyLinkLessons: 156,
  maxEditoriallyReviewedClaims: 594,
};

const isIsoDate = (s) =>
  typeof s === "string" && /^\d{4}-\d{2}-\d{2}$/.test(s) && !Number.isNaN(Date.parse(s));
const nonEmpty = (s) => typeof s === "string" && s.trim().length > 0;

function auditHonesty(data) {
  const errors = [];
  const lessons = data.curriculum.lessons || {};
  const lessonIds = new Set(Object.keys(lessons));
  const registry = data.registry || {};

  // Registry must be an exact derivation of the shipped files: any new
  // editorial claim, anchor, difficulty item or study link that is not
  // reflected (and therefore labelled/counted) in the registry fails here.
  const built = buildHonestyLabels(data);
  if (JSON.stringify(built) !== JSON.stringify(registry)) {
    errors.push(
      "content/honesty-labels.json does not match its in-repo derivation; " +
        "run node tools/build-honesty-labels.js and review the coverage change",
    );
  }
  if (registry.denominatorLessons !== lessonIds.size) {
    errors.push(`honesty registry denominator ${registry.denominatorLessons} != shipped lessons ${lessonIds.size}`);
  }

  // --- Real-match anchors: evidence fields, no partial-as-verified ---
  const verified = data.anchors.verified || {};
  const partial = data.anchors.partial || {};
  if (Object.keys(verified).length < BASELINE.minVerifiedAnchors) {
    errors.push(`verified anchors ${Object.keys(verified).length} below ratchet ${BASELINE.minVerifiedAnchors}`);
  }
  for (const [id, anchor] of Object.entries(verified)) {
    if (!lessonIds.has(id)) errors.push(`anchor ${id}: no such shipped lesson`);
    if (partial[id]) errors.push(`anchor ${id}: listed as both verified and partial`);
    for (const field of ["match", "score", "sequence", "source", "sourceUrl", "lessonLink", "minute"]) {
      if (!nonEmpty(anchor[field])) errors.push(`anchor ${id}: missing ${field}`);
    }
    if (!isIsoDate(anchor.date)) errors.push(`anchor ${id}: date is not ISO YYYY-MM-DD`);
    if (!nonEmpty(anchor.venue)) {
      errors.push(`anchor ${id}: venue must be named or explicitly not claimed`);
    }
    const shipped = lessons[id] && lessons[id].realMatchAnchor;
    if (!shipped) errors.push(`anchor ${id}: verified in registry but absent from shipped curriculum asset`);
    else if (shipped.match !== anchor.match || shipped.date !== anchor.date || shipped.score !== anchor.score) {
      errors.push(`anchor ${id}: shipped asset disagrees with real-match-anchors.json`);
    }
  }
  for (const id of lessonIds) {
    if (lessons[id].realMatchAnchor && !verified[id]) {
      errors.push(`lesson ${id}: shipped realMatchAnchor has no verified registry entry (unevidenced anchor)`);
    }
  }
  for (const [id, entry] of Object.entries(partial)) {
    if (!lessonIds.has(id)) errors.push(`partial anchor ${id}: no such shipped lesson`);
    for (const field of ["material", "source", "whyNotFull"]) {
      if (!nonEmpty(entry[field])) errors.push(`partial anchor ${id}: missing ${field} (why it is not an anchor must stay stated)`);
    }
  }
  const counts = (data.anchors.coverage && data.anchors.coverage.counts) || {};
  if (counts.verified !== Object.keys(verified).length || counts.partial !== Object.keys(partial).length) {
    errors.push("real-match-anchors coverage.counts do not match verified/partial entries");
  }
  if (counts.lessons !== lessonIds.size ||
      counts.unanchoredHypothetical !== lessonIds.size - Object.keys(verified).length) {
    errors.push("real-match-anchors coverage denominator is stale (must match shipped lessons)");
  }

  // --- Claim notes: authored shape + overlay derivation still ships ---
  for (const [id, lesson] of Object.entries(lessons)) {
    for (const note of lesson.claimNotes || []) {
      if (!nonEmpty(note.type) || !nonEmpty(note.label) || !nonEmpty(note.note)) {
        errors.push(`lesson ${id}: authored claimNote needs type, label and note`);
      }
    }
    for (const ref of lesson.sourceReferences || []) {
      if (!nonEmpty(ref.claimType)) errors.push(`lesson ${id}: sourceReference without claimType (unlabelled claim)`);
      if (!nonEmpty(ref.citation) || !nonEmpty(ref.note)) {
        errors.push(`lesson ${id}: sourceReference without citation/note`);
      }
    }
  }
  // The learner-facing synthesis/numeric labels are derived by the runtime
  // overlay; if that derivation is removed, coverage silently collapses
  // back to the authored count. Pin the label strings, not the mechanism.
  for (const needle of [
    "pitchcraft-synthesis",
    "numeric-prescription",
    "not a sourced external claim",
    "not measured constants",
  ]) {
    if (!data.overlaySource.includes(needle)) {
      errors.push(`CurriculumContentOverlay no longer derives the "${needle}" claim label`);
    }
  }

  // --- Editorial claim types: labelled in registry, wiring status explicit ---
  for (const type of Object.keys(EDITORIAL_TYPES)) {
    const entry = (registry.editorialClaimTypes || {})[type];
    if (!entry) {
      errors.push(`editorial claim type ${type}: missing from honesty registry (unlabelled)`);
      continue;
    }
    if (!nonEmpty(entry.labelEn) || !nonEmpty(entry.labelDe)) {
      errors.push(`editorial claim type ${type}: EN+DE labels required`);
    }
    if (!/^(not-yet-wired|wired):/.test(entry.learnerFacing || "")) {
      errors.push(`editorial claim type ${type}: learnerFacing status must be stated explicitly, never implied`);
    }
  }

  // --- Editorial ledger: reconciled, ratcheted, never conflated ---
  const totals = data.credibility.totals || {};
  const recon = data.reconciliation || {};
  for (const field of ["sourceVerifiedClaims", "editoriallyReviewedClaims", "pendingClaims", "rejectedClaims"]) {
    if (totals[field] !== recon[field]) {
      errors.push(`claims reconciliation disagrees with credibility report on ${field}`);
    }
  }
  if (totals.claims !== recon.ledgerClaims) errors.push("claims reconciliation ledger total disagrees");
  const parts =
    (totals.sourceVerifiedClaims || 0) + (totals.editoriallyReviewedClaims || 0) +
    (totals.pendingClaims || 0) + (totals.rejectedClaims || 0);
  if (parts !== totals.claims) errors.push(`claim ledger does not sum: ${parts} != ${totals.claims}`);
  if ((totals.pendingClaims || 0) !== 0) errors.push(`pending claims ${totals.pendingClaims} must be 0 to ship`);
  if ((totals.editoriallyReviewedClaims || 0) > BASELINE.maxEditoriallyReviewedClaims) {
    errors.push(
      `editorially reviewed claims ${totals.editoriallyReviewedClaims} above ratchet ` +
        `${BASELINE.maxEditoriallyReviewedClaims}: source-verify new claims or justify a baseline change`,
    );
  }

  // --- Quiz difficulty: derived, labelled, never presented as calibrated ---
  const difficulty = data.quizAudit.difficultyMetadata || {};
  const items = difficulty.items || [];
  if (difficulty.count !== items.length) errors.push("difficultyMetadata count != items length");
  const distribution = {};
  for (const item of items) {
    distribution[item.difficulty] = (distribution[item.difficulty] || 0) + 1;
    if (!Number.isInteger(item.difficulty) || item.difficulty < 1 || item.difficulty > 5) {
      errors.push(`difficulty ${item.lessonId}#${item.index}: outside 1-5`);
    }
    if (!/derived-default/.test(item.basis || "") || !/not response-calibrated/.test(item.basis || "")) {
      errors.push(`difficulty ${item.lessonId}#${item.index}: basis must state derived-default, not response-calibrated`);
    }
    if (!lessonIds.has(item.lessonId)) errors.push(`difficulty item for unknown lesson ${item.lessonId}`);
  }
  if (JSON.stringify(distribution) !== JSON.stringify(difficulty.distribution || {})) {
    errors.push("difficultyMetadata distribution does not match its items");
  }
  if (!/Derived defaults/.test(difficulty.honesty || "") || !/never present as measured/.test(difficulty.honesty || "")) {
    errors.push("difficultyMetadata honesty label missing or weakened");
  }
  if ((registry.difficulty || {}).calibrated !== false) {
    errors.push("honesty registry must state difficulty calibrated: false until response data exists");
  }
  if ((registry.difficulty || {}).shippedQuizItemsWithDifficultyField !== 0) {
    errors.push("shipped curriculum quiz items carry a difficulty field; it must carry the derived/not-calibrated basis");
  }
  for (const item of data.specialistQuiz.items || []) {
    if (Object.prototype.hasOwnProperty.call(item, "difficulty") &&
        !/derived, not response-calibrated/.test(item.difficultyBasis || "")) {
      errors.push(`specialist quiz ${item.id}: difficulty without derived/not-calibrated basis`);
    }
  }

  // --- Study-resource links: labelled extra reading, ids resolve ---
  const study = data.studyResources || {};
  const knownResources = new Set([
    ...(study.resources || []).map((r) => r.id),
    ...(study.items || []).map((r) => r.id),
  ]);
  const linkLessons = Object.keys(study.lessonLinks || {});
  if (linkLessons.length < BASELINE.minStudyLinkLessons) {
    errors.push(`study-resource link lessons ${linkLessons.length} below ratchet ${BASELINE.minStudyLinkLessons}`);
  }
  for (const [id, links] of Object.entries(study.lessonLinks || {})) {
    if (!lessonIds.has(id)) errors.push(`study-resource link for unknown lesson ${id}`);
    for (const link of links || []) {
      if (!knownResources.has(link.resourceId)) errors.push(`study-resource ${id}: unknown resourceId ${link.resourceId}`);
      if (link.pairing !== "extra reading, not a source of the lesson's claims") {
        errors.push(`study-resource ${id}: pairing must state extra reading, not a source of the lesson's claims`);
      }
      if (!nonEmpty(link.task) || !nonEmpty(link.item)) errors.push(`study-resource ${id}: link needs item and task`);
    }
  }

  return { errors, summary: built };
}

if (require.main === module) {
  const { errors, summary } = auditHonesty(loadData());
  const n = summary.denominatorLessons;
  console.log(
    `Honesty coverage: anchors ${summary.anchors.verified}/${n} verified ` +
      `(${summary.anchors.partial} partial, ${summary.anchors.unanchoredHypothetical} hypothetical), ` +
      `claim notes ${summary.claimNoteCoverage.learnerFacingClaimNoteLessons}/${n} learner-facing ` +
      `(${summary.claimNoteCoverage.authoredInAssetLessons} authored in asset), ` +
      `editorial-type lessons ${summary.editorialTypeLessons}/${n} labelled in registry (not yet learner-wired), ` +
      `editorially reviewed claims ${summary.editorialLedger.editoriallyReviewedClaims}/${summary.editorialLedger.claims} ` +
      `(source-verified ${summary.editorialLedger.sourceVerifiedClaims}, pending ${summary.editorialLedger.pendingClaims}), ` +
      `difficulty ${summary.difficulty.count} derived/not-calibrated, ` +
      `study links ${summary.studyResourceLinks.lessons}/${n} lessons (${summary.studyResourceLinks.links} links)`,
  );
  for (const error of errors) console.error(`  ERROR: ${error}`);
  if (errors.length) process.exitCode = 1;
  else console.log("Honesty gate: PASSED");
}

module.exports = { auditHonesty, BASELINE };
