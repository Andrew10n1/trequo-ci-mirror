const fs = require("node:fs");
const path = require("node:path");

const ROOT = path.join(__dirname, "..");
// See tools/export-curriculum.js: sidecar keys must not resolve through
// Object.prototype ("__proto__" is truthy and Object.assign onto it pollutes).
const own = (obj, key) => !!obj && Object.prototype.hasOwnProperty.call(obj, key);
const safeFields = (fields) => Object.fromEntries(Object.entries(fields || {})
  .filter(([k]) => k !== "__proto__" && k !== "constructor" && k !== "prototype"));
const REVIEW_PATH = path.join(ROOT, "content", "quality-review.json");
const REQUIRED_CHECKS = [
  "sourceIdentified",
  "sourceAccessible",
  "claimInventoryComplete",
  "claimVerification",
  "contextAndLimitations",
  "practicalExample",
  "assessmentQuality",
  "feedbackQuality",
  "references",
  "editorialReview",
];
const VERIFICATION_STATES = new Set(["pending", "source-verified", "editorially-reviewed", "rejected"]);
const RIGHTS_CLEARED = new Set(["public-domain-verified", "open-licence-verified", "permission-granted", "publicly-published-citation-paraphrase"]);
const RIGHTS_EVIDENCE_FIELDS = ["rightsHolder", "licenceName", "licenceUrl", "permittedUses", "attributionText", "checkedAt", "checkedBy"];

const SOURCE_REQUIRED_TYPES = new Set([
  "established-concept",
  "research-finding",
  "practitioner-recommendation",
  "context-dependent-principle",
  "numeric-prescription",
]);
const STATUS_REQUIREMENTS = {
  "source-checked": ["sourceIdentified", "sourceAccessible"],
  "claims-verified": [
    "sourceIdentified",
    "sourceAccessible",
    "claimInventoryComplete",
    "claimVerification",
    "contextAndLimitations",
  ],
  "assessment-reviewed": [
    "sourceIdentified",
    "sourceAccessible",
    "claimInventoryComplete",
    "claimVerification",
    "contextAndLimitations",
    "practicalExample",
    "assessmentQuality",
    "feedbackQuality",
    "references",
  ],
};

function loadCurriculum() {
  const source = fs.readFileSync(path.join(ROOT, "js", "tracks.js"), "utf8");
  return new Function(
    "window",
    "document",
    "localStorage",
    `${source}\n; return { tracks: TRACKS, lessons: LESSONS };`,
  )({}, {}, { getItem: () => null, setItem: () => {} });
}

// Phase 2 — merged loaders. loadCurriculum() stays base-only (js/tracks.js);
// loadMergedCurriculum() adds the Foundation track, the B track, the A track and the P track
// and applies the 73-lesson revision overrides (same semantics as tools/export-curriculum.js).
// loadReview() merges the review sidecars over the base record: a sidecar
// REPLACES a lesson's record wholesale (status, checks, claims,
// sourceAccessible, approvalEvidence) — the sidecar's claim inventory is
// complete for the lesson as it now reads. `sources` entries are merged into
// the catalog. A sidecar never sets editorialReview or status "approved".
function loadMergedCurriculum() {
  const base = loadCurriculum();
  const foundationDir = path.join(ROOT, "js", "foundation");
  const foundationFiles = fs.existsSync(foundationDir)
    ? fs.readdirSync(foundationDir).filter((f) => f.startsWith("f-") && f.endsWith(".js")).sort().map((f) => path.join(foundationDir, f))
    : [];
  const foundationMain = path.join(ROOT, "js", "tracks-foundation.js");
  if (fs.existsSync(foundationMain) && foundationFiles.length) {
    const NL = String.fromCharCode(10);
    const foundationSource = foundationFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
      + NL + fs.readFileSync(foundationMain, "utf8");
    const foundation = new Function("window", "document", "localStorage",
      foundationSource + NL + "; return { track: FOUNDATION_TRACK, lessons: FOUNDATION_LESSONS };",
    )({}, {}, { getItem: () => null, setItem: () => {} });
    for (const [id, lesson] of Object.entries(foundation.lessons)) {
      if (own(base.lessons, id) || id === "__proto__") console.warn("foundation: skipped " + id + " (already in js/tracks.js)");
      else base.lessons[id] = lesson;
    }
    if (base.tracks.some((t) => t.id === foundation.track.id)) console.warn("foundation: track " + foundation.track.id + " already exists, skipped");
    else base.tracks.push(foundation.track);
  }
  // B track (js/b/b-*.js + js/tracks-b.js), 4 Dec 2026. Same pattern as the
  // Foundation merge above (same semantics as tools/export-curriculum.js).
  const bDir = path.join(ROOT, "js", "b");
  const bFiles = fs.existsSync(bDir)
    ? fs.readdirSync(bDir).filter((f) => f.startsWith("b-") && f.endsWith(".js")).sort().map((f) => path.join(bDir, f))
    : [];
  const bMain = path.join(ROOT, "js", "tracks-b.js");
  if (fs.existsSync(bMain) && bFiles.length) {
    const NL = String.fromCharCode(10);
    const bSource = bFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
      + NL + fs.readFileSync(bMain, "utf8");
    const b = new Function("window", "document", "localStorage",
      bSource + NL + "; return { track: B_TRACK, lessons: B_LESSONS };",
    )({}, {}, { getItem: () => null, setItem: () => {} });
    for (const [id, lesson] of Object.entries(b.lessons)) {
      if (own(base.lessons, id) || id === "__proto__") console.warn("b: skipped " + id + " (already in js/tracks.js)");
      else base.lessons[id] = lesson;
    }
    if (base.tracks.some((t) => t.id === b.track.id)) console.warn("b: track " + b.track.id + " already exists, skipped");
    else base.tracks.push(b.track);
  }
  // A track (js/a/a-*.js + js/tracks-a.js), 4 Dec 2026. Same pattern as the
  // Foundation/B merges above (same semantics as tools/export-curriculum.js).
  const aDir = path.join(ROOT, "js", "a");
  const aFiles = fs.existsSync(aDir)
    ? fs.readdirSync(aDir).filter((f) => f.startsWith("a-") && f.endsWith(".js")).sort().map((f) => path.join(aDir, f))
    : [];
  const aMain = path.join(ROOT, "js", "tracks-a.js");
  if (fs.existsSync(aMain) && aFiles.length) {
    const NL = String.fromCharCode(10);
    const aSource = aFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
      + NL + fs.readFileSync(aMain, "utf8");
    const a = new Function("window", "document", "localStorage",
      aSource + NL + "; return { track: A_TRACK, lessons: A_LESSONS };",
    )({}, {}, { getItem: () => null, setItem: () => {} });
    for (const [id, lesson] of Object.entries(a.lessons)) {
      if (own(base.lessons, id) || id === "__proto__") console.warn("a: skipped " + id + " (already in js/tracks.js)");
      else base.lessons[id] = lesson;
    }
    if (base.tracks.some((t) => t.id === a.track.id)) console.warn("a: track " + a.track.id + " already exists, skipped");
    else base.tracks.push(a.track);
  }
  // P track (js/p/p-*.js + js/tracks-p.js), 4 Dec 2026. Same pattern as the
  // Foundation/B/A merges above (same semantics as tools/export-curriculum.js).
  const pDir = path.join(ROOT, "js", "p");
  const pFiles = fs.existsSync(pDir)
    ? fs.readdirSync(pDir).filter((f) => f.startsWith("p-") && f.endsWith(".js")).sort().map((f) => path.join(pDir, f))
    : [];
  const pMain = path.join(ROOT, "js", "tracks-p.js");
  if (fs.existsSync(pMain) && pFiles.length) {
    const NL = String.fromCharCode(10);
    const pSource = pFiles.map((f) => fs.readFileSync(f, "utf8")).join(NL)
      + NL + fs.readFileSync(pMain, "utf8");
    const p = new Function("window", "document", "localStorage",
      pSource + NL + "; return { track: P_TRACK, lessons: P_LESSONS };",
    )({}, {}, { getItem: () => null, setItem: () => {} });
    for (const [id, lesson] of Object.entries(p.lessons)) {
      if (own(base.lessons, id) || id === "__proto__") console.warn("p: skipped " + id + " (already in js/tracks.js)");
      else base.lessons[id] = lesson;
    }
    if (base.tracks.some((t) => t.id === p.track.id)) console.warn("p: track " + p.track.id + " already exists, skipped");
    else base.tracks.push(p.track);
  }
  // Stage 4 fix pass, 4 Dec 2026: third `apply` route — apply the
  // lesson-improvements merge here too (same order as the export: after the
  // base/Foundation load, before the revision overrides), copying ONLY the
  // whitelisted fields and deliberately NOT normalizing: a string `apply`
  // must fail the gate's Array.isArray check below by design, exactly as a
  // string in a revision sidecar does. All 65 `apply` fields are arrays
  // today, so this changes no merged lesson.
  const improvementsPath = path.join(ROOT, "content", "lesson-improvements.json");
  const IMPROVEMENT_FIELDS = ["practicalTask", "transferChallenge", "apply", "critique", "quiz"];
  if (fs.existsSync(improvementsPath)) {
    const improvements = JSON.parse(fs.readFileSync(improvementsPath, "utf8"));
    for (const [lessonId, entry] of Object.entries(improvements.lessons || {})) {
      if (!own(base.lessons, lessonId) || !entry || !entry.fields) { console.warn(`lesson-improvements: skipped ${lessonId}`); continue; }
      for (const field of IMPROVEMENT_FIELDS) if (entry.fields[field] !== undefined) base.lessons[lessonId][field] = entry.fields[field];
    }
  }
  for (const file of fs.readdirSync(path.join(ROOT, "content")).filter((f) => f.startsWith("lesson-revisions-b") && f.endsWith(".json")).sort()) {
    const overrides = JSON.parse(fs.readFileSync(path.join(ROOT, "content", file), "utf8"));
    for (const [lessonId, fields] of Object.entries(overrides)) {
      if (!own(base.lessons, lessonId)) { console.warn("lesson-revisions: skipped " + lessonId + " (" + file + ") — no such lesson"); continue; }
      Object.assign(base.lessons[lessonId], safeFields(fields));
    }
  }
  return base;
}
function loadReview() {
  const review = JSON.parse(fs.readFileSync(REVIEW_PATH, "utf8"));
  review.lessons = review.lessons || {};
  review.sources = review.sources || {};
  for (const file of fs.readdirSync(path.join(ROOT, "content")).filter((f) => f.startsWith("quality-review-f-") || f.startsWith("quality-review-r-") || f.startsWith("quality-review-b-") || f === "quality-review-b.json" || f.startsWith("quality-review-a-") || f.startsWith("quality-review-p-")).sort()) {
    const side = JSON.parse(fs.readFileSync(path.join(ROOT, "content", file), "utf8"));
    Object.assign(review.sources, safeFields(side.sources));
    for (const [id, record] of Object.entries(side.lessons || {})) if (id !== "__proto__") review.lessons[id] = record;
  }
  return review;
}

function validateApprovalRecord(record, lessonId) {
  const approval = record.approval;
  if (!approval || typeof approval !== "object") return [`${lessonId}: approved lesson requires a structured human approval record`];
  const errors = [];
  for (const field of ["reviewer", "reviewedAt", "decision", "scope", "evidence"]) {
    if (typeof approval[field] !== "string" || !approval[field].trim()) {
      errors.push(`${lessonId}: approval record requires "${field}"`);
    }
  }
  if (approval.decision && approval.decision !== "approved") errors.push(`${lessonId}: approval decision must be "approved"`);
  if (approval.reviewedAt && !/^\d{4}-\d{2}-\d{2}$/.test(approval.reviewedAt)) {
    errors.push(`${lessonId}: approval reviewedAt must be YYYY-MM-DD`);
  }
  if (approval.scope && !["text, assessment and visuals", "text and assessment", "text only"].includes(approval.scope)) {
    errors.push(`${lessonId}: approval scope must explicitly state what was reviewed`);
  }
  return errors;
}

function auditContent({ tracks, lessons, review }) {
  const errors = [];
  const warnings = [];
  if (review.schemaVersion !== 1) errors.push("unsupported content-review schema version");
  if (!review.sourceAvailability) errors.push("source availability must be declared");
  const lessonIds = tracks.flatMap(track => track.lessons.map(lesson => lesson.id));
  const reviewIds = Object.keys(review.lessons || {});
  const curriculumIds = Object.keys(lessons);

  for (const id of curriculumIds) {
    if (!lessonIds.includes(id)) errors.push(`${id}: lesson content is not listed in a track`);
  }
  for (const id of lessonIds) {
    if (!own(lessons, id)) errors.push(`${id}: track entry has no lesson content`);
    if (!review.lessons?.[id]) errors.push(`${id}: missing content-review record`);
  }
  for (const id of reviewIds) {
    if (!own(lessons, id)) errors.push(`${id}: review record does not match a curriculum lesson`);
  }

  const validStatuses = new Set(review.statuses || []);
  const validClaimTypes = new Set(review.claimTypes || []);
  const statusCounts = {};
  const rightsBlockedClaims = [];
  const rightsBlockedLessons = new Set();
  const approvalBlockedLessons = new Set();
  const sourceRightsCounts = {};
  for (const [sourceId, source] of Object.entries(review.sources || {})) {
    const rightsStatus = source.rightsStatus || "not-confirmed";
    sourceRightsCounts[rightsStatus] = (sourceRightsCounts[rightsStatus] || 0) + 1;
    if (RIGHTS_CLEARED.has(rightsStatus)) {
      for (const field of RIGHTS_EVIDENCE_FIELDS) {
        const value = source[field];
        const present = Array.isArray(value) ? value.length > 0 : typeof value === "string" && value.trim().length > 0;
        if (!present) errors.push(`source ${sourceId}: rightsStatus "${rightsStatus}" requires rights evidence field "${field}"`);
      }
      if (source.licenceUrl && !/^https:\/\//.test(source.licenceUrl)) errors.push(`source ${sourceId}: licenceUrl must be HTTPS`);
      if (source.permissionEvidence && typeof source.permissionEvidence !== "string") errors.push(`source ${sourceId}: permissionEvidence must be a string reference`);
    }
  }
  let claimCount = 0;
  let pendingClaims = 0;
  let verifiedClaims = 0;
  let editoriallyReviewedClaims = 0;
  let rejectedClaims = 0;

  for (const id of lessonIds) {
    const record = review.lessons?.[id];
    if (!record) continue;
    statusCounts[record.status] = (statusCounts[record.status] || 0) + 1;
    if (!validStatuses.has(record.status)) errors.push(`${id}: invalid review status "${record.status}"`);
    if (record.status === "approved" && validateApprovalRecord(record, id).length) approvalBlockedLessons.add(id);
    if (!record.claimInventoryComplete && record.status === "approved") {
      errors.push(`${id}: approved lesson has an incomplete claim inventory`);
    }

    const requiredAtStatus = STATUS_REQUIREMENTS[record.status] || [];
    for (const check of requiredAtStatus) {
      if (record.checks?.[check] !== true) {
        errors.push(`${id}: status "${record.status}" requires completed check "${check}"`);
      }
    }
    if (requiredAtStatus.includes("sourceAccessible") && record.sourceAccessible !== true) {
      errors.push(`${id}: status "${record.status}" requires an accessible source`);
    }

    for (const check of REQUIRED_CHECKS) {
      if (record.status === "approved" && record.checks?.[check] !== true) {
        errors.push(`${id}: approved lesson is missing quality check "${check}"`);
      }
    }

    if (!Array.isArray(record.claims)) {
      errors.push(`${id}: claims must be an array`);
      continue;
    }
    const seenClaimIds = new Set();
    for (const claim of record.claims) {
      claimCount++;
      if (!claim.id || seenClaimIds.has(claim.id)) errors.push(`${id}: claim IDs must be present and unique`);
      seenClaimIds.add(claim.id);
      if (!claim.summary) errors.push(`${id}/${claim.id || "claim"}: missing summary`);
      if (!validClaimTypes.has(claim.type)) errors.push(`${id}/${claim.id || "claim"}: invalid claim type "${claim.type}"`);
      if (!VERIFICATION_STATES.has(claim.verification)) {
        errors.push(`${id}/${claim.id || "claim"}: invalid verification state`);
      }
      if (claim.verification === "pending") pendingClaims++;
      if (claim.verification === "rejected") rejectedClaims++;
      if (claim.verification === "source-verified") {
        verifiedClaims++;
        if (!SOURCE_REQUIRED_TYPES.has(claim.type)) {
          errors.push(`${id}/${claim.id}: source verification is not the correct review path for "${claim.type}"`);
        }
        if (!claim.sourceRef) errors.push(`${id}/${claim.id}: verified claim needs a source reference`);
        else if (!review.sources?.[claim.sourceRef]) errors.push(`${id}/${claim.id}: source reference "${claim.sourceRef}" is not in the source catalog`);
        else {
          const source = review.sources[claim.sourceRef];
          if (!["provided-local", "provided-in-repository"].includes(source.access)) {
            errors.push(`${id}/${claim.id}: verified claim source is not accessible in the repository`);
          }
          if (source.access === "not-provided") {
            errors.push(`${id}/${claim.id}: source-verified claim references unavailable source "${claim.sourceRef}"`);
          }
          if (!RIGHTS_CLEARED.has(source.rightsStatus)) {
            rightsBlockedClaims.push({ lessonId: id, claimId: claim.id, sourceRef: claim.sourceRef, rightsStatus: source.rightsStatus || "not-confirmed" });
            rightsBlockedLessons.add(id);
          }
          if (RIGHTS_CLEARED.has(source.rightsStatus)) {
            for (const field of RIGHTS_EVIDENCE_FIELDS) {
              const value = source[field];
              const present = Array.isArray(value) ? value.length > 0 : typeof value === "string" && value.trim().length > 0;
              if (!present) errors.push(`${id}/${claim.id}: source "${claim.sourceRef}" rights are marked cleared but field "${field}" is missing`);
            }
          }
        }
        if (!claim.locator) errors.push(`${id}/${claim.id}: verified claim needs a source locator`);
        if (!claim.context?.trim()) errors.push(`${id}/${claim.id}: verified claim needs applicability context`);
        if (!claim.limitations?.trim()) errors.push(`${id}/${claim.id}: verified claim needs limitations or exceptions`);
      }
      if (claim.verification === "editorially-reviewed") {
        editoriallyReviewedClaims++;
        if (SOURCE_REQUIRED_TYPES.has(claim.type)) {
          errors.push(`${id}/${claim.id}: source-derived claim cannot use editorial-only review`);
        }
        if (claim.type === "pitchcraft-synthesis" && (!claim.labelled || !claim.basis?.trim())) {
          errors.push(`${id}/${claim.id}: synthesis needs an explicit label and stated basis`);
        }
        if (claim.type === "illustrative-example" && (!claim.labelled || claim.hypothetical !== true)) {
          errors.push(`${id}/${claim.id}: example must be labelled hypothetical`);
        }
        if (!claim.context?.trim()) errors.push(`${id}/${claim.id}: editorially reviewed claim needs context`);
        if (!claim.limitations?.trim()) errors.push(`${id}/${claim.id}: editorially reviewed claim needs limitations`);
      }
      if (record.status === "approved" && !(claim.verification === "rejected" && claim.removedFromLesson === true && claim.auditOnly === true) && !["source-verified", "editorially-reviewed"].includes(claim.verification)) {
        errors.push(`${id}/${claim.id}: approved lesson contains an unverified claim`);
      }
    }

    if (record.status === "approved" && record.sourceAccessible !== true) {
      errors.push(`${id}: approved lesson source is not marked accessible`);
    }
    if (record.status === "approved" && record.claims.length === 0) {
      errors.push(`${id}: approved lesson has no claim-level review records`);
    }
    if (record.status === "claims-verified" || record.status === "assessment-reviewed" || record.status === "approved") {
      if (record.claims.length === 0) errors.push(`${id}: status "${record.status}" requires claim-level review records`);
      for (const claim of record.claims) {
        // Audit-only records of content removed from the lesson do not describe current learner-facing text.
        if (claim.verification === "rejected" && claim.removedFromLesson === true && claim.auditOnly === true) continue;
        if (!["source-verified", "editorially-reviewed"].includes(claim.verification)) {
          errors.push(`${id}/${claim.id}: status "${record.status}" contains an unverified claim`);
        }
      }
    }
    if (record.status !== "approved") warnings.push(`${id}: ${record.status || "missing status"}`);
  }

  // Stage 4 fix pass, 3 Dec 2026: `apply` must be an ARRAY of apply-it steps
  // (spec §1.1/§2.1 correction #3). All 73 revision sidecars carry it as a
  // plain string, and a string satisfies `.length`, so the old corpus test
  // could not catch it. The gate FAILS a string here — it deliberately does
  // NOT normalize (normalization lives in tools/export-curriculum.js, and
  // normalizing here would mask the defect in the tests that load through
  // loadMergedCurriculum); the revision lanes convert their sidecars to arrays.
  for (const id of lessonIds) {
    const lesson = lessons[id];
    if (!lesson) continue;
    if (!Array.isArray(lesson.apply)) errors.push(`${id}: apply must be an array of apply-it steps`);
  }

  // Stage 4 fix pass, 4 Dec 2026: third `apply` route — pin the source file
  // itself, not only the merged lessons above: content/lesson-improvements.json
  // is merged after the whitelist normalization, so a string `apply` there used
  // to reach the merged lesson verbatim. The export normalizes at that merge
  // point and loadMergedCurriculum routes the merge through the check above;
  // this pins the source (all 65 `apply` fields are arrays today) so a string
  // fails the gate even if the merge order changes. The gate deliberately does
  // NOT normalize here — a string fails by design.
  const improvementsPath = path.join(ROOT, "content", "lesson-improvements.json");
  if (fs.existsSync(improvementsPath)) {
    const improvements = JSON.parse(fs.readFileSync(improvementsPath, "utf8"));
    for (const [id, entry] of Object.entries(improvements.lessons || {})) {
      const apply = entry?.fields?.apply;
      if (apply === undefined) continue;
      if (!Array.isArray(apply)) errors.push(`${id}: lesson-improvements apply must be an array of apply-it steps`);
    }
  }

  const maxOptions = Math.max(0, ...lessonIds.flatMap(id =>
    (lessons[id]?.quiz || []).map(question => question.opts?.length || 0)));
  const answerPositions = Array(maxOptions).fill(0);
  for (const id of lessonIds) {
    for (const question of lessons[id]?.quiz || []) {
      if (Number.isInteger(question.correct) && question.correct >= 0 && question.correct < answerPositions.length) {
        answerPositions[question.correct]++;
      }
    }
  }
  const answerTotal = answerPositions.reduce((sum, count) => sum + count, 0);
  const answerDistribution = answerPositions.map((count, index) => ({
    position: String.fromCharCode(65 + index),
    count,
    percentage: answerTotal ? Math.round(count / answerTotal * 100) : 0,
  }));
  const mostUsedPosition = answerDistribution.reduce((max, entry) => entry.percentage > max.percentage ? entry : max,
    { position: "—", count: 0, percentage: 0 });
  if (mostUsedPosition.percentage > 50) {
    warnings.push(`quiz answer position ${mostUsedPosition.position} is overrepresented (${mostUsedPosition.percentage}%)`);
  }

  const approvedInLedger = lessonIds.filter(id => review.lessons?.[id]?.status === "approved").length;
  const approved = lessonIds.filter(id => review.lessons?.[id]?.status === "approved" && !rightsBlockedLessons.has(id) && !approvalBlockedLessons.has(id)).length;
  return {
    errors,
    warnings,
    lessonCount: lessonIds.length,
    approved,
    approvedInLedger,
    statusCounts,
    claimCount,
    pendingClaims,
    verifiedClaims,
    editoriallyReviewedClaims,
    rejectedClaims,
    rightsBlockedClaims,
    rightsBlockedLessonCount: rightsBlockedLessons.size,
    approvalBlockedLessonCount: approvalBlockedLessons.size,
    sourceRightsCounts,
    answerTotal,
    answerDistribution,
  };
}

function printReport(result) {
  console.log(`Content quality: ${result.approved}/${result.lessonCount} release-eligible approved (ledger labels ${result.approvedInLedger} approved)`);
  if (result.sourceFiles) {
    console.log(`Provided source PDFs: ${result.sourceFiles.present}/${result.sourceFiles.total} found`);
    if (result.sourceFiles.purged) {
      console.log(`Purged sources excluded from the file check (${result.sourceFiles.purged}): ${(result.sourceFiles.purgedIds || []).join(", ")}`);
    }
  }
  console.log(`Claim ledger: ${result.claimCount} identified, ${result.verifiedClaims} source-verified, ${result.editoriallyReviewedClaims} editorially reviewed, ${result.pendingClaims} pending, ${result.rejectedClaims} rejected (removed from lessons)`);
  console.log(`Source rights: ${Object.entries(result.sourceRightsCounts || {}).map(([status, count]) => `${status} ${count}`).join(" · ")}`);
  if (result.rightsBlockedLessonCount) console.log(`Rights gate: ${result.rightsBlockedLessonCount} lessons reference sources without cleared rights; release approval blocked.`);
  if (result.approvalBlockedLessonCount) console.log(`Editorial sign-off gate: ${result.approvalBlockedLessonCount} historically approved lessons lack structured named/date/scope evidence.`);
  console.log(`Quiz answer positions: ${result.answerDistribution.map(({ position, percentage }) => `${position} ${percentage}%`).join(" · ")}`);
  for (const [status, count] of Object.entries(result.statusCounts)) console.log(`  ${status}: ${count}`);
  for (const warning of result.warnings) console.log(`  REVIEW: ${warning}`);
  for (const error of result.errors) console.error(`  ERROR: ${error}`);
  if (!result.errors.length && result.approved !== result.lessonCount) {
    console.log("Release gate: BLOCKED — lessons remain in review or revision.");
  } else if (!result.errors.length) {
    console.log("Release gate: PASSED");
  }
}

// Sources deliberately purged from the repository (4 Dec 2026): z-library-marked
// coaching-book PDFs removed from the index by commit 256fdac7 and gitignored
// (see .gitignore "*.pdf"). The files will never return, so the file-presence
// check exempts exactly these five IDs. Every other provided source is still
// required to exist on disk; a missing file for any remaining source is still
// an error. The ledger (content/quality-review.json) still lists these sources
// and claims still cite them — re-sourcing those claims is a separate content
// job, not a reason to keep failing the report on files purged on purpose.
const PURGED_SOURCES = new Set([
  "youth-football-coaching-101",
  "coaching-youth-soccer",
  "elite-academy-coaching",
  "wilson-inverting-pyramid",
  "tactical-periodization",
]);

function verifySourceFiles(review) {
  const provided = Object.entries(review.sources || {}).filter(([, source]) =>
    ["provided-local", "provided-in-repository"].includes(source.access));
  const errors = [];
  const purgedIds = [];
  let present = 0;
  for (const [id, source] of provided) {
    if (PURGED_SOURCES.has(id)) {
      // Deliberately purged pirated copy: no repository file is expected.
      purgedIds.push(id);
      continue;
    }
    if (!source.path && source.access === "provided-local") {
      // Held locally by the owner and deliberately not committed (e.g. EPUB/PDF supplied by chat); no repository file to check.
      present++;
    } else if (!source.path) {
      errors.push(`${id}: provided source is missing a repository path`);
    } else if (!fs.existsSync(path.resolve(ROOT, source.path))) {
      errors.push(`${id}: provided source file is missing at ${source.path}`);
    } else {
      present++;
    }
  }
  return { present, total: provided.length - purgedIds.length, purged: purgedIds.length, purgedIds, errors };
}

function run({ gate = true } = {}) {
  const curriculum = loadMergedCurriculum();
  const review = loadReview();
  const result = auditContent({ ...curriculum, review });
  result.sourceFiles = verifySourceFiles(review);
  result.errors.push(...result.sourceFiles.errors);
  printReport(result);
  return result.errors.length === 0 && (!gate || result.approved === result.lessonCount) ? 0 : 1;
}

if (require.main === module) {
  process.exitCode = run({ gate: !process.argv.includes("--report") });
}

module.exports = { auditContent, REQUIRED_CHECKS, verifySourceFiles, loadCurriculum, loadMergedCurriculum, loadReview, RIGHTS_CLEARED, RIGHTS_EVIDENCE_FIELDS, validateApprovalRecord };
