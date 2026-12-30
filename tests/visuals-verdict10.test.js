// Guard for the verdict10 refill fragment (2026-12-29): 80 already-strict
// 2-label scenes (all 10 remaining min-5-word b/f/l1/l4/l7 + 70 min-4-word
// l1 9 + l2 33 + l7 28), hand EN+DE verdict pairs at 2-3 words.
// Source/fragment only; the integrator applies it with
// tools/visuals-verdict10.py apply and regenerates shared assets+pin.
// Must pass before apply (scenes strict, shortest label 4 or 5 words)
// and after (2-3-word pairs present), so no scene can drift or be
// falsified to stay green.
const assert = require("node:assert");
const { test } = require("node:test");

const frag = require("../content/lesson-visuals/fragments/verdict10-fragment.json");
const pitch = require("../content/scene-pitch.json").visuals;
const SPACE = /raum|space|frei|free|offen|open|lücke|gap|breit|wide|width|tiefe|depth|halbraum|half-space|zone|kanal|corridor|zwischen/i;
const words = (t) => t.trim().split(/\s+/).length;

test("fragment is 80 verdict10-craft scenes, unique, b/f/l1/l2/l4/l7 only", () => {
  assert.strictEqual(frag.scenes.length, 80);
  const seen = new Set();
  const byPrefix = {};
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "verdict10-craft", s.id);
    assert.deepStrictEqual(s.fails, [], s.id);
    const prefix = s.id.split("-")[0];
    assert.ok(["b","f","l1","l2","l4","l7"].includes(prefix), s.id);
    byPrefix[prefix] = (byPrefix[prefix] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
  }
  assert.deepStrictEqual(byPrefix, { b: 2, f: 2, l1: 12, l2: 33, l4: 1, l7: 30 });
});

test("every new verdict is a 2-3 word EN+DE pair, no space-trigger word", () => {
  for (const s of frag.scenes) {
    assert.strictEqual(s.label_replacements.length, 2, s.id);
    for (const rep of s.label_replacements) {
      assert.ok(words(rep.to) >= 2 && words(rep.to) <= 3,
        `${s.id} ${rep.to}`);
      assert.ok(!SPACE.test(rep.to), `${s.id} trigger word in ${rep.to}`);
      assert.ok(words(rep.from) >= 4, `${s.id} from already short`);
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
      assert.ok([4, 5].includes(Math.min(...labels.map(words))),
        `${s.id}[${s.scene}] shortest label not 4/5 pre-apply`);
  }
});
