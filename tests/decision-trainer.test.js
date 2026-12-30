/* Decision Trainer engine tests (Nov 25 2026, Instinct). Unit scope: engine logic only, not UI flow. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const store = new Map();
const localStorage = { getItem: k => store.has(k) ? store.get(k) : null, setItem: (k, v) => store.set(k, String(v)), removeItem: k => store.delete(k) };
const DE = new Function("localStorage", fs.readFileSync(path.join(__dirname, "..", "js/decision-engine.js"), "utf8") + "\nreturn DecisionEngine;")(localStorage);
const WHY = "Presses the trigger but the cost is the space behind if it fails.";
const reset = () => { store.clear(); DE.load(); };

test("every scenario is well formed with a strong option and distractor cues", () => {
  assert.ok(DE.scenarios.length >= 6);
  const ids = new Set();
  for (const s of DE.scenarios) {
    assert.ok(!ids.has(s.id)); ids.add(s.id);
    assert.ok(s.options.length >= 4 && s.options.some(o => o.v === "strong"), s.id);
    assert.ok(s.options.every(o => o.why && o.cost && ["strong", "defensible", "risky"].includes(o.v)), s.id);
    assert.ok(s.cues.some(c => c.key) && s.cues.some(c => !c.key), s.id + " needs key and distractor cues");
    assert.ok(s.players.length >= 5 && s.players.every(p => p.x >= 0 && p.x <= 100 && p.y >= 0 && p.y <= 64), s.id + " players on pitch");
    assert.ok(s.players.some(p => p.you), s.id + " needs a you marker");
  }
});
test("feedback requires reasoning and gives no numeric grade", () => {
  reset();
  assert.throws(() => DE.review("press-trigger", "hold", [], "meh"), /reasoning/);
  const fb = DE.review("press-trigger", "hold", ["back"], WHY);
  assert.equal(fb.verdict, "defensible");
  assert.ok(!("score" in fb) && !("grade" in fb));
  assert.match(fb.limits, /not validated/);
  assert.ok(fb.prompts.some(p => /stronger fit/.test(p)));
});
test("cue check separates noticed, missed and distractor cues", () => {
  reset();
  const s = DE.get("press-trigger");
  const c = DE.cueCheck(s, ["back", "kit"]);
  assert.deepEqual(c.noticed.map(x => x.id), ["back"]);
  assert.equal(c.missed.length, 2);
  assert.deepEqual(c.distractors.map(x => x.id), ["kit"]);
});
test("a risky choice with thin cue reading is not marked as learned and comes back at once", () => {
  reset();
  const t0 = 1_000_000;
  const r = DE.record("two-v-one", "wait", [], WHY, t0);
  assert.equal(r.attempt.box, 0);
  assert.equal(r.attempt.due, t0);
  assert.ok(DE.progress().struggle.includes("two-v-one"));
});
test("strong choice with full cue reading moves up the spacing boxes and is not due until later", () => {
  reset();
  const t0 = 5_000_000;
  const keys = DE.get("two-v-one").cues.filter(c => c.key).map(c => c.id);
  const a = DE.record("two-v-one", "carry-pass", keys, WHY, t0).attempt;
  assert.equal(a.box, 1);
  assert.equal(DE.isDue("two-v-one", t0 + 3600_000), false);
  assert.equal(DE.isDue("two-v-one", t0 + 2 * 86400_000), true);
  const b = DE.record("two-v-one", "carry-pass", keys, WHY, t0 + 2 * 86400_000).attempt;
  assert.equal(b.box, 2);
});
test("queue puts untried first, then struggles before strong, and hides not-yet-due", () => {
  reset();
  const now = Date.now();
  const keys = DE.get("press-trigger").cues.filter(c => c.key).map(c => c.id);
  DE.record("press-trigger", "press-curve", keys, WHY, now);
  assert.ok(!DE.queue(now + 1000).some(s => s.id === "press-trigger"), "strong and not due is hidden");
  DE.record("two-v-one", "wait", [], WHY, now);
  const q = DE.queue(now + 1000).map(s => s.id);
  assert.ok(q.indexOf("build-vs-press") < q.indexOf("two-v-one"), "untried before struggle");
});
test("persistence round-trips and survives corrupt storage", () => {
  reset();
  DE.record("corner-def", "line", [], WHY);
  DE.load();
  assert.equal(DE.state.attempts.length, 1);
  store.set("pitchcraft.decision.v1", "{broken");
  DE.load();
  assert.deepEqual(DE.state.attempts, []);
});
test("coach summary carries the learner's reasoning and the heuristic caveat", () => {
  reset();
  DE.record("corner-def", "zonal-core", [], WHY);
  const t = DE.coachSummary("corner-def");
  assert.match(t, /heuristic, not validated/);
  assert.ok(t.includes(WHY));
});
test("every scenario names source claims that exist and are source-verified, plus labelled judgment", () => {
  const review = require(path.join(__dirname, "..", "content/quality-review.json"));
  const claims = {};
  for (const l of Object.values(review.lessons)) for (const c of l.claims) claims[c.id] = c;
  for (const s of DE.scenarios) {
    assert.ok(s.sources.length >= 1 && s.judgment.length > 30, s.id);
    for (const src of s.sources) {
      assert.ok(claims[src.id], `${s.id}: claim ${src.id} must exist`);
      assert.equal(claims[src.id].verification, "source-verified", `${s.id}: ${src.id} must be source-verified`);
    }
  }
  const fb = DE.review("press-trigger", "hold", [], "Safe but I give up the trigger entirely here.");
  assert.ok(fb.sources.length && fb.judgment);
});
