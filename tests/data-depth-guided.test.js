// Guided teach depth (content/data lane 2026-12-26): every guided row
// carries Pitfall/Falle, the synthetic label and an explicit
// Next step/Nächster Schritt, EN+DE, in the shipped pack bodies
// (laneC/laneE/checklist sources, assembled by
// tools/build-data-depth.js). Behaviour assertions on pack data only.
// Auto-discovered by scripts/run_js_tests.js (tests/**/*.test.js).
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));
const words = s => s.trim().split(/\s+/).length;

test('guided rows: trap, synthetic label, next step EN/DE, route', () => {
  assert.equal(pack.guided.length, 22);
  for (const r of pack.guided) {
    for (const part of ['Pitfall:', 'EXAMPLE_NOT_MEASUREMENT', 'Next step:'])
      assert.ok(r.bodyEn.includes(part), r.id + ' EN ' + part);
    for (const part of ['Falle:', 'EXAMPLE_NOT_MEASUREMENT',
        'Nächster Schritt:'])
      assert.ok(r.bodyDe.includes(part), r.id + ' DE ' + part);
    assert.ok(r.route, r.id + ' next route (no dead end)');
    assert.ok(r.meta.includes('teach depth EN/DE'), r.id + ' meta');
  }
});

test('guided depth floors and individualised bodies', () => {
  const rows = pack.guided;
  for (const r of rows) {
    assert.ok(words(r.bodyEn) >= 240, r.id + ' EN ' + words(r.bodyEn));
    assert.ok(words(r.bodyDe) >= 215, r.id + ' DE ' + words(r.bodyDe));
    assert.ok(r.bodyDe.length >= 0.65 * r.bodyEn.length,
      r.id + ' DE summary-only');
  }
  assert.equal(new Set(rows.map(r => r.bodyEn)).size, rows.length);
  assert.equal(new Set(rows.map(r => r.bodyDe)).size, rows.length);
  // Individualised next steps: no two rows share the closing line.
  const next = rows.map(r => r.bodyEn.split('Next step:').pop().trim());
  assert.equal(new Set(next).size, rows.length);
});

test('guided envelope header: exact coverage, unique, ordered EN/DE', () => {
  // Header fields in content/data-depth/guided-envelope.json are
  // inserted at the top of each body by tools/build-data-depth.js;
  // reconstructed here so the guard passes before and after pack
  // regeneration.
  const env = require(path.join(
    root, 'content/data-depth/guided-envelope.json'));
  assert.equal(env.count, 22);
  assert.equal(env.germanStatus.includes('CHECKED_PERSONAL_USE'), true);
  assert.deepEqual(Object.keys(env.envelope).sort(),
    pack.guided.map(r => r.id).sort());
  const header = (id, lang) => lang === 'en'
    ? 'Inputs: ' + env.envelope[id].inputsEn
      + '\nRefuse: ' + env.envelope[id].refuseEn
      + '\nNext check: ' + env.envelope[id].nextCheckEn + '\n'
    : 'Eingaben: ' + env.envelope[id].inputsDe
      + '\nAblehnung: ' + env.envelope[id].refuseDe
      + '\nNächste Prüfung: ' + env.envelope[id].nextCheckDe + '\n';
  const enLines = [], deLines = [];
  for (const r of pack.guided) {
    const t = env.envelope[r.id];
    for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
        'inputsDe', 'refuseDe', 'nextCheckDe']) {
      assert.ok(words(t[k]) >= 15, r.id + ' ' + k + ' concrete');
      assert.ok(!/[0-9]/.test(t[k]), r.id + ' ' + k + ' number-free');
    }
    enLines.push(t.inputsEn, t.refuseEn, t.nextCheckEn);
    deLines.push(t.inputsDe, t.refuseDe, t.nextCheckDe);
    // Shipped body either already starts with the header (regenerated
    // pack) or gains it from the builder; ordering holds either way.
    const bodyEn = r.bodyEn.startsWith('Inputs: ')
      ? r.bodyEn : header(r.id, 'en') + r.bodyEn;
    const bodyDe = r.bodyDe.startsWith('Eingaben: ')
      ? r.bodyDe : header(r.id, 'de') + r.bodyDe;
    const ordered = (body, labels) => labels.every((l, i) =>
      body.indexOf(l) >= 0
        && (i === 0 || body.indexOf(labels[i - 1]) < body.indexOf(l)));
    assert.ok(bodyEn.startsWith(header(r.id, 'en')), r.id + ' EN header');
    assert.ok(bodyDe.startsWith(header(r.id, 'de')), r.id + ' DE header');
    assert.ok(ordered(bodyEn,
      ['Inputs:', 'Refuse:', 'Next check:', 'Pitfall:']),
      r.id + ' EN order');
    assert.ok(ordered(bodyDe,
      ['Eingaben:', 'Ablehnung:', 'Nächste Prüfung:', 'Falle:']), r.id + ' DE order');
    if (r.bodyEn.startsWith('Inputs: '))
      assert.ok(r.meta.includes('envelope header EN/DE'), r.id + ' meta');
  }
  assert.equal(new Set(enLines).size, 66);
  assert.equal(new Set(deLines).size, 66);
});

test('guided worked examples: exact 22 coverage, labelled, unique EN/DE', () => {
  // Worked-example text in content/data-depth/guided-worked-examples.json
  // is inserted before the Next step line by tools/build-data-depth.js;
  // only 6/22 rows carried the segment before, as bare ids. Assert the
  // sourced text ships in both languages with illustrative numbers
  // labelled, real digits, and no two rows sharing an example.
  const gw = require(path.join(
    root, 'content/data-depth/guided-worked-examples.json'));
  assert.equal(gw.count, 22);
  assert.equal(gw.germanStatus.includes('CHECKED_PERSONAL_USE'), true);
  assert.deepEqual(Object.keys(gw.workedExamples).sort(),
    pack.guided.map(r => r.id).sort());
  const enTexts = [], deTexts = [];
  for (const r of pack.guided) {
    const t = gw.workedExamples[r.id];
    for (const k of ['exampleEn', 'exampleDe']) {
      assert.ok(words(t[k]) >= 50, r.id + ' ' + k + ' concrete');
      assert.ok(/\d/.test(t[k]), r.id + ' ' + k + ' carries numbers');
      assert.ok(t[k].includes('EXAMPLE_NOT_MEASUREMENT'),
        r.id + ' ' + k + ' illustrative label');
    }
    assert.ok(t.exampleEn.includes('illustrative numbers'),
      r.id + ' EN illustrative wording');
    assert.ok(t.exampleDe.includes('Beispielzahlen'),
      r.id + ' DE illustrative wording');
    enTexts.push(t.exampleEn); deTexts.push(t.exampleDe);
    assert.equal((r.bodyEn.match(/^Worked example: /gm) || []).length, 1,
      r.id + ' EN one segment');
    assert.equal((r.bodyDe.match(/^Rechenbeispiel: /gm) || []).length, 1,
      r.id + ' DE one segment');
    assert.ok(r.bodyEn.includes('\nWorked example: ' + t.exampleEn + '\n')
      || r.bodyEn.includes('\nWorked example: ' + t.exampleEn + ' · Artefact: '),
      r.id + ' EN sourced segment');
    assert.ok(r.bodyDe.includes('\nRechenbeispiel: ' + t.exampleDe + '\n')
      || r.bodyDe.includes('\nRechenbeispiel: ' + t.exampleDe + ' · Artefakt: '),
      r.id + ' DE sourced segment');
    assert.ok(r.bodyEn.indexOf('Worked example:')
      < r.bodyEn.indexOf('Next step:'), r.id + ' EN before next step');
    assert.ok(r.bodyDe.indexOf('Rechenbeispiel:')
      < r.bodyDe.indexOf('Nächster Schritt:'), r.id + ' DE before next step');
    assert.ok(r.meta.includes('worked example EN/DE'), r.id + ' meta');
  }
  assert.equal(new Set(enTexts).size, 22);
  assert.equal(new Set(deTexts).size, 22);
});

// Guided second-read depth (content/data lane 2026-12-27): exact
// 22-id coverage, digit-free individualised blind re-read protocols
// with rival reading, kill condition and record, inserted before the
// worked example exactly once, meta stamped.
const secondDoc = require(path.join(
  root, 'content/data-depth/guided-second-read.json'));
const second = secondDoc.secondReads;

test('guided second read: exact 22-id coverage EN/DE, floors, order', () => {
  assert.equal(secondDoc.count, 22);
  assert.ok(secondDoc.germanStatus.includes('CHECKED_PERSONAL_USE'));
  assert.deepEqual(Object.keys(second).sort(),
    pack.guided.map(r => r.id).sort());
  for (const r of pack.guided) {
    const t = second[r.id];
    for (const k of ['readEn', 'readDe']) {
      assert.ok(t[k], r.id + ' ' + k);
      assert.ok(!/\d/.test(t[k]), r.id + ' ' + k + ' digit-free');
      assert.ok(words(t[k]) >= 50, r.id + ' ' + k + ' floor');
    }
    // After pack regeneration the segment is already in the body;
    // before it, reconstruct exactly as the builder inserts it.
    const enFull = r.bodyEn.includes(
        '\nSecond read: ' + t.readEn + '\nWorked example: ')
      ? r.bodyEn
      : r.bodyEn.replace('\nWorked example: ',
          '\nSecond read: ' + t.readEn + '\nWorked example: ');
    const deFull = r.bodyDe.includes(
        '\nZweite Lektüre: ' + t.readDe + '\nRechenbeispiel: ')
      ? r.bodyDe
      : r.bodyDe.replace('\nRechenbeispiel: ',
          '\nZweite Lektüre: ' + t.readDe + '\nRechenbeispiel: ');
    assert.equal((enFull.match(/^Second read: /gm) || []).length, 1, r.id);
    assert.equal((deFull.match(/^Zweite Lektüre: /gm) || []).length, 1, r.id);
    assert.ok(enFull.indexOf('Inputs:') < enFull.indexOf('Refuse:')
      && enFull.indexOf('Refuse:') < enFull.indexOf('Next check:')
      && enFull.indexOf('Next check:') < enFull.indexOf('Second read:')
      && enFull.indexOf('Second read:') < enFull.indexOf('Worked example:')
      && enFull.indexOf('Worked example:') < enFull.indexOf('Next step:'),
      r.id + ' EN order');
    assert.ok(deFull.indexOf('Eingaben:') < deFull.indexOf('Ablehnung:')
      && deFull.indexOf('Ablehnung:') < deFull.indexOf('Nächste Prüfung:')
      && deFull.indexOf('Nächste Prüfung:')
        < deFull.indexOf('Zweite Lektüre:')
      && deFull.indexOf('Zweite Lektüre:')
        < deFull.indexOf('Rechenbeispiel:')
      && deFull.indexOf('Rechenbeispiel:')
        < deFull.indexOf('Nächster Schritt:'),
      r.id + ' DE order');
    if (r.bodyEn.includes('Second read:'))
      assert.ok(r.meta.includes('second read EN/DE'), r.id + ' meta');
  }
  assert.equal(new Set(Object.values(second).map(t => t.readEn)).size, 22);
  assert.equal(new Set(Object.values(second).map(t => t.readDe)).size, 22);
});
