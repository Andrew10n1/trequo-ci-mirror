// German body13 fragment: closing batch for DE-primary EN bodies.
// After body12 (ready, rides train73) the count is 284/313
// candidate; the remaining 29 are the 11 title+quiz+visual-scenes
// lessons f-16,f-18,f-19,f-20,f-21,f-24,f-25,f-27,f-28,f-29,f-30
// (complete EN bodies authored here, scene/situationScene cap/read
// and whyItMatters text translated, only whyItMatters.basis stays
// verbatim) plus the 18 dj lessons dj-1..dj-18, which are not in
// curriculum.json: their DE primary shape is title/claim/parts
// {why,example,check,lookFor} and the shipped EN side already
// carries title plus translated claim+parts and an EN-only quiz,
// so their deBody/enBody here pin claim+parts completeness and
// the merge is idempotent for dj. EN+DE in one commit: deBody is
// the DE-primary body verbatim (evidence, never merged), enBody
// its structure-identical English translation. Disjoint from
// body1..body12. Holds before body12 lands, after it lands, and
// after this fragment is merged (simulation is idempotent); the
// 313/313 closing count needs the body12 fragment present.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const readJson = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));

const curriculum = readJson('android/app/src/main/assets/curriculum.json');
const shipped = readJson('android/app/src/main/assets/translations/djugend.json');
const fragment = readJson('content/translation-fragments/german-body13.json');
const earlierBodies = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11].map((n) =>
  readJson(`content/translation-fragments/german-body${n}.json`));
const body12Path = 'content/translation-fragments/german-body12.json';
const body12 = fs.existsSync(path.join(root, body12Path)) ? readJson(body12Path) : null;
const labels = [2, 3, 4, 5, 6].map((n) =>
  readJson(`content/translation-fragments/german-visual-labels${n}.json`));

const F_TARGETS = ['f-16', 'f-18', 'f-19', 'f-20', 'f-21', 'f-24', 'f-25',
  'f-27', 'f-28', 'f-29', 'f-30'];
const DJ_TARGETS = Array.from({ length: 18 }, (_, i) => `dj-${i + 1}`);
const TARGETS = [...F_TARGETS, ...DJ_TARGETS];
const BODY12_TARGETS = ['f-01', 'f-02', 'f-03', 'f-04', 'f-05', 'f-12', 'f-13',
  'f-14', 'f-15', ...Array.from({ length: 31 }, (_, i) => `p-${i + 90}`)];
const BODY_FIELDS = ['outcome', 'teachingPoints', 'professional', 'practicalTask',
  'transferChallenge', 'critique', 'apply', 'whyItMatters'];

function primaryBody(lesson) {
  const body = {};
  for (const field of BODY_FIELDS) body[field] = lesson[field];
  body.scenes = lesson.scenes.map((s) => ({ cap: s.cap, read: s.read }));
  body.situationScene = { cap: lesson.situationScene.cap, read: lesson.situationScene.read };
  return body;
}

function djBody(side) {
  return {
    claim: side.claim,
    parts: {
      why: side.parts.why, example: side.parts.example,
      check: side.parts.check, lookFor: side.parts.lookFor,
    },
  };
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

test('fragment carries exactly the closing 29 lessons with EN+DE bodies', () => {
  assert.deepEqual(Object.keys(fragment.lessons), TARGETS);
  const earlier = earlierBodies.flatMap((b) => Object.keys(b.lessons));
  assert.equal(TARGETS.filter((id) => earlier.includes(id)).length, 0);
  assert.equal(TARGETS.filter((id) => BODY12_TARGETS.includes(id)).length, 0);
  let translated = 0;
  let verbatim = 0;
  for (const id of F_TARGETS) {
    const { deBody, enBody } = fragment.lessons[id];
    assert.deepEqual(deBody, primaryBody(curriculum.lessons[id]), `${id} deBody verbatim`);
    const de = leaves(deBody, '', new Map());
    const en = leaves(enBody, '', new Map());
    assert.deepEqual([...en.keys()], [...de.keys()], `${id} EN shape identical`);
    for (const [key, deValue] of de) {
      const enValue = en.get(key);
      if (key === '.whyItMatters.basis') {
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
  assert.equal(translated, 425);
  assert.equal(verbatim, 11);
  // dj lessons: not in curriculum, primary shape title/claim/parts;
  // shipped EN claim+parts already complete, pinned leaf-for-leaf.
  let djLeaves = 0;
  for (const id of DJ_TARGETS) {
    assert.equal(curriculum.lessons[id], undefined, `${id} not in curriculum`);
    const entry = shipped.lessons[id];
    assert.equal(entry.primary, 'DE');
    assert.deepEqual(Object.keys(entry.de).sort(), ['claim', 'parts', 'title']);
    assert.deepEqual(Object.keys(entry.de.parts).sort(),
      ['check', 'example', 'lookFor', 'why']);
    const { deBody, enBody } = fragment.lessons[id];
    assert.deepEqual(deBody, djBody(entry.de), `${id} deBody verbatim primary`);
    assert.deepEqual(enBody, djBody(entry.en), `${id} enBody equals shipped EN claim+parts`);
    const de = leaves(deBody, '', new Map());
    const en = leaves(enBody, '', new Map());
    assert.deepEqual([...en.keys()], [...de.keys()], `${id} EN shape identical`);
    for (const [key, deValue] of de) {
      djLeaves += 1;
      const enValue = en.get(key);
      assert.notEqual(enValue, deValue, `${id}${key} translated`);
      assert.ok(!/[äöüÄÖÜß]/.test(enValue), `${id}${key} no German umlauts`);
    }
    assert.ok(Array.isArray(entry.en.parts.quiz), `${id} EN quiz already shipped`);
  }
  assert.equal(djLeaves, 90);
});

function classify(lessons) {
  const counts = { full: 0, titleQuiz: 0, titleQuizScenes: 0, dj: 0, other: 0 };
  for (const [id, entry] of Object.entries(lessons)) {
    if (entry.primary !== 'DE') continue;
    const keys = Object.keys(entry.en).sort().join(',');
    if ('outcome' in entry.en) counts.full += 1;
    else if (keys === 'quiz,title') counts.titleQuiz += 1;
    else if (keys === 'quiz,scenes,title') counts.titleQuizScenes += 1;
    else if (keys === 'claim,parts,title' && id.startsWith('dj-')) counts.dj += 1;
    else counts.other += 1;
  }
  return counts;
}

test('targets are the closing 29 residual lessons after body12', () => {
  const shippedCounts = classify(shipped.lessons);
  const residual = Object.keys(shipped.lessons).filter((id) => {
    const entry = shipped.lessons[id];
    return entry.primary === 'DE' && !('outcome' in entry.en);
  });
  if (shippedCounts.full === 244) {
    // Base 2e0380ed: body12 not yet landed/merged.
    assert.deepEqual(shippedCounts,
      { full: 244, titleQuiz: 11, titleQuizScenes: 40, dj: 18, other: 0 });
    assert.equal(residual.length, 69);
    assert.deepEqual(
      residual.filter((id) => !TARGETS.includes(id) && !BODY12_TARGETS.includes(id)), []);
    assert.deepEqual(TARGETS.filter((id) => !residual.includes(id)), []);
  } else if (shippedCounts.full === 284) {
    // Body12 merged, body13 not yet: residual is exactly this batch.
    assert.deepEqual(shippedCounts,
      { full: 284, titleQuiz: 0, titleQuizScenes: 11, dj: 18, other: 0 });
    assert.deepEqual([...residual].sort(), [...TARGETS].sort());
  } else if (shippedCounts.full === 295) {
    // Body12+body13 merged: only dj shape remains without outcome.
    assert.deepEqual(shippedCounts,
      { full: 295, titleQuiz: 0, titleQuizScenes: 0, dj: 18, other: 0 });
    assert.deepEqual([...residual].sort(), [...DJ_TARGETS].sort());
  }
  for (const id of TARGETS) assert.equal(shipped.lessons[id].primary, 'DE');
});

test('simulated body12+body13 merge closes DE-primary EN bodies at 313/313', () => {
  const merged = JSON.parse(JSON.stringify(shipped));
  for (const labelFragment of labels) {
    for (const [id, lesson] of Object.entries(labelFragment.lessons)) {
      merged.lessons[id].en.scenes = JSON.parse(JSON.stringify(lesson.enScenes));
    }
  }
  const bodyFragments = body12
    ? [...earlierBodies, body12, fragment] : [...earlierBodies, fragment];
  for (const bodyFragment of bodyFragments) {
    for (const [id, lesson] of Object.entries(bodyFragment.lessons)) {
      const en = merged.lessons[id].en;
      if (id.startsWith('dj-')) {
        en.claim = lesson.enBody.claim;
        for (const k of ['why', 'example', 'check', 'lookFor']) {
          en.parts[k] = lesson.enBody.parts[k];
        }
        continue;
      }
      for (const field of BODY_FIELDS) en[field] = lesson.enBody[field];
      en.scenes = lesson.enBody.scenes.map((scene, i) => {
        const existing = (en.scenes && en.scenes[i]) || {};
        return { ...existing, cap: scene.cap, read: scene.read };
      });
      en.situationScene = { ...lesson.enBody.situationScene };
    }
  }
  assert.equal(Object.keys(merged.lessons).length, 588);
  const counts = classify(merged.lessons);
  if (body12) {
    // 295 outcome-bearing full bodies + 18 dj complete-for-shape.
    assert.deepEqual(counts,
      { full: 295, titleQuiz: 0, titleQuizScenes: 0, dj: 18, other: 0 });
    assert.equal(counts.full + counts.dj, 313);
  } else {
    // Without the body12 fragment the closing count cannot be
    // claimed here; body13 alone reaches 255 full + 18 dj.
    assert.deepEqual(counts,
      { full: 255, titleQuiz: 11, titleQuizScenes: 29, dj: 18, other: 0 });
  }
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
  for (const id of F_TARGETS) {
    assert.equal(merged.lessons[id].en.outcome, fragment.lessons[id].enBody.outcome);
    assert.deepEqual(merged.lessons[id].en.whyItMatters,
      fragment.lessons[id].enBody.whyItMatters);
    assert.equal(merged.lessons[id].en.scenes[0].cap,
      fragment.lessons[id].enBody.scenes[0].cap);
    assert.notEqual(merged.lessons[id].en.scenes[0].cap,
      fragment.lessons[id].deBody.scenes[0].cap);
  }
  for (const id of DJ_TARGETS) {
    assert.equal(merged.lessons[id].en.claim, fragment.lessons[id].enBody.claim);
    assert.deepEqual(djBody(merged.lessons[id].en), fragment.lessons[id].enBody);
    assert.ok(Array.isArray(merged.lessons[id].en.parts.quiz),
      `${id} quiz preserved by merge`);
  }
});
