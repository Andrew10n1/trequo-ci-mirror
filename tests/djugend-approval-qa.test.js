'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const qa = require('../tools/djugend-approval-qa.js');

const repoRoot = path.join(__dirname, '..');

test('shipped D-Jugend content passes the owner-approved gate', () => {
  const { counts, failures, warnings } = qa.auditDjugend(qa.loadRepo(repoRoot));
  assert.deepEqual(failures, []);
  assert.equal(counts.drills, 88);
  assert.equal(counts.plannable, 84);
  assert.equal(counts.blocked, 4);
  assert.equal(counts.guideItems, 84);
  assert.equal(counts.deItems, 36);
  assert.equal(counts.trackLessons, 18);
  assert.equal(counts.selectedLessons, 85);
  assert.equal(counts.enMissing, 0); // 4 - 4 safeguarding (train37) // 28 - 12 german-burndown2 - 10 content-deprimary2 (train34)
  assert.equal(counts.reviewed, 0);
  assert.equal(counts.videoUrls, 0);
  assert.ok(warnings.some((w) => w.includes('1 drills')), warnings.join('; '));
});

test('dropping owner approval status or reviewer record fails', () => {
  const data = qa.loadRepo(repoRoot);
  data.guide = { ...data.guide, status: 'entwurf' };
  data.track = { ...data.track, reviewer: 'ausstehend' };
  const { failures } = qa.auditDjugend(data);
  assert.ok(failures.some((f) => f.includes('guide: status is not owner-approved')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('track: reviewer approval record missing')), failures.join('; '));
});

test('unblocking a drill, linking a video or dropping safety text fails', () => {
  const data = qa.loadRepo(repoRoot);
  const library = JSON.parse(JSON.stringify(data.library));
  library.drills['umschalten-video'].sourceReleased = true;
  delete library.drills.overlap.safety;
  const drills = JSON.parse(JSON.stringify(data.drills));
  drills.drills[0].video = { status: 'linked', url: 'https://example.invalid/clip' };
  const { failures } = qa.auditDjugend({ ...data, library, drills });
  assert.ok(failures.some((f) => f.includes('blocked set drifted')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('overlap: safety/rest missing')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('linked videos')), failures.join('; '));
});

test('approval queue regenerates byte-for-byte with owner decision', () => {
  const queue = qa.buildApprovalQueue(qa.loadRepo(repoRoot));
  const shipped = fs.readFileSync(path.join(repoRoot, 'docs/djugend/approval-queue.csv'), 'utf8');
  assert.equal(queue, shipped);
  const lines = queue.trim().split('\n');
  assert.equal(lines.length, 233); // header + 232 decision units (Lane F + checklist +12 drills +6 lessons)
  const laneF = lines.slice(1).filter((l) => l.includes('laneF-2026-12-24-owner-sight-pending'));
  assert.equal(laneF.length, 18, 'Lane F units must not be pre-approved');
  assert.ok(laneF.every((l) => !l.includes(',approve,')), 'no pre-filled owner decision');
  const checklist = lines.slice(1).filter((l) => l.includes('checklist-2026-12-24-owner-sight-pending'));
  assert.equal(checklist.length, 18, 'checklist units must not be pre-approved');
  assert.ok(checklist.every((l) => !l.includes(',approve,')), 'no pre-filled owner decision');
  assert.ok(lines.slice(1).filter((l) => !laneF.includes(l) && !checklist.includes(l))
    .every((l) => l.includes(',freigegeben-personal-de,approve,owner-2026-12-21,')),
    'owner decision must stay recorded for pre-Lane-F units');
});

test('sign-off template carries no pre-filled decision', () => {
  const signoff = fs.readFileSync(path.join(repoRoot, 'docs/djugend/signoff-template.csv'), 'utf8');
  assert.equal(signoff.trim().split('\n').length, 9); // header + 8 scope rows
  assert.ok(!/,approve|,reject/.test(signoff));
});
