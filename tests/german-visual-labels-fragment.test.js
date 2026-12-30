'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));
const fragment = read('content/translation-fragments/german-visual-labels.json');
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
// Shape of the text subtree only: keys + array lengths, metadata ignored.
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

test('fragment covers 20 visual lessons, structure-identical text subtree', () => {
  const ids = Object.keys(fragment.lessons);
  assert.equal(ids.length, 20);
  let leaves = 0;
  for (const id of ids) {
    const entry = shipped.lessons[id];
    assert.equal(entry.primary, 'DE', id);
    assert.equal(entry.translationStatus.en, 'curated', id);
    const scenes = curriculum.lessons[id].scenes;
    const { enScenes, visualSceneIndex } = fragment.lessons[id];
    assert.equal(enScenes.length, scenes.length, `${id} scene alignment`);
    enScenes.forEach((scene, i) => {
      if (i !== visualSceneIndex) assert.deepEqual(scene, {}, `${id}[${i}] placeholder`);
    });
    const primaryVisual = scenes[visualSceneIndex].visual;
    assert.ok(primaryVisual, `${id} primary visual`);
    const enVisual = enScenes[visualSceneIndex].visual;
    assert.deepEqual(textShape(enVisual), textShape(primaryVisual), `${id} text shape`);
    // Metadata deliberately absent: overlay keeps type/basis/source primary.
    for (const k of ['type', 'basis', 'authored', 'source', 'locator']) {
      assert.ok(!(k in enVisual), `${id} must not carry ${k}`);
    }
    const enLeaves = textLeaves(enVisual);
    const deLeaves = textLeaves(primaryVisual);
    assert.equal(enLeaves.length, deLeaves.length, `${id} leaf count`);
    leaves += enLeaves.length;
    enLeaves.forEach((leaf, i) => {
      assert.ok(leaf.trim().length > 0, `${id} blank leaf`);
      assert.notEqual(leaf, deLeaves[i], `${id} untranslated leaf: ${leaf}`);
      assert.ok(!/[äöüÄÖÜß]/.test(leaf), `${id} umlaut in EN leaf: ${leaf}`);
      assert.ok(!/\b(und|der|die|das|nicht|mit|nach|vor|Spieler|Trainer|Ballverlust|Ballgewinn)\b/.test(leaf),
        `${id} German marker in EN leaf: ${leaf}`);
    });
  }
  assert.equal(leaves, 153);
});

test('simulated merge: audit clean, counts unchanged, EN visual 21/141', () => {
  const qa = require('../tools/translation-review-qa.js');
  const merged = JSON.parse(JSON.stringify(shipped));
  for (const [id, { enScenes }] of Object.entries(fragment.lessons)) {
    merged.lessons[id].en.scenes = JSON.parse(JSON.stringify(enScenes));
  }
  const { counts, failures } = qa.auditShippedTranslations(merged);
  assert.deepEqual(failures, []);
  assert.equal(counts.lessons, 588);
  assert.equal(counts.deSourceEnCurated, 313);
  assert.equal(counts.enSourceDeCurated, 268);
  assert.equal(counts.enMissingDeSource, 0);
  let visualScenes = 0;
  let enVisualScenes = 0;
  for (const [id, lesson] of Object.entries(curriculum.lessons)) {
    (lesson.scenes || []).forEach((scene, i) => {
      if (!scene.visual) return;
      visualScenes += 1;
      const enScenes = merged.lessons[id] && merged.lessons[id].en
        && merged.lessons[id].en.scenes;
      if (enScenes && enScenes[i] && enScenes[i].visual) enVisualScenes += 1;
    });
  }
  assert.equal(visualScenes, 141);
  assert.ok(enVisualScenes >= 21, `EN visual scenes ${enVisualScenes}/141`);
});

test('overlay code merges visual text (Java unit test proves behaviour)', () => {
  const java = fs.readFileSync(path.join(root,
    'android/app/src/main/java/com/pitchcraft/coach/LessonTranslations.java'), 'utf8');
  assert.match(java, /mergedVisual\(visual, sideVisual\)/);
  assert.match(java, /"title", "caption", "label"/);
  assert.match(java, /"items", "points"/);
  assert.match(java, /"children", "columns"/);
});
