// Guard for the verdict22 refill fragment (2026-12-29): 80 scenes
// after verdict22 (next arrow+ring: 32 min-4 + 44 min-5 + 4 min-6),
// hand EN+DE verdicts at 2-3 words.
// Source/fragment only; the integrator
// applies it with tools/visuals-verdict22.py apply and regenerates
// shared assets+pin. Must pass before apply (shortest label >3 words)
// and after (2-3-word verdicts present), so no scene can drift.
const assert = require("node:assert");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const frag = require(path.join(root, "content/lesson-visuals/fragments/verdict22-fragment.json"));
const pitch = require(path.join(root, "content/scene-pitch.json")).visuals;
const SPACE = /raum|space|frei|free|offen|open|lücke|gap|breit|wide|width|tiefe|depth|halbraum|half-space|zone|kanal|corridor|zwischen/i;
const words = (t) => t.trim().split(/\s+/).length;

test("fragment is 80 verdict22-craft scenes, unique, by prefix", () => {
  assert.strictEqual(frag.scenes.length, 80);
  const seen = new Set();
  const byPrefix = {};
  let arrowOnly = 0;
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "verdict22-craft", s.id);
    assert.ok(['["arrow","ring"]'].includes(
      JSON.stringify(s.fails)), s.id);
    if (s.fails.length === 1) arrowOnly++;
    const prefix = s.id.split("-")[0];
    byPrefix[prefix] = (byPrefix[prefix] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
  }
  assert.strictEqual(arrowOnly, 0);
  assert.deepStrictEqual(byPrefix,
    { a: 3, l2: 2, l3: 6, l4: 38, l6: 21, l7: 5, p: 5 });
});

test("every new verdict is 2-3 words, unique, no space-trigger word", () => {
  const tos = [];
  for (const s of frag.scenes) {
    assert.ok([1, 2].includes(s.label_replacements.length), s.id);
    for (const rep of s.label_replacements) {
      assert.ok(words(rep.to) >= 2 && words(rep.to) <= 3,
        `${s.id} ${rep.to}`);
      assert.ok(!SPACE.test(rep.to), `${s.id} trigger word in ${rep.to}`);
      assert.ok(rep.to.length <= 32, `${s.id} label >32 chars: ${rep.to}`);
      assert.ok(words(rep.from) > 3, `${s.id} from already short`);
      tos.push(rep.to);
    }
  }
  assert.strictEqual(tos.length, 159);
  assert.strictEqual(new Set(tos).size, 159);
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
