// German body7 fragment: next 40 title+quiz-only DE-primary lessons
// after body6 (l4-58 .. l4-188, f-06 .. f-42) gain complete EN
// bodies. EN+DE in one commit: deBody is the DE-primary body
// verbatim (evidence, never merged), enBody is its
// structure-identical English translation.
// Holds pre- and post-merge: the cumulative labels2..6 + body1 +
// body2 + body3 + body4 + body5 + body6 + body7 merge is simulated from the shipped translations
// asset and is idempotent if the integrator already merged it.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const readJson = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));

const curriculum = readJson('android/app/src/main/assets/curriculum.json');
const shipped = readJson('android/app/src/main/assets/translations/djugend.json');
const fragment = readJson('content/translation-fragments/german-body7.json');
const body1 = readJson('content/translation-fragments/german-body1.json');
const body2 = readJson('content/translation-fragments/german-body2.json');
const body3 = readJson('content/translation-fragments/german-body3.json');
const body4 = readJson('content/translation-fragments/german-body4.json');
const body5 = readJson('content/translation-fragments/german-body5.json');
const body6 = readJson('content/translation-fragments/german-body6.json');
const labels = [2, 3, 4, 5, 6].map((n) =>
  readJson(`content/translation-fragments/german-visual-labels${n}.json`));

const TARGETS = ['l4-58', 'l4-61', 'l4-64', 'l4-76', 'l4-80', 'l4-88', 'l4-91', 'l4-95', 'l4-98', 'l4-111', 'l4-124', 'l4-127', 'l4-149', 'l4-151', 'l4-154', 'l4-156', 'l4-157', 'l4-169', 'l4-176', 'l4-179', 'l4-183', 'l4-185', 'l4-188', 'f-06', 'f-07', 'f-08', 'f-09', 'f-10', 'f-11', 'f-17', 'f-22', 'f-23', 'f-26', 'f-34', 'f-36', 'f-37', 'f-39', 'f-40', 'f-41', 'f-42'];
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

test('fragment carries exactly the next 40 title+quiz-only lessons with EN+DE bodies', () => {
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
  assert.equal(translated, 1080);
  assert.equal(verbatim, 413);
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

test('targets are the next title+quiz-only lessons after body6 in curriculum order', () => {
  const shippedCounts = classify(shipped.lessons);
  if (shippedCounts.full === 4) {
    assert.deepEqual(shippedCounts,
      { full: 4, titleQuiz: 271, titleQuizScenes: 20, other: 18 });
    const titleQuizOnly = Object.keys(curriculum.lessons).filter((id) => {
      const entry = shipped.lessons[id];
      return entry && entry.primary === 'DE'
        && Object.keys(entry.en).sort().join(',') === 'quiz,title';
    });
    assert.deepEqual(titleQuizOnly.slice(0, 80),
      [...Object.keys(body1.lessons), ...Object.keys(body2.lessons),
        ...Object.keys(body3.lessons), ...Object.keys(body4.lessons),
        ...Object.keys(body5.lessons), ...Object.keys(body6.lessons),
        ...TARGETS]);
    assert.deepEqual(titleQuizOnly.slice(80, 84),
      ['f-43', 'f-44', 'f-45', 'f-46']);
  }
  for (const id of TARGETS) assert.equal(shipped.lessons[id].primary, 'DE');
});

test('simulated cumulative labels2..6 + body1 + body2 + body3 + body4 + body5 + body6 + body7 merge reaches 84/313 full EN bodies', () => {
  const merged = JSON.parse(JSON.stringify(shipped));
  for (const labelFragment of labels) {
    for (const [id, lesson] of Object.entries(labelFragment.lessons)) {
      merged.lessons[id].en.scenes = JSON.parse(JSON.stringify(lesson.enScenes));
    }
  }
  for (const bodyFragment of [body1, body2, body3, body4, body5, body6, fragment]) {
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
    { full: 84, titleQuiz: 96, titleQuizScenes: 115, other: 18 });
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
