const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-quality49-fragment.json");

test("exactly 16 unique quality49 recompositions, q=3 floor before and after", () => {
  assert.strictEqual(frag.scenes.length, 16);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 16);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "quality49-recompose");
    assert.ok(s.why.length > 40, s.id);
    // All 16 are pure format floors (ents>=18 + players>=10,
    // or ents>=18 + zones>=3 for l2-26[0]/l7-17[3]); no
    // player/zone deleted to game the rubric, so q stays 3.
    assert.strictEqual(s.quality_before, 3, s.id);
    assert.strictEqual(s.quality_after, 3, s.id);
  }
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_before, 0), 48);
  // q>=4 pool stays 11/1777 floor-locked; q=3 pool stays
  // 68/1777 candidate. Gain is composition only: arrows
  // 52.2-68.9 -> 81.0-84.0, figures spread full pitch.
  assert.strictEqual(
    frag.scenes.reduce((a, s) => a + s.quality_after, 0), 48);
  const count = (id, scene, type) => frag.scenes
    .find(x => x.id === id && x.scene === scene)
    .entities.filter(e => e.type === type).length;
  assert.strictEqual(count("l6-30", 0, "player"), 12);
  assert.strictEqual(count("l6-30", 0, "ball"), 1);
  assert.strictEqual(count("l6-30", 0, "cone"), 0);
  assert.strictEqual(count("l6-30", 0, "zone"), 2);
  assert.strictEqual(count("l6-30", 0, "arc"), 0);
  assert.strictEqual(count("l6-30", 1, "player"), 12);
  assert.strictEqual(count("l6-30", 1, "ball"), 1);
  assert.strictEqual(count("l6-30", 1, "cone"), 0);
  assert.strictEqual(count("l6-30", 1, "zone"), 2);
  assert.strictEqual(count("l6-30", 1, "arc"), 0);
  assert.strictEqual(count("l6-44", 1, "player"), 12);
  assert.strictEqual(count("l6-44", 1, "ball"), 1);
  assert.strictEqual(count("l6-44", 1, "cone"), 0);
  assert.strictEqual(count("l6-44", 1, "zone"), 1);
  assert.strictEqual(count("l6-44", 1, "arc"), 0);
  assert.strictEqual(count("l6-28", 1, "player"), 12);
  assert.strictEqual(count("l6-28", 1, "ball"), 1);
  assert.strictEqual(count("l6-28", 1, "cone"), 0);
  assert.strictEqual(count("l6-28", 1, "zone"), 2);
  assert.strictEqual(count("l6-28", 1, "arc"), 0);
  assert.strictEqual(count("l6-40", 2, "player"), 12);
  assert.strictEqual(count("l6-40", 2, "ball"), 1);
  assert.strictEqual(count("l6-40", 2, "cone"), 0);
  assert.strictEqual(count("l6-40", 2, "zone"), 2);
  assert.strictEqual(count("l6-40", 2, "arc"), 0);
  assert.strictEqual(count("l4-139", 0, "player"), 12);
  assert.strictEqual(count("l4-139", 0, "ball"), 1);
  assert.strictEqual(count("l4-139", 0, "cone"), 0);
  assert.strictEqual(count("l4-139", 0, "zone"), 1);
  assert.strictEqual(count("l4-139", 0, "arc"), 0);
  assert.strictEqual(count("l4-144", 0, "player"), 16);
  assert.strictEqual(count("l4-144", 0, "ball"), 2);
  assert.strictEqual(count("l4-144", 0, "cone"), 6);
  assert.strictEqual(count("l4-144", 0, "zone"), 0);
  assert.strictEqual(count("l4-144", 0, "arc"), 1);
  assert.strictEqual(count("l2-26", 0, "player"), 7);
  assert.strictEqual(count("l2-26", 0, "ball"), 1);
  assert.strictEqual(count("l2-26", 0, "cone"), 0);
  assert.strictEqual(count("l2-26", 0, "zone"), 8);
  assert.strictEqual(count("l2-26", 0, "arc"), 0);
  assert.strictEqual(count("l6-37", 0, "player"), 14);
  assert.strictEqual(count("l6-37", 0, "ball"), 1);
  assert.strictEqual(count("l6-37", 0, "cone"), 2);
  assert.strictEqual(count("l6-37", 0, "zone"), 1);
  assert.strictEqual(count("l6-37", 0, "arc"), 0);
  assert.strictEqual(count("l4-148", 2, "player"), 10);
  assert.strictEqual(count("l4-148", 2, "ball"), 1);
  assert.strictEqual(count("l4-148", 2, "cone"), 2);
  assert.strictEqual(count("l4-148", 2, "zone"), 1);
  assert.strictEqual(count("l4-148", 2, "arc"), 0);
  assert.strictEqual(count("l7-17", 3, "player"), 7);
  assert.strictEqual(count("l7-17", 3, "ball"), 1);
  assert.strictEqual(count("l7-17", 3, "cone"), 4);
  assert.strictEqual(count("l7-17", 3, "zone"), 7);
  assert.strictEqual(count("l7-17", 3, "arc"), 0);
  assert.strictEqual(count("l4-147", 0, "player"), 14);
  assert.strictEqual(count("l4-147", 0, "ball"), 1);
  assert.strictEqual(count("l4-147", 0, "cone"), 0);
  assert.strictEqual(count("l4-147", 0, "zone"), 0);
  assert.strictEqual(count("l4-147", 0, "arc"), 0);
  assert.strictEqual(count("l4-137", 3, "player"), 14);
  assert.strictEqual(count("l4-137", 3, "ball"), 1);
  assert.strictEqual(count("l4-137", 3, "cone"), 0);
  assert.strictEqual(count("l4-137", 3, "zone"), 0);
  assert.strictEqual(count("l4-137", 3, "arc"), 0);
  assert.strictEqual(count("l6-47", 2, "player"), 12);
  assert.strictEqual(count("l6-47", 2, "ball"), 1);
  assert.strictEqual(count("l6-47", 2, "cone"), 0);
  assert.strictEqual(count("l6-47", 2, "zone"), 2);
  assert.strictEqual(count("l6-47", 2, "arc"), 0);
  assert.strictEqual(count("l7-16", 0, "player"), 12);
  assert.strictEqual(count("l7-16", 0, "ball"), 1);
  assert.strictEqual(count("l7-16", 0, "cone"), 0);
  assert.strictEqual(count("l7-16", 0, "zone"), 2);
  assert.strictEqual(count("l7-16", 0, "arc"), 0);
  assert.strictEqual(count("l6-36", 0, "player"), 12);
  assert.strictEqual(count("l6-36", 0, "ball"), 1);
  assert.strictEqual(count("l6-36", 0, "cone"), 2);
  assert.strictEqual(count("l6-36", 0, "zone"), 1);
  assert.strictEqual(count("l6-36", 0, "arc"), 0);
  // no templated geometry: no two scenes share player paths
  const geom = frag.scenes.map(s => JSON.stringify(
    s.entities.filter(e => e.type === "player").map(e => e.path)));
  assert.strictEqual(new Set(geom).size, 16);
});
test("each scene: one huge arrow >=80, ring at arrow head, verdict, no colour", () => {
  for (const s of frag.scenes) {
    const arrows = s.entities.filter(e => e.type === "arrow");
    assert.strictEqual(arrows.length, 1, s.id);
    const a = arrows[0];
    assert.ok(Math.hypot(a.to[0] - a.from[0], a.to[1] - a.from[1]) >= 80, s.id);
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
