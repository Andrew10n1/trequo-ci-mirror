#!/usr/bin/env node
// Validates: 232 unique lessons, prerequisites resolve, no prerequisite
// from a later track or later order, five parts present/non-empty,
// quiz items all mode=predict, claim registry complete.
// Wired into CI fast-gates 2026-12-24 (bugscan lane F-04/F-14): it was
// referenced only by docs and had rotted into a stale rule (below).
const fs = require('fs');
const path = require('path');

const lane = path.join(__dirname, '..');
const lessons = JSON.parse(fs.readFileSync(path.join(lane, 'content/lessons.json'), 'utf8')).lessons;
const quiz = JSON.parse(fs.readFileSync(path.join(lane, 'content/quiz-items.json'), 'utf8')).items;
const quizKeys = JSON.parse(fs.readFileSync(path.join(lane, 'content/quiz-answer-keys.json'), 'utf8')).items;
function csvRows(text) { // quote-aware: claim fields contain newlines/commas
  const rows = []; let row = [], field = '', quoted = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quoted) { if (c === '"' && text[i + 1] === '"') { field += '"'; i++; } else if (c === '"') quoted = false; else field += c; }
    else if (c === '"') quoted = true;
    else if (c === ',') { row.push(field); field = ''; }
    else if (c === '\n') { row.push(field); rows.push(row); row = []; field = ''; }
    else if (c !== '\r') field += c;
  }
  if (field || row.length) { row.push(field); rows.push(row); }
  return rows.filter(r => r.length > 1);
}
const registry = csvRows(fs.readFileSync(path.join(lane, 'content/claim-registry-phase4.csv'), 'utf8'));
const TRACK = { C: 0, B: 1, A: 2, Pro: 3 };
const PARTS = ['visual', 'guided', 'commit', 'feedback', 'transfer'];
const errors = [];

if (lessons.length !== 232) errors.push(`lesson count ${lessons.length} != 232`);
const byId = new Map();
for (const l of lessons) {
  if (byId.has(l.id)) errors.push(`duplicate id ${l.id}`);
  byId.set(l.id, l);
  for (const p of PARTS) {
    const part = l.parts && l.parts[p];
    if (!part || !Object.values(part).some(v => v && String(v).length > 0))
      errors.push(`${l.id}: part ${p} missing/empty`);
  }
  if (!Array.isArray(l.links) || l.links.length === 0) errors.push(`${l.id}: no links`);
  if (l.verification.verificationChangedInThisLane !== false)
    errors.push(`${l.id}: verification change flag not false`);
  const approval = l.verification.approved;
  if (!approval || approval.reviewer !== 'Andrew (owner)' || approval.decision !== 'approved'
      || !/^\d{4}-\d{2}-\d{2}$/.test(approval.reviewedAt || '') || !approval.scope || !approval.evidence)
    errors.push(`${l.id}: owner approval record missing or incomplete`);
  if (l.contentStatus !== 'owner-approved-personal-use')
    errors.push(`${l.id}: contentStatus ${l.contentStatus} != owner-approved-personal-use`);
}
let edges = 0;
for (const l of lessons) for (const pre of l.prerequisites) {
  edges++;
  const p = byId.get(pre);
  if (!p) { errors.push(`${l.id}: prerequisite ${pre} does not resolve`); continue; }
  if (TRACK[p.licenceStage] > TRACK[l.licenceStage])
    errors.push(`${l.id} (${l.licenceStage}): prerequisite ${pre} from later track ${p.licenceStage}`);
  if (p.order >= l.order) errors.push(`${l.id}: prerequisite ${pre} not earlier in order`);
}
if (quiz.length !== 231) errors.push(`quiz count ${quiz.length} != 231`); // f-31-predict-1 removed by owner 2026-12-24
for (const q of quiz) {
  if (q.mode !== 'predict') errors.push(`${q.id}: mode ${q.mode} != predict`);
  if (!byId.has(q.lessonId)) errors.push(`${q.id}: lessonId ${q.lessonId} does not resolve`);
}
if (quizKeys.length !== quiz.length) errors.push(`quiz answer keys ${quizKeys.length} != quiz items ${quiz.length}`);
const keyById = new Map(quizKeys.map(k => [k.id, k]));
for (const q of quiz) {
  const k = keyById.get(q.id);
  if (!k) { errors.push(`${q.id}: no quiz answer key`); continue; }
  if (k.lessonId !== q.lessonId) errors.push(`${q.id}: key lessonId ${k.lessonId} != ${q.lessonId}`);
  if (!k.answerKeyStatus || !k.rubric) errors.push(`${q.id}: key status/rubric missing`);
  // Phase 4 rules: rubric usable, status known, flags never diverge/clear.
  if (!k.rubric || !String(k.rubric.modelAnswer || '').trim())
    errors.push(`${q.id}: empty modelAnswer`);
  if (!['authored-rubric-from-final-claim',
        'authored-rubric-blocker-pending-owner-approval'].includes(k.answerKeyStatus))
    errors.push(`${q.id}: unknown answerKeyStatus ${k.answerKeyStatus}`);
  if (q.answerKeyStatus !== k.answerKeyStatus)
    errors.push(`${q.id}: item status ${q.answerKeyStatus} != key ${k.answerKeyStatus} (rerun merge)`);
  if (!q.checkNeeded && k.checkNeeded)
    errors.push(`${q.id}: checkNeeded cleared vs key`);
}
const keyIds = new Set(quizKeys.map(k => k.id));
if (keyIds.size !== quizKeys.length) errors.push('duplicate quiz answer key ids');
const registryRows = registry.length - 1;
if (registryRows !== 232) errors.push(`registry rows ${registryRows} != 232`);
const qIdx = registry[0].indexOf('quote_found_in_retrieved_text');
for (const r of registry.slice(1))
  if (r[qIdx] !== 'yes') errors.push(`registry ${r[0]}: quote not found`);
// Lane F-14: the old rule demanded every lesson still be checkNeeded
// (232 == registry rows). checkNeeded is cleared as claims are checked
// (7 remained 2026-12-24), so equality was a stale validator, not a
// content regression. The live invariant: remaining checkNeeded lessons
// are a subset of the registry, i.e. never more than registry rows, and
// the registry itself stays complete (232 rows, quotes found, above).
const changed = lessons.filter(l => l.claim.checkNeeded).length;
if (changed > registryRows) errors.push(`checkNeeded lessons ${changed} > registry rows ${registryRows}`);

if (errors.length) { console.error('FAIL\n' + errors.join('\n')); process.exit(1); }
console.log(`PASS lessons=${lessons.length} prerequisiteEdges=${edges} partsPerLesson=5 quizPredict=${quiz.length} quizKeys=${quizKeys.length} registryRows=${registryRows} checkNeeded=${changed}`);
