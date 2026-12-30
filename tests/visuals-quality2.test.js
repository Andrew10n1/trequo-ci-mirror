const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality2-fragment.json");

test("exactly 18 unique quality2 recompositions, q>=7 before, improved after", () => {
  assert.strictEqual(frag.scenes.length, 18);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 18);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality2-recompose");
    assert.ok(s.why.length > 40, s.id);
    assert.ok(s.quality_before >= 7, s.id);
    assert.ok(s.quality_after < s.quality_before, s.id);
  }
  // all 9 remaining q>=8 scenes plus 9 from the q=7 pool
  assert.strictEqual(
    frag.scenes.filter(s => s.quality_before >= 8).length, 9);
  assert.strictEqual(
    frag.scenes.filter(s => s.quality_before === 7).length, 9);
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 136);
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 50);
  // format counts preserved: funnel cones, mini-goal cones,
  // four-goal cones, wave-goal cones, back-to-back cones
  const cones = id => frag.scenes.find(x => x.id === id)
    .entities.filter(e => e.type === "cone").length;
  assert.strictEqual(cones("l6-50"), 6);
  assert.strictEqual(cones("l6-45"), 8);
  assert.strictEqual(cones("l4-132"), 8);
  assert.strictEqual(cones("l4-27"), 8);
  assert.strictEqual(cones("l4-128"), 4);
  assert.strictEqual(cones("l4-127"), 4);
  // every scene keeps exactly one ball (none fabricated, none dropped)
  for (const s of frag.scenes)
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
    // funnel/mini-goal formats: 14/12 players + cones/ball/arrow/ring/labels
    assert.ok(s.entities.length <= 27, s.id);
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
