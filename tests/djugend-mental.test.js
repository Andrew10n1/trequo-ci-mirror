// Content65+67+69: D-Jugend mental-area pool 8/88 -> 16/88 -> 24/88 -> 32/88. The
// session engine fills a mental-focus session from library areas containing
// "mental"; that was the thinnest of the five areas (kognitiv 54,
// technisch-koordinativ 50, sozial 28, koerperlich 21, mental 8). Sixteen
// released drills whose core demand is already mental now carry the area
// plus one guided mental coaching point each, DE primary with an EN mirror
// in the same patch; content68 took koerperlich 21 -> 29 leaving mental
// (24/88) thinnest again, so content69 takes it to 32/88, past sozial (28)
// and koerperlich (29); sozial is then the thinnest area.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.join(__dirname, "..");
const readJson = (p) => JSON.parse(fs.readFileSync(path.join(root, p), "utf8"));
const words = (s) => (s || "").trim().split(/\s+/).filter(Boolean).length;

// The eight drills content65 completed, with the mental demand each one
// already trains: reaction after loss, recovery run, courage to try a
// feint, frustration tolerance, composure under pressure, a brave keeper
// call, no freezing after loss, composure against the clock.
const COMPLETED = [
  "gegenpressen-vier-sekunden",
  "rueckzug-nach-ballverlust",
  "dribbel-duell",
  "schuesse-schwaecherer-fuss",
  "annahme-unter-druck",
  "torwart-hoch-ball-fangen",
  "umschalten-ballverlust-zwei-wege",
  "passen-gegen-die-uhr",
];

test("mental pool is 32/88 and every mental drill is plannable", () => {
  const { drills } = readJson("content/djugend/djugend-drills-de.json");
  const library = readJson("content/djugend/djugend-drill-library.json");
  assert.equal(drills.length, 88);
  const mental = drills.filter((d) => library.drills[d.id].areas.includes("mental"));
  assert.equal(mental.length, 32);
  for (const d of mental) {
    assert.equal(library.drills[d.id].sourceReleased, true, d.id);
  }
  // Content68 took koerperlich 21 -> 29, making mental (24) the smallest
  // pool again; content69 takes mental to 32, so sozial (28) is now the
  // smallest pool, below koerperlich (29).
  const counts = {};
  for (const m of Object.values(library.drills)) {
    for (const area of m.areas) counts[area] = (counts[area] || 0) + 1;
  }
  assert.deepEqual(counts, {
    kognitiv: 54, "technisch-koordinativ": 50, sozial: 36,
    koerperlich: 29, mental: 32,
  });
});

test("each completed drill carries a guided mental point, DE and EN", () => {
  const { drills } = readJson("content/djugend/djugend-drills-de.json");
  const library = readJson("content/djugend/djugend-drill-library.json");
  const translations = readJson("android/app/src/main/assets/translations/djugend.json");
  const byId = Object.fromEntries(drills.map((d) => [d.id, d]));
  const dePoints = new Set();
  const enPoints = new Set();
  for (const id of COMPLETED) {
    assert.ok(library.drills[id].areas.includes("mental"), `${id} mental area`);
    const de = byId[id].coachingPoints;
    const en = translations.drills.items[id].en.coachingPoints;
    assert.equal(de.length, 4, `${id} DE points`);
    assert.equal(en.length, de.length, `${id} EN point parity`);
    // The added point is guided, not a slogan: explain + concrete example
    // + a check/next step, so it runs well past the short technique cues.
    assert.ok(words(de[3]) >= 35, `${id} DE mental point ${words(de[3])}w < 35w`);
    assert.ok(words(en[3]) >= 35, `${id} EN mental point ${words(en[3])}w < 35w`);
    assert.match(de[3], /Beispiel:/, `${id} DE example`);
    assert.match(en[3], /Example:/, `${id} EN example`);
    assert.ok(!dePoints.has(de[3]), `${id} DE point duplicated`);
    assert.ok(!enPoints.has(en[3]), `${id} EN point duplicated`);
    dePoints.add(de[3]);
    enPoints.add(en[3]);
  }
  assert.equal(dePoints.size, 8);
  assert.equal(enPoints.size, 8);
});

// The eight drills content67 completed, with the mental demand each one
// already trains: committing to a decision without fear of the wrong
// choice, patience instead of lunging in, trusting your position as a
// keeper, switching back on after a wrong reaction, a calm routine before
// shooting, composure for the back pass under pressure, runs made without
// receiving, concentration across a full 9v9 game.
const COMPLETED67 = [
  "entscheiden-zwei-optionen",
  "verteidigen-eins-gegen-eins-verzoegern",
  "torwart-position-winkel",
  "reaktion-auf-farben",
  "schuss-aus-zweiter-reihe",
  "spielaufbau-rueckpass-neu-oeffnen",
  "laufweg-hinter-abwehr",
  "neun-gegen-neun-spielform",
];

test("each content67 drill carries a guided mental point, DE and EN", () => {
  const { drills } = readJson("content/djugend/djugend-drills-de.json");
  const library = readJson("content/djugend/djugend-drill-library.json");
  const translations = readJson("android/app/src/main/assets/translations/djugend.json");
  const byId = Object.fromEntries(drills.map((d) => [d.id, d]));
  const dePoints = new Set();
  const enPoints = new Set();
  for (const id of COMPLETED67) {
    assert.ok(library.drills[id].areas.includes("mental"), `${id} mental area`);
    assert.equal(library.drills[id].sourceReleased, true, `${id} released`);
    const de = byId[id].coachingPoints;
    const en = translations.drills.items[id].en.coachingPoints;
    assert.equal(en.length, de.length, `${id} EN point parity`);
    // The added point is the last one and is guided, not a slogan:
    // explain + concrete example + a check/next step.
    const dePoint = de[de.length - 1];
    const enPoint = en[en.length - 1];
    assert.ok(words(dePoint) >= 35, `${id} DE mental point ${words(dePoint)}w < 35w`);
    assert.ok(words(enPoint) >= 35, `${id} EN mental point ${words(enPoint)}w < 35w`);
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

// The eight drills content69 completed, with the mental demand each one
// already trains: offering again after an intercepted pass instead of
// hiding, patience and trust before the finish, accepting a decision
// against your team, switching target calmly across three goals, a calm
// keeper throw under pressure, composure playing out from the back,
// far-post patience on runs that may bring no ball, resilience when
// caught in the tagging game.
const COMPLETED69 = [
  "vier-gegen-zwei-halten",
  "jede-beruehrung-vor-abschluss",
  "sieben-gegen-sieben-regeln",
  "drei-gegen-drei-drei-tore",
  "torwart-kurzer-abwurf",
  "spielaufbau-drei-gegen-eins-hinten",
  "abschluss-querpass-zweiter-pfosten",
  "fangen-und-befreien",
];

test("each content69 drill carries a guided mental point, DE and EN", () => {
  const { drills } = readJson("content/djugend/djugend-drills-de.json");
  const library = readJson("content/djugend/djugend-drill-library.json");
  const translations = readJson("android/app/src/main/assets/translations/djugend.json");
  const byId = Object.fromEntries(drills.map((d) => [d.id, d]));
  const dePoints = new Set();
  const enPoints = new Set();
  for (const id of COMPLETED69) {
    assert.ok(library.drills[id].areas.includes("mental"), `${id} mental area`);
    assert.equal(library.drills[id].sourceReleased, true, `${id} released`);
    const de = byId[id].coachingPoints;
    const en = translations.drills.items[id].en.coachingPoints;
    assert.equal(de.length, 4, `${id} DE points`);
    assert.equal(en.length, de.length, `${id} EN point parity`);
    // The added point is the last one and is guided, not a slogan:
    // explain + concrete example + a check/next step.
    const dePoint = de[de.length - 1];
    const enPoint = en[en.length - 1];
    assert.ok(words(dePoint) >= 35, `${id} DE mental point ${words(dePoint)}w < 35w`);
    assert.ok(words(enPoint) >= 35, `${id} EN mental point ${words(enPoint)}w < 35w`);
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
