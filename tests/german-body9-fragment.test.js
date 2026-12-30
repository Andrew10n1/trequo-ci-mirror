// German body9 fragment: next 40 title+quiz-only DE-primary lessons
// after body8 (a-25 .. a-55, p-01 .. p-09) gain complete EN bodies.
// EN+DE in one commit: deBody is the DE-primary body verbatim
// (evidence, never merged), enBody is its structure-identical
// English translation. Disjoint from body8 (f-43..f-48, b-01..b-10,
// a-01..a-24), which was in flight in a parallel lane at authoring.
// Holds pre- and post-merge: the cumulative labels2..6 + body1..body7
// (+ body8 when its fragment is present) + body9 merge is simulated
// from the shipped translations asset and is idempotent if the
// integrator already merged it.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const readJson = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));
const readJsonIfPresent = (rel) => (fs.existsSync(path.join(root, rel)) ? readJson(rel) : null);

const curriculum = readJson('android/app/src/main/assets/curriculum.json');
const shipped = readJson('android/app/src/main/assets/translations/djugend.json');
const fragment = readJson('content/translation-fragments/german-body9.json');
const earlierBodies = [1, 2, 3, 4, 5, 6, 7].map((n) =>
  readJson(`content/translation-fragments/german-body${n}.json`));
const body8 = readJsonIfPresent('content/translation-fragments/german-body8.json');
const labels = [2, 3, 4, 5, 6].map((n) =>
  readJson(`content/translation-fragments/german-visual-labels${n}.json`));

const BODY8_TARGETS = ['f-43', 'f-44', 'f-45', 'f-46', 'f-47', 'f-48',
  'b-01', 'b-02', 'b-03', 'b-04', 'b-05', 'b-06', 'b-07', 'b-08', 'b-09', 'b-10',
  'a-01', 'a-02', 'a-03', 'a-04', 'a-05', 'a-06', 'a-07', 'a-08', 'a-09', 'a-10',
  'a-11', 'a-12', 'a-13', 'a-14', 'a-15', 'a-16', 'a-17', 'a-18', 'a-19', 'a-20',
  'a-21', 'a-22', 'a-23', 'a-24'];
const TARGETS = ['a-25', 'a-26', 'a-27', 'a-28', 'a-29', 'a-30', 'a-31', 'a-32',
  'a-33', 'a-34', 'a-35', 'a-36', 'a-37', 'a-38', 'a-39', 'a-40', 'a-41', 'a-42',
  'a-43', 'a-44', 'a-45', 'a-46', 'a-47', 'a-48', 'a-49', 'a-50', 'a-51', 'a-52',
  'a-53', 'a-54', 'a-55', 'p-01', 'p-02', 'p-03', 'p-04', 'p-05', 'p-06', 'p-07',
  'p-08', 'p-09'];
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

test('fragment carries exactly the next 40 title+quiz-only lessons after body8 with EN+DE bodies', () => {
  assert.deepEqual(Object.keys(fragment.lessons), TARGETS);
  assert.equal(TARGETS.filter((id) => BODY8_TARGETS.includes(id)).length, 0);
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
  assert.equal(translated, 1058);
  assert.equal(verbatim, 480);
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

test('targets are the next title+quiz-only lessons after body8 in curriculum order', () => {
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
      earlierBodies.flatMap((b) => Object.keys(b.lessons)));
    assert.deepEqual(titleQuizOnly.slice(80, 120), BODY8_TARGETS);
    assert.deepEqual(titleQuizOnly.slice(120, 160), TARGETS);
    assert.deepEqual(titleQuizOnly.slice(160, 164), ['p-10', 'p-11', 'p-12', 'p-13']);
  }
  if (body8) assert.deepEqual(Object.keys(body8.lessons), BODY8_TARGETS);
  for (const id of TARGETS) assert.equal(shipped.lessons[id].primary, 'DE');
});

test('simulated cumulative labels2..6 + body1..body7 (+body8) + body9 merge reaches 124/313 (164/313 with body8) full EN bodies', () => {
  const merged = JSON.parse(JSON.stringify(shipped));
  for (const labelFragment of labels) {
    for (const [id, lesson] of Object.entries(labelFragment.lessons)) {
      merged.lessons[id].en.scenes = JSON.parse(JSON.stringify(lesson.enScenes));
    }
  }
  const bodies = [...earlierBodies, ...(body8 ? [body8] : []), fragment];
  for (const bodyFragment of bodies) {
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
  // Without body8 merged: full 124, titleQuiz 77, titleQuizScenes 94.
  // With body8 merged:    full 164, titleQuiz 53, titleQuizScenes 78.
  // If body8 already merged into shipped but its fragment is absent,
  // the with-body8 counts still hold (merge is idempotent).
  const counts = classify(merged.lessons);
  const withBody8 = { full: 164, titleQuiz: 53, titleQuizScenes: 78, other: 18 };
  const withoutBody8 = { full: 124, titleQuiz: 77, titleQuizScenes: 94, other: 18 };
  assert.ok(
    JSON.stringify(counts) === JSON.stringify(withBody8)
      || JSON.stringify(counts) === JSON.stringify(withoutBody8),
    `classify ${JSON.stringify(counts)}`);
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
