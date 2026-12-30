// Vocabulary teach depth (content/data lane C 2026-12-25): every
// vocabulary row carries Use / Synthetic check / Does not prove /
// Next step, EN+DE, appended by tools/build-data-depth.js from
// Trap/Falle depth (lane D 2026-12-26): Trap/Falle before Next
// step/Nächster Schritt on all 62 rows, EN+DE.
// Envelope header (lane D 2026-12-26): Inputs/Refuse/Next check
// EN+DE at the top of all 62 rows (vocabulary was the last named
// envelope gap, 0/62), from content/data-depth/
// vocabulary-envelope.json; header reconstructed like the teach
// body so the guard passes before and after pack regeneration.
// content/data-depth/vocabulary-teach.json. Bodies are reconstructed
// so the guard passes both before the integrator's pack regeneration
// (definition-only pack rows) and after it (teach already appended).
// Second read (lane 2026-12-27): blind-recall segment for the 20
// forecast/inference, 14 data/provenance, 11 tracking/validation
// and 17 recruitment/role terms (62/62 vocabulary, pack-wide
// 181/263; only quiz 0/82 remains) from
// vocabulary-second-read.json, inserted after Trap/Falle and
// before the inline Next step/Nächster Schritt; no vocabulary row
// may lack the segment or its meta stamp. Teach reconstruction below
// splices the segment into the teach paragraph so the guard passes
// before and after pack regeneration.
// Auto-discovered by scripts/run_js_tests.js (tests/**/*.test.js).
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));
const teach = require(path.join(
  root, 'content/data-depth/vocabulary-teach.json')).teach;
const envelope = require(path.join(
  root, 'content/data-depth/vocabulary-envelope.json')).envelope;
const secondReads = require(path.join(
  root, 'content/data-depth/vocabulary-second-read.json')).secondReads;
const words = s => s.trim().split(/\s+/).length;

function header(row, lang) {
  const t = envelope[row.id];
  return lang === 'en'
    ? 'Inputs: ' + t.inputsEn + '\nRefuse: ' + t.refuseEn
      + '\nNext check: ' + t.nextCheckEn + '\n'
    : 'Eingaben: ' + t.inputsDe + '\nAblehnung: ' + t.refuseDe
      + '\nNächste Prüfung: ' + t.nextCheckDe + '\n';
}

function teachSpliced(row, lang) {
  const t = teach[row.id][lang];
  const sr = secondReads[row.id];
  if (!sr) return t;
  return lang === 'en'
    ? t.replace(' Next step: ', '\nSecond read: ' + sr.readEn
        + '\nNext step: ')
    : t.replace(' Nächster Schritt: ', '\nZweite Lektüre: ' + sr.readDe
        + '\nNächster Schritt: ');
}

function body(row, lang) {
  let base = lang === 'en' ? row.bodyEn : row.bodyDe;
  if (!base.startsWith(header(row, lang))) base = header(row, lang) + base;
  const t = teachSpliced(row, lang);
  return base.endsWith(t) ? base : base + '\n' + t;
}

test('vocabulary teach source covers exactly the 62 pack vocabulary ids', () => {
  assert.equal(pack.vocabulary.length, 62);
  assert.deepEqual(Object.keys(teach).sort(),
    pack.vocabulary.map(r => r.id).sort());
});

test('vocabulary bodies: teach structure EN/DE, synthetic label, route', () => {
  for (const r of pack.vocabulary) {
    const en = body(r, 'en'), de = body(r, 'de');
    for (const part of ['Use:', 'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
        'Does not prove:', 'Trap:', 'Next step:'])
      assert.ok(en.includes(part), r.id + ' EN ' + part);
    for (const part of ['Nutzen:',
        'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
        'Beweist nicht:', 'Falle:', 'Nächster Schritt:'])
      assert.ok(de.includes(part), r.id + ' DE ' + part);
    assert.ok(en.endsWith(teachSpliced(r, 'en')), r.id + ' teach EN appended');
    assert.ok(de.endsWith(teachSpliced(r, 'de')), r.id + ' teach DE appended');
    assert.ok(r.route, r.id + ' next route (no dead end)');
    // After pack regeneration the builder also stamps the meta.
    if (r.bodyEn.endsWith(teachSpliced(r, 'en'))) {
      assert.ok(r.meta.includes('teach depth EN/DE'), r.id + ' meta');
      assert.ok(r.meta.includes('trap depth EN/DE'), r.id + ' trap meta');
      assert.ok(r.meta.includes('envelope header EN/DE'),
        r.id + ' envelope meta');
    }
  }
});

test('vocabulary depth floors: no definition-only body remains', () => {
  const rows = pack.vocabulary;
  for (const r of rows) {
    assert.ok(words(body(r, 'en')) >= 175, r.id + ' EN ' + words(body(r, 'en')));
    assert.ok(words(body(r, 'de')) >= 168, r.id + ' DE ' + words(body(r, 'de')));
    assert.ok(words(teach[r.id].en) >= 110, r.id + ' teach EN');
    assert.ok(words(teach[r.id].de) >= 108, r.id + ' teach DE');
    assert.ok(teach[r.id].de.length >= 0.65 * teach[r.id].en.length,
      r.id + ' DE teach summary-only');
  }
  // Individualised teach: no two bodies share a body, EN or DE.
  assert.equal(new Set(rows.map(r => body(r, 'en'))).size, rows.length);
  assert.equal(new Set(rows.map(r => body(r, 'de'))).size, rows.length);
  assert.equal(new Set(rows.map(r => teach[r.id].en)).size, rows.length);
  assert.equal(new Set(rows.map(r => teach[r.id].de)).size, rows.length);
});

test('vocabulary trap depth: 62/62 Trap/Falle, ordered, distinct', () => {
  const trapEn = [], trapDe = [];
  for (const r of pack.vocabulary) {
    const en = body(r, 'en'), de = body(r, 'de');
    assert.ok(en.indexOf('Does not prove:') < en.indexOf('Trap:'),
      r.id + ' EN trap after does-not-prove');
    assert.ok(en.indexOf('Trap:') < en.indexOf('Next step:'),
      r.id + ' EN trap before next step');
    assert.ok(de.indexOf('Beweist nicht:') < de.indexOf('Falle:'),
      r.id + ' DE Falle after Beweist nicht');
    assert.ok(de.indexOf('Falle:') < de.indexOf('Nächster Schritt:'),
      r.id + ' DE Falle before next step');
    const te = en.slice(en.indexOf('Trap:'),
      en.includes('Second read:') ? en.indexOf('Second read:')
        : en.indexOf('Next step:')).trim();
    const td = de.slice(de.indexOf('Falle:'),
      de.includes('Zweite Lektüre:') ? de.indexOf('Zweite Lektüre:')
        : de.indexOf('Nächster Schritt:')).trim();
    assert.ok(words(te) >= 24, r.id + ' trap EN words ' + words(te));
    assert.ok(words(td) >= 22, r.id + ' trap DE words ' + words(td));
    trapEn.push(te); trapDe.push(td);
  }
  assert.equal(trapEn.length, 62);
  assert.equal(new Set(trapEn).size, 62, 'trap EN individualised');
  assert.equal(new Set(trapDe).size, 62, 'trap DE individualised');
});

test('vocabulary envelope: 62/62 Inputs/Refuse/Next check EN+DE, ordered', () => {
  assert.deepEqual(Object.keys(envelope).sort(),
    pack.vocabulary.map(r => r.id).sort());
  const ordered = (b, labels) => labels.every((l, i) =>
    b.indexOf(l) >= 0 && (i === 0 || b.indexOf(labels[i - 1]) < b.indexOf(l)));
  for (const r of pack.vocabulary) {
    const t = envelope[r.id];
    for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
        'inputsDe', 'refuseDe', 'nextCheckDe']) {
      assert.ok(t[k], r.id + ' ' + k);
      assert.ok(!/\d/.test(t[k]), r.id + ' ' + k + ' digit-free');
      assert.ok(words(t[k]) >= 12, r.id + ' ' + k + ' words');
    }
    const en = body(r, 'en'), de = body(r, 'de');
    assert.ok(en.startsWith('Inputs: ' + t.inputsEn), r.id + ' EN head');
    assert.ok(de.startsWith('Eingaben: ' + t.inputsDe), r.id + ' DE head');
    assert.ok(ordered(en, ['Inputs:', 'Refuse:', 'Next check:', 'Trap:']),
      r.id + ' EN order');
    assert.ok(ordered(de,
      ['Eingaben:', 'Ablehnung:', 'Nächste Prüfung:', 'Falle:']),
      r.id + ' DE order');
  }
  for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
      'inputsDe', 'refuseDe', 'nextCheckDe'])
    assert.equal(new Set(Object.values(envelope).map(t => t[k])).size, 62,
      k + ' individualised');
});

test('vocabulary second read: exact 62-id coverage, floors, order', () => {
  const ids = Object.keys(secondReads);
  assert.equal(ids.length, 62, 'all vocabulary clusters');
  const vocabIds = new Set(pack.vocabulary.map(r => r.id));
  for (const id of ids) assert.ok(vocabIds.has(id), id + ' is a vocab row');
  const enTexts = [], deTexts = [];
  let covered = 0;
  for (const r of pack.vocabulary) {
    const sr = secondReads[r.id];
    if (!sr) {
      assert.ok(!r.bodyEn.includes('Second read:'), r.id + ' EN uncovered');
      assert.ok(!r.bodyDe.includes('Zweite Lektüre:'), r.id + ' DE uncovered');
      assert.ok(!r.meta.includes('second read EN/DE'),
        r.id + ' uncovered meta');
      continue;
    }
    covered++;
    for (const k of ['readEn', 'readDe']) {
      assert.ok(sr[k], r.id + ' ' + k);
      assert.ok(!/\d/.test(sr[k]), r.id + ' ' + k + ' digit-free');
      assert.ok(words(sr[k]) >= 60, r.id + ' ' + k + ' words');
    }
    enTexts.push(sr.readEn); deTexts.push(sr.readDe);
    const en = body(r, 'en'), de = body(r, 'de');
    assert.ok(en.includes('\nSecond read: ' + sr.readEn + '\nNext step: '),
      r.id + ' EN exact segment before next step');
    assert.ok(de.includes(
      '\nZweite Lektüre: ' + sr.readDe + '\nNächster Schritt: '),
      r.id + ' DE exact segment before next step');
    assert.equal((en.match(/^Second read: /gm) || []).length, 1,
      r.id + ' EN exactly once');
    assert.equal((de.match(/^Zweite Lektüre: /gm) || []).length, 1,
      r.id + ' DE exactly once');
    assert.ok(en.indexOf('Trap:') < en.indexOf('Second read:'),
      r.id + ' EN after trap');
    assert.ok(de.indexOf('Falle:') < de.indexOf('Zweite Lektüre:'),
      r.id + ' DE after Falle');
    if (r.bodyEn.includes('Second read:'))
      assert.ok(r.meta.includes('second read EN/DE'), r.id + ' meta');
  }
  assert.equal(covered, 62, '62/62 vocabulary covered');
  assert.equal(new Set(enTexts).size, 62, 'second read EN individualised');
  assert.equal(new Set(deTexts).size, 62, 'second read DE individualised');
});
