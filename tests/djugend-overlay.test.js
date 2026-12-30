// Content66: D-Jugend DE overlay parity 12/18 -> 18/18, divergence 2 -> 0.
// The translation overlay claims de:"source" for all 18 lessons, but
// dj-13..18 shipped with no DE side at all (DE lived only in the track
// file) and dj-9/dj-12 had already drifted one word each from the track
// source. The EN side of dj-13..18 was also abridged: whole sentences of
// the DE why/example were dropped. This batch adds the exact DE side,
// realigns dj-9/dj-12, completes the EN text, and pins parity here and in
// the exporter so the copies cannot silently diverge again.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.join(__dirname, "..");
const readJson = (p) => JSON.parse(fs.readFileSync(path.join(root, p), "utf8"));

test("DE overlay matches the track source exactly for all 18 lessons", () => {
  const track = readJson("content/djugend/djugend-track.json");
  const translations = readJson("android/app/src/main/assets/translations/djugend.json");
  assert.equal(track.lessons.length, 18);
  let complete = 0;
  for (const lesson of track.lessons) {
    const entry = translations.lessons[lesson.id];
    assert.ok(entry, `${lesson.id} overlay entry`);
    assert.equal(entry.primary, "DE", lesson.id);
    assert.equal(entry.translationStatus.de, "source", lesson.id);
    assert.equal(entry.translationStatus.en, "curated", lesson.id);
    const de = entry.de;
    assert.ok(de, `${lesson.id} DE overlay side missing`);
    assert.equal(de.title, lesson.title, `${lesson.id} DE title`);
    assert.equal(de.claim, lesson.objective, `${lesson.id} DE claim`);
    for (const field of ["why", "example", "check", "lookFor"]) {
      assert.equal(de.parts[field], lesson[field], `${lesson.id} DE ${field}`);
    }
    complete++;
  }
  assert.equal(complete, 18);
});

test("EN dj-13..18 carries the sentences the abridged overlay dropped", () => {
  const translations = readJson("android/app/src/main/assets/translations/djugend.json");
  const parts = (id) => translations.lessons[id].en.parts;
  // Each marker is a clause present in the DE source of that lesson only.
  const restored = {
    "dj-13": ["nothing at all", "planner artefact", "instead of gut feeling"],
    "dj-14": ["three change blocks of 20 minutes", "40 or 60 minutes", "both variants"],
    "dj-15": ["fixed label", "playing time and positions"],
    "dj-16": ["pitch size, player numbers, an extra rule, a joker",
      "many touches on the ball", "Nobody is publicly downgraded"],
    "dj-17": ["more goalkeeper time", "is not forced"],
    "dj-18": ["treated as information", "no child dares to try anything"],
  };
  for (const [id, markers] of Object.entries(restored)) {
    const text = `${parts(id).why} ${parts(id).example} ${parts(id).lookFor}`;
    for (const marker of markers) {
      assert.ok(text.includes(marker), `${id} EN missing restored clause: ${marker}`);
    }
  }
  // No two completed lessons share an EN why (no templated completion).
  const whys = Object.keys(restored).map((id) => parts(id).why);
  assert.equal(new Set(whys).size, whys.length);
});
