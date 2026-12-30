// Guard for the verdict23 refill fragment (2026-12-29): final 50
// verdict-pool scenes after verdict22 (arrow+ring 12, arrow+zone 13,
// arrow+ring+zone 11, arrow+ring+verdict 10, arrow+verdict 2,
// ring+verdict 2); 43 hand shortenings + 7 added EN+DE labels.
// Source/fragment only; the integrator applies it with
// tools/visuals-verdict23.py apply and regenerates shared
// assets+pin. Must pass before apply (shortest label >3 words, or
// no labels on addition scenes) and after (2-3-word verdicts).
const assert = require("node:assert");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const frag = require(path.join(root, "content/lesson-visuals/fragments/verdict23-fragment.json"));
const pitch = require(path.join(root, "content/scene-pitch.json")).visuals;
const SPACE = /raum|space|frei|free|offen|open|lücke|gap|breit|wide|width|tiefe|depth|halbraum|half-space|zone|kanal|corridor|zwischen/i;
// Subject-word verdicts whose caps already trigger the zone fail.
const TRIGGER_OK = new Set(["Football is space", "Fußball ist Raum",
  "Press space, not-men", "Raum pressen, nicht-Männer",
  "Width starts too-narrow", "Breite beginnt zu-eng",
  "Freeze: alle sehen"]);
const words = (t) => t.trim().split(/\s+/).length;

test("fragment is 50 verdict23-craft scenes, unique, by prefix", () => {
  assert.strictEqual(frag.scenes.length, 50);
  const seen = new Set();
  const byPrefix = {};
  const byFails = {};
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "verdict23-craft", s.id);
    const prefix = s.id.split("-")[0];
    byPrefix[prefix] = (byPrefix[prefix] || 0) + 1;
    const fk = JSON.stringify(s.fails);
    byFails[fk] = (byFails[fk] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
  }
  assert.deepStrictEqual(byPrefix,
    { b: 1, f: 4, l2: 3, l4: 26, l5: 1, l6: 4, l7: 2, p: 9 });
  assert.deepStrictEqual(byFails, {
    '["arrow","ring"]': 12, '["arrow","zone"]': 13,
    '["arrow","ring","zone"]': 11, '["arrow","ring","verdict"]': 10,
    '["arrow","verdict"]': 2, '["ring","verdict"]': 2 });
});

test("every new verdict is 2-3 words, unique, no stray trigger", () => {
  const tos = [];
  for (const s of frag.scenes) {
    assert.ok(s.label_replacements.length + s.label_additions.length
      >= 1, s.id);
    for (const rep of s.label_replacements) {
      assert.ok(words(rep.from) > 3, `${s.id} from already short`);
      tos.push(rep.to);
    }
    for (const add of s.label_additions) {
      assert.strictEqual(add.type, "label", s.id);
      assert.ok([[50, 5], [50, 55]].some(
        (a) => JSON.stringify(a) === JSON.stringify(add.at)), s.id);
      tos.push(add.text);
    }
  }
  for (const to of tos) {
    assert.ok(words(to) >= 2 && words(to) <= 3, to);
    assert.ok(TRIGGER_OK.has(to) || !SPACE.test(to),
      `trigger word in ${to}`);
    assert.ok(to.length <= 32, `label >32 chars: ${to}`);
  }
  assert.strictEqual(tos.length, 96);
  assert.strictEqual(new Set(tos).size, 96);
});

test("labels anchored: from/to present, additions label-less pre", () => {
  for (const s of frag.scenes) {
    const e = pitch[s.id][String(s.scene)];
    assert.ok(e && !("schematic" in e) && !("spot" in e), s.id);
    const labels = e.anim.entities
      .filter((x) => x.type === "label").map((x) => x.text);
    if (s.label_additions.length) {
      assert.ok(labels.length === 0
        || s.label_additions.every((a) => labels.includes(a.text)),
        `${s.id}[${s.scene}] addition scene not label-less pre-apply`);
      continue;
    }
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
