// Guard test: visuals-tifo-hand-extend6 fragment (2026-12-30 01:05 lane, final-step segment 4.5-14.4).
// Run: node --test tests/visuals-tifo-hand-extend6.test.js
const test = require('node:test');
const assert = require('node:assert');
const frag = require('../content/lesson-visuals/fragments/visuals0105-fragment.json');
const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);

test('exactly 20 hand-extend scenes, unique, each with a why', () => {
  assert.strictEqual(frag.scenes.length, 20);
  const keys = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(keys).size, 20);
  for (const s of frag.scenes) {
    assert.strictEqual(s.kind, 'hand-extend', s.id);
    assert.ok(s.why && s.why.length > 20, s.id);
    assert.ok(s.extension >= 2.4 && s.extension <= 12.3, s.id);
    assert.ok(s.fails.includes('arrow'), s.id);
  }
});

test('every added arrow is huge, in-frame, no colour; moves land on arrow tip', () => {
  for (const s of frag.scenes) {
    const arrows = s.add.filter(e => e.type === 'arrow');
    assert.strictEqual(arrows.length, 1, s.id);
    const a = arrows[0];
    assert.ok(dist(a.from, a.to) >= 15, `${s.id} arrow ${dist(a.from, a.to)}`);
    assert.deepStrictEqual(a.phase, [0, 1]);
    for (const e of s.add) assert.ok(!('color' in e) && !('colour' in e));
    for (const pt of [a.from, a.to])
      assert.ok(pt[0] >= 1 && pt[0] <= 99 && pt[1] >= 1 && pt[1] <= 59, s.id);
    assert.ok(s.move.length >= 1, s.id);
    for (const m of s.move) {
      assert.deepStrictEqual(m.to, a.to, `${s.id} ${m.entity}`);
      assert.ok(dist(m.from, m.to) >= 2.3, `${s.id} ${m.entity}`);
    }
    assert.ok(s.move.some(m => m.entity === s.source_entity), s.id);
  }
});

test('ring/zone added only where that fail was present', () => {
  for (const s of frag.scenes) {
    assert.strictEqual(s.add.some(e => e.type === 'ring'), s.fails.includes('ring'), s.id);
    assert.strictEqual(s.add.some(e => e.type === 'zone'), s.fails.includes('zone'), s.id);
    for (const e of s.add) {
      if (e.type === 'ring') assert.strictEqual(e.ring[2], 4.2);
      if (e.type === 'zone') assert.deepStrictEqual(e.rect.slice(2), [18, 16]);
    }
  }
});
