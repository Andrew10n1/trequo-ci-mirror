'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const qa = require('../tools/translation-review-qa.js');

const repoRoot = path.join(__dirname, '..');

test('shipped translations asset passes the fake-side and status gate', () => {
  const root = JSON.parse(fs.readFileSync(
    path.join(repoRoot, 'android/app/src/main/assets/translations/djugend.json'), 'utf8'));
  const { counts, failures } = qa.auditShippedTranslations(root);
  assert.deepEqual(failures, []);
  assert.equal(counts.lessons, 588); // 560 + b-01..b-10 DE-source insert (train35, 2026-12-30)
  assert.equal(counts.enSourceDeCurated, 268); // 275 - 7 divergent lessons realigned en=curated (2026-12-30)
  assert.equal(counts.deSourceEnCurated, 313); // 309 + 4 safeguarding (train37) // 279 + 10 german b-01..b-10 (train35) // EN title+quiz burn-down (2026-12-30) // 226 + f-08,f-09,f-37,f-40,f-42,f-43 EN curated + f-45,f-46 insert (train 12, 2026-12-29)
  assert.equal(counts.enMissingDeSource, 0); // 4 - 4 safeguarding (train37) // 28 - 12 german-burndown2 - 10 content-deprimary2 (train34)
  assert.equal(counts.reviewed, 0);
  assert.equal(counts.drillsCuratedEn, 88); // checklist: 88 drills
  assert.equal(counts.guideCuratedEn, 84);
});

test('fake EN side and inverted source status fail the gate', () => {
  const root = {
    lessons: {
      'x-1': {
        primary: 'DE',
        de: { title: 'Der Trainer und die Mannschaft trainieren mit dem Ball auf dem Platz und die Spieler lernen die Aufgabe.' },
        en: { title: 'Der Trainer und die Mannschaft trainieren mit dem Ball auf dem Platz und die Spieler lernen die Aufgabe.' },
        translationStatus: { de: 'curated', en: 'source' },
      },
    },
    drills: { items: {} },
    guide: { items: {} },
  };
  const { failures } = qa.auditShippedTranslations(root);
  assert.ok(failures.some((f) => f.includes('fake-en')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('en=source but primary=DE')), failures.join('; '));
});

test('reviewed without a recorded reviewer fails; missing with text fails', () => {
  const root = {
    lessons: {
      'x-2': {
        primary: 'EN',
        en: { title: 'Pressing' },
        de: { title: 'Pressing' },
        translationStatus: { en: 'source', de: 'reviewed' },
      },
      'x-3': {
        primary: 'DE',
        de: { title: 'Aufbau' },
        en: { title: 'Build-up' },
        translationStatus: { de: 'source', en: 'missing' },
      },
    },
    drills: { items: {} },
    guide: { items: {} },
  };
  const { failures } = qa.auditShippedTranslations(root);
  assert.ok(failures.some((f) => f.includes('reviewed with no reviewer')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('en=missing but carries')), failures.join('; '));
});

test('string resources: placeholder parity holds, missing keys are counted', () => {
  const read = (rel) => qa.parseStringsXml(fs.readFileSync(path.join(repoRoot, rel), 'utf8'));
  const { counts, failures } = qa.auditStrings(
    read('android/app/src/main/res/values/strings.xml'),
    read('android/app/src/main/res/values-de/strings.xml'),
    read('android/app/src/main/res/values-en/strings.xml'),
  );
  assert.deepEqual(failures, []);
  assert.deepEqual(counts.deMissing, []);
  // fix101: values-en parity fill (+70) + coaching/uiux strings (+40).
  assert.equal(counts.enIdenticalToBase, 795); // 788 + 6 spread_* + 1 learn_plaque_cta EN labels (train29 german-spread, values-en parity)
  assert.equal(counts.enMissingGermanBase, 0);
});

test('placeholder mismatch is a gate failure', () => {
  const base = qa.parseStringsXml('<resources><string name="a">%1$s goals</string></resources>');
  const de = qa.parseStringsXml('<resources><string name="a">Tore</string></resources>');
  const en = qa.parseStringsXml('<resources><string name="a">%1$s goals</string></resources>');
  const { failures } = qa.auditStrings(base, de, en);
  assert.ok(failures.some((f) => f.includes('placeholder mismatch')), failures.join('; '));
});

function leaf(text, status, flags) {
  return { text, status, flags: flags || [] };
}

test('worksheet metrics recompute numbers, Sie and identical leaves', () => {
  const lesson = {
    id: 'l-test', track: 't4', direction: 'EN->DE', priority: 1,
    primary: 'en', target: 'de', status: 'CHECKED_PERSONAL_USE', reviewer: 'Muse check 2026-12-21 (not native review)',
    slots: {
      en: { a: leaf('Score in game 10, 1.5 xG', 'POPULATED'), b: leaf('Press now', 'POPULATED') },
      de: {
        a: leaf('Treffen Sie in Spiel 1,5 xG', 'DRAFT_NEEDS_NATIVE_REVIEW', "['NUMBERS_MISMATCH']"),
        b: leaf('Press now', 'DRAFT_NEEDS_NATIVE_REVIEW'),
      },
    },
    extendedSlots: { en: {}, de: {} },
  };
  const m = qa.lessonMetrics(lesson);
  assert.equal(m.leaves, 2);
  assert.equal(m.numbersMismatch, 1);
  assert.equal(m.sieLeaves, 1);
  assert.equal(m.identicalLeaves, 1);
  assert.equal(m.storedFlags.NUMBERS_MISMATCH, 1);
});

test('queue orders licence first, safety track next, and never invents a reviewer', () => {
  const mk = (id, track, priority) => ({
    id, track, priority, direction: 'DE->EN', primary: 'de', target: 'en',
    status: 'DRAFT_NEEDS_NATIVE_REVIEW', reviewer: '',
    slots: {
      de: { a: leaf('Der Aufbau beginnt', 'POPULATED') },
      en: { a: leaf('Build-up begins', 'DRAFT_NEEDS_NATIVE_REVIEW') },
    },
    extendedSlots: { de: {}, en: {} },
  });
  const { rows, totals, failures } = qa.auditWorksheets([
    { batch: 'b', lessons: [mk('l4-1', 't4', 300), mk('f-01', 't9', 200), mk('l3-1', 't3', 400)] },
  ]);
  assert.deepEqual(failures, []);
  assert.deepEqual(rows.map((r) => r.id), ['f-01', 'l3-1', 'l4-1']);
  assert.equal(rows[0].reviewTier, 'P0-licence');
  assert.equal(rows[0].reviewerNeeded, 'EN-native');
  assert.equal(totals.reviewerRecorded, 0);
  const csv = qa.queueCsv(rows);
  assert.match(csv, /review_order,review_tier,id/);
  assert.match(csv, /1,P0-licence,f-01,t9,DE->EN,EN-native/);
});

test('duplicate worksheet lessons and empty draft leaves fail', () => {
  const lesson = {
    id: 'dup', track: 't4', direction: 'EN->DE', priority: 1,
    primary: 'en', target: 'de', status: 'DRAFT_NEEDS_NATIVE_REVIEW', reviewer: '',
    slots: {
      en: { a: leaf('Press', 'POPULATED') },
      de: { a: leaf('', 'DRAFT_NEEDS_NATIVE_REVIEW') },
    },
    extendedSlots: { en: {}, de: {} },
  };
  const { failures } = qa.auditWorksheets([{ batch: 'b', lessons: [lesson, lesson] }]);
  assert.ok(failures.some((f) => f.includes('duplicate')), failures.join('; '));
  assert.ok(failures.some((f) => f.includes('empty draft')), failures.join('; '));
});
