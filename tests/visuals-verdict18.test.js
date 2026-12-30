// Guard for the verdict18 refill fragment (2026-12-29): 80 already-strict
// 2-label scenes (last 57 min-4-word l4 + first 23 min-6-word after verdict15+16+17), hand EN+DE verdict
// pairs at 2-3 words. Source/fragment only; the integrator applies it with
// tools/visuals-verdict18.py apply and regenerates shared assets+pin.
// Must pass before apply (scenes strict, shortest label 4 words)
// and after (2-3-word pairs present), so no scene can drift or be
// falsified to stay green. Shortest label pre-apply is 4 or 6 words.
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const frag = require(path.join(
  root, "content/lesson-visuals/fragments/verdict18-fragment.json"));
const pitch = require(path.join(root, "content/scene-pitch.json")).visuals;
const SPACE = /raum|space|frei|free|offen|open|lücke|gap|breit|wide|width|tiefe|depth|halbraum|half-space|zone|kanal|corridor|zwischen/i;
const words = (t) => t.trim().split(/\s+/).length;

test("fragment is 80 verdict18-craft scenes, unique, by prefix", () => {
  assert.strictEqual(frag.scenes.length, 80);
  const seen = new Set();
  const byPrefix = {};
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "verdict18-craft", s.id);
    assert.deepStrictEqual(s.fails, [], s.id);
    const prefix = s.id.split("-")[0];
    byPrefix[prefix] = (byPrefix[prefix] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
  }
  assert.deepStrictEqual(byPrefix, { l4: 66, p: 3, f: 3, l2: 3, a: 1, l5: 1, l8: 1, l6: 1, l1: 1 });
});

test("every new verdict is a 2-3 word EN+DE pair, no space-trigger word", () => {
  for (const s of frag.scenes) {
    assert.strictEqual(s.label_replacements.length, 2, s.id);
    for (const rep of s.label_replacements) {
      assert.ok(words(rep.to) >= 2 && words(rep.to) <= 3,
        `${s.id} ${rep.to}`);
      assert.ok(!SPACE.test(rep.to), `${s.id} trigger word in ${rep.to}`);
      assert.ok(rep.to.length <= 32, `${s.id} label >32 chars: ${rep.to}`);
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
      assert.ok([4, 6].includes(Math.min(...labels.map(words))),
        `${s.id}[${s.scene}] shortest label not 4/6 pre-apply`);
  }
});
