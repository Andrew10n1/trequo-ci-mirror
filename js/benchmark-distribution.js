/* Cohort benchmarking with a distribution (beeswarm) read — JS mirror of
   BenchmarkDistribution.java (state-of-art lane B, 22 Dec 2026). Identical
   formulas and shared known-answer tests; if one side changes, change both.

   Why: Trequo had percentile geometry (PercentileRadar) and a bare rank
   helper (MultiMatchProfile.percentile) but no computed cohort benchmark:
   nothing answered "compared with whom, spread how, how far can this rank
   move?" — the first question FBref scouting percentiles and
   Twenty3/Wyscout benchmarking answer. This module ranks one subject
   value against a caller-supplied cohort (team/player lines the
   catalogues or imported matches produce for one metric) and invents no
   cohort: fewer than MIN_COHORT usable entries is a refusal, EN + DE.

   Method: mid-rank percentile 100*(below + 0.5*equal)/n (the definition
   FBref documents), mirrored for lower-is-better metrics so high always
   means better than most of THIS cohort; median/quartiles/p10/p90 by
   type-7 interpolation; MAD robust z; rank interval percentile +/-
   1.96*sqrt(p(1-p)/n), labelled approximate and covering cohort sampling
   only. Exposure floor and non-finite values are excluded AND counted;
   coverage feeds the same grade thresholds as AnalysisConfidence.
   Beeswarm layout is deterministic unit geometry, no colours.

   Limits: relative to this cohort/season/competition/role mix only; not
   adjusted for possession, opponent strength or game state unless the
   input metric already was. Event data only — never tracking/pitch
   control. Pure logic, no DOM, no network. */

const BenchmarkDistribution = {
  VERSION: 1,
  MIN_COHORT: 8,
  DOT_GAP: 0.035,

  _clean(s, fallback) {
    return typeof s === "string" && s.trim() ? s.trim() : fallback;
  },
  _num(v) {
    return Number.isFinite(v) ? v.toFixed(2) : "—";
  },
  _grade(n, coverage) {
    if (n <= 0 || coverage <= 0) return "insufficient";
    const byN = n < 10 ? 1 : n < 30 ? 2 : n < 100 ? 3 : 4;
    const cap = !Number.isFinite(coverage) ? 3
      : coverage < 0.5 ? 1 : coverage < 0.8 ? 2 : coverage < 0.95 ? 3 : 4;
    return ["insufficient", "very low", "low", "moderate", "high"][Math.min(byN, cap)];
  },
  quantile(sorted, q) {
    if (!sorted.length) return NaN;
    if (sorted.length === 1) return sorted[0];
    const h = (sorted.length - 1) * Math.max(0, Math.min(1, q));
    const lo = Math.floor(h);
    const hi = Math.min(sorted.length - 1, lo + 1);
    return sorted[lo] + (h - lo) * (sorted[hi] - sorted[lo]);
  },

  /* opts: {metricEn, metricDe, subjectLabel, subjectValue, cohortLabel,
     cohort: [{label, value, exposure}], higherBetter, minExposure} */
  rank(opts) {
    const o = opts || {};
    const metricEn = this._clean(o.metricEn, "Metric");
    const metricDe = this._clean(o.metricDe, metricEn);
    const subjectLabel = this._clean(o.subjectLabel, "Subject");
    const cohortLabel = this._clean(o.cohortLabel, "stated cohort");
    const higherBetter = o.higherBetter !== false;
    const minExposure = Number.isFinite(o.minExposure) ? o.minExposure : 0;
    const suppliedList = Array.isArray(o.cohort) ? o.cohort : [];
    const usable = [];
    let excludedMissing = 0;
    let excludedExposure = 0;
    for (const e of suppliedList) {
      if (!e || !Number.isFinite(e.value)) excludedMissing++;
      else if (minExposure > 0 && (!Number.isFinite(e.exposure) || e.exposure < minExposure)) excludedExposure++;
      else usable.push({ label: this._clean(e.label, ""), value: e.value, exposure: e.exposure });
    }
    const supplied = suppliedList.length;
    const coverage = supplied === 0 ? 0 : usable.length / supplied;
    const base = {
      metricEn, metricDe, subjectLabel, cohortLabel, higherBetter,
      subjectValue: o.subjectValue, supplied, n: usable.length,
      excludedMissing, excludedExposure, coverage,
      gradeLabel: this._grade(usable.length, coverage),
    };
    if (!Number.isFinite(o.subjectValue) || usable.length < this.MIN_COHORT) {
      const reasonEn = !Number.isFinite(o.subjectValue)
        ? "No rank: the subject value is not recorded."
        : `No rank yet: only ${usable.length} usable cohort entries (need at least ${this.MIN_COHORT}) in ${cohortLabel}.`;
      const reasonDe = !Number.isFinite(o.subjectValue)
        ? "Keine Einstufung: der Wert ist nicht erfasst."
        : `Noch keine Einstufung: nur ${usable.length} nutzbare Einträge in der Vergleichsgruppe (mindestens ${this.MIN_COHORT} nötig) in ${cohortLabel}.`;
      return Object.assign(base, {
        valid: false, reasonEn, reasonDe, percentile: NaN,
        percentileLow: NaN, percentileHigh: NaN, median: NaN, q1: NaN,
        q3: NaN, p10: NaN, p90: NaN, robustZ: NaN, dots: [],
      });
    }
    const values = usable.map((e) => e.value).sort((a, b) => a - b);
    const n = values.length;
    let below = 0;
    let equal = 0;
    for (const v of values) {
      if (v < o.subjectValue) below++;
      else if (v === o.subjectValue) equal++;
    }
    const raw = (100 * (below + 0.5 * equal)) / n;
    const percentile = higherBetter ? raw : 100 - raw;
    const p = percentile / 100;
    const se = Math.sqrt(Math.max(0, (p * (1 - p)) / n)) * 100;
    const median = this.quantile(values, 0.5);
    const dev = values.map((v) => Math.abs(v - median)).sort((a, b) => a - b);
    const mad = this.quantile(dev, 0.5);
    const robustZ = mad <= 0 ? 0
      : (0.6745 * (o.subjectValue - median)) / mad * (higherBetter ? 1 : -1);
    return Object.assign(base, {
      valid: true, reasonEn: "", reasonDe: "", percentile,
      percentileLow: Math.max(0, percentile - 1.959964 * se),
      percentileHigh: Math.min(100, percentile + 1.959964 * se),
      median, q1: this.quantile(values, 0.25), q3: this.quantile(values, 0.75),
      p10: this.quantile(values, 0.1), p90: this.quantile(values, 0.9),
      robustZ, dots: this.beeswarm(usable, subjectLabel, o.subjectValue),
    });
  },

  beeswarm(usable, subjectLabel, subjectValue) {
    let min = subjectValue;
    let max = subjectValue;
    for (const e of usable) { min = Math.min(min, e.value); max = Math.max(max, e.value); }
    const span = max - min;
    const pad = span <= 0 ? 1 : span * 0.05;
    const lo = min - pad;
    const range = max + pad - lo;
    const dots = [];
    const laneFor = (x) => {
      for (let step = 0; ; step++) {
        for (const lane of step === 0 ? [0] : [step, -step]) {
          if (!dots.some((d) => d.lane === lane && Math.abs(d.x - x) < this.DOT_GAP)) return lane;
        }
      }
    };
    for (const e of [...usable].sort((a, b) => a.value - b.value)) {
      const x = (e.value - lo) / range;
      dots.push({ label: e.label, value: e.value, x, lane: laneFor(x),
        subject: e.label === subjectLabel && e.value === subjectValue });
    }
    if (!dots.some((d) => d.subject)) {
      const x = (subjectValue - lo) / range;
      dots.push({ label: subjectLabel, value: subjectValue, x, lane: laneFor(x), subject: true });
    }
    return dots;
  },

  bandEn(r) {
    if (!r.valid) return "not ranked";
    if (r.percentile >= 90) return "top decile of this cohort";
    if (r.percentile >= 75) return "top quartile of this cohort";
    if (r.percentile >= 25) return "middle half of this cohort";
    if (r.percentile >= 10) return "bottom quartile of this cohort";
    return "bottom decile of this cohort";
  },
  bandDe(r) {
    if (!r.valid) return "nicht eingestuft";
    if (r.percentile >= 90) return "oberstes Zehntel dieser Vergleichsgruppe";
    if (r.percentile >= 75) return "oberstes Viertel dieser Vergleichsgruppe";
    if (r.percentile >= 25) return "mittlere Hälfte dieser Vergleichsgruppe";
    if (r.percentile >= 10) return "unterstes Viertel dieser Vergleichsgruppe";
    return "unterstes Zehntel dieser Vergleichsgruppe";
  },
  headlineEn(r) {
    if (!r.valid) return r.reasonEn;
    return `${r.subjectLabel}: ${r.metricEn} = ${this._num(r.subjectValue)}, ${Math.round(r.percentile)}th percentile (${this.bandEn(r)}, n=${r.n}, ${r.cohortLabel}).`;
  },
  headlineDe(r) {
    if (!r.valid) return r.reasonDe;
    return `${r.subjectLabel}: ${r.metricDe} = ${this._num(r.subjectValue)}, ${Math.round(r.percentile)}. Perzentil (${this.bandDe(r)}, n=${r.n}, ${r.cohortLabel}).`;
  },
  guidedEn(r) {
    if (!r.valid) return [r.reasonEn,
      "It does not prove the subject is weak or strong — there is no cohort to rank against yet.",
      "Next check: import or fetch more matches of the same competition and role, then rank again."];
    return [
      `Means: against ${r.cohortLabel} (n=${r.n}, median ${this._num(r.median)}, middle half ${this._num(r.q1)} to ${this._num(r.q3)}), ${r.subjectLabel} sits at about the ${Math.round(r.percentile)}th percentile; cohort sampling alone could move that rank roughly between ${Math.round(r.percentileLow)} and ${Math.round(r.percentileHigh)} (approx. 95% interval, reliability ${r.gradeLabel}).`,
      "Does not prove: overall quality, cause, or that the rank holds against stronger opponents, another role, or another competition. The metric is not adjusted for possession, opponent strength or game state unless the input already was.",
      "Next check: the same metric split by opponent strength and game state, the beeswarm for outliers, and the underlying events/video before acting on the rank."];
  },
  guidedDe(r) {
    if (!r.valid) return [r.reasonDe,
      "Das beweist weder Schwäche noch Stärke — es gibt noch keine Vergleichsgruppe für eine Einstufung.",
      "Nächste Prüfung: mehr Spiele desselben Wettbewerbs und derselben Rolle importieren oder laden, dann erneut einstufen."];
    return [
      `Bedeutung: Gegenüber ${r.cohortLabel} (n=${r.n}, Median ${this._num(r.median)}, mittlere Hälfte ${this._num(r.q1)} bis ${this._num(r.q3)}) liegt ${r.subjectLabel} etwa auf dem ${Math.round(r.percentile)}. Perzentil; allein die Auswahl der Vergleichsgruppe könnte den Rang grob zwischen ${Math.round(r.percentileLow)} und ${Math.round(r.percentileHigh)} verschieben (ca. 95%-Intervall, Zuverlässigkeit ${r.gradeLabel}).`,
      "Beweist nicht: Gesamtqualität, Ursache oder dass der Rang gegen stärkere Gegner, in anderer Rolle oder anderem Wettbewerb hält. Die Kennzahl ist nicht um Ballbesitz, Gegnerstärke oder Spielstand bereinigt, sofern die Eingabe es nicht schon war.",
      "Nächste Prüfung: dieselbe Kennzahl getrennt nach Gegnerstärke und Spielstand, das Verteilungsbild auf Ausreißer und die zugrunde liegenden Ereignisse/das Video, bevor aus dem Rang gehandelt wird."];
  },
  csvRow(r) {
    const csv = (s) => '"' + String(s == null ? "" : s).replace(/"/g, '""') + '"';
    return [csv(r.subjectLabel), csv(r.metricEn), this._num(r.subjectValue),
      r.valid ? r.percentile.toFixed(1) : "",
      r.valid ? r.percentileLow.toFixed(1) : "",
      r.valid ? r.percentileHigh.toFixed(1) : "",
      String(r.n), csv(r.cohortLabel), csv(r.gradeLabel),
      "mid-rank percentile vs stated cohort; approx. rank interval; event data only"].join(",");
  },
};
