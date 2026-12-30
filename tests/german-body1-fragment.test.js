'use strict';
/* German body1 fragment (2026-12-30): first full EN bodies for
   title+quiz-only DE-primary lessons (l4-1, l8-1, l5-5, l2-7 in
   curriculum order). EN visual labels are 141/141 candidate after
   labels6, but labels2..labels6 are still unmerged into
   translations/djugend.json; this test simulates the cumulative
   labels merge followed by the body1 merge (recipe order matters:
   labels set en.scenes verbatim, body1 then merges cap/read and body
   fields preserving any visual key) and holds pre- and post-merge. */
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));
const fragment = read('content/translation-fragments/german-body1.json');
const curriculum = read('android/app/src/main/assets/curriculum.json');
const shipped = read('android/app/src/main/assets/translations/djugend.json');

const IDS = ['l4-1', 'l8-1', 'l5-5', 'l2-7'];
const BODY_FIELDS = ['outcome', 'teachingPoints', 'professional',
  'practicalTask', 'transferChallenge', 'critique', 'apply', 'whyItMatters'];
const META = new Set(['basis', 'source', 'authored', 'locator', 'type', 'id', 'claimId']);

function leaves(node, out = []) {
  if (typeof node === 'string') { out.push(node); return out; }
  if (Array.isArray(node)) { for (const v of node) leaves(v, out); return out; }
  if (node && typeof node === 'object') {
    for (const [k, v] of Object.entries(node)) {
      if (!META.has(k)) leaves(v, out);
    }
  }
  return out;
}
function shape(node) {
  if (typeof node === 'string') return 's';
  if (Array.isArray(node)) return node.map(shape);
  if (node && typeof node === 'object') {
    const out = {};
    for (const [k, v] of Object.entries(node)) {
      if (!META.has(k)) out[k] = shape(v);
    }
    return out;
  }
  return typeof node;
}
function primaryBody(lesson) {
  const body = {};
  for (const f of BODY_FIELDS) body[f] = lesson[f];
  body.scenes = lesson.scenes.map((s) => {
    const scene = {};
    for (const k of ['cap', 'read']) if (k in s) scene[k] = s[k];
    return scene;
  });
  body.situationScene = {};
  for (const k of ['cap', 'read']) {
    if (k in lesson.situationScene) body.situationScene[k] = lesson.situationScene[k];
  }
  return body;
}
const DE_STOP = new Set(('der die das und ist nicht ein eine einen einem einer den dem des mit für auf im am vom zum zur als auch sich es er sie wir ihr bei nach vor über unter durch wenn dann aber oder nur noch schon mehr sehr wie was wer wo warum welche welcher diesem diese dieser keine kein').split(' '));
const EN_STOP = new Set(('the and is not a an of to in for on with as by at from or if then but only more when what which this that these those you your we our they their he she it its be are was were do does can should would').split(' '));
function lang(text) {
  const words = String(text || '').toLowerCase().match(/[a-zäöüß]+/g) || [];
  let de = 0; let en = 0;
  for (const w of words) {
    if (DE_STOP.has(w)) de += 1;
    if (EN_STOP.has(w)) en += 1;
    if (/[äöüß]/.test(w)) de += 2;
  }
  return de > en ? 'de' : en > de ? 'en' : '?';
}

test('body1 covers first 4 title+quiz-only DE lessons, EN+DE leaf-aligned', () => {
  assert.deepEqual(Object.keys(fragment.lessons), IDS);
  // They really are the first title+quiz-only DE-primary lessons in
  // curriculum order at base (pre-merge), or already full post-merge.
  const titleQuizOnly = Object.keys(curriculum.lessons).filter((id) => {
    const entry = shipped.lessons[id];
    return entry && entry.primary === 'DE'
      && Object.keys(entry.en).join(',') === 'title,quiz';
  });
  if (titleQuizOnly.length > 0) {
    assert.deepEqual(titleQuizOnly.slice(0, 4), IDS);
    assert.equal(titleQuizOnly.length, 271);
  }
  let translated = 0;
  let verbatim = 0;
  for (const id of IDS) {
    const entry = shipped.lessons[id];
    assert.equal(entry.primary, 'DE', id);
    assert.equal(entry.translationStatus.en, 'curated', id);
    assert.ok(entry.en.title && entry.de.title, `${id} titles present`);
    assert.notEqual(entry.en.title, entry.de.title, `${id} title not silent-copy`);
    const { deBody, enBody } = fragment.lessons[id];
    // DE source is curriculum primary, leaf-for-leaf and shape-identical.
    assert.deepEqual(leaves(deBody), leaves(primaryBody(curriculum.lessons[id])),
      `${id} DE source leaves`);
    assert.deepEqual(shape(enBody), shape(deBody), `${id} EN shape`);
    assert.deepEqual(Object.keys(enBody), [...BODY_FIELDS, 'scenes', 'situationScene'],
      `${id} EN body fields`);
    assert.equal(enBody.scenes.length, curriculum.lessons[id].scenes.length,
      `${id} scene alignment`);
    const deLeaves = leaves(deBody);
    const enLeaves = leaves(enBody);
    assert.equal(enLeaves.length, deLeaves.length, `${id} leaf count`);
    enLeaves.forEach((leaf, i) => {
      assert.ok(leaf.trim().length > 0, `${id}[${i}] blank leaf`);
      if (leaf !== deLeaves[i]) {
        translated += 1;
        assert.notEqual(lang(leaf), 'de', `${id}[${i}] EN language: ${leaf}`);
        assert.ok(!/[äöüÄÖÜß]/.test(leaf), `${id}[${i}] umlaut in EN: ${leaf}`);
        assert.deepEqual((leaf.match(/\d+/g) || []).sort(),
          (deLeaves[i].match(/\d+/g) || []).sort(),
          `${id}[${i}] numbers preserved`);
      } else {
        // Already-English primary leaf (scene/situation cap+read, two
        // whyItMatters texts) is carried verbatim, never retranslated.
        verbatim += 1;
        assert.equal(leaf, deLeaves[i], `${id}[${i}] verbatim EN leaf`);
        assert.notEqual(lang(leaf), 'de', `${id}[${i}] verbatim not German`);
      }
    });
  }
  assert.equal(translated, 115);
  assert.equal(verbatim, 40);
});

test('simulated cumulative merge labels2..6 + body1: audit clean, visual 141/141, bodies full', () => {
  const qa = require('../tools/translation-review-qa.js');
  const merged = JSON.parse(JSON.stringify(shipped));
  for (const n of [2, 3, 4, 5, 6]) {
    const frag = read(`content/translation-fragments/german-visual-labels${n}.json`);
    for (const [id, { enScenes }] of Object.entries(frag.lessons)) {
      merged.lessons[id].en.scenes = JSON.parse(JSON.stringify(enScenes));
    }
  }
  for (const id of IDS) {
    const { enBody } = fragment.lessons[id];
    const en = merged.lessons[id].en;
    for (const f of BODY_FIELDS) en[f] = JSON.parse(JSON.stringify(enBody[f]));
    if (!Array.isArray(en.scenes)) en.scenes = enBody.scenes.map(() => ({}));
    enBody.scenes.forEach((scene, i) => {
      en.scenes[i] = { ...en.scenes[i], ...JSON.parse(JSON.stringify(scene)) };
    });
    en.situationScene = JSON.parse(JSON.stringify(enBody.situationScene));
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
  // Body1 lessons now carry full EN bodies (4 -> 8 of 313 DE-primary;
  // without full EN body 309 -> 305). Title+quiz-only drops 271 -> 171
  // because the labels merge also adds visual scenes to 96 lessons.
  let titleQuizOnly = 0;
  let fullBodies = 0;
  for (const entry of Object.values(merged.lessons)) {
    if (entry.primary !== 'DE') continue;
    if (Object.keys(entry.en).join(',') === 'title,quiz') titleQuizOnly += 1;
    if (BODY_FIELDS.every((f) => f in entry.en)) fullBodies += 1;
  }
  assert.equal(titleQuizOnly, 171);
  assert.equal(fullBodies, 8);
  for (const id of IDS) {
    assert.equal(lang(merged.lessons[id].en.outcome), 'en', `${id} EN outcome`);
    assert.equal(merged.lessons[id].en.scenes.length,
      curriculum.lessons[id].scenes.length, `${id} merged scenes`);
    assert.ok(merged.lessons[id].en.scenes.every((s) => s.cap && s.read),
      `${id} merged cap/read`);
  }
});
