const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality34-fragment.json");

test("exactly 16 unique quality34 recompositions, q=3 before, improved or floor after", () => {
  assert.strictEqual(frag.scenes.length, 16);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 16);
  const floor = new Set(["f-17[0]"]);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality34-recompose");
    assert.ok(s.why.length > 40, s.id);
    assert.strictEqual(s.quality_before, 3, s.id);
    if (floor.has(`${s.id}[${s.scene}]`))
      assert.strictEqual(s.quality_after, 3, s.id);
    else assert.ok(s.quality_after < s.quality_before, s.id);
  }
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 48);
  // 13 scenes reach q=0; q=1 (15 entities), q=2 (15
  // entities, 10 players) and the q=3 format floor
  // f-17[0] (18 entities, 14 players) are not skipped
  // work. q>=4 pool stays 11/1777, all floor-locked;
  // q=3 pool 275/1777 -> 260/1777 candidate.
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 6);
  assert.strictEqual(frag.scenes.filter(s => s.quality_after === 0).length, 13);
  const count = (id, scene, type) => frag.scenes
    .find(x => x.id === id && x.scene === scene)
    .entities.filter(e => e.type === type).length;
  assert.strictEqual(count("p-57", 0, "player"), 10);
  assert.strictEqual(count("p-57", 0, "ball"), 1);
  assert.strictEqual(count("p-57", 0, "cone"), 0);
  assert.strictEqual(count("p-57", 0, "zone"), 1);
  assert.strictEqual(count("p-57", 0, "arc"), 0);
  assert.strictEqual(count("p-61", 1, "player"), 7);
  assert.strictEqual(count("p-61", 1, "ball"), 1);
  assert.strictEqual(count("p-61", 1, "cone"), 0);
  assert.strictEqual(count("p-61", 1, "zone"), 0);
  assert.strictEqual(count("p-61", 1, "arc"), 0);
  assert.strictEqual(count("p-61", 2, "player"), 6);
  assert.strictEqual(count("p-61", 2, "ball"), 1);
  assert.strictEqual(count("p-61", 2, "cone"), 0);
  assert.strictEqual(count("p-61", 2, "zone"), 1);
  assert.strictEqual(count("p-61", 2, "arc"), 0);
  assert.strictEqual(count("f-17", 0, "player"), 14);
  assert.strictEqual(count("f-17", 0, "ball"), 1);
  assert.strictEqual(count("f-17", 0, "cone"), 0);
  assert.strictEqual(count("f-17", 0, "zone"), 0);
  assert.strictEqual(count("f-17", 0, "arc"), 0);
  assert.strictEqual(count("f-19", 1, "player"), 7);
  assert.strictEqual(count("f-19", 1, "ball"), 1);
  assert.strictEqual(count("f-19", 1, "cone"), 0);
  assert.strictEqual(count("f-19", 1, "zone"), 0);
  assert.strictEqual(count("f-19", 1, "arc"), 0);
  assert.strictEqual(count("p-87", 1, "player"), 9);
  assert.strictEqual(count("p-87", 1, "ball"), 1);
  assert.strictEqual(count("p-87", 1, "cone"), 0);
  assert.strictEqual(count("p-87", 1, "zone"), 1);
  assert.strictEqual(count("p-87", 1, "arc"), 0);
  assert.strictEqual(count("p-98", 0, "player"), 7);
  assert.strictEqual(count("p-98", 0, "ball"), 1);
  assert.strictEqual(count("p-98", 0, "cone"), 0);
  assert.strictEqual(count("p-98", 0, "zone"), 0);
  assert.strictEqual(count("p-98", 0, "arc"), 0);
  assert.strictEqual(count("a-03", 0, "player"), 6);
  assert.strictEqual(count("a-03", 0, "ball"), 1);
  assert.strictEqual(count("a-03", 0, "cone"), 0);
  assert.strictEqual(count("a-03", 0, "zone"), 0);
  assert.strictEqual(count("a-03", 0, "arc"), 0);
  assert.strictEqual(count("a-03", 1, "player"), 6);
  assert.strictEqual(count("a-03", 1, "ball"), 1);
  assert.strictEqual(count("a-03", 1, "cone"), 0);
  assert.strictEqual(count("a-03", 1, "zone"), 1);
  assert.strictEqual(count("a-03", 1, "arc"), 0);
  assert.strictEqual(count("a-27", 0, "player"), 6);
  assert.strictEqual(count("a-27", 0, "ball"), 1);
  assert.strictEqual(count("a-27", 0, "cone"), 0);
  assert.strictEqual(count("a-27", 0, "zone"), 0);
  assert.strictEqual(count("a-27", 0, "arc"), 0);
  assert.strictEqual(count("a-28", 2, "player"), 5);
  assert.strictEqual(count("a-28", 2, "ball"), 1);
  assert.strictEqual(count("a-28", 2, "cone"), 0);
  assert.strictEqual(count("a-28", 2, "zone"), 0);
  assert.strictEqual(count("a-28", 2, "arc"), 0);
  assert.strictEqual(count("a-29", 0, "player"), 7);
  assert.strictEqual(count("a-29", 0, "ball"), 1);
  assert.strictEqual(count("a-29", 0, "cone"), 0);
  assert.strictEqual(count("a-29", 0, "zone"), 0);
  assert.strictEqual(count("a-29", 0, "arc"), 0);
  assert.strictEqual(count("a-30", 1, "player"), 5);
  assert.strictEqual(count("a-30", 1, "ball"), 1);
  assert.strictEqual(count("a-30", 1, "cone"), 0);
  assert.strictEqual(count("a-30", 1, "zone"), 1);
  assert.strictEqual(count("a-30", 1, "arc"), 0);
  assert.strictEqual(count("a-32", 1, "player"), 7);
  assert.strictEqual(count("a-32", 1, "ball"), 1);
  assert.strictEqual(count("a-32", 1, "cone"), 0);
  assert.strictEqual(count("a-32", 1, "zone"), 1);
  assert.strictEqual(count("a-32", 1, "arc"), 0);
  assert.strictEqual(count("a-52", 1, "player"), 7);
  assert.strictEqual(count("a-52", 1, "ball"), 1);
  assert.strictEqual(count("a-52", 1, "cone"), 0);
  assert.strictEqual(count("a-52", 1, "zone"), 0);
  assert.strictEqual(count("a-52", 1, "arc"), 0);
  assert.strictEqual(count("p-47", 2, "player"), 6);
  assert.strictEqual(count("p-47", 2, "ball"), 1);
  assert.strictEqual(count("p-47", 2, "cone"), 0);
  assert.strictEqual(count("p-47", 2, "zone"), 0);
  assert.strictEqual(count("p-47", 2, "arc"), 0);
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
