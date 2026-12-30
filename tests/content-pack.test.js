// Checklist content pack (2026-12-24) merged-state gate.
const test = require('node:test'); const assert = require('node:assert');
const read = p => require('../' + p);
const lic = read('content/licence-pathway.json');
const glo = read('content/glossary.json');
const pack = read('content/data_depth_pack.json');
test('specialist tracks: 6 tracks, 48 modules, 15 artefacts, chains end in artefact', () => {
  assert.equal(lic.specialistTracks.length, 6);
  const mods = lic.specialistTracks.flatMap(t => t.modules);
  assert.equal(mods.length, 48);
  assert.equal(lic.specialistArtefacts.length, 15);
  const artIds = new Set(lic.specialistArtefacts.map(a => a.id));
  const termIds = new Set(glo.terms.map(t => t.id));
  for (const m of mods) {
    assert.ok(m.title.en && m.title.de, m.id);
    assert.ok(artIds.has(m.artefactId), m.id + ' artefact');
    for (const v of (m.vocabularyIds || [])) assert.ok(termIds.has(v), m.id + ' vocab ' + v);
  }
});
test('glossary 133 with specialist terms, EN/DE definitions', () => {
  assert.equal(glo.terms.length, 133); assert.equal(glo.count, 133);
  for (const t of glo.terms) assert.ok(t.definition.en && t.definition.de, t.id);
});
test('specialist quiz merged into data pack (42, explanations EN+DE)', () => {
  const q = pack.quiz.filter(i => i.id.startsWith('ck-q'));
  assert.equal(q.length, 42);
  for (const i of q) { assert.ok(i.whyEn.length > 40 && i.whyDe.length > 40, i.id); assert.equal(i.route, 'licencepath'); }
});
