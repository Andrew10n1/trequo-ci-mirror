// Wire-all W3: D-Jugend 18/88 wiring contract (exporter + routes + UI labels).
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { validate, loadRepo, BLOCKED } = require("../tools/export-djugend.js");

const root = path.join(__dirname, "..");
const read = (p) => fs.readFileSync(path.join(root, p), "utf8");
const java = (n) => read(`android/app/src/main/java/com/pitchcraft/coach/${n}`);

test("exporter contract: 18 lessons, 88 drills, 84 plannable, 4 blocked", () => {
  const { failures, counts } = validate(loadRepo(root));
  assert.deepEqual(failures, []);
  assert.deepEqual(counts, { lessons: 18, drills: 88, plannable: 84, blocked: 4, quizItems: 36, mentalDrills: 32, koerperlichDrills: 29, sozialDrills: 36, deOverlayLessons: 18 });
});

test("blocked drills stay blocked and are never relabelled plannable", () => {
  const { library } = loadRepo(root);
  for (const id of BLOCKED) assert.equal(library.drills[id].sourceReleased, false, id);
  const view = java("DJugendDrillsView.java");
  assert.match(view, /Gesperrt/);
  assert.match(view, /Blocked, not planned/);
  assert.match(view, /planbar/);
});

test("every plannable drill setup carries a field measure; blocked exempt", () => {
  const { drills, library } = loadRepo(root);
  for (const d of drills.drills) {
    if (!library.drills[d.id].sourceReleased) continue;
    assert.match(d.setup, /\d\s*(?:×|x|–|-)?\s*\d*\s*m\b/, d.id);
  }
  // Measures added by Trequo stay labelled as planning examples, not rules.
  for (const id of ["overlap", "torwart-kurzer-abwurf", "koordinationsparcours-mit-ball",
    "lobkreis", "kinder-leiten-die-uebung", "drehung-schulterblick-zwei-wege",
    "mental-ziel-vor-der-einheit"]) {
    const d = drills.drills.find((x) => x.id === id);
    assert.match(d.setup, /Beispielmaß, Trequo-Planung/, id);
  }
});

test("EN drill depth parity: setup + coaching points for all 88, measure on plannable", () => {
  const { drills, library, translations } = loadRepo(root);
  const items = translations.drills.items;
  let complete = 0;
  for (const d of drills.drills) {
    const en = items[d.id].en;
    assert.ok(en.setup && en.setup.trim(), `${d.id} EN setup`);
    assert.equal(en.coachingPoints.length, d.coachingPoints.length, `${d.id} EN points`);
    for (const point of en.coachingPoints) assert.ok(point.trim(), d.id);
    if (library.drills[d.id].sourceReleased) {
      assert.match(en.setup, /\d\s*(?:×|x|–|-)?\s*\d*\s*m\b/, `${d.id} EN measure`);
    }
    complete++;
  }
  assert.equal(complete, 88);
  // Trequo planning measures keep their honest label in EN, never a rule.
  for (const id of ["overlap", "torwart-kurzer-abwurf", "koordinationsparcours-mit-ball",
    "lobkreis", "kinder-leiten-die-uebung", "drehung-schulterblick-zwei-wege",
    "mental-ziel-vor-der-einheit"]) {
    assert.match(items[id].en.setup, /example size, Trequo planning/, id);
  }
});

test("players.max is shown as a Trequo target, never an official rule", () => {
  assert.match(java("DJugendDrillsView.java"), /pro Feld \(Trequo-Ziel, keine Regel\)/);
});

test("lessons wire the curated EN control; DE stays primary", () => {
  assert.match(java("DJugendLanguage.java"), /forLesson/);
  assert.match(java("DJugendTrack.java"), /DJugendLanguage\.forLesson/);
  assert.match(java("DJugendTrack.java"), /nicht nativ gepr/);
});

test("sub-routes registered and dispatched to the right tab", () => {
  const registry = java("RouteRegistry.java");
  const main = java("MainActivity.java");
  for (const key of ["djugendplaner", "djugenddrills", "djugendlessons"]) {
    assert.match(registry, new RegExp(`add\\("${key}", "djugend"`));
    assert.match(main, new RegExp(`case "${key}"`));
  }
});

test("no safeguarding/medical expansion in this lane (owner scope change)", () => {
  for (const f of ["DJugendLanguage.java", "DJugendTrack.java", "DJugendDrillsView.java"]) {
    assert.doesNotMatch(java(f), /diagnos|return-to-play clearance|medical advice/i, f);
  }
});
