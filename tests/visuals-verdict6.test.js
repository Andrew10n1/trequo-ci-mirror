// Guard for the verdict6 refill fragment (2026-12-29): 80 already-strict
// 2-label scenes (l5/l6/l7/l8 + first 17 l4) whose shortest label is exactly 5 words,
// hand EN+DE verdict pairs at 2-3 words. Source/fragment only; the
// integrator applies it with tools/visuals-verdict6.py apply and
// regenerates shared assets+pin. Must pass before apply (scenes strict,
// shortest label exactly 5) and after (2-3-word pairs present), so no
// scene can drift or be falsified to stay green.
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const frag = JSON.parse(fs.readFileSync(path.join(
  root, "content/lesson-visuals/fragments/verdict6-fragment.json"), "utf8"));
const pitch = JSON.parse(fs.readFileSync(
  path.join(root, "content/scene-pitch.json"), "utf8")).visuals;
const SPACE = /raum|space|frei|free|offen|open|lücke|gap|breit|wide|width|tiefe|depth|halbraum|half-space|zone|kanal|corridor|zwischen/i;
const words = (t) => t.trim().split(/\s+/).length;

test("fragment is 80 verdict6-craft scenes, unique, l4/l5/l6/l7/l8 only", () => {
  assert.strictEqual(frag.scenes.length, 80);
  const seen = new Set();
  const byPrefix = {};
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "verdict6-craft", s.id);
    assert.deepStrictEqual(s.fails, [], s.id);
    const prefix = s.id.split("-")[0];
    assert.ok(["l4", "l5", "l6", "l7", "l8"].includes(prefix), s.id);
    byPrefix[prefix] = (byPrefix[prefix] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
  }
  assert.deepStrictEqual(byPrefix, { l4: 17, l5: 4, l6: 34, l7: 23, l8: 2 });
});

test("every new verdict is a 2-3 word EN+DE pair, no space-trigger word", () => {
  for (const s of frag.scenes) {
    assert.strictEqual(s.label_replacements.length, 2, s.id);
    for (const rep of s.label_replacements) {
      assert.ok(words(rep.to) >= 2 && words(rep.to) <= 3,
        `${s.id} ${rep.to}`);
      assert.ok(!SPACE.test(rep.to), `${s.id} trigger word in ${rep.to}`);
      assert.ok(words(rep.from) >= 5, `${s.id} from already short`);
    }
  }
});

test("labels anchored: from present pre-apply or to present post-apply", () => {
  for (const s of frag.scenes) {
    const e = pitch[s.id][String(s.scene)];
    assert.ok(e && !("schematic" in e) && !("spot" in e), s.id);
    const labels = e.anim.entities
      .filter((x) => x.type === "label").map((x) => x.text);
    assert.strictEqual(labels.length, 2, `${s.id}[${s.scene}]`);
    for (const rep of s.label_replacements)
      assert.ok(labels.includes(rep.from) || labels.includes(rep.to),
        `${s.id}[${s.scene}] label drifted: ${rep.from}`);
    if (s.label_replacements.some((r) => labels.includes(r.from)))
      assert.strictEqual(Math.min(...labels.map(words)), 5,
        `${s.id}[${s.scene}] shortest label not 5 pre-apply`);
  }
});
