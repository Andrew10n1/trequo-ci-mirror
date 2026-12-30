'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));
const fragment = read('content/translation-fragments/german-visual-labels6.json');
const fragment2 = read('content/translation-fragments/german-visual-labels2.json');
const fragment3 = read('content/translation-fragments/german-visual-labels3.json');
const fragment4 = read('content/translation-fragments/german-visual-labels4.json');
const fragment5 = read('content/translation-fragments/german-visual-labels5.json');
const curriculum = read('android/app/src/main/assets/curriculum.json');
const shipped = read('android/app/src/main/assets/translations/djugend.json');

const TEXT_KEYS = new Set(['title', 'caption', 'label', 'items', 'points']);
function textLeaves(node, out = []) {
  if (typeof node === 'string') { out.push(node); return out; }
  if (Array.isArray(node)) { for (const v of node) textLeaves(v, out); return out; }
  if (node && typeof node === 'object') {
    for (const [k, v] of Object.entries(node)) {
      if (TEXT_KEYS.has(k) || ['root', 'children', 'columns', 'before', 'after'].includes(k)) {
        textLeaves(v, out);
      }
    }
  }
  return out;
}
function textShape(node) {
  if (typeof node === 'string') return 's';
  if (Array.isArray(node)) return node.map(textShape);
  const out = {};
  for (const [k, v] of Object.entries(node)) {
    if (TEXT_KEYS.has(k) || ['root', 'children', 'columns', 'before', 'after'].includes(k)) {
      out[k] = textShape(v);
    }
  }
  return out;
}

test('fragment6 covers final 16 visual lessons after labels5, EN+DE leaf-aligned', () => {
  const ids = Object.keys(fragment.lessons);
  assert.deepEqual(ids, ['p-97', 'p-98', 'p-102', 'p-103', 'p-104', 'p-106',
    'p-107', 'p-108', 'p-109', 'p-110', 'p-111', 'p-112', 'p-113', 'p-114',
    'p-117', 'p-119']);
  // Disjoint from labels2..labels5, all still unmerged at base.
  for (const id of ids) {
    assert.ok(!(id in fragment2.lessons), `${id} overlaps labels2`);
    assert.ok(!(id in fragment3.lessons), `${id} overlaps labels3`);
    assert.ok(!(id in fragment4.lessons), `${id} overlaps labels4`);
    assert.ok(!(id in fragment5.lessons), `${id} overlaps labels5`);
  }
  let leaves = 0;
  let visualScenes = 0;
  for (const id of ids) {
    const entry = shipped.lessons[id];
    assert.equal(entry.primary, 'DE', id);
    assert.equal(entry.translationStatus.en, 'curated', id);
    assert.ok(entry.en.title && entry.de.title, `${id} titles present`);
    assert.notEqual(entry.en.title, entry.de.title, `${id} title not silent-copy`);
    const scenes = curriculum.lessons[id].scenes;
    const { enScenes, deVisuals, visualSceneIndices } = fragment.lessons[id];
    assert.equal(enScenes.length, scenes.length, `${id} scene alignment`);
    assert.equal(deVisuals.length, visualSceneIndices.length, `${id} deVisuals alignment`);
    // visualSceneIndices must be exactly the curriculum visual scenes.
    assert.deepEqual(visualSceneIndices,
      scenes.map((s, i) => (s.visual ? i : -1)).filter((i) => i >= 0),
      `${id} visual indices`);
    enScenes.forEach((scene, i) => {
      if (!visualSceneIndices.includes(i)) {
        assert.deepEqual(scene, {}, `${id}[${i}] placeholder`);
      }
    });
    visualSceneIndices.forEach((sceneIndex, j) => {
      visualScenes += 1;
      const primaryVisual = scenes[sceneIndex].visual;
      assert.ok(primaryVisual, `${id}[${sceneIndex}] primary visual`);
      assert.deepEqual(textLeaves(deVisuals[j]), textLeaves(primaryVisual),
        `${id}[${sceneIndex}] DE source`);
      assert.deepEqual(textShape(deVisuals[j]), textShape(primaryVisual),
        `${id}[${sceneIndex}] DE shape`);
      const enVisual = enScenes[sceneIndex].visual;
      assert.deepEqual(textShape(enVisual), textShape(primaryVisual),
        `${id}[${sceneIndex}] EN text shape`);
      for (const k of ['type', 'basis', 'authored', 'source', 'locator']) {
        assert.ok(!(k in enVisual), `${id}[${sceneIndex}] must not carry ${k}`);
        assert.ok(!(k in deVisuals[j]), `${id}[${sceneIndex}] deVisual must not carry ${k}`);
      }
      const enLeaves = textLeaves(enVisual);
      const deLeaves = textLeaves(primaryVisual);
      assert.equal(enLeaves.length, deLeaves.length, `${id}[${sceneIndex}] leaf count`);
      leaves += enLeaves.length;
      enLeaves.forEach((leaf, i) => {
        assert.ok(leaf.trim().length > 0, `${id}[${sceneIndex}] blank leaf`);
        assert.notEqual(leaf, deLeaves[i], `${id}[${sceneIndex}] untranslated leaf: ${leaf}`);
        assert.ok(!/[äöüÄÖÜß]/.test(leaf), `${id}[${sceneIndex}] umlaut in EN leaf: ${leaf}`);
        assert.ok(!/\b(und|der|die|das|nicht|mit|nach|vor|Spieler|Trainer|Torwart|Ballverlust|Ballgewinn)\b/.test(leaf),
          `${id}[${sceneIndex}] German marker in EN leaf: ${leaf}`);
      });
    });
  }
  assert.equal(visualScenes, 40);
  assert.equal(leaves, 310);
});

test('simulated merge labels2..labels6: audit clean, counts unchanged, EN visual 141/141', () => {
  const qa = require('../tools/translation-review-qa.js');
  const merged = JSON.parse(JSON.stringify(shipped));
  // labels2..labels5 landed as fragments but were not merged into
  // djugend.json; the integrator merge is cumulative, simulate all five
  // (101/141 candidate before this batch, 141/141 with it).
  for (const frag of [fragment2, fragment3, fragment4, fragment5, fragment]) {
    for (const [id, { enScenes }] of Object.entries(frag.lessons)) {
      merged.lessons[id].en.scenes = JSON.parse(JSON.stringify(enScenes));
    }
  }
  const { counts, failures } = qa.auditShippedTranslations(merged);
  assert.deepEqual(failures, []);
  assert.equal(counts.lessons, 588);
  assert.equal(counts.deSourceEnCurated, 313);
  assert.equal(counts.enSourceDeCurated, 268);
  assert.equal(counts.enMissingDeSource, 0);
  let visualScenes = 0;
  let enVisualScenes = 0;
  const enVisualLessons = new Set();
  for (const [id, lesson] of Object.entries(curriculum.lessons)) {
    (lesson.scenes || []).forEach((scene, i) => {
      if (!scene.visual) return;
      visualScenes += 1;
      const enScenes = merged.lessons[id] && merged.lessons[id].en
        && merged.lessons[id].en.scenes;
      if (enScenes && enScenes[i] && enScenes[i].visual) {
        enVisualScenes += 1;
        enVisualLessons.add(id);
      }
    });
  }
  assert.equal(visualScenes, 141);
  assert.ok(enVisualScenes >= 141, `EN visual scenes ${enVisualScenes}/141`);
  assert.ok(enVisualLessons.size >= 117, `EN visual lessons ${enVisualLessons.size}/117`);
});
