const test = require("node:test");
const assert = require("node:assert");
const frag = require("../content/lesson-visuals/fragments/visuals-strict15-fragment.json");

test("exactly 15 unique strict15 redesigns with semantic why", () => {
  assert.strictEqual(frag.scenes.length, 15);
  const ids = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(ids).size, 15);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, "strict15-redesign");
    assert.ok(s.why.length > 40, s.id);
    assert.ok(s.fails_before.includes("arrow"), s.id);
  }
  // 9 ring failures and 2 zone failures on base, all closed here
  assert.strictEqual(
    frag.scenes.filter(s => s.fails_before.includes("ring")).length, 9);
  assert.strictEqual(
    frag.scenes.filter(s => s.fails_before.includes("zone")).length, 2);
  // ball-less scenes stay ball-less: no fabricated ball
  for (const id of ["l4-8", "l4-7", "l4-14", "l6-20"]) {
    for (const s of frag.scenes.filter(x => x.id === id)) {
      assert.ok(!s.entities.some(e => e.type === "ball"), id);
    }
  }
  // keeper 1:1 keeps its two goal cones
  const keeper = frag.scenes.find(x => x.id === "l4-47");
  assert.strictEqual(
    keeper.entities.filter(e => e.type === "cone").length, 2);
});

test("each scene: one huge arrow, ringed focal, verdict, zone, no colour", () => {
  for (const s of frag.scenes) {
    const arrows = s.entities.filter(e => e.type === "arrow");
    assert.strictEqual(arrows.length, 1, s.id);
    const a = arrows[0];
    assert.ok(Math.hypot(a.to[0] - a.from[0], a.to[1] - a.from[1]) >= 15, s.id);
    assert.deepStrictEqual(a.phase, [0, 1]);
    assert.ok(["pass", "run", "press"].includes(a.style), s.id);
    assert.strictEqual(s.entities.filter(e => e.type === "ring").length, 1, s.id);
    assert.ok(s.entities.some(e => e.type === "zone"), s.id);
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
    // l6-37 whole-line shift: 14 players + ball/arrow/ring/zone/labels = 20
    assert.ok(s.entities.length <= 22, s.id);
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
