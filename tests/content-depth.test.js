// Content-depth pack gate (2026-12-24): specialist depth, worked examples,
// glossary misconceptions, quiz balance. Source tier; no device claim.
const test = require('node:test'); const assert = require('node:assert');
const read = p => require('../' + p);
const lic = read('content/licence-pathway.json');
const glo = read('content/glossary.json');
const pack = read('content/data_depth_pack.json');
const lessons = new Set(read('content/lessons.json').lessons.map(l => l.id));

test('specialist tracks balanced: 8/8/8/8/8/8 = 48, chains end in artefact', () => {
  const counts = Object.fromEntries(lic.specialistTracks.map(t => [t.trackId, t.modules.length]));
  assert.deepEqual(counts, { 'youth-b': 8, 'elite-youth-a': 8, 'gk-b': 8, 'gk-a': 8, 'futsal-b': 8, 'professional-practice': 8 });
  const artIds = new Set(lic.specialistArtefacts.map(a => a.id));
  assert.equal(artIds.size, 15);
  for (const t of lic.specialistTracks) {
    const seen = []; let cur = t.modules.find(m => m.order === 1);
    while (cur && !seen.includes(cur.id)) {
      seen.push(cur.id);
      assert.ok(artIds.has(cur.artefactId), cur.id);
      assert.equal(cur.outcomes.length, 3, cur.id);
      assert.deepEqual(cur.flow.map(s => s.step), ['commit', 'reveal', 'apply'], cur.id);
      for (const id of cur.lessonLinks) assert.ok(lessons.has(id), cur.id + ' -> ' + id);
      cur = cur.nextModuleId ? t.modules.find(m => m.id === cur.nextModuleId) : null;
    }
    assert.equal(seen.length, t.modules.length, t.trackId);
    assert.ok(artIds.has(t.modules[t.modules.length - 1].terminalArtefactId), t.trackId);
  }
});

test('worked examples: 12, two per track, scenario/reading/decision/falsification EN+DE', () => {
  assert.equal(lic.workedExamples.length, 12);
  const per = {};
  for (const w of lic.workedExamples) {
    per[w.trackId] = (per[w.trackId] || 0) + 1;
    for (const k of ['title', 'scenario', 'reading', 'decision', 'falsification', 'honesty'])
      assert.ok(w[k].en.length > 20 && w[k].de.length > 20, w.id + ' ' + k);
  }
  assert.deepEqual(Object.values(per).sort(), [2, 2, 2, 2, 2, 2]);
});

test('licence artefacts 11, thin rubrics deepened, specialist checks labelled readiness', () => {
  assert.equal(lic.artefacts.length, 11);
  const rubricIds = new Set(lic.rubrics.map(r => r.id));
  for (const a of lic.artefacts) assert.ok(rubricIds.has(a.rubricId), a.id);
  for (const id of ['rubric-futsal', 'rubric-pro-leadership', 'rubric-reflection'])
    assert.equal(lic.rubrics.find(r => r.id === id).criteria.length, 4, id);
  for (const lv of lic.levels.filter(l => l.id.startsWith('uefa-') && l.checks.length))
    for (const c of lv.checks.filter(c => c.id.startsWith('trequo-')))
      assert.match(c.label.en, /Trequo readiness/, c.id);
  for (const id of ['uefa-youth-b', 'uefa-elite-youth-a', 'uefa-gk-b', 'uefa-gk-a', 'uefa-futsal-b'])
    assert.equal(lic.levels.find(l => l.id === id).checks.length, 4, id);
});

test('glossary 133: new terms carry misconception EN+DE and real lesson links', () => {
  assert.equal(glo.terms.length, 133); assert.equal(glo.count, 133);
  const fresh = glo.terms.filter(t => t.source === 'content-depth-2026-12-24');
  assert.equal(fresh.length, 24);
  for (const t of fresh) {
    assert.ok(t.misconception.en.length > 30 && t.misconception.de.length > 30, t.id);
    assert.ok(t.definition.en.split(/\s+/).length >= 6 && t.definition.de.split(/\s+/).length >= 6, t.id);
    for (const id of t.lessons) assert.ok(lessons.has(id), t.id + ' -> ' + id);
  }
  assert.equal(glo.terms.filter(t => t.misconception && t.misconception.en && t.misconception.de).length, 133);
});

test('glossary 133/133: every term has a lesson or module next step', () => {
  for (const t of glo.terms)
    assert.ok(t.lessons.length + t.analysisModules.length >= 1, t.id);
});

test('skill ladder 20x4: behaviours and notes EN+DE, solo flag honest', () => {
  const lad = read('content/level-descriptors.json');
  const ids = Object.keys(lad.skills);
  assert.equal(ids.length, 20);
  let notes = 0;
  for (const id of ids) {
    const skill = lad.skills[id];
    assert.ok(skill.name.en && skill.name.de, id);
    assert.equal(typeof skill.soloLearnable, 'boolean', id);
    if (skill.note) { notes++; assert.ok(skill.note.en && skill.note.de, id); }
    assert.deepEqual(Object.keys(skill.levels), ['Foundation', 'C', 'B-A', 'Pro'], id);
    for (const lv of Object.values(skill.levels)) {
      assert.equal(lv.behaviours.length, 2, id);
      for (const b of lv.behaviours) assert.ok(b.en.length > 10 && b.de.length > 10, id);
    }
  }
  assert.equal(notes, 8);
});

test('specialist quiz 42: expanded tracks gain 6 each, explanations EN+DE', () => {
  const q = pack.quiz.filter(i => i.id.startsWith('ck-q'));
  assert.equal(q.length, 42);
  assert.equal(new Set(q.map(i => i.id)).size, 42);
  for (const i of q) {
    assert.ok(i.whyEn.length > 40 && i.whyDe.length > 40, i.id);
    assert.equal(i.optionsEn.length, i.optionsDe.length, i.id);
    assert.ok(i.answer >= 0 && i.answer < i.optionsEn.length, i.id);
  }
  const fresh = q.filter(i => Number(i.id.slice(4)) >= 25);
  assert.equal(fresh.length, 18);
  for (const track of ['elite-youth-a', 'gk-a', 'professional-practice'])
    assert.equal(fresh.filter(i => i.meta.includes(track)).length, 6, track);
});

test('collections: cross-track views resolve, no single-collection shelf', () => {
  const cols = read('content/collections.json').collections;
  const curr = read('android/app/src/main/assets/curriculum.json');
  assert.ok(cols.length >= 5, 'collections ' + cols.length);
  const seen = new Set();
  for (const c of cols) {
    assert.ok(!seen.has(c.id), 'dup collection ' + c.id); seen.add(c.id);
    assert.ok(c.title && c.note && c.lessons.length >= 5, c.id);
    for (const id of c.lessons) assert.ok(curr.lessons[id], c.id + ' -> ' + id);
  }
});

test('glossary/next-step: no licence lesson without glossary terms', () => {
  const next = read('content/lesson-next-step.json');
  const licence = next.lessons.filter(row => row.pathway === 'licence');
  assert.equal(licence.length, 232);
  for (const row of licence)
    assert.ok(row.glossaryTerms && row.glossaryTerms.length, row.id);
  const gloss = read('content/glossary.json');
  const linked = new Set();
  for (const t of gloss.terms) for (const id of t.lessons) linked.add(id);
  for (const row of licence) assert.ok(linked.has(row.id), 'unlinked ' + row.id);
  // Legacy rows (338) have no glossary index by design; they must still
  // carry a real artefact, feedback prompt and resolving next pointer.
  const ids = new Set(next.lessons.map(row => row.id));
  const legacy = next.lessons.filter(row => row.pathway === 'legacy');
  assert.equal(legacy.length, 338);
  for (const row of legacy) {
    assert.ok(row.artefact && row.feedbackPrompt && row.derivedFrom, row.id);
    assert.ok(ids.has(row.next.id), row.id + ' -> ' + row.next.id);
  }
});
