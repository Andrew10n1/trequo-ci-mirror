const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality3-fragment.json");

test("exactly 13 unique quality3 recompositions, q=7 before, improved after", () => {
  assert.strictEqual(frag.scenes.length, 13);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 13);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality3-recompose");
    assert.ok(s.why.length > 40, s.id);
    assert.ok(s.quality_before === 7, s.id);
    assert.ok(s.quality_after < s.quality_before, s.id);
  }
  // all 13 remaining q=7 scenes, none q>=8 left at base
  assert.strictEqual(
    frag.scenes.filter(s => s.quality_before >= 8).length, 0);
  assert.strictEqual(
    frag.scenes.filter(s => s.quality_before === 7).length, 13);
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 91);
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 28);
  // format counts preserved: four-goal pressing cones and
  // four-corner cones, finishing-pair balls, 1v1-square balls
  const cones = id => frag.scenes.find(x => x.id === id)
    .entities.filter(e => e.type === "cone").length;
  assert.strictEqual(cones("l4-138"), 8);
  assert.strictEqual(cones("l4-38"), 8);
  const balls = id => frag.scenes.find(x => x.id === id)
    .entities.filter(e => e.type === "ball").length;
  assert.strictEqual(balls("l4-188"), 2);
  assert.strictEqual(balls("l4-26"), 3);
  // every other scene keeps exactly one ball
  for (const s of frag.scenes)
    if (s.id !== "l4-188" && s.id !== "l4-26")
      assert.strictEqual(
        s.entities.filter(e => e.type === "ball").length, 1, s.id);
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
    // largest format: 13 players + 2 zones/ball/arrow/ring/labels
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
