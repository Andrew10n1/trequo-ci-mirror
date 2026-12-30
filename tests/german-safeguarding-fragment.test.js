'use strict';
/* German safeguarding fragment (2026-12-30): FULL curated EN sides for
   the last 4 en-missing lessons f-31/f-32/f-33/f-35 (safeguarding +
   load/recovery), deliberately held out of the title+quiz burn-down
   batches. The fragment is the lane-owned source; the integrator fills
   the existing overlay entries in translations/djugend.json from it
   (primary DE and de source side untouched, en side verbatim,
   translationStatus de=source/en=curated) and recomputes the pins
   (EN-view German whys 16/2440 -> 0/2440, KNOWN_EN_GERMAN 4 -> 0,
   enMissingDeSource 4 -> 0, deSourceEnCurated 309 -> 313).
   This test holds before and after that merge: full-side structure
   parity with the DE source side (same keys, array lengths, node
   ids/geometry; only string leaves translated), quiz alignment with
   the shipped curriculum (count, correct index, option count), EN
   language + 40-word why floor, safeguarding absolutes present in EN,
   and applying the fragment empties the EN-view German-why set
   without touching the DE view. */
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const root = path.join(__dirname, '..');
const cur = require(path.join(
  root, 'android/app/src/main/assets/curriculum.json'));
const trans = require(path.join(
  root, 'android/app/src/main/assets/translations/djugend.json'));
const frag = require(path.join(
  root, 'content/translation-fragments/german-safeguarding.json'));

const IDS = ['f-31', 'f-32', 'f-33', 'f-35'];
const FIELDS = ['title', 'outcome', 'teachingPoints', 'professional',
  'practicalTask', 'transferChallenge', 'scenes', 'situationScene',
  'critique', 'apply', 'quiz', 'whyItMatters'];
// Structural string leaves that must stay identical to the DE side.
const ENUM_KEYS = new Set(['type', 'basis', 'locator', 'role', 'id',
  'from', 'to']);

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

function leaves(value, key, out) {
  const acc = out || [];
  if (typeof value === 'string') {
    if (value.trim()) acc.push([key, value]);
  } else if (Array.isArray(value)) {
    value.forEach((item) => leaves(item, key, acc));
  } else if (value && typeof value === 'object') {
    for (const k of Object.keys(value)) leaves(value[k], k, acc);
  }
  return acc;
}

function assertParity(de, en, where) {
  assert.equal(typeof en, typeof de, `${where} type`);
  if (Array.isArray(de)) {
    assert.ok(Array.isArray(en), `${where} array`);
    assert.equal(en.length, de.length, `${where} length`);
    de.forEach((item, i) => assertParity(item, en[i], `${where}[${i}]`));
  } else if (de && typeof de === 'object') {
    assert.deepEqual(Object.keys(en), Object.keys(de), `${where} keys`);
    for (const k of Object.keys(de)) {
      assertParity(de[k], en[k], `${where}.${k}`);
    }
  } else if (typeof de !== 'string') {
    assert.equal(en, de, `${where} non-string leaf unchanged`);
  }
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

test('fragment covers exactly f-31/f-32/f-33/f-35 with full EN sides', () => {
  assert.deepEqual(Object.keys(frag.lessons).sort(), [...IDS].sort());
  let items = 0;
  for (const lid of IDS) {
    const en = frag.lessons[lid].en;
    const de = trans.lessons[lid].de;
    assert.deepEqual(Object.keys(en), FIELDS, `${lid} full fields`);
    assertParity(de, en, lid);
    // Every translated leaf reads English; structural enums unchanged.
    for (const [key, text] of leaves(en)) {
      if (ENUM_KEYS.has(key)) continue;
      assert.notEqual(lang(text), 'de', `${lid} ${key}: ${text.slice(0, 60)}`);
      assert.ok(!/[äöüß]/.test(text), `${lid} ${key} umlaut: ${text}`);
    }
    const shipped = cur.lessons[lid].quiz;
    assert.equal(en.quiz.length, shipped.length, `${lid} quiz count`);
    en.quiz.forEach((q, i) => {
      items += 1;
      assert.equal(q.correct, shipped[i].correct, `${lid}[${i}] correct`);
      assert.equal(q.opts.length, shipped[i].opts.length,
        `${lid}[${i}] opts`);
      assert.equal(lang(q.q), 'en', `${lid}[${i}] q language`);
      assert.equal(lang(q.why), 'en', `${lid}[${i}] why language`);
      assert.ok(q.why.split(/\s+/).length >= 40,
        `${lid}[${i}] why >= 40 words`);
    });
  }
  assert.equal(items, 16);
});

test('safeguarding absolutes survive translation (no weakening)', () => {
  const text = (lid) => JSON.stringify(frag.lessons[lid].en);
  // f-31: never investigate, no secrecy promise, report same day.
  assert.match(text('f-31'), /never investigates/);
  assert.match(text('f-31'), /promise no secrecy/);
  assert.match(text('f-31'), /that same evening/);
  assert.match(text('f-31'), /all concerns and decides everything/);
  // f-32: report on concern, not certainty; never confront.
  assert.match(text('f-32'), /report on concern, not on certainty/);
  assert.match(text('f-32'), /Reporting comes before confronting — always/);
  assert.match(text('f-32'), /without a single interpretation/);
  // f-33: two adults always, no lone rides, no private chats.
  assert.match(text('f-33'), /two adults are always present/);
  assert.match(text('f-33'), /no child rides alone with one adult/);
  assert.match(text('f-33'), /no private one-to-one chats with minors/i);
  // f-35: health before score, signs before injuries.
  assert.match(text('f-35'), /health comes before the score/);
  assert.match(text('f-35'), /before they become injuries/);
});

test('applying fragment empties EN German set (16/2440 -> 0/2440)', () => {
  const before = germanWhySet(trans.lessons);
  const merged = { ...trans.lessons };
  for (const lid of IDS) {
    const entry = merged[lid];
    const status = entry && entry.translationStatus
      ? entry.translationStatus.en : '';
    if (!entry || status !== 'curated') {
      merged[lid] = {
        ...(entry || { primary: 'DE' }),
        en: frag.lessons[lid].en,
        translationStatus: { de: 'source', en: 'curated' },
      };
    } else {
      // Post-merge: shipped EN side must be the fragment verbatim.
      assert.deepEqual(entry.en, frag.lessons[lid].en,
        `${lid} merged en side equals fragment`);
    }
  }
  const after = germanWhySet(merged);
  assert.deepEqual(after.bad, []);
  assert.equal(after.items, 0);
  if (before.bad.some((lid) => IDS.includes(lid))) {
    // Pre-merge base (a715ac80): 16 items / 4 lessons, safeguarding
    // only -> 0 / 0. KNOWN_EN_GERMAN empties.
    assert.deepEqual(before.bad, [...IDS].sort());
    assert.equal(before.items, 16);
  }
  // DE view untouched by the fragment: still 0 English whys.
  for (const lid of Object.keys(cur.lessons)) {
    for (const q of effectiveQuiz(lid, 'de', merged)) {
      assert.notEqual(lang(q.why), 'en', `${lid} de why`);
    }
  }
});
