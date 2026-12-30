'use strict';
/* EN/DE quiz parity (audit-more slice-b, 2026-12-30).
   Effective view = LessonTranslations.overlay rules: a curated/reviewed
   side overlays its quiz (primary view: title+quiz only, same quiz);
   otherwise the shipped curriculum quiz shows. At train29/30 head the
   EN view showed 365/2432 German whys (86 lessons) and the DE view
   assessed 6 lessons with a different, older quiz. This test pins the
   repaired state and ratchets the remaining known-bad set: burn-down
   batches must shrink KNOWN_EN_GERMAN, never grow it. */
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const root = path.join(__dirname, '..');
const cur = require(path.join(
  root, 'android/app/src/main/assets/curriculum.json'));
const trans = require(path.join(
  root, 'android/app/src/main/assets/translations/djugend.json'));

const DE_STOP = new Set(('der die das und ist nicht ein eine einen einem einer den dem des mit für auf im am vom zum zur als auch sich es er sie wir ihr bei nach vor über unter durch wenn dann aber oder nur noch schon mehr sehr beim ans ins ums wie was wer wo warum welche welcher diesem diese dieser keine kein').split(' '));
const EN_STOP = new Set(('the and is not a an of to in for on with as by at from or if then but only more when what which this that these those you your yours we our they their he she it its be are was were do does can should would').split(' '));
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

function effectiveQuiz(lid, view) {
  const entry = trans.lessons[lid];
  const status = entry && entry.translationStatus
    ? entry.translationStatus[view] : '';
  const side = entry && entry[view];
  if ((status === 'curated' || status === 'reviewed')
      && side && Array.isArray(side.quiz)) return side.quiz;
  return cur.lessons[lid].quiz || [];
}

// Remaining EN-view German whys after the 2026-12-30 realignment:
// 6 en=missing + 18 absent-from-overlay lessons, 100 items after the
// 2026-12-30 burn-down batches (train34 combined 140, then train35
// german b-01..b-10 insert 10 lessons/40 items). Shrink only.
const KNOWN_EN_GERMAN = []; // safeguarding f-31/f-32/f-33/f-35 full EN sides (train37)

test('effective EN and DE quiz views both cover 2440 items', () => {
  for (const view of ['en', 'de']) {
    const n = Object.keys(cur.lessons)
      .reduce((sum, lid) => sum + effectiveQuiz(lid, view).length, 0);
    assert.equal(n, 2440, `${view} view items`);
  }
});

test('DE view has 0 English whys; EN view German whys pinned to known set', () => {
  const badDe = [];
  const badEn = [];
  let badEnItems = 0;
  for (const lid of Object.keys(cur.lessons)) {
    for (const q of effectiveQuiz(lid, 'de')) {
      if (lang(q.why) === 'en') badDe.push(lid);
    }
    const german = effectiveQuiz(lid, 'en')
      .filter((q) => lang(q.why) === 'de').length;
    if (german > 0) { badEn.push(lid); badEnItems += german; }
  }
  assert.deepEqual([...new Set(badDe)], []);
  assert.deepEqual(badEn.sort(), [...KNOWN_EN_GERMAN].sort());
  assert.equal(badEnItems, 0); // 16 - 16 safeguarding full EN sides (train37)
});

test('curated overlay quiz aligns with curriculum: count, correct, opts', () => {
  for (const [lid, entry] of Object.entries(trans.lessons)) {
    const shipped = cur.lessons[lid] && cur.lessons[lid].quiz;
    if (!shipped) continue; // dj-* lessons: no curriculum quiz
    for (const view of ['en', 'de']) {
      const status = entry.translationStatus
        ? entry.translationStatus[view] : '';
      const quiz = entry[view] && entry[view].quiz;
      if ((status !== 'curated' && status !== 'reviewed') || !quiz) continue;
      assert.equal(quiz.length, shipped.length, `${lid} ${view} count`);
      quiz.forEach((q, i) => {
        assert.equal(q.correct, shipped[i].correct, `${lid}[${i}] ${view} correct`);
        assert.equal(q.opts.length, shipped[i].opts.length, `${lid}[${i}] ${view} opts`);
        assert.equal(lang(q.why), view, `${lid}[${i}] ${view} why language`);
      });
    }
  }
});

test('realigned divergent lessons assess identically in EN and DE', () => {
  const ids = ['l7-11', 'l7-20', 'l7-24', 'l4-147', 'l4-158', 'l4-159',
    'l4-181', 'f-14', 'f-15', 'f-16', 'f-18', 'f-19', 'f-20', 'f-21', 'f-22'];
  for (const lid of ids) {
    const en = effectiveQuiz(lid, 'en');
    const de = effectiveQuiz(lid, 'de');
    assert.equal(en.length, cur.lessons[lid].quiz.length, `${lid} en count`);
    assert.equal(de.length, cur.lessons[lid].quiz.length, `${lid} de count`);
    en.forEach((q, i) => {
      assert.equal(lang(q.why), 'en', `${lid}[${i}] en why`);
      assert.equal(lang(de[i].why), 'de', `${lid}[${i}] de why`);
      assert.equal(q.correct, de[i].correct, `${lid}[${i}] correct parity`);
    });
  }
});
