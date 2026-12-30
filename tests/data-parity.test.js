/* D-29 known-answer parity: JS mirrors vs the Java definitions they mirror.
   Pins constants/formulas stated in both engines; a drift on either side
   that changes these numbers fails here or in the Java tests. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");
const load = (file, name) => new Function(
  fs.readFileSync(path.join(__dirname, "..", "js", file), "utf8")
  + "\nreturn " + name + ";")();
const B = load("benchmark-distribution.js", "BenchmarkDistribution");
const V = load("vaep-model.js", "VaepModel");

test("benchmark MIN_COHORT and mid-rank match Java (8, 100*(below+.5eq)/n)", () => {
  assert.equal(B.MIN_COHORT, 8);
  const cohort = [1,2,3,4,5,6,7,8].map((v) => ({ label: "c"+v, value: v, exposure: 1 }));
  const r = B.rank({ metricEn: "m", metricDe: "m", subjectLabel: "s",
    subjectValue: 4.5, cohortLabel: "pool", cohort, higherBetter: true });
  assert.equal(r.valid, true);
  assert.equal(r.percentile, 50);
  const thin = B.rank({ metricEn: "m", metricDe: "m", subjectLabel: "s",
    subjectValue: 4.5, cohortLabel: "pool", cohort: cohort.slice(0, 7),
    higherBetter: true });
  assert.equal(thin.valid, false);
});

test("vaep band thresholds match Java Report.band/bandDe", () => {
  assert.equal(V.band(1.0), "strongly positive");
  assert.equal(V.band(0.25), "positive");
  assert.equal(V.band(0), "near zero");
  assert.equal(V.band(-0.25), "negative");
  assert.equal(V.band(-1.0), "strongly negative");
  assert.equal(V.bandDe(0.5), "positiv");
  assert.equal(V.bandDe(-2), "stark negativ");
});

test("vaep headlines carry no decimal rank in EN or DE", () => {
  const r = { valid: true, matchLabel: "A v B", converted: 100, coverage: 1,
    kActions: 10, labelEn: "FITTED (StatsBomb open data, 422 matches / 7 groups, grouped holdout-checked)",
    labelDe: "ANGEPASST (StatsBomb-Open-Data, 422 Spiele / 7 Gruppen, gruppenweise an zurückgehaltenen Spielen geprüft)", contiguous: true,
    teamTotals: [{ label: "A", total: 0.974949 }, { label: "B", total: -0.5 }] };
  assert.ok(!/\d\.\d{3}/.test(V.headlineEn(r)), V.headlineEn(r));
  assert.ok(!/\d\.\d{3}/.test(V.headlineDe(r)), V.headlineDe(r));
  assert.ok(V.headlineEn(r).includes("FITTED"));
});
