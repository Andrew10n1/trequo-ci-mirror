// Content70: D-Jugend sozial-area pool 28/88 -> 36/88. The session engine
// fills a sozial-focus session from library areas containing "sozial"; after
// content69 (mental 24 -> 32) sozial was the thinnest of the five areas
// (kognitiv 54, technisch-koordinativ 50, mental 32, koerperlich 29,
// sozial 28). Eight released drills whose core demand is already social now
// carry the area plus one guided social coaching point each, DE primary
// with an EN mirror in the same patch; koerperlich (29/88) is then the
// thinnest area. Each point ends in an observable check the coach can note
// and turn into a principle, feeding the GameLab loop instead of dead text.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.join(__dirname, "..");
const readJson = (p) => JSON.parse(fs.readFileSync(path.join(root, p), "utf8"));
const words = (s) => (s || "").trim().split(/\s+/).filter(Boolean).length;

// The eight drills content70 completed, with the social demand each one
// already trains: including every child, trusting the return pass,
// rewarding the free run, helping as third man, team reaction on turnover,
// switching play for a team-mate, offering again in the triangle, buying
// recovery time for the team.
const COMPLETED70 = [
  "vier-gegen-vier-dreierkombination",
  "doppelpass-und-abschluss",
  "drei-gegen-zwei-ueberzahl",
  "spielaufbau-dritter-mann-aussen",
  "umschalten-fuenf-sekunden-ziel",
  "spielaufbau-aussenbahn-frei",
  "dreieck-positionswechsel",
  "verteidigen-seitlich-stellen",
];

test("sozial pool is 36/88, 35 released, blocked drill stays blocked", () => {
  const { drills } = readJson("content/djugend/djugend-drills-de.json");
  const library = readJson("content/djugend/djugend-drill-library.json");
  assert.equal(drills.length, 88);
  const sozial = drills.filter((d) => library.drills[d.id].areas.includes("sozial"));
  assert.equal(sozial.length, 36);
  // 35 of 36 are plannable; wein-2v2-four-goals is one of the 4 blocked
  // drills and is never relabelled to inflate the pool.
  assert.equal(sozial.filter((d) => library.drills[d.id].sourceReleased).length, 35);
  assert.equal(library.drills["wein-2v2-four-goals"].sourceReleased, false);
  const counts = {};
  for (const m of Object.values(library.drills)) {
    for (const area of m.areas) counts[area] = (counts[area] || 0) + 1;
  }
  assert.deepEqual(counts, {
    kognitiv: 54, "technisch-koordinativ": 50, sozial: 36,
    koerperlich: 29, mental: 32,
  });
});

test("each content70 drill carries a guided sozial point, DE and EN", () => {
  const { drills } = readJson("content/djugend/djugend-drills-de.json");
  const library = readJson("content/djugend/djugend-drill-library.json");
  const translations = readJson("android/app/src/main/assets/translations/djugend.json");
  const byId = Object.fromEntries(drills.map((d) => [d.id, d]));
  const dePoints = new Set();
  const enPoints = new Set();
  for (const id of COMPLETED70) {
    assert.ok(library.drills[id].areas.includes("sozial"), `${id} sozial area`);
    assert.equal(library.drills[id].sourceReleased, true, `${id} released`);
    const de = byId[id].coachingPoints;
    const en = translations.drills.items[id].en.coachingPoints;
    assert.equal(de.length, 4, `${id} DE points`);
    assert.equal(en.length, de.length, `${id} EN point parity`);
    assert.ok(words(de[3]) >= 35, `${id} DE sozial point ${words(de[3])}w < 35w`);
    assert.ok(words(en[3]) >= 35, `${id} EN sozial point ${words(en[3])}w < 35w`);
    assert.match(de[3], /Beispiel:/, `${id} DE example`);
    assert.match(en[3], /Example:/, `${id} EN example`);
    assert.match(de[3], /Prüfe/, `${id} DE observable check`);
    assert.match(en[3], /Check/, `${id} EN observable check`);
    assert.ok(!dePoints.has(de[3]), `${id} DE point duplicated`);
    assert.ok(!enPoints.has(en[3]), `${id} EN point duplicated`);
    dePoints.add(de[3]);
    enPoints.add(en[3]);
  }
  assert.equal(dePoints.size, 8);
  assert.equal(enPoints.size, 8);
});
