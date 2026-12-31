// German body12 fragment: next 40 DE-primary lessons without a full
// EN body after the train71 cumulative merge (244/313 shipped
// candidate): p-90..p-120 (all 11 title+quiz-only plus the 20
// title+quiz+visual-scenes lessons in that range) plus the first 9
// title+quiz+visual-scenes lessons in curriculum order
// (f-01..f-05, f-12..f-15).
// EN+DE in one commit: deBody is the DE-primary body verbatim
// (evidence, never merged), enBody is its structure-identical
// English translation. Unlike body1..body11, scene and
// situationScene cap/read and the whyItMatters locator are
// translated too; only citation metadata (basis/source/claimId)
// stays verbatim, so the EN body carries no German prose leaves.
// Disjoint from body1..body11. Holds pre- and post-merge: the merge
// is simulated from the shipped translations asset and is
// idempotent if the integrator already merged it.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const readJson = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));

const curriculum = readJson('android/app/src/main/assets/curriculum.json');
const shipped = readJson('android/app/src/main/assets/translations/djugend.json');
const fragment = readJson('content/translation-fragments/german-body12.json');
const earlierBodies = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11].map((n) =>
  readJson(`content/translation-fragments/german-body${n}.json`));
const labels = [2, 3, 4, 5, 6].map((n) =>
  readJson(`content/translation-fragments/german-visual-labels${n}.json`));

const TARGETS = ['f-01', 'f-02', 'f-03', 'f-04', 'f-05', 'f-12', 'f-13',
  'f-14', 'f-15',
  ...Array.from({ length: 31 }, (_, i) => `p-${i + 90}`)];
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
  return key === '.whyItMatters.basis' || key === '.whyItMatters.source'
    || key === '.whyItMatters.claimId';
}

test('fragment carries exactly the next 40 residual lessons with EN+DE bodies', () => {
  assert.deepEqual(Object.keys(fragment.lessons), TARGETS);
  const earlier = earlierBodies.flatMap((b) => Object.keys(b.lessons));
  assert.equal(TARGETS.filter((id) => earlier.includes(id)).length, 0);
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
        assert.equal(enValue, deValue, `${id}${key} citation metadata verbatim`);
      } else {
        translated += 1;
        assert.notEqual(enValue, deValue, `${id}${key} translated`);
        assert.equal(typeof enValue, 'string', `${id}${key} string leaf`);
        assert.ok(!/[äöüÄÖÜß]/.test(enValue), `${id}${key} no German umlauts`);
        const digits = (s) => (s.match(/\d+(?:[.,-]\d+)*/g) || [])
          .map((d) => d.replace(',', '.'));
        assert.deepEqual(digits(enValue), digits(deValue), `${id}${key} numbers preserved`);
      }
    }
  }
  assert.equal(translated, 1481);
  assert.equal(verbatim, 102);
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

test('targets are the next 40 residual lessons after the train71 merge', () => {
  const shippedCounts = classify(shipped.lessons);
  if (shippedCounts.full === 244) {
    assert.deepEqual(shippedCounts,
      { full: 244, titleQuiz: 11, titleQuizScenes: 40, other: 18 });
    const residual = Object.keys(curriculum.lessons).filter((id) => {
      const entry = shipped.lessons[id];
      return entry && entry.primary === 'DE' && !('outcome' in entry.en);
    });
    assert.equal(residual.length, 51);
    const titleQuiz = residual.filter((id) =>
      Object.keys(shipped.lessons[id].en).sort().join(',') === 'quiz,title');
    assert.deepEqual(titleQuiz, ['p-92', 'p-93', 'p-94', 'p-99', 'p-100',
      'p-101', 'p-105', 'p-115', 'p-116', 'p-118', 'p-120']);
    // Every title+quiz-only lesson and every residual p-90..p-120
    // lesson is in this batch, plus the first 9 residual scenes
    // lessons in curriculum order; 11 scenes lessons remain.
    assert.deepEqual(residual.filter((id) => !TARGETS.includes(id)),
      ['f-16', 'f-18', 'f-19', 'f-20', 'f-21', 'f-24', 'f-25', 'f-27',
        'f-28', 'f-29', 'f-30']);
  }
  for (const id of TARGETS) assert.equal(shipped.lessons[id].primary, 'DE');
});

test('simulated body12 merge reaches 284/313 full EN bodies', () => {
  const merged = JSON.parse(JSON.stringify(shipped));
  for (const labelFragment of labels) {
    for (const [id, lesson] of Object.entries(labelFragment.lessons)) {
      merged.lessons[id].en.scenes = JSON.parse(JSON.stringify(lesson.enScenes));
    }
  }
  for (const bodyFragment of [...earlierBodies, fragment]) {
    for (const [id, lesson] of Object.entries(bodyFragment.lessons)) {
      const en = merged.lessons[id].en;
      for (const field of BODY_FIELDS) en[field] = lesson.enBody[field];
      en.scenes = lesson.enBody.scenes.map((scene, i) => {
        const existing = (en.scenes && en.scenes[i]) || {};
        return { ...existing, cap: scene.cap, read: scene.read };
      });
      en.situationScene = { ...lesson.enBody.situationScene };
    }
  }
  assert.equal(Object.keys(merged.lessons).length, 588);
  assert.deepEqual(classify(merged.lessons),
    { full: 284, titleQuiz: 0, titleQuizScenes: 11, other: 18 });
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
    assert.equal(merged.lessons[id].en.scenes[0].cap,
      fragment.lessons[id].enBody.scenes[0].cap);
    assert.notEqual(merged.lessons[id].en.scenes[0].cap,
      fragment.lessons[id].deBody.scenes[0].cap);
  }
});
