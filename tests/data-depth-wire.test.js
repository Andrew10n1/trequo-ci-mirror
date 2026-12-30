// Wire-all W2: pack counts, EN/DE parity, routes registered, honesty labels.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const path = require('path');
const root = path.join(__dirname, '..');
const pack = require(path.join(root, 'content/data_depth_pack.json'));

test('counts: guided22 unguided7 explainers30 examples26 artefacts19 quiz82 vocab62 engines15', () => {
  assert.equal(pack.guided.length, 22);
  assert.equal(pack.unguided.length, 7);
  assert.equal(pack.explainers.length, 30);
  assert.equal(pack.examples.length, 26);
  assert.equal(pack.artefacts.length, 19);
  assert.equal(pack.quiz.length, 82);
  assert.equal(pack.vocabulary.length, 62);
  assert.equal(pack.engineCards.length, 15);
  // recruitment / radar / uncertainty modules present
  const ids = pack.guided.map(i => i.id);
  for (const id of ['recruitment-funnel', 'visualisation-honesty', 'uncertainty-calibration'])
    assert.ok(ids.includes(id), id);
});

test('ids unique, EN/DE titles+bodies, every item names a next route (no dead ends)', () => {
  const seen = new Set();
  for (const k of ['guided','unguided','explainers','examples','artefacts','quiz','vocabulary','engineCards'])
    for (const i of pack[k]) {
      assert.ok(!seen.has(i.id), 'dup ' + i.id); seen.add(i.id);
      assert.ok(i.titleEn && i.titleDe, 'title parity ' + i.id);
      if (k !== 'quiz') assert.ok(i.bodyEn && i.bodyDe, 'body parity ' + i.id);
      assert.ok(i.route, 'next route named ' + i.id);
    }
});

test('honesty: examples labelled, quiz answers valid, provenance/uncertainty stated', () => {
  for (const e of pack.examples) {
    assert.equal(e.label, 'EXAMPLE_NOT_MEASUREMENT');
    assert.ok(e.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT'));
    assert.ok(e.commitEn && e.commitDe);
  }
  for (const q of pack.quiz) {
    assert.ok(q.answer >= 0 && q.answer < q.optionsEn.length, q.id);
    assert.equal(q.optionsEn.length, q.optionsDe.length, q.id);
    assert.ok(q.whyEn && q.whyDe && q.meta.includes('not response-calibrated'), q.id);
  }
  assert.ok(pack.honesty.en.includes('CHECKED_PERSONAL_USE'));
  assert.ok(pack.honesty.de.includes('EXAMPLE_NOT_MEASUREMENT'));
  for (const e of pack.explainers)
    for (const part of ['Means:', 'Does not prove:', 'Provenance:', 'Refusal:'])
      assert.ok(e.bodyEn.includes(part), e.id + ' ' + part);
});

// Route registration/dispatch/parity denominators: scripts/check_wireall_gates.py;
// exporter honesty block: DataDepthWireTest (Java). Not re-pinned here.

// No-dead-end route allowlist: enforced by tools/build-data-depth.js at regen.

test('v3: challenge checklists resolve first explainer, DE bodies full-length', () => {
  const explainerIds = new Set(pack.explainers.map(i => i.id));
  const challenge = pack.engineCards.filter(i => i.id.endsWith('-challenge'));
  assert.equal(challenge.length, 5);
  for (const c of challenge) {
    const first = c.bodyEn.match(/First explainer: ([a-z0-9-]+)/)[1];
    assert.ok(explainerIds.has(first), c.id + ' -> ' + first);
    assert.ok(c.bodyEn.includes('Refuse:'), c.id);
  }
  for (const k of ['guided','unguided','explainers','examples','artefacts','vocabulary','engineCards'])
    for (const i of pack[k])
      assert.ok(i.bodyDe.length >= 0.55 * i.bodyEn.length,
        i.id + ' DE body summary-only (' + i.bodyDe.length + '/' + i.bodyEn.length + ')');
});

test('worked examples: core-metric arithmetic recomputes, EN/DE steps parity', () => {
  const src = require(path.join(root, 'content/data-depth/lanee-examples.json'));
  assert.equal(src.count, src.examples.length);
  const byId = Object.fromEntries(src.examples.map(e => [e.id, e]));
  const close = (id, want) => assert.ok(Math.abs(byId[id].result - want) < 1e-9, id);
  close('we-xa-sum', byId['we-xa-sum'].inputs.keyPassShotXg.reduce((a, b) => a + b, 0));
  close('we-progression-share', 18 / 60);
  close('we-xt-delta', 0.09 - 0.02);
  close('we-xpass-gap', 100 * (410 - 390) / 500);
  close('we-sequences-share', 12 / 40);
  close('we-set-piece-rate', 1.8 / 30);
  for (const e of src.examples) {
    assert.equal(e.label, 'EXAMPLE_NOT_MEASUREMENT', e.id);
    assert.equal(e.steps.en.length, e.steps.de.length, e.id + ' step parity');
    assert.ok(e.falsifier.en && e.falsifier.de, e.id + ' falsifier parity');
    assert.ok(pack.examples.some(i => i.id === e.id), e.id + ' in pack');
  }
});

test('quiz answer positions balanced (no position-only answering)', () => {
  const dist = [0, 0, 0];
  for (const q of pack.quiz) dist[q.answer]++;
  // 82 items / 3 positions: each position must carry a real share.
  for (const n of dist) assert.ok(n >= 20 && n <= 35, 'dist ' + dist.join('/'));
});

test('quiz option length does not answer the item (EN+DE)', () => {
  for (const lang of ['optionsEn', 'optionsDe']) {
    let longest = 0, shortest = 0;
    for (const q of pack.quiz) {
      const lens = q[lang].map(o => o.trim().split(/\s+/).length);
      const c = lens[q.answer];
      if (c === Math.max(...lens) && lens.filter(l => l === c).length === 1) longest++;
      if (c === Math.min(...lens) && lens.filter(l => l === c).length === 1) shortest++;
      for (const [i, o] of q[lang].entries())
        assert.ok(o.trim().split(/\s+/).length >= 2 || o.trim().length >= 8 || /\d/.test(o),
          q.id + ' ' + lang + ' option ' + i + ' one-word: ' + o);
    }
    const n = pack.quiz.length;
    assert.ok(longest <= 0.45 * n, lang + ' correct uniquely longest ' + longest + '/' + n);
    assert.ok(shortest <= 0.45 * n, lang + ' correct uniquely shortest ' + shortest + '/' + n);
    assert.ok(longest >= 0.15 * n, lang + ' correct longest underrepresented ' + longest + '/' + n);
    assert.ok(shortest >= 0.15 * n, lang + ' correct shortest underrepresented ' + shortest + '/' + n);
  }
});

test('depth slice: laneE guided teach EN/DE, unguided refusal-first steps', () => {
  const src = require(path.join(root, 'content/data-depth/lanee-curriculum.json'));
  const words = s => s.trim().split(/\s+/).length;
  for (const m of src.guidedModules) {
    assert.ok(m.teach && m.teach.en && m.teach.de, 'teach parity ' + m.id);
    for (const part of ['Do:', 'Why:', 'Does not prove:', 'Pitfall:', 'Commit before reveal:'])
      assert.ok(m.teach.en.includes(part), m.id + ' ' + part);
    for (const part of ['Tun:', 'Warum:', 'Beweist nicht:', 'Falle:', 'Vor der Auflösung festlegen:'])
      assert.ok(m.teach.de.includes(part), m.id + ' de ' + part);
    assert.ok(m.teach.en.includes('EXAMPLE_NOT_MEASUREMENT'), m.id + ' synthetic label en');
    assert.ok(m.teach.de.includes('EXAMPLE_NOT_MEASUREMENT'), m.id + ' synthetic label de');
    const row = pack.guided.find(i => i.id === m.id);
    assert.ok(row && words(row.bodyEn) >= 200, m.id + ' guided body depth en');
    assert.ok(words(row.bodyDe) >= 180, m.id + ' guided body depth de');
  }
  for (const p of src.unguidedProtocols) {
    assert.equal(p.steps.en.length, p.steps.de.length, p.id + ' step parity');
    assert.ok(p.steps.en.length >= 10, p.id + ' protocol depth');
    const row = pack.unguided.find(i => i.id === p.id);
    assert.ok(row && words(row.bodyEn) >= 120 && words(row.bodyDe) >= 110, p.id + ' unguided depth');
  }
  // No guided body back at summary length (pre-slice min was 38 words).
  for (const g of pack.guided) assert.ok(words(g.bodyEn) >= 80, g.id + ' guided floor');
});

test('depth slice 2: laneC guided teach EN/DE at laneE depth', () => {
  const src = require(path.join(root, 'content/data-depth/lanec-curriculum.json'));
  const words = s => s.trim().split(/\s+/).length;
  assert.equal(src.modules.length, 8);
  for (const m of src.modules) {
    assert.ok(m.teach && m.teach.en && m.teach.de, 'teach parity ' + m.id);
    for (const part of ['Do:', 'Why:', 'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
        'Does not prove:', 'Pitfall:', 'Commit before reveal:'])
      assert.ok(m.teach.en.includes(part), m.id + ' ' + part);
    for (const part of ['Tun:', 'Warum:', 'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
        'Beweist nicht:', 'Falle:', 'Vor der Auflösung festlegen:'])
      assert.ok(m.teach.de.includes(part), m.id + ' de ' + part);
    const row = pack.guided.find(i => i.id === m.id);
    assert.ok(row && words(row.bodyEn) >= 240, m.id + ' guided body depth en ' + words(row.bodyEn));
    assert.ok(words(row.bodyDe) >= 220, m.id + ' guided body depth de ' + words(row.bodyDe));
    assert.ok(row.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT'), m.id + ' label en in pack');
    assert.ok(row.bodyDe.includes('EXAMPLE_NOT_MEASUREMENT'), m.id + ' label de in pack');
    assert.ok(row.meta.includes('teach depth EN/DE'), m.id + ' meta');
    assert.ok(row.route, m.id + ' next route (no dead end)');
  }
  // Guided median now at explainer depth, not summary depth.
  const lens = pack.guided.map(g => words(g.bodyEn)).sort((a, b) => a - b);
  assert.ok(lens[11] >= 200, 'guided median ' + lens[11]);
});

test('depth slice 3: checklist v2/v3 guided+unguided teach EN/DE, no thin bodies left', () => {
  const words = s => s.trim().split(/\s+/).length;
  let rows = 0;
  for (const f of ['checklist-v2.json', 'checklist-v3.json']) {
    const src = require(path.join(root, 'content/data-depth/' + f));
    for (const k of ['guided', 'unguided']) for (const m of src[k]) {
      rows++;
      assert.ok(m.teach && m.teach.en && m.teach.de, 'teach parity ' + m.id);
      for (const part of ['Do:', 'Why:', 'Synthetic check (EXAMPLE_NOT_MEASUREMENT):',
          'Does not prove:', 'Pitfall:', 'Commit before reveal:'])
        assert.ok(m.teach.en.includes(part), m.id + ' ' + part);
      for (const part of ['Tun:', 'Warum:', 'Synthetische Prüfung (EXAMPLE_NOT_MEASUREMENT):',
          'Beweist nicht:', 'Falle:', 'Vor der Auflösung festlegen:'])
        assert.ok(m.teach.de.includes(part), m.id + ' de ' + part);
      const row = pack[k].find(i => i.id === m.id);
      assert.ok(row && !('teach' in row), m.id + ' teach stripped from shipped row');
      assert.ok(words(row.bodyEn) >= 220, m.id + ' body depth en ' + words(row.bodyEn));
      assert.ok(words(row.bodyDe) >= 200, m.id + ' body depth de ' + words(row.bodyDe));
      assert.ok(row.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT'), m.id + ' label en in pack');
      assert.ok(row.bodyDe.includes('EXAMPLE_NOT_MEASUREMENT'), m.id + ' label de in pack');
      assert.ok(row.meta.includes('teach depth EN/DE'), m.id + ' meta');
      assert.ok(row.route, m.id + ' next route (no dead end)');
    }
  }
  assert.equal(rows, 12);
  // No guided/unguided body back at summary length (pre-slice minima were
  // guided 96w / unguided 58w EN; laneE unguided floor is now the minimum).
  for (const g of pack.guided) assert.ok(words(g.bodyEn) >= 200, g.id + ' guided floor');
  for (const u of pack.unguided) assert.ok(words(u.bodyEn) >= 120, u.id + ' unguided floor');
  const lens = pack.guided.map(g => words(g.bodyEn)).sort((a, b) => a - b);
  assert.ok(lens[0] >= 200, 'guided min ' + lens[0]);
});
