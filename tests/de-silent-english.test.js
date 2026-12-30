'use strict';
// DE silent-English guard (2026-12-29): every values-de/values-en
// file pair (not just strings.xml) plus catalogue *De fields.
// Clean tree measured on main 62cd28a2: 39/39 pairs, 3909/3909
// entries, 1156/1156 catalogue *De fields, 0 violations. Floors
// below are anti-vacuity only; parity + sentence rules are the gate.
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const qa = require('../tools/de-silent-english.js');

const repoRoot = path.join(__dirname, '..');

test('shipped DE resources carry no silent English', () => {
  const { counts, failures } = qa.auditRepo(repoRoot);
  assert.deepEqual(failures, []);
  assert.ok(counts.files >= 39, `file pairs ${counts.files}`);
  assert.ok(counts.entries >= 3800, `entries ${counts.entries}`);
  assert.ok(counts.catalogueDeFields >= 1100,
    `catalogue *De fields ${counts.catalogueDeFields}`);
});

test('seeded missing DE key fails (silent English fallback)', () => {
  const de = qa.parseStringsXml(
    '<resources><string name="a">Aufbau</string></resources>');
  const en = qa.parseStringsXml(
    '<resources><string name="a">Build-up</string>' +
    '<string name="b">Press the ball carrier now</string></resources>');
  const failures = qa.auditStringPair('seed.xml', de, en);
  assert.ok(failures.some((f) => f.includes('seed.xml:b missing in values-de')),
    failures.join('; '));
});

test('seeded identical DE==EN sentence fails, short labels pass', () => {
  const xml = (v) => `<resources><string name="a">${v}</string></resources>`;
  const sentence = 'Press the ball carrier with your team';
  assert.ok(qa.auditStringPair('seed.xml',
    qa.parseStringsXml(xml(sentence)),
    qa.parseStringsXml(xml(sentence))).length >= 1);
  // Proper names, loanwords and format-only strings are legal DE.
  for (const ok of ['Pressing', 'Coach K', 'In Trequo: %1$s',
    'BRIER %1$s vs %2$s', '%1$s · %2$s: %3$s']) {
    assert.deepEqual(qa.auditStringPair('seed.xml',
      qa.parseStringsXml(xml(ok)), qa.parseStringsXml(xml(ok))), [], ok);
  }
});

test('seeded English sentence in DE fails even when EN differs', () => {
  const de = qa.parseStringsXml('<resources><string name="a">' +
    'The players should move between the lines</string></resources>');
  const en = qa.parseStringsXml('<resources><string name="a">' +
    'Players move between lines</string></resources>');
  const failures = qa.auditStringPair('seed.xml', de, en);
  assert.ok(failures.some((f) => f.includes('English sentence in values-de')),
    failures.join('; '));
});

test('German and mixed DE copy pass the sentence rule', () => {
  for (const ok of [
    'Die Spieler bewegen sich zwischen den Linien und der Ball läuft.',
    'Pressing gegen den Ballführer, dann in die Tiefe spielen.',
    'Vereinskanal; legaseriea.it-Link in Beschreibungen',
    'Der Aufbau beginnt mit dem Torwart und die Kette schiebt nach.',
  ]) {
    assert.equal(qa.englishSentenceHits(ok), null, ok);
  }
});

test('seeded plurals drift and identical plurals sentence fail', () => {
  const de = qa.parseStringsXml('<resources><plurals name="goals">' +
    '<item quantity="one">%d Tor</item>' +
    '<item quantity="other">%d Tore in this match for you</item>' +
    '</plurals></resources>');
  const en = qa.parseStringsXml('<resources><plurals name="goals">' +
    '<item quantity="one">%d goal</item>' +
    '<item quantity="other">%d Tore in this match for you</item>' +
    '</plurals></resources>');
  const failures = qa.auditStringPair('seed.xml', de, en);
  assert.ok(failures.some((f) => f.includes('goals[other]')), failures.join('; '));
});

test('seeded English catalogue *De field fails, quoted title passes', () => {
  const bad = qa.auditCatalogueDe({ sections: { video: [
    { titleDe: 'Pressing für die Mannschaft',
      detailDe: 'Watch the match with your players and learn from it' },
  ] } });
  assert.equal(bad.fields, 2);
  assert.ok(bad.failures.some((f) => f.includes('detailDe')),
    bad.failures.join('; '));
  const quoted = qa.auditCatalogueDe({ sections: { video: [
    { titleDe: 'StatsBomb How To Get Started In Football Analytics',
      detailDe: 'Artikel für die Analyse mit der Mannschaft' },
  ] } });
  assert.deepEqual(quoted.failures, []);
});
