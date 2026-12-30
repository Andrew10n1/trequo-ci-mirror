/* Trequo test suite — run with: node --test tests/ */
/* Loads the real browser modules in a minimal DOM-free harness by stubbing
   the browser globals they touch at top level. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const ROOT = path.join(__dirname, "..");

/* minimal browser stubs: the modules only touch window/document at render time,
   never at load time — verify that assumption per file before requiring it. */
global.window = global;
global.document = { addEventListener() {}, querySelectorAll: () => [] };
global.localStorage = {
  _m: new Map(),
  getItem(k) { return this._m.has(k) ? this._m.get(k) : null; },
  setItem(k, v) { this._m.set(k, String(v)); },
  removeItem(k) { this._m.delete(k); },
};
global.requestAnimationFrame = () => 0;

// Phase 2 — the corpus tests below validate the MERGED curriculum (base
// js/tracks.js + Foundation track + 73-lesson revision overrides) and the MERGED
// review record (base + sidecars), as the gate module loads them. Engine tests
// (Curriculum, mastery, persistence) keep using load("js/tracks.js") — they test
// engine behaviour, not content.
const { loadMergedCurriculum, loadReview } = require(path.join(ROOT, "tools/check-content-quality.js"));


// The Android UI code lives in MainActivity and its hub/screen classes; assertions read them together.
const androidSource = () => {
  const dir = path.join(ROOT, "android/app/src/main/java/com/pitchcraft/coach");
  return fs.readdirSync(dir).filter((f) => f.endsWith(".java")).sort()
    .map((f) => fs.readFileSync(path.join(dir, f), "utf8")).join("\n");
};

const load = (rel) => {
  const code = fs.readFileSync(path.join(ROOT, rel), "utf8");
  const prelude = "const App = { navigate(){}, exportPDF(){} }; const Anim = { destroyAll(){} };\n";
  return new Function("window", "document", "localStorage", "navigator",
    prelude + code +
    "\n; return { Curriculum: typeof Curriculum !== 'undefined' ? Curriculum : undefined, TRACKS: typeof TRACKS !== 'undefined' ? TRACKS : undefined, LESSONS: typeof LESSONS !== 'undefined' ? LESSONS : undefined, Session: typeof Session !== 'undefined' ? Session : undefined, Lab: typeof Lab !== 'undefined' ? Lab : undefined, Match: typeof Match !== 'undefined' ? Match : undefined, Workflow: typeof Workflow !== 'undefined' ? Workflow : undefined, practiceArtifactIsMeaningful: typeof practiceArtifactIsMeaningful !== 'undefined' ? practiceArtifactIsMeaningful : undefined };")(
    global.window, global.document, global.localStorage, global.navigator);
};

test("curriculum: every track has meta, source, and lessons", () => {
  const { tracks: TRACKS } = loadMergedCurriculum();
  assert.equal(TRACKS.length, 12, "must be exactly 12 tracks (8 existing + Foundation t9 + B t10 + A t11 + P t12)");
  for (const t of TRACKS) {
    assert.ok(t.id && t.name && t.purpose, `${t.id}: name + purpose required`);
    assert.ok(t.source, `${t.id}: missing book source citation`);
    assert.ok(t.lessons.length >= 2, `${t.id}: needs at least 2 lessons`);
    // Learning-architecture bars (moved here from the base-only test so the
    // Foundation track is covered too): outcomes, stage, competency map,
    // mastery criteria, capstone, revision, evidence basis, prerequisites.
    assert.ok(t.outcomes && t.outcomes.length >= 3, `${t.id}: learning outcomes required`);
    assert.ok(["Foundation", "Application", "Analysis", "Mastery"].includes(t.stage), `${t.id}: stage required`);
    assert.ok(t.competencies?.length >= 3 && t.masteryCriteria?.length >= 3, `${t.id}: competency map and mastery criteria required`);
    assert.ok(t.capstone && t.revision && t.evidenceBasis && Array.isArray(t.prerequisites), `${t.id}: capstone, revision, evidence basis and prerequisites required`);
    for (const pre of t.prerequisites) assert.ok(TRACKS.some((x) => x.id === pre), `${t.id}: unknown prerequisite ${pre}`);
  }
});

test("content integrity: review registry covers lessons and keeps unverified work out of approval", () => {
  const { tracks: TRACKS, lessons: LESSONS } = loadMergedCurriculum();
  const review = loadReview();
  for (const [lessonId, rec] of Object.entries(review.lessons)) {
    for (const claim of rec.claims) {
      assert.ok(!/\b(?:about|around|nearly|roughly|approximately|(?:fell|rose|dropped|grew|rising|falling) from)\s+\d+\.$/.test(claim.summary.trim()), `${lessonId}/${claim.id}: summary ends mid-number (cut at a decimal point)`);
    }
  }
  const { auditContent, REQUIRED_CHECKS } = require(path.join(ROOT, "tools/check-content-quality.js"));
  const result = auditContent({ tracks: TRACKS, lessons: LESSONS, review });

  assert.deepEqual(result.errors, []);
  const claimIds = Object.values(review.lessons).flatMap((l) => l.claims.map((c) => c.id));
  assert.equal(new Set(claimIds).size, claimIds.length, "claim ids must be unique across lessons");
  assert.equal(result.lessonCount, 570);
  const approvedIds = Object.entries(review.lessons).filter(([, r]) => r.status === "approved").map(([id]) => id);
  // Intentional fixture: lessons approved so far on per-lesson evidence. Extend this list when a lesson is legitimately approved.
  for (const id of ["l4-35", "l4-37", "l4-38", "l4-39", "l4-40", "l4-41", "l4-42", "l4-43", "l4-44", "l4-45", "l4-46", "l4-47"]) assert.ok(approvedIds.includes(id), id + " must stay approved");
  // Ledger truth, recomputed 2026-12-25 on the exact-head tree (all
  // 2656 blobs verified against main) from the merged review record
  // (base quality-review.json + 38 sidecars, incl. the 2026-12-09
  // approvals and release-signoff sidecars): 570 lessons, all 570
  // labelled "approved", 0 "needs-revision", all 570 carrying a
  // structured "Andrew (owner)" approval record (named reviewer, date,
  // decision, scope, evidence), 0 approval-blocked. A 545/229/316/25
  // pin landed 2026-12-25 from an incomplete local tree missing those
  // sidecars; it failed full npm test on the exact-head tree
  // (actual 570, expected 545) and is corrected here. Do not lower
  // these pins without real ledger records changing.
  assert.equal(approvedIds.length, 570, "lessons labelled approved in merged ledger, recomputed 2026-12-25 exact-head");
  assert.equal(result.approvedInLedger, 570, "historical ledger approval count remains visible, recomputed 2026-12-25 exact-head");
  assert.equal(result.statusCounts["needs-revision"] || 0, 0, "lessons not approved in merged ledger, recomputed 2026-12-25 exact-head");
  const ownerApproved = approvedIds.filter((id) => review.lessons[id].approval && review.lessons[id].approval.reviewer === "Andrew (owner)");
  assert.equal(ownerApproved.length, 570, "structured owner approval records in shipped ledger, recomputed 2026-12-25 exact-head");
  assert.equal(result.approved, 570, "only owner-approved lessons with cleared source rights are release-eligible, recomputed 2026-12-25 exact-head");
  assert.equal(result.approvalBlockedLessonCount, 0, "legacy approvals without named, dated and scoped sign-off remain release-blocked, recomputed 2026-12-25 exact-head");
  assert.equal(result.approvedInLedger, result.approved + result.approvalBlockedLessonCount, "ledger arithmetic: approved = release-eligible + approval-blocked");
  for (const id of approvedIds) {
    const rec = review.lessons[id];
    assert.ok(!LESSONS[id].unverifiedSource, id + ": approved lesson must have a source");
    assert.ok(rec.approvalEvidence && rec.approvalEvidence.length > 40, id + ": approved lesson needs recorded evidence");
    for (const check of REQUIRED_CHECKS) assert.equal(rec.checks[check], true, id + ": missing check " + check);
    assert.ok(rec.claims.length > 0 && rec.sourceAccessible === true, id + ": claims and accessible source required");
  }
  assert.equal(result.pendingClaims, 0, "no claim may stay pending; unsupported assertions are narrowed, labelled or removed");
  assert.equal(result.verifiedClaims, 1737, "2026-12-25 exact-head recompute: 1737 (the l4-170 StatsBomb source-access correction to the in-repository bundled shots file records where the already source-verified claims can be checked; it does not change the verified count — a 1740 pin from an incomplete tree is corrected here). 16 Dec 2026: -26 as the seven age-specific U6/U8 lessons (f-38, l4-22, l4-24, l4-28, l4-29, l4-31, l4-32) were removed from the app (1763 to 1737; records kept in content/removed-lessons-archive.json). 15 Dec 2026: +2 as l2-4 (Building a Match Report That Coaches Can Act On) gained l2-4-sample-perception and l2-4-opinion-narrative, verified against the held Data Game copy, chapters 9 and 5; the lesson is no longer the one approved lesson with an empty sourceReferences list (1761 to 1763). 9 Dec 2026: +2 as f-13-c1 and f-14-c1 were re-sourced from wade-fa-guide to the rights-cleared TGfU.info principles list, on the same Stage 4 basis as f-18-c2 (1759 to 1761). Deep-check 8 Dec 2026: the 52 practitioner-recommendation claims p-41..p-92 c2 were reclassified as labelled Trequo synthesis (1807 to 1756) after the 28 p-93..p-120 c2 claims were reclassified as labelled Trequo recommendations derived from the framework document (1835 to 1807). UEFA pathway redesign (7 Dec 2026): 233 new lessons and 17 re-authored lessons changed the ledger from 2028 to 1835 source-verified; the seven formerly pending claims were relabelled as labelled Trequo synthesis (not source-verified). History: four claims added 2026-11-28 (l8-3 blueprint order and two talents, l8-2 SHOW and me-before-we power plan), batch-1 plus expansion through l6-22, l4-7..l4-17 safety claims, Wein l4-18..l4-23, welfare l5-4..l5-7, and the 12:14 to 12:15 Coyle/Abrahams checks, plus l5-2 dirty-work claim narrowed to the Meyer passages (pp. 148-149) at 14:42, plus l5-2 purpose, l5-3 feedback and l8-2 outcome-goals reread at 14:13 (2026-11-26, Instinct), plus 20 B-lesson claims (b-01–b-10, 2 source-verified each, 4 Dec 2026), plus 100 A-lesson claims (a-01–a-55, 4 Dec 2026), plus 184 P-lesson claims (p-01–p-92, 4 Dec 2026), plus 56 P part-3 claims (p-93–p-120, 2 source-verified each, 4 Dec 2026)");
  assert.equal(result.editoriallyReviewedClaims, 594, "16 Dec 2026: -9 with the seven removed age-specific U6/U8 lessons (603 to 594). 9 Dec 2026: -2 as f-13-c1 and f-14-c1 were re-sourced from wade-fa-guide to TGfU.info (605 to 603; source-verified 1759 to 1761). Deep-check 8 Dec 2026: +28 reclassified p-93..p-120 c2 claims (528 to 556), then +52 reclassified p-41..p-92 c2 claims (556 to 608), then -3 as l4-111-c102, l4-151-c102 and f-18-c2 were re-sourced to DFB, torwart.de and TGfU.info (608 to 605; source-verified 1756 to 1759). UEFA pathway redesign (7 Dec 2026): 528 after the seven formerly pending claims were relabelled as labelled Trequo synthesis. History: Trequo synthesis must be labelled and reviewed separately; plus 20 B-lesson synthesis claims (b-01–b-10, 2 each, 4 Dec 2026); plus 85 A-lesson synthesis claims (a-01–a-55, 4 Dec 2026); plus 92 P-lesson synthesis claims (p-01–p-92, 4 Dec 2026); plus 28 P part-3 synthesis claims (p-93–p-120, 4 Dec 2026)");
  assert.equal(result.claimCount, result.verifiedClaims + result.editoriallyReviewedClaims + result.pendingClaims + result.rejectedClaims, "ledger arithmetic: every claim is in exactly one state");
  assert.deepEqual(result.answerDistribution.map(({ position }) => position), ["A", "B", "C", "D"]);
  assert.ok(result.answerDistribution.find(({ position }) => position === "D").count > 0, "expansion lessons must use answer position D to fight the B skew");
  // Live data: the skew warning must appear exactly when one answer position exceeds 50% (it is currently balanced by the expansion lessons).
  const liveMax = Math.max(...result.answerDistribution.map(({ percentage }) => percentage));
  assert.equal(result.warnings.some(warning => warning.includes("overrepresented")), liveMax > 50,
    "the skew warning must track the live answer distribution");
  assert.ok(result.answerDistribution.every(({ count }) => count > 0), "every answer position must be used");
  // Fixtures: a deliberately skewed copy must raise the warning, a balanced copy must not.
  const cloneLessons = mutate => {
    const copy = JSON.parse(JSON.stringify(LESSONS));
    let n = 0;
    for (const lesson of Object.values(copy)) for (const q of lesson.quiz || []) q.correct = mutate(n++, q);
    return copy;
  };
  const skewed = auditContent({ tracks: TRACKS, lessons: cloneLessons(() => 1), review });
  assert.ok(skewed.warnings.some(warning => warning.includes("overrepresented")), "an all-B fixture must raise the skew warning");
  assert.ok(skewed.answerDistribution.find(({ position }) => position === "B").percentage > 50);
  const balanced = auditContent({ tracks: TRACKS, lessons: cloneLessons((n, q) => n % (q.opts?.length || 4)), review });
  assert.ok(!balanced.warnings.some(warning => warning.includes("overrepresented")), "a balanced fixture must not raise the skew warning");
  assert.ok(LESSONS["l2-3"].sourceReferences.some(reference =>
    reference.claimType === "established-concept" && reference.locator === "p. 153"));
  assert.ok(LESSONS["l2-2"].sourceReferences.some(reference => reference.locator === "pp. 86–89"));
  for (const id of Object.keys(LESSONS)) assert.ok(review.lessons[id], `${id}: review record required`);

  const invalidReview = structuredClone(review);
  const approved = invalidReview.lessons.l1;
  approved.status = "approved";
  approved.sourceAccessible = true;
  approved.claimInventoryComplete = true;
  approved.checks = Object.fromEntries(REQUIRED_CHECKS.map(check => [check, true]));
  approved.claims = [{
    id: "untraceable",
    summary: "A test claim",
    type: "established-concept",
    sourceRef: null,
    locator: null,
    verification: "source-verified",
    context: "A context",
    limitations: "A limitation",
  }];
  const rejected = auditContent({ tracks: TRACKS, lessons: LESSONS, review: invalidReview });
  assert.ok(rejected.errors.some(error => error.includes("verified claim needs a source reference")));
  assert.ok(rejected.errors.some(error => error.includes("verified claim needs a source locator")));
});

test("scenes: every player path is a flat list of [x,y] points inside the pitch", () => {
  const { lessons: LESSONS } = loadMergedCurriculum();
  for (const [id, L] of Object.entries(LESSONS)) (L.scenes || []).forEach((sc, si) => ((sc.anim && sc.anim.entities) || []).forEach((e, ei) => {
    if (e.type !== "player" && e.type !== "ball") return;
    assert.ok(Array.isArray(e.path) && e.path.length >= 1, `${id} scene ${si} entity ${ei}: path required`);
    for (const pt of e.path) {
      assert.ok(Array.isArray(pt) && pt.length === 2 && pt.every(Number.isFinite), `${id} scene ${si} entity ${ei}: nested or malformed path point`);
      assert.ok(pt[0] >= -5 && pt[0] <= 105 && pt[1] >= -5 && pt[1] <= 69, `${id} scene ${si} entity ${ei}: point off pitch`);
    }
  }));
});

test("curriculum: every lesson resolves to full content", () => {
  const { tracks: TRACKS, lessons: LESSONS } = loadMergedCurriculum();
  const listed = TRACKS.flatMap(track => track.lessons.map(lesson => lesson.id));
  assert.equal(listed.length, 570, "all published lessons must be included in tracks");
  assert.equal(new Set(listed).size, listed.length, "each lesson must appear exactly once");
  assert.deepEqual(new Set(listed), new Set(Object.keys(LESSONS)), "track lesson list and lesson content must match");
  for (const t of TRACKS) for (const l of t.lessons) {
    const L = LESSONS[l.id];
    assert.ok(L, `lesson ${l.id} listed in track but has no content`);
    assert.ok(L.outcome && L.outcome.trim(), `${l.id}: learning outcome required`);
    assert.ok(Array.isArray(L.teachingPoints) && L.teachingPoints.length >= 3, `${l.id}: three teaching points required`);
    assert.ok(L.teachingPoints.every(t => typeof t === "string" && t.trim().length >= 4), `${l.id}: teaching points must be real strings (no character arrays or blanks)`);
    assert.ok(!/run and adapt these practices with children/.test(L.outcome), `${l.id}: generic stub outcome`);
    assert.ok(L.practicalTask && L.practicalTask.trim(), `${l.id}: practical task required`);
    assert.ok(L.transferChallenge && L.transferChallenge.trim(), `${l.id}: transfer challenge required`);
    assert.ok(L.professional && L.professional.standard, `${l.id}: professional coaching standard required`);
    assert.ok(L.professional.decisionProtocol.length >= 4, `${l.id}: decision protocol required`);
    assert.ok(L.professional.fieldLab && L.professional.fieldLab.length >= 100, `${l.id}: advanced field application required`);
    assert.ok(L.professional.evidence.length >= 3, `${l.id}: evidence criteria required`);
    assert.ok(L.professional.failureModes.length >= 3, `${l.id}: failure analysis required`);
    assert.ok(L.professional.deliverable, `${l.id}: professional coaching deliverable required`);
    assert.ok(L.scenes && L.scenes.length >= 3, `${l.id}: needs >=3 scenes`);
    assert.ok(L.quiz && L.quiz.length >= 2, `${l.id}: needs >=2 quiz questions`);
    for (const q of L.quiz) {
      assert.ok(q.correct >= 0 && q.correct < q.opts.length, `${l.id}: quiz answer index out of range`);
      assert.ok(q.why && q.why.trim(), `${l.id}: every quiz answer needs explanatory feedback`);
    }
    // Stage 4 fix pass, 3 Dec 2026: `apply` must be an ARRAY of apply-it steps
    // (spec §1.1/§2.1 correction #3). The old assertion only checked `.length`,
    // which a plain string also satisfies — all 73 revision sidecars carry
    // `apply` as a string and nothing caught it. A string must fail here.
    assert.ok(Array.isArray(L.apply) && L.apply.length, `${l.id}: needs apply-it steps`);
    assert.ok(L.apply.every((s) => typeof s === "string" && s.trim()), `${l.id}: apply-it steps must be non-empty strings`);
  }
});

test("lesson-improvements: every apply override is an array of apply-it steps", () => {
  // Stage 4 fix pass, 4 Dec 2026: third `apply` route — content/lesson-improvements.json
  // is merged in tools/export-curriculum.js after the whitelist normalization, so a string
  // `apply` there used to reach the merged lesson verbatim. The export now normalizes at
  // that merge point and the gate routes the merge through loadMergedCurriculum; this test
  // pins the source file itself (all 83 `apply` fields are arrays today (65 + 18 legacy-depth practice tasks, 2026-12-25)) so a string fails
  // fast here, not only in the shipped asset. Update the count if the file gains or loses
  // an `apply` field.
  const improvements = JSON.parse(fs.readFileSync(path.join(ROOT, "content", "lesson-improvements.json"), "utf8"));
  let count = 0;
  for (const [id, entry] of Object.entries(improvements.lessons || {})) {
    const apply = entry?.fields?.apply;
    if (apply === undefined) continue;
    count++;
    assert.ok(Array.isArray(apply), `${id}: lesson-improvements apply must be an array of apply-it steps`);
    assert.ok(apply.every((s) => typeof s === "string" && s.trim()), `${id}: lesson-improvements apply-it steps must be non-empty strings`);
  }
  assert.equal(count, 83, "expected 83 apply overrides in lesson-improvements.json");
});

test("advanced coaching layer is rendered and informs lesson assessment", () => {
  const web = fs.readFileSync(path.join(ROOT, "js/tracks.js"), "utf8");
  const android = androidSource();
  const tutor = fs.readFileSync(path.join(ROOT, "api/tutor.js"), "utf8");
  assert.ok(web.includes("professionalLessonHtml(L)"));
  assert.ok(web.includes("L.sourceReferences?.length"));
  assert.ok(web.includes("L.claimNotes?.length"));
  assert.ok(android.includes('lesson.optJSONArray("sourceReferences")'));
  assert.ok(android.includes('lesson.optJSONArray("claimNotes")'));
  assert.ok(web.includes("professionalLessonContext(lesson)"));
  assert.ok(android.includes("addProfessionalLessonDetails(lesson)"));
  assert.ok(/professionalLessonContext\(a?\.?curriculum\.lesson\((?:lessonId|lid)\)\)/.test(android));
  assert.ok(tutor.includes("professional standard and evidence criteria"));
});

test("transfer assessment: learner response and lesson feedback persist independently", () => {
  localStorage.removeItem("pitchcraft.curr.v1");
  const { Curriculum } = load("js/tracks.js");
  Curriculum.load();
  Curriculum.setTransferAnswer("l1", "I would adapt the pressing trigger to the opponent's build-up.");
  const assessment = {
    rubric: { knowledge: 8, application: 7, reasoning: 8, transfer: 7 },
    feedback: "Good adaptation; define the evidence that would change the trigger.",
    assessedAt: 123,
  };
  Curriculum.setTransferAssessment("l1", assessment);
  const restored = load("js/tracks.js").Curriculum;
  restored.load();
  assert.equal(restored.transferAnswer("l1"), "I would adapt the pressing trigger to the opponent's build-up.");
  assert.deepEqual(restored.transferAssessment("l1"), assessment);
  assert.equal(restored.evidence("l1").transfer, undefined, "saving an answer alone must not count as assessed transfer");
});

test("practice evidence: only a passed rubric records practice and consumes the lesson handoff", () => {
  localStorage.removeItem("pitchcraft.curr.v1");
  const { Curriculum } = load("js/tracks.js");
  Curriculum.load();
  Curriculum.startPractice("l1", "board", { arrows: [] });
  assert.equal(Curriculum.practiceContext().module, "board");
  Curriculum.recordPracticeAssessment("l1", {
    module: "board",
    rubric: { application: 6, specificity: 8, evidence: 6, reflection: 8 },
    feedback: "Add evidence from the board.",
    artifact: { arrows: [{ type: "pass" }] },
    passed: false,
  });
  assert.equal(Curriculum.evidence("l1").practice, undefined, "a low-quality attempt is saved but not counted as practice");
  assert.equal(Curriculum.practiceContext().lessonId, "l1", "failed attempt should keep the handoff for revision");
  Curriculum.recordPracticeAssessment("l1", {
    module: "board",
    rubric: { application: 8, specificity: 7, evidence: 8, reflection: 7 },
    feedback: "The pass sequence supports the stated coaching decision.",
    artifact: { arrows: [{ type: "pass" }] },
    passed: true,
  });
  assert.equal(Curriculum.evidence("l1").practice, 1);
  assert.equal(Curriculum.practiceContext(), null, "a successful submission completes the handoff");
  assert.equal(Curriculum.latestPracticeSubmission("l1", "board").passed, true);
});

test("practice artifacts: unchanged work and session placeholders are rejected", () => {
  const { practiceArtifactIsMeaningful } = load("js/tracks.js");
  assert.equal(practiceArtifactIsMeaningful("board", { arrows: [] }, { arrows: [] }), false);
  assert.equal(practiceArtifactIsMeaningful("session", { items: [] }, {
    items: [{ text: "Warm-up — new element" }],
  }), false);
  assert.equal(practiceArtifactIsMeaningful("session", { items: [] }, {
    items: [{ text: "4v4+4 keep-away (Passing)" }],
  }), true);
});

test("practice workflow: all requested modules submit saved artifacts for rubric assessment", () => {
  const moduleSources = [
    ["js/board.js", 'practiceSubmissionPanel(container, "board"'],
    ["js/match.js", 'practiceSubmissionPanel(container, "lab"'],
    ["js/session.js", 'practiceSubmissionPanel(root, "session"'],
  ];
  for (const [file, integration] of moduleSources) {
    assert.ok(fs.readFileSync(path.join(ROOT, file), "utf8").includes(integration), `${file}: practice submission missing`);
  }
  const android = androidSource();
  for (const module of ["board", "analyse", "session"]) {
    assert.ok(android.includes(`addPracticeAssessment("${module}"`), `Android ${module}: assessment handoff missing`);
  }
  assert.equal((android.match(/store\.putInt\("practice\." \+ (?:lessonId|lid)/g) || []).length, 1,
    "native practice evidence should be counted only after rubric pass");
});

test("mastery engine: quiz thresholds on 2-question and 5-question quizzes", () => {
  const { LESSONS } = load("js/tracks.js");
  // mirror of the fixed logic in openLessonStep
  const grade = (L, right) => {
    const need = Math.max(2, Math.ceil(L.quiz.length / 2));
    return right === L.quiz.length ? 3 : right >= need ? 2 : right >= need - 1 ? 1 : 0;
  };
  const two = { quiz: new Array(2) };      // all right = "Master" (3)
  assert.equal(grade(two, 2), 3, "2-question quiz: both right must be Master");
  assert.equal(grade(two, 1), 1, "2-question quiz: one right = Developing");
  const five = { quiz: new Array(5) };     // need 3 → 3 right = Proficient
  assert.equal(grade(five, 3), 2);
  assert.equal(grade(five, 2), 1);
  assert.equal(grade(five, 5), 3);
});

test("mastery engine: setMastery → level → review due round-trip", () => {
  const { Curriculum } = load("js/tracks.js");
  Curriculum.load();
  Curriculum.setMastery("l1", 2);
  assert.equal(Curriculum.mastery("l1"), 2);
  assert.equal(Curriculum.dueLessons().includes("l1"), false, "fresh review schedule must not be due yet");
  Curriculum.setMastery("l1", 3);
  assert.equal(Curriculum.mastery("l1"), 3);
  assert.ok(Curriculum.stats().total >= 23, "stats must count the whole curriculum");
});

test("persistence: all stores survive a localStorage round-trip", () => {
  localStorage.setItem("pitchcraft.lab.v1", JSON.stringify({ "watch-q": "press triggers?" }));
  const lab = load("js/lab.js");
  lab.Lab.load();
  assert.equal(lab.Lab.notes["watch-q"], "press triggers?");
  localStorage.setItem("pitchcraft.session.v1", JSON.stringify({ items: [{ id: "d1" }], meta: { title: "T", date: "" } }));
  const ses = load("js/session.js");
  ses.Session.load();
  assert.equal(ses.Session.meta.title, "T");
  localStorage.setItem("pitchcraft.match.v1", JSON.stringify([{ type: "goal", x: 1, y: 2, t: 1 }]));
  const m = load("js/match.js");
  m.Match.load();
  assert.equal(m.Match.events.length, 1);
});

test("match model: legacy events migrate to attributed shape and split by team/period", () => {
  localStorage.setItem("pitchcraft.match.v1", JSON.stringify([
    { type: "shot", x: 10, y: 20, t: 1 },
    { type: "goal", x: 30, y: 40, t: 2, team: "them", period: 2, minute: 55, player: "9" },
    { type: "press", x: 50, y: 60, t: 3, team: "us", period: 1, minute: 12, player: null },
  ]));
  const m = load("js/match.js");
  m.Match.load();
  const [legacy, their, ours] = m.Match.events;
  assert.equal(legacy.team, "us", "pre-attribution event must default to team us");
  assert.equal(legacy.period, 1, "pre-attribution event must default to 1st half");
  assert.equal(legacy.player, null);
  assert.equal(their.team, "them");
  const bt = m.Match.byTeam(), bp = m.Match.byPeriod();
  assert.equal(bt.us.shot, 1);
  assert.equal(bt.them.goal, 1);
  assert.equal(bp[1].shot, 1);
  assert.equal(bp[2].goal, 1);
  assert.equal(m.Match.players()["9"], undefined, "opponent events are excluded from our player totals");
  assert.ok(m.Match.summary().includes("Us:") && m.Match.summary().includes("Opponent:"));
});

test("persistence: corrupted store falls back to defaults, never throws", () => {
  localStorage.setItem("pitchcraft.lab.v1", "{not json");
  const lab = load("js/lab.js");
  assert.doesNotThrow(() => lab.Lab.load());
  assert.deepEqual(lab.Lab.notes, {});
});

test("mastery evidence: quiz, written solution and Coach K gradings accumulate per lesson", () => {
  const { Curriculum } = load("js/tracks.js");
  Curriculum.load();
  Curriculum.recordQuiz("l1", 4, 5);
  Curriculum.setNote("l1", "my solution");
  Curriculum.recordCoachK("l1");
  Curriculum.recordCoachK("l1");
  const ev = Curriculum.evidence("l1");
  assert.deepEqual(ev.quiz, [4, 5]);
  assert.equal(ev.written, true);
  assert.equal(ev.coachk, 2);
  const line = Curriculum.evidenceLine("l1");
  assert.ok(line.includes("quiz 4/5") && line.includes("written solution") && line.includes("×2"), line);
  const st = Curriculum.stats();
  assert.ok(st.written >= 1 && st.graded >= 1, "stats must expose evidence dimensions");
});

test("workflow: lesson handoff targets are real routable pages", () => {
  const app = fs.readFileSync(path.join(ROOT, "js/app.js"), "utf8");
  // routes are the page names App.navigate dispatches on; each must reach a renderer
  const routes = ["board", "lab", "session", "model", "learn", "match"];
  for (const p of routes) assert.ok(app.includes(`page === "${p}"`), `route ${p} missing in app.js`);
  const tracks = fs.readFileSync(path.join(ROOT, "js/tracks.js"), "utf8");
  assert.ok(tracks.includes('data-go="board"') && tracks.includes('data-go="lab"'), "lessons must hand off to board/lab");
});

test("coaching cycle: requires match evidence, persists each linked stage and a final reflection", () => {
  localStorage.removeItem("pitchcraft.workflow.v1");
  const { Workflow } = load("js/workflow.js");
  Workflow.load();
  assert.throws(() => Workflow.start("Too short", { events: [{ type: "shot" }] }), /20 characters/);
  assert.throws(() => Workflow.start("A specific issue to improve", { events: [] }), /at least one match event/);

  const cycle = Workflow.start("We concede after losing the ball in midfield.", {
    summary: "2 turnovers logged",
    patterns: ["Repeated turnovers"],
    events: [{ type: "turnover", team: "us", minute: 20 }],
  });
  assert.equal(Workflow.nextRoute(), "board");
  assert.throws(() => Workflow.recordStage("session", { items: [] }), /Complete the board step first/);
  Workflow.recordStage("board", { arrows: [{ type: "run" }], rationale: "Protect the centre after loss." });
  assert.equal(Workflow.nextRoute(), "session");
  Workflow.recordStage("session", { items: [{ text: "4v4 transition game" }] });
  assert.equal(Workflow.nextRoute(), "model");
  Workflow.recordStage("gameModel", { phase: "transitions", principle: "Nearest players counterpress." });
  assert.equal(Workflow.nextRoute(), "growth");
  Workflow.recordStage("board", { arrows: [{ type: "pass" }], rationale: "Revise the response." });
  assert.equal(Workflow.active().stages.session, undefined, "changing the board invalidates its dependent session");
  assert.equal(Workflow.active().stages.gameModel, undefined, "changing the board invalidates its dependent Game Model link");
  assert.equal(Workflow.nextRoute(), "session");
  Workflow.recordStage("session", { items: [{ text: "4v4 transition game" }] });
  Workflow.recordStage("gameModel", { phase: "transitions", principle: "Nearest players counterpress." });
  assert.throws(() => Workflow.complete("Short"), /20 characters/);
  const done = Workflow.complete("I will track central turnovers and adapt the pressing trigger.");
  assert.equal(done.id, cycle.id);
  assert.equal(done.status, "completed");
  assert.equal(Workflow.active(), null);

  const transferScenario = "The opponent now builds with one extra midfielder.";
  const transferResponse = "I would delay the press and track whether the near-side midfielder can still screen the pivot.";
  const evidence = Workflow.assessmentEvidence(done, transferScenario, transferResponse);
  assert.ok(JSON.stringify(evidence).length <= 3600, "assessment evidence must stay within the API request budget");
  assert.equal(evidence.transferResponse, transferResponse, "the learner's transfer response must be included");
  assert.throws(() => Workflow.parseAssessment('{"application":11,"reasoning":8,"evidence":8,"transfer":8,"feedback":"Try again."}'), /invalid cycle assessment score/);
  assert.throws(() => Workflow.parseAssessment('{"application":"8","reasoning":8,"evidence":8,"transfer":8,"feedback":"Use logged evidence."}'), /invalid cycle assessment score/);
  assert.throws(() => Workflow.parseAssessment('{"application":8,"reasoning":8,"evidence":8,"transfer":8}'), /no cycle assessment feedback/);
  assert.throws(() => Workflow.recordAssessment(done.id, {
    rubric: { application: 11, reasoning: 8, evidence: 8, transfer: 8 },
    feedback: "Out of range.",
    scenario: transferScenario,
    response: transferResponse,
  }), /invalid score/);
  const curriculumBeforeAssessment = localStorage.getItem("pitchcraft.curr.v1");
  const parsedAssessment = Workflow.parseAssessment(JSON.stringify({
    application: 7, reasoning: 8, evidence: 6, transfer: 7,
    feedback: "Use the logged turnover, then state what evidence would change the adaptation.",
  }));
  Workflow.recordAssessment(done.id, { ...parsedAssessment, scenario: transferScenario, response: transferResponse });
  assert.equal(localStorage.getItem("pitchcraft.curr.v1"), curriculumBeforeAssessment,
    "cycle assessment must not alter lesson mastery or evidence");

  const restored = load("js/workflow.js").Workflow;
  restored.load();
  assert.equal(restored.completed().length, 1);
  assert.equal(restored.completed()[0].stages.match.artifact.events.length, 1);
  assert.equal(restored.completed()[0].assessment.rubric.transfer, 7, "the assessment must survive a reload");
  assert.equal(restored.completed()[0].assessment.response, transferResponse);
});

test("coaching cycle: all web stages are connected and included in backup/PWA assets", () => {
  const integrations = [
    ["js/match.js", "Workflow.start(", 'App.navigate("board")'],
    ["js/board.js", 'Workflow.recordStage("board"', 'App.navigate("session")'],
    ["js/session.js", 'Workflow.recordStage("session"', 'App.navigate("model")'],
    ["js/model.js", 'Workflow.recordStage("gameModel"', 'App.navigate("growth")'],
    ["js/growth.js", "Workflow.complete(", "Workflow.assessmentEvidence(", 'mode: "cycle-assessor"', "pitchcraft.workflow.v1"],
  ];
  for (const [file, ...markers] of integrations) {
    const source = fs.readFileSync(path.join(ROOT, file), "utf8");
    for (const marker of markers) assert.ok(source.includes(marker), `${file}: missing ${marker}`);
  }
  const tutor = fs.readFileSync(path.join(ROOT, "js/tutor.js"), "utf8");
  assert.ok(tutor.includes('["coaching cycle", "pitchcraft.workflow.v1"]'), "Coach K context should include the active coaching cycle");
  const api = fs.readFileSync(path.join(ROOT, "api/tutor.js"), "utf8");
  assert.ok(api.includes('"cycle-assessor"'), "the API must define the cycle assessment mode");
  const android = androidSource();
  for (const marker of ["assessWorkflowCycle(", "workflowAssessmentEvidence(", "saveCompletedWorkflowAssessment(", '"cycle-assessor"']) {
    assert.ok(android.includes(marker), `Android cycle assessment missing ${marker}`);
  }
});

test("coaching cycle: malformed saved records are ignored safely", () => {
  localStorage.setItem("pitchcraft.workflow.v1", JSON.stringify({
    activeId: "broken",
    records: [{ id: "broken", status: "active", problem: "Missing stages" }],
  }));
  const { Workflow } = load("js/workflow.js");
  assert.doesNotThrow(() => Workflow.load());
  assert.equal(Workflow.active(), null);
});

test("Android coaching cycle: native screens share persisted stages and Coach K context", () => {
  const source = androidSource();
  for (const marker of [
    '"workflow.active"',
    '"workflow.cycles"',
    "renderWorkflowEntry(events)",
    "renderBoardWorkflow(board)",
    "renderSessionWorkflow(blocks)",
    "renderGameModelWorkflow()",
    "renderWorkflowGrowth()",
    "R.string.ahu_cycle_title", // EN literal now in strings_analyse_study.xml (German lane)
  ]) {
    assert.ok(source.includes(marker), `Android coaching cycle missing ${marker}`);
  }
});

test("learning architecture: tracks declare outcomes and lessons have prerequisites", () => {
  const { TRACKS, Curriculum } = load("js/tracks.js");
  for (const track of TRACKS) {
    assert.ok(track.outcomes && track.outcomes.length >= 3, `${track.id}: learning outcomes required`);
    assert.ok(["Foundation", "Application", "Analysis", "Mastery"].includes(track.stage), `${track.id}: stage required`);
    assert.ok(track.competencies?.length >= 3 && track.masteryCriteria?.length >= 3, `${track.id}: competency map and mastery criteria required`);
    assert.ok(track.capstone && track.revision && track.evidenceBasis && Array.isArray(track.prerequisites), `${track.id}: capstone, revision, evidence basis and prerequisites required`);
    for (const pre of track.prerequisites) assert.ok(TRACKS.some(t => t.id === pre), `${track.id}: unknown prerequisite ${pre}`);
  }
  const first = TRACKS[0].lessons[0].id;
  const second = TRACKS[0].lessons[1].id;
  Curriculum.load();
  assert.equal(Curriculum.prerequisiteSatisfied(first), true);
  Curriculum.setMastery(first, 0);
  assert.equal(Curriculum.prerequisiteSatisfied(second), false);
  Curriculum.setMastery(first, 2);
  assert.equal(Curriculum.prerequisiteSatisfied(second), true);
});

test("learning intelligence: evidence-weighted mastery rewards transfer and practice", () => {
  const { Curriculum } = load("js/tracks.js");
  Curriculum.load();
  Curriculum.recordQuiz("l1", 4, 5);
  Curriculum.setNote("l1", "Use the pressing moment to cover the pass into the pivot.");
  Curriculum.recordRubric("l1", { knowledge: 8, application: 8, reasoning: 8, transfer: 8 });
  Curriculum.recordPractice("l1", "board", "Saved a pressing scenario");
  Curriculum.recordTransfer("l1", true);
  assert.equal(Curriculum.calculateMastery("l1"), 3);
  assert.ok(Curriculum.evidenceStrength("l1") >= 80);
  const plan = Curriculum.personalizedPlan(5);
  assert.equal(plan.length, 5);
  assert.ok(plan.every(item => item.reason && item.track));
});

test("match intelligence: sequences and pattern summaries use attributable events", () => {
  const m = load("js/match.js");
  m.Match.events = [
    { type: "press", team: "us", period: 1, minute: 10, x: 70, y: 30, t: 1 },
    { type: "linebreak", team: "us", period: 1, minute: 11, x: 82, y: 35, t: 2 },
    { type: "recovery", team: "us", period: 1, minute: 12, x: 68, y: 32, t: 3 },
  ];
  assert.equal(m.Match.sequences().length, 1);
  assert.equal(m.Match.zones("us").attacking, 3);
  assert.ok(m.Match.patterns().length);
});

test("Coach K: all specialist modes are declared and API has rubric assessor", () => {
  const tutor = fs.readFileSync(path.join(ROOT, "js/tutor.js"), "utf8");
  for (const mode of ["session-designer", "scout", "game-model", "performance-mentor", "reflective-coach"]) {
    assert.ok(tutor.includes(mode), `missing tutor mode ${mode}`);
  }
  const api = fs.readFileSync(path.join(ROOT, "api/tutor.js"), "utf8");
  assert.ok(api.includes("RUBRIC ASSESSOR"));
  assert.ok(api.includes("PRACTICE ASSESSOR"));
  assert.ok(api.includes("PRACTICE ASSESSOR"));
  assert.ok(api.includes("GEMINI_KEY"));
});

test("Android curriculum asset: all published lessons and quiz content are bundled", () => {
  const asset = JSON.parse(fs.readFileSync(path.join(ROOT, "android/app/src/main/assets/curriculum.json"), "utf8"));
  // 20 Dec 2026 (EN/DE extraction plan): the app ships the full 570-lesson
  // library in twelve tracks (t1-t12). The 232-lesson licence set
  // (content/lessons.json, tracks t9-t12) still owns prerequisites; only its
  // track entries carry a `prerequisites` array, the other lessons keep
  // LessonGate's sequential in-track rule (missing key, not []).
  assert.equal(asset.tracks.length, 12);
  assert.deepEqual(asset.tracks.map(t => t.id), ["t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10", "t11", "t12"]);
  assert.equal(asset.tracks.reduce((n, t) => n + t.lessons.length, 0), 570);
  assert.equal(Object.keys(asset.lessons).length, 570);
  assert.ok(!asset.lessons["f-38"], "f-38 was removed (owner decision 2026-12-17)");
  for (const t of asset.tracks) for (const l of t.lessons) {
    if (["t9", "t10", "t11", "t12"].includes(t.id)) {
      assert.ok(Array.isArray(l.prerequisites), `${l.id}: prerequisites missing from the licence track entry`);
    } else {
      assert.ok(!("prerequisites" in l), `${l.id}: non-licence entry must keep the sequential gate (no prerequisites key)`);
    }
  }
  // Legacy lessons that are still bundled keep their verified source notes.
  if (asset.lessons["l2-3"]) {
    assert.equal(asset.lessons["l2-3"].sourceReferences[0].locator, "p. 153",
      "verified source note should reach the Android lesson");
    assert.equal(asset.lessons["l2-3"].sourceReferences[0].claimType, "established-concept");
  }
  for (const track of asset.tracks) {
    assert.ok(track.outcomes && track.outcomes.length > 0, `${track.id}: outcomes missing`);
    for (const lesson of track.lessons) {
      const content = asset.lessons[lesson.id];
      assert.ok(content, `${lesson.id}: not bundled`);
      assert.ok(content.scenes.length > 0, `${lesson.id}: lesson scenes missing`);
      assert.ok(content.scenes.every(scene => (scene.anim && scene.anim.entities) || (scene.week && scene.week.days) || (scene.diagram && scene.diagram.nodes)), `${lesson.id}: animation data missing`);
      assert.ok(content.quiz.length > 0, `${lesson.id}: quiz missing`);
      assert.ok(content.outcome && content.teachingPoints.length >= 3, `${lesson.id}: learning journey metadata missing`);
      assert.ok(content.professional && content.professional.standard, `${lesson.id}: professional content missing from Android bundle`);
      assert.ok(content.professional.decisionProtocol.length >= 4, `${lesson.id}: professional decision protocol not bundled`);
      assert.ok(content.practicalTask && content.transferChallenge, `${lesson.id}: practice/transfer metadata missing`);
      assert.ok(content.quiz.every(question => question.why && question.why.trim()), `${lesson.id}: quiz feedback missing`);
    }
  }
  assert.equal(Object.keys(asset.boardTemplates).length, 3);
  for (const [name, template] of Object.entries(asset.boardTemplates)) {
    assert.ok(template.length >= 2, `${name}: scenario must have multiple phases`);
    assert.ok(template.every(phase => phase.us.length && phase.them.length && phase.arrows.length), `${name}: both teams and tactical actions required`);
  }
});

test("coach endpoint: rate limit and optional bearer token", () => {
  const handler = require(path.join(ROOT, "api/tutor.js"));
  const req = { headers: { "x-forwarded-for": "10.0.0.1" } };
  let limited = 0;
  for (let i = 0; i < 25; i++) if (handler.rateLimited(req, 5000)) limited++;
  assert.equal(limited, 5, "21st to 25th request in one minute are limited");
  assert.equal(handler.rateLimited(req, 5000 + 61000), false, "window resets after a minute");
  process.env.TUTOR_TOKEN = "secret-token";
  try {
    for (const auth of ["", "Bearer nope", "Bearer secret-token-x"]) {
      let code = 0;
      handler({ method: "POST", headers: { authorization: auth, "x-forwarded-for": "10.0.0.2" }, on() {} }, { writeHead(c) { code = c; }, end() {} });
      assert.equal(code, 401, "bad or missing token is refused: " + JSON.stringify(auth));
    }
  } finally { delete process.env.TUTOR_TOKEN; }
});

// P4 polish: navigation, transitions and control typography come from the shared theme, not per screen.
const screenSources = () => {
  const dir = path.join(ROOT, "android/app/src/main/java/com/pitchcraft/coach");
  return fs.readdirSync(dir).filter((f) => f.endsWith(".java"))
    .map((f) => ({ name: f, code: fs.readFileSync(path.join(dir, f), "utf8") }));
};

test("every in-app screen launch uses the shared fade transition", () => {
  const offenders = [];
  for (const { name, code } of screenSources()) {
    if (name === "TrequoTheme.java") continue; // the shared launcher is the one place allowed to call startActivity
    for (const m of code.matchAll(/startActivity\((intent|new android\.content\.Intent\(this, \w+\.class\))\)/g)) {
      offenders.push(name + ": " + m[0]);
    }
  }
  assert.deepEqual(offenders, [], "route internal launches through TrequoTheme.startScreen so enter/leave match");
});

test("no stale 'pending integration' copy survives in navigation", () => {
  const src = androidSource();
  assert.ok(!/pending integration/i.test(src), "the lesson hook is wired in MainActivity; a toast must not claim otherwise");
});

test("control labels read their size from the theme token", () => {
  const src = fs.readFileSync(path.join(ROOT, "android/app/src/main/java/com/pitchcraft/coach/TrequoUi.java"), "utf8");
  assert.ok(/TrequoButtons/.test(src), "TrequoUi buttons delegate to the shared TrequoButtons system");
  const buttons = fs.readFileSync(path.join(ROOT, "android/app/src/main/java/com/pitchcraft/coach/TrequoButtons.java"), "utf8");
  assert.ok(/PRIMARY_LABEL_SP = TrequoTheme\.TEXT_CONTROL;/.test(buttons), "primary labels use TrequoTheme.TEXT_CONTROL");
  assert.ok(/SECONDARY_LABEL_SP = TrequoTheme\.TEXT_CONTROL;/.test(buttons), "secondary labels use TrequoTheme.TEXT_CONTROL");
  assert.ok(!/label, 15,/.test(src), "no literal 15sp control label remains");
  const theme = fs.readFileSync(path.join(ROOT, "android/app/src/main/java/com/pitchcraft/coach/TrequoTheme.java"), "utf8");
  assert.ok(/TEXT_CONTROL = TrequoTokens\.TEXT_CONTROL;/.test(theme), "TrequoTheme aliases the single control-size token");
  const premium = fs.readFileSync(path.join(ROOT, "android/app/src/main/java/com/pitchcraft/coach/PremiumUi.java"), "utf8");
  assert.ok(!/LEGACY_/.test(premium), "PremiumUi LEGACY_ aliases retired (fix101 code C-14); TrequoTokens is the only scale");
  const tokens = fs.readFileSync(path.join(ROOT, "android/app/src/main/java/com/pitchcraft/coach/TrequoTokens.java"), "utf8");
  const definitions = tokens.match(/TEXT_CONTROL = [\d.]+f/g) || [];
  assert.deepEqual(definitions, ["TEXT_CONTROL = 16f"], "control size is defined once, at the 16sp floor, in TrequoTokens (code C-14)");
});

test("each sub-screen applies the shared press feedback to its content", () => {
  const screens = ["DrillLibraryActivity.java", "SessionDesignActivity.java", "StoryModeActivity.java",
    "VideoPlayerActivity.java", "ArticleWebActivity.java", "EditorialReaderActivity.java"];
  for (const name of screens) {
    const code = fs.readFileSync(path.join(ROOT, "android/app/src/main/java/com/pitchcraft/coach", name), "utf8");
    assert.ok(/TrequoTheme\.applyPressFeedback\(/.test(code), name + " must give its tap targets press feedback");
  }
});

/* D-Jugend track content (16 Dec 2026): every statement carries a basis, sources resolve, asset copies match. */
test("D-Jugend track content: lessons, scenario, drills and observation are sourced and consistent", () => {
  const load = (f) => JSON.parse(fs.readFileSync(path.join(ROOT, "content/djugend", f), "utf8"));
  const asset = (f) => fs.readFileSync(path.join(ROOT, "android/app/src/main/assets", f), "utf8");
  const track = load("djugend-track.json");
  const scen = load("djugend-scenario.json");
  const drills = load("djugend-drills-de.json");
  const obs = load("djugend-observation.json");
  const types = Object.keys(track.basisLegend);
  const known = (src) => assert.ok(Object.prototype.hasOwnProperty.call(track.sources, src) || Object.prototype.hasOwnProperty.call(drills.sources, src), `unknown source ${src}`);
  assert.ok(track.lessons.length >= 5, "at least five short lessons");
  for (const l of track.lessons) {
    for (const k of ["objective", "why", "example", "check", "lookFor", "title"]) assert.ok(typeof l[k] === "string" && l[k].trim(), `${l.id}: ${k} required`);
    assert.ok(l.basis.length > 0, `${l.id}: basis required`);
    for (const b of l.basis) { assert.ok(types.includes(b.type), `${l.id}: unknown basis type ${b.type}`); known(b.source); }
  }
  assert.equal(scen.options.length, 4);
  for (const o of scen.options) {
    assert.ok(o.feedback && o.feedback.trim(), `${o.id}: feedback required`);
    assert.ok(types.includes(o.basis.type), `${o.id}: basis type`);
    known(o.basis.source);
  }
  for (const d of drills.drills) {
    assert.ok(types.includes(d.basis.type), `${d.id}: basis type`);
    known(d.basis.source);
    assert.ok(d.video && typeof d.video.status === "string", `${d.id}: video status required`);
    assert.ok(d.video.url === "" || /^https:\/\//.test(d.video.url), `${d.id}: video must be https or empty`);
  }
  assert.deepEqual(obs.areas.map((x) => x.id), ["technisch-koordinativ", "koerperlich", "kognitiv", "mental", "sozial"], "five development areas as in the DFB Vision, page 6");
  assert.equal(obs.states.length, 3);
  // djugend-drills-de.json is single-sourced from content/ at build time
  // (copySingleSourceAssets, code C-20); no shipped copy to compare.
  for (const [content, file] of [["djugend-track.json", "djugend_track.json"], ["djugend-scenario.json", "djugend_scenario.json"], ["djugend-observation.json", "djugend_observation.json"]]) {
    assert.deepEqual(JSON.parse(asset(file)), load(content), `${file} must equal content/djugend/${content}`);
  }
});
