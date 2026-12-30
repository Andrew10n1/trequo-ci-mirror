// Engine teach depth (content/data lane C 2026-12-25): every engine
// card body carries use, a labelled synthetic check, a does-not-prove
// line and a next step, EN+DE; the 5 engine cards no longer share one
// templated body. Engine trap depth (2026-12-26): the 15 engine rows
// were the thinnest trap-less bodies (136-161w EN, Trap/Falle 0/15);
// each now carries an individualised Trap/Falle + guard before its
// next step. Auto-discovered by scripts/run_js_tests.js.
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));
const teach = require(path.join(
  root, 'content/data-depth/engine-teach.json')).teach;
const words = s => s.trim().split(/\s+/).length;

test('engine teach source covers exactly the 15 pack engine ids', () => {
  assert.equal(pack.engineCards.length, 15);
  assert.deepEqual(Object.keys(teach).sort(),
    pack.engineCards.map(a => a.id).sort());
});

test('engine bodies: teach structure EN/DE, synthetic label, route', () => {
  for (const a of pack.engineCards) {
    for (const part of ['Use:', 'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
      'Does not prove:', 'Trap:', 'Next step:'])
      assert.ok(a.bodyEn.includes(part), a.id + ' EN ' + part);
    for (const part of ['Nutzen:',
      'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
      'Beweist nicht:', 'Falle:', 'Nächster Schritt:'])
      assert.ok(a.bodyDe.includes(part), a.id + ' DE ' + part);
    assert.ok(a.bodyEn.indexOf('Trap:') < a.bodyEn.indexOf('Next step:'),
      a.id + ' EN trap before next step');
    assert.ok(a.bodyDe.indexOf('Falle:') <
      a.bodyDe.indexOf('Nächster Schritt:'),
      a.id + ' DE falle before next step');
    assert.ok(a.bodyEn.endsWith(teach[a.id].en), a.id + ' teach EN appended');
    assert.ok(a.bodyDe.endsWith(teach[a.id].de), a.id + ' teach DE appended');
    assert.ok(a.meta.includes('teach depth EN/DE'), a.id + ' meta');
    assert.ok(a.meta.includes('trap depth EN/DE'), a.id + ' trap meta');
    assert.ok(a.route, a.id + ' next route (no dead end)');
  }
  const main = pack.engineCards.filter(
    a => !a.id.endsWith('-checklist') && !a.id.endsWith('-challenge'));
  assert.equal(main.length, 5);
  assert.equal(new Set(main.map(a => a.bodyEn)).size, 5,
    'engine card bodies individualised, not one templated envelope');
  assert.equal(new Set(main.map(a => a.bodyDe)).size, 5,
    'engine card DE bodies individualised');
});

test('engine depth floors: no summary-length engine body remains', () => {
  for (const a of pack.engineCards) {
    assert.ok(words(a.bodyEn) >= 175, a.id + ' EN ' + words(a.bodyEn));
    assert.ok(words(a.bodyDe) >= 155, a.id + ' DE ' + words(a.bodyDe));
    assert.ok(words(teach[a.id].en) >= 140, a.id + ' teach EN');
    assert.ok(words(teach[a.id].de) >= 130, a.id + ' teach DE');
  }
  // Traps individualised: no two engine rows share a trap/falle text.
  const trapEn = pack.engineCards.map(a =>
    a.bodyEn.slice(a.bodyEn.indexOf('Trap:'), a.bodyEn.indexOf('Next step:')));
  const trapDe = pack.engineCards.map(a =>
    a.bodyDe.slice(a.bodyDe.indexOf('Falle:'),
      a.bodyDe.indexOf('Nächster Schritt:')));
  assert.equal(new Set(trapEn).size, 15, 'engine traps individualised');
  assert.equal(new Set(trapDe).size, 15, 'engine fallen individualised');
});

// Engine envelope header (content/data lane D 2026-12-26): the 5 core
// engine cards lacked the Inputs/Refuse/Next check header the 10
// checklist/challenge cards carry. All 15 now run Inputs -> Refuse ->
// Next check -> First explainer -> Use EN+DE, individualised.
test('engine envelope header: 15/15 Inputs/Refuse/Next check EN+DE in order', () => {
  const linesEn = [], linesDe = [];
  for (const a of pack.engineCards) {
    const en = ['Inputs:', 'Refuse:', 'Next check:', 'First explainer:', 'Use:'];
    const de = ['Eingaben:', 'Ablehnung:', 'Nächste Prüfung:',
      'Erster Erklärtext:', 'Nutzen:'];
    for (let i = 0; i < en.length; i++) {
      assert.ok(a.bodyEn.indexOf(en[i]) >= 0, a.id + ' EN ' + en[i]);
      if (i) assert.ok(a.bodyEn.indexOf(en[i - 1]) < a.bodyEn.indexOf(en[i]),
        a.id + ' EN order ' + en[i]);
      assert.ok(a.bodyDe.indexOf(de[i]) >= 0, a.id + ' DE ' + de[i]);
      if (i) assert.ok(a.bodyDe.indexOf(de[i - 1]) < a.bodyDe.indexOf(de[i]),
        a.id + ' DE order ' + de[i]);
    }
    assert.ok(a.meta.includes('envelope header EN/DE'), a.id + ' header meta');
    for (const l of a.bodyEn.split('\n'))
      if (/^(Inputs|Refuse|Next check):/.test(l)) linesEn.push(l);
    for (const l of a.bodyDe.split('\n'))
      if (/^(Eingaben|Ablehnung|Nächste Prüfung):/.test(l)) linesDe.push(l);
  }
  assert.equal(linesEn.length, 45, '15 cards x 3 EN header lines');
  assert.equal(linesDe.length, 45, '15 cards x 3 DE header lines');
  assert.equal(new Set(linesEn).size, 45, 'no two cards share an EN header line');
  assert.equal(new Set(linesDe).size, 45, 'no two cards share a DE header line');
  const core = pack.engineCards.filter(
    a => !a.id.endsWith('-checklist') && !a.id.endsWith('-challenge'));
  assert.equal(core.length, 5);
  for (const a of core)
    for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
      'inputsDe', 'refuseDe', 'nextCheckDe'])
      assert.ok(teach[a.id][k], a.id + ' source header field ' + k);
});

// Engine second-read depth (content/data lane 2026-12-26): no engine
// card carried a labelled Second read:/Zweite Lektüre: line (0/15
// EN, 0/15 DE; only the 5 challenge Inputs lines mentioned one).
// All 15 now carry an individualised protocol (re-read order, rival
// explanation, kill condition) before Use:/Nutzen:, digit-free.
test('engine second read: 15/15 labelled protocol EN+DE before Use', () => {
  const sr = require(path.join(
    root, 'content/data-depth/engine-second-read.json')).secondReads;
  assert.deepEqual(Object.keys(sr).sort(),
    pack.engineCards.map(a => a.id).sort());
  for (const k of ['readEn', 'readDe']) {
    const vals = Object.values(sr).map(t => t[k]);
    assert.equal(new Set(vals).size, 15, k + ' individualised 15/15');
    for (const v of vals) {
      assert.ok(words(v) >= 50, k + ' word floor ' + words(v));
      assert.ok(!/\d/.test(v), k + ' digit-free protocol');
    }
  }
  for (const a of pack.engineCards) {
    assert.ok(a.bodyEn.includes(
      '\nSecond read: ' + sr[a.id].readEn + '\nUse: '), a.id + ' EN segment');
    assert.ok(a.bodyDe.includes(
      '\nZweite Lektüre: ' + sr[a.id].readDe + '\nNutzen: '),
      a.id + ' DE segment');
    assert.equal((a.bodyEn.match(/^Second read: /gm) || []).length, 1,
      a.id + ' EN exactly once');
    assert.equal((a.bodyDe.match(/^Zweite Lektüre: /gm) || []).length, 1,
      a.id + ' DE exactly once');
    assert.ok(a.bodyEn.indexOf('First explainer:') <
      a.bodyEn.indexOf('\nSecond read: '), a.id + ' EN after explainer');
    assert.ok(a.bodyDe.indexOf('Erster Erklärtext:') <
      a.bodyDe.indexOf('\nZweite Lektüre: '), a.id + ' DE after explainer');
    assert.ok(a.meta.includes('second read EN/DE'), a.id + ' meta');
  }
});
