package com.pitchcraft.coach;

import java.util.List;
import java.util.Locale;

/**
 * Uncertainty and reliability for match-analysis numbers (data-analysis
 * professional upgrade, Dec 2026). Pure Java, no Android classes, no new
 * dependencies; Java 17 source level as configured in android/app/build.gradle.
 *
 * <p>What this class is for: a count, share or xG total on its own invites
 * over-reading, especially from one match or a trimmed sample. Every helper
 * here attaches the sample size and an honest range to the number, or says
 * plainly that there is not enough data to read it. Nothing here grades a
 * performance, finds a cause, or turns one match into a prediction.
 *
 * <p>Methods, stated so a reader can check them:
 * <ul>
 *   <li>Proportions use the Wilson score interval (approx. 95%, z = 1.96),
 *       which behaves at 0% and 100% and at small n where the plain
 *       plus/minus standard-error interval does not.</li>
 *   <li>An xG sum's range is a normal approximation to the goal count if
 *       each shot scored independently with probability equal to its
 *       provider xG: mean = sum of xG, variance = sum of xG(1 - xG),
 *       range = mean plus/minus 1.96 standard deviations, clipped to
 *       [0, shots]. It is a finishing-variance range. It is NOT uncertainty
 *       in the provider's xG model, which this app cannot estimate from the
 *       file, and independence is an approximation (game state, rebounds and
 *       score effects correlate shots). Every reading labels it "approx."</li>
 *   <li>Shrinkage pulls a small-sample rate toward a stated prior:
 *       (successes + priorMean * priorStrength) / (n + priorStrength).
 *       The prior is an assumption the caller must name; it is never hidden
 *       inside a reading.</li>
 *   <li>The reliability grade is a sample-size and coverage label for
 *       describing this data only. The thresholds are explicit starting
 *       rules, not validated cut-offs, and a high grade never makes a
 *       metric causal or predictive.</li>
 *   <li>Calibration (Brier score and expected calibration error) checks
 *       whether probabilities meant what they said on the shots they were
 *       given for. ECE depends on the binning, so the bin count is always
 *       reported with it.</li>
 * </ul>
 *
 * <p>Honest limit that applies to every caller: event data is not tracking
 * data. It records on-ball events and their locations; it does not record
 * where the other 21 players were (shot freeze frames aside, where the file
 * carries them), so no reading built on it may claim pitch control, team
 * shape between events, or a defensive line's true position.
 */
final class AnalysisConfidence {

    /** z for an approx. 95% interval. */
    static final double Z_95 = 1.959963984540054;

    /** English caveat, kept for existing direct readers; prefer the flag form. */
    static final String EVENT_DATA_CAVEAT =
            AnalysisConfidenceCopy.copy(false, AnalysisConfidenceCopy.C_EVENT_CAVEAT);

    /** English caveat, kept for existing direct readers; prefer the flag form. */
    static final String ONE_MATCH_CAVEAT =
            AnalysisConfidenceCopy.copy(false, AnalysisConfidenceCopy.C_ONE_MATCH_CAVEAT);

    static boolean german() {
        return "de".equals(Locale.getDefault().getLanguage());
    }

    static String eventDataCaveat(boolean german) {
        return AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_EVENT_CAVEAT);
    }

    static String oneMatchCaveat(boolean german) {
        return AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_ONE_MATCH_CAVEAT);
    }

    private AnalysisConfidence() {
    }

    // ---------------------------------------------------------- proportions

    /** A proportion with its Wilson interval. Undefined when n is 0. */
    static final class Interval {
        final int successes;
        final int n;
        /** successes / n, or NaN when n is 0. */
        final double estimate;
        final double low;
        final double high;

        Interval(int successes, int n, double estimate, double low, double high) {
            this.successes = successes;
            this.n = n;
            this.estimate = estimate;
            this.low = low;
            this.high = high;
        }

        boolean defined() {
            return n > 0 && !Double.isNaN(estimate);
        }

        double width() {
            return high - low;
        }
    }

    /** Approx. 95% Wilson score interval for successes out of n. */
    static Interval wilson(int successes, int n) {
        return wilson(successes, n, Z_95);
    }

    /** Counts are usable only as 0 <= successes <= n; anything else is a
     *  data error, stated as unknown, never clamped into a rate. */
    static boolean usableCounts(int successes, int n) {
        return n >= 0 && successes >= 0 && successes <= n;
    }

    static Interval wilson(int successes, int n, double z) {
        if (!usableCounts(successes, n)) {
            return new Interval(successes, n, Double.NaN, 0.0, 1.0);
        }
        if (n == 0) return new Interval(0, 0, Double.NaN, 0.0, 1.0);
        int k = successes;
        double zz = (Double.isNaN(z) || Double.isInfinite(z) || z <= 0) ? Z_95 : z;
        double p = (double) k / n;
        double denom = 1.0 + zz * zz / n;
        double centre = (p + zz * zz / (2.0 * n)) / denom;
        double half = zz * Math.sqrt(p * (1.0 - p) / n + zz * zz / (4.0 * n * n)) / denom;
        return new Interval(k, n, p,
                Math.max(0.0, centre - half), Math.min(1.0, centre + half));
    }

    /**
     * One line a coach can read: "Label: 8 of 10 (80%; approx. 95% Wilson
     * interval 49-94%, n=10)." The interval is part of the number, not a
     * footnote, so a small sample cannot borrow a big sample's certainty.
     */
    static String proportionReading(String label, int successes, int n) {
        return proportionReading(label, successes, n, german());
    }

    static String proportionReading(String label, int successes, int n, boolean german) {
        String name = label == null || label.isEmpty()
                ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_SHARE_LABEL) : label;
        if (!usableCounts(successes, n)) {
            return german
                    ? name + ": Zählwerte unverwertbar (" + successes + " von " + n
                            + ") — Anteil unbekannt, nie auf 0 % oder 100 % geklemmt."
                    : name + ": counts unusable (" + successes + " of " + n
                            + ") — share unknown, never clamped to 0% or 100%.";
        }
        Interval in = wilson(successes, n);
        if (!in.defined()) {
            return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_PROPORTION_NONE, name);
        }
        return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_PROPORTION, name, in.successes, in.n,
                percent(in.estimate, german), percent(in.low, german),
                percent(in.high, german));
    }

    static String percent(double value) {
        return percent(value, german());
    }

    static String percent(double value, boolean german) {
        if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
            return AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_PERCENT_UNKNOWN);
        }
        return Math.round(value * 100.0) + "%";
    }

    // ------------------------------------------------------------------ xG

    /** A provider-xG sum with its approx. goal-count range (see class note). */
    static final class XgSum {
        /** Shots that carried a usable provider xG value. */
        final int shots;
        /** Values dropped as missing or unusable (NaN / infinite / outside
         *  [0,1]): counted here and stated in the reading, never clamped
         *  to 0 or 1. A recorded 0.00 stays a usable shot. */
        final int excluded;
        final double sum;
        final double sd;
        final double low;
        final double high;

        XgSum(int shots, int excluded, double sum, double sd, double low, double high) {
            this.shots = shots;
            this.excluded = excluded;
            this.sum = sum;
            this.sd = sd;
            this.low = low;
            this.high = high;
        }

        boolean defined() {
            return shots > 0;
        }

        String reading(String label) {
            return reading(label, german());
        }

        String reading(String label, boolean german) {
            String name = label == null || label.isEmpty() ? "xG" : label;
            String excludedNote = excluded == 0 ? "" : german
                    ? " " + excluded + " Wert(e) waren unverwertbar (au\u00dferhalb "
                            + "[0,1] oder nicht endlich), als unbekannt ausgeschlossen, "
                            + "nie auf 0 oder 1 geklemmt."
                    : " " + excluded + " value(s) were unusable (outside [0,1] "
                            + "or non-finite), excluded as unknown, never clamped "
                            + "to 0 or 1.";
            if (!defined()) {
                return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_XG_NONE, name)
                        + excludedNote;
            }
            return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_XG_READING, name, fmt(sum, german), shots,
                    AnalysisConfidenceCopy.copy(german, shots == 1 ? AnalysisConfidenceCopy.C_SHOT_ONE
                            : AnalysisConfidenceCopy.C_SHOT_MANY),
                    fmt(low, german), fmt(high, german), fmt(sd, german))
                    + excludedNote;
        }
    }

    static XgSum xgSum(double[] values) {
        int shots = 0;
        int excluded = 0;
        double sum = 0.0;
        double variance = 0.0;
        if (values != null) {
            for (double v : values) {
                if (!Double.isFinite(v) || v < 0.0 || v > 1.0) {
                    excluded++;
                    continue;
                }
                shots++;
                sum += v;
                variance += v * (1.0 - v);
            }
        }
        double sd = Math.sqrt(variance);
        double low = Math.max(0.0, sum - Z_95 * sd);
        double high = Math.min(shots, sum + Z_95 * sd);
        return new XgSum(shots, excluded, sum, sd, low, high);
    }

    static XgSum xgSum(List<Double> values) {
        if (values == null) return xgSum((double[]) null);
        double[] arr = new double[values.size()];
        for (int i = 0; i < values.size(); i++) {
            Double v = values.get(i);
            arr[i] = v == null ? Double.NaN : v.doubleValue();
        }
        return xgSum(arr);
    }

    // ------------------------------------------------------------- shrinkage

    /**
     * A rate pulled toward a prior, for comparing small samples (a player,
     * a zone, a set-piece type) without pretending 2 of 2 beats 18 of 20.
     * priorStrength is in "prior cases": 20 means the prior counts like 20
     * extra cases. NaN when there is neither data nor prior.
     */
    static double shrunkRate(int successes, int n, double priorMean, double priorStrength) {
        if (!usableCounts(successes, n) || !Double.isFinite(priorMean)
                || priorMean < 0.0 || priorMean > 1.0
                || !Double.isFinite(priorStrength) || priorStrength < 0.0) {
            return Double.NaN;
        }
        if (n + priorStrength <= 0.0) return Double.NaN;
        return (successes + priorMean * priorStrength) / (n + priorStrength);
    }

    /** The same pull for a mean (for example xG per shot). */
    static double shrunkMean(double sum, int n, double priorMean, double priorStrength) {
        if (n < 0 || !Double.isFinite(sum) || !Double.isFinite(priorMean)
                || !Double.isFinite(priorStrength) || priorStrength < 0.0
                || n + priorStrength <= 0.0) return Double.NaN;
        return (sum + priorMean * priorStrength) / (n + priorStrength);
    }

    /** How much of a shrunk estimate is data rather than prior: n / (n + strength). */
    static double shrinkageWeight(int n, double priorStrength) {
        if (n < 0 || !Double.isFinite(priorStrength) || priorStrength < 0.0
                || n + priorStrength <= 0.0) return Double.NaN;
        return n / (n + priorStrength);
    }

    static String shrinkageReading(String label, int successes, int n,
                                   double priorMean, double priorStrength, String priorLabel) {
        return shrinkageReading(label, successes, n, priorMean, priorStrength, priorLabel,
                german());
    }

    static String shrinkageReading(String label, int successes, int n,
                                   double priorMean, double priorStrength, String priorLabel,
                                   boolean german) {
        String name = label == null || label.isEmpty()
                ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_RATE_LABEL) : label;
        String prior = priorLabel == null || priorLabel.isEmpty()
                ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_PRIOR_DEFAULT) : priorLabel;
        double shrunk = shrunkRate(successes, n, priorMean, priorStrength);
        if (!usableCounts(successes, n) || !Double.isFinite(priorMean)
                || priorMean < 0.0 || priorMean > 1.0
                || !Double.isFinite(priorStrength) || priorStrength < 0.0) {
            return german
                    ? name + ": Zählwerte oder Prior unverwertbar (" + successes
                            + " von " + n + ") — Rate unbekannt, nie geklemmt."
                    : name + ": counts or prior unusable (" + successes + " of " + n
                            + ") — rate unknown, never clamped.";
        }
        if (Double.isNaN(shrunk)) {
            return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_SHRINKAGE_NONE, name);
        }
        String raw = n > 0
                ? AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_SHRINKAGE_RAW,
                        successes, n, percent((double) successes / n, german))
                : AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_SHRINKAGE_NO_CASES);
        return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_SHRINKAGE, name, raw, prior,
                percent(priorMean, german), fmt(priorStrength, german),
                percent(shrunk, german));
    }

    // ------------------------------------------------------------ reliability

    /**
     * Sample-size / coverage grade for describing this data. Ordinal order
     * is worst to best; grade() takes the worse of the n cap and the
     * coverage cap, so a large but mostly-missing sample cannot grade high.
     */
    enum Grade {
        INSUFFICIENT("insufficient"),
        VERY_LOW("very low"),
        LOW("low"),
        MODERATE("moderate"),
        HIGH("high");

        final String label;

        Grade(String label) {
            this.label = label;
        }

        String labelFor(boolean german) {
            return AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_GRADE_INSUFFICIENT + ordinal());
        }
    }

    /** A coverage share is usable only as a finite value in [0,1]. NaN is
     *  the documented unknown sentinel; any other unusable value (outside
     *  [0,1], infinite) is invalid, never clamped to 0% or 100%. */
    static boolean usableCoverage(double coverage) {
        return Double.isFinite(coverage) && coverage >= 0.0 && coverage <= 1.0;
    }

    static boolean invalidCoverage(double coverage) {
        return !Double.isNaN(coverage) && !usableCoverage(coverage);
    }

    private static String invalidCoverageNote(boolean german) {
        return german
                ? " Der Abdeckungswert war unverwertbar (au\u00dferhalb [0,1] oder "
                        + "nicht endlich), als unbekannt behandelt, nie auf 0 % oder "
                        + "100 % geklemmt."
                : " The coverage value was unusable (outside [0,1] or non-finite), "
                        + "treated as unknown, never clamped to 0% or 100%.";
    }

    /**
     * Grade from n and coverage (share of the intended data actually
     * present, 0-1). Coverage NaN (unknown) or unusable (outside [0,1]
     * or infinite, never clamped) caps the grade at
     * moderate: unknown completeness must not read as complete.
     * Thresholds: n under 10 very low, under 30 low, under 100 moderate;
     * coverage under 50% very low, under 80% low, under 95% moderate.
     */
    static Grade grade(int n, double coverage) {
        if (n <= 0) return Grade.INSUFFICIENT;
        Grade byN = n < 10 ? Grade.VERY_LOW
                : n < 30 ? Grade.LOW
                : n < 100 ? Grade.MODERATE : Grade.HIGH;
        Grade cap;
        if (!usableCoverage(coverage)) {
            // Unknown (NaN) or invalid: completeness is not proven, so the
            // grade caps at moderate either way.
            cap = Grade.MODERATE;
        } else {
            double c = coverage;
            if (c <= 0.0) return Grade.INSUFFICIENT;
            cap = c < 0.50 ? Grade.VERY_LOW
                    : c < 0.80 ? Grade.LOW
                    : c < 0.95 ? Grade.MODERATE : Grade.HIGH;
        }
        return byN.ordinal() <= cap.ordinal() ? byN : cap;
    }

    /** Grade when coverage is not known (capped at moderate; see above). */
    static Grade grade(int n) {
        return grade(n, Double.NaN);
    }

    static String reliabilityReading(String what, int n, double coverage) {
        return reliabilityReading(what, n, coverage, null, german());
    }

    static String reliabilityReading(String what, int n, double coverage, String coverageLabel) {
        return reliabilityReading(what, n, coverage, coverageLabel, german());
    }

    static String reliabilityReading(String what, int n, double coverage, String coverageLabel,
                                     boolean german) {
        String name = what == null || what.isEmpty()
                ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_THIS_READING) : what;
        String label = coverageLabel == null || coverageLabel.isEmpty()
                ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_COVERAGE_LABEL) : coverageLabel;
        String coverageText = usableCoverage(coverage)
                ? label + " " + percent(coverage, german)
                : AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_COVERAGE_UNKNOWN, label);
        return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_RELIABILITY, name,
                grade(n, coverage).labelFor(german), Math.max(0, n), coverageText)
                + (invalidCoverage(coverage) ? invalidCoverageNote(german) : "");
    }

    // ------------------------------------------------------------ calibration

    /** Whether probabilities meant what they said, on the cases scored. */
    static final class Calibration {
        final int n;
        /** Pairs dropped as unusable (probability outside [0,1] or
         *  non-finite, or an int outcome other than 0/1): counted here and
         *  stated in the reading, never clamped to 0 or 1 and never
         *  coerced into an outcome. Recorded 0.0 and 1.0 stay usable. */
        final int excluded;
        final int bins;
        final double brier;
        final double ece;
        /** Outcome rate in the scored cases. */
        final double baseRate;
        /** 1 - Brier / base-rate Brier; NaN when every outcome was the same. */
        final double brierSkill;

        Calibration(int n, int bins, double brier, double ece, double baseRate, double brierSkill) {
            this(n, 0, bins, brier, ece, baseRate, brierSkill);
        }

        Calibration(int n, int excluded, int bins, double brier, double ece,
                    double baseRate, double brierSkill) {
            this.n = n;
            this.excluded = excluded;
            this.bins = bins;
            this.brier = brier;
            this.ece = ece;
            this.baseRate = baseRate;
            this.brierSkill = brierSkill;
        }

        boolean defined() {
            return n > 0 && !Double.isNaN(brier);
        }

        String reading(String label) {
            return reading(label, german());
        }

        String reading(String label, boolean german) {
            String name = label == null || label.isEmpty()
                    ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_CALIBRATION_LABEL) : label;
            String excludedNote = excluded == 0 ? "" : german
                    ? " " + excluded + " Paar(e) waren unverwertbar "
                            + "(Wahrscheinlichkeit au\u00dferhalb [0,1] oder nicht "
                            + "endlich, oder Ergebnis nicht 0/1), als unbekannt "
                            + "ausgeschlossen, nie auf 0 oder 1 geklemmt."
                    : " " + excluded + " pair(s) were unusable (probability "
                            + "outside [0,1] or non-finite, or outcome not 0/1), "
                            + "excluded as unknown, never clamped to 0 or 1.";
            if (!defined()) {
                return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_CALIBRATION_NONE, name)
                        + excludedNote;
            }
            String skill = Double.isNaN(brierSkill)
                    ? ""
                    : " " + AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_BRIER_SKILL, fmt(brierSkill, german));
            return AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_CALIBRATION, name, fmt(brier, german), fmt(ece, german),
                    bins, n, percent(baseRate, german), skill) + excludedNote;
        }
    }

    /** Brier score: mean squared error of probabilities against 0/1 outcomes. NaN if undefined. */
    static double brier(double[] probabilities, boolean[] outcomes) {
        return calibration(probabilities, outcomes, 10).brier;
    }

    static double brier(double[] probabilities, int[] outcomes) {
        return calibration(probabilities, outcomes, 10).brier;
    }

    /**
     * Expected calibration error with equal-width bins over [0, 1] (the top
     * bin includes 1.0): the case-weighted mean of |mean probability -
     * outcome rate| per bin. Bins at or below 0 mean the default 10.
     */
    static double expectedCalibrationError(double[] probabilities, boolean[] outcomes, int bins) {
        return calibration(probabilities, outcomes, bins).ece;
    }

    static double expectedCalibrationError(double[] probabilities, int[] outcomes, int bins) {
        return calibration(probabilities, outcomes, bins).ece;
    }

    static Calibration calibration(double[] probabilities, boolean[] outcomes, int bins) {
        if (outcomes == null) return calibrationCore(probabilities, null, bins);
        int[] y = new int[outcomes.length];
        for (int i = 0; i < outcomes.length; i++) y[i] = outcomes[i] ? 1 : 0;
        return calibrationCore(probabilities, y, bins);
    }

    /** Int outcomes are usable only as exactly 0 or 1; any other value
     *  (2, -1, ...) excludes its pair, it is never coerced to a goal. */
    static Calibration calibration(double[] probabilities, int[] outcomes, int bins) {
        return calibrationCore(probabilities, outcomes, bins);
    }

    private static Calibration calibrationCore(double[] probabilities, int[] outcomes, int bins) {
        int binCount = bins <= 0 ? 10 : Math.min(50, bins);
        if (probabilities == null || outcomes == null
                || probabilities.length != outcomes.length || probabilities.length == 0) {
            // Mismatched or missing sides score nothing: every pair on the
            // longer side is unusable, stated, never silently paired up.
            int excluded = Math.max(probabilities == null ? 0 : probabilities.length,
                    outcomes == null ? 0 : outcomes.length);
            return new Calibration(0, excluded, binCount,
                    Double.NaN, Double.NaN, Double.NaN, Double.NaN);
        }
        int n = 0;
        int excluded = 0;
        int goals = 0;
        double squaredError = 0.0;
        double[] binProbSum = new double[binCount];
        int[] binCases = new int[binCount];
        int[] binOutcomes = new int[binCount];
        for (int i = 0; i < probabilities.length; i++) {
            double p = probabilities[i];
            int y = outcomes[i];
            if (!Double.isFinite(p) || p < 0.0 || p > 1.0 || (y != 0 && y != 1)) {
                excluded++;
                continue;
            }
            n++;
            goals += y;
            squaredError += (p - y) * (p - y);
            int bin = Math.min(binCount - 1, (int) (p * binCount));
            binProbSum[bin] += p;
            binCases[bin]++;
            binOutcomes[bin] += y;
        }
        if (n == 0) {
            return new Calibration(0, excluded, binCount,
                    Double.NaN, Double.NaN, Double.NaN, Double.NaN);
        }
        double brier = squaredError / n;
        double baseRate = (double) goals / n;
        double ece = 0.0;
        for (int b = 0; b < binCount; b++) {
            if (binCases[b] == 0) continue;
            double meanP = binProbSum[b] / binCases[b];
            double rate = (double) binOutcomes[b] / binCases[b];
            ece += ((double) binCases[b] / n) * Math.abs(meanP - rate);
        }
        double reference = baseRate * (1.0 - baseRate);
        double skill = reference > 0.0 ? 1.0 - brier / reference : Double.NaN;
        return new Calibration(n, excluded, binCount, brier, ece, baseRate, skill);
    }

    // ----------------------------------------------------------- interpretation

    /**
     * The guided reading that travels with a number: what it means, what it
     * does not prove, and the next check that could change the reading.
     * A number without the second and third lines is an invitation to
     * over-claim; callers should show all three or none.
     */
    static final class Interpretation {
        final String means;
        final String doesNotProve;
        final String nextCheck;
        final boolean german;

        Interpretation(String means, String doesNotProve, String nextCheck) {
            this(means, doesNotProve, nextCheck, german());
        }

        Interpretation(String means, String doesNotProve, String nextCheck, boolean german) {
            this.means = means == null ? "" : means;
            this.doesNotProve = doesNotProve == null ? "" : doesNotProve;
            this.nextCheck = nextCheck == null ? "" : nextCheck;
            this.german = german;
        }

        String text() {
            return textFor(german);
        }

        String textFor(boolean german) {
            StringBuilder sb = new StringBuilder();
            if (!means.isEmpty()) {
                sb.append(AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_MEANS_PREFIX))
                        .append(' ').append(means);
            }
            if (!doesNotProve.isEmpty()) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_NOT_PROVE_PREFIX))
                        .append(' ').append(doesNotProve);
            }
            if (!nextCheck.isEmpty()) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_NEXT_CHECK_PREFIX))
                        .append(' ').append(nextCheck);
            }
            return sb.toString();
        }
    }

    static Interpretation interpretation(String means, String doesNotProve, String nextCheck) {
        return new Interpretation(means, doesNotProve, nextCheck);
    }

    static Interpretation interpretation(String means, String doesNotProve, String nextCheck,
                                         boolean german) {
        return new Interpretation(means, doesNotProve, nextCheck, german);
    }

    /** Guided reading for a proportion, with its interval doing the talking. */
    static Interpretation proportionInterpretation(String label, int successes, int n,
                                                   String nextCheck) {
        return proportionInterpretation(label, successes, n, nextCheck, german());
    }

    static Interpretation proportionInterpretation(String label, int successes, int n,
                                                   String nextCheck, boolean german) {
        Interval in = wilson(successes, n);
        String name = label == null || label.isEmpty()
                ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_THIS_SHARE) : label;
        if (!in.defined()) {
            return new Interpretation(
                    AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_PROP_INTERP_NONE_MEANS, name),
                    AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_PROP_INTERP_NONE_NOT),
                    nextCheck == null || nextCheck.isEmpty()
                            ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_PROP_INTERP_NONE_NEXT)
                            : nextCheck,
                    german);
        }
        return new Interpretation(
                AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_PROP_INTERP_MEANS, name,
                        percent(in.estimate, german), percent(in.low, german),
                        percent(in.high, german), in.n),
                AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_PROP_INTERP_NOT),
                nextCheck == null || nextCheck.isEmpty()
                        ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_PROP_INTERP_NEXT)
                        : nextCheck,
                german);
    }

    /** Guided reading for an xG total against the goals actually scored. */
    static Interpretation xgInterpretation(String label, XgSum xg, int goals) {
        return xgInterpretation(label, xg, goals, german());
    }

    static Interpretation xgInterpretation(String label, XgSum xg, int goals, boolean german) {
        String name = label == null || label.isEmpty()
                ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_THIS_TEAM) : label;
        if (xg == null || !xg.defined()) {
            return new Interpretation(
                    AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_XG_INTERP_NONE_MEANS, name),
                    AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_XG_INTERP_NONE_NOT),
                    AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_XG_INTERP_NONE_NEXT),
                    german);
        }
        boolean inside = goals >= xg.low && goals <= xg.high;
        return new Interpretation(
                AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_XG_INTERP_MEANS, name, fmt(xg.sum, german), xg.shots,
                        goals, fmt(xg.low, german), fmt(xg.high, german),
                        AnalysisConfidenceCopy.copy(german, inside ? AnalysisConfidenceCopy.C_INSIDE
                                : AnalysisConfidenceCopy.C_OUTSIDE)),
                AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_XG_INTERP_NOT),
                AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_XG_INTERP_NEXT),
                german);
    }

    // ----------------------------------------------------------------- export

    /**
     * The methods / provenance / caveats block that belongs at the end of
     * every exported analysis report or PDF. sourceLabel names where the
     * events came from (provider, hand log, import); pass "" only when it
     * genuinely was not recorded, and the block says so rather than
     * inventing a provenance. coverage NaN means unknown.
     */
    static String methodsBlock(String sourceLabel, int n, double coverage, String sampleNote) {
        return methodsBlock(sourceLabel, n, coverage, sampleNote, german());
    }

    static String methodsBlock(String sourceLabel, int n, double coverage, String sampleNote,
                               boolean german) {
        StringBuilder sb = new StringBuilder();
        sb.append(AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_METHODS_HEADER)).append("\n");
        sb.append("-------------------------------\n");
        sb.append(AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_METHODS_SOURCE,
                sourceLabel == null || sourceLabel.isEmpty()
                        ? AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_METHODS_SOURCE_MISSING)
                        : sourceLabel));
        String coverageText = usableCoverage(coverage)
                ? AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_METHODS_COVERAGE,
                        percent(coverage, german))
                : AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_METHODS_COVERAGE_UNKNOWN)
                        + (invalidCoverage(coverage) ? invalidCoverageNote(german) : "");
        sb.append(AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_METHODS_SAMPLE,
                Math.max(0, n), coverageText));
        sb.append(AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_METHODS_GRADE,
                grade(n, coverage).labelFor(german)));
        if (sampleNote != null && !sampleNote.isEmpty()) {
            sb.append("- ").append(sampleNote).append("\n");
        }
        sb.append("- ").append(eventDataCaveat(german)).append("\n");
        sb.append(AnalysisConfidenceCopy.fmt(german, AnalysisConfidenceCopy.C_METHODS_SHARES));
        sb.append(AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_METHODS_XG));
        sb.append(AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_METHODS_METRICS));
        sb.append("- ").append(oneMatchCaveat(german)).append(' ')
                .append(AnalysisConfidenceCopy.copy(german, AnalysisConfidenceCopy.C_METHODS_COMPARE));
        return sb.toString();
    }

    /** Report text with the methods block appended once (never twice). */
    static String withMethodsFooter(String content, String sourceLabel, int n,
                                    double coverage, String sampleNote) {
        return withMethodsFooter(content, sourceLabel, n, coverage, sampleNote, german());
    }

    static String withMethodsFooter(String content, String sourceLabel, int n,
                                    double coverage, String sampleNote, boolean german) {
        String body = content == null ? "" : content;
        if (body.contains(AnalysisConfidenceCopy.copy(false, AnalysisConfidenceCopy.C_METHODS_HEADER))
                || body.contains(AnalysisConfidenceCopy.copy(true, AnalysisConfidenceCopy.C_METHODS_HEADER))) {
            return body;
        }
        StringBuilder sb = new StringBuilder(body);
        if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') sb.append('\n');
        sb.append('\n').append(methodsBlock(sourceLabel, n, coverage, sampleNote, german));
        return sb.toString();
    }

    // ---------------------------------------------------------------- helpers

    static double clamp01(double value) {
        if (Double.isNaN(value)) return 0.0;
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static String fmt(double value, boolean german) {
        String text = String.format(Locale.ROOT, "%.2f", value);
        return german ? text.replace('.', ',') : text;
    }
}
