// Legacy depth + German parity gate (2026-12-25, gaps 5-6;
// misconceptions + masterclasses DE landed 2026-12-26, gap 6 closed).
// Source tier only: lesson-improvements sidecar + masterclass/misconception
// content. Shipped curriculum asset picks the sidecar up on exporter regen;
// no device/render claim is made here.
const test = require('node:test'); const assert = require('node:assert');
const read = p => require('../' + p);
const imp = read('content/lesson-improvements.json').lessons;

// Thinnest English legacy lessons thickened 2026-12-25 (6 each l2/l3/l4).
// German-critique revision lessons (l2-7, l2-8, l2-15, l3-18, l3-19,
// l3-23, l3-26, l3-39, l3-40, l4-176) are deliberately not in this list:
// their critique/apply layer is German and belongs to the German lane.
const THICKENED = [
  'l2-27', 'l2-26', 'l2-2', 'l2-4', 'l2-16', 'l2-9',
  'l3-22', 'l3-38', 'l3-25', 'l3-21', 'l3-33', 'l3-37',
  'l4-175', 'l4-170', 'l4-163', 'l4-171', 'l4-164', 'l4-167',
];

test('legacy depth: 18 thinnest lessons carry worked example, common error, practice task', () => {
  for (const id of THICKENED) {
    const entry = imp[id];
    assert.ok(entry, id + ' missing lesson-improvements entry');
    const critique = entry.fields.critique || [];
    const worked = critique.filter(c => Array.isArray(c) && /^Worked example:/.test(c[0]));
    assert.equal(worked.length, 1, id + ' worked-example critique count');
    assert.match(worked[0][1], /Common error:/, id + ' common error named');
    assert.ok(worked[0][1].length >= 400, id + ' worked example too thin: ' + worked[0][1].length);
    const apply = entry.fields.apply || [];
    const practice = apply.filter(s => /^Practice task:/.test(s));
    assert.equal(practice.length, 1, id + ' practice-task apply count');
    assert.ok(practice[0].length >= 150, id + ' practice task too thin: ' + practice[0].length);
    assert.ok(entry.changed.includes('critique') && entry.changed.includes('apply'), id + ' changed list');
  }
});

test('masterclasses DE present: 4 modules x 5 stages, full field parity, no English leaks', () => {
  const mc = read('content/masterclasses.json');
  assert.equal(mc.modules.length, 4);
  assert.deepEqual(mc.modules.map(m => m.stages.length), [5, 5, 5, 5]);
  const ts = mc.translationStatus;
  assert.ok(ts, 'translationStatus missing');
  assert.equal(ts.sourceLanguage, 'en');
  assert.equal(ts.de.status, 'present');
  assert.equal(ts.de.owner, 'german-lane');
  assert.deepEqual(ts.de.counts, { modules: 4, stagesPerModule: [5, 5, 5, 5] });
  const english = /\b(the|with|without|your|you|should|would|could|through|between|because|however|therefore|instead|whether|either|neither|another|always|never|often|sometimes)\b/i;
  const numbers = t => (String(t).match(/\d+(?:[.,]\d+)?/g) || [])
    .map(n => n.replace(',', '.'));
  // Every learner-facing EN leaf must have a German counterpart: present,
  // same array shape, not identical (pure-number/score leaves excepted),
  // no English function words, no spaced hyphens, numbers preserved
  // modulo decimal commas and score colons.
  function pair(en, de, path) {
    if (Array.isArray(en)) {
      assert.ok(Array.isArray(de), path + ' de not an array');
      assert.equal(de.length, en.length, path + ' de length');
      en.forEach((v, i) => pair(v, de[i], path + '[' + i + ']'));
      return;
    }
    assert.equal(typeof de, 'string', path + ' de missing');
    assert.ok(de.trim() !== '', path + ' de blank');
    if (!/^[\d\s/:.,xX+\-–()]*$/.test(en)) {
      assert.notEqual(de, en, path + ' de identical to en');
    }
    assert.ok(!english.test(de), path + ' English leak: ' + de);
    assert.ok(!/ - /.test(de), path + ' spaced hyphen: ' + de);
    assert.deepEqual(numbers(de), numbers(en), path + ' numbers changed: ' + en + ' -> ' + de);
  }
  for (const f of ['title', 'honesty', 'licence', 'learningLoop']) {
    pair(mc[f], mc[f + 'De'], f);
  }
  assert.match(mc.honestyDe, /hypothetisch/i, 'root honesty label not German');
  for (const m of mc.modules) {
    assert.ok(m.de, m.id + ' de object missing');
    for (const f of ['kicker', 'title', 'standfirst', 'competency', 'evidence', 'fading']) {
      pair(m[f], m.de[f], m.id + '.' + f);
    }
    pair(m.coachKPrompts, m.de.coachKPrompts, m.id + '.coachKPrompts');
    m.rubric.forEach((r, i) => {
      pair(r.label, m.de.rubric[i].label, m.id + '.rubric[' + i + '].label');
      pair(r.observable, m.de.rubric[i].observable, m.id + '.rubric[' + i + '].observable');
    });
    m.stages.forEach((st, i) => {
      const d = m.de.stages[i];
      assert.ok(d, st.id + ' de stage missing');
      pair(st.title, d.title, st.id + '.title');
      pair(st.headline, d.headline, st.id + '.headline');
      pair(st.visual.caption, d.visual.caption, st.id + '.visual.caption');
      pair(st.visual.honesty, d.visual.honesty, st.id + '.visual.honesty');
      assert.match(d.visual.honesty, /hypothetisch/i, st.id + ' honesty label not German');
      const labels = st.visual.anim.entities.filter(e => e.type === 'label').map(e => e.text);
      pair(labels, d.visual.labelTexts, st.id + '.visual.labelTexts');
      pair(st.cues, d.cues, st.id + '.cues');
      pair(st.decide.question, d.decide.question, st.id + '.decide.question');
      st.decide.options.forEach((o, j) => {
        pair(o.text, d.decide.options[j].text, st.id + '.option[' + j + '].text');
        pair(o.why, d.decide.options[j].why, st.id + '.option[' + j + '].why');
      });
      pair(st.reveal, d.reveal, st.id + '.reveal');
      pair(st.coachCue, d.coachCue, st.id + '.coachCue');
    });
    m.workedExamples.forEach((w, i) => {
      const d = m.de.workedExamples[i];
      assert.ok(d, w.id + ' de worked example missing');
      pair(w.title, d.title, w.id + '.title');
      pair(w.match.label, d.match.label, w.id + '.match.label');
      pair(w.match.scoreAtFreeze, d.match.scoreAtFreeze, w.id + '.match.scoreAtFreeze');
      pair(w.source, d.source, w.id + '.source');
      assert.ok(d.source.includes('StatsBomb Public Data User Agreement'),
        w.id + ' de source must name the StatsBomb Public Data User Agreement');
      pair(w.eventFacts, d.eventFacts, w.id + '.eventFacts');
      pair(w.inference, d.inference, w.id + '.inference');
      w.metrics.forEach((x, j) => {
        pair(x.label, d.metrics[j].label, w.id + '.metrics[' + j + '].label');
        pair(x.value, d.metrics[j].value, w.id + '.metrics[' + j + '].value');
        pair(x.definition, d.metrics[j].definition, w.id + '.metrics[' + j + '].definition');
      });
      pair(w.commit.question, d.commit.question, w.id + '.commit.question');
      w.commit.options.forEach((o, j) => {
        pair(o.text, d.commit.options[j].text, w.id + '.option[' + j + '].text');
        pair(o.why, d.commit.options[j].why, w.id + '.option[' + j + '].why');
      });
      pair(w.answer, d.answer, w.id + '.answer');
    });
    m.soloTasks.forEach((t, i) => {
      const d = m.de.soloTasks[i];
      assert.ok(d, t.id + ' de solo task missing');
      pair(t.title, d.title, t.id + '.title');
      pair(t.brief, d.brief, t.id + '.brief');
      pair(t.hints, d.hints, t.id + '.hints');
      pair(t.criteria, d.criteria, t.id + '.criteria');
    });
  }
});

test('misconceptions DE present: 32 entries, full field parity, no English leaks', () => {
  const mis = read('content/misconceptions.json');
  assert.equal(mis.misconceptions.length, 32);
  const ts = mis.translationStatus;
  assert.ok(ts, 'translationStatus missing');
  assert.equal(ts.sourceLanguage, 'en');
  assert.equal(ts.de.status, 'present');
  assert.equal(ts.de.owner, 'german-lane');
  assert.deepEqual(ts.de.counts, { misconceptions: 32 });
  assert.ok(mis.titleDe && mis.titleDe !== mis.title, 'titleDe missing or untranslated');
  assert.ok(mis.noteDe && mis.noteDe !== mis.note, 'noteDe missing or untranslated');
  const fields = ['misconception', 'diagnosticItem', 'diagnosticWrongAnswer',
    'correctAccount', 'counterexample', 'principle', 'retrievalSet',
    'transferItem', 'counterexampleLabel', 'counterexampleNextStep'];
  const english = /\b(the|with|without|your|you|should|would|could|through|between|because|however|therefore|instead|whether|either|neither|another|always|never|often|sometimes)\b/i;
  for (const m of mis.misconceptions) {
    assert.ok(m.de, m.id + ' de object missing');
    for (const f of fields) {
      const de = m.de[f];
      assert.ok(de !== undefined && de !== '', m.id + '.' + f + ' de missing');
      assert.notDeepEqual(de, m[f], m.id + '.' + f + ' de identical to en');
      const leaves = Array.isArray(de) ? de : [de];
      if (Array.isArray(de)) assert.equal(de.length, m[f].length, m.id + '.' + f + ' length');
      for (const leaf of leaves) {
        assert.ok(!english.test(leaf), m.id + '.' + f + ' English leak: ' + leaf);
        assert.ok(!/ - /.test(leaf), m.id + '.' + f + ' spaced hyphen: ' + leaf);
      }
    }
    // Honesty label must match the entry status in German too.
    if (m.counterexampleStatus === 'verified') assert.match(m.de.counterexampleLabel, /geprüft/);
    if (m.counterexampleStatus === 'illustrative') assert.match(m.de.counterexampleLabel, /illustrativ/);
    if (m.counterexampleStatus === 'unverified') assert.match(m.de.counterexampleLabel, /ungeprüft/);
  }
});
