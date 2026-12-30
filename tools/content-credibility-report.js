#!/usr/bin/env node
"use strict";

const fs = require("node:fs");
const path = require("node:path");

const HELP = `Usage: node tools/content-credibility-report.js [--write]
       node tools/content-credibility-report.js --help

Build the content credibility report from the merged curriculum and
review ledgers and print its totals and gate summary.

Options:
  --write    Write the full report to content/credibility-report.json.
             Without this flag the report is read-only: nothing is
             written and the checked-in report is left untouched.
  -h, --help Show this help and exit without loading content or
             writing anything.

Exit status is 0 on success (including --help) and 2 for unknown
arguments. The printed "Release eligible" line is informational;
this report does not fail the content gate by itself.
`;

function parseArgs(argv) {
  const options = { help: false, write: false };
  for (const arg of argv) {
    if (arg === "--help" || arg === "-h") options.help = true;
    else if (arg === "--write") options.write = true;
    else throw new Error(`unknown argument: ${arg}`);
  }
  return options;
}

function buildReport(deps = {}) {
  // Loaded lazily so --help (and argument errors) never load the
  // curriculum or touch the filesystem.
  const quality = deps.quality || require("./check-content-quality");
  const { auditContent, verifySourceFiles, RIGHTS_CLEARED } = quality;
  const loadReviewFn = deps.loadReview || quality.loadReview;
  const loadMergedCurriculumFn = deps.loadMergedCurriculum || quality.loadMergedCurriculum;
  const root = deps.root || path.join(__dirname, "..");
  // Merged loaders (all 12 tracks / 570 lessons + review sidecars), same as
  // the content gate. The previous base-only load (js/tracks.js +
  // quality-review.json) reported 338 lessons / 1788 claims and contradicted
  // the gate's 570 / 2332 (all-tracks claims audit, 2026-12-20).
  const review = loadReviewFn();
  const curriculum = loadMergedCurriculumFn();
  const audit = auditContent({ ...curriculum, review });
  const sourceFiles = verifySourceFiles(review);
  const allLessonIds = curriculum.tracks.flatMap(track => track.lessons.map(lesson => lesson.id));
  const assessmentAudit = [];
  for (const lessonId of allLessonIds) {
    const quiz = curriculum.lessons[lessonId]?.quiz || [];
    const issues = [];
    if (!quiz.length) issues.push("no quiz items");
    for (let index = 0; index < quiz.length; index++) {
      const item = quiz[index];
      const options = item.opts || [];
      if (!item.q || item.q.trim().length < 12) issues.push(`q${index + 1}: missing/short stem`);
      if (options.length < 3 || options.length > 5) issues.push(`q${index + 1}: option count ${options.length}`);
      if (new Set(options.map(option => String(option).trim().toLowerCase())).size !== options.length) issues.push(`q${index + 1}: duplicate options`);
      if (!Number.isInteger(item.correct) || item.correct < 0 || item.correct >= options.length) issues.push(`q${index + 1}: invalid correct index`);
      if (!item.why || item.why.trim().length < 18) issues.push(`q${index + 1}: missing/short feedback`);
    }
    assessmentAudit.push({ lessonId, status: review.lessons?.[lessonId]?.status || "missing", questionCount: quiz.length, structuralIssues: issues });
  }
  const assessmentIssues = assessmentAudit.filter(item => item.structuralIssues.length);
  const sourceIssues = [];
  for (const [sourceId, item] of Object.entries(review.sources || {})) {
    const claimed = [];
    for (const [lessonId, lesson] of Object.entries(review.lessons || {})) {
      for (const claim of lesson.claims || []) {
        if (claim.sourceRef === sourceId) claimed.push({ lessonId, claimId: claim.id, verification: claim.verification, status: lesson.status });
      }
    }
    const exactRightsEvidence = RIGHTS_CLEARED.has(item.rightsStatus)
      && typeof item.rightsHolder === "string" && item.rightsHolder.trim()
      && typeof item.licenceName === "string" && item.licenceName.trim()
      && typeof item.licenceUrl === "string" && /^https:\/\//.test(item.licenceUrl)
      && Array.isArray(item.permittedUses) && item.permittedUses.length
      && typeof item.attributionText === "string" && item.attributionText.trim()
      && typeof item.checkedAt === "string" && item.checkedAt.trim()
      && typeof item.checkedBy === "string" && item.checkedBy.trim();
    sourceIssues.push({
      sourceId,
      title: item.title || sourceId,
      access: item.access || "unspecified",
      rightsStatus: item.rightsStatus || "not-confirmed",
      rightsEvidenceComplete: Boolean(exactRightsEvidence),
      filePresent: item.access === "not-provided" ? false : (!item.path || fs.existsSync(path.resolve(root, item.path))),
      claims: claimed.length,
      approvedLessons: [...new Set(claimed.filter(c => c.status === "approved").map(c => c.lessonId))].length,
      openClaims: claimed.filter(c => c.verification === "pending").length
    });
  }
  const lessonQueue = allLessonIds.filter(id => review.lessons?.[id]?.status !== "approved").map(id => ({
    lessonId: id,
    status: review.lessons?.[id]?.status || "missing",
    missingChecks: ["sourceIdentified","sourceAccessible","claimInventoryComplete","claimVerification","contextAndLimitations","practicalExample","assessmentQuality","feedbackQuality","references","editorialReview"].filter(key => review.lessons?.[id]?.checks?.[key] !== true),
    reviewer: review.lessons?.[id]?.reviewer || review.lessons?.[id]?.editorialReviewer || null,
    decisionDate: review.lessons?.[id]?.decisionDate || null,
    claims: (review.lessons?.[id]?.claims || []).length
  }));
  const result = {
    generatedAt: new Date().toISOString(),
    totals: {
      lessons: allLessonIds.length,
      approvedInLedger: allLessonIds.filter(id => review.lessons?.[id]?.status === "approved").length,
      releaseEligibleApproved: audit.approved,
      rightsBlockedApprovedLessons: audit.rightsBlockedLessonCount,
      approvalBlockedHistoricalLessons: audit.approvalBlockedLessonCount,
      notApproved: lessonQueue.length,
      claims: audit.claimCount,
      quizQuestions: assessmentAudit.reduce((sum, item) => sum + item.questionCount, 0),
      lessonsWithAssessmentStructureIssues: assessmentIssues.length,
      assessmentStructureIssueCount: assessmentIssues.reduce((sum, item) => sum + item.structuralIssues.length, 0),
      sourceVerifiedClaims: audit.verifiedClaims,
      editoriallyReviewedClaims: audit.editoriallyReviewedClaims,
      pendingClaims: audit.pendingClaims,
      rejectedClaims: audit.rejectedClaims,
      sources: sourceIssues.length,
      rightsCleared: sourceIssues.filter(s => s.rightsEvidenceComplete).length,
      rightsNotCleared: sourceIssues.filter(s => !s.rightsEvidenceComplete).length,
      missingSourceFiles: sourceIssues.filter(s => !s.filePresent).length
    },
    lessonQueue,
    assessmentAudit,
    sourceIssues,
    gate: {
      structuralErrors: audit.errors,
      sourceFileErrors: sourceFiles.errors,
      rightsBlockedLessons: audit.rightsBlockedLessonCount,
      approvalBlockedHistoricalLessons: audit.approvalBlockedLessonCount,
      releaseEligible: audit.errors.length === 0 && sourceFiles.errors.length === 0 && lessonQueue.length === 0 && assessmentIssues.length === 0 && audit.approved === allLessonIds.length && audit.rightsBlockedLessonCount === 0
    }
  };

  return result;
}

function main(argv = process.argv.slice(2), io = {}) {
  const log = io.log || console.log;
  const error = io.error || console.error;
  let options;
  try {
    options = parseArgs(argv);
  } catch (err) {
    error(`content-credibility-report: ${err.message}`);
    error(HELP);
    return 2;
  }
  if (options.help) {
    log(HELP);
    return 0;
  }
  const root = io.root || path.join(__dirname, "..");
  const result = io.report || buildReport({ root });
  const out = io.outPath || path.join(root, "content", "credibility-report.json");
  if (options.write) {
    fs.mkdirSync(path.dirname(out), { recursive: true });
    (io.writeFileSync || fs.writeFileSync)(out, JSON.stringify(result, null, 2) + "\n");
    log("Content credibility report: " + out);
  } else {
    log("Content credibility report (read-only; pass --write to update content/credibility-report.json)");
  }
  log(JSON.stringify(result.totals, null, 2));
  log("Structural errors: " + result.gate.structuralErrors.length);
  log("Source file errors: " + result.gate.sourceFileErrors.length);
  log("Rights blocked lessons: " + result.gate.rightsBlockedLessons);
  log("Release eligible: " + result.gate.releaseEligible);
  return 0;
}

if (require.main === module) {
  process.exitCode = main();
}

module.exports = { HELP, parseArgs, buildReport, main };
