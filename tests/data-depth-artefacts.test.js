// Artefact teach depth (content/data lane C 2026-12-25): every artefact
// body carries a worked graded excerpt, a labelled synthetic check, a
// does-not-prove line and a next step, EN+DE. Artefact trap depth
// (2026-12-26): the 19 artefact rows were the next trap-less bodies
// (188-216w EN, Trap/Falle 0/19); each now carries an individualised
// Trap/Falle + guard before its next step. Artefact envelope header
// (2026-12-26): artefacts were the smallest complete pack section with
// no Inputs/Refuse/Next check declaration (0/19) after guided 22/22,
// unguided 7/7 and engines 15/15; each body now opens with an
// individualised envelope header EN+DE before the brief. Auto-discovered by
// scripts/run_js_tests.js (tests/**/*.test.js).
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));
const teach = require(path.join(
  root, 'content/data-depth/artefact-teach.json')).teach;
const envelope = require(path.join(
  root, 'content/data-depth/artefact-envelope.json')).envelope;
const words = s => s.trim().split(/\s+/).length;

test('artefact teach source covers exactly the 19 pack artefact ids', () => {
  assert.equal(pack.artefacts.length, 19);
  assert.deepEqual(Object.keys(teach).sort(),
    pack.artefacts.map(a => a.id).sort());
});

test('artefact bodies: worked excerpt structure EN/DE, synthetic label, route', () => {
  for (const a of pack.artefacts) {
    for (const part of ['Worked excerpt', 'Developing:', 'Master:',
      'Synthetic check (EXAMPLE_NOT_MEASUREMENT):', 'Does not prove:', 'Trap:',
      'Next step:'])
      assert.ok(a.bodyEn.includes(part), a.id + ' EN ' + part);
    for (const part of ['Arbeitsauszug', 'Entwickelnd:', 'Meister:',
      'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):', 'Beweist nicht:', 'Falle:',
      'Nächster Schritt:'])
      assert.ok(a.bodyDe.includes(part), a.id + ' DE ' + part);
    assert.ok(a.bodyEn.endsWith(teach[a.id].en), a.id + ' teach EN appended');
    assert.ok(a.bodyDe.endsWith(teach[a.id].de), a.id + ' teach DE appended');
    assert.ok(a.bodyEn.indexOf('Trap:') < a.bodyEn.indexOf('Next step:'),
      a.id + ' EN trap before next step');
    assert.ok(a.bodyDe.indexOf('Falle:') <
      a.bodyDe.indexOf('Nächster Schritt:'),
      a.id + ' DE falle before next step');
    assert.ok(a.meta.includes('teach depth EN/DE'), a.id + ' meta');
    assert.ok(a.meta.includes('trap depth EN/DE'), a.id + ' trap meta');
    assert.ok(a.route, a.id + ' next route (no dead end)');
  }
});

test('artefact depth floors: no summary-length artefact body remains', () => {
  for (const a of pack.artefacts) {
    assert.ok(words(a.bodyEn) >= 270, a.id + ' EN ' + words(a.bodyEn));
    assert.ok(words(a.bodyDe) >= 240, a.id + ' DE ' + words(a.bodyDe));
    assert.ok(words(teach[a.id].en) >= 165, a.id + ' teach EN');
    assert.ok(words(teach[a.id].de) >= 145, a.id + ' teach DE');
  }
  // Traps individualised: no two artefact rows share a trap/falle text.
  const trapEn = pack.artefacts.map(a =>
    a.bodyEn.slice(a.bodyEn.indexOf('Trap:'), a.bodyEn.indexOf('Next step:')));
  const trapDe = pack.artefacts.map(a =>
    a.bodyDe.slice(a.bodyDe.indexOf('Falle:'),
      a.bodyDe.indexOf('Nächster Schritt:')));
  assert.equal(new Set(trapEn).size, 19, 'artefact traps individualised');
  assert.equal(new Set(trapDe).size, 19, 'artefact fallen individualised');
  assert.equal(new Set(pack.artefacts.map(a => a.bodyEn)).size, 19,
    'artefact bodies individualised');
  assert.equal(new Set(pack.artefacts.map(a => a.bodyDe)).size, 19,
    'artefact DE bodies individualised');
});

test('artefact envelope source covers exactly the 19 ids, headers ordered', () => {
  assert.deepEqual(Object.keys(envelope).sort(),
    pack.artefacts.map(a => a.id).sort());
  const ordered = (body, labels) => labels.every((l, i) =>
    body.indexOf(l) >= 0 &&
    (i === 0 || body.indexOf(labels[i - 1]) < body.indexOf(l)));
  for (const a of pack.artefacts) {
    const t = envelope[a.id];
    for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
      'inputsDe', 'refuseDe', 'nextCheckDe'])
      assert.ok(t[k], a.id + ' ' + k);
    assert.ok(a.bodyEn.startsWith('Inputs: ' + t.inputsEn), a.id + ' EN head');
    assert.ok(a.bodyDe.startsWith('Eingaben: ' + t.inputsDe), a.id + ' DE head');
    assert.ok(ordered(a.bodyEn,
      ['Inputs:', 'Refuse:', 'Next check:', 'Trap:']), a.id + ' EN order');
    assert.ok(ordered(a.bodyDe,
      ['Eingaben:', 'Ablehnung:', 'Nächste Prüfung:', 'Falle:']),
      a.id + ' DE order');
    assert.ok(a.meta.includes('envelope header EN/DE'), a.id + ' envelope meta');
  }
  // Headers individualised: no two artefact rows share a header field.
  for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
    'inputsDe', 'refuseDe', 'nextCheckDe'])
    assert.equal(new Set(Object.values(envelope).map(t => t[k])).size, 19,
      k + ' individualised');
});

const rubric = require(path.join(
  root, 'content/data-depth/artefact-rubric.json')).rubric;

// Artefact rubric depth (2026-12-26): all 19 artefacts graded against
// one of only 3 templated descriptor sets (11/4/4) per language; each
// now carries individualised axes + Developing/Proficient/Master
// descriptors EN+DE, digit-free, sourced from artefact-rubric.json.
test('artefact rubric source covers exactly the 19 ids, fields sourced', () => {
  assert.deepEqual(Object.keys(rubric).sort(),
    pack.artefacts.map(a => a.id).sort());
  const fields = ['axesEn', 'developingEn', 'proficientEn', 'masterEn',
    'axesDe', 'developingDe', 'proficientDe', 'masterDe'];
  for (const a of pack.artefacts) {
    const t = rubric[a.id];
    for (const k of fields) {
      assert.ok(t[k], a.id + ' ' + k);
      assert.ok(!/\d/.test(t[k]), a.id + ' ' + k + ' digit-free');
      assert.ok(words(t[k]) >= (k.startsWith('axes') ? 4 : 12),
        a.id + ' ' + k + ' floor');
    }
    assert.ok(a.bodyEn.includes('\nRubric: ' + t.axesEn +
      '\nDeveloping: ' + t.developingEn +
      '\nProficient: ' + t.proficientEn +
      '\nMaster: ' + t.masterEn + '\n'), a.id + ' EN rubric block');
    assert.ok(a.bodyDe.includes('\nRaster: ' + t.axesDe +
      '\nEntwickelnd: ' + t.developingDe +
      '\nKompetent: ' + t.proficientDe +
      '\nMeister: ' + t.masterDe + '\n'), a.id + ' DE rubric block');
    assert.ok(a.meta.includes('rubric depth EN/DE'), a.id + ' rubric meta');
  }
  // No templated descriptor set remains: every field individualised.
  for (const k of fields)
    assert.equal(new Set(Object.values(rubric).map(t => t[k])).size, 19,
      k + ' individualised');
  for (const a of pack.artefacts) {
    assert.ok(!a.bodyEn.includes('Describes numbers without cohort'),
      a.id + ' generic EN gone');
    assert.ok(!a.bodyDe.includes('Beschreibt Zahlen ohne Kohorte'),
      a.id + ' generic DE gone');
  }
});

// Artefact second-read depth (content/data lane 2026-12-27): exact
// 19-id coverage EN/DE, digit-free individualised re-grade protocols
// with blind re-mark order, rival reading, kill condition and record,
// inserted before the worked excerpt exactly once, meta stamped.
const secondDoc = require(path.join(
  root, 'content/data-depth/artefact-second-read.json'));
const second = secondDoc.secondReads;

test('artefact second read: exact 19-id coverage EN/DE, floors, order', () => {
  assert.equal(secondDoc.count, 19);
  assert.ok(secondDoc.germanStatus.includes('CHECKED_PERSONAL_USE'));
  assert.deepEqual(Object.keys(second).sort(),
    pack.artefacts.map(r => r.id).sort());
  for (const r of pack.artefacts) {
    const t = second[r.id];
    for (const k of ['readEn', 'readDe']) {
      assert.ok(t[k], r.id + ' ' + k);
      assert.ok(!/\d/.test(t[k]), r.id + ' ' + k + ' digit-free');
      assert.ok(words(t[k]) >= 50, r.id + ' ' + k + ' floor');
    }
    // After pack regeneration the segment is already in the body;
    // before it, reconstruct exactly as the builder inserts it.
    const enFull = r.bodyEn.includes(
        '\nSecond read: ' + t.readEn + '\nWorked excerpt — ')
      ? r.bodyEn
      : r.bodyEn.replace('\nWorked excerpt — ',
          '\nSecond read: ' + t.readEn + '\nWorked excerpt — ');
    const deFull = r.bodyDe.includes(
        '\nZweite Lektüre: ' + t.readDe + '\nArbeitsauszug — ')
      ? r.bodyDe
      : r.bodyDe.replace('\nArbeitsauszug — ',
          '\nZweite Lektüre: ' + t.readDe + '\nArbeitsauszug — ');
    assert.equal((enFull.match(/^Second read: /gm) || []).length, 1, r.id);
    assert.equal((deFull.match(/^Zweite Lektüre: /gm) || []).length, 1, r.id);
    assert.ok(enFull.indexOf('Inputs:') < enFull.indexOf('Refuse:')
      && enFull.indexOf('Refuse:') < enFull.indexOf('Next check:')
      && enFull.indexOf('Next check:') < enFull.indexOf('Second read:')
      && enFull.indexOf('Second read:') < enFull.indexOf('Worked excerpt')
      && enFull.indexOf('Worked excerpt') < enFull.indexOf('Trap:'),
      r.id + ' EN order');
    assert.ok(deFull.indexOf('Eingaben:') < deFull.indexOf('Ablehnung:')
      && deFull.indexOf('Ablehnung:') < deFull.indexOf('Nächste Prüfung:')
      && deFull.indexOf('Nächste Prüfung:')
        < deFull.indexOf('Zweite Lektüre:')
      && deFull.indexOf('Zweite Lektüre:')
        < deFull.indexOf('Arbeitsauszug')
      && deFull.indexOf('Arbeitsauszug') < deFull.indexOf('Falle:'),
      r.id + ' DE order');
    if (r.bodyEn.includes('Second read:'))
      assert.ok(r.meta.includes('second read EN/DE'), r.id + ' meta');
  }
  assert.equal(new Set(Object.values(second).map(t => t.readEn)).size, 19);
  assert.equal(new Set(Object.values(second).map(t => t.readDe)).size, 19);
});
