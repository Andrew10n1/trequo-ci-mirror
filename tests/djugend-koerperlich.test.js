// Content68: D-Jugend koerperlich-area pool 21/88 -> 29/88. The session
// engine fills a koerperlich-focus session from library areas containing
// "koerperlich"; after content67 (mental 16 -> 24) it was the thinnest of
// the five areas (kognitiv 54, technisch-koordinativ 50, sozial 28,
// mental 24, koerperlich 21). Eight released drills whose core demand is
// already physical now carry the area plus one guided physical coaching
// point each, DE primary with an EN mirror in the same patch; at 29/88
// koerperlich is no longer the thinnest area (mental 24 is).
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.join(__dirname, "..");
const readJson = (p) => JSON.parse(fs.readFileSync(path.join(root, p), "utf8"));
const words = (s) => (s || "").trim().split(/\s+/).filter(Boolean).length;

// The eight drills content68 completed, with the physical demand each one
// already trains: the counter-press burst and brake, the three-second
// depth sprint, sprinting towards goal after winning the ball, the run
// before the throw-out, the timed overlapping sprint, counter-attack
// pace, the backwards covering run, acceleration out of a feint.
const COMPLETED68 = [
  "gegenpressen-drei-gegen-drei",
  "umschalten-drei-sekunden",
  "abschluss-nach-ballgewinn",
  "umschalten-nach-abwurf",
  "overlap",
  "zwei-gegen-eins-gegenstoss",
  "verteidigen-rueckwaerts-sichern",
  "finten-mit-abschluss",
];

test("koerperlich pool is 29/88, 28 released, blocked drill stays blocked", () => {
  const { drills } = readJson("content/djugend/djugend-drills-de.json");
  const library = readJson("content/djugend/djugend-drill-library.json");
  assert.equal(drills.length, 88);
  const pool = drills.filter((d) => library.drills[d.id].areas.includes("koerperlich"));
  assert.equal(pool.length, 29);
  // 28 of 29 are plannable; ycc-counter-cones is one of the 4 blocked
  // drills and stays blocked, never relabelled to inflate the pool.
  assert.equal(pool.filter((d) => library.drills[d.id].sourceReleased).length, 28);
  assert.equal(library.drills["ycc-counter-cones"].sourceReleased, false);
  const counts = {};
  for (const m of Object.values(library.drills)) {
    for (const area of m.areas) counts[area] = (counts[area] || 0) + 1;
  }
  assert.deepEqual(counts, {
    kognitiv: 54, "technisch-koordinativ": 50, sozial: 36,
    koerperlich: 29, mental: 32,
  });
});

test("each content68 drill carries a guided physical point, DE and EN", () => {
  const { drills } = readJson("content/djugend/djugend-drills-de.json");
  const library = readJson("content/djugend/djugend-drill-library.json");
  const translations = readJson("android/app/src/main/assets/translations/djugend.json");
  const byId = Object.fromEntries(drills.map((d) => [d.id, d]));
  const dePoints = new Set();
  const enPoints = new Set();
  for (const id of COMPLETED68) {
    assert.ok(library.drills[id].areas.includes("koerperlich"), `${id} koerperlich area`);
    assert.equal(library.drills[id].sourceReleased, true, `${id} released`);
    const de = byId[id].coachingPoints;
    const en = translations.drills.items[id].en.coachingPoints;
    assert.equal(en.length, de.length, `${id} EN point parity`);
    // The added point is the last one and is guided, not a slogan:
    // explain + concrete example + a check/next step.
    const dePoint = de[de.length - 1];
    const enPoint = en[en.length - 1];
    assert.ok(words(dePoint) >= 35, `${id} DE physical point ${words(dePoint)}w < 35w`);
    assert.ok(words(enPoint) >= 35, `${id} EN physical point ${words(enPoint)}w < 35w`);
    assert.match(dePoint, /Beispiel:/, `${id} DE example`);
    assert.match(enPoint, /Example:/, `${id} EN example`);
    assert.ok(!dePoints.has(dePoint), `${id} DE point duplicated`);
    assert.ok(!enPoints.has(enPoint), `${id} EN point duplicated`);
    dePoints.add(dePoint);
    enPoints.add(enPoint);
  }
  assert.equal(dePoints.size, 8);
  assert.equal(enPoints.size, 8);
});
