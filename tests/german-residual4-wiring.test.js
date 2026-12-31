// German residual4: article mission + reading room chrome that was
// hardcoded English in LearnHub.startMission/renderMissionSections/
// renderReadingRoom plus ArticleMission stage names, worked example,
// starters, rubric line/notes and the Coach K prompt template
// (48 messages, 48 new strings_learn_catalogue entries) now resolves
// EN (values == values-en) and DE (values-de) on the shipped
// surface. ArticleMission stays pure logic: stage ids, rubric note
// keys, and the prompt template passed in. Not banned here, named
// next residuals: ArticleWebActivity chrome (incl. the quoted
// "Done reading" button label), FeedCuration reason lines/tags, and
// the stored evidence "credit"/"general" data values (not rendered).
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

const learnHub = read(
  'android/app/src/main/java/com/pitchcraft/coach/LearnHub.java');
const articleMission = read(
  'android/app/src/main/java/com/pitchcraft/coach/ArticleMission.java');
const enXml = read(
  'android/app/src/main/res/values/strings_learn_catalogue.xml');
const enUsXml = read(
  'android/app/src/main/res/values-en/strings_learn_catalogue.xml');
const deXml = read(
  'android/app/src/main/res/values-de/strings_learn_catalogue.xml');

// 48 strings for 48 messages (see header).
const STRINGS = [
  'learn_catalogue_mission_back_feed',
  'learn_catalogue_mission_title',
  'learn_catalogue_mission_competency',
  'learn_catalogue_mission_worked_title',
  'learn_catalogue_mission_predict_title',
  'learn_catalogue_mission_predict_body',
  'learn_catalogue_mission_predict_hint',
  'learn_catalogue_mission_open_prediction',
  'learn_catalogue_mission_just_read',
  'learn_catalogue_mission_stage_guided',
  'learn_catalogue_mission_stage_try_own',
  'learn_catalogue_mission_stage_feedback',
  'learn_catalogue_mission_worked_example',
  'learn_catalogue_mission_starters',
  'learn_catalogue_mission_starter_principle',
  'learn_catalogue_mission_starter_condition',
  'learn_catalogue_mission_starter_match',
  'learn_catalogue_mission_finish_title',
  'learn_catalogue_mission_your_prediction',
  'learn_catalogue_mission_extraction_hint',
  'learn_catalogue_mission_application_hint',
  'learn_catalogue_mission_file_evidence',
  'learn_catalogue_mission_write_principle',
  'learn_catalogue_mission_rubric_line',
  'learn_catalogue_mission_note_mechanism',
  'learn_catalogue_mission_note_condition',
  'learn_catalogue_mission_note_application',
  'learn_catalogue_mission_filed',
  'learn_catalogue_mission_coachk_title',
  'learn_catalogue_mission_coachk_prompt',
  'learn_catalogue_mission_back_feed_button',
  'learn_catalogue_mission_skip_paywalled',
  'learn_catalogue_mission_in_progress',
  'learn_catalogue_mission_prediction_line',
  'learn_catalogue_mission_open_from_list',
  'learn_catalogue_mission_resurface_title',
  'learn_catalogue_mission_resurface_question',
  'learn_catalogue_mission_recall_hint',
  'learn_catalogue_mission_check_recall',
  'learn_catalogue_mission_original_extraction',
  'learn_catalogue_mission_write_remember',
  'learn_catalogue_mission_evidence_title',
  'learn_catalogue_mission_evidence_rubric',
  'learn_catalogue_mission_credit_suffix',
  'learn_catalogue_mission_reading_room_title',
  'learn_catalogue_mission_saved_reason',
  'learn_catalogue_mission_saved_gone',
  'learn_catalogue_mission_saved_source',
];

const BANNED = [
  "← Coaching Feed",
  "Article mission\"",
  "Worked extraction example",
  "Before you open it",
  "I predict this argues",
  "Open article with this prediction",
  "Just read it (no mission)",
  "Guided mission",
  "Try it your way",
  "Feedback + evidence",
  "The principle is…",
  "Finish your article mission",
  "Your prediction: ",
  "The principle, in my own words",
  "File extraction as evidence",
  "Write the principle in your own words first",
  "Extraction rubric ",
  "Name the mechanism",
  "Add the condition",
  "Filed under ",
  "Coach K challenge (copy",
  "Back to the feed",
  "paywalled / unreadable",
  "MISSION IN PROGRESS",
  "Resurface — from memory",
  "From memory, the principle was",
  "Check my recall",
  "Your original extraction: ",
  "Article mission evidence (",
  "Reading room — saved (",
  "no longer in the feed cache",
  "Challenge my article extraction",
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

test('residual4 denominator: 48 entries for 48 messages', () => {
  assert.equal(STRINGS.length, 48);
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
});

test('no old English literal survives in LearnHub or ArticleMission', () => {
  for (const literal of BANNED) {
    assert.ok(!learnHub.includes(literal),
      `LearnHub still hardcodes ${JSON.stringify(literal)}`);
    assert.ok(!articleMission.includes(literal),
      `ArticleMission still hardcodes ${JSON.stringify(literal)}`);
  }
  assert.ok(!articleMission.includes('stageName'));
  assert.ok(!articleMission.includes('WORKED_EXAMPLE'));
  assert.ok(!articleMission.includes('STARTERS'));
  assert.ok(articleMission.includes('noteKeys'));
});
