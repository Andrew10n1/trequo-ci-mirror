const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality6-fragment.json");

test("exactly 16 unique quality6 recompositions, q=6 before, improved after", () => {
  assert.strictEqual(frag.scenes.length, 16);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 16);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality6-recompose");
    assert.ok(s.why.length > 40, s.id);
    assert.ok(s.quality_before === 6, s.id);
    assert.ok(s.quality_after < s.quality_before, s.id);
  }
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 96);
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 19);
  // format counts preserved: three-zone drill/throw-in/gaps/
  // pressing zones, gate cones, four-goal cones, ball counts
  // (3-5-2 scene is ball-less by format)
  const count = (id, scene, type) => frag.scenes
    .find(x => x.id === id && x.scene === scene)
    .entities.filter(e => e.type === type).length;
  assert.strictEqual(count("l4-92", 2, "zone"), 3);
  assert.strictEqual(count("l4-145", 3, "zone"), 3);
  assert.strictEqual(count("l4-172", 2, "zone"), 3);
  assert.strictEqual(count("l4-172", 1, "zone"), 3);
  assert.strictEqual(count("l4-145", 3, "cone"), 1);
  assert.strictEqual(count("l4-37", 0, "cone"), 4);
  assert.strictEqual(count("l4-53", 0, "cone"), 4);
  assert.strictEqual(count("l4-42", 1, "cone"), 8);
  assert.strictEqual(count("l4-41", 0, "cone"), 4);
  assert.strictEqual(count("l4-90", 0, "cone"), 8);
  assert.strictEqual(count("l2-10", 1, "ball"), 0);
  for (const s of frag.scenes)
    if (s.id !== "l2-10")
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
    // largest format: four-goal game, 6 players + 8 cones +
    // zone/ball/arrow/ring/labels
    assert.ok(s.entities.length <= 20, s.id);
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
