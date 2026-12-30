// Content64: D-Jugend graded quiz — 2 items per lesson (36), DE primary in
// the track file, EN structured mirror in the translation overlay. The EN
// assertions are fail-closed: an unsynced overlay fails here instead of
// silently shipping a German-only quiz.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.join(__dirname, "..");
const read = (p) => fs.readFileSync(path.join(root, p), "utf8");
const words = (s) => (s || "").trim().split(/\s+/).filter(Boolean).length;

test("every D-Jugend lesson carries exactly 2 graded quiz items (36 total)", () => {
  const track = JSON.parse(read("content/djugend/djugend-track.json"));
  assert.equal(track.lessons.length, 18);
  const questions = new Set();
  const correctCounts = [0, 0, 0, 0];
  let items = 0;
  for (const lesson of track.lessons) {
    assert.equal(lesson.quiz.length, 2, lesson.id);
    for (const item of lesson.quiz) {
      items++;
      assert.ok(item.q.trim(), lesson.id);
      assert.ok(!questions.has(item.q), `duplicate question ${lesson.id}`);
      questions.add(item.q);
      assert.equal(item.opts.length, 4, lesson.id);
      for (const opt of item.opts) assert.ok(opt.trim(), lesson.id);
      assert.ok(item.correct >= 0 && item.correct < 4, lesson.id);
      correctCounts[item.correct]++;
      assert.ok(words(item.why) >= 40, `${lesson.id} why ${words(item.why)}w < 40w`);
    }
  }
  assert.equal(items, 36);
  // Balanced answer positions: no index is a guessing shortcut.
  assert.deepEqual(correctCounts, [9, 9, 9, 9]);
});

test("shipped asset is byte-identical to the content track file", () => {
  assert.equal(
    read("android/app/src/main/assets/djugend_track.json"),
    read("content/djugend/djugend-track.json"));
});

test("EN quiz mirror in the overlay matches DE structure and answer index", () => {
  const track = JSON.parse(read("content/djugend/djugend-track.json"));
  const translations = JSON.parse(
    read("android/app/src/main/assets/translations/djugend.json"));
  let items = 0;
  for (const lesson of track.lessons) {
    const enQuiz = translations.lessons[lesson.id].en.parts.quiz;
    assert.ok(Array.isArray(enQuiz), `${lesson.id} EN quiz missing (overlay sync owed)`);
    assert.equal(enQuiz.length, lesson.quiz.length, lesson.id);
    enQuiz.forEach((enItem, i) => {
      items++;
      assert.ok(enItem.q.trim(), lesson.id);
      assert.equal(enItem.opts.length, 4, lesson.id);
      assert.equal(enItem.correct, lesson.quiz[i].correct, lesson.id);
      assert.ok(words(enItem.why) >= 40, `${lesson.id} EN why < 40w`);
    });
  }
  assert.equal(items, 36);
});

test("quiz is wired into the lesson drawer and the language sheet", () => {
  const track = read("android/app/src/main/java/com/pitchcraft/coach/DJugendTrack.java");
  assert.match(track, /addQuiz\(body, l\)/);
  assert.match(track, /quizChoices/);
  const language = read("android/app/src/main/java/com/pitchcraft/coach/DJugendLanguage.java");
  assert.match(language, /addField\("quiz", quizDe\)/);
  assert.match(language, /parts\.optJSONArray\("quiz"\)/);
});
