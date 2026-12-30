#!/usr/bin/env node
// Phase 4 asset export (lane D landing, 2026-12-20). Regenerates the merged
// authoring items and the app asset from content/ sources. Never hand-edit
// either output; edit content/quiz-items.json / quiz-answer-keys.json and
// rerun:  node tools/export-quiz-predict.js   (npm run content:quiz-predict)
// Fail-closed: mergeQuiz throws on any id/status/modelAnswer mismatch and
// nothing is written. Outputs are LF (repo convention; CI preflight
// git diff --check rejects CRLF as trailing whitespace - fix162), so a
// rerun over unchanged inputs is byte-identical.
"use strict";
const fs = require("node:fs");
const path = require("node:path");
const { mergeQuiz, stable } = require("./quiz-phase4-merge.js");

const lane = path.join(__dirname, "..");
const itemsDoc = JSON.parse(fs.readFileSync(path.join(lane, "content/quiz-items.json"), "utf8"));
const keysDoc = JSON.parse(fs.readFileSync(path.join(lane, "content/quiz-answer-keys.json"), "utf8"));
// fix101 N-1: parts/feedback.checkNeeded must equal claim.checkNeeded,
// or the pre-fix 135 count can be reintroduced by a regeneration.
const lessonsDoc = JSON.parse(fs.readFileSync(path.join(lane, "content/lessons.json"), "utf8"));
const drift = lessonsDoc.lessons.filter((l) =>
  Boolean(l.parts && l.parts.feedback && l.parts.feedback.checkNeeded) !== Boolean(l.claim.checkNeeded));
if (drift.length) { console.error("FAIL checkNeeded drift in content/lessons.json: " +
  drift.map((l) => l.id).join(",")); process.exit(1); }
let r;
try { r = mergeQuiz(itemsDoc, keysDoc); }
catch (e) { console.error("FAIL\n" + e.message); process.exit(1); }
const assetPath = path.join(lane, "android/app/src/main/assets/quiz_predict.json");
fs.writeFileSync(path.join(lane, "content/quiz-items.json"), stable(r.itemsDoc), "utf8");
fs.writeFileSync(assetPath, stable(r.exportDoc), "utf8");
console.log(`PASS items=${r.stats.items} exported=${r.stats.exported} excludedNotApproved=${r.stats.excludedNotApproved} checkNeeded=${r.stats.checkNeeded} blockers=${r.stats.blockers} assetBytes=${fs.statSync(assetPath).size}`);
