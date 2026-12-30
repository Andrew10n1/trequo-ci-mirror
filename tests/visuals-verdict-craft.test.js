"use strict";
// Guard for the visuals-verdict-craft fragment (2026-12-29).
// Integrator applies it with tools/visuals-verdict-craft.py apply and
// regenerates shared assets+pin. Must pass before apply (31 verdict-only
// scenes fail only the verdict, 58 craft scenes strict with a 6-word
// shortest label) and after (exact 2-3-word EN+DE pairs present), so no
// scene can drift or be falsified to stay green.
const assert = require("node:assert");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const frag = require(path.join(
  root, "content/lesson-visuals/fragments/verdict-craft-fragment.json"));
const pitch = require(path.join(root, "content/scene-pitch.json")).visuals;
const SPACE = /raum|space|frei|free|offen|open|lücke|gap|breit|wide|width|tiefe|depth|halbraum|half-space|zone|kanal|corridor|zwischen/i;
const words = (t) => t.trim().split(/\s+/).length;

test("fragment is 31 verdict-only + 58 verdict-craft, unique scenes", () => {
  assert.strictEqual(frag.scenes.length, 89);
  const kinds = {};
  const seen = new Set();
  for (const s of frag.scenes) {
    kinds[s.kind] = (kinds[s.kind] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
    assert.ok(!["l4-146[0]", "l4-164[2]", "l4-167[2]"].includes(key),
      `${key} already claimed by the l lane`);
    if (s.kind === "verdict-only")
      assert.deepStrictEqual(s.fails, ["verdict"], key);
    else assert.deepStrictEqual(s.fails, [], key);
  }
  assert.deepStrictEqual(kinds, { "verdict-only": 31, "verdict-craft": 58 });
});

test("every new verdict is a 2-3 word EN+DE pair, no space-trigger word", () => {
  for (const s of frag.scenes) {
    const news = s.label_replacements.map((r) => r.to)
      .concat((s.label_additions || []).map((a) => a.text));
    assert.strictEqual(news.length, 2, `${s.id}[${s.scene}] pair`);
    for (const t of news) {
      assert.ok(words(t) >= 2 && words(t) <= 3, `${s.id} ${t}`);
      assert.ok(!SPACE.test(t), `${s.id} trigger word in ${t}`);
    }
    for (const rep of s.label_replacements)
      assert.ok(words(rep.from) > 3, `${s.id} from already short`);
    for (const add of s.label_additions || []) {
      assert.strictEqual(add.type, "label", s.id);
      assert.ok(add.at[0] >= 0 && add.at[0] <= 100 &&
                add.at[1] >= 0 && add.at[1] <= 60, s.id);
    }
  }
});

test("labels anchored: from present pre-apply or to present post-apply", () => {
  for (const s of frag.scenes) {
    const e = pitch[s.id][String(s.scene)];
    assert.ok(e && !("schematic" in e) && !("spot" in e), s.id);
    const labels = e.anim.entities
      .filter((x) => x.type === "label").map((x) => x.text);
    for (const rep of s.label_replacements)
      assert.ok(labels.includes(rep.from) || labels.includes(rep.to),
        `${s.id}[${s.scene}] label drifted: ${rep.from}`);
    for (const add of s.label_additions || [])
      assert.ok(labels.length === 0 || labels.length === 1 ||
                labels.includes(add.text),
        `${s.id}[${s.scene}] unexpected labels ${labels}`);
    if (s.kind === "verdict-craft" &&
        s.label_replacements.some((r) => labels.includes(r.from)))
      assert.strictEqual(Math.min(...labels.map(words)), 6,
        `${s.id}[${s.scene}] craft scene shortest label not 6`);
  }
});
