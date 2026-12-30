/* VAEP coefficient fitting — JS mirror of VaepFitting.java (solve-partials
   data lane, 22 Dec 2026). Identical features, prior, gates and formulas;
   if one side changes, change both, and the shared known-answer tests
   (tests/vaep-fitting.test.js / DataSolvePartialsTest.java) must agree.

   Why this exists: VaepModel's shipped coefficients are FITTED on
   StatsBomb open data, 422 matches / 7 groups (pooled refit 23 Dec 2026,
   leave-one-group-out grouped holdout;
   docs/vaep-transfer-validation-2026-12-23.md; first fitted vector was
   WC 2018 only, 22 Dec 2026) using this very pipeline. This module is also the on-device refit path:
   it can replace the shipped coefficients with ones fitted on the owner's
   imported pool — but only from a real pool that clears stated floors,
   and only when the refit beats the SHIPPED model on held-out matches
   (match-level split, never action-level: actions from one match are not
   independent).

   Method: two L2-penalised logistic regressions (score / concede within
   the next K=10 actions, window INCLUSIVE of the current action so a goal
   action's label is 1, matching the goal coefficient's meaning), features
   exactly the VaepModel logit terms (20: intercept, endX, centrality,
   setPiece, underPressure, prevSameTeamEndX, 9 type dummies with pass as
   reference, 5 result dummies with success as reference). The Gaussian
   prior is centred on the SHIPPED fitted coefficients (sd 2 intercept,
   sd 1 slopes), so thin data shrinks back to shipped instead of inventing
   extremes. Newton/IRLS, deterministic. Coefficient intervals are Laplace
   approximations from the penalised Hessian inverse (labelled approx).

   Adoption gate (all must hold, refusals carry counts): >= 6 pooled
   matches, >= 10,000 converted actions, train >= 50 score-labels and
   >= 20 concede-labels, holdout >= 2 matches and >= 10 score-labels, and
   fitted holdout log-loss (both heads, per action) strictly below the
   SHIPPED model's. Adopted coefficients are refit on the full pool; the
   holdout numbers describe the procedure, stated as such. Below the gate
   the shipped coefficients stay and every surface keeps its label.

   Bundled-data proof (22 Dec 2026): the shipped StatsBomb sample is 78
   trimmed events of ONE match and the action-values file is 1,707 actions
   of the same match with 6 goals — two orders of magnitude under the
   floors. Fitting on it would be noise dressed as calibration, so this
   pipeline refuses on it with counts; the shipped coefficients were
   instead fitted off-device on the 422-match / 7-group StatsBomb
   open-data corpus (derived coefficients only in repo, raw data not
   redistributed).
   StatsBomb Open Data is personal
   research only (Public Data User Agreement, attribution required);
   fitted coefficients derived on-device from the owner's imported pool
   stay on-device. Pure logic, no DOM. */

const VaepFitting = {
  MIN_MATCHES: 6,
  MIN_ACTIONS: 10000,
  MIN_TRAIN_SCORE_LABELS: 50,
  MIN_TRAIN_CONCEDE_LABELS: 20,
  MIN_HOLDOUT_MATCHES: 2,
  MIN_HOLDOUT_SCORE_LABELS: 10,
  TYPES: ["carry", "dribble", "shot", "defensive", "clearance", "foul",
    "foul_won", "goalkeeper", "other"],
  RESULTS: ["fail", "goal", "own_goal", "shot_no_goal", "offside"],
  FEATURE_NAMES: ["intercept", "endX", "centrality", "setPiece",
    "underPressure", "prevSameTeamEndX",
    "type:carry", "type:dribble", "type:shot", "type:defensive",
    "type:clearance", "type:foul", "type:foul_won", "type:goalkeeper",
    "type:other", "result:fail", "result:goal", "result:own_goal",
    "result:shot_no_goal", "result:offside"],

  /* The 20-feature vector for one converted action (VaepModel.convert
     output shape) and its predecessor in the same match. */
  features(a, prev) {
    const x = new Array(20).fill(0);
    x[0] = 1;
    x[1] = (a.endX - 60) / 60;
    x[2] = 1 - Math.abs(a.endY - 40) / 40;
    x[3] = a.setPiece ? 1 : 0;
    x[4] = a.underPressure ? 1 : 0;
    x[5] = prev && prev.team === a.team && prev.period === a.period
      ? (prev.endX - 60) / 60 : 0;
    const ti = this.TYPES.indexOf(a.type);
    if (ti >= 0) x[6 + ti] = 1;
    const ri = this.RESULTS.indexOf(a.result);
    if (ri >= 0) x[15 + ri] = 1;
    return x;
  },

  /* Shipped fitted coefficients as a feature vector (the prior centre). */
  shippedVector(head) {
    const c = head === "concede" ? VaepModel.CONCEDE : VaepModel.SCORE;
    const v = new Array(20).fill(0);
    v[0] = c.intercept; v[1] = c.endX; v[2] = c.centrality;
    v[3] = c.setPiece; v[4] = c.underPressure; v[5] = c.prevSameTeamEndX;
    this.TYPES.forEach((t, i) => { v[6 + i] = c.type[t] || 0; });
    this.RESULTS.forEach((r, i) => { v[15 + i] = c.result[r] || 0; });
    return v;
  },

  /* 20-vector -> VaepModel coef object shape (for value({coef})). */
  vectorToCoef(beta) {
    const coef = { intercept: beta[0], endX: beta[1], centrality: beta[2],
      setPiece: beta[3], underPressure: beta[4], prevSameTeamEndX: beta[5],
      type: { pass: 0 }, result: { success: 0 } };
    this.TYPES.forEach((t, i) => { coef.type[t] = beta[6 + i]; });
    this.RESULTS.forEach((r, i) => { coef.result[r] = beta[15 + i]; });
    return coef;
  },

  /* Score/concede labels per action: a goal for/against the acting team
     in actions i..i+K-1 of the same period (inclusive window). An own
     goal by the acting team is a concede; by the opponent, a score. */
  labels(actions) {
    const score = new Array(actions.length).fill(0);
    const concede = new Array(actions.length).fill(0);
    for (let i = 0; i < actions.length; i++) {
      const a = actions[i];
      for (let j = i; j < Math.min(actions.length, i + VaepModel.K_ACTIONS); j++) {
        const n = actions[j];
        if (n.period !== a.period) break;
        if (n.result === "goal") {
          if (n.team === a.team) score[i] = 1; else concede[i] = 1;
        } else if (n.result === "own_goal") {
          if (n.team === a.team) concede[i] = 1; else score[i] = 1;
        }
      }
    }
    return { score, concede };
  },

  _sigmoid(z) { return 1 / (1 + Math.exp(-z)); },
  _dot(x, b) { let s = 0; for (let i = 0; i < x.length; i++) s += x[i] * b[i]; return s; },

  /* Solve A d = g (Gaussian elimination with partial pivoting). */
  _solve(A, g) {
    const n = g.length;
    const M = A.map((row, i) => [...row, g[i]]);
    for (let col = 0; col < n; col++) {
      let piv = col;
      for (let r = col + 1; r < n; r++) {
        if (Math.abs(M[r][col]) > Math.abs(M[piv][col])) piv = r;
      }
      [M[col], M[piv]] = [M[piv], M[col]];
      const d = M[col][col];
      for (let r = 0; r < n; r++) {
        if (r === col || M[r][col] === 0) continue;
        const f = M[r][col] / d;
        for (let c = col; c <= n; c++) M[r][c] -= f * M[col][c];
      }
    }
    return M.map((row, i) => row[n] / row[i]);
  },

  /* Inverse diagonal of a symmetric positive-definite matrix. */
  _invDiag(A) {
    const n = A.length;
    const out = new Array(n).fill(0);
    for (let k = 0; k < n; k++) {
      const e = new Array(n).fill(0); e[k] = 1;
      out[k] = this._solve(A, e)[k];
    }
    return out;
  },

  /* Penalised logistic fit for one head. result:goal / result:own_goal
     (indices 16/17) are definitional — the inclusive label window makes
     them deterministic — so they enter as a fixed offset, not
     fitted coefficients (fitting them would separate to infinity).
     Returns {beta, se} as full 20-vectors (se 0 for the fixed pair). */
  fitHead(X, y, prior) {
    const fixed = [16, 17];
    const free = prior.map((_, i) => i).filter((i) => !fixed.includes(i));
    const offset = X.map((row) =>
      fixed.reduce((s, i) => s + row[i] * prior[i], 0));
    const Xr = X.map((row) => free.map((i) => row[i]));
    const priorR = free.map((i) => prior[i]);
    const precision = free.map((i) => (i === 0 ? 0.25 : 1.0));
    const n = free.length;
    let beta = [...priorR];
    let H = null;
    // Penalised log-likelihood; Newton steps are backtracked against it
    // (from a prior intercept whose p can sit far from typical label
    // rates, a full Newton step overshoots and diverges).
    const objective = (b) => {
      let ll = 0;
      for (let r = 0; r < Xr.length; r++) {
        const z = offset[r] + this._dot(Xr[r], b);
        // y*z - softplus(z), with softplus computed stably.
        ll += y[r] * z - Math.log1p(Math.exp(-Math.abs(z)))
          - Math.max(z, 0);
      }
      for (let i = 0; i < n; i++) {
        ll -= 0.5 * precision[i] * (b[i] - priorR[i]) * (b[i] - priorR[i]);
      }
      return ll;
    };
    for (let iter = 0; iter < 50; iter++) {
      const g = new Array(n).fill(0);
      H = Array.from({ length: n }, () => new Array(n).fill(0));
      for (let r = 0; r < Xr.length; r++) {
        const p = this._sigmoid(offset[r] + this._dot(Xr[r], beta));
        const w = Math.max(1e-9, p * (1 - p));
        const resid = y[r] - p;
        for (let i = 0; i < n; i++) {
          if (Xr[r][i] === 0) continue;
          g[i] += Xr[r][i] * resid;
          for (let j = i; j < n; j++) H[i][j] += Xr[r][i] * Xr[r][j] * w;
        }
      }
      for (let i = 0; i < n; i++) {
        for (let j = 0; j < i; j++) H[i][j] = H[j][i];
        H[i][i] += precision[i];
        g[i] -= precision[i] * (beta[i] - priorR[i]);
      }
      const step = this._solve(H, g);
      const before = objective(beta);
      let scale = 1;
      let next = beta.map((b, i) => b + step[i]);
      while (scale > 1e-6 && objective(next) < before) {
        scale /= 2;
        next = beta.map((b, i) => b + scale * step[i]);
      }
      let maxStep = 0;
      for (let i = 0; i < n; i++) {
        maxStep = Math.max(maxStep, Math.abs(next[i] - beta[i]));
      }
      beta = next;
      if (maxStep < 1e-9) break;
    }
    const diag = this._invDiag(H);
    const fullBeta = [...prior];
    const fullSe = new Array(prior.length).fill(0);
    free.forEach((idx, i) => {
      fullBeta[idx] = beta[i];
      fullSe[idx] = Math.sqrt(Math.max(0, diag[i]));
    });
    return { beta: fullBeta, se: fullSe };
  },

  /* Mean log-loss + Brier of a coefficient vector on labelled rows. */
  _metrics(X, y, beta) {
    let ll = 0, br = 0;
    for (let r = 0; r < X.length; r++) {
      const p = Math.min(1 - 1e-12, Math.max(1e-12,
        this._sigmoid(this._dot(X[r], beta))));
      ll += -(y[r] * Math.log(p) + (1 - y[r]) * Math.log(1 - p));
      br += (p - y[r]) * (p - y[r]);
    }
    return { logLoss: X.length ? ll / X.length : NaN,
             brier: X.length ? br / X.length : NaN };
  },

  /* Rows for one match: converted actions -> X, score, concede. */
  _rows(actions) {
    const X = actions.map((a, i) => this.features(a, i > 0 ? actions[i - 1] : null));
    const lab = this.labels(actions);
    return { X, score: lab.score, concede: lab.concede };
  },

  /* Fit on a pool of matches: [{events}] (unified event format) or
     [{actions}] (pre-converted). Holdout: deterministic stratified
     match-level split (ranked by score-label count, content-hash ties,
     every 3rd held out) — import order cannot change the verdict.
     Returns the adoption verdict with counts either way. */
  /* Stratified holdout flags, identical rule to VaepFitting.java. */
  _stratifiedHoldout(pool) {
    const n = pool.length;
    const flags = new Array(n).fill(false);
    if (n < 3) return flags;
    const stratum = pool.map((actions) =>
      this.labels(actions).score.reduce((s, v) => s + v, 0));
    const hash = pool.map((actions) => {
      let h = 0xcbf29ce484222325n;
      const text = actions.map((a) => a.team + "|" + a.type + "|"
        + a.result + "|" + Math.round(a.endX) + ";").join("");
      for (let i = 0; i < text.length; i++) {
        h ^= BigInt(text.charCodeAt(i));
        h = (h * 0x100000001b3n) & 0xffffffffffffffffn;
      }
      return h;
    });
    const order = pool.map((_, i) => i).sort((a, b) =>
      stratum[b] - stratum[a]
      || (hash[a] < hash[b] ? -1 : hash[a] > hash[b] ? 1 : a - b));
    order.forEach((idx, rank) => { if (rank % 3 === 2) flags[idx] = true; });
    return flags;
  },

  fit(matches) {
    const pool = (Array.isArray(matches) ? matches : [])
      .map((m) => (m && m.actions ? m.actions
        : VaepModel.convert(m ? m.events : []).actions))
      .filter((a) => a.length > 0);
    const counts = {
      matches: pool.length,
      actions: pool.reduce((s, a) => s + a.length, 0),
      trainMatches: 0, holdoutMatches: 0,
      trainScoreLabels: 0, trainConcedeLabels: 0, holdoutScoreLabels: 0,
    };
    const refuse = (why) => ({ adopted: false, counts, reason: why,
      reading: "VAEP coefficients stay " + VaepModel.LABEL_EN + ": " + why });
    if (counts.matches < this.MIN_MATCHES || counts.actions < this.MIN_ACTIONS) {
      return refuse(counts.matches + " pooled matches / " + counts.actions
        + " actions (need " + this.MIN_MATCHES + " matches and "
        + this.MIN_ACTIONS + " actions). One match — including the bundled "
        + "sample — cannot fit 20 coefficients; import more event matches.");
    }
    const train = [], holdout = [];
    const heldOut = this._stratifiedHoldout(pool);
    pool.forEach((a, i) => (heldOut[i] ? holdout : train).push(a));
    counts.trainMatches = train.length;
    counts.holdoutMatches = holdout.length;
    const join = (list) => {
      const X = [], score = [], concede = [];
      for (const actions of list) {
        const r = this._rows(actions);
        X.push(...r.X); score.push(...r.score); concede.push(...r.concede);
      }
      return { X, score, concede };
    };
    const tr = join(train), ho = join(holdout);
    counts.trainScoreLabels = tr.score.reduce((s, v) => s + v, 0);
    counts.trainConcedeLabels = tr.concede.reduce((s, v) => s + v, 0);
    counts.holdoutScoreLabels = ho.score.reduce((s, v) => s + v, 0);
    if (counts.trainScoreLabels < this.MIN_TRAIN_SCORE_LABELS
        || counts.trainConcedeLabels < this.MIN_TRAIN_CONCEDE_LABELS
        || counts.holdoutMatches < this.MIN_HOLDOUT_MATCHES
        || counts.holdoutScoreLabels < this.MIN_HOLDOUT_SCORE_LABELS) {
      return refuse("train labels score " + counts.trainScoreLabels
        + " / concede " + counts.trainConcedeLabels + ", holdout "
        + counts.holdoutMatches + " matches / " + counts.holdoutScoreLabels
        + " score labels (need " + this.MIN_TRAIN_SCORE_LABELS + "/"
        + this.MIN_TRAIN_CONCEDE_LABELS + " train, "
        + this.MIN_HOLDOUT_MATCHES + " holdout matches, "
        + this.MIN_HOLDOUT_SCORE_LABELS + " holdout score labels).");
    }
    const priorScore = this.shippedVector("score");
    const priorConcede = this.shippedVector("concede");
    const fitScore = this.fitHead(tr.X, tr.score, priorScore);
    const fitConcede = this.fitHead(tr.X, tr.concede, priorConcede);
    const holdoutMetrics = {
      shippedLogLoss: this._metrics(ho.X, ho.score, priorScore).logLoss
        + this._metrics(ho.X, ho.concede, priorConcede).logLoss,
      fittedLogLoss: this._metrics(ho.X, ho.score, fitScore.beta).logLoss
        + this._metrics(ho.X, ho.concede, fitConcede.beta).logLoss,
      shippedBrier: this._metrics(ho.X, ho.score, priorScore).brier
        + this._metrics(ho.X, ho.concede, priorConcede).brier,
      fittedBrier: this._metrics(ho.X, ho.score, fitScore.beta).brier
        + this._metrics(ho.X, ho.concede, fitConcede.beta).brier,
    };
    if (!(holdoutMetrics.fittedLogLoss < holdoutMetrics.shippedLogLoss)) {
      return { adopted: false, counts, holdout: holdoutMetrics,
        reason: "refit did not beat the shipped fitted model on held-out matches",
        reading: "VAEP coefficients stay " + VaepModel.LABEL_EN
          + ": fitted on " + counts.trainMatches + " matches, holdout ("
          + counts.holdoutMatches + " matches) log-loss refit "
          + holdoutMetrics.fittedLogLoss.toFixed(4) + " vs shipped "
          + holdoutMetrics.shippedLogLoss.toFixed(4)
          + " — no improvement, so the shipped coefficients stay." };
    }
    // Adopted: refit on the full pool; holdout numbers describe the
    // procedure that earned adoption, not these exact coefficients.
    const all = join(pool);
    const fullScore = this.fitHead(all.X, all.score, priorScore);
    const fullConcede = this.fitHead(all.X, all.concede, priorConcede);
    const endX = fullScore.beta[1], endXSe = fullScore.se[1];
    return {
      adopted: true, counts, holdout: holdoutMetrics,
      coef: { score: fullScore.beta, concede: fullConcede.beta },
      se: { score: fullScore.se, concede: fullConcede.se },
      reading: "VAEP coefficients FITTED on-device on " + counts.matches
        + " pooled imported matches (" + counts.actions + " actions, prior "
        + "centred on the shipped StatsBomb-fitted values). Adoption earned "
        + "on held-out matches: log-loss refit "
        + holdoutMetrics.fittedLogLoss.toFixed(4)
        + " vs shipped " + holdoutMetrics.shippedLogLoss.toFixed(4)
        + ", Brier " + holdoutMetrics.fittedBrier.toFixed(4) + " vs "
        + holdoutMetrics.shippedBrier.toFixed(4) + " (" + counts.holdoutMatches
        + " holdout matches). Score-head endX coefficient "
        + endX.toFixed(2) + " (approx 95% interval "
        + (endX - 1.96 * endXSe).toFixed(2) + " to "
        + (endX + 1.96 * endXSe).toFixed(2)
        + "). Fitted on this device's pool only — not a professional "
        + "calibration, not tracking data.",
    };
  },
};

if (typeof module !== "undefined" && module.exports) {
  module.exports = { VaepFitting };
}
