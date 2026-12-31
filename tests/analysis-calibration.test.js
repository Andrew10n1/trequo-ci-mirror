/* Analysis calibration + report tests (Dec 2026, data-analysis professional
   upgrade, JS lane). Synthetic ground truth only: known rates, known
   probabilities, seeded RNG (mulberry32) so every run is deterministic.
   No network, no DOM, no device. Interval coverage is asserted in honest
   bands around the nominal level — Wilson and the xG normal approximation
   are approximations and discrete outcomes make exact 95.0% coverage
   unattainable; the bands below are wide enough to be stable across seeds
   and narrow enough to catch a broken formula. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

function load(files, ret) {
  const src = files
    .map((f) => fs.readFileSync(path.join(__dirname, "..", "js", f), "utf8"))
    .join("\n");
  return new Function(src + "\nreturn " + ret + ";")();
}

const C = load(["analysis-calibration.js"], "AnalysisCalibration");
const R = load(["analysis-calibration.js", "analysis-report.js"], "AnalysisReport");
const SB = load(["analysis-calibration.js", "statsbomb.js"], "StatsBomb");
const SB_ALONE = load(["statsbomb.js"], "StatsBomb");

function mulberry32(a) {
  return function () {
    a |= 0; a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const approx = (actual, expected, tol, msg) =>
  assert.ok(Math.abs(actual - expected) <= tol, `${msg || "approx"}: ${actual} vs ${expected} (tol ${tol})`);

/* ---- Wilson interval: known values and edge behaviour ---- */

test("wilson: 50/100 is the textbook 40.4%-59.6%", () => {
  const w = C.wilson(50, 100);
  assert.equal(w.valid, true);
  approx(w.rate, 0.5, 1e-12);
  approx(w.lo, 0.4038, 0.001);
  approx(w.hi, 0.5962, 0.001);
  assert.match(w.method, /Wilson/);
});

test("wilson: k=0 does not collapse to zero width (the textbook interval's failure)", () => {
  const w = C.wilson(0, 10);
  assert.equal(w.rate, 0);
  assert.equal(w.lo, 0);
  approx(w.hi, 0.2775, 0.002); // rule-of-three would say ~0.30
  const all = C.wilson(10, 10);
  approx(all.lo, 0.7225, 0.002);
  approx(all.hi, 1, 1e-9);
});

test("wilson: n=0 is invalid, never an invented percentage", () => {
  const w = C.wilson(0, 0);
  assert.equal(w.valid, false);
  assert.equal(w.rate, null);
  assert.match(w.reason, /No events/);
  for (const [k, n] of [[5, 3], [-1, 10], [5, -10], [2.5, 10], [5, 10.5], [NaN, 10], [5, Infinity], ["5", 10]]) {
    const bad = C.wilson(k, n);
    assert.equal(bad.valid, false, `${k}/${n}`);
    assert.equal(bad.rate, null);
    assert.match(bad.reason, /unusable.*never clamped/);
  }
  assert.equal(C.wilson(0, 10).valid, true);
  assert.equal(C.wilson(10, 10).valid, true);
});

test("wilson: interval narrows as n grows at the same rate", () => {
  const small = C.wilson(5, 10);
  const big = C.wilson(500, 1000);
  assert.ok(big.hi - big.lo < (small.hi - small.lo) / 5);
  assert.equal(small.reliability.grade, "D");
  assert.equal(big.reliability.grade, "A");
});

test("wilson coverage: seeded simulation at known rates stays near nominal 95%", () => {
  // Observed with seed 12345, 4000 reps: p=.3 n=40 -> .947, p=.05 n=50 -> .955,
  // p=.8 n=25 -> .926 (discreteness), p=.5 n=200 -> .941. Band 0.90-0.98.
  for (const [p, n] of [[0.3, 40], [0.05, 50], [0.8, 25], [0.5, 200]]) {
    const rnd = mulberry32(12345);
    let covered = 0;
    const reps = 4000;
    for (let i = 0; i < reps; i++) {
      let k = 0;
      for (let j = 0; j < n; j++) if (rnd() < p) k++;
      const w = C.wilson(k, n);
      if (w.lo <= p && p <= w.hi) covered++;
    }
    const cov = covered / reps;
    assert.ok(cov >= 0.9 && cov <= 0.98, `p=${p} n=${n} coverage ${cov}`);
  }
});

/* ---- Reliability grades ---- */

test("reliability: grade thresholds by n", () => {
  assert.equal(C.reliability({ n: 500 }).grade, "A");
  assert.equal(C.reliability({ n: 200 }).grade, "A");
  assert.equal(C.reliability({ n: 199 }).grade, "B");
  assert.equal(C.reliability({ n: 50 }).grade, "B");
  assert.equal(C.reliability({ n: 49 }).grade, "C");
  assert.equal(C.reliability({ n: 15 }).grade, "C");
  assert.equal(C.reliability({ n: 14 }).grade, "D");
  assert.equal(C.reliability({ n: 0 }).grade, "D");
});

test("reliability: coverage and missingness downgrade and cap", () => {
  assert.equal(C.reliability({ n: 500, coverage: 0.85 }).grade, "B"); // one off
  assert.equal(C.reliability({ n: 500, coverage: 0.6 }).grade, "C"); // capped
  assert.equal(C.reliability({ n: 500, coverage: 0.4 }).grade, "D"); // capped
  assert.equal(C.reliability({ n: 500, missingness: 0.2 }).grade, "B");
  assert.equal(C.reliability({ n: 500, missingness: 0.4 }).grade, "C");
  assert.equal(C.reliability({ n: 500, missingness: 0.6 }).grade, "D");
  const r = C.reliability({ n: 500, coverage: 0.6 });
  assert.ok(r.reasons.some((x) => /coverage 60%/.test(x)));
  assert.match(r.caveat, /not coding accuracy/);
});

test("reliability: unusable coverage/missingness is unknown, never clamped", () => {
  // 1.5 coverage used to clamp to 100% and grade A; -0.5 missingness to 0%.
  const over = C.reliability({ n: 500, coverage: 1.5 });
  assert.equal(over.coverage, null);
  assert.equal(over.invalidCoverage, true);
  assert.equal(over.grade, "C");
  assert.ok(over.reasons.some((x) => /coverage value unusable.*never clamped/.test(x)));
  const under = C.reliability({ n: 500, missingness: -0.5 });
  assert.equal(under.missingness, null);
  assert.equal(under.invalidMissingness, true);
  assert.equal(under.grade, "C");
  assert.ok(under.reasons.some((x) => /missingness value unusable.*never clamped/.test(x)));
  for (const bad of [Infinity, -Infinity, NaN, "0.9"]) {
    const r = C.reliability({ n: 500, coverage: bad });
    assert.equal(r.invalidCoverage, true, String(bad));
    assert.equal(r.grade, "C", String(bad));
  }
  // Absent stays absent (no penalty invented), boundaries stay usable.
  const absent = C.reliability({ n: 500 });
  assert.equal(absent.invalidCoverage, false);
  assert.equal(absent.grade, "A");
  assert.equal(C.reliability({ n: 500, coverage: 1, missingness: 0 }).grade, "A");
  // Wilson passes coverage through the same gate.
  assert.equal(C.wilson(50, 100, { coverage: 1.5 }).reliability.grade, "C");
});

/* ---- Shrinkage ---- */

test("shrinkRate: small samples move most toward the stated prior", () => {
  const prior = { priorRate: 0.75, priorStrength: 20, priorLabel: "team last-10-matches completion 75% (strength 20)" };
  const small = C.shrinkRate(4, 4, prior); // raw 100%
  const big = C.shrinkRate(400, 400, prior);
  approx(small.shrunkRate, (4 + 15) / 24, 1e-12);
  assert.ok(small.shrunkRate < 0.85 && small.shrunkRate > 0.75);
  assert.ok(big.shrunkRate > 0.98);
  assert.ok(small.weightOnData < big.weightOnData);
  assert.match(small.method, /last-10-matches/);
});

test("shrinkRate: default prior is labelled as not a football base rate", () => {
  const s = C.shrinkRate(3, 4);
  assert.match(s.priorLabel, /not a football base rate/);
  approx(s.shrunkRate, (3 + 5) / 14, 1e-12);
});

test("shrinkRate/shrinkMean: unusable counts or prior are unknown, never clamped", () => {
  for (const [k, n] of [[15, 10], [-1, 10], [2.5, 10], [5, NaN]]) {
    const bad = C.shrinkRate(k, n, { priorRate: 0.5, priorStrength: 20 });
    assert.equal(bad.valid, false); assert.equal(bad.shrunkRate, null);
    assert.match(bad.reason, /never clamped/);
  }
  assert.equal(C.shrinkRate(5, 10, { priorRate: 1.5, priorStrength: 20 }).valid, false);
  assert.equal(C.shrinkRate(5, 10, { priorRate: 0.5, priorStrength: -1 }).valid, false);
  assert.equal(C.shrinkRate(0, 0, { priorRate: 0.5, priorStrength: 20 }).valid, true);
  assert.equal(C.shrinkMean(80, -5, { priorMean: 50, priorStrength: 5 }).valid, false);
  assert.equal(C.shrinkMean(NaN, 5, { priorMean: 50, priorStrength: 5 }).shrunkMean, null);
  assert.equal(C.shrinkMean(80, 5, { priorMean: Infinity, priorStrength: 5 }).valid, false);
});

test("shrinkMean: pulls toward the prior mean by pseudo-observations", () => {
  const s = C.shrinkMean(80, 5, { priorMean: 50, priorStrength: 5, priorLabel: "team mean 50 (strength 5)" });
  approx(s.shrunkMean, 65, 1e-12);
  approx(s.weightOnData, 0.5, 1e-12);
});

/* ---- xG sums ---- */

test("xgSum: total, variance and missing-xG accounting are exact", () => {
  const x = C.xgSum([{ xg: 0.25, goal: true }, { xg: 0.1, goal: false }, { xg: null, goal: false }, { goal: false }]);
  assert.equal(x.n, 2);
  assert.equal(x.missing, 2); // excluded and counted, never treated as 0 xG
  approx(x.total, 0.35, 1e-12);
  approx(x.variance, 0.25 * 0.75 + 0.1 * 0.9, 1e-12);
  assert.equal(x.goals, 1);
  approx(x.goalsMinusXg, 0.65, 1e-12);
  assert.match(x.method, /approx/);
  assert.equal(x.reliability.grade, "D"); // n=2, 50% missing
});

test("xgSum: no xG anywhere is invalid, not 0.00 xG", () => {
  const x = C.xgSum([{ xg: null }, {}]);
  assert.equal(x.valid, false);
  assert.equal(x.lo, null);
  assert.match(x.reason, /No shot carries/);
  assert.equal(C.xgSum([]).valid, false);
  assert.equal(C.xgSum(null).valid, false);
});

test("xgSum: Poisson approximation is wider than the per-shot interval", () => {
  const x = C.xgSum(Array(20).fill(0.1));
  assert.ok(x.poissonApprox.hi - x.poissonApprox.lo > x.hi - x.lo);
  assert.match(x.poissonApprox.method, /Poisson.*approx/);
});

test("xgSum coverage: seeded goals from known shot probabilities land in the approx range near nominal", () => {
  // Observed with seed 999, 4000 reps: 100x0.15 -> .963, mixed 60 -> .969
  // (continuity correction makes it slightly conservative). Band 0.92-0.99.
  const cases = [
    Array(100).fill(0.15),
    Array.from({ length: 60 }, (_, i) => 0.03 + (0.3 * ((i * 37) % 10)) / 10),
  ];
  for (const probs of cases) {
    const x = C.xgSum(probs);
    const rnd = mulberry32(999);
    let covered = 0;
    const reps = 4000;
    for (let i = 0; i < reps; i++) {
      let goals = 0;
      for (const p of probs) if (rnd() < p) goals++;
      if (goals >= x.lo && goals <= x.hi) covered++;
    }
    const cov = covered / reps;
    assert.ok(cov >= 0.92 && cov <= 0.99, `n=${probs.length} coverage ${cov}`);
  }
});

test("xgTotalOnly: stored-total interval is labelled approx and wider than per-shot", () => {
  const stored = C.xgTotalOnly(2.0, 20);
  const perShot = C.xgSum(Array(20).fill(0.1));
  assert.equal(stored.valid, true);
  assert.ok(stored.hi - stored.lo > perShot.hi - perShot.lo);
  assert.match(stored.method, /Poisson.*approx/);
  assert.equal(C.xgTotalOnly(null, 20).valid, false);
});

/* ---- Counts and means ---- */

test("poissonCount: rate interval, and zero does not mean the rate is zero", () => {
  const c = C.poissonCount(9, 3); // 3 per match
  approx(c.rate, 3, 1e-12);
  assert.ok(c.lo < 3 && c.hi > 3);
  assert.match(c.method, /approx/);
  const zero = C.poissonCount(0, 5);
  assert.equal(zero.rate, 0);
  approx(zero.hi, -Math.log(0.05) / 5, 1e-9); // ~0.60 per match, not 0
});

test("meanInterval: known sample, t critical value, n<2 has no interval", () => {
  const m = C.meanInterval([40, 55, 20, 65, 70]); // defensive-action x fixture shape
  assert.equal(m.n, 5);
  approx(m.mean, 50, 1e-12);
  approx(m.sd, Math.sqrt(412.5), 1e-9); // SS=1650, /4
  // df=4, t95=2.776, se=sd/sqrt(5)
  approx(m.lo, 50 - 2.776 * (Math.sqrt(412.5) / Math.sqrt(5)), 0.01);
  assert.match(m.method, /Student-t interval \(df=4\)/);
  assert.equal(C.meanInterval([42]).valid, false);
  assert.equal(C.meanInterval([]).mean, null);
  const dropped = C.meanInterval([10, "x", null, 20]);
  assert.equal(dropped.n, 2);
  assert.equal(dropped.dropped, 2);
});

/* ---- Calibration check ---- */

test("calibrationCheck: hand-computed Brier, log loss and ECE", () => {
  const c = C.calibrationCheck([0.9, 0.1], [1, 0]);
  approx(c.brier, 0.01, 1e-12);
  approx(c.logLoss, -Math.log(0.9), 1e-12);
  approx(c.ece, 0.1, 1e-12); // each occupied bin is off by 0.1
  approx(c.baseRate, 0.5, 1e-12);
  approx(c.calibrationInTheLarge, 0, 1e-12);
  assert.equal(c.bins.length, 10);
  assert.equal(c.bins.filter((b) => b.n > 0).length, 2);
});

test("calibrationCheck: perfect and useless forecasts score as they should", () => {
  const perfect = C.calibrationCheck([1, 0, 1, 0], [1, 0, 1, 0]);
  approx(perfect.brier, 0, 1e-12);
  assert.ok(perfect.logLoss < 1e-12);
  approx(perfect.ece, 0, 1e-12);
  const coinFlip = C.calibrationCheck(Array(100).fill(0.5), Array.from({ length: 100 }, (_, i) => i % 2));
  approx(coinFlip.brier, 0.25, 1e-12);
  approx(coinFlip.brierSkillVsBaseRate, 0, 1e-9); // no better than base rate
});

test("calibrationCheck: overconfident forecasts are caught by ECE and log loss", () => {
  // Says 90% every time, happens 50% of the time.
  const outcomes = Array.from({ length: 200 }, (_, i) => (i % 2 === 0 ? 1 : 0));
  const c = C.calibrationCheck(Array(200).fill(0.9), outcomes);
  approx(c.ece, 0.4, 1e-9);
  approx(c.calibrationInTheLarge, 0.4, 1e-9);
  assert.ok(c.logLoss > 1.2);
  assert.ok(c.brierSkillVsBaseRate < 0); // worse than predicting the base rate
});

test("calibrationCheck: synthetic well-calibrated probabilities score near their ground truth", () => {
  // Observed seed 42, n=5000: Brier .1777 vs expected mean p(1-p) .1759, ECE .0058.
  const rnd = mulberry32(42);
  const preds = [];
  const outs = [];
  for (let i = 0; i < 5000; i++) {
    const p = 0.02 + 0.5 * rnd();
    preds.push(p);
    outs.push(rnd() < p ? 1 : 0);
  }
  const c = C.calibrationCheck(preds, outs);
  const expectedBrier = preds.reduce((a, p) => a + p * (1 - p), 0) / preds.length;
  approx(c.brier, expectedBrier, 0.01, "brier vs ground truth");
  assert.ok(c.ece < 0.02, `ECE ${c.ece}`);
  approx(c.meanPrediction, c.baseRate, 0.02, "calibration in the large");
  assert.equal(c.reliability.grade, "A");
});

test("calibrationCheck: invalid pairs are dropped and counted, never repaired", () => {
  const c = C.calibrationCheck([0.5, 1.5, "x", 0.2], [1, 1, 0, 2]);
  assert.equal(c.n, 1);
  assert.equal(c.dropped, 3);
  assert.equal(C.calibrationCheck([], []).valid, false);
  assert.equal(C.calibrationCheck(null, null).valid, false);
});

/* ---- Guided interpretation ---- */

test("guide: every kind says what it means, what it does NOT prove, and the next check", () => {
  const guides = [
    C.guide("rate", { label: "Completion", reading: C.wilson(80, 100) }),
    C.guide("xg", { label: "xG", reading: C.xgSum([0.3, 0.2]) }),
    C.guide("mean", { label: "Line", reading: C.meanInterval([40, 50, 60]) }),
    C.guide("count", { label: "Presses", reading: C.poissonCount(9, 3) }),
    C.guide("calibration", { label: "xG model", reading: C.calibrationCheck([0.9, 0.1], [1, 0]) }),
  ];
  for (const g of guides) {
    assert.ok(g.means.length > 20);
    assert.match(g.doesNotProve, /does not prove/i);
    assert.match(g.nextCheck, /Next check:/);
    assert.match(g.nextCheck, /Event data only/);
    assert.match(g.nextCheck, /no tracking data/i);
  }
  assert.match(guides[0].means, /n=100|80 of 100/);
  assert.match(guides[1].doesNotProve, /finishing/);
});

/* ---- StatsBomb wiring ---- */

const RAW = [
  { id: "p1", index: 1, period: 1, minute: 1, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 60, y: 40, endX: 80, endY: 42, outcome: "" },
  { id: "r1", index: 2, period: 1, minute: 1, second: 1, type: "Ball Receipt*", team: "France", player: "Antoine Griezmann", x: 80, y: 42 },
  { id: "p2", index: 3, period: 1, minute: 5, second: 0, type: "Pass", team: "France", player: "Paul Pogba", x: 30, y: 20, endX: 32, endY: 22, outcome: "Incomplete" },
  { id: "p3", index: 4, period: 1, minute: 10, second: 0, type: "Pass", team: "France", player: "Antoine Griezmann", x: 70, y: 30, endX: 90, endY: 35, outcome: "" },
  { id: "r2", index: 5, period: 1, minute: 10, second: 1, type: "Ball Receipt*", team: "France", player: "Kylian Mbappé", x: 90, y: 35 },
  { id: "s1", index: 6, period: 1, minute: 20, second: 0, type: "Shot", team: "France", player: "Antoine Griezmann", x: 105, y: 40, endX: 120, endY: 40, outcome: "Goal", xg: 0.25, bodyPart: "Head" },
  { id: "s2", index: 7, period: 1, minute: 25, second: 0, type: "Shot", team: "France", player: "Kylian Mbappé", x: 100, y: 30, endX: 120, endY: 35, outcome: "Saved", xg: 0.1 },
  { id: "s3", index: 8, period: 1, minute: 28, second: 0, type: "Shot", team: "France", player: "Paul Pogba", x: 95, y: 50, endX: 120, endY: 45, outcome: "Off T", xg: 0.05 },
  { id: "s4", index: 9, period: 1, minute: 30, second: 0, type: "Shot", team: "France", player: "Olivier Giroud", x: 100, y: 65, endX: 120, endY: 55, outcome: "Blocked", xg: 0.03 },
  { id: "s5", index: 10, period: 1, minute: 35, second: 0, type: "Shot", team: "France", player: "Olivier Giroud", x: 108, y: 40, endX: 120, endY: 40, outcome: "Saved", xg: 0.12, playPattern: "From Corner" },
  { id: "pr1", index: 11, period: 1, minute: 30, second: 0, type: "Pressure", team: "France", player: "N'Golo Kanté", x: 45, y: 40 },
  { id: "pm1", index: 12, period: 1, minute: 30, second: 2, type: "Pass", team: "Croatia", player: "Luka Modric", x: 45, y: 40, endX: 40, endY: 45, outcome: "Incomplete" },
  { id: "pr2", index: 13, period: 1, minute: 50, second: 0, type: "Pressure", team: "France", player: "Paul Pogba", x: 60, y: 40 },
  { id: "pm2", index: 14, period: 1, minute: 50, second: 2, type: "Pass", team: "Croatia", player: "Ivan Rakitic", x: 60, y: 40, endX: 70, endY: 38, outcome: "" },
  { id: "d1", index: 15, period: 1, minute: 55, second: 0, type: "Duel", team: "France", player: "N'Golo Kanté", x: 40, y: 40 },
  { id: "br1", index: 16, period: 1, minute: 58, second: 0, type: "Ball Recovery", team: "France", player: "N'Golo Kanté", x: 55, y: 45 },
  { id: "cl1", index: 17, period: 1, minute: 60, second: 0, type: "Clearance", team: "France", player: "Raphael Varane", x: 20, y: 40 },
  { id: "i1", index: 18, period: 1, minute: 62, second: 0, type: "Interception", team: "France", player: "Paul Pogba", x: 65, y: 35 },
  { id: "f1", index: 19, period: 1, minute: 65, second: 0, type: "Foul Committed", team: "France", player: "Blaise Matuidi", x: 70, y: 50 },
];
const events = SB.parseEvents(RAW).events;

test("wiring: teamXgReading keeps its sentence and appends n, approx range, grade", () => {
  const line = SB.teamXgReading(events, "France");
  assert.match(line, /0\.55 xG from 5 shots/);
  assert.match(line, /one goal's worth/);
  assert.match(line, /scored 1/);
  assert.match(line, /n=5 shots with xG/);
  assert.match(line, /approx 95% range/);
  assert.match(line, /reliability D/);
  assert.match(line, /event data only/);
  assert.match(SB.teamXgReading(events, "Croatia"), /no shots.*n=0.*reliability D/);
});

test("wiring: a shot without xG is excluded and counted, not silently zero", () => {
  const ev = SB.parseEvents([
    { id: "a", index: 1, period: 1, minute: 10, type: "Shot", team: "France", player: "A", x: 105, y: 40, outcome: "Goal", xg: 0.25 },
    { id: "b", index: 2, period: 1, minute: 12, type: "Shot", team: "France", player: "B", x: 100, y: 30, outcome: "Saved" },
  ]).events;
  assert.match(SB.teamXgReading(ev, "France"), /n=1 shots with xG, 1 without xG excluded/);
});

test("wiring: pressing, lanes, line, tempo, set pieces and network readings carry calibration", () => {
  const press = SB.pressingReading(SB.pressingTriggers(events, "France"), 2, "France");
  assert.match(press, /2 presses met the ball/);
  assert.match(press, /forced-error rate 50%, 95% Wilson interval 9%-91%/);
  assert.match(press, /reliability D/);

  const split = SB.passDirectionAndLanes(events, "France");
  assert.match(split.reading(), /n=3 located passes/);
  assert.match(split.reading(), /completion 67%, 95% Wilson interval/);
  assert.ok(split.calibration && split.calibration.n === 3);
  assert.ok(split.byLane.every((l) => "completeInterval" in l && "reliabilityGrade" in l));

  const line = SB.defensiveLineHeight(events, "France");
  assert.match(line.reading(), /averaged 50 yards/);
  assert.match(line.reading(), /n=5, 95% interval for the mean/);
  assert.ok(line.meanInterval && line.meanInterval.lo < 50 && line.meanInterval.hi > 50);

  const tempo = SB.tempoByBlock(events, "France");
  assert.match(tempo.reading(), /placed events/);
  assert.match(tempo.reading(), /reliability [A-D]/);
  assert.ok(tempo.coverage > 0 && tempo.coverage <= 1);

  const groups = SB.setPieceGroups(events, "France");
  assert.equal(groups.length, 1);
  assert.match(groups[0].reading, /From Corner/);
  assert.match(groups[0].reading, /n=1 shots with xG/);
  assert.equal(groups[0].calibration.reliabilityGrade, "D");
  assert.ok(!("shotXgs" in groups[0])); // internal scratch never leaks

  const network = SB.passNetwork(events, "France");
  assert.match(network.reading(), /lower bound/);
  assert.match(network.reading(), /completed passes/);
  assert.match(network.reading(), /coverage\)/);
  assert.ok(network.completedPasses >= network.tracedPasses);
});

test("wiring: without the calibration module, readings are byte-identical to before", () => {
  const ev0 = SB_ALONE.parseEvents(RAW).events;
  assert.equal(
    SB_ALONE.teamXgReading(ev0, "France"),
    "France created 0.55 xG from 5 shots — about one goal's worth of chances — and scored 1."
  );
  assert.doesNotMatch(SB_ALONE.pressingReading(SB_ALONE.pressingTriggers(ev0, "France"), 2, "France"), /Wilson/);
  assert.doesNotMatch(SB_ALONE.defensiveLineHeight(ev0, "France").reading(), /interval/);
  assert.equal(SB_ALONE.passDirectionAndLanes(ev0, "France").calibration, null);
});

/* ---- Report / export ---- */

test("report: markdown and CSV carry methods, n, intervals, caveats, provenance", () => {
  const rep = R.build({
    title: "France — calibrated report",
    provenance: {
      source: "StatsBomb Open Data", sourceUrl: "https://github.com/hudl/open-data",
      matchLabel: "France v Croatia", sample: true, fullEventCount: 3800, eventsUsed: 19,
      attribution: "Event data: StatsBomb Open Data (github.com/hudl/open-data).",
    },
    metrics: [
      { id: "completion", label: "Pass completion", kind: "rate", k: 80, n: 100 },
      { id: "xg", label: "xG sum", kind: "xg", shots: [{ xg: 0.25, goal: true }, { xg: 0.1, goal: false }] },
      { id: "cal", label: "xG calibration", kind: "calibration", predictions: [0.9, 0.1], outcomes: [1, 0] },
    ],
  });
  for (const needle of ["## Provenance", "StatsBomb Open Data", "trimmed sample",
    "## Results", "Wilson score interval", "Poisson-binomial", "approx",
    "What it does NOT prove", "Next check:", "## Methods", "## Caveats",
    "Event data only", "no tracking", "reliability"]) {
    assert.ok(rep.markdown.toLowerCase().includes(needle.toLowerCase()), `markdown missing: ${needle}`);
  }
  const lines = rep.csv.trim().split("\n");
  assert.equal(lines.length, 4); // header + 3 metrics
  assert.match(lines[0], /metric_id,label,kind,valid,n,estimate/);
  assert.match(lines[0], /what_it_does_not_prove/);
  assert.match(lines[1], /^completion,Pass completion,rate,yes,100,0\.800000/);
  assert.equal(rep.rows.length, 3);
  assert.equal(rep.rows[0].grade, "B");
});

test("report: CSV escaping survives commas and quotes; build is deterministic", () => {
  const input = {
    title: "T",
    provenance: { source: "coach log, pitch 2" },
    metrics: [{ id: "r", label: 'Completion, "overall"', kind: "rate", k: 3, n: 4 }],
  };
  const a = R.build(input);
  const b = R.build(input);
  assert.equal(a.markdown, b.markdown);
  assert.equal(a.csv, b.csv);
  assert.match(a.csv, /"Completion, ""overall"""/);
  assert.match(a.csv, /"coach log, pitch 2"/);
});

test("report: unknown metric kinds are explicit invalid rows, never dropped", () => {
  const rep = R.build({ metrics: [{ id: "speed", label: "Top speed", kind: "tracking-speed" }] });
  assert.equal(rep.rows.length, 1);
  assert.equal(rep.rows[0].valid, false);
  assert.match(rep.markdown, /not supported/);
  assert.match(rep.csv, /speed,Top speed,tracking-speed,no/);
});

test("report: shrinkage in a rate row states its prior next to the number", () => {
  const rep = R.build({
    metrics: [{
      id: "r", label: "Completion", kind: "rate", k: 4, n: 4,
      prior: { priorRate: 0.75, priorStrength: 20, priorLabel: "team last-10 completion 75% (strength 20)" },
    }],
  });
  assert.match(rep.rows[0].estimateText, /shrunk 79\.2% toward team last-10/);
  assert.match(rep.rows[0].estimateText, /weight on data/);
});

test("report: teamReport from StatsBomb events, with derived-press caveat", () => {
  const rep = R.teamReport(SB, events, "France", { matchLabel: "France v Croatia", sample: true });
  const ids = rep.rows.map((r) => r.id);
  assert.deepEqual(ids, ["pass-completion", "progressive-pass-share", "press-forced-error-rate",
    "xg-sum", "defensive-line-mean-x", "xg-calibration"]);
  assert.match(rep.markdown, /StatsBomb Open Data/);
  assert.match(rep.markdown, /derived/);
  assert.match(rep.markdown, /no under-pressure flag/);
  const xgRow = rep.rows.find((r) => r.id === "xg-sum");
  assert.equal(xgRow.n, 5);
  approx(xgRow.estimate, 0.55, 1e-9);
  assert.equal(xgRow.grade, "D");
});

test("report: historyReport over stored summaries grades matches, not events", () => {
  const summaries = [
    { opponent: "A", n: 40, goalsUs: 2, shotsUs: 10, xgUs: 1.4 },
    { opponent: "B", n: 35, goalsUs: 1, shotsUs: 8, xgUs: 0.9 },
    { opponent: "C", n: 50, goalsUs: 3, shotsUs: 12, xgUs: 2.1 },
  ];
  const rep = R.historyReport(summaries, {});
  const goalsRow = rep.rows.find((r) => r.id === "goals-per-match");
  assert.equal(goalsRow.n, 3); // matches
  assert.equal(goalsRow.grade, "D");
  const conv = rep.rows.find((r) => r.id === "conversion");
  assert.equal(conv.n, 30); // shots
  approx(conv.estimate, 0.2, 1e-12);
  assert.match(rep.markdown, /Opponents differ/);
  assert.match(rep.markdown, /Poisson approximation/);
});

test("report: refuses to export uncalibrated when the calibration module is missing", () => {
  const R_ALONE = load(["analysis-report.js"], "AnalysisReport");
  assert.throws(() => R_ALONE.build({ metrics: [] }), /AnalysisCalibration is not loaded/);
});
