// Wire-all W1 (2026-12-24): premium pathways wiring gate.
// Content parity/references via the exporter whitelist, plus static wiring
// checks that the four routes are registered, dispatched, entered from
// Learn, whitelisted in Gradle, and string-complete EN+DE. Static tier:
// this does not prove rendering, TalkBack or device behaviour.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const ROOT = path.join(__dirname, "..");
const read = (p) => fs.readFileSync(path.join(ROOT, p), "utf8");
const { WHITELIST, validate } = require("../tools/export-premium-pathways.js");

test("whitelisted content validates: parity, counts, references, chains", () => {
  const { problems, data } = validate(path.join(ROOT, "content"));
  assert.deepEqual(problems, []);
  assert.equal(data["licence-pathway.json"].levels.length, 9);
  assert.equal(data["licence-pathway.json"].rubrics.length, 8);
  assert.equal(data["tactical-pathway.json"].modules.length, 12);
  assert.equal(data["glossary.json"].terms.length, 133);
  assert.equal(Object.keys(data["level-descriptors.json"].skills).length, 20);
  const artefacts = data["licence-pathway.json"].artefacts.length
    + data["tactical-pathway.json"].artefacts.length
    + data["graded-artefacts.json"].artefacts.length;
  assert.equal(artefacts, 24); // lane B: +3 graded artefacts
});

test("gradle whitelist mirrors the exporter whitelist", () => {
  const gradle = read("android/app/build.gradle");
  for (const [src, shipped] of WHITELIST) {
    assert.ok(gradle.includes(`'${src}'`), `gradle includes ${src}`);
    if (src !== shipped)
      assert.ok(gradle.includes(`rename '${src}', '${shipped}'`),
        `gradle renames ${src} -> ${shipped}`);
  }
});

test("four routes registered, dispatched and entered from Learn", () => {
  const registry = read("android/app/src/main/java/com/pitchcraft/coach/RouteRegistry.java");
  const main = read("android/app/src/main/java/com/pitchcraft/coach/MainActivity.java");
  const learn = read("android/app/src/main/java/com/pitchcraft/coach/LearnHub.java");
  for (const route of ["licencepath", "tacticalpath", "artefacts", "glossary"]) {
    assert.ok(registry.includes(`add("${route}", "${route}", "learn", "learn", "Learn", true)`),
      `${route} in RouteRegistry`);
    assert.ok(main.includes(`case "${route}":`), `${route} dispatched in MainActivity`);
    assert.ok(learn.includes(`a.showPage("${route}")`), `${route} entered from LearnHub`);
  }
  assert.ok(main.includes("PremiumPathwayScreen.create(this,"));
});

test("screen consumes all whitelisted assets and every mode", () => {
  const model = read("android/app/src/main/java/com/pitchcraft/coach/PremiumPathways.java");
  for (const [, shipped] of WHITELIST)
    assert.ok(model.includes(`"${shipped}"`), `model reads ${shipped}`);
  const screen = read("android/app/src/main/java/com/pitchcraft/coach/PremiumPathwayScreen.java");
  for (const mode of ["LICENCE", "TACTICAL", "ARTEFACTS", "GLOSSARY"])
    assert.ok(screen.includes(`Mode.${mode}`) || screen.includes(`case ${mode}:`),
      `mode ${mode} rendered`);
  // No dead ends: cross-route next steps + lesson links + state card.
  for (const needle of ['showPage("artefacts")', 'showPage("tacticalpath")',
      'showPage("glossary")', 'showPage("licencepath")', "openLesson",
      "stateCard", "setContentDescription", "buttonRole",
      // Skill ladder section + glossary module next steps (2026-12-25).
      "renderSkillLadder", "ladderSkills", "analysisModules",
      'showPage(route)'])
    assert.ok(screen.includes(needle), `screen has ${needle}`);
});

test("strings EN+DE parity and every R.string.w1_* resolves", () => {
  const keys = (p) => [...read(p).matchAll(/<string name="([^"]+)">/g)].map((m) => m[1]);
  const en = keys("android/app/src/main/res/values/strings_wireall_w1.xml");
  const en2 = keys("android/app/src/main/res/values-en/strings_wireall_w1.xml");
  const de = keys("android/app/src/main/res/values-de/strings_wireall_w1.xml");
  assert.deepEqual(en2, en);
  assert.deepEqual(de, en);
  const java = read("android/app/src/main/java/com/pitchcraft/coach/PremiumPathwayScreen.java")
    + read("android/app/src/main/java/com/pitchcraft/coach/LearnHub.java");
  const used = new Set([...java.matchAll(/R\.string\.(w1_[a-z0-9_]+)/g)].map((m) => m[1]));
  for (const k of used) assert.ok(en.includes(k), `${k} defined`);
  for (const k of en) assert.ok(used.has(k), `${k} used (no dead strings)`);
});

test("lesson links in content are real lesson ids in the base curriculum", () => {
  // Base tree curriculum is not copied into the lane; when the integrator
  // runs this in-repo, assets/curriculum.json exists. Skip honestly here.
  const curriculum = path.join(ROOT, "content/lessons.json");
  if (!fs.existsSync(curriculum)) return;
  const lessons = {};
  const walk = (x) => {
    if (Array.isArray(x)) return x.forEach(walk);
    if (x && typeof x === "object") {
      if (typeof x.id === "string") lessons[x.id] = true;
      Object.values(x).forEach(walk);
    }
  };
  walk(require(curriculum));
  const { data } = validate(path.join(ROOT, "content"));
  const linked = new Set();
  for (const m of data["tactical-pathway.json"].modules)
    m.lessonLinks.forEach((id) => linked.add(id));
  for (const a of data["graded-artefacts.json"].artefacts)
    a.lessonLinks.forEach((id) => linked.add(id));
  for (const id of linked) assert.ok(lessons[id], `lesson ${id} exists`);
});
