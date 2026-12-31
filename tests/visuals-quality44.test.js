const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality44-fragment.json");

test("exactly 16 unique quality44 recompositions, q=3 before, floor-aware after", () => {
  assert.strictEqual(frag.scenes.length, 16);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 16);
  const floor = new Set(["l3-2[0]"]);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality44-recompose");
    assert.ok(s.why.length > 40, s.id);
    assert.strictEqual(s.quality_before, 3, s.id);
    if (floor.has(`${s.id}[${s.scene}]`))
      assert.strictEqual(s.quality_after, 3, s.id);
    else assert.ok(s.quality_after < s.quality_before, s.id);
  }
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 48);
  // Eleven scenes reach q=0, three q=1 (l6-26[2]: 15
  // entities, ents>=15 floor; l6-23[0]/[1]: 4 zones,
  // zones>=3 floor), one q=2 (l4-174[0]: 16 entities,
  // 10 players), one stays q=3 on format floors
  // (l3-2[0]: 22 ents, 12 players: ents>=18 +
  // players>=10, no player deleted). q>=4 pool stays
  // 11/1777 floor-locked; q=3 pool 122/1777 ->
  // 107/1777 candidate.
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 8);
  assert.strictEqual(frag.scenes.filter(s => s.quality_after === 0).length, 11);
  const count = (id, scene, type) => frag.scenes
    .find(x => x.id === id && x.scene === scene)
    .entities.filter(e => e.type === type).length;
  assert.strictEqual(count("l2-3", 3, "player"), 8);
  assert.strictEqual(count("l2-3", 3, "ball"), 1);
  assert.strictEqual(count("l2-3", 3, "cone"), 0);
  assert.strictEqual(count("l2-3", 3, "zone"), 1);
  assert.strictEqual(count("l2-3", 3, "arc"), 0);
  assert.strictEqual(count("l4-115", 0, "player"), 7);
  assert.strictEqual(count("l4-115", 0, "ball"), 1);
  assert.strictEqual(count("l4-115", 0, "cone"), 0);
  assert.strictEqual(count("l4-115", 0, "zone"), 0);
  assert.strictEqual(count("l4-115", 0, "arc"), 0);
  assert.strictEqual(count("l4-115", 3, "player"), 6);
  assert.strictEqual(count("l4-115", 3, "ball"), 1);
  assert.strictEqual(count("l4-115", 3, "cone"), 0);
  assert.strictEqual(count("l4-115", 3, "zone"), 0);
  assert.strictEqual(count("l4-115", 3, "arc"), 0);
  assert.strictEqual(count("a-42", 2, "player"), 6);
  assert.strictEqual(count("a-42", 2, "ball"), 1);
  assert.strictEqual(count("a-42", 2, "cone"), 0);
  assert.strictEqual(count("a-42", 2, "zone"), 0);
  assert.strictEqual(count("a-42", 2, "arc"), 0);
  assert.strictEqual(count("l4-174", 0, "player"), 10);
  assert.strictEqual(count("l4-174", 0, "ball"), 1);
  assert.strictEqual(count("l4-174", 0, "cone"), 0);
  assert.strictEqual(count("l4-174", 0, "zone"), 1);
  assert.strictEqual(count("l4-174", 0, "arc"), 0);
  assert.strictEqual(count("l6-26", 2, "player"), 8);
  assert.strictEqual(count("l6-26", 2, "ball"), 1);
  assert.strictEqual(count("l6-26", 2, "cone"), 0);
  assert.strictEqual(count("l6-26", 2, "zone"), 2);
  assert.strictEqual(count("l6-26", 2, "arc"), 0);
  assert.strictEqual(count("l6-27", 0, "player"), 4);
  assert.strictEqual(count("l6-27", 0, "ball"), 1);
  assert.strictEqual(count("l6-27", 0, "cone"), 0);
  assert.strictEqual(count("l6-27", 0, "zone"), 1);
  assert.strictEqual(count("l6-27", 0, "arc"), 0);
  assert.strictEqual(count("f-09", 0, "player"), 6);
  assert.strictEqual(count("f-09", 0, "ball"), 1);
  assert.strictEqual(count("f-09", 0, "cone"), 0);
  assert.strictEqual(count("f-09", 0, "zone"), 0);
  assert.strictEqual(count("f-09", 0, "arc"), 0);
  assert.strictEqual(count("l3-2", 0, "player"), 12);
  assert.strictEqual(count("l3-2", 0, "ball"), 1);
  assert.strictEqual(count("l3-2", 0, "cone"), 4);
  assert.strictEqual(count("l3-2", 0, "zone"), 1);
  assert.strictEqual(count("l3-2", 0, "arc"), 0);
  assert.strictEqual(count("l3-2", 2, "player"), 5);
  assert.strictEqual(count("l3-2", 2, "ball"), 1);
  assert.strictEqual(count("l3-2", 2, "cone"), 0);
  assert.strictEqual(count("l3-2", 2, "zone"), 0);
  assert.strictEqual(count("l3-2", 2, "arc"), 0);
  assert.strictEqual(count("l4-116", 2, "player"), 6);
  assert.strictEqual(count("l4-116", 2, "ball"), 1);
  assert.strictEqual(count("l4-116", 2, "cone"), 0);
  assert.strictEqual(count("l4-116", 2, "zone"), 1);
  assert.strictEqual(count("l4-116", 2, "arc"), 0);
  assert.strictEqual(count("l7-2", 0, "player"), 6);
  assert.strictEqual(count("l7-2", 0, "ball"), 1);
  assert.strictEqual(count("l7-2", 0, "cone"), 0);
  assert.strictEqual(count("l7-2", 0, "zone"), 0);
  assert.strictEqual(count("l7-2", 0, "arc"), 0);
  assert.strictEqual(count("a-44", 1, "player"), 7);
  assert.strictEqual(count("a-44", 1, "ball"), 1);
  assert.strictEqual(count("a-44", 1, "cone"), 0);
  assert.strictEqual(count("a-44", 1, "zone"), 1);
  assert.strictEqual(count("a-44", 1, "arc"), 0);
  assert.strictEqual(count("l4-175", 2, "player"), 6);
  assert.strictEqual(count("l4-175", 2, "ball"), 1);
  assert.strictEqual(count("l4-175", 2, "cone"), 0);
  assert.strictEqual(count("l4-175", 2, "zone"), 0);
  assert.strictEqual(count("l4-175", 2, "arc"), 0);
  assert.strictEqual(count("l6-23", 0, "player"), 2);
  assert.strictEqual(count("l6-23", 0, "ball"), 1);
  assert.strictEqual(count("l6-23", 0, "cone"), 0);
  assert.strictEqual(count("l6-23", 0, "zone"), 4);
  assert.strictEqual(count("l6-23", 0, "arc"), 0);
  assert.strictEqual(count("l6-23", 1, "player"), 4);
  assert.strictEqual(count("l6-23", 1, "ball"), 1);
  assert.strictEqual(count("l6-23", 1, "cone"), 0);
  assert.strictEqual(count("l6-23", 1, "zone"), 4);
  assert.strictEqual(count("l6-23", 1, "arc"), 0);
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
