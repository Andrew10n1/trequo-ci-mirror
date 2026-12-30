const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality22-fragment.json");

test("exactly 16 unique quality22 recompositions, q=4 before, improved after", () => {
  assert.strictEqual(frag.scenes.length, 16);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 16);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality22-recompose");
    assert.ok(s.why.length > 40, s.id);
    assert.ok(s.quality_before === 4, s.id);
    assert.ok(s.quality_after < s.quality_before, s.id);
  }
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 64);
  // q floor 2: two scenes keep 15 entities (+1 each) from
  // entity count alone; the other 14 reach 0.
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 2);
  const count = (id, scene, type) => frag.scenes
    .find(x => x.id === id && x.scene === scene)
    .entities.filter(e => e.type === type).length;
  assert.strictEqual(count("l3-13", 0, "player"), 2);
  assert.strictEqual(count("l3-13", 0, "cone"), 4);
  assert.strictEqual(count("l4-54", 0, "player"), 8);
  assert.strictEqual(count("l4-54", 0, "cone"), 2);
  assert.strictEqual(count("l4-54", 1, "player"), 5);
  assert.strictEqual(count("l4-54", 1, "cone"), 2);
  assert.strictEqual(count("l4-57", 2, "player"), 6);
  assert.strictEqual(count("l4-11", 4, "player"), 5);
  assert.strictEqual(count("l4-11", 4, "zone"), 1);
  assert.strictEqual(count("l4-78", 0, "player"), 3);
  assert.strictEqual(count("l4-78", 1, "player"), 2);
  assert.strictEqual(count("l4-78", 2, "player"), 6);
  assert.strictEqual(count("l2-11", 0, "player"), 5);
  assert.strictEqual(count("l2-11", 3, "player"), 6);
  assert.strictEqual(count("l4-8", 3, "player"), 4);
  assert.strictEqual(count("l4-34", 1, "player"), 5);
  assert.strictEqual(count("l4-34", 1, "zone"), 2);
  assert.strictEqual(count("l4-34", 2, "player"), 5);
  assert.strictEqual(count("l4-34", 2, "zone"), 1);
  assert.strictEqual(count("l4-34", 2, "cone"), 4);
  assert.strictEqual(count("l4-39", 0, "player"), 4);
  assert.strictEqual(count("l4-39", 0, "zone"), 1);
  assert.strictEqual(count("l4-39", 0, "cone"), 4);
  assert.strictEqual(count("l6-14", 2, "player"), 5);
  assert.strictEqual(count("l4-42", 0, "player"), 6);
  assert.strictEqual(count("l4-42", 0, "cone"), 2);
  for (const s of frag.scenes)
    assert.strictEqual(
      s.entities.filter(e => e.type === "ball").length, 1, s.id);
  // no templated geometry: no two scenes share player paths
  const geom = frag.scenes.map(s => JSON.stringify(
    s.entities.filter(e => e.type === "player").map(e => e.path)));
  assert.strictEqual(new Set(geom).size, 16);
});

test("each scene: one huge arrow >=28, ring at arrow head, verdict, no colour", () => {
  for (const s of frag.scenes) {
    const arrows = s.entities.filter(e => e.type === "arrow");
    assert.strictEqual(arrows.length, 1, s.id);
    const a = arrows[0];
    assert.ok(Math.hypot(a.to[0] - a.from[0], a.to[1] - a.from[1]) >= 28, s.id);
    assert.deepStrictEqual(a.phase, [0, 1]);
    assert.ok(["pass", "run", "press"].includes(a.style), s.id);
    const rings = s.entities.filter(e => e.type === "ring");
    assert.strictEqual(rings.length, 1, s.id);
    assert.deepStrictEqual(rings[0].ring.slice(0, 2), a.to, s.id);
    const labels = s.entities.filter(e => e.type === "label");
    assert.ok(labels.length >= 1 && Math.min(...labels.map(l => l.text.split(" ").length)) <= 6, s.id);
    for (const e of s.entities) assert.ok(!("color" in e), s.id);
  }
});

test("geometry: in frame, spacing, movement floor, entity budget", () => {
  const at = (p, t) => p.length === 1 ? p[0] :
    [p[0][0] + (p[p.length - 1][0] - p[0][0]) * t,
     p[0][1] + (p[p.length - 1][1] - p[0][1]) * t];
  for (const s of frag.scenes) {
    assert.ok(s.entities.length <= 29, s.id);
    const players = s.entities.filter(e => e.type === "player");
    for (const p of players)
      assert.ok(Math.hypot(p.path[p.path.length - 1][0] - p.path[0][0],
        p.path[p.path.length - 1][1] - p.path[0][1]) >= 4, `${s.id} ${p.id} moves`);
    for (const e of s.entities.filter(e => e.path))
      for (const pt of e.path)
        assert.ok(pt[0] >= 1 && pt[0] <= 99 && pt[1] >= 1 && pt[1] <= 59, s.id);
    for (const t of [0, 0.5, 1])
      for (let i = 0; i < players.length; i++)
        for (let j = i + 1; j < players.length; j++) {
          const a = at(players[i].path, t), b = at(players[j].path, t);
          assert.ok(Math.hypot(a[0] - b[0], a[1] - b[1]) >= 1.99,
            `${s.id} t=${t} ${players[i].id}/${players[j].id}`);
        }
  }
});
