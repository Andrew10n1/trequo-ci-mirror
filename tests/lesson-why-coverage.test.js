/* Lesson-why coverage gate (content slice F, 2026-12-25).
   content/lesson-why.json alone holds 338 entries (the l* lessons); the
   licence lessons (f-/b-/a-/p-, 232) and 68 revised l* entries live in the
   lesson-why-*.json sidecars that tools/export-curriculum.js merges after
   the base file (sidecar wins on overlap). This test replicates that merge
   order and pins the effective union at 570/570 against the shipped
   curriculum asset, so a dropped sidecar or lesson fails closed instead of
   silently showing no why-it-matters text. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const root = path.join(__dirname, "..");
const contentDir = path.join(root, "content");
const curriculum = JSON.parse(
  fs.readFileSync(path.join(root, "android/app/src/main/assets/curriculum.json"), "utf8")
);
const lessonIds = Object.keys(curriculum.lessons || {});

// Same file selection + order as the exporter: base file first, then the
// sorted f-/r-/b-/a-/p- sidecars (plus the bare lesson-why-b.json).
function effectiveWhy() {
  const sidecars = fs.readdirSync(contentDir)
    .filter((f) => f.startsWith("lesson-why-f-") || f.startsWith("lesson-why-r-") ||
      f.startsWith("lesson-why-b-") || f === "lesson-why-b.json" ||
      f.startsWith("lesson-why-a-") || f.startsWith("lesson-why-p-"))
    .sort();
  const eff = {};
  for (const file of ["lesson-why.json", ...sidecars]) {
    const data = JSON.parse(fs.readFileSync(path.join(contentDir, file), "utf8"));
    for (const [id, entry] of Object.entries(data.lessons || {})) eff[id] = entry;
  }
  return eff;
}

test("lesson-why effective union covers 570/570 lessons", () => {
  const eff = effectiveWhy();
  assert.strictEqual(lessonIds.length, 570, "curriculum lesson count");
  assert.strictEqual(Object.keys(eff).length, 570, "effective why entries");
  assert.deepStrictEqual(Object.keys(eff).sort(), [...lessonIds].sort(),
    "why ids must match curriculum ids exactly (no missing, no orphans)");
  const byPrefix = {};
  for (const id of Object.keys(eff)) byPrefix[id[0]] = (byPrefix[id[0]] || 0) + 1;
  assert.deepStrictEqual(byPrefix, { l: 338, f: 47, b: 10, a: 55, p: 120 });
});

test("every why entry is real, unique, honestly based text", () => {
  const eff = effectiveWhy();
  const texts = new Set();
  for (const [id, e] of Object.entries(eff)) {
    assert.ok(e && typeof e.text === "string" && e.text.trim().length >= 40,
      id + " why text missing/too short");
    assert.ok(!texts.has(e.text), id + " why text duplicates another lesson");
    texts.add(e.text);
    assert.ok(e.basis === "authored" || e.basis === "book",
      id + " why basis must be authored|book, got " + e.basis);
    if (e.basis === "book") {
      assert.ok(typeof e.source === "string" && e.source.trim(), id + " book why needs source");
      assert.ok(typeof e.locator === "string" && e.locator.trim(), id + " book why needs locator");
    }
  }
});

test("shipped curriculum carries whyItMatters for 570/570, text in sync", () => {
  const eff = effectiveWhy();
  let carried = 0;
  for (const id of lessonIds) {
    const shipped = curriculum.lessons[id].whyItMatters;
    assert.ok(shipped && typeof shipped.text === "string" && shipped.text.trim(),
      id + " shipped whyItMatters missing (re-run exporter?)");
    assert.strictEqual(shipped.text, eff[id].text, id + " shipped why text out of sync");
    assert.strictEqual(shipped.basis, eff[id].basis, id + " shipped why basis out of sync");
    carried++;
  }
  assert.strictEqual(carried, 570);
});
