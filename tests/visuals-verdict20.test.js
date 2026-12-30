// Guard for the verdict20 refill fragment (2026-12-29): 80 arrow-only-
// fail scenes after verdict20 (all 73 remaining two-label min-4 plus
// first 7 two-label min-5), hand EN+DE verdicts at 2-3 words.
// Source/fragment only; the integrator
// applies it with tools/visuals-verdict20.py apply and regenerates
// shared assets+pin. Must pass before apply (shortest label >3 words)
// and after (2-3-word verdicts present), so no scene can drift.
const assert = require("node:assert");
const { test } = require("node:test");

const frag = require("../content/lesson-visuals/fragments/verdict20-fragment.json");
const pitch = require("../content/scene-pitch.json").visuals;
const SPACE = /raum|space|frei|free|offen|open|lücke|gap|breit|wide|width|tiefe|depth|halbraum|half-space|zone|kanal|corridor|zwischen/i;
const words = (t) => t.trim().split(/\s+/).length;

test("fragment is 80 verdict20-craft scenes, unique, by prefix", () => {
  assert.strictEqual(frag.scenes.length, 80);
  const seen = new Set();
  const byPrefix = {};
  let arrowOnly = 0;
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "verdict20-craft", s.id);
    assert.strictEqual(JSON.stringify(s.fails), '["arrow"]', s.id);
    if (s.fails.length) arrowOnly++;
    const prefix = s.id.split("-")[0];
    byPrefix[prefix] = (byPrefix[prefix] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
  }
  assert.strictEqual(arrowOnly, 80);
  assert.deepStrictEqual(byPrefix,
    { a: 9, f: 5, l1: 3, l2: 8, l3: 1, l4: 19, l6: 6, l7: 7, l8: 2, p: 20 });
});

test("every new verdict is 2-3 words, unique, no space-trigger word", () => {
  const tos = [];
  for (const s of frag.scenes) {
    assert.strictEqual(s.label_replacements.length, 2, s.id);
    for (const rep of s.label_replacements) {
      assert.ok(words(rep.to) >= 2 && words(rep.to) <= 3,
        `${s.id} ${rep.to}`);
      assert.ok(!SPACE.test(rep.to), `${s.id} trigger word in ${rep.to}`);
      assert.ok(rep.to.length <= 32, `${s.id} label >32 chars: ${rep.to}`);
      assert.ok(words(rep.from) > 3, `${s.id} from already short`);
      tos.push(rep.to);
    }
  }
  assert.strictEqual(tos.length, 160);
  assert.strictEqual(new Set(tos).size, 160);
});

test("labels anchored: from present pre-apply or to present post-apply", () => {
  for (const s of frag.scenes) {
    const e = pitch[s.id][String(s.scene)];
    assert.ok(e && !("schematic" in e) && !("spot" in e), s.id);
    const labels = e.anim.entities
      .filter((x) => x.type === "label").map((x) => x.text);
    assert.strictEqual(labels.length, s.label_replacements.length,
      `${s.id}[${s.scene}]`);
    for (const rep of s.label_replacements)
      assert.ok(labels.includes(rep.from) || labels.includes(rep.to),
        `${s.id}[${s.scene}] label drifted: ${rep.from}`);
    if (s.label_replacements.some((r) => labels.includes(r.from)))
      assert.ok(Math.min(...labels.map(words)) > 3,
        `${s.id}[${s.scene}] shortest label already <=3 pre-apply`);
  }
});
