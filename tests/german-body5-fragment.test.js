// German body5 fragment: next 12 title+quiz-only DE-primary lessons
// (l6-8, l3-18, l3-19, l3-23, l3-26, l3-39, l3-40, l6-9, l6-12,
// l6-13, l6-14, l6-18) gain complete EN bodies. EN+DE in one
// commit: deBody is the DE-primary body verbatim (evidence, never
// merged), enBody is its structure-identical English translation.
// Holds pre- and post-merge: the cumulative labels2..6 + body1 +
// body2 + body3 + body4 + body5 merge is simulated from the shipped translations
// asset and is idempotent if the integrator already merged it.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const readJson = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));

const curriculum = readJson('android/app/src/main/assets/curriculum.json');
const shipped = readJson('android/app/src/main/assets/translations/djugend.json');
const fragment = readJson('content/translation-fragments/german-body5.json');
const body1 = readJson('content/translation-fragments/german-body1.json');
const body2 = readJson('content/translation-fragments/german-body2.json');
const body3 = readJson('content/translation-fragments/german-body3.json');
const body4 = readJson('content/translation-fragments/german-body4.json');
const labels = [2, 3, 4, 5, 6].map((n) =>
  readJson(`content/translation-fragments/german-visual-labels${n}.json`));

const TARGETS = ['l6-8', 'l3-18', 'l3-19', 'l3-23', 'l3-26', 'l3-39',
  'l3-40', 'l6-9', 'l6-12', 'l6-13', 'l6-14', 'l6-18'];
const BODY_FIELDS = ['outcome', 'teachingPoints', 'professional', 'practicalTask',
  'transferChallenge', 'critique', 'apply', 'whyItMatters'];

function primaryBody(lesson) {
  const body = {};
  for (const field of BODY_FIELDS) body[field] = lesson[field];
  body.scenes = lesson.scenes.map((s) => ({ cap: s.cap, read: s.read }));
  body.situationScene = { cap: lesson.situationScene.cap, read: lesson.situationScene.read };
  return body;
}

function leaves(value, prefix, out) {
  if (Array.isArray(value)) {
    value.forEach((v, i) => leaves(v, `${prefix}[${i}]`, out));
  } else if (value && typeof value === 'object') {
    for (const [k, v] of Object.entries(value)) leaves(v, `${prefix}.${k}`, out);
  } else {
    out.set(prefix, value);
  }
  return out;
}

function isVerbatimLeaf(key) {
  return key.startsWith('.scenes[') || key.startsWith('.situationScene.')
    || (key.startsWith('.whyItMatters.') && key !== '.whyItMatters.text');
}

test('fragment carries exactly the next 12 title+quiz-only lessons with EN+DE bodies', () => {
  assert.deepEqual(Object.keys(fragment.lessons), TARGETS);
  let translated = 0;
  let verbatim = 0;
  for (const id of TARGETS) {
    const { deBody, enBody } = fragment.lessons[id];
    assert.deepEqual(deBody, primaryBody(curriculum.lessons[id]), `${id} deBody verbatim`);
    const de = leaves(deBody, '', new Map());
    const en = leaves(enBody, '', new Map());
    assert.deepEqual([...en.keys()], [...de.keys()], `${id} EN shape identical`);
    for (const [key, deValue] of de) {
      const enValue = en.get(key);
      if (isVerbatimLeaf(key)) {
        verbatim += 1;
        assert.equal(enValue, deValue, `${id}${key} already-English/metadata verbatim`);
      } else {
        translated += 1;
        assert.notEqual(enValue, deValue, `${id}${key} translated`);
        assert.equal(typeof enValue, 'string', `${id}${key} string leaf`);
        assert.ok(!/[äöüÄÖÜß]/.test(enValue), `${id}${key} no German umlauts`);
        const digits = (s) => s.match(/\d+(?:[.,-]\d+)*/g) || [];
        assert.deepEqual(digits(enValue), digits(deValue), `${id}${key} numbers preserved`);
      }
    }
  }
  assert.equal(translated, 321);
  assert.equal(verbatim, 138);
});

function classify(lessons) {
  const counts = { full: 0, titleQuiz: 0, titleQuizScenes: 0, other: 0 };
  for (const entry of Object.values(lessons)) {
    if (entry.primary !== 'DE') continue;
    const keys = Object.keys(entry.en).sort().join(',');
    if ('outcome' in entry.en) counts.full += 1;
    else if (keys === 'quiz,title') counts.titleQuiz += 1;
    else if (keys === 'quiz,scenes,title') counts.titleQuizScenes += 1;
    else counts.other += 1;
  }
  return counts;
}

test('targets are the next title+quiz-only lessons after body4 in curriculum order', () => {
  const shippedCounts = classify(shipped.lessons);
  if (shippedCounts.full === 4) {
    assert.deepEqual(shippedCounts,
      { full: 4, titleQuiz: 271, titleQuizScenes: 20, other: 18 });
    const titleQuizOnly = Object.keys(curriculum.lessons).filter((id) => {
      const entry = shipped.lessons[id];
      return entry && entry.primary === 'DE'
        && Object.keys(entry.en).sort().join(',') === 'quiz,title';
    });
    assert.deepEqual(titleQuizOnly.slice(0, 28),
      [...Object.keys(body1.lessons), ...Object.keys(body2.lessons),
        ...Object.keys(body3.lessons), ...Object.keys(body4.lessons),
        ...TARGETS]);
    assert.deepEqual(titleQuizOnly.slice(28, 32),
      ['l6-19', 'l6-22', 'l6-23', 'l6-43']);
  }
  for (const id of TARGETS) assert.equal(shipped.lessons[id].primary, 'DE');
});

test('simulated cumulative labels2..6 + body1 + body2 + body3 + body4 + body5 merge reaches 32/313 full EN bodies', () => {
  const merged = JSON.parse(JSON.stringify(shipped));
  for (const labelFragment of labels) {
    for (const [id, lesson] of Object.entries(labelFragment.lessons)) {
      merged.lessons[id].en.scenes = JSON.parse(JSON.stringify(lesson.enScenes));
    }
  }
  for (const bodyFragment of [body1, body2, body3, body4, fragment]) {
    for (const [id, lesson] of Object.entries(bodyFragment.lessons)) {
      const en = merged.lessons[id].en;
      for (const field of BODY_FIELDS) en[field] = lesson.enBody[field];
      const scenes = lesson.enBody.scenes.map((scene, i) => {
        const existing = (en.scenes && en.scenes[i]) || {};
        return { ...existing, cap: scene.cap, read: scene.read };
      });
      en.scenes = scenes;
      en.situationScene = { ...lesson.enBody.situationScene };
    }
  }
  assert.equal(Object.keys(merged.lessons).length, 588);
  assert.deepEqual(classify(merged.lessons),
    { full: 32, titleQuiz: 147, titleQuizScenes: 116, other: 18 });
  const deCurated = Object.values(merged.lessons)
    .filter((e) => e.primary === 'DE' && e.translationStatus.en === 'curated').length;
  const enCurated = Object.values(merged.lessons)
    .filter((e) => e.primary === 'EN' && e.translationStatus.de === 'curated'
      && e.translationStatus.en === 'source').length;
  assert.equal(deCurated, 313);
  assert.equal(enCurated, 268);
  let covered = 0;
  let total = 0;
  for (const [id, entry] of Object.entries(merged.lessons)) {
    if (entry.primary !== 'DE' || !curriculum.lessons[id]) continue;
    curriculum.lessons[id].scenes.forEach((scene, i) => {
      if (!('visual' in scene)) return;
      total += 1;
      const enScene = entry.en.scenes && entry.en.scenes[i];
      if (enScene && 'visual' in enScene) covered += 1;
    });
  }
  assert.equal(total, 141);
  assert.equal(covered, 141);
  for (const id of TARGETS) {
    assert.equal(merged.lessons[id].en.outcome, fragment.lessons[id].enBody.outcome);
    assert.deepEqual(merged.lessons[id].en.whyItMatters,
      fragment.lessons[id].enBody.whyItMatters);
  }
});
