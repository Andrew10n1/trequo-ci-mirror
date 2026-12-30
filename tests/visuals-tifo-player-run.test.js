// Guard test: visuals-tifo-player-run fragment (2026-12-29 22:01 lane).
// Run: node --test tests/visuals-tifo-player-run.test.js
const test = require('node:test');
const assert = require('node:assert');
const frag = require('../content/lesson-visuals/fragments/visuals2201-fragment.json');
const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);

test('exactly 54 scenes: 38 segment + 14 chord + 2 ring-only, unique', () => {
  assert.strictEqual(frag.scenes.length, 54);
  const kinds = {};
  for (const s of frag.scenes) kinds[s.kind] = (kinds[s.kind] || 0) + 1;
  assert.deepStrictEqual(kinds, { segment: 38, chord: 14, 'ring-only': 2 });
  const keys = frag.scenes.map(s => `${s.id}[${s.scene}]`);
  assert.strictEqual(new Set(keys).size, 54);
});

test('every added arrow is a huge run arrow in-frame, no colour', () => {
  let arrows = 0;
  for (const s of frag.scenes) for (const e of s.add) {
    assert.ok(!('color' in e) && !('colour' in e));
    if (e.type === 'arrow') {
      arrows++;
      assert.strictEqual(e.style, 'run');
      assert.deepStrictEqual(e.phase, [0, 1]);
      assert.ok(dist(e.from, e.to) >= 15, `${s.id} arrow ${dist(e.from, e.to)}`);
      for (const pt of [e.from, e.to])
        assert.ok(pt[0] >= 0 && pt[0] <= 100 && pt[1] >= 0 && pt[1] <= 60);
    }
    if (e.type === 'ring') assert.strictEqual(e.ring[2], 4.2);
    if (e.type === 'zone') assert.deepStrictEqual(e.rect.slice(2), [18, 16]);
  }
  assert.strictEqual(arrows, 52);
});

test('ring/zone added only where that fail was present', () => {
  for (const s of frag.scenes) {
    assert.strictEqual(s.add.some(e => e.type === 'ring'), s.fails.includes('ring'), s.id);
    assert.strictEqual(s.add.some(e => e.type === 'zone'), s.fails.includes('zone'), s.id);
    if (s.kind === 'ring-only') assert.deepStrictEqual(s.fails, ['ring']);
    else assert.ok(s.fails.includes('arrow'), s.id);
  }
});
