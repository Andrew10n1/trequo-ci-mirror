// Explainer teach depth (content/data lane 2026-12-26): every
// explainer row carries Use / Synthetic check / Does not prove /
// Trap / Next step, EN+DE, appended by tools/build-data-depth.js from
// content/data-depth/explainer-teach.json. Bodies are reconstructed
// so the guard passes both before the integrator's pack regeneration
// (six-part-only pack rows) and after it (teach already appended).
// Auto-discovered by scripts/run_js_tests.js (tests/**/*.test.js).
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));
const teach = require(path.join(
  root, 'content/data-depth/explainer-teach.json')).teach;
const inputsDoc = require(path.join(
  root, 'content/data-depth/explainer-inputs.json'));
const inputs = inputsDoc.envelope;
const words = s => s.trim().split(/\s+/).length;

function body(row, lang) {
  let base = lang === 'en' ? row.bodyEn : row.bodyDe;
  // Inputs header (2026-12-26): reconstruct before pack regeneration.
  const head = lang === 'en'
    ? 'Inputs: ' + inputs[row.id].inputsEn + '\n'
    : 'Eingaben: ' + inputs[row.id].inputsDe + '\n';
  if (!base.startsWith(head)) base = head + base;
  return base.endsWith(teach[row.id][lang])
    ? base : base + '\n' + teach[row.id][lang];
}

test('explainer teach source covers exactly the 30 pack explainer ids', () => {
  assert.equal(pack.explainers.length, 30);
  assert.deepEqual(Object.keys(teach).sort(),
    pack.explainers.map(r => r.id).sort());
});

test('explainer bodies: teach structure EN/DE, synthetic label, route', () => {
  for (const r of pack.explainers) {
    const en = body(r, 'en'), de = body(r, 'de');
    for (const part of ['Use:', 'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
        'Does not prove:', 'Trap:', 'Next step:'])
      assert.ok(en.includes(part), r.id + ' EN ' + part);
    for (const part of ['Nutzen:',
        'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
        'Beweist nicht:', 'Falle:', 'Nächster Schritt:'])
      assert.ok(de.includes(part), r.id + ' DE ' + part);
    assert.ok(en.endsWith(teach[r.id].en), r.id + ' teach EN appended');
    assert.ok(de.endsWith(teach[r.id].de), r.id + ' teach DE appended');
    assert.ok(r.route, r.id + ' next route (no dead end)');
    // After pack regeneration the builder also stamps the meta.
    if (r.bodyEn.endsWith(teach[r.id].en))
      assert.ok(r.meta.includes('teach depth EN/DE'), r.id + ' meta');
  }
});

test('explainer depth floors: no six-part-only body remains', () => {
  const rows = pack.explainers;
  for (const r of rows) {
    assert.ok(words(body(r, 'en')) >= 275, r.id + ' EN ' + words(body(r, 'en')));
    assert.ok(words(body(r, 'de')) >= 255, r.id + ' DE ' + words(body(r, 'de')));
    assert.ok(words(teach[r.id].en) >= 95, r.id + ' teach EN');
    assert.ok(words(teach[r.id].de) >= 90, r.id + ' teach DE');
    assert.ok(teach[r.id].de.length >= 0.65 * teach[r.id].en.length,
      r.id + ' DE teach summary-only');
  }
  // Individualised teach: no two bodies share a body, EN or DE.
  assert.equal(new Set(rows.map(r => body(r, 'en'))).size, rows.length);
  assert.equal(new Set(rows.map(r => body(r, 'de'))).size, rows.length);
  assert.equal(new Set(rows.map(r => teach[r.id].en)).size, rows.length);
  assert.equal(new Set(rows.map(r => teach[r.id].de)).size, rows.length);
});

test('explainer inputs header: exact ids, order, uniqueness EN/DE', () => {
  assert.equal(inputsDoc.count, 30);
  assert.ok(inputsDoc.germanStatus.includes('CHECKED_PERSONAL_USE'));
  assert.deepEqual(Object.keys(inputs).sort(),
    pack.explainers.map(r => r.id).sort());
  const ordered = (b, labels) => labels.every((l, i) =>
    b.indexOf(l) >= 0 && (i === 0 || b.indexOf(labels[i - 1]) < b.indexOf(l)));
  for (const r of pack.explainers) {
    const t = inputs[r.id];
    for (const k of ['inputsEn', 'inputsDe']) {
      assert.ok(t[k], r.id + ' ' + k);
      assert.ok(!/\d/.test(t[k]), r.id + ' ' + k + ' digit-free');
      assert.ok(words(t[k]) >= 14, r.id + ' ' + k + ' floor');
    }
    const en = body(r, 'en'), de = body(r, 'de');
    assert.ok(en.startsWith('Inputs: ' + t.inputsEn + '\n'), r.id + ' EN head');
    assert.ok(de.startsWith('Eingaben: ' + t.inputsDe + '\n'), r.id + ' DE head');
    assert.ok(ordered(en, ['Inputs:', 'Means:', 'Does not prove:',
      'Next check:', 'Refusal:', 'Trap:']), r.id + ' EN order');
    assert.ok(ordered(de, ['Eingaben:', 'Bedeutung:', 'Beweist nicht:',
      'Nächste Prüfung:', 'Ablehnung:', 'Falle:']), r.id + ' DE order');
    // After pack regeneration the builder also stamps the meta.
    if (r.bodyEn.startsWith('Inputs: '))
      assert.ok(r.meta.includes('inputs header EN/DE'), r.id + ' meta');
  }
  assert.equal(new Set(Object.values(inputs).map(t => t.inputsEn)).size, 30);
  assert.equal(new Set(Object.values(inputs).map(t => t.inputsDe)).size, 30);
});

const secondDoc = require(path.join(
  root, 'content/data-depth/explainer-second-read.json'));
const second = secondDoc.secondReads;

test('explainer second read: exact 30-id coverage EN/DE, floors, order', () => {
  assert.equal(secondDoc.count, 30);
  assert.ok(secondDoc.germanStatus.includes('CHECKED_PERSONAL_USE'));
  assert.deepEqual(Object.keys(second).sort(),
    pack.explainers.map(r => r.id).sort());
  for (const r of pack.explainers) {
    const t = second[r.id];
    for (const k of ['readEn', 'readDe']) {
      assert.ok(t[k], r.id + ' ' + k);
      assert.ok(!/\d/.test(t[k]), r.id + ' ' + k + ' digit-free');
      assert.ok(words(t[k]) >= 50, r.id + ' ' + k + ' floor');
    }
    const en = body(r, 'en'), de = body(r, 'de');
    // After pack regeneration the segment is already in the body;
    // before it, reconstruct exactly as the builder inserts it.
    const enFull = en.includes('\nSecond read: ' + t.readEn + '\nUse: ')
      ? en : en.replace('\nUse: ', '\nSecond read: ' + t.readEn + '\nUse: ');
    const deFull = de.includes('\nZweite Lektüre: ' + t.readDe + '\nNutzen: ')
      ? de : de.replace('\nNutzen: ',
        '\nZweite Lektüre: ' + t.readDe + '\nNutzen: ');
    assert.equal((enFull.match(/^Second read: /gm) || []).length, 1, r.id);
    assert.equal((deFull.match(/^Zweite Lektüre: /gm) || []).length, 1, r.id);
    assert.ok(enFull.indexOf('Refusal:') < enFull.indexOf('Second read:')
      && enFull.indexOf('Second read:') < enFull.indexOf('\nUse:'),
      r.id + ' EN order');
    assert.ok(deFull.indexOf('Ablehnung:') < deFull.indexOf('Zweite Lektüre:')
      && deFull.indexOf('Zweite Lektüre:') < deFull.indexOf('\nNutzen:'),
      r.id + ' DE order');
    if (r.bodyEn.includes('Second read:'))
      assert.ok(r.meta.includes('second read EN/DE'), r.id + ' meta');
  }
  assert.equal(new Set(Object.values(second).map(t => t.readEn)).size, 30);
  assert.equal(new Set(Object.values(second).map(t => t.readDe)).size, 30);
});
