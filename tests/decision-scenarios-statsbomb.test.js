// The shipped StatsBomb scenarios, validated through the real DecisionEngine.review.
// Lane 6 deepening 4 (4 Dec 2026): the asset was regenerated with the current
// js/statsbomb.js scenarios() (video-data-study deepening 2), which adds the
// tempo / lane / press builders. The 7 older scenarios are unchanged; the new
// one is the France tempo swing. Lane and press scenarios are NOT in this file:
// the 78-event sample has no Pressure events at all, and no lane carries 60%+
// of a team's passes (France best 5 of 11, Croatia best 10 of 19) — the builders
// exist and are covered by tests/statsbomb-analysis.test.js on the
// video-data-study branch, so a future match file with pressures or a dominant
// lane will produce them on regeneration. Nothing here is invented.
// Lane 6 deepening 5 (4 Dec 2026): regenerated again from the fixed generator
// (video-data-study deepening 4) — 8 → 12 scenarios, wart-free: the tempo setup
// now reads "(1 event)", not "(1 events)", and the length cues are gone
// (0 of 12 by the decision-quality rule). New: progressive-pass leader (France
// only), finishing vs chances (both teams), pass direction (Croatia only).
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const DE = (() => {
  // DecisionEngine only touches localStorage in load()/save(); the review path
  // never does. Same Map-backed stub as tests/decision-trainer.test.js.
  const store = new Map();
  const localStorage = { getItem: (k) => (store.has(k) ? store.get(k) : null), setItem: (k, v) => store.set(k, String(v)), removeItem: (k) => store.delete(k) };
  return new Function("localStorage", fs.readFileSync(path.join(__dirname, "..", "js/decision-engine.js"), "utf8") + "\nreturn DecisionEngine;")(localStorage);
})();
const asset = require(path.join(__dirname, "..", "android/app/src/main/assets/decision_scenarios_statsbomb.json"));
DE.scenarios = asset.scenarios;

// Reasoning that names the risk, so the review has nothing to prompt about.
const REASON = "I chose this because the numbers back it, but if it fails the cost is a wrong call.";

test("shipped StatsBomb scenarios: 12, unique ids, one strong + two risky options each", () => {
  assert.equal(asset.match, "France v Croatia, 2018 World Cup final");
  assert.equal(asset.scenarios.length, 12);
  const ids = new Set();
  for (const s of asset.scenarios) {
    assert.ok(s.id.startsWith("sb:france-v-croatia-2018:"), s.id);
    assert.ok(!ids.has(s.id), "duplicate id " + s.id);
    ids.add(s.id);
    assert.equal(s.cues.length, 3, s.id);
    // The older builders mark 2 of 3 cues key; the tempo / lane / press builders
    // mark all 3 key (the trim cue is key there: a sample count misread as a
    // match count is the mistake the scenario exists to prevent).
    assert.ok(s.cues.filter((c) => c.key).length >= 2, s.id);
    assert.equal(s.options.length, 3, s.id);
    assert.equal(s.options.filter((o) => o.v === "strong").length, 1, s.id);
    assert.equal(s.options.filter((o) => o.v === "risky").length, 2, s.id);
    for (const o of s.options) {
      assert.ok(["strong", "risky"].includes(o.v), s.id + " bad verdict " + o.v);
    }
  }
  assert.ok(ids.has("sb:france-v-croatia-2018:tempo-france-0"), "tempo scenario missing");
});

test("tempo scenario reads the real swing: busiest 0-15, quietest 30-45", () => {
  const tempo = asset.scenarios.find((s) => s.id === "sb:france-v-croatia-2018:tempo-france-0");
  assert.ok(tempo);
  assert.equal(tempo.theme, "Tempo");
  assert.match(tempo.setup, /busiest in 0–15 \(19 events, 8 passes\)/);
  assert.match(tempo.setup, /quietest in 30–45 \(1 event\)/);
  assert.ok(!tempo.setup.includes("1 events"), "the singular wart is gone");
});

test("new scenarios read the real numbers: leader, finishing, direction", () => {
  const leader = asset.scenarios.find((s) => s.id === "sb:france-v-croatia-2018:progpass-france-samuel-yves-umtiti");
  assert.ok(leader, "progressive-pass leader missing");
  assert.match(leader.setup, /France made 3 progressive passes/);
  assert.match(leader.setup, /Samuel Yves Umtiti made 2/);

  const franceFin = asset.scenarios.find((s) => s.id === "sb:france-v-croatia-2018:xggoals-france");
  const croatiaFin = asset.scenarios.find((s) => s.id === "sb:france-v-croatia-2018:xggoals-croatia");
  assert.ok(franceFin && croatiaFin, "finishing scenarios missing");
  assert.equal(franceFin.theme, "Finishing");
  assert.match(franceFin.setup, /1\.10 xG from 8 shots/);
  assert.match(franceFin.setup, /scored 3/);
  assert.match(croatiaFin.setup, /1\.48 xG from 15 shots/);
  assert.match(croatiaFin.setup, /scored 2/);

  const direction = asset.scenarios.find((s) => s.id === "sb:france-v-croatia-2018:direction-croatia-backward");
  assert.ok(direction, "pass-direction scenario missing");
  assert.equal(direction.theme, "Pass direction");
  assert.match(direction.setup, /11 backwards, 6 forwards, 2 sideways/);
});

test("no length cue: the strong option is never the longest by a wide margin", () => {
  for (const s of asset.scenarios) {
    const strong = s.options.find((o) => o.v === "strong").t.length;
    const others = s.options.filter((o) => o.v !== "strong").map((o) => o.t.length);
    assert.ok(strong <= 1.6 * Math.max(...others), `${s.id}: strong ${strong} vs longest other ${Math.max(...others)}`);
    assert.ok(Math.min(...others) >= 0.4 * strong, `${s.id}: a weak option is under 40% of the strong one`);
  }
});

test("no lane or press scenario can be built from this sample — and none is faked", () => {
  const themes = asset.scenarios.map((s) => s.theme);
  assert.ok(!themes.includes("Passing lanes"), "a lane scenario would need 60%+ in one lane; best is 53%");
  assert.ok(!themes.includes("Pressing"), "a press scenario would need a Pressure event; the sample has none");
});

test("every scenario reviews Strong fit on its strong option, Risky here on the risky ones", () => {
  for (const s of asset.scenarios) {
    const keyCues = s.cues.filter((c) => c.key).map((c) => c.id);
    const strong = s.options.find((o) => o.v === "strong");
    const fb = DE.review(s.id, strong.id, keyCues, REASON);
    assert.equal(fb.verdict, "strong", s.id);
    assert.equal(fb.verdictLabel, "Strong fit", s.id);
    assert.equal(fb.cueReading, "complete", s.id);
    assert.equal(fb.prompts.length, 0, s.id + " prompts: " + fb.prompts.join(" | "));
    for (const o of s.options.filter((x) => x.v !== "strong")) {
      const risky = DE.review(s.id, o.id, keyCues, REASON);
      assert.equal(risky.verdict, "risky", s.id + "/" + o.id);
      assert.equal(risky.verdictLabel, "Risky here", s.id + "/" + o.id);
    }
  }
});
