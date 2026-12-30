package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Multi-match team/player aggregation with percentile context.
 * Pure Java; PremiumUi renders headline + numbers + source badge only.
 * Honesty: source label mandatory, thin samples flagged, absent = "—",
 * cached labelled, percentiles need a real cohort (never invented).
 */
public final class MultiMatchProfile {
    public static final int THIN_MATCHES = 5;
    public static final int MIN_COHORT = 8;

    public static final class MatchLine {
        public final double minutes, xg, shots, finalThirdEntries, ppda;
        public MatchLine(double min, double xg, double shots, double fte, double ppda) {
            if (min < 0) throw new IllegalArgumentException("minutes");
            minutes = min; this.xg = xg; this.shots = shots;
            finalThirdEntries = fte; this.ppda = ppda;
        }
    }

    public final String subject;        // team or player, <= 3 words on surface
    public final String sourceLabel;    // e.g. "StatsBomb open data"
    public final boolean cached;
    private final List<MatchLine> lines;

    public MultiMatchProfile(String subject, String source, boolean cached,
                             List<MatchLine> lines) {
        if (subject == null || subject.trim().isEmpty()
                || source == null || source.trim().isEmpty())
            throw new IllegalArgumentException("subject + source required");
        if (lines == null || lines.isEmpty())
            throw new IllegalArgumentException("at least one match");
        this.subject = subject.trim(); sourceLabel = source.trim();
        this.cached = cached; this.lines = new ArrayList<>(lines);
    }

    public int matches() { return lines.size(); }
    public boolean thin() { return lines.size() < THIN_MATCHES; }
    public double minutes() { double s = 0; for (MatchLine l : lines) s += l.minutes; return s; }

    /** Per-90 rate; NaN (renders "—") when no minutes — never a fake 0. */
    public double per90(java.util.function.ToDoubleFunction<MatchLine> f) {
        double m = minutes(); if (m <= 0) return Double.NaN;
        double s = 0; for (MatchLine l : lines) s += f.applyAsDouble(l);
        return s / m * 90.0;
    }
    public double xgPer90() { return per90(l -> l.xg); }
    public double shotsPer90() { return per90(l -> l.shots); }
    public double entriesPer90() { return per90(l -> l.finalThirdEntries); }
    /** PPDA is a rate already: minutes-weighted mean, lower = more intense press. */
    public double ppda() {
        double m = minutes(); if (m <= 0) return Double.NaN;
        double s = 0; for (MatchLine l : lines) s += l.ppda * l.minutes;
        return s / m;
    }

    /**
     * Percentile 0..100 of value within cohort; NaN when cohort too small
     * or value absent. higherBetter=false inverts (PPDA: lower ranks higher).
     */
    /**
     * D-28 DEPRECATED duplicate: use BenchmarkDistribution mid-rank
     * percentile. Kept only until callers migrate; do not add new callers.
     */
    @Deprecated
    public static double percentile(double value, List<Double> cohort, boolean higherBetter) {
        // D-28: delegate to the one percentile definition (mid-rank,
        // BenchmarkDistribution) so the duplicate can never diverge.
        if (cohort == null) return Double.NaN;
        List<BenchmarkDistribution.Entry> entries = new ArrayList<>();
        for (Double d : cohort) {
            if (d != null && Double.isFinite(d)) {
                entries.add(new BenchmarkDistribution.Entry("cohort", d, 1.0));
            }
        }
        BenchmarkDistribution.Result r = BenchmarkDistribution.rank(
                "metric", "Kennzahl", "subject", value, "stated cohort",
                entries, higherBetter, 0.0);
        return r.valid ? r.percentile : Double.NaN;
    }

    public String badge() {
        return sourceLabel + " · " + matches() + " matches"
                + (thin() ? " · thin" : "") + (cached ? " · cached" : "");
    }
    public static String display(double v) {
        return Double.isNaN(v) ? "—" : String.format(java.util.Locale.ROOT, "%.2f", v);
    }
}
