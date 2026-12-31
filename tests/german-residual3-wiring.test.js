// German residual3: Coaching Feed chrome that was hardcoded English
// in LearnHub.renderFeed plus the feed status line (35 messages:
// 34 new strings_learn_catalogue entries + the initial
// "show more stories" text, which reuses the existing
// lint_a_learn_more_stories plural the toggle already read) now
// resolves EN (values == values-en) and DE (values-de) on the
// shipped surface. This test pins the denominator: every entry
// exists on both sides with identical format arguments, LearnHub
// references every entry, and none of the old English literals
// survives as a user-facing string in LearnHub. Two literals are
// deliberately not banned here because they belong to the next
// named residual: the reading-room "saved" badge prefix and a
// "Retry" button outside the feed.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

const learnHub = read(
  'android/app/src/main/java/com/pitchcraft/coach/LearnHub.java');
const learnHubText = read(
  'android/app/src/main/java/com/pitchcraft/coach/LearnHubText.java');
const enXml = read(
  'android/app/src/main/res/values/strings_learn_catalogue.xml');
const enUsXml = read(
  'android/app/src/main/res/values-en/strings_learn_catalogue.xml');
const deXml = read(
  'android/app/src/main/res/values-de/strings_learn_catalogue.xml');

// 34 strings for 35 messages (see header).
const STRINGS = [
  'learn_catalogue_feed_back',
  'learn_catalogue_feed_title',
  'learn_catalogue_feed_refreshing',
  'learn_catalogue_feed_refresh_icon',
  'learn_catalogue_feed_loading_title',
  'learn_catalogue_feed_loading_body',
  'learn_catalogue_feed_offline_title',
  'learn_catalogue_feed_empty_title',
  'learn_catalogue_feed_offline_body',
  'learn_catalogue_feed_empty_body',
  'learn_catalogue_feed_refresh',
  'learn_catalogue_feed_ranked_kicker',
  'learn_catalogue_feed_ranked_sub',
  'learn_catalogue_feed_read_badge',
  'learn_catalogue_feed_saved_badge',
  'learn_catalogue_feed_quick_read',
  'learn_catalogue_feed_saved_remove',
  'learn_catalogue_feed_save_reading_room',
  'learn_catalogue_feed_more_cd',
  'learn_catalogue_feed_fewer_cd',
  'learn_catalogue_feed_refresh_failed',
  'learn_catalogue_feed_no_connection',
  'learn_catalogue_feed_showing_cached_suffix',
  'learn_catalogue_feed_retry',
  'learn_catalogue_feed_hubs_title',
  'learn_catalogue_feed_hub_fifa_sub',
  'learn_catalogue_feed_hub_dfb_sub',
  'learn_catalogue_feed_hub_uefa_sub',
  'learn_catalogue_feed_hub_fa_sub',
  'learn_catalogue_feed_hub_official',
  'learn_catalogue_feed_status_last_updated',
  'learn_catalogue_feed_status_saved_checking',
  'learn_catalogue_feed_status_saved',
  'learn_catalogue_feed_status_updated',
];

function entryText(xml, name) {
  const re = new RegExp(
    `<string name="${name}"[^>]*>([\\s\\S]*?)</string>`);
  const match = xml.match(re);
  return match ? match[1] : null;
}

function formatArgs(text) {
  return [...text.matchAll(/%(\d+)\$([sd])/g)]
    .map((m) => `${m[1]}$${m[2]}`).sort();
}

test('residual3 denominator: 34 entries for 35 messages', () => {
  assert.equal(STRINGS.length, 34);
});

test('every entry exists EN+DE with identical format arguments', () => {
  for (const name of STRINGS) {
    const en = entryText(enXml, name);
    const de = entryText(deXml, name);
    assert.ok(en && en.trim(), `${name} missing/blank in values`);
    assert.ok(de && de.trim(), `${name} missing/blank in values-de`);
    assert.deepEqual(formatArgs(de), formatArgs(en),
      `${name} format args differ EN vs DE`);
    assert.notEqual(de.trim(), en.trim(),
      `${name} DE is silent English`);
  }
});

test('values and values-en stay identical for every entry', () => {
  for (const name of STRINGS) {
    assert.equal(entryText(enUsXml, name), entryText(enXml, name),
      `${name} values != values-en`);
  }
});

test('LearnHub references every entry on the shipped surface', () => {
  for (const name of STRINGS) {
    assert.ok(learnHub.includes(`R.string.${name}`),
      `LearnHub never reads R.string.${name}`);
  }
  // The reused plural now also drives the initial more-stories text.
  assert.ok(learnHub.includes('R.plurals.lint_a_learn_more_stories'));
  // The status line moved out of the pure helper into LearnHub so it
  // can read resources; the old English-only helper is gone.
  assert.ok(!learnHubText.includes('feedStatusText'),
    'LearnHubText still owns the English-only feed status line');
});

test('no old hardcoded English literal survives in LearnHub', () => {
  const banned = [
    '"\u2190 Learn"',
    '"Coaching Feed"',
    '"Refreshing\u2026"',
    '"\u21bb  Refresh feeds"',
    '"Loading coaching stories"',
    '"Checking the feeds now."',
    '"You are offline"',
    '"No cached articles yet"',
    '"Saved stories will appear here once you refresh while online."',
    '"Refresh while online to load coaching stories."',
    '"Refresh feeds"',
    '"RANKED FOR YOU"',
    '" stories \u00b7 recency',
    '"\u2713 read \u00b7 "',
    '"Quick read"',
    '"\u2605 Saved \u2014 tap to remove"',
    '"\u2606 Save for the reading room"',
    '"\u25b8 Show "',
    '"Show " + restCount',
    '"Show fewer stories"',
    '"Refresh failed"',
    '"No connection."',
    '" Showing your cached articles."',
    '"Official coaching hubs"',
    '"Official coaching education"',
    '"German FA coaching resources"',
    '"UEFA coaching and development"',
    '"England FA coaching education"',
    '"Official hub"',
    '"Last updated "',
    '"Showing saved articles"',
    '"Updated " + CoachingFeed',
  ];
  for (const literal of banned) {
    assert.ok(!learnHub.includes(literal),
      `hardcoded literal still in LearnHub: ${literal}`);
  }
});
