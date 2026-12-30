'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));
const fragment = read('content/translation-fragments/german-visual-labels4.json');
const fragment2 = read('content/translation-fragments/german-visual-labels2.json');
const fragment3 = read('content/translation-fragments/german-visual-labels3.json');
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

test('fragment4 covers next 20 visual lessons after labels3, EN+DE leaf-aligned', () => {
  const ids = Object.keys(fragment.lessons);
  assert.deepEqual(ids, ['p-13', 'p-14', 'p-15', 'p-17', 'p-19', 'p-20', 'p-21',
    'p-22', 'p-24', 'p-25', 'p-27', 'p-30', 'p-35', 'p-36', 'p-37', 'p-39',
    'p-41', 'p-42', 'p-44', 'p-45']);
  // Disjoint from labels2 (train42) and labels3 (train44), both still unmerged at base.
  for (const id of ids) {
    assert.ok(!(id in fragment2.lessons), `${id} overlaps labels2`);
    assert.ok(!(id in fragment3.lessons), `${id} overlaps labels3`);
  }
  let leaves = 0;
  for (const id of ids) {
    const entry = shipped.lessons[id];
    assert.equal(entry.primary, 'DE', id);
    assert.equal(entry.translationStatus.en, 'curated', id);
    assert.ok(entry.en.title && entry.de.title, `${id} titles present`);
    assert.notEqual(entry.en.title, entry.de.title, `${id} title not silent-copy`);
    const scenes = curriculum.lessons[id].scenes;
    const { enScenes, deVisual, visualSceneIndex } = fragment.lessons[id];
    assert.equal(enScenes.length, scenes.length, `${id} scene alignment`);
    enScenes.forEach((scene, i) => {
      if (i !== visualSceneIndex) assert.deepEqual(scene, {}, `${id}[${i}] placeholder`);
    });
    const primaryVisual = scenes[visualSceneIndex].visual;
    assert.ok(primaryVisual, `${id} primary visual`);
    assert.deepEqual(textLeaves(deVisual), textLeaves(primaryVisual), `${id} DE source`);
    assert.deepEqual(textShape(deVisual), textShape(primaryVisual), `${id} DE shape`);
    const enVisual = enScenes[visualSceneIndex].visual;
    assert.deepEqual(textShape(enVisual), textShape(primaryVisual), `${id} EN text shape`);
    for (const k of ['type', 'basis', 'authored', 'source', 'locator']) {
      assert.ok(!(k in enVisual), `${id} must not carry ${k}`);
      assert.ok(!(k in deVisual), `${id} deVisual must not carry ${k}`);
    }
    const enLeaves = textLeaves(enVisual);
    const deLeaves = textLeaves(primaryVisual);
    assert.equal(enLeaves.length, deLeaves.length, `${id} leaf count`);
    leaves += enLeaves.length;
    enLeaves.forEach((leaf, i) => {
      assert.ok(leaf.trim().length > 0, `${id} blank leaf`);
      assert.notEqual(leaf, deLeaves[i], `${id} untranslated leaf: ${leaf}`);
      assert.ok(!/[äöüÄÖÜß]/.test(leaf), `${id} umlaut in EN leaf: ${leaf}`);
      assert.ok(!/\b(und|der|die|das|nicht|mit|nach|vor|Spieler|Trainer|Torwart|Ballverlust|Ballgewinn)\b/.test(leaf),
        `${id} German marker in EN leaf: ${leaf}`);
    });
  }
  assert.equal(leaves, 163);
});

test('simulated merge labels2+labels3+labels4: audit clean, counts unchanged, EN visual 81/141', () => {
  const qa = require('../tools/translation-review-qa.js');
  const merged = JSON.parse(JSON.stringify(shipped));
  // labels2 (train42) and labels3 (train44) landed as fragments but were not
  // merged into djugend.json; the integrator merge is cumulative, simulate all three.
  for (const frag of [fragment2, fragment3, fragment]) {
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
  assert.ok(enVisualScenes >= 81, `EN visual scenes ${enVisualScenes}/141`);
  assert.ok(enVisualLessons.size >= 81, `EN visual lessons ${enVisualLessons.size}/117`);
});
