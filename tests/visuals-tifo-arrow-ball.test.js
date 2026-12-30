"use strict";
// Guard for the visuals-tifo-arrow-ball fragment (2026-12-29).
// The fragment is source-only: the integrator applies it once per train via
// tools/visuals-tifo-arrow-ball.py apply and regenerates shared assets+pin.
// This test must pass both before apply (scenes fail the huge arrow) and
// after apply (scenes strict, additions present), so it never forces a
// denominator shrink or a templated scene to stay green. It pins the
// honesty rule: every added arrow is exactly a consecutive segment of the
// scene's own authored ball path, >=15 units, with that segment's step.
const assert = require("node:assert");
const path = require("node:path");
const { test } = require("node:test");

const root = path.join(__dirname, "..");
const frag = require(path.join(
  root, "content/lesson-visuals/fragments/tifo-arrow-ball-fragment.json"));
const pitch = require(path.join(root, "content/scene-pitch.json")).visuals;
// Scenes recomposed by a later quality lane (train37 visuals-quality1)
// supersede this fragment's additions; visuals-quality1.test.js guards them.
const superseded = new Set(require(path.join(root,
  "content/lesson-visuals/fragments/visuals-quality1-fragment.json"))
  .scenes.map((s) => `${s.id}[${s.scene}]`));
const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);

test("fragment is exactly the 158 arrow-fail ball-segment scenes", () => {
  assert.strictEqual(frag.scenes.length, 158);
  const byPrefix = {};
  const byFails = {};
  const seen = new Set();
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "arrow-ball");
    byPrefix[s.id[0]] = (byPrefix[s.id[0]] || 0) + 1;
    const fk = s.fails.join("+");
    byFails[fk] = (byFails[fk] || 0) + 1;
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
    assert.ok(s.fails.includes("arrow"), key);
    assert.ok(s.fails.every((f) => ["arrow", "ring", "zone"].includes(f)),
      `${key} verdict must already pass`);
    assert.strictEqual(s.add.length, s.fails.length, key);
    assert.strictEqual(s.add[0].type, "arrow", key);
  }
  assert.deepStrictEqual(byPrefix, { a: 5, f: 4, l: 140, p: 9 });
  assert.deepStrictEqual(byFails, {
    arrow: 63, "arrow+ring": 78, "arrow+ring+zone": 2, "arrow+zone": 15,
  });
});

test("every added arrow is the scene's own ball segment, >=15 units", () => {
  for (const s of frag.scenes) {
    if (superseded.has(`${s.id}[${s.scene}]`)) continue;
    const e = pitch[s.id][String(s.scene)];
    assert.ok(e && !("schematic" in e) && !("spot" in e), s.id);
    const ents = e.anim.entities;
    const segs = [];
    for (const ball of ents.filter((x) => x.type === "ball")) {
      for (let idx = 0; idx + 1 < ball.path.length; idx++) {
        segs.push({ idx, from: ball.path[idx], to: ball.path[idx + 1] });
      }
    }
    const arrow = s.add[0];
    const match = segs.find((g) =>
      dist(g.from, arrow.from) < 1e-9 && dist(g.to, arrow.to) < 1e-9);
    assert.ok(match, `${s.id}[${s.scene}] arrow not a ball segment`);
    assert.ok(dist(arrow.from, arrow.to) >= 15,
      `${s.id}[${s.scene}] ball segment under 15 must not be assigned`);
    assert.strictEqual(Math.max(...segs.map((g) => dist(g.from, g.to))),
      dist(arrow.from, arrow.to), `${s.id} not the longest ball segment`);
    assert.strictEqual(arrow.style, "pass");
    assert.deepStrictEqual(arrow.phase, [match.idx, match.idx + 1]);
    assert.deepStrictEqual(s.ball_segment.from, arrow.from);
    assert.deepStrictEqual(s.ball_segment.to, arrow.to);
    assert.strictEqual(s.ball_segment.step, match.idx);
    const labels = ents.filter((x) => x.type === "label").map((x) => x.text);
    assert.ok(labels.length > 0 &&
      Math.min(...labels.map((t) => t.trim().split(/\s+/).length)) <= 6,
      `${s.id} verdict must already pass`);
  }
});

test("ring/zone geometry anchors to ball-segment end, inside frame", () => {
  for (const s of frag.scenes) {
    if (superseded.has(`${s.id}[${s.scene}]`)) continue;
    const ents = pitch[s.id][String(s.scene)].anim.entities;
    const end = s.add[0].to;
    const pts = ents.filter((x) => x.type === "player")
      .flatMap((x) => x.path || []);
    for (const add of s.add.slice(1)) {
      if (add.type === "ring") {
        const c = add.ring;
        assert.ok(c[0] >= 0 && c[0] <= 100 && c[1] >= 0 && c[1] <= 60, s.id);
        assert.strictEqual(c[2], 4.2);
        const near = Math.min(dist(c, end), ...pts.map((p) => dist(c, p)));
        assert.ok(near <= 0.15, `${s.id} ring not on player/segment end`);
        // Ring is on a real player unless no player is within 7 of the
        // segment end (e.g. a shot finishing away from everyone).
        const nearestPlayer = Math.min(...pts.map((p) => dist(p, end)));
        if (nearestPlayer <= 7) {
          assert.ok(Math.min(...pts.map((p) => dist(c, p))) <= 0.15,
            `${s.id} ring not snapped to a player`);
        }
      } else {
        assert.strictEqual(add.type, "zone");
        const [x, y, w, h] = add.rect;
        assert.deepStrictEqual([w, h], [18, 16]);
        assert.ok(x >= 2 && y >= 2 && x + w <= 98 && y + h <= 58, s.id);
        assert.ok(Math.abs(x + w / 2 - end[0]) <= 9.15 &&
                  Math.abs(y + h / 2 - end[1]) <= 8.15,
                  `${s.id} zone not centred on ball-segment end`);
      }
    }
  }
});
