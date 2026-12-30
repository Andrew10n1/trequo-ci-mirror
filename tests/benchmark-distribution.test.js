/* Benchmark distribution tests (state-of-art lane B, 22 Dec 2026).
   Synthetic known-answer cases only, worked by hand; the Java mirror
   (BenchmarkDistributionTest) asserts the same numbers. Cohort 1..10:
   median 5.5, q1 3.25, q3 7.75 (type-7), MAD 2.5. */
const { test } = require("node:test");
const assert = require("node:assert");
const fs = require("node:fs");
const path = require("node:path");

const src = fs.readFileSync(path.join(__dirname, "..", "js", "benchmark-distribution.js"), "utf8");
const B = new Function(src + "\nreturn BenchmarkDistribution;")();
const approx = (a, e, tol, msg) => assert.ok(Math.abs(a - e) <= tol, `${msg}: ${a} vs ${e}`);

const cohort10 = Array.from({ length: 10 }, (_, i) => ({ label: "T" + (i + 1), value: i + 1, exposure: 900 }));
const rank = (over) => B.rank(Object.assign({
  metricEn: "xG per 90", metricDe: "xG pro 90", subjectLabel: "T8",
  subjectValue: 8, cohortLabel: "synthetic cohort", cohort: cohort10, higherBetter: true,
}, over));

test("mid-rank percentile: subject 8 in 1..10 is the 75th percentile", () => {
  const r = rank();
  assert.equal(r.valid, true);
  approx(r.percentile, 75, 1e-9, "percentile"); // (7 below + 0.5 equal) / 10
  approx(r.median, 5.5, 1e-9, "median");
  approx(r.q1, 3.25, 1e-9, "q1");
  approx(r.q3, 7.75, 1e-9, "q3");
  approx(r.p10, 1.9, 1e-9, "p10");
  approx(r.p90, 9.1, 1e-9, "p90");
  approx(r.robustZ, 0.6745, 1e-9, "robust z"); // 0.6745*(8-5.5)/2.5
  assert.equal(r.n, 10);
  assert.equal(r.coverage, 1);
});

test("rank interval is the labelled binomial approximation, clamped", () => {
  const r = rank();
  // SE = sqrt(0.75*0.25/10)*100 = 13.693; 75 - 1.959964*13.693 = 48.16
  approx(r.percentileLow, 48.16, 0.01, "low");
  assert.equal(r.percentileHigh, 100); // 101.8 clamped
});

test("lower-is-better mirrors the rank (PPDA-style)", () => {
  const r = rank({ subjectLabel: "T2", subjectValue: 2, higherBetter: false,
    metricEn: "PPDA", metricDe: "PPDA" });
  approx(r.percentile, 85, 1e-9, "mirrored percentile"); // 100 - (1+0.5)/10*100
  assert.ok(r.robustZ > 0, "better-than-median lower value gives positive z");
  assert.match(B.headlineEn(r), /85th percentile/);
  assert.match(B.headlineDe(r), /85\. Perzentil/);
});

test("ties share the mid-rank, extremes never reach 0 or 100", () => {
  const tied = rank({ subjectValue: 5, cohort: cohort10.map((e) => ({ ...e, value: 5 })) });
  approx(tied.percentile, 50, 1e-9, "all tied");
  assert.equal(tied.robustZ, 0); // MAD 0 -> no invented z
  approx(rank({ subjectValue: 99 }).percentile, 100, 1e-9, "above all");
  approx(rank({ subjectValue: 0 }).percentile, 0, 1e-9, "below all");
});

test("thin cohort and missing subject are refusals in EN and DE", () => {
  const thin = rank({ cohort: cohort10.slice(0, 7) });
  assert.equal(thin.valid, false);
  assert.match(thin.reasonEn, /only 7 usable/);
  assert.match(thin.reasonDe, /nur 7 nutzbare/);
  assert.ok(Number.isNaN(thin.percentile));
  const missing = rank({ subjectValue: NaN });
  assert.equal(missing.valid, false);
  assert.match(B.guidedEn(missing)[1], /does not prove/);
  assert.match(B.guidedDe(missing)[2], /Nächste Prüfung/);
});

test("exposure floor and missing values are excluded and counted", () => {
  const cohort = cohort10.concat([
    { label: "thin", value: 50, exposure: 90 },
    { label: "gap", value: NaN, exposure: 900 },
    { label: "unknown", value: 60, exposure: NaN },
  ]);
  const r = rank({ cohort, minExposure: 450 });
  assert.equal(r.n, 10);
  assert.equal(r.excludedExposure, 2);
  assert.equal(r.excludedMissing, 1);
  approx(r.coverage, 10 / 13, 1e-9, "coverage");
  approx(r.percentile, 75, 1e-9, "outliers below floor cannot move the rank");
});

test("beeswarm is deterministic, non-overlapping per lane, subject flagged once", () => {
  const r = rank();
  assert.equal(r.dots.length, 10); // subject already in cohort
  assert.equal(r.dots.filter((d) => d.subject).length, 1);
  for (const a of r.dots) for (const b of r.dots) {
    if (a !== b && a.lane === b.lane) assert.ok(Math.abs(a.x - b.x) >= B.DOT_GAP - 1e-12);
  }
  const outside = rank({ subjectLabel: "New", subjectValue: 8 });
  assert.equal(outside.dots.length, 11);
  assert.equal(outside.dots.filter((d) => d.subject).length, 1);
  assert.deepEqual(rank().dots, r.dots); // deterministic
});

test("guided text carries n, cohort, interval and the not-adjusted limit", () => {
  const r = rank();
  const en = B.guidedEn(r).join(" ");
  assert.match(en, /n=10/);
  assert.match(en, /synthetic cohort/);
  assert.match(en, /not adjusted for possession/);
  assert.match(B.guidedDe(r).join(" "), /Beweist nicht/);
  assert.match(B.csvRow(r), /"T8","xG per 90",8\.00,75\.0/);
  assert.match(B.csvRow(r), /event data only/);
});

test("grade follows AnalysisConfidence thresholds (n and coverage)", () => {
  assert.equal(rank().gradeLabel, "low"); // n=10, full coverage
  const big = Array.from({ length: 120 }, (_, i) => ({ label: "T" + i, value: i, exposure: 900 }));
  assert.equal(rank({ cohort: big, subjectValue: 60 }).gradeLabel, "high");
  const gappy = big.concat(Array.from({ length: 180 }, () => ({ label: "x", value: NaN, exposure: 1 })));
  assert.equal(rank({ cohort: gappy, subjectValue: 60 }).gradeLabel, "very low"); // 40% coverage caps
});
