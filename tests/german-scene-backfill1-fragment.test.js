// German scene backfill1 fragment: first scene cap/read batch.
// After german-body13 (train74) EN bodies are 313/313 complete for
// primary shape, but 177/240 body1..body11 lessons still ship
// primary-language German scene cap/read leaves in the EN side
// (1438 leaves; the other 63 lessons / 578 leaves already ship
// English scenes). This batch translates the first 40 residual
// lessons in body order, 342 leaves DE->EN. EN+DE in one commit:
// deBody is the German scene cap/read verbatim (evidence, never
// merged), enBody its structure-identical English translation.
// Disjoint files: fragment + this test only, both new. Holds
// before this fragment is merged and after it (simulation is
// idempotent); later backfill batches only shrink the residual.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const readJson = (rel) => JSON.parse(fs.readFileSync(path.join(root, rel), 'utf8'));

const curriculum = readJson('android/app/src/main/assets/curriculum.json');
const shipped = readJson('android/app/src/main/assets/translations/djugend.json');
const fragment = readJson('content/translation-fragments/german-scene-backfill1.json');

const TARGETS = [
  'f-06','f-07','f-08','f-09','f-10','f-11','f-17','f-22',
  'f-23','f-26','f-34','f-36','f-37','f-39','f-40','f-41',
  'f-42','f-43','f-44','f-45','f-46','f-47','f-48','b-01',
  'b-02','b-03','b-04','b-05','b-06','b-07','b-08','b-09',
  'b-10','a-01','a-02','a-03','a-04','a-05','a-06','a-07',
];
const RESIDUAL = [
  'f-06','f-07','f-08','f-09','f-10','f-11','f-17','f-22',
  'f-23','f-26','f-34','f-36','f-37','f-39','f-40','f-41',
  'f-42','f-43','f-44','f-45','f-46','f-47','f-48','b-01',
  'b-02','b-03','b-04','b-05','b-06','b-07','b-08','b-09',
  'b-10','a-01','a-02','a-03','a-04','a-05','a-06','a-07',
  'a-08','a-09','a-10','a-11','a-12','a-13','a-14','a-15',
  'a-16','a-17','a-18','a-19','a-20','a-21','a-22','a-23',
  'a-24','a-25','a-26','a-27','a-28','a-29','a-30','a-31',
  'a-32','a-33','a-34','a-35','a-36','a-37','a-38','a-39',
  'a-40','a-41','a-42','a-43','a-44','a-45','a-46','a-47',
  'a-48','a-49','a-50','a-51','a-52','a-53','a-54','a-55',
  'p-01','p-02','p-03','p-04','p-05','p-06','p-07','p-08',
  'p-09','p-10','p-11','p-12','p-13','p-14','p-15','p-16',
  'p-17','p-18','p-19','p-20','p-21','p-22','p-23','p-24',
  'p-25','p-26','p-27','p-28','p-29','p-30','p-31','p-32',
  'p-33','p-34','p-35','p-36','p-37','p-38','p-39','p-40',
  'p-41','p-42','p-43','p-44','p-45','p-46','p-47','p-48',
  'p-49','p-50','p-51','p-52','p-53','p-54','p-55','p-56',
  'p-57','p-58','p-59','p-60','p-61','p-62','p-63','p-64',
  'p-65','p-66','p-67','p-68','p-69','p-70','p-71','p-72',
  'p-73','p-74','p-75','p-76','p-77','p-78','p-79','p-80',
  'p-81','p-82','p-83','p-84','p-85','p-86','p-87','p-88',
  'p-89',
];

function sceneLeaves(side) {
  const out = [];
  for (const scene of side.scenes || []) out.push(scene.cap, scene.read);
  out.push(side.situationScene.cap, side.situationScene.read);
  return out;
}

function primaryScenes(lesson) {
  return {
    scenes: lesson.scenes.map((s) => ({ cap: s.cap, read: s.read })),
    situationScene: {
      cap: lesson.situationScene.cap, read: lesson.situationScene.read,
    },
  };
}

test('fragment carries exactly the first 40 residual lessons, 342 leaves', () => {
  assert.deepEqual(Object.keys(fragment.lessons), TARGETS);
  assert.deepEqual(RESIDUAL.slice(0, 40), TARGETS);
  assert.equal(RESIDUAL.length, 177);
  let translated = 0;
  for (const id of TARGETS) {
    assert.equal(shipped.lessons[id].primary, 'DE', `${id} DE-primary`);
    const { deBody, enBody } = fragment.lessons[id];
    assert.deepEqual(deBody, primaryScenes(curriculum.lessons[id]),
      `${id} deBody verbatim primary scenes`);
    const de = sceneLeaves(deBody);
    const en = sceneLeaves(enBody);
    assert.equal(en.length, de.length, `${id} EN shape identical`);
    for (let i = 0; i < de.length; i += 1) {
      translated += 1;
      assert.notEqual(en[i], de[i], `${id} leaf ${i} translated`);
      assert.equal(typeof en[i], 'string', `${id} leaf ${i} string`);
      assert.ok(!/[äöüÄÖÜß]/.test(en[i]), `${id} leaf ${i} no umlauts`);
      const digits = (s) => (s.match(/\d+(?:[.,-]\d+)*/g) || [])
        .map((d) => d.replace(',', '.'));
      assert.deepEqual(digits(en[i]), digits(de[i]),
        `${id} leaf ${i} numbers preserved`);
    }
  }
  assert.equal(translated, 342);
});

test('residual denominator: 177 lessons / 1438 German scene leaves at base', () => {
  // Every residual lesson ships EN cap/read equal to the German
  // primary (curriculum) at base, or equal to this fragment's
  // English after the merge; no third state for batch1 targets.
  let residualLeaves = 0;
  for (const id of RESIDUAL) {
    residualLeaves += sceneLeaves(primaryScenes(curriculum.lessons[id])).length;
  }
  assert.equal(residualLeaves, 1438);
  let germanShipped = 0;
  let englishShipped = 0;
  for (const id of TARGETS) {
    const shippedLeaves = sceneLeaves(shipped.lessons[id].en);
    const de = sceneLeaves(fragment.lessons[id].deBody);
    const en = sceneLeaves(fragment.lessons[id].enBody);
    if (JSON.stringify(shippedLeaves) === JSON.stringify(de)) germanShipped += 1;
    else if (JSON.stringify(shippedLeaves) === JSON.stringify(en)) englishShipped += 1;
    else assert.fail(`${id} shipped scenes neither German primary nor merged English`);
  }
  assert.ok(germanShipped === 40 || englishShipped === 40,
    `batch1 all-or-nothing merge state: german ${germanShipped} english ${englishShipped}`);
});

test('simulated merge: 1438 -> 1096 German scene leaves, bodies stay 313/313', () => {
  const merged = JSON.parse(JSON.stringify(shipped));
  for (const [id, lesson] of Object.entries(fragment.lessons)) {
    const en = merged.lessons[id].en;
    en.scenes = lesson.enBody.scenes.map((scene, i) => {
      const existing = (en.scenes && en.scenes[i]) || {};
      return { ...existing, cap: scene.cap, read: scene.read };
    });
    en.situationScene = { ...lesson.enBody.situationScene };
  }
  assert.equal(Object.keys(merged.lessons).length, 588);
  let germanLeaves = 0;
  let germanLessons = 0;
  for (const id of RESIDUAL) {
    const primary = sceneLeaves(primaryScenes(curriculum.lessons[id]));
    const en = sceneLeaves(merged.lessons[id].en);
    const stillGerman = en.filter((leaf, i) => leaf === primary[i]).length;
    germanLeaves += stillGerman;
    if (stillGerman > 0) germanLessons += 1;
  }
  // Batch1 targets contribute 0 after merge; later batches may
  // already have shrunk the residual further, never grown it.
  assert.ok(germanLeaves <= 1096, `German scene leaves ${germanLeaves} <= 1096`);
  assert.ok(germanLessons <= 137, `German scene lessons ${germanLessons} <= 137`);
  for (const id of TARGETS) {
    assert.deepEqual(sceneLeaves(merged.lessons[id].en),
      sceneLeaves(fragment.lessons[id].enBody), `${id} merged English scenes`);
    // visual/diagram keys on shipped scenes survive the merge recipe
    merged.lessons[id].en.scenes.forEach((scene, i) => {
      const before = shipped.lessons[id].en.scenes[i] || {};
      for (const key of ['visual', 'diagram']) {
        if (key in before) assert.deepEqual(scene[key], before[key]);
      }
    });
  }
  let full = 0;
  let dj = 0;
  for (const [id, entry] of Object.entries(merged.lessons)) {
    if (entry.primary !== 'DE') continue;
    if ('outcome' in entry.en) full += 1;
    else if (id.startsWith('dj-')) dj += 1;
  }
  assert.equal(full, 295);
  assert.equal(dj, 18);
  assert.equal(full + dj, 313);
});
