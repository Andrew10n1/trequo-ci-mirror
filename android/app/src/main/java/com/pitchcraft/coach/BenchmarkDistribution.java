package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Cohort benchmarking with a distribution (beeswarm) read — the missing
 * half of percentile work in Trequo (state-of-art lane B, 22 Dec 2026).
 *
 * <p>What already existed: {@link PercentileRadar} (geometry only, no
 * cohort ever computed), {@link MultiMatchProfile#percentile} (a bare
 * rank, no distribution, no uncertainty, no caller in the app) and
 * per-match metrics (xG, PPDA, field tilt, xT, VAEP adapter). What no
 * screen could answer was the question every expensive tool answers
 * first — FBref-style scouting percentiles, Twenty3/Wyscout benchmarking:
 * "compared with whom, spread how, and how much can this rank move?"
 * This class computes that from a caller-supplied cohort (for example
 * every team/player line the catalogues or imported matches can produce
 * for one metric), and nothing else. It invents no cohort: with fewer
 * than {@link #MIN_COHORT} usable entries it refuses, in both languages.
 *
 * <p>Method, stated so a coach can defend it:
 * <ul>
 *   <li>Percentile is the mid-rank definition FBref documents: the mean
 *       of "% of cohort strictly below" and "% at or below", i.e.
 *       {@code 100 * (below + 0.5 * equal) / n}. For lower-is-better
 *       metrics (PPDA, xG conceded) the rank is mirrored, so a high
 *       percentile always means "better than most of this cohort".</li>
 *   <li>Spread is median / quartiles / p10 / p90 (type-7 linear
 *       interpolation, the R/NumPy default) plus a MAD-based robust z,
 *       so one outlier cannot stretch the scale the way mean/SD would.</li>
 *   <li>Rank uncertainty is a labelled approximation: treating the
 *       cohort as a sample, the percentile's standard error is about
 *       {@code sqrt(p(1-p)/n)}; the interval is percentile +/- 1.96 SE,
 *       clamped to 0..100. It covers cohort sampling only — not metric
 *       coding error, opponent strength, or role differences.</li>
 *   <li>Exposure floor: entries below a caller-stated minimum (minutes
 *       or matches) are excluded and counted, never silently dropped;
 *       non-finite values likewise. Coverage = usable / supplied feeds
 *       {@link AnalysisConfidence#grade(int, double)}, so a large but
 *       mostly-missing cohort cannot grade high.</li>
 *   <li>Beeswarm layout is deterministic geometry for the existing
 *       pitch/surface painters: x in 0..1 across the padded cohort
 *       range, integer lane offsets assigned greedily so dots closer
 *       than a stated x-gap never share a lane. No colours here —
 *       painters keep their existing palette.</li>
 * </ul>
 *
 * <p>Honest limits: a percentile is relative to THIS cohort, season,
 * competition and role mix only; it is not adjusted for possession,
 * opponent strength or game state unless the caller already adjusted
 * the input metric, and the guided text says so. Event data only —
 * nothing here is tracking, pitch control or off-ball value.
 * Pure Java, no Android classes. JS mirror: js/benchmark-distribution.js
 * (identical formulas, shared known-answer tests).
 */
public final class BenchmarkDistribution {

    /** Below this many usable cohort entries a percentile is refused. */
    public static final int MIN_COHORT = 8;

    private BenchmarkDistribution() {
    }

    /** One cohort member: a team/player line for the metric. */
    public static final class Entry {
        public final String label;
        public final double value;
        /** Minutes or matches behind the value; NaN = not recorded. */
        public final double exposure;

        public Entry(String label, double value, double exposure) {
            this.label = label == null ? "" : label.trim();
            this.value = value;
            this.exposure = exposure;
        }
    }

    /** One beeswarm dot: unit x, integer lane (0 = centre), subject flag. */
    public static final class Dot {
        public final String label;
        public final double value;
        public final double x;
        public final int lane;
        public final boolean subject;

        Dot(String label, double value, double x, int lane, boolean subject) {
            this.label = label;
            this.value = value;
            this.x = x;
            this.lane = lane;
            this.subject = subject;
        }
    }

    public static final class Result {
        public final boolean valid;
        public final String reasonEn;
        public final String reasonDe;
        public final String metricEn;
        public final String metricDe;
        public final String subjectLabel;
        public final String cohortLabel;
        public final boolean higherBetter;
        public final double subjectValue;
        public final int supplied;
        public final int n;
        public final int excludedMissing;
        public final int excludedExposure;
        public final double coverage;
        public final double percentile;
        public final double percentileLow;
        public final double percentileHigh;
        public final double median;
        public final double q1;
        public final double q3;
        public final double p10;
        public final double p90;
        public final double robustZ;
        public final String gradeLabel;
        public final List<Dot> dots;

        Result(boolean valid, String reasonEn, String reasonDe, String metricEn,
               String metricDe, String subjectLabel, String cohortLabel,
               boolean higherBetter, double subjectValue, int supplied, int n,
               int excludedMissing, int excludedExposure, double coverage,
               double percentile, double percentileLow, double percentileHigh,
               double median, double q1, double q3, double p10, double p90,
               double robustZ, String gradeLabel, List<Dot> dots) {
            this.valid = valid;
            this.reasonEn = reasonEn;
            this.reasonDe = reasonDe;
            this.metricEn = metricEn;
            this.metricDe = metricDe;
            this.subjectLabel = subjectLabel;
            this.cohortLabel = cohortLabel;
            this.higherBetter = higherBetter;
            this.subjectValue = subjectValue;
            this.supplied = supplied;
            this.n = n;
            this.excludedMissing = excludedMissing;
            this.excludedExposure = excludedExposure;
            this.coverage = coverage;
            this.percentile = percentile;
            this.percentileLow = percentileLow;
            this.percentileHigh = percentileHigh;
            this.median = median;
            this.q1 = q1;
            this.q3 = q3;
            this.p10 = p10;
            this.p90 = p90;
            this.robustZ = robustZ;
            this.gradeLabel = gradeLabel;
            this.dots = dots == null ? Collections.<Dot>emptyList()
                    : Collections.unmodifiableList(dots);
        }

        /** Band inside this cohort only — never a quality verdict. */
        public String bandEn() {
            if (!valid) return "not ranked";
            if (percentile >= 90) return "top decile of this cohort";
            if (percentile >= 75) return "top quartile of this cohort";
            if (percentile >= 25) return "middle half of this cohort";
            if (percentile >= 10) return "bottom quartile of this cohort";
            return "bottom decile of this cohort";
        }

        public String bandDe() {
            if (!valid) return "nicht eingestuft";
            if (percentile >= 90) return "oberstes Zehntel dieser Vergleichsgruppe";
            if (percentile >= 75) return "oberstes Viertel dieser Vergleichsgruppe";
            if (percentile >= 25) return "mittlere Hälfte dieser Vergleichsgruppe";
            if (percentile >= 10) return "unterstes Viertel dieser Vergleichsgruppe";
            return "unterstes Zehntel dieser Vergleichsgruppe";
        }

        public String headlineEn() {
            if (!valid) return reasonEn;
            return String.format(Locale.ROOT,
                    "%s: %s = %s, %.0fth percentile (%s, n=%d, %s).",
                    subjectLabel, metricEn, num(subjectValue), percentile,
                    bandEn(), n, cohortLabel);
        }

        public String headlineDe() {
            if (!valid) return reasonDe;
            return String.format(Locale.ROOT,
                    "%s: %s = %s, %.0f. Perzentil (%s, n=%d, %s).",
                    subjectLabel, metricDe, num(subjectValue), percentile,
                    bandDe(), n, cohortLabel);
        }

        /** Guided read: means / does-not-prove / next check, EN then DE. */
        public String[] guidedEn() {
            if (!valid) return new String[]{reasonEn,
                    "It does not prove the subject is weak or strong — there is no cohort to rank against yet.",
                    "Next check: import or fetch more matches of the same competition and role, then rank again."};
            return new String[]{
                    String.format(Locale.ROOT,
                            "Means: against %s (n=%d, median %s, middle half %s to %s), %s sits at about the %.0fth percentile; cohort sampling alone could move that rank roughly between %.0f and %.0f (approx. 95%% interval, reliability %s).",
                            cohortLabel, n, num(median), num(q1), num(q3),
                            subjectLabel, percentile, percentileLow, percentileHigh, gradeLabel),
                    "Does not prove: overall quality, cause, or that the rank holds against stronger opponents, another role, or another competition. The metric is not adjusted for possession, opponent strength or game state unless the input already was.",
                    "Next check: the same metric split by opponent strength and game state, the beeswarm for outliers, and the underlying events/video before acting on the rank."};
        }

        public String[] guidedDe() {
            if (!valid) return new String[]{reasonDe,
                    "Das beweist weder Schwäche noch Stärke — es gibt noch keine Vergleichsgruppe für eine Einstufung.",
                    "Nächste Prüfung: mehr Spiele desselben Wettbewerbs und derselben Rolle importieren oder laden, dann erneut einstufen."};
            return new String[]{
                    String.format(Locale.ROOT,
                            "Bedeutung: Gegenüber %s (n=%d, Median %s, mittlere Hälfte %s bis %s) liegt %s etwa auf dem %.0f. Perzentil; allein die Auswahl der Vergleichsgruppe könnte den Rang grob zwischen %.0f und %.0f verschieben (ca. 95%%-Intervall, Zuverlässigkeit %s).",
                            cohortLabel, n, num(median), num(q1), num(q3),
                            subjectLabel, percentile, percentileLow, percentileHigh, gradeLabel),
                    "Beweist nicht: Gesamtqualität, Ursache oder dass der Rang gegen stärkere Gegner, in anderer Rolle oder anderem Wettbewerb hält. Die Kennzahl ist nicht um Ballbesitz, Gegnerstärke oder Spielstand bereinigt, sofern die Eingabe es nicht schon war.",
                    "Nächste Prüfung: dieselbe Kennzahl getrennt nach Gegnerstärke und Spielstand, das Verteilungsbild auf Ausreißer und die zugrunde liegenden Ereignisse/das Video, bevor aus dem Rang gehandelt wird."};
        }

        /** One CSV row (RFC-4180 quoting) for the existing export paths. */
        public String csvRow() {
            return String.join(",",
                    csv(subjectLabel), csv(metricEn), num(subjectValue),
                    valid ? String.format(Locale.ROOT, "%.1f", percentile) : "",
                    valid ? String.format(Locale.ROOT, "%.1f", percentileLow) : "",
                    valid ? String.format(Locale.ROOT, "%.1f", percentileHigh) : "",
                    Integer.toString(n), csv(cohortLabel), csv(gradeLabel),
                    "mid-rank percentile vs stated cohort; approx. rank interval; event data only");
        }

        private static String csv(String s) {
            String v = s == null ? "" : s;
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
    }

    /**
     * Rank {@code subjectValue} against {@code cohort}. Entries whose
     * label equals the subject's are kept (the subject is part of its
     * cohort, as in FBref pools) unless the caller removed them.
     * {@code minExposure} &lt;= 0 disables the exposure floor; entries
     * with unrecorded exposure fail a positive floor and are counted.
     */
    public static Result rank(String metricEn, String metricDe, String subjectLabel,
                              double subjectValue, String cohortLabel,
                              List<Entry> cohort, boolean higherBetter,
                              double minExposure) {
        String mEn = clean(metricEn, "Metric");
        String mDe = clean(metricDe, mEn);
        String subject = clean(subjectLabel, "Subject");
        String cohortName = clean(cohortLabel, "stated cohort");
        List<Entry> suppliedList = cohort == null
                ? Collections.<Entry>emptyList() : cohort;
        int supplied = suppliedList.size();
        List<Entry> usable = new ArrayList<>();
        int missing = 0;
        int lowExposure = 0;
        for (Entry e : suppliedList) {
            if (e == null || !Double.isFinite(e.value)) {
                missing++;
            } else if (minExposure > 0
                    && (!Double.isFinite(e.exposure) || e.exposure < minExposure)) {
                lowExposure++;
            } else {
                usable.add(e);
            }
        }
        double coverage = supplied == 0 ? 0.0 : (double) usable.size() / supplied;
        if (!Double.isFinite(subjectValue) || usable.size() < MIN_COHORT) {
            String en = !Double.isFinite(subjectValue)
                    ? "No rank: the subject value is not recorded."
                    : String.format(Locale.ROOT,
                            "No rank yet: only %d usable cohort entries (need at least %d) in %s.",
                            usable.size(), MIN_COHORT, cohortName);
            String de = !Double.isFinite(subjectValue)
                    ? "Keine Einstufung: der Wert ist nicht erfasst."
                    : String.format(Locale.ROOT,
                            "Noch keine Einstufung: nur %d nutzbare Einträge in der Vergleichsgruppe (mindestens %d nötig) in %s.",
                            usable.size(), MIN_COHORT, cohortName);
            return new Result(false, en, de, mEn, mDe, subject, cohortName,
                    higherBetter, subjectValue, supplied, usable.size(), missing,
                    lowExposure, coverage, Double.NaN, Double.NaN, Double.NaN,
                    Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                    Double.NaN, AnalysisConfidence.grade(usable.size(), coverage).label,
                    null);
        }

        List<Double> values = new ArrayList<>();
        for (Entry e : usable) values.add(e.value);
        Collections.sort(values);
        int n = values.size();
        int below = 0;
        int equal = 0;
        for (double v : values) {
            if (v < subjectValue) below++;
            else if (v == subjectValue) equal++;
        }
        double raw = 100.0 * (below + 0.5 * equal) / n;
        double percentile = higherBetter ? raw : 100.0 - raw;
        double p = percentile / 100.0;
        double se = Math.sqrt(Math.max(0.0, p * (1.0 - p)) / n) * 100.0;
        double low = Math.max(0.0, percentile - 1.959964 * se);
        double high = Math.min(100.0, percentile + 1.959964 * se);

        double median = quantile(values, 0.50);
        double mad = medianAbsoluteDeviation(values, median);
        double robustZ = mad <= 0 ? 0.0
                : 0.6745 * (subjectValue - median) / mad * (higherBetter ? 1 : -1);

        return new Result(true, "", "", mEn, mDe, subject, cohortName,
                higherBetter, subjectValue, supplied, n, missing, lowExposure,
                coverage, percentile, low, high, median, quantile(values, 0.25),
                quantile(values, 0.75), quantile(values, 0.10),
                quantile(values, 0.90), robustZ,
                AnalysisConfidence.grade(n, coverage).label,
                beeswarm(usable, subject, subjectValue));
    }

    /** Type-7 quantile of an ascending-sorted list. */
    static double quantile(List<Double> sorted, double q) {
        if (sorted.isEmpty()) return Double.NaN;
        if (sorted.size() == 1) return sorted.get(0);
        double h = (sorted.size() - 1) * Math.max(0.0, Math.min(1.0, q));
        int lo = (int) Math.floor(h);
        int hi = Math.min(sorted.size() - 1, lo + 1);
        return sorted.get(lo) + (h - lo) * (sorted.get(hi) - sorted.get(lo));
    }

    private static double medianAbsoluteDeviation(List<Double> values, double median) {
        List<Double> dev = new ArrayList<>();
        for (double v : values) dev.add(Math.abs(v - median));
        Collections.sort(dev);
        return quantile(dev, 0.50);
    }

    /**
     * Deterministic beeswarm: x across the padded [min, max] of cohort
     * plus subject; lanes 0, +1, -1, +2, -2... chosen greedily so two
     * dots within {@link #DOT_GAP} in x never share a lane. The subject
     * dot is placed last and flagged, never hidden inside the cohort.
     */
    static final double DOT_GAP = 0.035;

    static List<Dot> beeswarm(List<Entry> usable, String subjectLabel, double subjectValue) {
        double min = subjectValue;
        double max = subjectValue;
        for (Entry e : usable) {
            min = Math.min(min, e.value);
            max = Math.max(max, e.value);
        }
        double span = max - min;
        double pad = span <= 0 ? 1.0 : span * 0.05;
        double lo = min - pad;
        double range = (max + pad) - lo;
        List<Entry> ordered = new ArrayList<>(usable);
        ordered.sort(Comparator.comparingDouble(e -> e.value));
        List<Dot> dots = new ArrayList<>();
        for (Entry e : ordered) {
            double x = (e.value - lo) / range;
            dots.add(new Dot(e.label, e.value, x, laneFor(dots, x),
                    e.label.equals(subjectLabel) && e.value == subjectValue));
        }
        double sx = (subjectValue - lo) / range;
        boolean subjectInCohort = false;
        for (Dot d : dots) if (d.subject) subjectInCohort = true;
        if (!subjectInCohort) {
            dots.add(new Dot(subjectLabel, subjectValue, sx, laneFor(dots, sx), true));
        }
        return dots;
    }

    private static int laneFor(List<Dot> placed, double x) {
        for (int step = 0; ; step++) {
            int[] candidates = step == 0 ? new int[]{0} : new int[]{step, -step};
            for (int lane : candidates) {
                boolean free = true;
                for (Dot d : placed) {
                    if (d.lane == lane && Math.abs(d.x - x) < DOT_GAP) {
                        free = false;
                        break;
                    }
                }
                if (free) return lane;
            }
        }
    }

    private static String clean(String s, String fallback) {
        return s == null || s.trim().isEmpty() ? fallback : s.trim();
    }

    static String num(double v) {
        if (!Double.isFinite(v)) return "—";
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
