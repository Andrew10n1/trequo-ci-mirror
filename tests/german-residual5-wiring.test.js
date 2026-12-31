// German residual5: article viewer chrome (ArticleWebActivity Back /
// Open in browser / Done reading / Can't read) plus the feed's
// generated text (FeedCuration age forms, reason templates, 12 tag
// names + general competency, 4 weak-axis names) was hardcoded
// English under the translated feed. 29 new strings_learn_catalogue
// entries EN+DE, the age date now formats in the view language, and
// the DE mission hint quotes the German button label. Tag/axis ids
// stay internal; only display names localise. Pressing and Feed are
// German loanwords, identical to EN by design and pinned as such.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');
const J = 'android/app/src/main/java/com/pitchcraft/coach/';
const learnHub = read(J + 'LearnHub.java');
const articleWeb = read(J + 'ArticleWebActivity.java');
const feedCuration = read(J + 'FeedCuration.java');
const articleMission = read(J + 'ArticleMission.java');
const enXml = read('android/app/src/main/res/values/strings_learn_catalogue.xml');
const enUsXml = read('android/app/src/main/res/values-en/strings_learn_catalogue.xml');
const deXml = read('android/app/src/main/res/values-de/strings_learn_catalogue.xml');

const STRINGS = [
  'learn_catalogue_article_back', 'learn_catalogue_article_open_browser',
  'learn_catalogue_article_done_reading', 'learn_catalogue_article_cant_read',
  'learn_catalogue_feed_age_today', 'learn_catalogue_feed_age_just_now',
  'learn_catalogue_feed_age_minutes', 'learn_catalogue_feed_age_hours',
  'learn_catalogue_feed_age_days', 'learn_catalogue_feed_reason_for_your_work',
  'learn_catalogue_feed_reason_exercises', 'learn_catalogue_feed_reason_fallback',
  'learn_catalogue_feed_tag_pressing', 'learn_catalogue_feed_tag_build_up',
  'learn_catalogue_feed_tag_defending', 'learn_catalogue_feed_tag_transitions',
  'learn_catalogue_feed_tag_set_pieces', 'learn_catalogue_feed_tag_goalkeeping',
  'learn_catalogue_feed_tag_analysis', 'learn_catalogue_feed_tag_session_design',
  'learn_catalogue_feed_tag_leadership', 'learn_catalogue_feed_tag_youth_development',
  'learn_catalogue_feed_tag_match_management', 'learn_catalogue_feed_tag_recruitment',
  'learn_catalogue_feed_tag_general', 'learn_catalogue_feed_axis_observation',
  'learn_catalogue_feed_axis_interpretation', 'learn_catalogue_feed_axis_falsification',
  'learn_catalogue_feed_axis_principle',
];
const LOANWORDS = new Set([
  'learn_catalogue_feed_tag_pressing', 'learn_catalogue_feed_reason_fallback']);

function entries(xml) {
  const out = new Map();
  for (const m of xml.matchAll(/<string name="([^"]+)"[^>]*>([^<]*)<\/string>/g)) {
    out.set(m[1], m[2]);
  }
  return out;
}
const en = entries(enXml);
const de = entries(deXml);
const args = (s) => [...s.matchAll(/%\d+\$[sd]/g)].map((m) => m[0]).sort();

test('denominator: 29 entries present EN+DE, values == values-en', () => {
  assert.equal(STRINGS.length, 29);
  assert.equal(enXml, enUsXml);
  for (const name of STRINGS) {
    assert.ok(en.has(name), `EN missing ${name}`);
    assert.ok(de.has(name), `DE missing ${name}`);
    assert.deepEqual(args(en.get(name)), args(de.get(name)), `args ${name}`);
    if (!LOANWORDS.has(name)) assert.notEqual(en.get(name), de.get(name), name);
  }
  assert.equal(de.get('learn_catalogue_feed_tag_pressing'), 'Pressing');
  assert.equal(de.get('learn_catalogue_feed_reason_fallback'), 'Feed');
});

test('EN wording byte-identical to the old hardcoded literals', () => {
  assert.equal(en.get('learn_catalogue_article_back'), 'Back');
  assert.equal(en.get('learn_catalogue_article_open_browser'), 'Open in browser');
  assert.equal(en.get('learn_catalogue_article_done_reading'),
    'Done reading — extract the principle');
  assert.equal(en.get('learn_catalogue_article_cant_read'),
    "Can\\'t read this — skip, no penalty");
  assert.equal(en.get('learn_catalogue_feed_age_minutes'), '%1$dm ago');
  assert.equal(en.get('learn_catalogue_feed_reason_for_your_work'),
    'For your %1$s work');
  assert.equal(en.get('learn_catalogue_feed_tag_set_pieces'), 'set pieces');
  assert.equal(en.get('learn_catalogue_feed_axis_falsification'), 'falsification');
});

test('every entry is wired on the shipped surface', () => {
  const wired = articleWeb + learnHub;
  for (const name of STRINGS) {
    assert.ok(wired.includes('R.string.' + name), `unwired ${name}`);
  }
  assert.ok(learnHub.includes('feedLabels()'));
  assert.ok(learnHub.includes('feedTagLabels(item.tags)'));
  assert.ok(feedCuration.includes('labels.dateLocale'));
  assert.ok(articleMission.includes('String competencyLabel'));
});

test('no old literal survives in viewer or curation generation', () => {
  for (const lit of ['"Back"', '"Open in browser"',
      '"Done reading — extract the principle"',
      '"Can\'t read this — skip, no penalty"']) {
    assert.ok(!articleWeb.includes(lit), lit);
  }
  for (const lit of ['return "today"', 'return "just now"', '"m ago"',
      '"h ago"', '"d ago"', '"For your "', '"Exercises "', '? "Feed"',
      'Locale.UK).format']) {
    assert.ok(!feedCuration.includes(lit), lit);
  }
  assert.ok(!deXml.includes('„Done reading“'));
  assert.ok(deXml.includes('„Fertig gelesen“'));
});

test('tag switch covers every TOPICS id plus general', () => {
  const topics = [...feedCuration.matchAll(/\{"([a-z][a-z -]*)",/g)]
    .map((m) => m[1]);
  assert.equal(topics.length, 12);
  for (const id of [...topics, 'general']) {
    assert.ok(learnHub.includes(`case "${id}":`), `no display case ${id}`);
  }
});
