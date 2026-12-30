// Quiz teach depth (content/data lane 2026-12-26): every data-depth
// quiz row (route datadepth) carries Trap / Synthetic check / Next
// step, EN+DE, appended to whyEn/whyDe by tools/build-data-depth.js
// from content/data-depth/quiz-teach.json. Reveal text is
// reconstructed so the guard passes both before the integrator's
// pack regeneration (short why only) and after it (teach appended).
// Specialist slice (2026-12-26b): the 42 licencepath rows carry the
// same structure from content/data-depth/specialist-quiz-teach.json,
// so all 82 quiz reveals end trap -> synthetic check -> next step.
// Does-not-prove slice (lane D 2026-12-26): quiz was the last pack
// section without a labelled Does not prove/Beweist nicht (0/82;
// other sections 181/181). All 82 reveals now run trap -> synthetic
// check -> does-not-prove -> next step, EN+DE, individualised.
// Auto-discovered by scripts/run_js_tests.js (tests/**/*.test.js).
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));
const teach = require(path.join(
  root, 'content/data-depth/quiz-teach.json')).teach;
const words = s => s.trim().split(/\s+/).length;
const dataQuiz = pack.quiz.filter(r => r.route === 'datadepth');

function why(row, lang) {
  const base = lang === 'en' ? row.whyEn : row.whyDe;
  return base.endsWith(teach[row.id][lang])
    ? base : base + '\n' + teach[row.id][lang];
}

test('quiz teach source covers exactly the 40 datadepth quiz ids', () => {
  assert.equal(pack.quiz.length, 82);
  assert.equal(dataQuiz.length, 40);
  assert.deepEqual(Object.keys(teach).sort(),
    dataQuiz.map(r => r.id).sort());
});

test('quiz reveal: teach structure EN/DE, synthetic label, route', () => {
  for (const r of dataQuiz) {
    const en = why(r, 'en'), de = why(r, 'de');
    for (const part of ['Trap:',
        'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
        'Does not prove:', 'Next step:'])
      assert.ok(en.includes(part), r.id + ' EN ' + part);
    for (const part of ['Falle:',
        'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
        'Beweist nicht:', 'Nächster Schritt:'])
      assert.ok(de.includes(part), r.id + ' DE ' + part);
    assert.ok(en.indexOf('Trap:') < en.indexOf('Does not prove:')
      && en.indexOf('Does not prove:') < en.indexOf('Next step:'),
      r.id + ' EN trap/does-not-prove before next step');
    assert.ok(de.indexOf('Falle:') < de.indexOf('Beweist nicht:')
      && de.indexOf('Beweist nicht:') < de.indexOf('Nächster Schritt:'),
      r.id + ' DE Falle/Beweist-nicht before next step');
    assert.ok(en.endsWith(teach[r.id].en), r.id + ' teach EN appended');
    assert.ok(de.endsWith(teach[r.id].de), r.id + ' teach DE appended');
    assert.ok(r.route, r.id + ' next route (no dead end)');
    // After pack regeneration the builder also stamps the meta.
    if (r.whyEn.endsWith(teach[r.id].en))
      assert.ok(r.meta.includes('does-not-prove depth EN/DE'), r.id + ' meta');
  }
});

test('quiz depth floors: no 3-11 word reveal remains', () => {
  for (const r of dataQuiz) {
    assert.ok(words(why(r, 'en')) >= 50, r.id + ' EN ' + words(why(r, 'en')));
    assert.ok(words(why(r, 'de')) >= 48, r.id + ' DE ' + words(why(r, 'de')));
    assert.ok(words(teach[r.id].en) >= 45, r.id + ' teach EN');
    assert.ok(words(teach[r.id].de) >= 44, r.id + ' teach DE');
    assert.ok(teach[r.id].de.length >= 0.65 * teach[r.id].en.length,
      r.id + ' DE teach summary-only');
  }
  // Individualised teach: no two reveal texts share a text, EN or DE.
  assert.equal(new Set(dataQuiz.map(r => why(r, 'en'))).size,
    dataQuiz.length);
  assert.equal(new Set(dataQuiz.map(r => why(r, 'de'))).size,
    dataQuiz.length);
  assert.equal(new Set(dataQuiz.map(r => teach[r.id].en)).size,
    dataQuiz.length);
  assert.equal(new Set(dataQuiz.map(r => teach[r.id].de)).size,
    dataQuiz.length);
});

const specTeach = require(path.join(
  root, 'content/data-depth/specialist-quiz-teach.json')).teach;
const specQuiz = pack.quiz.filter(r => r.route === 'licencepath');

function specWhy(row, lang) {
  const base = lang === 'en' ? row.whyEn : row.whyDe;
  return base.endsWith(specTeach[row.id][lang])
    ? base : base + '\n' + specTeach[row.id][lang];
}

test('specialist teach source covers exactly the 42 licencepath ids', () => {
  assert.equal(specQuiz.length, 42);
  assert.deepEqual(Object.keys(specTeach).sort(),
    specQuiz.map(r => r.id).sort());
});

test('specialist reveal: trap/check/next-step EN/DE, order, route', () => {
  for (const r of specQuiz) {
    const en = specWhy(r, 'en'), de = specWhy(r, 'de');
    for (const part of ['Trap:',
        'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
        'Does not prove:', 'Next step:'])
      assert.ok(en.includes(part), r.id + ' EN ' + part);
    for (const part of ['Falle:',
        'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
        'Beweist nicht:', 'Nächster Schritt:'])
      assert.ok(de.includes(part), r.id + ' DE ' + part);
    assert.ok(en.indexOf('Trap:') < en.indexOf('Does not prove:')
      && en.indexOf('Does not prove:') < en.indexOf('Next step:'),
      r.id + ' EN trap/does-not-prove before next step');
    assert.ok(de.indexOf('Falle:') < de.indexOf('Beweist nicht:')
      && de.indexOf('Beweist nicht:') < de.indexOf('Nächster Schritt:'),
      r.id + ' DE Falle/Beweist-nicht before next step');
    assert.ok(en.endsWith(specTeach[r.id].en), r.id + ' teach EN appended');
    assert.ok(de.endsWith(specTeach[r.id].de), r.id + ' teach DE appended');
    assert.ok(r.route, r.id + ' next route (no dead end)');
    if (r.whyEn.endsWith(specTeach[r.id].en))
      assert.ok(r.meta.includes('does-not-prove depth EN/DE'),
        r.id + ' meta');
  }
});

test('specialist depth floors: no explanation-only reveal remains', () => {
  for (const r of specQuiz) {
    assert.ok(words(specWhy(r, 'en')) >= 60, r.id + ' EN');
    assert.ok(words(specWhy(r, 'de')) >= 54, r.id + ' DE');
    assert.ok(words(specTeach[r.id].en) >= 44, r.id + ' teach EN');
    assert.ok(words(specTeach[r.id].de) >= 41, r.id + ' teach DE');
    assert.ok(specTeach[r.id].de.length >= 0.65 * specTeach[r.id].en.length,
      r.id + ' DE teach summary-only');
  }
  assert.equal(new Set(specQuiz.map(r => specWhy(r, 'en'))).size,
    specQuiz.length);
  assert.equal(new Set(specQuiz.map(r => specWhy(r, 'de'))).size,
    specQuiz.length);
  assert.equal(new Set(specQuiz.map(r => specTeach[r.id].en)).size,
    specQuiz.length);
  assert.equal(new Set(specQuiz.map(r => specTeach[r.id].de)).size,
    specQuiz.length);
});

test('quiz does-not-prove completeness: 82/82, pack sections 263/263', () => {
  assert.equal(pack.quiz.length, 82);
  for (const r of pack.quiz) {
    assert.ok(r.whyEn.includes('Does not prove:'), r.id + ' EN');
    assert.ok(r.whyDe.includes('Beweist nicht:'), r.id + ' DE');
    assert.ok(r.meta.includes('does-not-prove depth EN/DE'),
      r.id + ' meta');
  }
  // Every pack section now carries does-not-prove EN+DE: guided 22 +
  // unguided 7 + explainers 30 + examples 26 + artefacts 19 + quiz 82
  // + vocabulary 62 + engineCards 15 = 263 rows.
  const sections = ['guided', 'unguided', 'explainers', 'examples',
    'artefacts', 'vocabulary', 'engineCards'];
  let total = pack.quiz.length;
  for (const k of sections) {
    total += pack[k].length;
    for (const r of pack[k]) {
      assert.ok(r.bodyEn.includes('Does not prove:'), k + ' ' + r.id);
      assert.ok(r.bodyDe.includes('Beweist nicht:'), k + ' ' + r.id);
    }
  }
  assert.equal(total, 263);
  // Individualised does-not-prove sentences: no shared text, EN or DE.
  const seg = (t, a, b) => t.slice(t.indexOf(a), t.indexOf(b));
  assert.equal(new Set(pack.quiz.map(r =>
    seg(r.whyEn, 'Does not prove:', 'Next step:'))).size, 82);
  assert.equal(new Set(pack.quiz.map(r =>
    seg(r.whyDe, 'Beweist nicht:', 'Nächster Schritt:'))).size, 82);
});

// Quiz envelope header (lane D 2026-12-26): quiz was the last pack
// section without an Inputs/Refuse/Next-check header (0/82; guided
// 22, unguided 7, explainers 30, examples 26, artefacts 19,
// vocabulary 62, engineCards 15 already full). Header is
// reconstructed so the guard passes before and after pack regen.
const envelope = require(path.join(
  root, 'content/data-depth/quiz-envelope.json')).envelope;

function headed(row, lang) {
  const t = envelope[row.id];
  const head = lang === 'en'
    ? 'Inputs: ' + t.inputsEn + '\nRefuse: ' + t.refuseEn
      + '\nNext check: ' + t.nextCheckEn + '\n'
    : 'Eingaben: ' + t.inputsDe + '\nAblehnung: ' + t.refuseDe
      + '\nNächste Prüfung: ' + t.nextCheckDe + '\n';
  const base = lang === 'en' ? row.whyEn : row.whyDe;
  return base.startsWith(head) ? base : head + base;
}

test('quiz envelope: exact 82-id coverage, digit-free, floors', () => {
  assert.deepEqual(Object.keys(envelope).sort(),
    pack.quiz.map(r => r.id).sort());
  for (const k of ['inputsEn', 'refuseEn', 'nextCheckEn',
      'inputsDe', 'refuseDe', 'nextCheckDe']) {
    // Individualised: no two rows share a header field.
    assert.equal(new Set(pack.quiz.map(r => envelope[r.id][k])).size,
      82, k + ' uniqueness');
    for (const r of pack.quiz) {
      assert.ok(words(envelope[r.id][k]) >= 12, r.id + ' ' + k);
      assert.ok(!/\d/.test(envelope[r.id][k]),
        r.id + ' ' + k + ' digit-free');
    }
  }
});

test('quiz envelope: header first, ordered before Trap/Falle EN/DE', () => {
  for (const r of pack.quiz) {
    const en = headed(r, 'en'), de = headed(r, 'de');
    assert.ok(en.startsWith('Inputs: '), r.id + ' EN header first');
    assert.ok(de.startsWith('Eingaben: '), r.id + ' DE header first');
    const ord = (body, labels) => labels.every((l, i) =>
      body.indexOf(l) >= 0
      && (i === 0 || body.indexOf(labels[i - 1]) < body.indexOf(l)));
    assert.ok(ord(en, ['Inputs:', 'Refuse:', 'Next check:', 'Trap:',
      'Does not prove:', 'Next step:']), r.id + ' EN order');
    assert.ok(ord(de, ['Eingaben:', 'Ablehnung:', 'Nächste Prüfung:',
      'Falle:', 'Beweist nicht:', 'Nächster Schritt:']),
      r.id + ' DE order');
    assert.ok(words(en) >= 125, r.id + ' EN why floor');
    assert.ok(words(de) >= 118, r.id + ' DE why floor');
    if (r.whyEn.startsWith('Inputs: '))
      assert.ok(r.meta.includes('envelope header EN/DE'), r.id + ' meta');
  }
});

// Quiz second-read + integrity (quiz second-read lane 2026-12-27):
// quiz was the last pack section without a Second read/Zweite
// Lektüre segment (0/82; pack-wide 181/263). All 82 reveals now run
// envelope -> core -> Trap -> synthetic check -> Does not prove ->
// Second read -> Next step, EN+DE, from quiz-second-read.json
// (reconstructed like the teach body so the guard passes before and
// after pack regeneration). The same audit found answer slots in
// runs of nine and the longest option correct 52/82; placement is
// now run-capped in the builder and weak/joke distractors were
// replaced with plausible rivals, so both cues are pinned here.
const secondReads = require(path.join(
  root, 'content/data-depth/quiz-second-read.json')).secondReads;

function fullWhy(row, lang) {
  const t = secondReads[row.id];
  const label = lang === 'en' ? 'Second read: ' + t.readEn
    : 'Zweite Lektüre: ' + t.readDe;
  const base = lang === 'en' ? row.whyEn : row.whyDe;
  if (base.includes(label)) return base;
  return lang === 'en'
    ? base.replace(' Next step: ', '\n' + label + '\nNext step: ')
    : base.replace(' Nächster Schritt: ',
        '\n' + label + '\nNächster Schritt: ');
}

test('quiz second read: exact 82-id coverage, floors, uniqueness', () => {
  assert.deepEqual(Object.keys(secondReads).sort(),
    pack.quiz.map(r => r.id).sort());
  for (const r of pack.quiz) {
    const t = secondReads[r.id];
    assert.ok(words(t.readEn) >= 50, r.id + ' EN ' + words(t.readEn));
    assert.ok(words(t.readDe) >= 48, r.id + ' DE ' + words(t.readDe));
    assert.ok(t.readDe.length >= 0.65 * t.readEn.length,
      r.id + ' DE summary-only');
    assert.ok(!/\d/.test(t.readEn) && !/\d/.test(t.readDe),
      r.id + ' digit-free');
  }
  assert.equal(new Set(pack.quiz.map(r => secondReads[r.id].readEn)).size,
    82, 'EN second reads individualised');
  assert.equal(new Set(pack.quiz.map(r => secondReads[r.id].readDe)).size,
    82, 'DE second reads individualised');
});

test('quiz second read: ordered before next step, pack 263/263', () => {
  for (const r of pack.quiz) {
    const en = fullWhy(r, 'en'), de = fullWhy(r, 'de');
    const ord = (body, labels) => labels.every((l, i) =>
      body.indexOf(l) >= 0
      && (i === 0 || body.indexOf(labels[i - 1]) < body.indexOf(l)));
    assert.ok(ord(en, ['Trap:', 'Does not prove:', 'Second read:',
      'Next step:']), r.id + ' EN order');
    assert.ok(ord(de, ['Falle:', 'Beweist nicht:', 'Zweite Lektüre:',
      'Nächster Schritt:']), r.id + ' DE order');
    assert.equal((en.match(/^Second read: /gm) || []).length, 1, r.id);
    assert.equal((de.match(/^Zweite Lektüre: /gm) || []).length, 1, r.id);
    if (r.whyEn.includes('Second read: '))
      assert.ok(r.meta.includes('second read EN/DE'), r.id + ' meta');
  }
});

test('quiz integrity: answer valid, EN/DE parity, no dead end', () => {
  const stems = new Set();
  for (const r of pack.quiz) {
    assert.equal(r.optionsEn.length, 3, r.id + ' EN options');
    assert.equal(r.optionsDe.length, 3, r.id + ' DE options');
    assert.ok(Number.isInteger(r.answer)
      && r.answer >= 0 && r.answer < 3, r.id + ' answer in range');
    assert.equal(new Set(r.optionsEn).size, 3, r.id + ' EN dup option');
    assert.equal(new Set(r.optionsDe).size, 3, r.id + ' DE dup option');
    assert.ok(r.titleEn.trim() && r.titleDe.trim(), r.id + ' stems');
    assert.ok(!stems.has(r.titleEn), r.id + ' duplicate stem');
    stems.add(r.titleEn);
    assert.ok(r.route, r.id + ' next route (no dead end)');
    assert.ok(words(r.whyEn) >= 125, r.id + ' EN why floor');
    assert.ok(words(r.whyDe) >= 118, r.id + ' DE why floor');
  }
});

test('quiz integrity: no answer-slot run, balance, length cue capped', () => {
  const slots = pack.quiz.map(r => r.answer);
  for (let i = 2; i < slots.length; i++)
    assert.ok(!(slots[i] === slots[i - 1] && slots[i] === slots[i - 2]),
      'answer slot run at ' + i);
  for (const pos of [0, 1, 2]) {
    const n = slots.filter(s => s === pos).length;
    assert.ok(n >= 17 && n <= 32, 'slot ' + pos + ' count ' + n + '/82');
  }
  // Longest-option cue: was 52/82 EN and 54/82 DE before the
  // distractor repair (42 EN / 45 DE after);
  // ratchet ceiling only moves down as rivals are strengthened.
  for (const key of ['optionsEn', 'optionsDe']) {
    const longest = pack.quiz.filter(r =>
      r[key].indexOf(r[key].reduce((a, b) =>
        b.length > a.length ? b : a)) === r.answer).length;
    assert.ok(longest <= 45, key + ' longest-is-answer ' + longest + '/82');
  }
});
