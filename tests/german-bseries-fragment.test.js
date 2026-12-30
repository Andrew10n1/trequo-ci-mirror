'use strict';
/* German b-series fragment (2026-12-30): curated EN title+quiz sides for
   the absent-from-overlay DE-primary lessons b-01..b-10 (goalkeeper /
   set-piece block). The fragment is the lane-owned source; the integrator
   creates the overlay entries in translations/djugend.json from it
   (primary DE, de side copied from curriculum, en side verbatim,
   translationStatus de=source/en=curated) and recomputes the count pins.
   This test holds before and after that merge: it pins fragment-to-
   curriculum alignment (count, correct index, option count), EN why
   language + 40-word floor, and that applying the fragment to the
   effective EN view removes exactly these 10 lessons / 40 items from
   the EN-view German-why set without touching the DE view. */
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const root = path.join(__dirname, '..');
const cur = require(path.join(
  root, 'android/app/src/main/assets/curriculum.json'));
const trans = require(path.join(
  root, 'android/app/src/main/assets/translations/djugend.json'));
const frag = require(path.join(
  root, 'content/translation-fragments/german-bseries-b01-b10.json'));

const IDS = ['b-01', 'b-02', 'b-03', 'b-04', 'b-05',
  'b-06', 'b-07', 'b-08', 'b-09', 'b-10'];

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

function effectiveQuiz(lid, view, lessons) {
  const entry = lessons[lid];
  const status = entry && entry.translationStatus
    ? entry.translationStatus[view] : '';
  const side = entry && entry[view];
  if ((status === 'curated' || status === 'reviewed')
      && side && Array.isArray(side.quiz)) return side.quiz;
  return cur.lessons[lid].quiz || [];
}

function germanWhySet(lessons) {
  const bad = [];
  let items = 0;
  for (const lid of Object.keys(cur.lessons)) {
    const german = effectiveQuiz(lid, 'en', lessons)
      .filter((q) => lang(q.why) === 'de').length;
    if (german > 0) { bad.push(lid); items += german; }
  }
  return { bad: bad.sort(), items };
}

test('fragment covers exactly b-01..b-10, aligned with curriculum quiz', () => {
  assert.deepEqual(Object.keys(frag.lessons).sort(), [...IDS].sort());
  let items = 0;
  for (const lid of IDS) {
    const en = frag.lessons[lid].en;
    const shipped = cur.lessons[lid].quiz;
    assert.ok(en.title && lang(en.title) !== 'de', `${lid} en title`);
    assert.equal(en.quiz.length, shipped.length, `${lid} count`);
    en.quiz.forEach((q, i) => {
      items += 1;
      assert.equal(q.correct, shipped[i].correct, `${lid}[${i}] correct`);
      assert.equal(q.opts.length, shipped[i].opts.length,
        `${lid}[${i}] opts`);
      assert.equal(lang(q.q), 'en', `${lid}[${i}] q language`);
      assert.equal(lang(q.why), 'en', `${lid}[${i}] why language`);
      assert.ok(q.why.split(/\s+/).length >= 40,
        `${lid}[${i}] why >= 40 words`);
      q.opts.forEach((opt, k) => {
        assert.notEqual(lang(opt), 'de', `${lid}[${i}] opt ${k} language`);
      });
    });
  }
  assert.equal(items, 40);
});

test('applying fragment removes b-01..b-10 (40 items) from EN German set', () => {
  const before = germanWhySet(trans.lessons);
  const merged = { ...trans.lessons };
  for (const lid of IDS) {
    if (!merged[lid]) {
      merged[lid] = {
        primary: 'DE',
        en: frag.lessons[lid].en,
        translationStatus: { de: 'source', en: 'curated' },
      };
    } else {
      // Post-merge: shipped EN side is the fragment, except quiz whys a
      // later content lane superseded with a longer EN why (train37
      // content-closer); title/q/opts/correct stay fragment-verbatim.
      const shipped = merged[lid].en; const fragEn = frag.lessons[lid].en;
      assert.equal(shipped.title, fragEn.title, `${lid} title`);
      assert.equal(shipped.quiz.length, fragEn.quiz.length, `${lid} quiz count`);
      shipped.quiz.forEach((q, i) => {
        assert.equal(q.q, fragEn.quiz[i].q, `${lid}[${i}] q`);
        assert.deepEqual(q.opts, fragEn.quiz[i].opts, `${lid}[${i}] opts`);
        assert.equal(q.correct, fragEn.quiz[i].correct, `${lid}[${i}] correct`);
        assert.equal(lang(q.why), 'en', `${lid}[${i}] why language`);
        assert.ok(q.why.split(/\s+/).length >= 40, `${lid}[${i}] why floor`);
      });
    }
  }
  const after = germanWhySet(merged);
  for (const lid of IDS) assert.ok(!after.bad.includes(lid), lid);
  const removed = before.bad.filter((lid) => !after.bad.includes(lid));
  if (before.bad.some((lid) => IDS.includes(lid))) {
    // Pre-merge base (dcbec33b): 140 items / 34 lessons -> 100 / 24.
    assert.deepEqual(removed, [...IDS].sort());
    assert.equal(before.items - after.items, 40);
  }
  // DE view untouched by the fragment: still 0 English whys.
  for (const lid of Object.keys(cur.lessons)) {
    for (const q of effectiveQuiz(lid, 'de', merged)) {
      assert.notEqual(lang(q.why), 'en', `${lid} de why`);
    }
  }
});
