// Example teach depth (content/data lane C 2026-12-25, nonstop 21:59):
// every worked-example source body carries Read it / Synthetic check /
// Does not prove / Next step, EN+DE. Sources are laneE structured
// examples plus checklist v2/v3 rows; bodies are reconstructed exactly
// as tools/build-data-depth.js builds them, so this guards the source
// depth the integrator's pack regeneration will ship. Example
// envelope header (2026-12-26): examples were 0/26 for Inputs/
// Refuse/Next check after guided 22/22, unguided 7/7, engines
// 15/15 and artefacts 19/19; each body now opens with an
// individualised envelope header EN+DE before the toy arithmetic.
// Auto-discovered by scripts/run_js_tests.js (tests/**/*.test.js).
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));
const words = s => s.trim().split(/\s+/).length;

function sourceRows() {
  const rows = [];
  const lanee = require(path.join(
    root, 'content/data-depth/lanee-examples.json'));
  for (const e of lanee.examples) rows.push({
    id: e.id, route: e.nextStepRoute,
    bodyEn: e.label + '\n' + e.formula + ' = ' + e.result + ' ' + e.unit +
      '\n' + e.steps.en.join('\n') + '\nFalsifier: ' + e.falsifier.en,
    bodyDe: e.label + '\n' + e.formulaDe + ' = ' +
      String(e.result).replace('.', ',') + ' ' + e.unitDe +
      '\n' + e.steps.de.join('\n') + '\nWiderlegung: ' + e.falsifier.de,
    stepsEn: e.steps.en.length, stepsDe: e.steps.de.length,
  });
  for (const f of ['checklist-v2.json', 'checklist-v3.json']) {
    const src = require(path.join(root, 'content/data-depth/' + f));
    for (const r of src.examples) rows.push({
      id: r.id, route: r.route, bodyEn: r.bodyEn, bodyDe: r.bodyDe,
      meta: r.meta,
    });
  }
  return rows;
}

test('example teach sources cover exactly the 26 pack example ids', () => {
  const rows = sourceRows();
  assert.equal(rows.length, 26);
  assert.deepEqual(rows.map(r => r.id).sort(),
    pack.examples.map(e => e.id).sort());
});

test('example bodies: teach structure EN/DE, synthetic label, route', () => {
  for (const r of sourceRows()) {
    for (const part of ['Read it:', 'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
        'Does not prove:', 'Next step:'])
      assert.ok(r.bodyEn.includes(part), r.id + ' EN ' + part);
    for (const part of ['Lesen:', 'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
        'Beweist nicht:', 'Nächster Schritt:'])
      assert.ok(r.bodyDe.includes(part), r.id + ' DE ' + part);
    assert.ok(r.route, r.id + ' next route (no dead end)');
    if (r.stepsEn !== undefined)
      assert.equal(r.stepsEn, r.stepsDe, r.id + ' step parity');
    if (r.meta !== undefined)
      assert.ok(r.meta.includes('teach depth EN/DE'), r.id + ' meta');
  }
});

test('example depth floors: no summary-length example body remains', () => {
  const rows = sourceRows();
  for (const r of rows) {
    assert.ok(words(r.bodyEn) >= 125, r.id + ' EN ' + words(r.bodyEn));
    assert.ok(words(r.bodyDe) >= 120, r.id + ' DE ' + words(r.bodyDe));
    assert.ok(r.bodyDe.length >= 0.55 * r.bodyEn.length,
      r.id + ' DE body summary-only');
  }
  // Individualised teach: no two example bodies share a body, EN or DE.
  assert.equal(new Set(rows.map(r => r.bodyEn)).size, rows.length);
  assert.equal(new Set(rows.map(r => r.bodyDe)).size, rows.length);
});

// Example trap depth (content/data lane 2026-12-26): every worked
// example also carries Trap / Synthetic check / Next step, EN+DE,
// appended by tools/build-data-depth.js from
// content/data-depth/example-teach.json (was 0/26 labelled Trap/Falle).
// Bodies are reconstructed so the guard passes both before the
// integrator's pack regeneration and after it (trap already appended).
const fs = require('fs');
const os = require('os');
const { execFileSync } = require('child_process');
const trapTeach = require(path.join(
  root, 'content/data-depth/example-teach.json')).teach;

function trapBody(row, lang) {
  const base = lang === 'en' ? row.bodyEn : row.bodyDe;
  return base.endsWith(trapTeach[row.id][lang])
    ? base : base + '\n' + trapTeach[row.id][lang];
}

test('example trap source covers exactly the 26 pack example ids', () => {
  assert.equal(pack.examples.length, 26);
  assert.deepEqual(Object.keys(trapTeach).sort(),
    pack.examples.map(r => r.id).sort());
});

test('example bodies: trap structure EN/DE, synthetic label, route', () => {
  for (const r of pack.examples) {
    const en = trapBody(r, 'en'), de = trapBody(r, 'de');
    for (const part of ['Trap:',
        'Synthetic check (EXAMPLE_NOT_MEASUREMENT):', 'Next step:'])
      assert.ok(en.includes(part), r.id + ' EN ' + part);
    for (const part of ['Falle:',
        'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
        'Nächster Schritt:'])
      assert.ok(de.includes(part), r.id + ' DE ' + part);
    assert.ok(en.endsWith(trapTeach[r.id].en), r.id + ' trap EN appended');
    assert.ok(de.endsWith(trapTeach[r.id].de), r.id + ' trap DE appended');
    assert.ok(r.route, r.id + ' next route (no dead end)');
    // After pack regeneration the builder also stamps the meta.
    if (r.bodyEn.endsWith(trapTeach[r.id].en))
      assert.ok(r.meta.includes('trap depth EN/DE'), r.id + ' meta');
  }
});

test('example trap floors: individualised, no summary-only DE trap', () => {
  const rows = pack.examples;
  for (const r of rows) {
    assert.ok(words(trapBody(r, 'en')) >= 245, r.id + ' EN');
    assert.ok(words(trapBody(r, 'de')) >= 230, r.id + ' DE');
    assert.ok(words(trapTeach[r.id].en) >= 55, r.id + ' trap EN');
    assert.ok(words(trapTeach[r.id].de) >= 55, r.id + ' trap DE');
    assert.ok(trapTeach[r.id].de.length >= 0.65 * trapTeach[r.id].en.length,
      r.id + ' DE trap summary-only');
    // Worked numbers in the trap check, both languages.
    assert.ok(/\d/.test(trapTeach[r.id].en), r.id + ' trap EN numbers');
    assert.ok(/\d/.test(trapTeach[r.id].de), r.id + ' trap DE numbers');
  }
  assert.equal(new Set(rows.map(r => trapTeach[r.id].en)).size, rows.length);
  assert.equal(new Set(rows.map(r => trapTeach[r.id].de)).size, rows.length);
});

// Behaviour: the builder gate fails closed. Copy the builder inputs to
// a temp tree, prove a clean build passes, then remove one trap and
// prove the build refuses, naming the row.
test('builder fails closed when an example trap is missing', () => {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'trequo-ex-trap-'));
  try {
    fs.mkdirSync(path.join(tmp, 'tools'), { recursive: true });
    fs.mkdirSync(path.join(tmp, 'content'), { recursive: true });
    fs.cpSync(path.join(root, 'content/data-depth'),
      path.join(tmp, 'content/data-depth'), { recursive: true });
    fs.copyFileSync(path.join(root, 'tools/build-data-depth.js'),
      path.join(tmp, 'tools/build-data-depth.js'));
    const modelRel = 'android/app/src/main/java/com/pitchcraft/coach/' +
      'DataDepthModel.java';
    fs.mkdirSync(path.dirname(path.join(tmp, modelRel)),
      { recursive: true });
    fs.copyFileSync(path.join(root, modelRel), path.join(tmp, modelRel));
    const run = () => execFileSync(process.execPath,
      [path.join(tmp, 'tools/build-data-depth.js')],
      { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
    assert.ok(run().includes('examples=26'), 'clean build passes');
    const teachPath = path.join(tmp,
      'content/data-depth/example-teach.json');
    const teach = { teach: { ...trapTeach } };
    delete teach.teach['we-xg-sum'];
    fs.writeFileSync(teachPath, JSON.stringify(teach));
    assert.throws(run, /example teach EN\/DE missing we-xg-sum/);
    teach.teach['we-xg-sum'] = { en: 'No trap here ' +
      'EXAMPLE_NOT_MEASUREMENT Next step: x',
      de: 'Keine Falle EXAMPLE_NOT_MEASUREMENT Nächster Schritt: x' };
    fs.writeFileSync(teachPath, JSON.stringify(teach));
    assert.throws(run, /example teach trap\/next-step missing we-xg-sum/);
    teach.teach['we-xg-sum'] = trapTeach['we-xg-sum'];
    fs.writeFileSync(teachPath, JSON.stringify(teach));
    const envPath = path.join(tmp,
      'content/data-depth/example-envelope.json');
    const env = JSON.parse(fs.readFileSync(envPath, 'utf8'));
    delete env.envelope['we-xg-sum'].refuseDe;
    fs.writeFileSync(envPath, JSON.stringify(env));
    assert.throws(run,
      /example envelope header field missing we-xg-sum refuseDe/);
  } finally {
    fs.rmSync(tmp, { recursive: true, force: true });
  }
});

// Example envelope header (content/data lane D 2026-12-26): exact-id
// source coverage, header at the top of every body in order before
// Trap/Falle EN+DE, and every header field individualised.
const envelope = require(path.join(
  root, 'content/data-depth/example-envelope.json')).envelope;

test('example envelope source covers exactly the 26 ids, headers ordered', () => {
  assert.deepEqual(Object.keys(envelope).sort(),
    pack.examples.map(e => e.id).sort());
  const ordered = (body, labels) => labels.every((l, i) =>
    body.indexOf(l) >= 0 &&
    (i === 0 || body.indexOf(labels[i - 1]) < body.indexOf(l)));
  for (const e of pack.examples) {
    const t = envelope[e.id];
    for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
      'inputsDe', 'refuseDe', 'nextCheckDe'])
      assert.ok(t[k], e.id + ' ' + k);
    assert.ok(e.bodyEn.startsWith('Inputs: ' + t.inputsEn), e.id + ' EN head');
    assert.ok(e.bodyDe.startsWith('Eingaben: ' + t.inputsDe), e.id + ' DE head');
    assert.ok(ordered(e.bodyEn,
      ['Inputs:', 'Refuse:', 'Next check:', 'Trap:']), e.id + ' EN order');
    assert.ok(ordered(e.bodyDe,
      ['Eingaben:', 'Ablehnung:', 'Nächste Prüfung:', 'Falle:']),
      e.id + ' DE order');
    assert.ok(e.meta.includes('envelope header EN/DE'), e.id + ' envelope meta');
  }
  // Headers individualised: no two example rows share a header field.
  for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
    'inputsDe', 'refuseDe', 'nextCheckDe'])
    assert.equal(new Set(Object.values(envelope).map(t => t[k])).size, 26,
      k + ' individualised');
});

// Example second-read depth (content/data lane 2026-12-27): exact
// 26-id coverage EN/DE, digit-free individualised protocols with
// recompute order, rival denominator, kill condition and record,
// inserted before Trap/Falle exactly once, meta stamped.
const secondDoc = require(path.join(
  root, 'content/data-depth/example-second-read.json'));
const second = secondDoc.secondReads;

test('example second read: exact 26-id coverage EN/DE, floors, order', () => {
  assert.equal(secondDoc.count, 26);
  assert.ok(secondDoc.germanStatus.includes('CHECKED_PERSONAL_USE'));
  assert.deepEqual(Object.keys(second).sort(),
    pack.examples.map(r => r.id).sort());
  for (const r of pack.examples) {
    const t = second[r.id];
    for (const k of ['readEn', 'readDe']) {
      assert.ok(t[k], r.id + ' ' + k);
      assert.ok(!/\d/.test(t[k]), r.id + ' ' + k + ' digit-free');
      assert.ok(words(t[k]) >= 50, r.id + ' ' + k + ' floor');
    }
    // After pack regeneration the segment is already in the body;
    // before it, reconstruct exactly as the builder inserts it.
    const enFull = r.bodyEn.includes('\nSecond read: ' + t.readEn + '\nTrap: ')
      ? r.bodyEn
      : r.bodyEn.replace('\nTrap: ', '\nSecond read: ' + t.readEn + '\nTrap: ');
    const deFull = r.bodyDe.includes(
        '\nZweite Lektüre: ' + t.readDe + '\nFalle: ')
      ? r.bodyDe
      : r.bodyDe.replace('\nFalle: ',
          '\nZweite Lektüre: ' + t.readDe + '\nFalle: ');
    assert.equal((enFull.match(/^Second read: /gm) || []).length, 1, r.id);
    assert.equal((deFull.match(/^Zweite Lektüre: /gm) || []).length, 1, r.id);
    assert.ok(enFull.indexOf('Inputs:') < enFull.indexOf('Refuse:')
      && enFull.indexOf('Refuse:') < enFull.indexOf('Next check:')
      && enFull.indexOf('Next check:') < enFull.indexOf('Second read:')
      && enFull.indexOf('Second read:') < enFull.indexOf('\nTrap:'),
      r.id + ' EN order');
    assert.ok(deFull.indexOf('Eingaben:') < deFull.indexOf('Ablehnung:')
      && deFull.indexOf('Ablehnung:') < deFull.indexOf('Nächste Prüfung:')
      && deFull.indexOf('Nächste Prüfung:')
        < deFull.indexOf('Zweite Lektüre:')
      && deFull.indexOf('Zweite Lektüre:') < deFull.indexOf('\nFalle:'),
      r.id + ' DE order');
    if (r.bodyEn.includes('Second read:'))
      assert.ok(r.meta.includes('second read EN/DE'), r.id + ' meta');
  }
  assert.equal(new Set(Object.values(second).map(t => t.readEn)).size, 26);
  assert.equal(new Set(Object.values(second).map(t => t.readDe)).size, 26);
});
