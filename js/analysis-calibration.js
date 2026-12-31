/* Analysis calibration (Dec 2026, data-analysis professional upgrade, JS lane).
   Pure logic, no DOM, no network, no storage. Load BEFORE js/statsbomb.js and
   js/analysis-report.js; both guard on `typeof AnalysisCalibration` so the app
   still runs (with the older, uncalibrated readings) if this file is missing.

   What this module is for: every number the analysis screens show should carry
   its sample size, an uncertainty interval, and a plain statement of how much
   weight it can bear. A rate from 4 events and a rate from 400 events are not
   the same kind of claim, and the reading should say so.

   Honest limits, stated once here and repeated in the strings below:
   - EVENT DATA ONLY. Nothing here uses or implies tracking data (player
     positions between events, speeds, spacing, off-ball runs). If a metric
     needs tracking, this module does not invent it.
   - Intervals describe sampling / outcome variability under stated
     assumptions (independent events, the provider's xG taken at face value).
     They do NOT cover coding errors in the event file, a trimmed sample
     being unrepresentative of the match, or the xG model itself being wrong
     for this level of football. A narrow interval around a biased number is
     still biased.
   - A reliability grade (A-D) summarises sample size, coverage and
     missingness only. It is not a grade for correctness, importance, or
     coaching value.
   - Shrinkage pulls a small-sample estimate toward a stated prior. The prior
     is an assumption the caller must name; the default below is a weak
     symmetric prior, explicitly NOT a football base rate.
   - No causal claims. These are descriptions of what was logged. */

const AnalysisCalibration = {
  VERSION: 1,
  DATA_LABEL: "Event data only — no tracking data (no positions between events, speeds or spacing).",

  /* Two-sided normal critical values for the levels this app offers. */
  Z: { 90: 1.644854, 95: 1.959964, 99: 2.575829 },

  /* Student-t critical values (two-sided) by degrees of freedom, for mean
     intervals where n is small enough that z would flatter the precision.
     df > 30 falls back to z and the method string says so. */
  T: {
    90: [6.314, 2.920, 2.353, 2.132, 2.015, 1.943, 1.895, 1.860, 1.833, 1.812,
      1.796, 1.782, 1.771, 1.761, 1.753, 1.746, 1.740, 1.734, 1.729, 1.725,
      1.721, 1.717, 1.714, 1.711, 1.708, 1.706, 1.703, 1.701, 1.699, 1.697],
    95: [12.706, 4.303, 3.182, 2.776, 2.571, 2.447, 2.365, 2.306, 2.262, 2.228,
      2.201, 2.179, 2.160, 2.145, 2.131, 2.120, 2.110, 2.101, 2.093, 2.086,
      2.080, 2.074, 2.069, 2.064, 2.060, 2.056, 2.052, 2.048, 2.045, 2.042],
    99: [63.657, 9.925, 5.841, 4.604, 4.032, 3.707, 3.499, 3.355, 3.250, 3.169,
      3.106, 3.055, 3.012, 2.977, 2.947, 2.921, 2.898, 2.878, 2.861, 2.845,
      2.831, 2.819, 2.807, 2.797, 2.787, 2.778, 2.771, 2.763, 2.756, 2.750],
  },

  _level(opts) {
    const level = opts && [90, 95, 99].includes(opts.level) ? opts.level : 95;
    return level;
  },

  _z(opts) {
    return this.Z[this._level(opts)];
  },

  _clamp(v, lo, hi) {
    return Math.min(hi, Math.max(lo, v));
  },

  _isNum(v) {
    return typeof v === "number" && Number.isFinite(v);
  },

  /* ---- Reliability grade A-D -------------------------------------------
     Inputs: n (events the number rests on), coverage (share of the relevant
     events that could be used, 0-1, optional), missingness (share with the
     needed field missing, 0-1, optional). Thresholds are deliberately
     coarse and stated here so a coach can argue with them:
       n >= 200 -> A-eligible, n >= 50 -> B-eligible, n >= 15 -> C-eligible,
       otherwise D. Coverage below 0.90 or missingness above 0.10 costs one
       grade; coverage below 0.70 or missingness above 0.30 caps at C;
       coverage below 0.50 or missingness above 0.50 caps at D.
     The grade says how much weight the sample can bear, nothing more. */
  reliability(input) {
    const src = input && typeof input === "object" ? input : {};
    const n = this._isNum(src.n) && src.n > 0 ? Math.floor(src.n) : 0;
    // A share is usable only as a finite value in [0,1]. A supplied but
    // unusable value (1.5, -0.2, Infinity, a string) is invalid: treated
    // as unknown and capped below, never clamped to 0% or 100% -- clamping
    // 1.5 to full coverage or -0.5 missingness to none would invent the
    // completeness the grade is meant to check.
    const usableShare = (v) => this._isNum(v) && v >= 0 && v <= 1;
    const supplied = (v) => v !== undefined && v !== null;
    const coverage = usableShare(src.coverage) ? src.coverage : null;
    const missingness = usableShare(src.missingness) ? src.missingness : null;
    const invalidCoverage = supplied(src.coverage) && coverage === null;
    const invalidMissingness = supplied(src.missingness) && missingness === null;
    const reasons = [];
    let rank = n >= 200 ? 0 : n >= 50 ? 1 : n >= 15 ? 2 : 3; // 0=A .. 3=D
    reasons.push(
      n >= 200 ? `n=${n} (200+, A-eligible)`
        : n >= 50 ? `n=${n} (50-199, B-eligible at best)`
          : n >= 15 ? `n=${n} (15-49, C-eligible at best)`
            : `n=${n} (under 15, D: too few events to lean on)`
    );
    if (coverage !== null) {
      if (coverage < 0.5) { rank = Math.max(rank, 3); reasons.push(`coverage ${(coverage * 100).toFixed(0)}% (under 50%, capped at D)`); }
      else if (coverage < 0.7) { rank = Math.max(rank, 2); reasons.push(`coverage ${(coverage * 100).toFixed(0)}% (under 70%, capped at C)`); }
      else if (coverage < 0.9) { rank = Math.min(3, rank + 1); reasons.push(`coverage ${(coverage * 100).toFixed(0)}% (under 90%, one grade off)`); }
      else reasons.push(`coverage ${(coverage * 100).toFixed(0)}%`);
    }
    if (missingness !== null) {
      if (missingness > 0.5) { rank = Math.max(rank, 3); reasons.push(`${(missingness * 100).toFixed(0)}% missing the needed field (over 50%, capped at D)`); }
      else if (missingness > 0.3) { rank = Math.max(rank, 2); reasons.push(`${(missingness * 100).toFixed(0)}% missing the needed field (over 30%, capped at C)`); }
      else if (missingness > 0.1) { rank = Math.min(3, rank + 1); reasons.push(`${(missingness * 100).toFixed(0)}% missing the needed field (over 10%, one grade off)`); }
      else if (missingness > 0) reasons.push(`${(missingness * 100).toFixed(0)}% missing the needed field`);
    }
    if (invalidCoverage) {
      rank = Math.max(rank, 2);
      reasons.push("coverage value unusable (outside 0-100% or non-finite), treated as unknown and capped at C, never clamped to 0% or 100%");
    }
    if (invalidMissingness) {
      rank = Math.max(rank, 2);
      reasons.push("missingness value unusable (outside 0-100% or non-finite), treated as unknown and capped at C, never clamped to 0% or 100%");
    }
    const grade = "ABCD"[rank];
    const words = {
      A: "large, near-complete sample — the number can bear weight",
      B: "usable sample — read the interval, not just the headline",
      C: "small or incomplete sample — treat as a lead to check, not a finding",
      D: "very small or very incomplete sample — a question, not evidence",
    };
    return {
      grade, n, coverage, missingness, invalidCoverage, invalidMissingness, reasons,
      label: `reliability ${grade} (${words[grade]})`,
      caveat: "The grade covers sample size, coverage and missingness only — not coding accuracy, representativeness, or model quality.",
    };
  },

  /* ---- Rates: Wilson score interval -------------------------------------
     For k successes in n trials. Wilson is used instead of the textbook
     rate +/- z*sqrt(rate(1-rate)/n) because the textbook interval collapses
     to zero width at k=0 or k=n and under-covers badly at the small n this
     app usually has (one match, one player, one set-piece routine).
     Returns rate/lo/hi as proportions in [0,1]; nulls when n=0. */
  /* Counts are usable only as integers 0 <= k <= n. Anything else
     (k > n, negative, fractional, non-finite) is a data error: stated
     as unknown, never floored/clamped into a rate. */
  _usableCounts(k, n) {
    return Number.isInteger(k) && Number.isInteger(n) && n >= 0 && k >= 0 && k <= n;
  },

  wilson(k, n, opts) {
    const level = this._level(opts);
    const usable = this._usableCounts(k, n);
    const kk = usable ? k : null;
    const nn = usable ? n : null;
    const base = {
      kind: "rate", k: kk, n: nn, level,
      method: `Wilson score interval (${level}%)`,
      assumption: "Events treated as independent trials with a common underlying rate; clustering (same match, same opponent, game state) makes the true uncertainty wider.",
    };
    if (!usable) {
      return { ...base, valid: false, rate: null, lo: null, hi: null,
        reliability: this.reliability({ n: 0 }),
        reason: `Counts unusable (${k} of ${n}) — share unknown, never clamped to 0% or 100%.` };
    }
    if (!nn) {
      return { ...base, valid: false, rate: null, lo: null, hi: null,
        reliability: this.reliability({ n: 0 }),
        reason: "No events, so no rate. A percentage here would be invented." };
    }
    const z = this.Z[level];
    const p = base.k / nn;
    const denom = 1 + (z * z) / nn;
    const centre = (p + (z * z) / (2 * nn)) / denom;
    const half = (z * Math.sqrt((p * (1 - p)) / nn + (z * z) / (4 * nn * nn))) / denom;
    const coverage = opts && opts.coverage !== undefined ? opts.coverage : null;
    const missingness = opts && opts.missingness !== undefined ? opts.missingness : null;
    return {
      ...base, valid: true, rate: p,
      lo: this._clamp(centre - half, 0, 1),
      hi: this._clamp(centre + half, 0, 1),
      reliability: this.reliability({ n: nn, coverage, missingness }),
    };
  },

  /* ---- Shrinkage toward a stated prior ----------------------------------
     Beta prior for a rate: priorRate with priorStrength pseudo-observations.
     Posterior mean = (k + priorRate*strength) / (n + strength). Small
     samples move most; that is the point. The caller should pass a prior
     they can defend (for example the team's own rate over the last 10
     matches, strength = that sample's n capped at a stated value) and a
     priorLabel naming it. The default is a weak symmetric prior
     (50%, strength 10) and is labelled as such — it is not a football
     base rate and must not be quoted as one. */
  shrinkRate(k, n, opts) {
    const o = opts && typeof opts === "object" ? opts : {};
    const hasPrior = this._isNum(o.priorRate) && o.priorRate >= 0 && o.priorRate <= 1;
    const priorRate = hasPrior ? o.priorRate : 0.5;
    const priorStrength = this._isNum(o.priorStrength) && o.priorStrength > 0 ? o.priorStrength : 10;
    const priorLabel = typeof o.priorLabel === "string" && o.priorLabel.trim()
      ? o.priorLabel.trim()
      : hasPrior
        ? `caller-supplied prior ${(priorRate * 100).toFixed(0)}% (strength ${priorStrength})`
        : "weak symmetric prior 50% (strength 10) — a smoothing assumption, not a football base rate";
    const priorSupplied = o.priorRate !== undefined && o.priorRate !== null;
    const strengthSupplied = o.priorStrength !== undefined && o.priorStrength !== null;
    if (!this._usableCounts(k, n) || (priorSupplied && !hasPrior)
        || (strengthSupplied && !(this._isNum(o.priorStrength) && o.priorStrength > 0))) {
      return {
        kind: "shrunk-rate", valid: false, k: null, n: null,
        rawRate: null, shrunkRate: null, priorRate: null, priorStrength: null,
        priorLabel, weightOnData: null,
        method: "Beta-prior shrinkage not computed",
        assumption: "The prior is an assumption, not data.",
        reliability: this.reliability({ n: 0 }),
        reason: `Counts or prior unusable (${k} of ${n}) — rate unknown, never clamped.`,
      };
    }
    const nn = n;
    const kk = k;
    const rawRate = nn ? kk / nn : null;
    const shrunk = (kk + priorRate * priorStrength) / (nn + priorStrength);
    return {
      kind: "shrunk-rate", valid: true, k: kk, n: nn, rawRate, shrunkRate: shrunk,
      priorRate, priorStrength, priorLabel,
      weightOnData: nn / (nn + priorStrength),
      method: `Beta-prior shrinkage toward ${priorLabel}`,
      assumption: "The prior is an assumption, not data. Quote the raw rate and n alongside the shrunk rate, and say which prior was used.",
      reliability: this.reliability({ n: nn }),
    };
  },

  /* Normal-normal shrinkage for a mean (for example a player's mean
     defensive-action x toward the team mean). priorStrength is in
     pseudo-observations. Same labelling rule as shrinkRate. */
  shrinkMean(sampleMean, n, opts) {
    const o = opts && typeof opts === "object" ? opts : {};
    const hasPrior = this._isNum(o.priorMean);
    const priorMean = hasPrior ? o.priorMean : 0;
    const priorStrength = this._isNum(o.priorStrength) && o.priorStrength > 0 ? o.priorStrength : 10;
    const priorLabel = typeof o.priorLabel === "string" && o.priorLabel.trim()
      ? o.priorLabel.trim()
      : hasPrior
        ? `caller-supplied prior mean ${priorMean} (strength ${priorStrength})`
        : "no prior supplied — shrunk toward 0, which is only meaningful if 0 is a sensible centre";
    const strengthSupplied = o.priorStrength !== undefined && o.priorStrength !== null;
    const priorSupplied = o.priorMean !== undefined && o.priorMean !== null;
    if (!Number.isInteger(n) || n < 0 || !this._isNum(sampleMean)
        || (priorSupplied && !hasPrior)
        || (strengthSupplied && !(this._isNum(o.priorStrength) && o.priorStrength > 0))) {
      return {
        kind: "shrunk-mean", valid: false, n: null, sampleMean: null,
        shrunkMean: null, priorMean: null, priorStrength: null, priorLabel,
        weightOnData: null, method: "Normal-prior shrinkage not computed",
        assumption: "The prior is an assumption, not data.",
        reliability: this.reliability({ n: 0 }),
        reason: "Mean, count or prior unusable — shrunk mean unknown, never clamped.",
      };
    }
    const nn = n;
    const mean = sampleMean;
    const shrunk = (mean * nn + priorMean * priorStrength) / (nn + priorStrength);
    return {
      kind: "shrunk-mean", valid: true, n: nn, sampleMean: mean, shrunkMean: shrunk,
      priorMean, priorStrength, priorLabel,
      weightOnData: nn / (nn + priorStrength),
      method: `Normal-prior shrinkage toward ${priorLabel}`,
      assumption: "The prior is an assumption, not data. Quote the raw mean and n alongside the shrunk mean.",
      reliability: this.reliability({ n: nn }),
    };
  },

  /* ---- xG sums -----------------------------------------------------------
     Input: an array of shot xG probabilities (numbers) or shot objects
     ({ xg, goal }). Shots with no xG recorded are counted as missing and
     excluded from the sum — never silently treated as 0 xG chances, which
     is what a plain reduce((s,p)=>s+(p.xg||0)) does.
     Two intervals, both labelled approximations:
       - primary: Poisson-binomial normal approximation. If each shot is an
         independent Bernoulli(p_i) trial, goals have mean sum(p_i) and
         variance sum(p_i(1-p_i)) exactly; the interval is mean +/- z*sd
         with a 0.5 continuity correction (goals are integers), clamped to
         [0, n]. Without the correction the normal approximation under-covers
         noticeably at match-sized shot counts. This is a predictive range
         for GOALS from
         chances like these, not a confidence interval for "true chance
         quality" and not a verdict on finishing skill.
       - poissonApprox: treats the total as a Poisson mean (variance =
         total), normal approximation. Wider; useful when only the total
         survived (for example a stored match summary) and the per-shot
         probabilities are gone. Use xgTotalOnly() for that case. */
  xgSum(shots, opts) {
    const level = this._level(opts);
    const z = this.Z[level];
    const list = Array.isArray(shots) ? shots : [];
    const probs = [];
    let goals = 0;
    let goalsKnown = 0;
    let missing = 0;
    for (const s of list) {
      const p = this._isNum(s) ? s : (s && this._isNum(s.xg) ? s.xg : null);
      if (p === null || p < 0 || p > 1) { missing++; continue; }
      probs.push(p);
      if (s && typeof s === "object" && typeof s.goal === "boolean") {
        goalsKnown++;
        if (s.goal) goals++;
      }
    }
    const n = probs.length;
    const total = probs.reduce((a, p) => a + p, 0);
    const variance = probs.reduce((a, p) => a + p * (1 - p), 0);
    const sd = Math.sqrt(variance);
    const poissonSd = Math.sqrt(total);
    const missingness = list.length ? missing / list.length : null;
    return {
      kind: "xg-sum", n, shotsSeen: list.length, missing, missingness,
      total, variance, sd, level,
      lo: n ? this._clamp(total - z * sd - 0.5, 0, n) : null,
      hi: n ? this._clamp(total + z * sd + 0.5, 0, n) : null,
      poissonApprox: {
        lo: n ? Math.max(0, total - z * poissonSd - 0.5) : null,
        hi: n ? total + z * poissonSd + 0.5 : null,
        method: `Poisson normal approximation (${level}%, approx): variance set equal to the xG total`,
      },
      goals: goalsKnown ? goals : null,
      goalsMinusXg: goalsKnown ? goals - total : null,
      /* Descriptive only: how many predictive SDs the goal count sat from
         the xG total. Not a significance test and not a finishing grade. */
      goalsZ: goalsKnown && sd > 0 ? (goals - total) / sd : null,
      method: `Poisson-binomial normal approximation (${level}%, approx, 0.5 continuity correction): goals ~ mean xG total, variance sum of p(1-p) over shots`,
      assumption: "Shots treated as independent and the provider's xG taken at face value. Game state, shot selection and model error for this level are outside the interval.",
      reliability: this.reliability({ n, missingness }),
      valid: n > 0,
      reason: n ? "" : "No shot carries an xG value, so there is no xG total to report.",
    };
  },

  /* xG interval when only the stored total and shot count survive (match
     history summaries). Poisson normal approximation, labelled approx;
     wider than the per-shot interval because the shot mix is unknown. */
  xgTotalOnly(total, shots, opts) {
    const level = this._level(opts);
    const z = this.Z[level];
    const t = this._isNum(total) && total >= 0 ? total : null;
    const n = this._isNum(shots) ? Math.max(0, Math.floor(shots)) : 0;
    if (t === null || (n > 0 && t > n)) {
      return { kind: "xg-sum", valid: false, n, total: null, lo: null, hi: null, level,
        method: `Poisson normal approximation (${level}%, approx)`,
        reliability: this.reliability({ n }),
        reason: t === null ? "No xG total stored." : "Stored xG total exceeds the shot count, so it cannot be a sum of probabilities." };
    }
    const sd = Math.sqrt(t);
    return {
      kind: "xg-sum", valid: true, n, shotsSeen: n, missing: 0, missingness: null,
      total: t, sd, level,
      lo: Math.max(0, t - z * sd - 0.5), hi: n ? Math.min(n, t + z * sd + 0.5) : t + z * sd + 0.5,
      method: `Poisson normal approximation (${level}%, approx) on the stored total; per-shot probabilities unavailable, so this is wider than the per-shot interval`,
      assumption: "Shots treated as independent and the provider's xG taken at face value.",
      reliability: this.reliability({ n }),
    };
  },

  /* ---- Counts (Poisson normal approximation, labelled approx) -----------
     For a count k over an exposure (matches, 90s, possessions...). The
     interval is for the underlying rate per unit exposure. Normal
     approximation to Poisson: k +/- z*sqrt(k), clamped at 0; at k=0 the
     upper bound uses the rule-of-three style bound -ln(1-level/100)
     (about 3.0 at 95%) instead of pretending the rate is exactly 0. */
  poissonCount(k, exposure, opts) {
    const level = this._level(opts);
    const z = this.Z[level];
    const kk = this._isNum(k) ? Math.max(0, k) : 0;
    const ex = this._isNum(exposure) && exposure > 0 ? exposure : 1;
    const loCount = Math.max(0, kk - z * Math.sqrt(kk));
    const hiCount = kk === 0 ? -Math.log(1 - level / 100) : kk + z * Math.sqrt(kk);
    return {
      kind: "count", k: kk, exposure: ex, level,
      rate: kk / ex, lo: loCount / ex, hi: hiCount / ex,
      method: `Poisson normal approximation (${level}%, approx)${kk === 0 ? "; zero-count upper bound from -ln(1-level)" : ""}`,
      assumption: "Events treated as a homogeneous Poisson process over the exposure; clustering and opponent strength are outside the interval.",
      reliability: this.reliability({ n: kk }),
    };
  },

  /* ---- Means: t interval -------------------------------------------------
     For a list of numbers (defensive-action x, carry distance, per-match
     xG...). Sample SD, standard error, t critical value by df (z beyond
     df=30, and the method string says which). n<2 gives no interval: one
     observation has no spread to estimate. */
  meanInterval(values, opts) {
    const level = this._level(opts);
    const list = (Array.isArray(values) ? values : []).filter((v) => this._isNum(v));
    const n = list.length;
    const dropped = (Array.isArray(values) ? values.length : 0) - n;
    const mean = n ? list.reduce((a, v) => a + v, 0) / n : null;
    let sd = null;
    if (n >= 2) {
      const ss = list.reduce((a, v) => a + (v - mean) * (v - mean), 0);
      sd = Math.sqrt(ss / (n - 1));
    }
    const df = n - 1;
    const useT = df >= 1 && df <= 30;
    const crit = n >= 2 ? (useT ? this.T[level][df - 1] : this.Z[level]) : null;
    const se = sd !== null ? sd / Math.sqrt(n) : null;
    const missingness = values && values.length ? dropped / values.length : null;
    return {
      kind: "mean", n, dropped, mean, sd, se, level,
      lo: se !== null ? mean - crit * se : null,
      hi: se !== null ? mean + crit * se : null,
      method: n >= 2
        ? `${useT ? `Student-t interval (df=${df})` : "normal (z) interval, df>30"} (${level}%)`
        : "no interval: fewer than 2 observations",
      assumption: "Observations treated as independent draws from one distribution; a trimmed sample or one unusual match can still bias the mean.",
      reliability: this.reliability({ n, missingness }),
      valid: n >= 2,
      reason: n >= 2 ? "" : "Fewer than 2 observations, so no spread and no interval.",
    };
  },

  /* ---- Calibration check: predicted probabilities vs outcomes -----------
     predictions[i] in [0,1], outcomes[i] 0/1 (booleans accepted). Pairs
     that are invalid are dropped and counted, never repaired.
       Brier score: mean squared error of the probabilities (0 best).
       Log loss: mean negative log-likelihood, probabilities clipped to
         [eps, 1-eps] with eps stated (default 1e-15) so one confident
         miss is heavily penalised but not infinite.
       ECE: expected calibration error over equal-width bins — weighted
         mean |observed rate - mean prediction| per bin. Bins with no
         predictions are listed empty and excluded.
       Brier skill: 1 - Brier / Brier(constant base-rate forecast).
         Positive beats always predicting the base rate; it says nothing
         about whether the probabilities are useful for a decision.
     A good score on past shots does not prove the model is calibrated for
     the next opponent, age group or competition. */
  calibrationCheck(predictions, outcomes, opts) {
    const o = opts && typeof opts === "object" ? opts : {};
    const binCount = this._isNum(o.bins) ? this._clamp(Math.floor(o.bins), 2, 20) : 10;
    const eps = this._isNum(o.eps) && o.eps > 0 && o.eps < 0.5 ? o.eps : 1e-15;
    const preds = Array.isArray(predictions) ? predictions : [];
    const outs = Array.isArray(outcomes) ? outcomes : [];
    const pairs = [];
    let dropped = 0;
    const seen = Math.max(preds.length, outs.length);
    for (let i = 0; i < seen; i++) {
      const p = preds[i];
      const yRaw = outs[i];
      const y = yRaw === true ? 1 : yRaw === false ? 0 : yRaw;
      if (!this._isNum(p) || p < 0 || p > 1 || (y !== 0 && y !== 1)) { dropped++; continue; }
      pairs.push({ p, y });
    }
    const n = pairs.length;
    const bins = [];
    for (let b = 0; b < binCount; b++) {
      bins.push({ lo: b / binCount, hi: (b + 1) / binCount, n: 0, predSum: 0, outcomeSum: 0 });
    }
    let brierSum = 0;
    let logSum = 0;
    let predTotal = 0;
    let outcomeTotal = 0;
    for (const { p, y } of pairs) {
      brierSum += (p - y) * (p - y);
      const pc = this._clamp(p, eps, 1 - eps);
      logSum += -(y * Math.log(pc) + (1 - y) * Math.log(1 - pc));
      predTotal += p;
      outcomeTotal += y;
      const idx = Math.min(binCount - 1, Math.floor(p * binCount));
      bins[idx].n++;
      bins[idx].predSum += p;
      bins[idx].outcomeSum += y;
    }
    const binRows = bins.map((b) => ({
      lo: b.lo, hi: b.hi, n: b.n,
      meanPrediction: b.n ? b.predSum / b.n : null,
      observedRate: b.n ? b.outcomeSum / b.n : null,
      gap: b.n ? (b.outcomeSum / b.n) - (b.predSum / b.n) : null,
    }));
    const baseRate = n ? outcomeTotal / n : null;
    const meanPrediction = n ? predTotal / n : null;
    const brier = n ? brierSum / n : null;
    const brierBase = n ? baseRate * (1 - baseRate) * (1 - baseRate) + (1 - baseRate) * baseRate * baseRate : null;
    const ece = n
      ? binRows.reduce((a, b) => a + (b.n ? (b.n / n) * Math.abs(b.gap) : 0), 0)
      : null;
    const mce = n
      ? binRows.reduce((a, b) => Math.max(a, b.n ? Math.abs(b.gap) : 0), 0)
      : null;
    return {
      kind: "calibration", n, dropped, bins: binRows, binCount, eps,
      baseRate, meanPrediction,
      calibrationInTheLarge: n ? meanPrediction - baseRate : null,
      brier, logLoss: n ? logSum / n : null, ece, mce,
      brierSkillVsBaseRate: n && brierBase > 0 ? 1 - brier / brierBase : null,
      method: `Brier score, log loss (eps=${eps}), ECE over ${binCount} equal-width bins`,
      assumption: "Outcomes treated as independent Bernoulli trials at the predicted probabilities. Calibration on this sample does not transfer automatically to another team, age group or competition.",
      reliability: this.reliability({ n, missingness: seen ? dropped / seen : null }),
      valid: n > 0,
      reason: n ? "" : "No valid prediction/outcome pairs.",
    };
  },

  /* ---- Formatting -------------------------------------------------------- */
  _digits(digits, fallback) {
    return this._isNum(digits) ? this._clamp(Math.floor(digits), 0, 100) : fallback;
  },

  pct(v, digits) {
    if (!this._isNum(v)) return "n/a";
    return `${(v * 100).toFixed(this._digits(digits, 0))}%`;
  },

  num(v, digits) {
    if (!this._isNum(v)) return "n/a";
    return v.toFixed(this._digits(digits, 2));
  },

  /* One compact suffix for a reading line, for example:
     "(n=5 shots, approx 95% range 0.00-1.44 goals, reliability D, event data only)".
     Callers keep their original sentence and append this; existing text is
     never rewritten, so older tests and the Java mirror stay comparable. */
  suffix(parts) {
    const bits = (Array.isArray(parts) ? parts : []).filter(Boolean);
    bits.push("event data only");
    return ` (${bits.join(", ")})`;
  },

  rateSuffix(w) {
    if (!w || !w.valid) return this.suffix([`n=${w ? w.n : 0}`, "no rate"]);
    return this.suffix([
      `n=${w.n}`,
      `${this.pct(w.rate)} , ${w.level}% Wilson interval ${this.pct(w.lo)}-${this.pct(w.hi)}`.replace(" ,", ","),
      `reliability ${w.reliability.grade}`,
    ]);
  },

  /* ---- Guided interpretation (EN) ----------------------------------------
     Every reading can carry three lines: what it means, what it does NOT
     prove, and the next check. The "does not prove" line is the point of
     the exercise — it is where over-claiming gets stopped. */
  guide(kind, data) {
    const d = data && typeof data === "object" ? data : {};
    const label = typeof d.label === "string" && d.label ? d.label : "This number";
    if (kind === "rate") {
      const w = d.reading || {};
      return {
        means: w.valid
          ? `${label}: ${w.k} of ${w.n} (${this.pct(w.rate)}). The ${w.level}% Wilson interval ${this.pct(w.lo)}-${this.pct(w.hi)} is the range of underlying rates still compatible with this sample (${w.reliability.label}).`
          : `${label}: no events, so there is no rate to read.`,
        doesNotProve: "It does not prove the rate is better or worse than another team's, player's or match's — compare intervals and sample sizes first, and remember opponent, game state and logging method all move a rate. It does not prove cause.",
        nextCheck: "Next check: add matches logged the same way before acting on it, and split by opponent strength or game state if the log carries them. " + this.DATA_LABEL,
      };
    }
    if (kind === "xg") {
      const x = d.reading || {};
      return {
        means: x.valid
          ? `${label}: ${this.num(x.total)} xG from n=${x.n} shots with xG recorded${x.missing ? ` (${x.missing} shot(s) had no xG and were excluded, not counted as 0)` : ""}. Goals from chances like these would usually land in the approx ${x.level}% range ${this.num(x.lo)}-${this.num(x.hi)} (${x.reliability.label}).`
          : `${label}: no shot carries an xG value, so there is no xG total.`,
        doesNotProve: "It does not prove finishing was good or bad — one match's goals routinely land outside a narrow-looking range, and the interval takes the provider's xG model at face value. It does not prove the chances were created by design rather than by game state or opponent errors.",
        nextCheck: "Next check: look at the shot locations and the preceding actions, then compare across several matches before judging finishing or chance creation. " + this.DATA_LABEL,
      };
    }
    if (kind === "mean") {
      const m = d.reading || {};
      return {
        means: m.valid
          ? `${label}: mean ${this.num(m.mean)} over n=${m.n}, ${m.level}% interval ${this.num(m.lo)}-${this.num(m.hi)} (${m.reliability.label}).`
          : `${label}: fewer than 2 observations, so no mean interval.`,
        doesNotProve: "It does not prove a stable team trait — one match, a trimmed sample or one unusual opponent can pull a mean, and the interval does not cover that bias.",
        nextCheck: "Next check: the median and the spread, then the same mean over more matches logged the same way. " + this.DATA_LABEL,
      };
    }
    if (kind === "count") {
      const c = d.reading || {};
      return {
        means: `${label}: ${c.k} in ${c.exposure} unit(s) of exposure, rate ${this.num(c.rate)} per unit, approx ${c.level}% Poisson interval ${this.num(c.lo)}-${this.num(c.hi)} (${c.reliability ? c.reliability.label : "reliability n/a"}).`,
        doesNotProve: "It does not prove the true rate changed between two periods unless the intervals and exposures support it, and it does not prove why the count moved.",
        nextCheck: "Next check: equalise exposure (per 90, per possession) and opponent strength before comparing counts. " + this.DATA_LABEL,
      };
    }
    if (kind === "calibration") {
      const c = d.reading || {};
      return {
        means: c.valid
          ? `${label}: n=${c.n} predictions, mean prediction ${this.pct(c.meanPrediction, 1)} vs observed ${this.pct(c.baseRate, 1)}, Brier ${this.num(c.brier, 3)}, log loss ${this.num(c.logLoss, 3)}, ECE ${this.num(c.ece, 3)} over ${c.binCount} bins (${c.reliability.label}).`
          : `${label}: no valid prediction/outcome pairs.`,
        doesNotProve: "It does not prove the model is calibrated for the next opponent, age group or competition, and a good Brier score does not prove the probabilities help any particular decision.",
        nextCheck: "Next check: the per-bin table (where does prediction drift from observed?), then the same check on matches the model was not tuned on. " + this.DATA_LABEL,
      };
    }
    return {
      means: `${label}: read it with its n and interval, not as a bare number.`,
      doesNotProve: "It does not prove cause, and it does not prove the same pattern holds in the next match.",
      nextCheck: "Next check: more events logged the same way. " + this.DATA_LABEL,
    };
  },
};
