#!/usr/bin/env node
// Phase 4 quiz merge (lane D staging, 2026-12-20). Pure logic + CLI.
// Merges content/quiz-answer-keys.json into quiz-items by id WITHOUT putting
// rubric/modelAnswer into the authoring items file, and builds the app export
// artefact (assets/quiz_predict.json shape) where prompt and rubric are
// separate sections so the app can gate reveal behind a commit.
// Rules: ids must match 1:1 (no missing/extra/duplicate), lessonId must agree,
// modelAnswer must be non-empty, checkNeeded is preserved as OR(item,key) and
// never cleared, answerKeyStatus comes from the key. Deterministic output:
// input order preserved, fixed key order, 2-space JSON + trailing newline, so
// a second run over merged output is byte-identical (idempotent).
// Load-drop gate (2026-12-25): NOT-APPROVED / checkNeeded / blocker items stay
// in the authoring files as the pending owner-decision record, but are
// excluded from the shipped asset here instead of being dropped at app load
// (QuizPredictStore.blockedCount). Only CHECKED_PERSONAL_USE items export;
// unknown or disagreeing approvalStatus fails closed, never ships silently.
"use strict";
const fs = require("node:fs");
const crypto = require("node:crypto");

const BLOCKER = "authored-rubric-blocker-pending-owner-approval";
const KNOWN_STATUS = new Set(["authored-rubric-from-final-claim", BLOCKER]);

function indexById(items, label, errors) {
  const map = new Map();
  for (const it of items || []) {
    if (!it || !it.id) { errors.push(`${label}: entry without id`); continue; }
    if (map.has(it.id)) errors.push(`${label}: duplicate id ${it.id}`);
    map.set(it.id, it);
  }
  return map;
}

function mergeQuiz(itemsDoc, keysDoc) {
  const errors = [];
  const items = (itemsDoc && itemsDoc.items) || [];
  const keys = (keysDoc && keysDoc.items) || [];
  const itemById = indexById(items, "quiz-items", errors);
  const keyById = indexById(keys, "quiz-answer-keys", errors);
  for (const id of itemById.keys()) if (!keyById.has(id)) errors.push(`${id}: no answer key`);
  for (const id of keyById.keys()) if (!itemById.has(id)) errors.push(`${id}: answer key without item`);

  const mergedItems = [], exportItems = [], rubrics = {}, excludedIds = [];
  let checkNeeded = 0, blockers = 0;
  for (const q of items) {
    const k = keyById.get(q.id);
    if (!k) continue;
    if (k.lessonId !== q.lessonId) errors.push(`${q.id}: key lessonId ${k.lessonId} != ${q.lessonId}`);
    if (!KNOWN_STATUS.has(k.answerKeyStatus)) errors.push(`${q.id}: unknown answerKeyStatus ${k.answerKeyStatus}`);
    const rubric = k.rubric || {};
    if (!String(rubric.modelAnswer || "").trim()) errors.push(`${q.id}: empty modelAnswer`);
    const flag = Boolean(q.checkNeeded) || Boolean(k.checkNeeded); // OR: never clear
    const blocker = k.answerKeyStatus === BLOCKER;
    const approvals = [q.approvalStatus, k.approvalStatus, rubric.approvalStatus];
    if (approvals.some((a) => a !== approvals[0]))
      errors.push(`${q.id}: approvalStatus disagree item/key/rubric ${approvals.join("/")}`);
    const approval = approvals[0] || "";
    if (approval !== "CHECKED_PERSONAL_USE" && !approval.startsWith("NOT-APPROVED"))
      errors.push(`${q.id}: unknown approvalStatus ${approval || "(missing)"}`);
    // Authoring items: status+flag updated, NO rubric/modelAnswer embedded.
    // Excluded items remain here (pending owner decision), never exported.
    mergedItems.push({ ...q, answerKeyStatus: k.answerKeyStatus, checkNeeded: flag });
    if (flag || blocker || approval !== "CHECKED_PERSONAL_USE") {
      excludedIds.push(q.id);
      continue;
    }
    // Export prompt section: no reveal excerpt, no rubric — nothing to leak
    // into a pre-commit view hierarchy / accessibility tree.
    exportItems.push({
      id: q.id, lessonId: q.lessonId, stage: q.stage, licenceStage: q.licenceStage,
      order: q.order, mode: q.mode, format: q.format, prompt: q.prompt,
      commitField: q.commitField, answerKeyStatus: k.answerKeyStatus,
      // Load-drop gate: exported items are never checkNeeded/blocker, so
      // QuizPredictStore drops 0 at load. Fields kept for the Java reader.
      checkNeeded: false, accrualExcluded: false,
      promptKind: q.promptKind || "", promptSource: q.promptSource || "",
      approvalStatus: q.approvalStatus || k.approvalStatus || "",
    });
    rubrics[q.id] = {
      modelAnswer: rubric.modelAnswer || "", sourceUrl: rubric.sourceUrl || "",
      exactQuote: rubric.exactQuote || "", synthesisLabelled: Boolean(rubric.synthesisLabelled),
      phase4Status: rubric.phase4Status || "",
      phase4StatusBasis: rubric.phase4StatusBasis ||
        "historical Phase-4 proposal status (2026-12-16); superseded by approvalStatus 2026-12-22 — do not read as current approval",
      approvalStatus: rubric.approvalStatus || "",
      approvalBasis: rubric.approvalBasis || "",
      sourceLinks: (q.reveal && q.reveal.sourceLinks) || [],
    };
  }
  if (errors.length) { const e = new Error(errors.join("\n")); e.errors = errors; throw e; }
  const sha = (doc) => crypto.createHash("sha256").update(JSON.stringify(doc)).digest("hex");
  return {
    itemsDoc: { ...itemsDoc, count: mergedItems.length, items: mergedItems },
    exportDoc: {
      schemaVersion: 1, count: exportItems.length, checkNeeded, blockers,
      excludedNotApproved: excludedIds.length, excludedIds,
      generatedFrom: { quizItemsSha256: sha(itemsDoc), quizAnswerKeysSha256: sha(keysDoc) },
      items: exportItems, rubrics,
    },
    stats: { items: mergedItems.length, exported: exportItems.length,
      excludedNotApproved: excludedIds.length, checkNeeded, blockers },
  };
}

const stable = (doc) => JSON.stringify(doc, null, 2) + "\n";

function main(argv) {
  const args = {};
  for (let i = 0; i < argv.length; i++) if (argv[i].startsWith("--")) args[argv[i].slice(2)] = argv[++i];
  if (!args.items || !args.keys) {
    console.error("Usage: quiz-phase4-merge.js --items <quiz-items.json> --keys <quiz-answer-keys.json> [--out-items <f>] [--out-asset <f>]");
    return 2;
  }
  const itemsDoc = JSON.parse(fs.readFileSync(args.items, "utf8"));
  const keysDoc = JSON.parse(fs.readFileSync(args.keys, "utf8"));
  let r;
  try { r = mergeQuiz(itemsDoc, keysDoc); }
  catch (e) { console.error("FAIL\n" + e.message); return 1; }
  if (args["out-items"]) fs.writeFileSync(args["out-items"], stable(r.itemsDoc));
  if (args["out-asset"]) fs.writeFileSync(args["out-asset"], stable(r.exportDoc));
  console.log(`PASS items=${r.stats.items} exported=${r.stats.exported} excludedNotApproved=${r.stats.excludedNotApproved} checkNeeded=${r.stats.checkNeeded} blockers=${r.stats.blockers}` +
    (args["out-asset"] ? ` assetBytes=${Buffer.byteLength(stable(r.exportDoc))}` : ""));
  return 0;
}
if (require.main === module) process.exit(main(process.argv.slice(2)));
module.exports = { mergeQuiz, stable, BLOCKER };
