// German residual2: Learn catalogue/track/revision chrome that was
// hardcoded English in LearnHub (18 messages, 19 resource entries:
// chapter expand/collapse are two plurals for one message) now reads
// strings_learn_catalogue in EN (values == values-en) and DE
// (values-de). This test pins the denominator: every entry exists on
// both sides with identical format arguments, LearnHub references
// every entry, and none of the old English literals survives as a
// user-facing string in LearnHub.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

const learnHub = read(
  'android/app/src/main/java/com/pitchcraft/coach/LearnHub.java');
const enXml = read(
  'android/app/src/main/res/values/strings_learn_catalogue.xml');
const enUsXml = read(
  'android/app/src/main/res/values-en/strings_learn_catalogue.xml');
const deXml = read(
  'android/app/src/main/res/values-de/strings_learn_catalogue.xml');

// 16 strings + 3 plurals = 19 entries for 18 messages.
const STRINGS = [
  'learn_catalogue_coachk_evidence',
  'learn_catalogue_coachk_evidence_sub',
  'learn_catalogue_unlock_toast',
  'learn_catalogue_track_photo_cd',
  'learn_catalogue_idea_label',
  'learn_catalogue_sources_label',
  'learn_catalogue_sources_detail',
  'learn_catalogue_format_label',
  'learn_catalogue_practice_task',
  'learn_catalogue_chapter_label',
  'learn_catalogue_locked_hint_numbered',
  'learn_catalogue_locked_hint',
  'learn_catalogue_unlock_lesson_toast',
  'learn_catalogue_review_cd',
  'learn_catalogue_review_from_cd',
  'learn_catalogue_revision_more_cd',
];
const PLURALS = [
  'learn_catalogue_chapter_cd_expand',
  'learn_catalogue_chapter_cd_collapse',
  'learn_catalogue_revision_due_cd',
];

function entryText(xml, kind, name) {
  const re = new RegExp(
    `<${kind} name="${name}"[^>]*>([\\s\\S]*?)</${kind}>`);
  const match = xml.match(re);
  return match ? match[1] : null;
}

function formatArgs(text) {
  return [...text.matchAll(/%(\d+)\$([sd])/g)]
    .map((m) => `${m[1]}$${m[2]}`).sort();
}

test('residual2 denominator: 16 strings + 3 plurals = 19 entries', () => {
  assert.equal(STRINGS.length, 16);
  assert.equal(PLURALS.length, 3);
  assert.equal(STRINGS.length + PLURALS.length, 19);
});

test('every entry exists EN+DE with identical format arguments', () => {
  for (const [kind, names] of [['string', STRINGS], ['plurals', PLURALS]]) {
    for (const name of names) {
      const en = entryText(enXml, kind, name);
      const de = entryText(deXml, kind, name);
      assert.ok(en && en.trim(), `${name} missing/blank in values`);
      assert.ok(de && de.trim(), `${name} missing/blank in values-de`);
      assert.deepEqual(formatArgs(de), formatArgs(en),
        `${name} format args differ EN vs DE`);
      if (kind === 'plurals') {
        for (const [label, xml] of [['EN', en], ['DE', de]]) {
          assert.ok(xml.includes('quantity="one"'),
            `${name} ${label} lacks quantity=one`);
          assert.ok(xml.includes('quantity="other"'),
            `${name} ${label} lacks quantity=other`);
        }
      }
    }
  }
});

test('values and values-en stay identical for every entry', () => {
  for (const [kind, names] of [['string', STRINGS], ['plurals', PLURALS]]) {
    for (const name of names) {
      assert.equal(entryText(enUsXml, kind, name),
        entryText(enXml, kind, name), `${name} values != values-en`);
    }
  }
});

test('LearnHub references every entry on the shipped surface', () => {
  for (const name of STRINGS) {
    assert.ok(learnHub.includes(`R.string.${name}`),
      `LearnHub never reads R.string.${name}`);
  }
  for (const name of PLURALS) {
    assert.ok(learnHub.includes(`R.plurals.${name}`),
      `LearnHub never reads R.plurals.${name}`);
  }
});

test('no old hardcoded English literal survives in LearnHub', () => {
  const banned = [
    '"Coach K\'s evidence"',
    '"What your saved work says about the next step"',
    '"Finish " + LessonGate.nameOf',
    '" to unlock " + entry.nextLessonTitle',
    '"Track " + track.optInt("num")',
    '"THE IDEA"',
    '"SOURCES"',
    '" Each lesson lists its own citations."',
    '"FORMAT"',
    '"Practice task for this track"',
    '"CHAPTER " + (c + 1)',
    '"Chapter " + (c + 1)',
    '" lessons. Tap to "',
    '"finish " + String.format',
    '"finish " + prevName + " first"',
    '"Finish " + prevName + " to unlock this lesson."',
    '"Revision due, " + due.size()',
    '"Review " + title',
    '"and " + (due.size() - shown) + " more, oldest first"',
  ];
  for (const literal of banned) {
    assert.ok(!learnHub.includes(literal),
      `hardcoded literal still in LearnHub: ${literal}`);
  }
});
