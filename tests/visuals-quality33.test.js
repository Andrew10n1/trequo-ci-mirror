const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality33-fragment.json");

test("exactly 16 unique quality33 recompositions, q=4/q=3 before, improved or floor after", () => {
  assert.strictEqual(frag.scenes.length, 16);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 16);
  const floor = new Set(["l6-48[0]", "l4-141[0]", "l7-16[1]", "l4-186[0]"]);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality33-recompose");
    assert.ok(s.why.length > 40, s.id);
    assert.ok([3, 4].includes(s.quality_before), s.id);
    if (floor.has(`${s.id}[${s.scene}]`))
      assert.strictEqual(s.quality_after, 4, s.id);
    else assert.ok(s.quality_after < s.quality_before, s.id);
  }
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 62);
  // 11 scenes reach q=0; q=1 (15 entities) and four q=4
  // format floors are not skipped work. Remaining q>=4
  // pool is 11/1777, all format-floor locked.
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 17);
  assert.strictEqual(frag.scenes.filter(s => s.quality_after === 0).length, 11);
  const count = (id, scene, type) => frag.scenes
    .find(x => x.id === id && x.scene === scene)
    .entities.filter(e => e.type === type).length;
  assert.strictEqual(count("l4-100", 3, "player"), 6);
  assert.strictEqual(count("l4-100", 3, "ball"), 1);
  assert.strictEqual(count("l4-100", 3, "cone"), 0);
  assert.strictEqual(count("l4-100", 3, "zone"), 0);
  assert.strictEqual(count("l4-100", 3, "arc"), 0);
  assert.strictEqual(count("l4-107", 2, "player"), 7);
  assert.strictEqual(count("l4-107", 2, "ball"), 1);
  assert.strictEqual(count("l4-107", 2, "cone"), 0);
  assert.strictEqual(count("l4-107", 2, "zone"), 1);
  assert.strictEqual(count("l4-107", 2, "arc"), 0);
  assert.strictEqual(count("l4-124", 1, "player"), 7);
  assert.strictEqual(count("l4-124", 1, "ball"), 1);
  assert.strictEqual(count("l4-124", 1, "cone"), 0);
  assert.strictEqual(count("l4-124", 1, "zone"), 1);
  assert.strictEqual(count("l4-124", 1, "arc"), 0);
  assert.strictEqual(count("l4-150", 1, "player"), 7);
  assert.strictEqual(count("l4-150", 1, "ball"), 1);
  assert.strictEqual(count("l4-150", 1, "cone"), 3);
  assert.strictEqual(count("l4-150", 1, "zone"), 0);
  assert.strictEqual(count("l4-150", 1, "arc"), 0);
  assert.strictEqual(count("l4-151", 1, "player"), 7);
  assert.strictEqual(count("l4-151", 1, "ball"), 1);
  assert.strictEqual(count("l4-151", 1, "cone"), 0);
  assert.strictEqual(count("l4-151", 1, "zone"), 0);
  assert.strictEqual(count("l4-151", 1, "arc"), 0);
  assert.strictEqual(count("l4-152", 1, "player"), 7);
  assert.strictEqual(count("l4-152", 1, "ball"), 1);
  assert.strictEqual(count("l4-152", 1, "cone"), 0);
  assert.strictEqual(count("l4-152", 1, "zone"), 1);
  assert.strictEqual(count("l4-152", 1, "arc"), 0);
  assert.strictEqual(count("l4-154", 3, "player"), 7);
  assert.strictEqual(count("l4-154", 3, "ball"), 1);
  assert.strictEqual(count("l4-154", 3, "cone"), 0);
  assert.strictEqual(count("l4-154", 3, "zone"), 1);
  assert.strictEqual(count("l4-154", 3, "arc"), 0);
  assert.strictEqual(count("l4-156", 3, "player"), 7);
  assert.strictEqual(count("l4-156", 3, "ball"), 1);
  assert.strictEqual(count("l4-156", 3, "cone"), 0);
  assert.strictEqual(count("l4-156", 3, "zone"), 0);
  assert.strictEqual(count("l4-156", 3, "arc"), 0);
  assert.strictEqual(count("l4-157", 3, "player"), 6);
  assert.strictEqual(count("l4-157", 3, "ball"), 1);
  assert.strictEqual(count("l4-157", 3, "cone"), 0);
  assert.strictEqual(count("l4-157", 3, "zone"), 1);
  assert.strictEqual(count("l4-157", 3, "arc"), 0);
  assert.strictEqual(count("l4-176", 0, "player"), 6);
  assert.strictEqual(count("l4-176", 0, "ball"), 1);
  assert.strictEqual(count("l4-176", 0, "cone"), 0);
  assert.strictEqual(count("l4-176", 0, "zone"), 1);
  assert.strictEqual(count("l4-176", 0, "arc"), 0);
  assert.strictEqual(count("l6-48", 0, "player"), 12);
  assert.strictEqual(count("l6-48", 0, "ball"), 1);
  assert.strictEqual(count("l6-48", 0, "cone"), 0);
  assert.strictEqual(count("l6-48", 0, "zone"), 4);
  assert.strictEqual(count("l6-48", 0, "arc"), 0);
  assert.strictEqual(count("l4-141", 0, "player"), 10);
  assert.strictEqual(count("l4-141", 0, "ball"), 1);
  assert.strictEqual(count("l4-141", 0, "cone"), 0);
  assert.strictEqual(count("l4-141", 0, "zone"), 3);
  assert.strictEqual(count("l4-141", 0, "arc"), 0);
  assert.strictEqual(count("l7-16", 1, "player"), 13);
  assert.strictEqual(count("l7-16", 1, "ball"), 1);
  assert.strictEqual(count("l7-16", 1, "cone"), 0);
  assert.strictEqual(count("l7-16", 1, "zone"), 3);
  assert.strictEqual(count("l7-16", 1, "arc"), 0);
  assert.strictEqual(count("l4-186", 0, "player"), 10);
  assert.strictEqual(count("l4-186", 0, "ball"), 1);
  assert.strictEqual(count("l4-186", 0, "cone"), 0);
  assert.strictEqual(count("l4-186", 0, "zone"), 4);
  assert.strictEqual(count("l4-186", 0, "arc"), 0);
  assert.strictEqual(count("b-06", 1, "player"), 2);
  assert.strictEqual(count("b-06", 1, "ball"), 1);
  assert.strictEqual(count("b-06", 1, "cone"), 0);
  assert.strictEqual(count("b-06", 1, "zone"), 1);
  assert.strictEqual(count("b-06", 1, "arc"), 0);
  assert.strictEqual(count("b-07", 1, "player"), 8);
  assert.strictEqual(count("b-07", 1, "ball"), 1);
  assert.strictEqual(count("b-07", 1, "cone"), 0);
  assert.strictEqual(count("b-07", 1, "zone"), 1);
  assert.strictEqual(count("b-07", 1, "arc"), 0);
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
