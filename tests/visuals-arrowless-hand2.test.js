"use strict";
// Guard for the visuals-arrowless2-1105 hand fragment (2026-12-29).
// Source-only: integrator applies once per train via
// tools/visuals-arrowless-hand2.py apply and regenerates shared assets+pin.
// Must pass before apply (scenes arrowless) and after (exact arrow present),
// so no concept scene can be forced into a huge arrow to stay green.
const assert = require("node:assert");
const { test } = require("node:test");

// Fragment lives under fragments/ (scene-spec glob in
// check-lesson-visual-scenes.py reads lesson-visuals/*.json only).
const frag = require(
  "../content/lesson-visuals/fragments/arrowless-hand2-fragment.json");
const pitch = require("../content/scene-pitch.json").visuals;
// Later verdict batches may shorten a label this fragment set (verdict12
// f-28: "Ask where he stood" -> "Ask his position"); the anchor chain
// from -> to -> verdict12.to must stay exact, never free drift.
const verdict12 = require(
  "../content/lesson-visuals/fragments/verdict12-fragment.json");
const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);

test("fragment is 24 hand scenes, hand reasons present", () => {
  assert.strictEqual(frag.scenes.length, 24);
  const seen = new Set();
  for (const s of frag.scenes) {
    assert.ok(s.why && s.why.length > 10, s.id);
    const key = `${s.id}[${s.scene}]`;
    assert.ok(!seen.has(key), key);
    seen.add(key);
  }
});

test("arrow traces the named entity's own path segment, >=15, in frame", () => {
  for (const s of frag.scenes) {
    const e = pitch[s.id][String(s.scene)];
    assert.ok(e && !("schematic" in e) && !("spot" in e), s.id);
    const src = e.anim.entities.filter((x) => x.id === s.source_entity);
    assert.strictEqual(src.length, 1, s.id);
    const arrow = s.add.find((x) => x.type === "arrow");
    assert.deepStrictEqual(arrow.from, src[0].path[s.path_segment[0]], s.id);
    assert.deepStrictEqual(arrow.to, src[0].path[s.path_segment[1]], s.id);
    assert.ok(dist(arrow.from, arrow.to) >= 15, s.id);
    assert.ok(["pass", "run", "press"].includes(arrow.style), s.id);
    for (const p of [arrow.from, arrow.to])
      assert.ok(p[0] >= 0 && p[0] <= 100 && p[1] >= 0 && p[1] <= 60, s.id);
    const arrows = e.anim.entities.filter((x) => x.type === "arrow");
    assert.ok(arrows.length === 0 ||
      arrows.some((x) => JSON.stringify(x) === JSON.stringify(arrow)),
      `${s.id} neither arrowless (pre) nor exact arrow (post)`);
  }
});

test("ring on arrow endpoint, zone 18x16 centred on it, both in frame", () => {
  for (const s of frag.scenes) {
    const end = s.add.find((x) => x.type === "arrow").to;
    for (const add of s.add) {
      if (add.type === "ring") {
        assert.deepStrictEqual(add.ring, [end[0], end[1], 4.2], s.id);
      } else if (add.type === "zone") {
        const [x, y, w, h] = add.rect;
        assert.deepStrictEqual([w, h], [18, 16], s.id);
        assert.ok(x >= 2 && y >= 2 && x + w <= 98 && y + h <= 58, s.id);
        assert.ok(Math.abs(x + w / 2 - end[0]) <= 9.15 &&
                  Math.abs(y + h / 2 - end[1]) <= 8.15, s.id);
      }
    }
  }
});

test("verdict pairs shorten EN+DE to <=6 words, text still anchored", () => {
  const withReps = frag.scenes.filter((s) => s.label_replacements);
  assert.strictEqual(withReps.length, 2);
  for (const s of withReps) {
    const labels = pitch[s.id][String(s.scene)].anim.entities
      .filter((x) => x.type === "label").map((x) => x.text);
    assert.strictEqual(s.label_replacements.length, 2, s.id);
    for (const rep of s.label_replacements) {
      assert.ok(rep.to.split(/\s+/).length <= 6, rep.to);
      const chained = verdict12.scenes
        .filter((v) => v.id === s.id && v.scene === s.scene)
        .flatMap((v) => v.label_replacements)
        .filter((r) => r.from === rep.to).map((r) => r.to);
      assert.ok(labels.includes(rep.from) || labels.includes(rep.to)
          || chained.some((t) => labels.includes(t)),
        `${s.id} label drifted: ${rep.from}`);
    }
  }
});
