"use strict";
// Guard for the visuals-tifo-ring-zone-l fragment (2026-12-29).
// The fragment is source-only: the integrator applies it once per train via
// tools/visuals-tifo-ring-zone-l.py apply and regenerates shared assets+pin.
// This test must pass both before apply (scenes fail only ring/zone, or the
// hand verdict pair) and after apply (scenes strict, additions present), so
// it never forces a denominator shrink or a templated scene to stay green.
const assert = require("node:assert");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const frag = require(path.join(root, "content/lesson-visuals/fragments/tifo-ring-zone-l-fragment.json"));
const pitch = require(path.join(root, "content/scene-pitch.json")).visuals;
// Scenes recomposed by a later quality lane (train37 visuals-quality1)
// supersede this fragment's ring/zone; visuals-quality1.test.js guards them.
const superseded = new Set(require(path.join(root,
  "content/lesson-visuals/fragments/visuals-quality1-fragment.json"))
  .scenes.map((s) => `${s.id}[${s.scene}]`));
const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);

test("fragment is disjoint l-prefix, 416 ring/zone + 3 hand verdict", () => {
  assert.strictEqual(frag.scenes.length, 419);
  assert.strictEqual(
    frag.scenes.filter((s) => s.kind === "ring-zone").length, 416);
  assert.strictEqual(
    frag.scenes.filter((s) => s.kind === "hand-verdict").length, 3);
  const seen = new Set();
  for (const s of frag.scenes) {
    assert.ok(s.id.startsWith("l"), s.id);
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
  }
});

test("every fragment scene is huge-arrow, non-schematic, non-spot", () => {
  for (const s of frag.scenes) {
    const e = pitch[s.id][String(s.scene)];
    assert.ok(e && !("schematic" in e) && !("spot" in e), s.id);
    const arrows = e.anim.entities.filter((x) => x.type === "arrow");
    assert.ok(arrows.length > 0, `${s.id} arrowless must not be assigned`);
    assert.ok(Math.max(...arrows.map((x) => dist(x.from, x.to))) >= 15, s.id);
  }
});

test("ring/zone geometry derives from own arrow, inside 100x60 frame", () => {
  for (const s of frag.scenes.filter((x) => x.kind === "ring-zone"
      && !superseded.has(`${x.id}[${x.scene}]`))) {
    const ents = pitch[s.id][String(s.scene)].anim.entities;
    const arrows = ents.filter((x) => x.type === "arrow");
    const end = arrows.reduce((a, b) =>
      dist(a.from, a.to) >= dist(b.from, b.to) ? a : b).to;
    const pts = ents.filter((x) => x.type === "player")
      .flatMap((x) => x.path || []);
    for (const add of s.add) {
      if (add.type === "ring") {
        const c = add.ring;
        assert.ok(c[0] >= 0 && c[0] <= 100 && c[1] >= 0 && c[1] <= 60, s.id);
        assert.strictEqual(c[2], 4.2);
        const near = Math.min(dist(c, end),
          ...pts.map((p) => dist(c, p)));
        assert.ok(near <= 0.15, `${s.id} ring not on player/arrow end`);
      } else {
        assert.strictEqual(add.type, "zone");
        const [x, y, w, h] = add.rect;
        assert.deepStrictEqual([w, h], [18, 16]);
        assert.ok(x >= 2 && y >= 2 && x + w <= 98 && y + h <= 58, s.id);
        assert.ok(Math.abs(x + w / 2 - end[0]) <= 9.15 &&
                  Math.abs(y + h / 2 - end[1]) <= 8.15,
                  `${s.id} zone not centred on own arrow end`);
      }
    }
  }
});

test("hand verdict pairs shorten EN+DE to <=6 words, text still anchored", () => {
  for (const s of frag.scenes.filter((x) => x.kind === "hand-verdict")) {
    const labels = pitch[s.id][String(s.scene)].anim.entities
      .filter((x) => x.type === "label").map((x) => x.text);
    for (const rep of s.label_replacements) {
      assert.ok(rep.to.split(/\s+/).length <= 6, rep.to);
      // A later verdict lane may shorten rep.to further (train 7
      // verdict8: l4-146); accept a <=3-word label anchored in rep.to.
      const head = rep.to.split(/\s+/).slice(0, 2).join(" ")
        .replace(/,$/, "");
      assert.ok(labels.includes(rep.from) || labels.includes(rep.to) ||
        labels.some((l) => l.split(/\s+/).length <= 3 &&
          l.replace(/,/g, "").startsWith(head.replace(/,/g, ""))),
        `${s.id} label drifted: ${rep.from}`);
    }
  }
});
