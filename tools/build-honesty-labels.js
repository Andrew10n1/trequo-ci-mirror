"use strict";
/**
 * Builds content/honesty-labels.json (honesty lane E, 2026-12-25).
 *
 * Deterministic derivation ONLY from files already in the repo:
 * shipped curriculum asset sourceReferences/claimNotes/realMatchAnchor,
 * content/real-match-anchors.json, content/quiz-explanations-audit.json,
 * content/study-resources.json, content/credibility-report.json.
 * Labels describe provenance; they do not verify any claim, invent any
 * match, or calibrate any difficulty. Run: node tools/build-honesty-labels.js
 * [--check]  (--check exits 1 if the committed registry differs.)
 */
const fs = require("node:fs");
const path = require("node:path");

const ROOT = path.join(__dirname, "..");
const readJson = (rel) => JSON.parse(fs.readFileSync(path.join(ROOT, rel), "utf8"));

// Editorial claim types whose claimType taxonomy is internal today
// (LearnHub keeps it in the data; the learner sees citation + note only).
// Synthesis/numeric are already learner-labelled by CurriculumContentOverlay.
const EDITORIAL_TYPES = {
  "practitioner-recommendation": {
    labelEn: "Practitioner recommendation — coaching guidance from practice, not a controlled research finding",
    labelDe: "Empfehlung aus der Praxis — Coaching-Orientierung, kein kontrollierter Forschungsbefund",
  },
  "context-dependent-principle": {
    labelEn: "Context-dependent principle — applies depending on age, level and situation, not a universal law",
    labelDe: "Kontextabhängiges Prinzip — gilt je nach Alter, Niveau und Situation, kein allgemeines Gesetz",
  },
  "illustrative-example": {
    labelEn: "Illustrative example — shown to illustrate a point; hypothetical or historical material, not proof",
    labelDe: "Anschauliches Beispiel — dient der Veranschaulichung; hypothetisches oder historisches Material, kein Beweis",
  },
};

function buildHonestyLabels(data) {
  const lessons = data.curriculum.lessons || {};
  const ids = Object.keys(lessons).sort();
  const refsByType = {};
  const lessonsByType = {};
  let authoredClaimNoteLessons = 0;
  let quizItems = 0;
  let quizItemsWithDifficulty = 0;
  for (const id of ids) {
    const lesson = lessons[id] || {};
    if (Array.isArray(lesson.claimNotes) && lesson.claimNotes.length) authoredClaimNoteLessons++;
    for (const q of lesson.quiz || []) {
      quizItems++;
      if (q && Object.prototype.hasOwnProperty.call(q, "difficulty")) quizItemsWithDifficulty++;
    }
    for (const ref of lesson.sourceReferences || []) {
      const type = ref.claimType || "(missing)";
      refsByType[type] = (refsByType[type] || 0) + 1;
      (lessonsByType[type] = lessonsByType[type] || new Set()).add(id);
    }
  }
  const synthesis = lessonsByType["pitchcraft-synthesis"] || new Set();
  const numeric = lessonsByType["numeric-prescription"] || new Set();
  const overlayDerived = new Set([...synthesis, ...numeric]);
  for (const id of ids) {
    if (Array.isArray(lessons[id].claimNotes) && lessons[id].claimNotes.length) overlayDerived.add(id);
  }
  const editorialClaimTypes = {};
  const editorialLessons = new Set();
  for (const [type, labels] of Object.entries(EDITORIAL_TYPES)) {
    const typeLessons = [...(lessonsByType[type] || [])].sort();
    typeLessons.forEach((id) => editorialLessons.add(id));
    editorialClaimTypes[type] = {
      refs: refsByType[type] || 0,
      lessons: typeLessons,
      ...labels,
      learnerFacing:
        "not-yet-wired: claimType stays internal in the shipped UI (citation + note only); " +
        "wire these labels from this registry before claiming learner-facing coverage",
    };
  }
  const anchors = data.anchors || {};
  const verified = Object.keys(anchors.verified || {}).length;
  const partial = Object.keys(anchors.partial || {}).length;
  const studyLinks = data.studyResources.lessonLinks || {};
  const difficulty = data.quizAudit.difficultyMetadata || {};
  const totals = data.credibility.totals || {};
  return {
    schemaVersion: 1,
    generatedBy: "tools/build-honesty-labels.js",
    basis:
      "Derived deterministically from in-repo files only (shipped curriculum asset, " +
      "real-match-anchors, quiz-explanations-audit, study-resources, credibility-report). " +
      "Labels describe provenance; they verify no claim, invent no match, calibrate no difficulty.",
    denominatorLessons: ids.length,
    claimNoteCoverage: {
      authoredInAssetLessons: authoredClaimNoteLessons,
      synthesisLessons: synthesis.size,
      numericPrescriptionLessons: numeric.size,
      learnerFacingClaimNoteLessons: overlayDerived.size,
      note:
        "Authored claimNotes ship on few lessons; CurriculumContentOverlay derives a labelled " +
        "Trequo-synthesis / numeric-prescription note at parse time for every lesson whose " +
        "sourceReferences carry that claimType. Count is authored union overlay-derived.",
    },
    editorialClaimTypes,
    editorialTypeLessons: editorialLessons.size,
    editorialLedger: {
      claims: totals.claims,
      sourceVerifiedClaims: totals.sourceVerifiedClaims,
      editoriallyReviewedClaims: totals.editoriallyReviewedClaims,
      pendingClaims: totals.pendingClaims,
      rejectedClaims: totals.rejectedClaims,
      note:
        "Editorially reviewed is NOT source-verified. The count is ratcheted in " +
        "tools/check-honesty-coverage.js: it cannot grow without a deliberate baseline change.",
    },
    anchors: {
      verified,
      partial,
      unanchoredHypothetical: ids.length - verified,
      note:
        "Every lesson without a verified anchor is a hypothetical authored situation. " +
        "Partial entries name real material that cannot be tied to one match; they are not anchors.",
    },
    difficulty: {
      field: difficulty.field,
      count: difficulty.count,
      distribution: difficulty.distribution,
      calibrated: false,
      honesty: difficulty.honesty,
      shippedQuizItems: quizItems,
      shippedQuizItemsWithDifficultyField: quizItemsWithDifficulty,
    },
    studyResourceLinks: {
      lessons: Object.keys(studyLinks).length,
      links: Object.values(studyLinks).reduce((n, v) => n + (v || []).length, 0),
      pairingLabel: "extra reading, not a source of the lesson's claims",
    },
  };
}

function loadData(root = ROOT) {
  const read = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), "utf8"));
  return {
    curriculum: read("android/app/src/main/assets/curriculum.json"),
    anchors: read("content/real-match-anchors.json"),
    quizAudit: read("content/quiz-explanations-audit.json"),
    studyResources: read("content/study-resources.json"),
    credibility: read("content/credibility-report.json"),
    reconciliation: read("content/claims-reconciliation.json"),
    registry: fs.existsSync(path.join(root, "content/honesty-labels.json"))
      ? read("content/honesty-labels.json")
      : null,
    overlaySource: fs.readFileSync(
      path.join(root, "android/app/src/main/java/com/pitchcraft/coach/CurriculumContentOverlay.java"),
      "utf8",
    ),
    specialistQuiz: read("content/data-depth/specialist-quiz.json"),
  };
}

if (require.main === module) {
  const data = loadData();
  const built = buildHonestyLabels(data);
  const out = path.join(ROOT, "content", "honesty-labels.json");
  const text = JSON.stringify(built, null, 2) + "\n";
  if (process.argv.includes("--check")) {
    const current = fs.existsSync(out) ? fs.readFileSync(out, "utf8") : "";
    if (current !== text) {
      console.error("content/honesty-labels.json is stale; run node tools/build-honesty-labels.js");
      process.exitCode = 1;
    } else {
      console.log("honesty-labels registry up to date");
    }
  } else {
    fs.writeFileSync(out, text);
    console.log(`wrote content/honesty-labels.json (${built.denominatorLessons} lessons)`);
  }
}

module.exports = { buildHonestyLabels, loadData, EDITORIAL_TYPES };
