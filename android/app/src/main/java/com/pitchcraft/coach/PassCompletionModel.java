package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * xPass-style pass-completion model (Lane C data-10, 22 Dec 2026):
 * logistic completion probability from pass geometry and a pressure
 * proxy, fitted on the owner's imported pool when the pool earns it.
 *
 * <p>Honesty contract, identical in shape to {@link VaepFitting}:
 * coefficients start ASSUMED (hand-chosen, stated below) and are
 * replaced by FITTED ones only when the pool clears stated floors
 * AND the fitted model beats both the base completion rate and the
 * ASSUMED coefficients on held-out matches ({@link HoldoutSplit}
 * stratified match-level split). Below the gate the ASSUMED
 * coefficients stay and every reading carries the ASSUMED label —
 * the label always follows the coefficients actually used. This is
 * not StatsBomb xPass: no freeze frames, no receiver/defender
 * locations, pressure only where the event file recorded it
 * (missing pressure is its own feature, never silently "no
 * pressure"). Pure Java, no Android classes.
 */
final class PassCompletionModel {

    static final int MIN_MATCHES = 3;
    static final int MIN_PASSES = 1500;
    static final int MIN_INCOMPLETE = 100;
    static final int MIN_HOLDOUT_PASSES = 300;
    static final int MIN_HOLDOUT_INCOMPLETE = 20;
    /** Player/team line floor before an expected-vs-actual read. */
    static final int MIN_LINE_PASSES = 50;

    static final String[] FEATURES = {
            "intercept", "distance/30", "forwardDx/60", "lateralDy/40",
            "startX centred", "underPressure", "pressureMissing",
            "endCentrality"};

    /**
     * ASSUMED coefficients (hand-chosen teaching values, not fitted
     * to any dataset): a short central pass under no pressure sits
     * near 93% (logit 2.6); distance, forwardness, lateral travel,
     * height up the pitch and recorded pressure all lower it.
     */
    static final double[] ASSUMED = {
            2.6, -0.9, -0.4, -0.3, -0.3, -0.8, 0.0, 0.2};

    static final String LABEL_ASSUMED_EN = "ASSUMED / UNCALIBRATED";
    static final String LABEL_ASSUMED_DE = "ANGENOMMEN / UNKALIBRIERT";
    static final String LABEL_FITTED_EN = "FITTED on imported pool";
    static final String LABEL_FITTED_DE = "ANGEPASST auf importiertem Pool";

    private PassCompletionModel() {
    }

    /** One located pass reduced to features + outcome. */
    static final class PassRow {
        final double[] x;
        final int complete;
        final String player;
        final String team;

        PassRow(double[] x, int complete, String player, String team) {
            this.x = x;
            this.complete = complete;
            this.player = player == null ? "" : player;
            this.team = team == null ? "" : team;
        }
    }

    /** Feature vector, or null when the pass has no usable geometry. */
    static double[] features(StatsBombStore.Event e) {
        if (e == null || !e.hasLocation() || e.endX == null || e.endY == null) {
            return null;
        }
        double dx = e.endX - e.x;
        double dy = e.endY - e.y;
        double dist = Math.hypot(dx, dy);
        double[] x = new double[FEATURES.length];
        x[0] = 1.0;
        x[1] = dist / 30.0;
        x[2] = dx / 60.0;
        x[3] = Math.abs(dy) / 40.0;
        x[4] = (e.x - 60.0) / 60.0;
        x[5] = e.underPressure != null && e.underPressure ? 1.0 : 0.0;
        x[6] = e.underPressure == null ? 1.0 : 0.0;
        x[7] = 1.0 - Math.abs(e.endY - 40.0) / 40.0;
        return x;
    }

    static double probability(double[] coef, double[] x) {
        double z = 0;
        for (int i = 0; i < coef.length; i++) z += coef[i] * x[i];
        return 1.0 / (1.0 + Math.exp(-z));
    }

    /** Adoption verdict with counts either way. */
    static final class Result {
        final boolean fitted;
        /** Coefficients actually to use (fitted when adopted, else ASSUMED). */
        final double[] coefficients;
        final int matches;
        final int passes;
        final int incomplete;
        final int allPasses;
        final int pressureKnown;
        final int holdoutMatches;
        final int holdoutPasses;
        final double baseRateLogLoss;
        final double assumedLogLoss;
        final double fittedLogLoss;
        final String refusalEn;
        final String refusalDe;

        Result(boolean fitted, double[] coefficients, int matches, int passes,
               int incomplete, int allPasses, int pressureKnown,
               int holdoutMatches, int holdoutPasses, double baseRateLogLoss,
               double assumedLogLoss, double fittedLogLoss,
               String refusalEn, String refusalDe) {
            this.fitted = fitted;
            this.coefficients = coefficients.clone();
            this.matches = matches;
            this.passes = passes;
            this.incomplete = incomplete;
            this.allPasses = allPasses;
            this.pressureKnown = pressureKnown;
            this.holdoutMatches = holdoutMatches;
            this.holdoutPasses = holdoutPasses;
            this.baseRateLogLoss = baseRateLogLoss;
            this.assumedLogLoss = assumedLogLoss;
            this.fittedLogLoss = fittedLogLoss;
            this.refusalEn = refusalEn;
            this.refusalDe = refusalDe;
        }

        String label(boolean german) {
            if (fitted) return german ? LABEL_FITTED_DE : LABEL_FITTED_EN;
            return german ? LABEL_ASSUMED_DE : LABEL_ASSUMED_EN;
        }

        /** Located-pass and pressure coverage, for export/provenance. */
        double locatedCoverage() {
            return allPasses == 0 ? Double.NaN
                    : (double) passes / allPasses;
        }

        double pressureCoverage() {
            return passes == 0 ? Double.NaN
                    : (double) pressureKnown / passes;
        }

        String reading(boolean german) {
            String coverage = german
                    ? "Abdeckung: " + passes + " von " + allPasses
                            + " Pässen mit Geometrie, Druckangabe bei "
                            + pressureKnown + "."
                    : "Coverage: " + passes + " of " + allPasses
                            + " passes with geometry, pressure recorded "
                            + "for " + pressureKnown + ".";
            if (!fitted) {
                return (german
                        ? "Pass-Abschlussmodell (xPass-artig) bleibt "
                                + LABEL_ASSUMED_DE + ": " + refusalDe
                        : "Pass-completion model (xPass-style) stays "
                                + LABEL_ASSUMED_EN + ": " + refusalEn)
                        + " " + coverage;
            }
            return german
                    ? "Pass-Abschlussmodell (xPass-artig) " + LABEL_FITTED_DE
                            + " auf " + matches + " importierten Spielen ("
                            + passes + " Pässe, " + incomplete
                            + " unvollständig). Holdout-Log-Loss angepasst "
                            + fmt(fittedLogLoss) + " vs Basisrate "
                            + fmt(baseRateLogLoss) + " vs angenommen "
                            + fmt(assumedLogLoss) + " (" + holdoutMatches
                            + " Holdout-Spiele, " + HoldoutSplit.METHOD_DE
                            + "). Nur Geometrie + Druckproxy — keine "
                            + "Freeze Frames, nicht StatsBomb xPass. "
                            + coverage
                    : "Pass-completion model (xPass-style) "
                            + LABEL_FITTED_EN + " on " + matches
                            + " imported matches (" + passes + " passes, "
                            + incomplete + " incomplete). Holdout log-loss "
                            + "fitted " + fmt(fittedLogLoss)
                            + " vs base rate " + fmt(baseRateLogLoss)
                            + " vs assumed " + fmt(assumedLogLoss) + " ("
                            + holdoutMatches + " holdout matches, "
                            + HoldoutSplit.METHOD_EN + "). Geometry + "
                            + "pressure proxy only — no freeze frames, not "
                            + "StatsBomb xPass. " + coverage;
        }

        /** Guided readout hook (means / does-not-prove / next check). */
        MetricExplainer.Explanation explanation() {
            return new MetricExplainer.Explanation(
                    "xpass",
                    reading(false),
                    reading(true),
                    "A completion gap does not prove poor technique: "
                            + "receiver movement, defensive shape between "
                            + "events and pass intent are not in the file.",
                    "Eine Abschlusslücke beweist keine schlechte "
                            + "Technik: Empfängerbewegung, Defensivform "
                            + "zwischen Ereignissen und Passabsicht stehen "
                            + "nicht in der Datei.",
                    "Pool: " + matches + " matches, " + passes
                            + " located passes, " + incomplete
                            + " incomplete; coefficients " + label(false)
                            + ".",
                    "Pool: " + matches + " Spiele, " + passes
                            + " Pässe mit Geometrie, " + incomplete
                            + " unvollständig; Koeffizienten "
                            + label(true) + ".",
                    "Watch the longest incomplete passes back and check "
                            + "whether the receiver was actually free.",
                    "Die längsten unvollständigen Pässe ansehen und "
                            + "prüfen, ob der Empfänger wirklich frei war.",
                    "Which incomplete passes were the right choice "
                            + "anyway?",
                    "Welche unvollständigen Pässe waren trotzdem die "
                            + "richtige Wahl?",
                    "Trequo-computed from imported event data; "
                            + MetricExplainer.DataKind.EVENT.caveatEn,
                    "Von Trequo aus importierten Ereignisdaten "
                            + "berechnet; "
                            + MetricExplainer.DataKind.EVENT.caveatDe);
        }
    }

    private static Result refuse(int matches, int passes, int incomplete,
                                 int allPasses, int pressureKnown,
                                 int holdoutMatches, int holdoutPasses,
                                 double baseLl, double assumedLl,
                                 double fittedLl,
                                 String en, String de) {
        return new Result(false, ASSUMED, matches, passes, incomplete,
                allPasses, pressureKnown, holdoutMatches, holdoutPasses,
                baseLl, assumedLl, fittedLl, en, de);
    }

    /**
     * Fit on the imported pool (truncated matches excluded: their
     * pass mix is the sample's, not the match's).
     */
    static Result fit(List<StatsBombStore.Match> matches) {
        List<List<PassRow>> pool = new ArrayList<>();
        List<Double> stratum = new ArrayList<>();
        List<Long> hashes = new ArrayList<>();
        int allPasses = 0;
        int pressureKnown = 0;
        if (matches != null) {
            for (StatsBombStore.Match match : matches) {
                if (match == null || match.truncated
                        || match.events == null) continue;
                List<PassRow> rows = new ArrayList<>();
                int incomplete = 0;
                StringBuilder hashParts = new StringBuilder();
                hashParts.append(match.homeTeam).append('|')
                        .append(match.awayTeam).append('|')
                        .append(match.date);
                for (StatsBombStore.Event e : match.events) {
                    if (e == null || !"Pass".equals(e.type)) continue;
                    allPasses++;
                    double[] x = features(e);
                    if (x == null) continue;
                    if (e.underPressure != null) pressureKnown++;
                    int complete = StatsBombStore.isCompletePass(e) ? 1 : 0;
                    if (complete == 0) incomplete++;
                    rows.add(new PassRow(x, complete, e.player, e.team));
                }
                if (!rows.isEmpty()) {
                    pool.add(rows);
                    stratum.add((double) incomplete);
                    hashes.add(HoldoutSplit.fnv(
                            hashParts.toString(),
                            String.valueOf(rows.size()),
                            String.valueOf(incomplete)));
                }
            }
        }
        int matchCount = pool.size();
        int passes = 0;
        int incomplete = 0;
        for (List<PassRow> rows : pool) {
            passes += rows.size();
            for (PassRow row : rows) if (row.complete == 0) incomplete++;
        }
        if (matchCount < MIN_MATCHES || passes < MIN_PASSES
                || incomplete < MIN_INCOMPLETE) {
            return refuse(matchCount, passes, incomplete, allPasses,
                    pressureKnown, 0, 0, Double.NaN, Double.NaN, Double.NaN,
                    matchCount + " pooled matches / " + passes
                            + " located passes / " + incomplete
                            + " incomplete (need " + MIN_MATCHES + " matches, "
                            + MIN_PASSES + " passes, " + MIN_INCOMPLETE
                            + " incomplete). Import more event matches.",
                    matchCount + " gepoolte Spiele / " + passes
                            + " Pässe mit Geometrie / " + incomplete
                            + " unvollständig (nötig " + MIN_MATCHES
                            + " Spiele, " + MIN_PASSES + " Pässe, "
                            + MIN_INCOMPLETE + " unvollständig). Mehr "
                            + "Ereignis-Spiele importieren.");
        }
        double[] stratumArr = new double[matchCount];
        long[] hashArr = new long[matchCount];
        for (int i = 0; i < matchCount; i++) {
            stratumArr[i] = stratum.get(i);
            hashArr[i] = hashes.get(i);
        }
        boolean[] holdout = HoldoutSplit.stratified(stratumArr, hashArr);
        List<PassRow> train = new ArrayList<>();
        List<PassRow> held = new ArrayList<>();
        int holdoutMatches = 0;
        for (int i = 0; i < matchCount; i++) {
            if (holdout[i]) {
                held.addAll(pool.get(i));
                holdoutMatches++;
            } else {
                train.addAll(pool.get(i));
            }
        }
        int holdoutIncomplete = 0;
        for (PassRow row : held) if (row.complete == 0) holdoutIncomplete++;
        if (held.size() < MIN_HOLDOUT_PASSES
                || holdoutIncomplete < MIN_HOLDOUT_INCOMPLETE
                || train.isEmpty()) {
            return refuse(matchCount, passes, incomplete, allPasses,
                    pressureKnown, holdoutMatches, held.size(),
                    Double.NaN, Double.NaN, Double.NaN,
                    "holdout " + held.size() + " passes / "
                            + holdoutIncomplete + " incomplete (need "
                            + MIN_HOLDOUT_PASSES + " / "
                            + MIN_HOLDOUT_INCOMPLETE + ").",
                    "Holdout " + held.size() + " Pässe / "
                            + holdoutIncomplete + " unvollständig (nötig "
                            + MIN_HOLDOUT_PASSES + " / "
                            + MIN_HOLDOUT_INCOMPLETE + ").");
        }
        double[] fittedCoef = fitLogistic(train, ASSUMED);
        double trainComplete = 0;
        for (PassRow row : train) trainComplete += row.complete;
        double baseRate = trainComplete / train.size();
        double baseLl = logLossConstant(held, baseRate);
        double assumedLl = logLoss(held, ASSUMED);
        double fittedLl = logLoss(held, fittedCoef);
        if (!(fittedLl < baseLl) || !(fittedLl < assumedLl)) {
            return refuse(matchCount, passes, incomplete, allPasses,
                    pressureKnown, holdoutMatches, held.size(),
                    baseLl, assumedLl, fittedLl,
                    "fitted holdout log-loss " + fmt(fittedLl)
                            + " does not beat base rate " + fmt(baseLl)
                            + " and assumed " + fmt(assumedLl)
                            + ", so the assumed coefficients stay.",
                    "angepasste Holdout-Log-Loss " + fmt(fittedLl)
                            + " schlägt Basisrate " + fmt(baseLl)
                            + " und angenommene " + fmt(assumedLl)
                            + " nicht, also bleiben die angenommenen "
                            + "Koeffizienten.");
        }
        List<PassRow> all = new ArrayList<>();
        for (List<PassRow> rows : pool) all.addAll(rows);
        double[] fullCoef = fitLogistic(all, ASSUMED);
        return new Result(true, fullCoef, matchCount, passes, incomplete,
                allPasses, pressureKnown, holdoutMatches, held.size(),
                baseLl, assumedLl, fittedLl, "", "");
    }

    /** Penalised logistic fit, prior centred on the ASSUMED vector. */
    static double[] fitLogistic(List<PassRow> rows, double[] prior) {
        int n = prior.length;
        double[] beta = prior.clone();
        for (int iter = 0; iter < 50; iter++) {
            double[] g = new double[n];
            double[][] h = new double[n][n];
            for (PassRow row : rows) {
                double p = probability(beta, row.x);
                double w = Math.max(1e-9, p * (1.0 - p));
                double resid = row.complete - p;
                for (int i = 0; i < n; i++) {
                    g[i] += row.x[i] * resid;
                    for (int j = i; j < n; j++) {
                        h[i][j] += row.x[i] * row.x[j] * w;
                    }
                }
            }
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < i; j++) h[i][j] = h[j][i];
                double precision = i == 0 ? 0.25 : 1.0;
                h[i][i] += precision;
                g[i] -= precision * (beta[i] - prior[i]);
            }
            double[] step = VaepFitting.solve(h, g);
            double maxStep = 0;
            for (int i = 0; i < n; i++) {
                beta[i] += step[i];
                maxStep = Math.max(maxStep, Math.abs(step[i]));
            }
            if (maxStep < 1e-9) break;
        }
        return beta;
    }

    static double logLoss(List<PassRow> rows, double[] coef) {
        if (rows.isEmpty()) return Double.NaN;
        double ll = 0;
        for (PassRow row : rows) {
            double p = Math.min(1 - 1e-12,
                    Math.max(1e-12, probability(coef, row.x)));
            ll += -(row.complete * Math.log(p)
                    + (1 - row.complete) * Math.log(1 - p));
        }
        return ll / rows.size();
    }

    static double logLossConstant(List<PassRow> rows, double rate) {
        if (rows.isEmpty()) return Double.NaN;
        double p = Math.min(1 - 1e-12, Math.max(1e-12, rate));
        double ll = 0;
        for (PassRow row : rows) {
            ll += -(row.complete * Math.log(p)
                    + (1 - row.complete) * Math.log(1 - p));
        }
        return ll / rows.size();
    }

    // ---- expected-vs-actual line ----------------------------------------

    static final class Line {
        final String label;
        final int passes;
        final int completed;
        final double expected;
        final boolean refused;
        final String labelEn;
        final String labelDe;

        Line(String label, int passes, int completed, double expected,
             boolean refused, String labelEn, String labelDe) {
            this.label = label;
            this.passes = passes;
            this.completed = completed;
            this.expected = expected;
            this.refused = refused;
            this.labelEn = labelEn;
            this.labelDe = labelDe;
        }

        double diffPer100() {
            return passes == 0 ? Double.NaN
                    : 100.0 * (completed - expected) / passes;
        }

        String reading(boolean german) {
            if (refused) {
                return german
                        ? label + ": erwartete Abschlüsse abgelehnt, nur "
                                + passes + " Pässe mit Geometrie (nötig "
                                + MIN_LINE_PASSES + ")."
                        : label + ": expected completions refused, only "
                                + passes + " located passes (need "
                                + MIN_LINE_PASSES + ").";
            }
            return german
                    ? label + ": " + completed + " von " + passes
                            + " Pässen abgeschlossen, " + fmt(expected)
                            + " erwartet (" + (diffPer100() >= 0 ? "+" : "")
                            + fmt(diffPer100()) + " pro 100 Pässe; "
                            + labelDe + "). Schwierigkeit der versuchten "
                            + "Pässe ist herausgerechnet, Empfänger- und "
                            + "Gegnerform nicht."
                    : label + ": " + completed + " of " + passes
                            + " passes completed, " + fmt(expected)
                            + " expected (" + (diffPer100() >= 0 ? "+" : "")
                            + fmt(diffPer100()) + " per 100 passes; "
                            + labelEn + "). Attempted-pass difficulty is "
                            + "accounted for; receiver and opponent shape "
                            + "are not.";
        }
    }

    /** Expected vs actual completions for one player (or team when player=""). */
    static Line line(Result model, List<StatsBombStore.Event> events,
                     String team, String player) {
        int passes = 0;
        int completed = 0;
        double expected = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null || !"Pass".equals(e.type)) continue;
                if (team != null && !team.equals(e.team)) continue;
                if (player != null && !player.isEmpty()
                        && !player.equals(e.player)) continue;
                double[] x = features(e);
                if (x == null) continue;
                passes++;
                if (StatsBombStore.isCompletePass(e)) completed++;
                expected += probability(model.coefficients, x);
            }
        }
        String label = player != null && !player.isEmpty() ? player : team;
        return new Line(label == null ? "" : label, passes, completed,
                expected, passes < MIN_LINE_PASSES,
                model.label(false), model.label(true));
    }

    static String fmt(double v) {
        if (!Double.isFinite(v)) return "—";
        return String.format(Locale.ROOT, "%.3f", v);
    }
}
