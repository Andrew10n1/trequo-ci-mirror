package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

/**
 * VAEP coefficient fitting (solve-partials data lane, 22 Dec 2026). JS
 * mirror: js/vaep-fitting.js — identical features, prior, gates and
 * formulas; shared known-answer tests must agree.
 *
 * <p>{@link VaepModel}'s shipped coefficients are FITTED on StatsBomb
 * open data, 422 matches / 7 groups (pooled refit 23 Dec 2026,
 * leave-one-group-out grouped holdout;
 * docs/vaep-transfer-validation-2026-12-23.md; first fitted vector was
 * WC 2018 only, 22 Dec 2026) using this very pipeline. This class is also the on-device refit path:
 * it can replace the shipped coefficients with ones fitted on the
 * owner's imported pool — only when the pool clears stated floors AND
 * the refit beats the SHIPPED model on held-out matches (match-level
 * split, never action-level: actions from one match are not
 * independent).
 *
 * <p>Method: two L2-penalised logistic regressions (score / concede
 * within the next K=10 actions, window INCLUSIVE of the current action
 * so a goal action's label is 1, matching the goal coefficient's
 * meaning), features exactly the VaepModel logit terms (20: intercept,
 * endX, centrality, setPiece, underPressure, prevSameTeamEndX, 9 type
 * dummies with pass as reference, 5 result dummies with success as
 * reference). The Gaussian prior is centred on the SHIPPED fitted
 * coefficients (sd 2 intercept, sd 1 slopes), so thin data shrinks back
 * to shipped. result:goal / result:own_goal are definitional under the
 * inclusive window and enter as a fixed offset, never fitted (fitting
 * them would separate to infinity). Newton/IRLS with backtracking,
 * deterministic. Coefficient intervals are Laplace approximations from
 * the penalised Hessian inverse, labelled approx.
 *
 * <p>Adoption gate (refusals carry counts): at least 6 pooled matches,
 * 10,000 converted actions, train at least 50 score-labels and 20
 * concede-labels, holdout at least 2 matches and 10 score-labels, and
 * refit holdout log-loss (both heads, per action) strictly below the
 * SHIPPED model's. Adopted coefficients are refit on the full pool; the
 * holdout numbers describe the procedure, stated as such. Below the
 * gate the shipped coefficients stay and surfaces keep their label.
 *
 * <p>Bundled-data proof: the shipped StatsBomb sample is 78 trimmed
 * events of ONE match and the action-values file 1,707 actions of the
 * same match with 6 goals — far under the floors, so this pipeline
 * refuses on bundled data with counts; the shipped coefficients were
 * instead fitted off-device on the 422-match / 7-group StatsBomb
 * open-data corpus (derived coefficients only in repo, raw data not
 * redistributed). StatsBomb Open Data is personal
 * research only (Public Data User Agreement, attribution required);
 * coefficients fitted on-device from the imported pool stay on-device.
 * Pure Java, no Android classes.
 */
final class VaepFitting {

    static final int MIN_MATCHES = 6;
    static final int MIN_ACTIONS = 10000;
    static final int MIN_TRAIN_SCORE_LABELS = 50;
    static final int MIN_TRAIN_CONCEDE_LABELS = 20;
    static final int MIN_HOLDOUT_MATCHES = 2;
    static final int MIN_HOLDOUT_SCORE_LABELS = 10;
    static final int FEATURES = 20;

    private VaepFitting() {
    }

    /** Adoption verdict with counts either way. */
    static final class Result {
        final boolean adopted;
        final int matches;
        final int actions;
        final int trainMatches;
        final int holdoutMatches;
        final int trainScoreLabels;
        final int trainConcedeLabels;
        final int holdoutScoreLabels;
        final double shippedLogLoss;
        final double fittedLogLoss;
        final double shippedBrier;
        final double fittedBrier;
        /** Full-pool fitted vectors (20) when adopted, else null. */
        final double[] scoreCoef;
        final double[] concedeCoef;
        final double[] scoreSe;
        final double[] concedeSe;
        final String reading;
        /** German rendering of {@link #reading}; same counts and gates. */
        final String readingDe;
        /** Duplicate pool matches dropped before fitting (fit wrapper). */
        final int duplicatesDropped;
        /** Truncated pool matches excluded before fitting (fit wrapper). */
        final int truncatedExcluded;

        String reading(boolean german) {
            return german ? readingDe : reading;
        }

        Result(boolean adopted, int matches, int actions, int trainMatches,
               int holdoutMatches, int trainScoreLabels,
               int trainConcedeLabels, int holdoutScoreLabels,
               double shippedLogLoss, double fittedLogLoss,
               double shippedBrier, double fittedBrier,
               double[] scoreCoef, double[] concedeCoef,
               double[] scoreSe, double[] concedeSe, String reading) {
            this(adopted, matches, actions, trainMatches, holdoutMatches,
                    trainScoreLabels, trainConcedeLabels, holdoutScoreLabels,
                    shippedLogLoss, fittedLogLoss, shippedBrier, fittedBrier,
                    scoreCoef, concedeCoef, scoreSe, concedeSe, reading,
                    reading, 0, 0);
        }

        Result(boolean adopted, int matches, int actions, int trainMatches,
               int holdoutMatches, int trainScoreLabels,
               int trainConcedeLabels, int holdoutScoreLabels,
               double shippedLogLoss, double fittedLogLoss,
               double shippedBrier, double fittedBrier,
               double[] scoreCoef, double[] concedeCoef,
               double[] scoreSe, double[] concedeSe, String reading,
               String readingDe, int duplicatesDropped,
               int truncatedExcluded) {
            this.adopted = adopted;
            this.matches = matches;
            this.actions = actions;
            this.trainMatches = trainMatches;
            this.holdoutMatches = holdoutMatches;
            this.trainScoreLabels = trainScoreLabels;
            this.trainConcedeLabels = trainConcedeLabels;
            this.holdoutScoreLabels = holdoutScoreLabels;
            this.shippedLogLoss = shippedLogLoss;
            this.fittedLogLoss = fittedLogLoss;
            this.shippedBrier = shippedBrier;
            this.fittedBrier = fittedBrier;
            this.scoreCoef = scoreCoef;
            this.concedeCoef = concedeCoef;
            this.scoreSe = scoreSe;
            this.concedeSe = concedeSe;
            this.reading = reading;
            this.readingDe = readingDe;
            this.duplicatesDropped = duplicatesDropped;
            this.truncatedExcluded = truncatedExcluded;
        }

        /** Copy with pool-hygiene counts appended to both readings. */
        Result withPoolCounts(int duplicates, int truncated) {
            if (duplicates == 0 && truncated == 0) return this;
            return new Result(adopted, matches, actions, trainMatches,
                    holdoutMatches, trainScoreLabels, trainConcedeLabels,
                    holdoutScoreLabels, shippedLogLoss, fittedLogLoss,
                    shippedBrier, fittedBrier, scoreCoef, concedeCoef,
                    scoreSe, concedeSe,
                    reading + " Pool: " + duplicates
                            + " duplicate matches dropped, " + truncated
                            + " truncated excluded.",
                    readingDe + " Pool: doppelte Spiele verworfen "
                            + duplicates + ", abgeschnittene ausgeschlossen "
                            + truncated + ".",
                    duplicates, truncated);
        }
    }

    /** The 20-feature vector for one converted action and its predecessor. */
    static double[] features(VaepModel.Action a, VaepModel.Action prev) {
        double[] x = new double[FEATURES];
        x[0] = 1;
        x[1] = (a.endX - 60) / 60;
        x[2] = 1 - Math.abs(a.endY - 40) / 40;
        x[3] = a.setPiece ? 1 : 0;
        x[4] = a.underPressure ? 1 : 0;
        x[5] = prev != null && prev.team.equals(a.team)
                && prev.period == a.period ? (prev.endX - 60) / 60 : 0;
        int ti = typeIndex(a.type);
        if (ti >= 0) x[6 + ti] = 1;
        int ri = resultIndex(a.result);
        if (ri >= 0) x[15 + ri] = 1;
        return x;
    }

    private static int typeIndex(VaepModel.Type t) {
        switch (t) {
            case CARRY: return 0;
            case DRIBBLE: return 1;
            case SHOT: return 2;
            case DEFENSIVE: return 3;
            case CLEARANCE: return 4;
            case FOUL: return 5;
            case FOUL_WON: return 6;
            case GOALKEEPER: return 7;
            case OTHER: return 8;
            default: return -1; // PASS is the reference level
        }
    }

    private static int resultIndex(VaepModel.Result r) {
        switch (r) {
            case FAIL: return 0;
            case GOAL: return 1;
            case OWN_GOAL: return 2;
            case SHOT_NO_GOAL: return 3;
            case OFFSIDE: return 4;
            default: return -1; // SUCCESS is the reference level
        }
    }

    /** Shipped fitted coefficients as a feature vector (prior centre). */
    static double[] shippedVector(boolean score) {
        double[] v = new double[FEATURES];
        v[0] = score ? -6.4403 : -8.6912;
        v[1] = score ? 3.0210 : -1.9450;
        v[2] = score ? 1.9192 : 1.4924;
        v[3] = score ? -0.1894 : 0.0936;
        v[4] = score ? -0.0696 : 0.2554;
        v[5] = score ? -0.2447 : -0.6406;
        VaepModel.Type[] types = {VaepModel.Type.CARRY, VaepModel.Type.DRIBBLE,
                VaepModel.Type.SHOT, VaepModel.Type.DEFENSIVE,
                VaepModel.Type.CLEARANCE, VaepModel.Type.FOUL,
                VaepModel.Type.FOUL_WON, VaepModel.Type.GOALKEEPER,
                VaepModel.Type.OTHER};
        for (int i = 0; i < types.length; i++) {
            v[6 + i] = VaepModel.typeCoef(score, types[i]);
        }
        VaepModel.Result[] results = {VaepModel.Result.FAIL,
                VaepModel.Result.GOAL, VaepModel.Result.OWN_GOAL,
                VaepModel.Result.SHOT_NO_GOAL, VaepModel.Result.OFFSIDE};
        for (int i = 0; i < results.length; i++) {
            v[15 + i] = VaepModel.resultCoef(score, results[i]);
        }
        return v;
    }

    /** Score/concede labels: goal for/against in actions i..i+K-1, same period. */
    static int[][] labels(List<VaepModel.Action> actions) {
        int n = actions.size();
        int[] score = new int[n];
        int[] concede = new int[n];
        for (int i = 0; i < n; i++) {
            VaepModel.Action a = actions.get(i);
            for (int j = i; j < Math.min(n, i + VaepModel.K_ACTIONS); j++) {
                VaepModel.Action next = actions.get(j);
                if (next.period != a.period) break;
                if (next.result == VaepModel.Result.GOAL) {
                    if (next.team.equals(a.team)) score[i] = 1;
                    else concede[i] = 1;
                } else if (next.result == VaepModel.Result.OWN_GOAL) {
                    if (next.team.equals(a.team)) concede[i] = 1;
                    else score[i] = 1;
                }
            }
        }
        return new int[][]{score, concede};
    }

    private static double sigmoid(double z) {
        return 1.0 / (1.0 + Math.exp(-z));
    }

    private static double dot(double[] x, double[] b) {
        double s = 0;
        for (int i = 0; i < x.length; i++) s += x[i] * b[i];
        return s;
    }

    /** Solve A d = g (Gaussian elimination with partial pivoting). */
    static double[] solve(double[][] a, double[] g) {
        int n = g.length;
        double[][] m = new double[n][n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(a[i], 0, m[i], 0, n);
            m[i][n] = g[i];
        }
        for (int col = 0; col < n; col++) {
            int piv = col;
            for (int r = col + 1; r < n; r++) {
                if (Math.abs(m[r][col]) > Math.abs(m[piv][col])) piv = r;
            }
            double[] tmp = m[col];
            m[col] = m[piv];
            m[piv] = tmp;
            double d = m[col][col];
            for (int r = 0; r < n; r++) {
                if (r == col || m[r][col] == 0) continue;
                double f = m[r][col] / d;
                for (int c = col; c <= n; c++) m[r][c] -= f * m[col][c];
            }
        }
        double[] out = new double[n];
        for (int i = 0; i < n; i++) out[i] = m[i][n] / m[i][i];
        return out;
    }

    private static double[] invDiag(double[][] a) {
        int n = a.length;
        double[] out = new double[n];
        for (int k = 0; k < n; k++) {
            double[] e = new double[n];
            e[k] = 1;
            out[k] = solve(a, e)[k];
        }
        return out;
    }

    /**
     * Penalised logistic fit for one head. Indices 16/17 (goal/own-goal)
     * enter as a fixed definitional offset. Returns {beta, se} full vectors.
     */
    static double[][] fitHead(List<double[]> x, int[] y, double[] prior) {
        int[] free = new int[FEATURES - 2];
        int fi = 0;
        for (int i = 0; i < FEATURES; i++) {
            if (i != 16 && i != 17) free[fi++] = i;
        }
        int n = free.length;
        double[] offset = new double[x.size()];
        List<double[]> xr = new ArrayList<>(x.size());
        for (int r = 0; r < x.size(); r++) {
            offset[r] = x.get(r)[16] * prior[16] + x.get(r)[17] * prior[17];
            double[] row = new double[n];
            for (int i = 0; i < n; i++) row[i] = x.get(r)[free[i]];
            xr.add(row);
        }
        double[] priorR = new double[n];
        double[] precision = new double[n];
        for (int i = 0; i < n; i++) {
            priorR[i] = prior[free[i]];
            precision[i] = free[i] == 0 ? 0.25 : 1.0;
        }
        double[] beta = priorR.clone();
        double[][] h = null;
        for (int iter = 0; iter < 50; iter++) {
            double[] g = new double[n];
            h = new double[n][n];
            for (int r = 0; r < xr.size(); r++) {
                double p = sigmoid(offset[r] + dot(xr.get(r), beta));
                double w = Math.max(1e-9, p * (1 - p));
                double resid = y[r] - p;
                for (int i = 0; i < n; i++) {
                    if (xr.get(r)[i] == 0) continue;
                    g[i] += xr.get(r)[i] * resid;
                    for (int j = i; j < n; j++) {
                        h[i][j] += xr.get(r)[i] * xr.get(r)[j] * w;
                    }
                }
            }
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < i; j++) h[i][j] = h[j][i];
                h[i][i] += precision[i];
                g[i] -= precision[i] * (beta[i] - priorR[i]);
            }
            double[] step = solve(h, g);
            double before = objective(xr, y, offset, beta, priorR, precision);
            double scale = 1;
            double[] next = new double[n];
            for (int i = 0; i < n; i++) next[i] = beta[i] + step[i];
            while (scale > 1e-6
                    && objective(xr, y, offset, next, priorR, precision) < before) {
                scale /= 2;
                for (int i = 0; i < n; i++) next[i] = beta[i] + scale * step[i];
            }
            double maxStep = 0;
            for (int i = 0; i < n; i++) {
                maxStep = Math.max(maxStep, Math.abs(next[i] - beta[i]));
            }
            beta = next;
            if (maxStep < 1e-9) break;
        }
        double[] diag = invDiag(h);
        double[] fullBeta = prior.clone();
        double[] fullSe = new double[FEATURES];
        for (int i = 0; i < n; i++) {
            fullBeta[free[i]] = beta[i];
            fullSe[free[i]] = Math.sqrt(Math.max(0, diag[i]));
        }
        return new double[][]{fullBeta, fullSe};
    }

    /** Penalised log-likelihood (backtracking target). */
    private static double objective(List<double[]> xr, int[] y, double[] offset,
                                    double[] beta, double[] priorR,
                                    double[] precision) {
        double ll = 0;
        for (int r = 0; r < xr.size(); r++) {
            double z = offset[r] + dot(xr.get(r), beta);
            ll += y[r] * z - Math.log1p(Math.exp(-Math.abs(z)))
                    - Math.max(z, 0);
        }
        for (int i = 0; i < beta.length; i++) {
            ll -= 0.5 * precision[i] * (beta[i] - priorR[i]) * (beta[i] - priorR[i]);
        }
        return ll;
    }

    /** {mean log-loss, mean Brier} of a coefficient vector on labelled rows. */
    private static double[] metrics(List<double[]> x, int[] y, double[] beta) {
        double ll = 0;
        double br = 0;
        for (int r = 0; r < x.size(); r++) {
            double p = Math.min(1 - 1e-12,
                    Math.max(1e-12, sigmoid(dot(x.get(r), beta))));
            ll += -(y[r] * Math.log(p) + (1 - y[r]) * Math.log(1 - p));
            br += (p - y[r]) * (p - y[r]);
        }
        return new double[]{x.isEmpty() ? Double.NaN : ll / x.size(),
                x.isEmpty() ? Double.NaN : br / x.size()};
    }

    private static final class Rows {
        final List<double[]> x = new ArrayList<>();
        final List<Integer> score = new ArrayList<>();
        final List<Integer> concede = new ArrayList<>();

        int[] scoreArray() {
            int[] out = new int[score.size()];
            for (int i = 0; i < out.length; i++) out[i] = score.get(i);
            return out;
        }

        int[] concedeArray() {
            int[] out = new int[concede.size()];
            for (int i = 0; i < out.length; i++) out[i] = concede.get(i);
            return out;
        }
    }

    private static Rows join(List<List<VaepModel.Action>> matches) {
        Rows rows = new Rows();
        for (List<VaepModel.Action> actions : matches) {
            int[][] lab = labels(actions);
            for (int i = 0; i < actions.size(); i++) {
                rows.x.add(features(actions.get(i),
                        i > 0 ? actions.get(i - 1) : null));
                rows.score.add(lab[0][i]);
                rows.concede.add(lab[1][i]);
            }
        }
        return rows;
    }

    private static int sum(int[] values) {
        int s = 0;
        for (int v : values) s += v;
        return s;
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.4f", v);
    }

    private static String fmtDe(double v) {
        return fmt(v).replace('.', ',');
    }

    private static Result refuse(int matches, int actions, int trainMatches,
                                 int holdoutMatches, int trainScore,
                                 int trainConcede, int holdoutScore,
                                 double shippedLl, double fittedLl,
                                 double shippedBr, double fittedBr, String why) {
        return refuse(matches, actions, trainMatches, holdoutMatches,
                trainScore, trainConcede, holdoutScore, shippedLl, fittedLl,
                shippedBr, fittedBr, why, why);
    }

    private static Result refuse(int matches, int actions, int trainMatches,
                                 int holdoutMatches, int trainScore,
                                 int trainConcede, int holdoutScore,
                                 double shippedLl, double fittedLl,
                                 double shippedBr, double fittedBr,
                                 String why, String whyDe) {
        return new Result(false, matches, actions, trainMatches, holdoutMatches,
                trainScore, trainConcede, holdoutScore, shippedLl, fittedLl,
                shippedBr, fittedBr, null, null, null, null,
                "VAEP coefficients stay " + VaepModel.LABEL_EN + ": " + why,
                "VAEP-Koeffizienten bleiben " + VaepModel.LABEL_DE + ": "
                        + whyDe,
                0, 0);
    }

    /**
     * Fit on the pooled imported matches (truncated samples excluded:
     * their action sequence is not contiguous). Holdout: Lane C
     * deterministic stratified match-level split (HoldoutSplit) —
     * import order can no longer change the adoption verdict.
     */
    static Result fit(List<StatsBombStore.Match> matches) {
        List<List<VaepModel.Action>> pool = new ArrayList<>();
        int duplicatesDropped = 0;
        int truncatedExcluded = 0;
        Set<Long> seenIds = new HashSet<>();
        Set<Long> seenContent = new HashSet<>();
        if (matches != null) {
            for (StatsBombStore.Match m : matches) {
                if (m == null || m.events == null || m.events.isEmpty()) continue;
                if (m.truncated) { truncatedExcluded++; continue; }
                List<VaepModel.Action> actions = VaepModel.convert(m.events).actions;
                if (actions.isEmpty()) continue;
                // Same match twice (stored pool + current match under a
                // second object) is not a second match toward the
                // 6-match fitting floor.
                if ((m.id != 0 && !seenIds.add(m.id))
                        || !seenContent.add(
                                VaepModel.contentFingerprint(actions))) {
                    duplicatesDropped++;
                    continue;
                }
                pool.add(actions);
            }
        }
        return fitActions(pool).withPoolCounts(duplicatesDropped,
                truncatedExcluded);
    }

    /**
     * Stratified holdout flags: matches ranked by score-label count
     * (ties by content hash), every 3rd held out. Pool-order
     * independent; JS mirror implements the identical rule.
     */
    static boolean[] stratifiedHoldout(List<List<VaepModel.Action>> pool) {
        int n = pool == null ? 0 : pool.size();
        double[] stratum = new double[n];
        long[] hashes = new long[n];
        for (int i = 0; i < n; i++) {
            int[][] lab = labels(pool.get(i));
            stratum[i] = sum(lab[0]);
            StringBuilder parts = new StringBuilder();
            for (VaepModel.Action a : pool.get(i)) {
                // Byte-identical to js/vaep-fitting.js _stratifiedHoldout.
                parts.append(a.team).append('|')
                        .append(a.type.name().toLowerCase(
                                java.util.Locale.ROOT)).append('|')
                        .append(a.result.name().toLowerCase(
                                java.util.Locale.ROOT)).append('|')
                        .append(Math.round(a.endX)).append(';');
            }
            hashes[i] = HoldoutSplit.fnvText(parts.toString());
        }
        return HoldoutSplit.stratified(stratum, hashes);
    }

    /** Fit on pre-converted per-match action lists (tests, JS parity). */
    static Result fitActions(List<List<VaepModel.Action>> pool) {
        int matchCount = pool == null ? 0 : pool.size();
        int actionCount = 0;
        if (pool != null) {
            for (List<VaepModel.Action> a : pool) actionCount += a.size();
        }
        if (matchCount < MIN_MATCHES || actionCount < MIN_ACTIONS) {
            return refuse(matchCount, actionCount, 0, 0, 0, 0, 0,
                    Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                    matchCount + " pooled matches / " + actionCount
                            + " actions (need " + MIN_MATCHES + " matches and "
                            + MIN_ACTIONS + " actions). One match — including "
                            + "the bundled sample — cannot fit 20 coefficients; "
                            + "import more event matches.",
                    matchCount + " gepoolte Spiele / " + actionCount
                            + " Aktionen (nötig: " + MIN_MATCHES + " Spiele und "
                            + MIN_ACTIONS + " Aktionen). Ein Spiel — auch die "
                            + "mitgelieferte Stichprobe — kann keine 20 "
                            + "Koeffizienten anpassen; mehr Ereignisspiele "
                            + "importieren.");
        }
        List<List<VaepModel.Action>> train = new ArrayList<>();
        List<List<VaepModel.Action>> holdout = new ArrayList<>();
        boolean[] heldOut = stratifiedHoldout(pool);
        for (int i = 0; i < pool.size(); i++) {
            (heldOut[i] ? holdout : train).add(pool.get(i));
        }
        Rows tr = join(train);
        Rows ho = join(holdout);
        int trainScore = sum(tr.scoreArray());
        int trainConcede = sum(tr.concedeArray());
        int holdoutScore = sum(ho.scoreArray());
        if (trainScore < MIN_TRAIN_SCORE_LABELS
                || trainConcede < MIN_TRAIN_CONCEDE_LABELS
                || holdout.size() < MIN_HOLDOUT_MATCHES
                || holdoutScore < MIN_HOLDOUT_SCORE_LABELS) {
            return refuse(matchCount, actionCount, train.size(), holdout.size(),
                    trainScore, trainConcede, holdoutScore,
                    Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                    "train labels score " + trainScore + " / concede "
                            + trainConcede + ", holdout " + holdout.size()
                            + " matches / " + holdoutScore + " score labels (need "
                            + MIN_TRAIN_SCORE_LABELS + "/" + MIN_TRAIN_CONCEDE_LABELS
                            + " train, " + MIN_HOLDOUT_MATCHES
                            + " holdout matches, " + MIN_HOLDOUT_SCORE_LABELS
                            + " holdout score labels).",
                    "Trainings-Labels Score " + trainScore + " / Concede "
                            + trainConcede + ", Holdout " + holdout.size()
                            + " Spiele / " + holdoutScore + " Score-Labels "
                            + "(nötig: " + MIN_TRAIN_SCORE_LABELS + "/"
                            + MIN_TRAIN_CONCEDE_LABELS + " Training, "
                            + MIN_HOLDOUT_MATCHES + " Holdout-Spiele, "
                            + MIN_HOLDOUT_SCORE_LABELS
                            + " Holdout-Score-Labels).");
        }
        double[] priorScore = shippedVector(true);
        double[] priorConcede = shippedVector(false);
        double[][] fitScore = fitHead(tr.x, tr.scoreArray(), priorScore);
        double[][] fitConcede = fitHead(tr.x, tr.concedeArray(), priorConcede);
        double shippedLl = metrics(ho.x, ho.scoreArray(), priorScore)[0]
                + metrics(ho.x, ho.concedeArray(), priorConcede)[0];
        double fittedLl = metrics(ho.x, ho.scoreArray(), fitScore[0])[0]
                + metrics(ho.x, ho.concedeArray(), fitConcede[0])[0];
        double shippedBr = metrics(ho.x, ho.scoreArray(), priorScore)[1]
                + metrics(ho.x, ho.concedeArray(), priorConcede)[1];
        double fittedBr = metrics(ho.x, ho.scoreArray(), fitScore[0])[1]
                + metrics(ho.x, ho.concedeArray(), fitConcede[0])[1];
        if (!(fittedLl < shippedLl)) {
            return refuse(matchCount, actionCount, train.size(), holdout.size(),
                    trainScore, trainConcede, holdoutScore,
                    shippedLl, fittedLl, shippedBr, fittedBr,
                    "fitted on " + train.size() + " matches, holdout ("
                            + holdout.size() + " matches) log-loss refit "
                            + fmt(fittedLl) + " vs shipped " + fmt(shippedLl)
                            + " — no improvement, so the shipped coefficients stay. "
                            + "The log-loss difference carries no interval, so "
                            + "a near tie either way is not a proven difference.",
                    "angepasst an " + train.size() + " Spielen, Holdout ("
                            + holdout.size() + " Spiele) Log-Loss Neuanpassung "
                            + fmtDe(fittedLl) + " gegen mitgeliefert "
                            + fmtDe(shippedLl)
                            + " — keine Verbesserung, also bleiben die "
                            + "mitgelieferten Koeffizienten. Die Log-Loss-"
                            + "Differenz trägt kein Intervall, also ist ein "
                            + "knappes Ergebnis in beide Richtungen kein "
                            + "bewiesener Unterschied.");
        }
        Rows all = join(pool);
        double[][] fullScore = fitHead(all.x, all.scoreArray(), priorScore);
        double[][] fullConcede = fitHead(all.x, all.concedeArray(), priorConcede);
        double endX = fullScore[0][1];
        double endXSe = fullScore[1][1];
        String reading = "VAEP coefficients FITTED on-device on " + matchCount
                + " pooled imported matches (" + actionCount
                + " actions, prior centred on the shipped StatsBomb-fitted "
                + "values). Adoption earned on held-out matches: log-loss "
                + "refit " + fmt(fittedLl)
                + " vs shipped " + fmt(shippedLl) + ", Brier " + fmt(fittedBr)
                + " vs " + fmt(shippedBr) + " (" + holdout.size()
                + " holdout matches, " + HoldoutSplit.METHOD_EN
                + "). Score-head endX coefficient "
                + String.format(Locale.ROOT, "%.2f", endX)
                + " (approx 95% interval "
                + String.format(Locale.ROOT, "%.2f", endX - 1.96 * endXSe)
                + " to "
                + String.format(Locale.ROOT, "%.2f", endX + 1.96 * endXSe)
                + "). Fitted on this device's pool only — not a professional "
                + "calibration, not tracking data. The " + MIN_MATCHES
                + "-match floor is a fitting minimum, not validation; "
                + "transfer needs grouped checks outside this pool "
                + "(VaepValidation). Uncertainty: the holdout log-loss "
                + "difference carries no interval and adoption needs only "
                + "a strict improvement, so a near-tie adoption is not a "
                + "proven improvement; the adopted coefficients are refit "
                + "on the full pool including the holdout matches, so the "
                + "holdout numbers describe the procedure, not the adopted "
                + "vector itself.";
        String readingDe = "VAEP-Koeffizienten AUF DEM GERÄT ANGEPASST an "
                + matchCount + " gepoolten importierten Spielen ("
                + actionCount + " Aktionen, Prior zentriert auf den "
                + "mitgelieferten, an StatsBomb-Open-Data angepassten "
                + "Werten). Übernahme an zurückgehaltenen Spielen verdient: "
                + "Log-Loss Neuanpassung " + fmtDe(fittedLl)
                + " gegen mitgeliefert " + fmtDe(shippedLl) + ", Brier "
                + fmtDe(fittedBr) + " gegen " + fmtDe(shippedBr) + " ("
                + holdout.size() + " Holdout-Spiele, " + HoldoutSplit.METHOD_DE
                + "). EndX-Koeffizient des Score-Kopfs "
                + String.format(Locale.ROOT, "%.2f", endX).replace('.', ',')
                + " (ungefähres 95%-Intervall "
                + String.format(Locale.ROOT, "%.2f", endX - 1.96 * endXSe)
                        .replace('.', ',')
                + " bis "
                + String.format(Locale.ROOT, "%.2f", endX + 1.96 * endXSe)
                        .replace('.', ',')
                + "). Nur an den Pool dieses Geräts angepasst — keine "
                + "Profi-Kalibrierung, keine Tracking-Daten. Die Grenze von "
                + MIN_MATCHES + " Spielen ist ein Anpassungsminimum, keine "
                + "Validierung; Transfer braucht gruppierte Prüfungen "
                + "außerhalb dieses Pools (VaepValidation). Unsicherheit: "
                + "Die Holdout-Log-Loss-Differenz trägt kein Intervall und "
                + "die Übernahme braucht nur eine strikte Verbesserung, also "
                + "ist eine knappe Übernahme keine bewiesene Verbesserung; "
                + "die übernommenen Koeffizienten werden am vollen Pool "
                + "inklusive der Holdout-Spiele neu angepasst, also "
                + "beschreiben die Holdout-Zahlen das Verfahren, nicht den "
                + "übernommenen Vektor selbst.";
        return new Result(true, matchCount, actionCount, train.size(),
                holdout.size(), trainScore, trainConcede, holdoutScore,
                shippedLl, fittedLl, shippedBr, fittedBr,
                fullScore[0], fullConcede[0], fullScore[1], fullConcede[1],
                reading, readingDe, 0, 0);
    }
}
