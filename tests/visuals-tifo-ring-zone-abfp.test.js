"use strict";
// Guard for the visuals-tifo-ring-zone-abfp fragment (2026-12-29).
// The fragment is source-only: the integrator applies it once per train via
// tools/visuals-tifo-ring-zone-abfp.py apply and regenerates shared
// assets+pin. This test must pass both before apply (scenes fail only
// ring/zone) and after apply (scenes strict, additions present), so it
// never forces a denominator shrink or a templated scene to stay green.
// Disjoint from the l-prefix lane: no l ids, no shared files.
const assert = require("node:assert");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const frag = require(path.join(root, "content/lesson-visuals/fragments/tifo-ring-zone-abfp-fragment.json"));
const pitch = require(path.join(root, "content/scene-pitch.json")).visuals;
const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);

test("fragment is disjoint a/b/f/p-prefix, 101 ring/zone scenes", () => {
  assert.strictEqual(frag.scenes.length, 101);
  const byPrefix = {};
  const seen = new Set();
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "ring-zone");
    assert.ok(["a", "b", "f", "p"].includes(s.id[0]), s.id);
    assert.ok(!s.id.startsWith("l"), s.id);
    byPrefix[s.id[0]] = (byPrefix[s.id[0]] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
    assert.ok(s.fails.length > 0 &&
      s.fails.every((f) => f === "ring" || f === "zone"), key);
    assert.strictEqual(s.add.length, s.fails.length, key);
  }
  assert.deepStrictEqual(byPrefix, { a: 42, f: 18, p: 41 });
});

test("every fragment scene is huge-arrow, non-schematic, non-spot", () => {
  for (const s of frag.scenes) {
    const e = pitch[s.id][String(s.scene)];
    assert.ok(e && !("schematic" in e) && !("spot" in e), s.id);
    const arrows = e.anim.entities.filter((x) => x.type === "arrow");
    assert.ok(arrows.length > 0, `${s.id} arrowless must not be assigned`);
    assert.ok(Math.max(...arrows.map((x) => dist(x.from, x.to))) >= 15, s.id);
    const labels = e.anim.entities.filter((x) => x.type === "label")
      .map((x) => x.text);
    assert.ok(labels.length > 0 &&
      Math.min(...labels.map((t) => t.trim().split(/\s+/).length)) <= 6,
      `${s.id} verdict must already pass`);
  }
});

test("ring/zone geometry derives from own arrow, inside 100x60 frame", () => {
  for (const s of frag.scenes) {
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
        // Ring must sit on a real player, not float at the endpoint:
        // measured snap median 0.8 / max 1.3 units across all 101.
        assert.ok(Math.min(...pts.map((p) => dist(c, p))) <= 0.15,
          `${s.id} ring not snapped to a player`);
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
