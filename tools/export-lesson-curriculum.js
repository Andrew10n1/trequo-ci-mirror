#!/usr/bin/env node
// Local equivalent of tools/export-curriculum.js for this lane.
// Reads content/lessons.json + content/quiz-items.json, writes a flat
// export (JSON + CSV) under content/export/. No verification changes.
const fs = require('fs');
const path = require('path');

const lane = path.join(__dirname, '..');
const lessons = JSON.parse(fs.readFileSync(path.join(lane, 'content/lessons.json'), 'utf8')).lessons;
const quiz = JSON.parse(fs.readFileSync(path.join(lane, 'content/quiz-items.json'), 'utf8')).items;
const outDir = path.join(lane, 'content/export');
fs.mkdirSync(outDir, { recursive: true });

const flat = lessons.map(l => ({
  id: l.id, stage: l.stage, licenceStage: l.licenceStage, order: l.order,
  title: l.title, prerequisites: l.prerequisites, links: l.links,
  parts: Object.keys(l.parts), inputStatus: l.claim.inputStatus,
  checkNeeded: l.claim.checkNeeded,
  quizItemIds: quiz.filter(q => q.lessonId === l.id).map(q => q.id),
}));
const byLicence = {};
for (const l of flat) byLicence[l.licenceStage] = (byLicence[l.licenceStage] || 0) + 1;

fs.writeFileSync(path.join(outDir, 'curriculum-export.json'), JSON.stringify({
  schemaVersion: 1, exportedFrom: ['content/lessons.json', 'content/quiz-items.json'],
  count: flat.length, byLicenceStage: byLicence,
  note: 'Draft scaffolds from staged input; input is not proof. No approved/verification changes.',
  lessons: flat,
}, null, 2) + '\n');

const esc = v => `"${String(v).replace(/"/g, '""')}"`;
const csv = [['id', 'stage', 'licence_stage', 'order', 'title', 'prerequisites', 'links', 'parts', 'input_status', 'check_needed'].join(',')]
  .concat(flat.map(l => [l.id, l.stage, l.licenceStage, l.order, esc(l.title),
    esc(l.prerequisites.join(';')), esc(l.links.join('; ')), esc(l.parts.join(';')),
    l.inputStatus, l.checkNeeded].join(',')));
fs.writeFileSync(path.join(outDir, 'curriculum-export.csv'), csv.join('\n') + '\n');
console.log(`exported lessons=${flat.length} byLicenceStage=${JSON.stringify(byLicence)} -> content/export/curriculum-export.{json,csv}`);
