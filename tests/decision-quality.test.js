/* Decision Trainer quality regressions (Nov 25 2026, Instinct). Engine and shuffle logic only, not UI flow or pixels. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const store = new Map();
const localStorage = { getItem: k => store.has(k) ? store.get(k) : null, setItem: (k, v) => store.set(k, String(v)), removeItem: k => store.delete(k) };
const root = path.join(__dirname, "..");
const DE = new Function("localStorage", fs.readFileSync(path.join(root, "js/decision-engine.js"), "utf8") + "\nreturn DecisionEngine;")(localStorage);
const trainerSrc = fs.readFileSync(path.join(root, "js/decision-trainer.js"), "utf8");
const dtShuffle = new Function(trainerSrc.slice(trainerSrc.indexOf("function dtShuffle"), trainerSrc.indexOf("function renderDecision")) + "\nreturn dtShuffle;")();
const WHY = "Presses the trigger but the cost is the space behind if it fails.";
const reset = () => { store.clear(); DE.load(); };
const KEYS = { "two-v-one": ["def", "dist", "chaser"] };

test("the strong option is not the longest by a wide margin (length must not give the answer away)", () => {
  for (const s of DE.scenarios) {
    const strong = s.options.find(o => o.v === "strong").t.length;
    const others = s.options.filter(o => o.v !== "strong").map(o => o.t.length);
    assert.ok(strong <= 1.6 * Math.max(...others), `${s.id}: strong ${strong} vs longest other ${Math.max(...others)}`);
    assert.ok(Math.min(...others) >= 0.4 * strong, `${s.id}: a weak option is under 40% of the strong one`);
  }
});

test("shuffle keeps every item, is deterministic per seed and spreads the strong option across positions", () => {
  const sc = DE.scenarios[0];
  const a = dtShuffle(sc.options, 123).map(o => o.id), b = dtShuffle(sc.options, 123).map(o => o.id);
  assert.deepEqual(a, b);
  assert.deepEqual([...a].sort(), sc.options.map(o => o.id).sort());
  for (const s of DE.scenarios) {
    const pos = new Set(); let first = 0;
    for (let seed = 1; seed <= 60; seed++) {
      const i = dtShuffle(s.options, seed).findIndex(o => o.v === "strong");
      pos.add(i); if (i === 0) first++;
    }
    assert.ok(pos.size >= 3, `${s.id}: strong option lands in ${pos.size} positions`);
    assert.ok(first <= 30, `${s.id}: strong first in ${first}/60`);
    const keyFirst = Array.from({ length: 60 }, (_, k) => dtShuffle(s.cues, k + 1)[0].key).filter(Boolean).length;
    assert.ok(keyFirst < 60, `${s.id}: key cue always first`);
  }
});

test("an immediate retry cannot climb the revisit ladder", () => {
  reset();
  const keys = DE.get("two-v-one").cues.filter(c => c.key).map(c => c.id);
  const t0 = 1_800_000_000_000;
  assert.equal(DE.record("two-v-one", "carry-pass", keys, WHY, t0).attempt.box, 1);
  assert.equal(DE.record("two-v-one", "carry-pass", keys, WHY, t0 + 5 * 60000).attempt.box, 1, "retry minutes later stays at box 1");
  assert.equal(DE.record("two-v-one", "carry-pass", keys, WHY, t0 + 10 * 60000).attempt.box, 1);
  assert.equal(DE.record("two-v-one", "carry-pass", keys, WHY, t0 + 2 * 86400_000).attempt.box, 2, "a spaced success still promotes");
});

test("a weak first try then an immediate strong retry earns box 1, not more, and a weak retry resets to 0", () => {
  reset();
  const keys = DE.get("two-v-one").cues.filter(c => c.key).map(c => c.id);
  const t0 = 1_800_000_000_000;
  assert.equal(DE.record("two-v-one", "wait", [], WHY, t0).attempt.box, 0);
  assert.equal(DE.record("two-v-one", "carry-pass", keys, WHY, t0 + 60000).attempt.box, 1);
  assert.equal(DE.record("two-v-one", "wait", [], WHY, t0 + 120000).attempt.box, 0);
});
