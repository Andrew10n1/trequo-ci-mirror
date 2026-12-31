const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality48-fragment.json");

test("exactly 16 unique quality48 recompositions, q=3 before, floor-aware after", () => {
  assert.strictEqual(frag.scenes.length, 16);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 16);
  const floor = new Set(["l4-180[2]", "l4-128[3]", "l6-14[1]", "l4-136[3]", "l6-46[2]"]);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality48-recompose");
    assert.ok(s.why.length > 40, s.id);
    assert.strictEqual(s.quality_before, 3, s.id);
    if (floor.has(`${s.id}[${s.scene}]`))
      assert.strictEqual(s.quality_after, 3, s.id);
    else assert.ok(s.quality_after < s.quality_before, s.id);
  }
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 48);
  // Five scenes reach q=0, one q=1 (l4-177[2]: 3 nested
  // zones, no ball), five q=2 (l4-143[1], l4-182[1],
  // p-87[0], l4-141[2], l4-40[2]), five stay q=3 on format
  // floors (18-22 ents, 10-16 players or 3 zones + 6 balls;
  // no player/zone deleted). q>=4 pool stays 11/1777
  // floor-locked; q=3 pool 79/1777 -> 68/1777 candidate,
  // remaining 68 all pure format floors.
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 26);
  assert.strictEqual(frag.scenes.filter(s => s.quality_after === 0).length, 5);
  const count = (id, scene, type) => frag.scenes
    .find(x => x.id === id && x.scene === scene)
    .entities.filter(e => e.type === type).length;
  assert.strictEqual(count("l4-143", 1, "player"), 8);
  assert.strictEqual(count("l4-143", 1, "ball"), 1);
  assert.strictEqual(count("l4-143", 1, "cone"), 0);
  assert.strictEqual(count("l4-143", 1, "zone"), 4);
  assert.strictEqual(count("l4-143", 1, "arc"), 0);
  assert.strictEqual(count("l4-177", 2, "player"), 4);
  assert.strictEqual(count("l4-177", 2, "ball"), 0);
  assert.strictEqual(count("l4-177", 2, "cone"), 0);
  assert.strictEqual(count("l4-177", 2, "zone"), 3);
  assert.strictEqual(count("l4-177", 2, "arc"), 0);
  assert.strictEqual(count("l4-182", 1, "player"), 5);
  assert.strictEqual(count("l4-182", 1, "ball"), 4);
  assert.strictEqual(count("l4-182", 1, "cone"), 0);
  assert.strictEqual(count("l4-182", 1, "zone"), 3);
  assert.strictEqual(count("l4-182", 1, "arc"), 0);
  assert.strictEqual(count("l4-105", 0, "player"), 6);
  assert.strictEqual(count("l4-105", 0, "ball"), 1);
  assert.strictEqual(count("l4-105", 0, "cone"), 0);
  assert.strictEqual(count("l4-105", 0, "zone"), 0);
  assert.strictEqual(count("l4-105", 0, "arc"), 0);
  assert.strictEqual(count("l4-123", 1, "player"), 7);
  assert.strictEqual(count("l4-123", 1, "ball"), 1);
  assert.strictEqual(count("l4-123", 1, "cone"), 0);
  assert.strictEqual(count("l4-123", 1, "zone"), 1);
  assert.strictEqual(count("l4-123", 1, "arc"), 0);
  assert.strictEqual(count("l4-124", 3, "player"), 6);
  assert.strictEqual(count("l4-124", 3, "ball"), 1);
  assert.strictEqual(count("l4-124", 3, "cone"), 0);
  assert.strictEqual(count("l4-124", 3, "zone"), 1);
  assert.strictEqual(count("l4-124", 3, "arc"), 0);
  assert.strictEqual(count("l4-154", 2, "player"), 6);
  assert.strictEqual(count("l4-154", 2, "ball"), 1);
  assert.strictEqual(count("l4-154", 2, "cone"), 3);
  assert.strictEqual(count("l4-154", 2, "zone"), 0);
  assert.strictEqual(count("l4-154", 2, "arc"), 0);
  assert.strictEqual(count("l4-160", 0, "player"), 7);
  assert.strictEqual(count("l4-160", 0, "ball"), 1);
  assert.strictEqual(count("l4-160", 0, "cone"), 0);
  assert.strictEqual(count("l4-160", 0, "zone"), 0);
  assert.strictEqual(count("l4-160", 0, "arc"), 0);
  assert.strictEqual(count("l4-180", 2, "player"), 7);
  assert.strictEqual(count("l4-180", 2, "ball"), 6);
  assert.strictEqual(count("l4-180", 2, "cone"), 0);
  assert.strictEqual(count("l4-180", 2, "zone"), 3);
  assert.strictEqual(count("l4-180", 2, "arc"), 0);
  assert.strictEqual(count("l4-128", 3, "player"), 10);
  assert.strictEqual(count("l4-128", 3, "ball"), 1);
  assert.strictEqual(count("l4-128", 3, "cone"), 4);
  assert.strictEqual(count("l4-128", 3, "zone"), 0);
  assert.strictEqual(count("l4-128", 3, "arc"), 0);
  assert.strictEqual(count("p-87", 0, "player"), 12);
  assert.strictEqual(count("p-87", 0, "ball"), 1);
  assert.strictEqual(count("p-87", 0, "cone"), 0);
  assert.strictEqual(count("p-87", 0, "zone"), 0);
  assert.strictEqual(count("p-87", 0, "arc"), 0);
  assert.strictEqual(count("l4-141", 2, "player"), 11);
  assert.strictEqual(count("l4-141", 2, "ball"), 1);
  assert.strictEqual(count("l4-141", 2, "cone"), 0);
  assert.strictEqual(count("l4-141", 2, "zone"), 0);
  assert.strictEqual(count("l4-141", 2, "arc"), 0);
  assert.strictEqual(count("l4-40", 2, "player"), 5);
  assert.strictEqual(count("l4-40", 2, "ball"), 1);
  assert.strictEqual(count("l4-40", 2, "cone"), 2);
  assert.strictEqual(count("l4-40", 2, "zone"), 3);
  assert.strictEqual(count("l4-40", 2, "arc"), 0);
  assert.strictEqual(count("l6-14", 1, "player"), 12);
  assert.strictEqual(count("l6-14", 1, "ball"), 1);
  assert.strictEqual(count("l6-14", 1, "cone"), 0);
  assert.strictEqual(count("l6-14", 1, "zone"), 1);
  assert.strictEqual(count("l6-14", 1, "arc"), 0);
  assert.strictEqual(count("l4-136", 3, "player"), 16);
  assert.strictEqual(count("l4-136", 3, "ball"), 1);
  assert.strictEqual(count("l4-136", 3, "cone"), 0);
  assert.strictEqual(count("l4-136", 3, "zone"), 1);
  assert.strictEqual(count("l4-136", 3, "arc"), 0);
  assert.strictEqual(count("l6-46", 2, "player"), 12);
  assert.strictEqual(count("l6-46", 2, "ball"), 1);
  assert.strictEqual(count("l6-46", 2, "cone"), 0);
  assert.strictEqual(count("l6-46", 2, "zone"), 2);
  assert.strictEqual(count("l6-46", 2, "arc"), 0);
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
