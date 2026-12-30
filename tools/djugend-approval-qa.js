#!/usr/bin/env node
'use strict';
/**
 * Deterministic D-Jugend (U12/U13) approval QA gate and queue builder.
 *
 * Scope, deliberately narrow: this tool counts, pairs and flags. It never
 * edits content. Owner approved D-Jugend for personal DE use on
 * 21 Dec 2026 (see docs/djugend/APPROVAL-PREP.md); EN stays curated,
 * not native-reviewed, and the 4 blocked drills stay blocked.
 *
 * Gate failures (exit 1):
 *  - any D-Jugend status/reviewer that drops the recorded owner approval,
 *  - count or id-parity drift (88 drills / 84 plannable / 4 blocked,
 *    84 guide items, 36 de items, 18 track lessons, 85 selected lessons,
 *    588 translation lessons split 0 EN-missing / 313 / 268),
 *  - a drill without an authored players.max (sole exception: the blocked
 *    umschalten-video, whose setup is not written out — never guessed),
 *  - a drill without safety/rest text, safety text without the 350 g ball,
 *    a heading drill, or a linked drill video,
 *  - missing safeguarding / concussion / heading-cap / GK-8-seconds text,
 *  - a basis label whose type is unknown or whose source key is undefined,
 *  - content/ vs Android-asset byte drift, or an approval queue that does
 *    not regenerate byte-for-byte, or a pre-filled sign-off decision.
 * Judgement items (22 drills without stated player numbers, 16 guide items
 * labelled U10/U11, DE-only drill metadata, estimated minutes) are warnings
 * for the owner, because fixing them needs a decision, not a script.
 *
 * Usage: node tools/djugend-approval-qa.js [--queue-out <csv>] [--json]
 */
const fs = require('node:fs');
const path = require('node:path');

const APPROVED = 'freigegeben — Eigentümer-Freigabe 21.12.2026 für persönliche DE-Nutzung; nicht veröffentlicht';
const BLOCKED = ['umschalten-video', 'wein-2v2-four-goals', 'ycc-counter-cones', 'ycc-ten-pass'];
// Lane F (24 Dec 2026) Trequo-authored units: usable for personal DE use,
// but NOT covered by the owner's 21 Dec approval and not yet seen by the
// owner. The queue must say so instead of pre-approving them.
const LANE_F_UNITS = new Set([
  'verteidigen-seitlich-stellen', 'verteidigen-rueckwaerts-sichern',
  'spielaufbau-drei-gegen-eins-hinten', 'spielaufbau-aussenbahn-frei',
  'passen-wandpass-dreieck', 'passen-blick-ueber-schulter',
  'drehung-offene-annahme', 'schuss-platziert-ecken',
  'abschluss-querpass-zweiter-pfosten', 'umschalten-fuenf-sekunden-ziel',
  'torwart-position-winkel', 'spielform-vier-gegen-vier-breite',
  'dj-7', 'dj-8', 'dj-9', 'dj-10', 'dj-11', 'dj-12',
]);
const CHECKLIST_UNITS = new Set([
  'spielaufbau-dritter-mann-aussen',
  'spielaufbau-rueckpass-neu-oeffnen',
  'drehung-schulterblick-zwei-wege',
  'schuss-erste-beruehrung-aus-richtung',
  'dribbling-tempo-wechsel-zonen',
  'annahme-offene-huefte-weiterleiten',
  'verteidigen-rueckwaerts-tempo-nehmen',
  'mental-reset-nach-fehler',
  'mental-ziel-vor-der-einheit',
  'koordination-rhythmus-mit-ball',
  'abschluss-nach-rueckpass-kante',
  'umschalten-ballverlust-zwei-wege',
  'dj-13',
  'dj-14',
  'dj-15',
  'dj-16',
  'dj-17',
  'dj-18',
]);
const BASIS_TYPES = new Set(['quelle', 'übertragung', 'praxis', 'zahl']);
const CONTENT_FILES = [
  'djugend-de.json', 'djugend-drill-library.json', 'djugend-drills-de.json',
  'djugend-guide.json', 'djugend-lessons.json', 'djugend-observation.json',
  'djugend-scenario.json', 'djugend-track.json',
];
const ASSET_FOR = {
  'djugend-de.json': 'djugend_de.json',
  'djugend-drill-library.json': 'djugend_drill_library.json',
  'djugend-drills-de.json': 'djugend_drills_de.json',
  'djugend-guide.json': 'djugend_guide.json',
  'djugend-lessons.json': 'djugend_lessons.json',
  'djugend-observation.json': 'djugend_observation.json',
  'djugend-scenario.json': 'djugend_scenario.json',
  'djugend-track.json': 'djugend_track.json',
};

function basisList(basis) {
  if (!basis) return [];
  return Array.isArray(basis) ? basis : [basis];
}

function checkBasis(failures, where, basis, sources) {
  for (const b of basisList(basis)) {
    if (!b || !BASIS_TYPES.has(b.type)) {
      failures.push(`${where}: unknown basis type ${b && b.type}`);
      continue;
    }
    if (b.type !== 'praxis' && (!b.source || !b.ref)) {
      failures.push(`${where}: basis ${b.type} without source/ref`);
    }
    if (b.source && sources && !(b.source in sources)) {
      failures.push(`${where}: basis source "${b.source}" not defined in sources`);
    }
  }
}

function includesAll(failures, where, text, needles) {
  for (const n of needles) {
    if (!String(text || '').includes(n)) failures.push(`${where}: missing required text "${n}"`);
  }
}

/** Audit parsed D-Jugend data. Pure: no file access, no mutation. */
function auditDjugend(data) {
  const failures = [];
  const warnings = [];
  const counts = {};
  const { de, library, drills, guide, lessons, observation, scenario, track, translations } = data;

  for (const [name, doc] of Object.entries(
    { de, library, drills, guide, observation, scenario, track })) {
    if (doc.status !== APPROVED) {
      failures.push(`${name}: status is not owner-approved ("${doc.status}"); ` +
        'owner approval 21.12.2026 personal DE must stay recorded');
    }
  }
  if (!String(translations.status || '').startsWith('freigegeben') ||
      !String(translations.status).includes('geprüft für persönliche Nutzung')) {
    failures.push(`translations: status is not owner-approved ("${translations.status}")`);
  }
  for (const [name, doc] of Object.entries({ de, track })) {
    if (!String(doc.reviewer || '').includes('Eigentümer (Freigabe 21.12.2026')) {
      failures.push(`${name}: reviewer approval record missing ("${doc.reviewer}") `);
    }
  }

  const drillIds = drills.drills.map((d) => d.id);
  const libraryIds = Object.keys(library.drills);
  counts.drills = drillIds.length;
  counts.libraryDrills = libraryIds.length;
  if (counts.drills !== 88 || counts.libraryDrills !== 88) {
    failures.push(`drills: expected 88/88, got ${counts.drills}/${counts.libraryDrills}`);
  }
  if (new Set(drillIds).size !== drillIds.length) failures.push('drills: duplicate ids');
  for (const id of drillIds) {
    if (!(id in library.drills)) failures.push(`drills: ${id} has no library metadata`);
  }
  const blocked = libraryIds.filter((id) => library.drills[id].sourceReleased === false).sort();
  counts.plannable = libraryIds.filter((id) => library.drills[id].sourceReleased === true).length;
  counts.blocked = blocked.length;
  if (JSON.stringify(blocked) !== JSON.stringify(BLOCKED)) {
    failures.push(`drills: blocked set drifted: ${blocked.join(', ')}`);
  }
  if (counts.plannable !== 84) failures.push(`drills: expected 84 plannable, got ${counts.plannable}`);

  counts.playersKnown = 0;
  counts.videoUrls = 0;
  for (const drill of drills.drills) {
    const meta = library.drills[drill.id] || {};
    checkBasis(failures, `drill ${drill.id}`, drill.basis, drills.sources);
    if (!meta.safety || !meta.rest) failures.push(`drill ${drill.id}: safety/rest missing`);
    if (meta.safety && !meta.safety.includes('350')) {
      failures.push(`drill ${drill.id}: safety text without 350 g ball spec`);
    }
    if (meta.rest && !/Pause|Erholung|Wechsel/.test(meta.rest)) {
      failures.push(`drill ${drill.id}: rest text without a pause/recovery/rotation`);
    }
    if (/kopfball|heading/i.test(`${drill.nameDe} ${meta.category || ''}`)) {
      failures.push(`drill ${drill.id}: heading drill must not ship without a dose-cap review`);
    }
    if (drill.video && drill.video.url) counts.videoUrls++;
    if (meta.players && meta.players.min != null) counts.playersKnown++;
    if (drill.id !== 'umschalten-video' &&
        !(meta.players && Number.isInteger(meta.players.max) && meta.players.max > 0 &&
          meta.players.maxBasis)) {
      failures.push(`drill ${drill.id}: authored players.max/maxBasis missing`);
    }
    if (meta.players && meta.players.max != null && meta.players.ideal != null &&
        meta.players.max < meta.players.ideal) {
      failures.push(`drill ${drill.id}: players.max below ideal`);
    }
  }
  if (counts.videoUrls !== 0) {
    failures.push(`drills: ${counts.videoUrls} linked videos; unreviewed external video must stay unlinked`);
  }
  counts.playersUnknown = counts.drills - counts.playersKnown;
  if (counts.playersUnknown > 0) {
    warnings.push(`${counts.playersUnknown} drills state no player numbers (null, not guessed)`);
  }
  includesAll(failures, 'drill ball spec', drills.ball, ['350 g', '290 g']);
  includesAll(failures, 'library ball spec', library.ball, ['350 g', '290 g']);

  const guideItems = Object.entries(guide.sections)
    .flatMap(([section, items]) => items.map((item) => ({ section, ...item })));
  counts.guideItems = guideItems.length;
  if (counts.guideItems !== 84) failures.push(`guide: expected 84 items, got ${counts.guideItems}`);
  if (new Set(guideItems.map((i) => i.id)).size !== guideItems.length) {
    failures.push('guide: duplicate item ids');
  }
  for (const item of guideItems) checkBasis(failures, `guide ${item.id}`, item.basis, guide.sources);
  counts.guideYoungerAge = guideItems.filter((i) => /^U 1[01]/.test(i.age || '')).length;
  if (counts.guideYoungerAge > 0) {
    warnings.push(`${counts.guideYoungerAge} guide items are labelled U10/U11 inside the U12/U13 guide`);
  }
  const guideById = Object.fromEntries(guideItems.map((i) => [i.id, i]));
  includesAll(failures, 'guide m-kinderschutz', guideById['m-kinderschutz']?.text,
    ['Landesverbands', 'Polizei', 'vertraulich', 'nicht allein klären']);
  includesAll(failures, 'guide p-kinderschutz', guideById['p-kinderschutz']?.text,
    ['Schwindel', 'Kopfschmerzen', 'sit them out', 'sofort vom Spiel/Training herausnehmen',
     'keine Rückkehr am selben Tag', 'ärztlicher Freigabe']);
  includesAll(failures, 'guide tr-nacken-rumpf', guideById['tr-nacken-rumpf']?.text,
    ['2–3 Übungen', 'unter 5 Minuten', 'Ab U12']);
  includesAll(failures, 'guide t-9-feld', guideById['t-9-feld']?.text,
    ['Sonderspielrunden ab 01.07.2026', '6 × 2 m', 'nur für diese Sonderspielrunden',
     'bis zu 9 gegen 9', '2 × 30 Minuten', 'Tore bis 5 × 2 m']);
  includesAll(failures, 'guide e-u12-kopfball fa-stricter', guideById['e-u12-kopfball']?.text,
    ['strenger als die UEFA-Angabe von 9–12 Kopfbällen pro Woche']);
  for (const id of ['laufweg-hinter-abwehr', 'doppelpass-und-abschluss',
                    'zwei-ballkontakte-abschluss', 'gegenpressen-drei-gegen-drei',
                    'schuss-nach-pass-im-lauf']) {
    includesAll(failures, `drill ${id} safety`, library.drills[id]?.safety,
      ['nicht auf Kopfhöhe des Torhüters']);
  }
  includesAll(failures, 'drill torwart-wurf-und-abstoss safety',
    library.drills['torwart-wurf-und-abstoss']?.safety,
    ['bevorzugt kurz', 'Kopfballduelle', 'U12/U13']);
  includesAll(failures, 'guide e-u12-kopfball', guideById['e-u12-kopfball']?.text,
    ['290 g', '350 g', 'ohne Gegnerdruck', 'fünf Kopfbälle']);

  const deItems = de.sections.flatMap((s) => s.items.map((item, i) => ({ section: s.id, index: i, ...item })));
  counts.deItems = deItems.length;
  if (counts.deItems !== 36) failures.push(`de: expected 36 items, got ${counts.deItems}`);
  for (const item of deItems) {
    checkBasis(failures, `de ${item.section}[${item.index}]`,
      { type: item.type, source: item.source, ref: item.ref || item.source }, de.sources);
  }
  const deText = deItems.map((i) => i.text).join('\n');
  includesAll(failures, 'de safeguarding', deText, ['Kinderschutz', 'Polizei', 'Landesverband', 'vertraulich']);
  includesAll(failures, 'de concussion stop', deText, ['Schwindel', 'Kopfschmerzen', 'aussetzen']);

  counts.trackLessons = track.lessons.length;
  if (counts.trackLessons !== 18) failures.push(`track: expected 18 lessons, got ${counts.trackLessons}`);
  for (const lesson of track.lessons) checkBasis(failures, `track ${lesson.id}`, lesson.basis, track.sources);

  counts.observationAreas = observation.areas.length;
  counts.observationItems = observation.areas.reduce((n, a) => n + a.items.length, 0);
  if (counts.observationAreas !== 5 || counts.observationItems !== 15) {
    failures.push(`observation: expected 5 areas/15 items, got ${counts.observationAreas}/${counts.observationItems}`);
  }
  counts.scenarioOptions = scenario.options.length;
  if (counts.scenarioOptions !== 4) failures.push(`scenario: expected 4 options, got ${counts.scenarioOptions}`);

  counts.selectedLessons = lessons.lessonIds.length;
  if (counts.selectedLessons !== 85 || new Set(lessons.lessonIds).size !== 85) {
    failures.push(`lessons: expected 85 unique selected lessons, got ${counts.selectedLessons}`);
  }

  const lessonEntries = Object.values(translations.lessons || {});
  counts.translationLessons = lessonEntries.length;
  counts.enMissing = lessonEntries.filter((l) => l.translationStatus?.en === 'missing').length;
  counts.deSourceEnCurated = lessonEntries.filter(
    (l) => l.translationStatus?.de === 'source' && l.translationStatus?.en === 'curated').length;
  counts.enSourceDeCurated = lessonEntries.filter(
    (l) => l.translationStatus?.en === 'source' && l.translationStatus?.de === 'curated').length;
  counts.reviewed = lessonEntries.filter(
    (l) => l.translationStatus?.en === 'reviewed' || l.translationStatus?.de === 'reviewed').length;
  if (counts.translationLessons !== 588 || counts.enMissing !== 0 ||
      counts.deSourceEnCurated !== 313 || counts.enSourceDeCurated !== 268) {
    failures.push('translations: expected 588 lessons split 0 EN-missing / 313 DE-source / 268 EN-source, got ' +
      `${counts.translationLessons}/${counts.enMissing}/${counts.deSourceEnCurated}/${counts.enSourceDeCurated}`);
  }
  if (counts.reviewed !== 0) {
    failures.push(`translations: ${counts.reviewed} reviewed lessons before a native-review sign-off`);
  }
  counts.enDrillsCurated = Object.values(translations.drills?.items || {})
    .filter((i) => i.translationStatus === 'curated').length;
  counts.enGuideCurated = Object.values(translations.guide?.items || {})
    .filter((i) => i.translationStatus === 'curated').length;
  if (counts.enDrillsCurated !== 88 || counts.enGuideCurated !== 84) {
    failures.push(`translations: expected EN curated drills/guide 88/84, got ${counts.enDrillsCurated}/${counts.enGuideCurated}`);
  }

  const allText = JSON.stringify({ de, library, drills, guide, track });
  if (!allText.includes('8 Sekunden')) failures.push('gk rule: 8 Sekunden text missing');
  for (const m of allText.matchAll(/4 Sekunden/g)) {
    const before = allText.slice(Math.max(0, m.index - 40), m.index);
    if (!/nicht\s*$/.test(before)) failures.push('gk rule: a bare "4 Sekunden" claim remains');
  }
  warnings.push('drill-library metadata (aim/category/safety/rest/progressions) is DE-only in the EN UI');
  warnings.push('estMinutes values are Trequo planning estimates, not sourced load prescriptions');
  return { counts, failures, warnings };
}

function csvCell(value) {
  const s = String(value == null ? '' : value);
  return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
}

/** One row per owner-decision unit; owner decision recorded 21 Dec 2026. */
function buildApprovalQueue(data) {
  const rows = [['unit_id', 'kind', 'title', 'basis_type', 'basis_source', 'source_released',
    'safety_present', 'players_known', 'en_status', 'status', 'owner_decision', 'reviewer', 'notes']];
  const basisOf = (basis) => {
    const list = basisList(basis);
    return [list.map((b) => b.type).join('+'), list.map((b) => b.source || '').join('+')];
  };
  for (const drill of data.drills.drills) {
    const meta = data.library.drills[drill.id] || {};
    const [type, source] = basisOf(drill.basis);
    rows.push([drill.id, 'drill', drill.nameDe, type, source,
      meta.sourceReleased === true ? 'yes' : 'no-blocked',
      meta.safety && meta.rest ? 'yes' : 'no',
      meta.players && meta.players.min != null ? 'yes' : 'no',
      data.translations.drills?.items?.[drill.id]?.translationStatus || '',
      ...(CHECKLIST_UNITS.has(drill.id)
        ? ['checklist-2026-12-24-owner-sight-pending', '', '']
        : LANE_F_UNITS.has(drill.id)
        ? ['laneF-2026-12-24-owner-sight-pending', '', '']
        : ['freigegeben-personal-de', 'approve', 'owner-2026-12-21']),
      meta.category || '']);
  }
  for (const [section, items] of Object.entries(data.guide.sections)) {
    for (const item of items) {
      const [type, source] = basisOf(item.basis);
      rows.push([item.id, `guide:${section}`, item.title, type, source, '', '', '',
        data.translations.guide?.items?.[item.id]?.translationStatus || '',
        'freigegeben-personal-de', 'approve', 'owner-2026-12-21', item.age || '']);
    }
  }
  for (const section of data.de.sections) {
    section.items.forEach((item, i) => {
      rows.push([`${section.id}-${i + 1}`, 'de-item', section.title, item.type, item.source || '',
        '', '', '', '', 'freigegeben-personal-de', 'approve', 'owner-2026-12-21', item.ref || '']);
    });
  }
  for (const lesson of data.track.lessons) {
    const [type, source] = basisOf(lesson.basis);
    rows.push([lesson.id, 'track-lesson', lesson.title, type, source, '', '', '',
      data.translations.lessons?.[lesson.id]?.translationStatus?.en || '',
      ...(CHECKLIST_UNITS.has(lesson.id)
        ? ['checklist-2026-12-24-owner-sight-pending', '', '']
        : LANE_F_UNITS.has(lesson.id)
        ? ['laneF-2026-12-24-owner-sight-pending', '', '']
        : ['freigegeben-personal-de', 'approve', 'owner-2026-12-21']), '']);
  }
  for (const area of data.observation.areas) {
    rows.push([area.id, 'observation-area', area.label, 'praxis', 'trequo', '', '', '',
      data.translations.observation?.translationStatus?.en || '', 'freigegeben-personal-de', 'approve', 'owner-2026-12-21',
      `${area.items.length} items, not a rating or norm`]);
  }
  rows.push([data.scenario.id, 'scenario', data.scenario.title, '', '', '', '', '',
    data.translations.scenarios?.[data.scenario.id]?.translationStatus?.en || '',
    'freigegeben-personal-de', 'approve', 'owner-2026-12-21', '']);
  return rows.map((r) => r.map(csvCell).join(',')).join('\n') + '\n';
}

function loadRepo(root) {
  const read = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));
  return {
    de: read('content/djugend/djugend-de.json'),
    library: read('content/djugend/djugend-drill-library.json'),
    drills: read('content/djugend/djugend-drills-de.json'),
    guide: read('content/djugend/djugend-guide.json'),
    lessons: read('content/djugend/djugend-lessons.json'),
    observation: read('content/djugend/djugend-observation.json'),
    scenario: read('content/djugend/djugend-scenario.json'),
    track: read('content/djugend/djugend-track.json'),
    translations: read('android/app/src/main/assets/translations/djugend.json'),
  };
}

function main(argv) {
  const root = path.join(__dirname, '..');
  const data = loadRepo(root);
  const { counts, failures, warnings } = auditDjugend(data);

  for (const file of CONTENT_FILES) {
    const a = fs.readFileSync(path.join(root, 'content/djugend', file));
    // C-20: guide/drills/library are single-sourced from content/djugend
    // and copied into the APK at build time; no shipped copy to compare.
    if (['djugend-guide.json', 'djugend-drills-de.json', 'djugend-drill-library.json'].includes(file)) continue;
    const b = fs.readFileSync(path.join(root, 'android/app/src/main/assets', ASSET_FOR[file]));
    if (!a.equals(b)) failures.push(`parity: content/djugend/${file} != asset ${ASSET_FOR[file]}`);
  }

  const queue = buildApprovalQueue(data);
  const queueOutIdx = argv.indexOf('--queue-out');
  if (queueOutIdx >= 0) fs.writeFileSync(argv[queueOutIdx + 1], queue);
  const queuePath = path.join(root, 'docs/djugend/approval-queue.csv');
  if (fs.existsSync(queuePath) && fs.readFileSync(queuePath, 'utf8') !== queue) {
    failures.push('queue: docs/djugend/approval-queue.csv does not regenerate byte-for-byte');
  }
  const signoffPath = path.join(root, 'docs/djugend/signoff-template.csv');
  if (fs.existsSync(signoffPath)) {
    const lines = fs.readFileSync(signoffPath, 'utf8').trim().split('\n').slice(1);
    for (const line of lines) {
      if (/,approve|,reject/.test(line)) failures.push('signoff: template carries a pre-filled decision');
    }
  }

  if (argv.includes('--json')) {
    console.log(JSON.stringify({ counts, failures, warnings }, null, 2));
  } else {
    console.log(`djugend approval QA: ${counts.drills} drills (${counts.plannable} plannable, ` +
      `${counts.blocked} blocked), ${counts.guideItems} guide, ${counts.deItems} de, ` +
      `${counts.trackLessons} track, EN missing ${counts.enMissing}/588, status freigegeben-personal-de`);
    for (const w of warnings) console.log(`warning: ${w}`);
    for (const f of failures) console.error(`FAIL: ${f}`);
    console.log(failures.length ? `djugend approval QA: ${failures.length} failure(s)` : 'djugend approval QA: pass');
  }
  process.exitCode = failures.length ? 1 : 0;
}

if (require.main === module) main(process.argv.slice(2));
module.exports = { auditDjugend, buildApprovalQueue, loadRepo, APPROVED, BLOCKED, LANE_F_UNITS };
