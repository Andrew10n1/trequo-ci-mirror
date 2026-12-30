package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Player engine (lane 8, 22 Dec 2026): the rating/profile read the pro
 * tools (Wyscout / SciSports class) give and Trequo only had in pieces —
 * per-90 leaders ({@link StatsBombAnalysis}), cohort percentiles
 * ({@link BenchmarkDistribution}), radar geometry ({@link PercentileRadar}),
 * IDP goals ({@link PlayerIdp}). This engine adds what was missing:
 * minutes-shrunk per-90 rates, role fit against stated templates,
 * cohort similarity, development trajectory with an interval, and the
 * IDP linkage that turns a profile into a next step.
 *
 * <p>Honesty contract: no single "rating" is invented — a profile is a
 * set of percentile reads with n and minutes attached; shrinkage pulls
 * thin-minute rates toward the cohort mean by a stated prior weight;
 * role templates are ASSUMED weights, labelled; similarity needs shared
 * metrics and a real cohort or it refuses; trajectory is Theil–Sen over
 * dated check-ins with a pairwise-slope interval, never a promise.
 * Pure Java.
 */
final class PlayerEngine {

    private PlayerEngine() {}

    /** Prior minutes of cohort-mean performance blended into every per-90. */
    static final double SHRINKAGE_MINUTES = 450.0;
    static final int MIN_COHORT = 8;
    static final int MIN_SHARED_METRICS = 4;
    static final int MIN_TRAJECTORY_POINTS = 4;

    /** One player's raw totals for one metric. */
    static final class MetricLine {
        final String metricEn, metricDe;
        final double total;
        final double minutes;
        final boolean higherBetter;
        MetricLine(String en, String de, double total, double minutes, boolean higherBetter) {
            metricEn = en; metricDe = de; this.total = total;
            this.minutes = minutes; this.higherBetter = higherBetter;
        }
        double per90() { return minutes <= 0 ? Double.NaN : total / minutes * 90.0; }
    }

    /**
     * Minutes-shrunk per-90: (total + priorRate * SHRINKAGE_MINUTES/90)
     * over (minutes + SHRINKAGE_MINUTES), rescaled to 90. A 90-minute
     * cameo with 2 goals reads near the cohort mean, not 2.00/90.
     */
    static double shrunkPer90(double total, double minutes, double cohortMeanPer90) {
        // Zero minutes is no evidence: returning the cohort mean would rank a
        // player who never played at the cohort's middle percentile.
        if (minutes <= 0 || !Double.isFinite(minutes) || !Double.isFinite(total)
                || total < 0 || !Double.isFinite(cohortMeanPer90)) return Double.NaN;
        double priorTotal = cohortMeanPer90 * SHRINKAGE_MINUTES / 90.0;
        return (total + priorTotal) / (minutes + SHRINKAGE_MINUTES) * 90.0;
    }

    static double cohortMean(List<Double> values) {
        if (values == null || values.isEmpty()) return Double.NaN;
        double s = 0; int n = 0;
        for (Double v : values) if (v != null && Double.isFinite(v)) { s += v; n++; }
        return n == 0 ? Double.NaN : s / n;
    }

    static final class ProfileEntry {
        String metricEn = "", metricDe = "";
        double rawPer90 = Double.NaN, shrunkPer90 = Double.NaN;
        BenchmarkDistribution.Result rank;
        boolean readable() { return rank != null && rank.valid; }
        String line(boolean german) {
            if (!readable()) return (german ? metricDe : metricEn) + ": "
                    + (rank == null ? (german ? "keine Kohorte" : "no cohort")
                                    : (german ? rank.reasonDe : rank.reasonEn));
            return String.format(Locale.ROOT, german
                    ? "%s: %.2f/90 (roh %.2f, minuten-geschrumpft), %.0f. Perzentil [%.0f–%.0f], Kohorte n=%d"
                    : "%s: %.2f/90 (raw %.2f, minutes-shrunk), %.0fth percentile [%.0f–%.0f], cohort n=%d",
                    german ? metricDe : metricEn, shrunkPer90, rawPer90,
                    rank.percentile, rank.percentileLow, rank.percentileHigh, rank.n);
        }
    }

    /**
     * Profile a player against a cohort. {@code cohortPer90} maps metric
     * (EN name) to cohort members' per-90 values; the player's shrunk
     * rate is ranked, so thin minutes cannot buy a top percentile.
     */
    static List<ProfileEntry> profile(String playerLabel, List<MetricLine> lines,
                                      Map<String, List<Double>> cohortPer90,
                                      String cohortLabel) {
        List<ProfileEntry> out = new ArrayList<>();
        if (lines == null) return out;
        for (MetricLine l : lines) {
            if (l == null) continue;
            ProfileEntry e = new ProfileEntry();
            e.metricEn = l.metricEn; e.metricDe = l.metricDe;
            e.rawPer90 = l.per90();
            List<Double> cohort = cohortPer90 == null ? null : cohortPer90.get(l.metricEn);
            double mean = cohortMean(cohort);
            e.shrunkPer90 = shrunkPer90(l.total, l.minutes, mean);
            List<BenchmarkDistribution.Entry> entries = new ArrayList<>();
            if (cohort != null) {
                int i = 0;
                for (Double v : cohort) {
                    if (v != null && Double.isFinite(v)) {
                        entries.add(new BenchmarkDistribution.Entry("c" + (i++), v, 1.0));
                    }
                }
            }
            e.rank = BenchmarkDistribution.rank(l.metricEn, l.metricDe, playerLabel,
                    e.shrunkPer90, cohortLabel, entries, l.higherBetter, 0.0);
            out.add(e);
        }
        return out;
    }

    // ---- Role fit (ASSUMED templates, labelled) ----

    /** Role templates: metric EN name -> weight. ASSUMED, coach-editable in spirit. */
    static final Map<String, Map<String, Double>> ROLE_TEMPLATES = new LinkedHashMap<>();
    static {
        ROLE_TEMPLATES.put("Ball-winning midfielder", weights(
                "Defensive actions", 3.0, "Pressures", 2.0, "Progressive passes", 2.0,
                "Pass completion %", 2.0, "Carries", 1.0));
        ROLE_TEMPLATES.put("Creative midfielder", weights(
                "xA", 3.0, "Key passes", 3.0, "Progressive passes", 2.0,
                "Final-third entries", 2.0, "Pass completion %", 1.0));
        ROLE_TEMPLATES.put("Pressing forward", weights(
                "xG", 3.0, "Pressures", 3.0, "Shots", 2.0,
                "Final-third entries", 1.0, "Defensive actions", 1.0));
        ROLE_TEMPLATES.put("Ball-playing defender", weights(
                "Progressive passes", 3.0, "Pass completion %", 2.0,
                "Defensive actions", 2.0, "Carries", 1.0, "Pressures", 1.0));
    }

    private static Map<String, Double> weights(Object... kv) {
        Map<String, Double> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Double) kv[i + 1]);
        return Collections.unmodifiableMap(m);
    }

    static final class RoleFit {
        String role = "";
        boolean valid;
        double score = Double.NaN; // weighted mean percentile 0..100
        int metricsUsed;
        String reasonEn = "", reasonDe = "";
        String line(boolean german) {
            if (!valid) return german ? reasonDe : reasonEn;
            return String.format(Locale.ROOT, german
                    ? "Rollenfit %s: %.0f/100 (gewichtetes Perzentil, %d Kennzahlen, ASSUMED-Gewichte — Vorlage, kein Urteil)"
                    : "Role fit %s: %.0f/100 (weighted percentile, %d metrics, ASSUMED weights — a template, not a verdict)",
                    role, score, metricsUsed);
        }
    }

    /** Fit = weighted mean of readable percentiles; refuses below 3 template metrics. */
    static RoleFit roleFit(String role, List<ProfileEntry> profile) {
        RoleFit f = new RoleFit();
        f.role = role == null ? "" : role;
        Map<String, Double> template = ROLE_TEMPLATES.get(f.role);
        if (template == null || profile == null) {
            f.valid = false;
            f.reasonEn = "Role fit refused: unknown role template.";
            f.reasonDe = "Rollenfit verweigert: unbekannte Rollenvorlage.";
            return f;
        }
        double weighted = 0, totalWeight = 0;
        java.util.Set<String> counted = new java.util.HashSet<>();
        for (ProfileEntry e : profile) {
            if (e == null || !counted.add(e.metricEn)) continue; // one metric, once
            Double w = template.get(e.metricEn);
            if (w != null && e.readable()) {
                weighted += w * e.rank.percentile;
                totalWeight += w;
                f.metricsUsed++;
            }
        }
        if (f.metricsUsed < 3 || totalWeight == 0) {
            f.valid = false;
            f.reasonEn = "Role fit " + f.role + " refused: only " + f.metricsUsed
                    + " readable template metrics (need 3).";
            f.reasonDe = "Rollenfit " + f.role + " verweigert: nur " + f.metricsUsed
                    + " lesbare Vorlagen-Kennzahlen (3 nötig).";
            return f;
        }
        f.valid = true;
        f.score = weighted / totalWeight;
        return f;
    }

    // ---- Similarity ----

    static final class Similar {
        String label = "";
        double distance = Double.NaN; // RMS z-score difference over shared metrics
        int sharedMetrics;
        String line(boolean german) {
            return String.format(Locale.ROOT, german
                    ? "%s — Abstand %.2f (RMS z-Differenz über %d gemeinsame Kennzahlen; kleiner = ähnlicher, kein Qualitätsurteil)"
                    : "%s — distance %.2f (RMS z-difference over %d shared metrics; smaller = more similar, not a quality verdict)",
                    label, distance, sharedMetrics);
        }
    }

    /**
     * Nearest profiles by RMS z-score distance. {@code cohort} maps label
     * to metric->per90; z-scores use cohort mean/sd per metric. Refuses
     * (empty) below {@link #MIN_COHORT} cohort members; a candidate needs
     * {@link #MIN_SHARED_METRICS} metrics shared with the subject.
     */
    static List<Similar> similar(Map<String, Double> subjectPer90,
                                 Map<String, Map<String, Double>> cohort,
                                 String subjectLabel, int limit) {
        List<Similar> out = new ArrayList<>();
        if (limit <= 0 || subjectPer90 == null || cohort == null || cohort.size() < MIN_COHORT) return out;
        Map<String, double[]> stats = new LinkedHashMap<>(); // metric -> {mean, sd}
        for (String metric : subjectPer90.keySet()) {
            List<Double> vals = new ArrayList<>();
            for (Map<String, Double> member : cohort.values()) {
                if (member == null) continue;
                Double v = member.get(metric);
                if (v != null && Double.isFinite(v)) vals.add(v);
            }
            if (vals.size() < MIN_COHORT) continue;
            double mean = cohortMean(vals);
            double var = 0;
            for (double v : vals) var += (v - mean) * (v - mean);
            double sd = Math.sqrt(var / vals.size());
            // Constant metric still counts as shared (dz 0 when equal).
            stats.put(metric, new double[]{mean, sd});
        }
        for (Map.Entry<String, Map<String, Double>> member : cohort.entrySet()) {
            if (member.getKey() == null || member.getValue() == null
                    || member.getKey().equals(subjectLabel)) continue;
            double sumSq = 0;
            int shared = 0;
            if (member.getValue() == null) continue;
            for (Map.Entry<String, double[]> st : stats.entrySet()) {
                Double a = subjectPer90.get(st.getKey());
                Double b = member.getValue().get(st.getKey());
                if (a == null || b == null
                        || !Double.isFinite(a) || !Double.isFinite(b)) continue;
                double sd = st.getValue()[1];
                double dz = sd > 0 ? (a - b) / sd : (a.equals(b) ? 0.0 : 1.0);
                sumSq += dz * dz;
                shared++;
            }
            if (shared < MIN_SHARED_METRICS) continue;
            Similar s = new Similar();
            s.label = member.getKey();
            s.sharedMetrics = shared;
            s.distance = Math.sqrt(sumSq / shared);
            out.add(s);
        }
        out.sort((x, y) -> Double.compare(x.distance, y.distance));
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    // ---- Development trajectory ----

    static final class Trajectory {
        boolean valid;
        int points;
        double slopePer30Days = Double.NaN;
        double slopeLow = Double.NaN, slopeHigh = Double.NaN;
        String reasonEn = "", reasonDe = "";
        String line(boolean german) {
            if (!valid) return german ? reasonDe : reasonEn;
            return String.format(Locale.ROOT, german
                    ? "Entwicklung: %+.2f je 30 Tage [%.2f bis %+.2f], Theil–Sen über %d Check-ins (Intervall aus paarweisen Steigungen; Richtung, kein Versprechen)"
                    : "Development: %+.2f per 30 days [%+.2f to %+.2f], Theil–Sen over %d check-ins (interval from pairwise slopes; a direction, not a promise)",
                    slopePer30Days, slopeLow, slopeHigh, points);
        }
    }

    /**
     * Theil–Sen slope of dated values (epoch days, value). Interval =
     * 10th–90th percentile of pairwise slopes (stated, not a formal CI).
     * Refuses below {@link #MIN_TRAJECTORY_POINTS} points or a span under
     * 28 days — a fortnight is not a trajectory.
     */
    static Trajectory trajectory(List<double[]> dayValue) {
        Trajectory t = new Trajectory();
        List<double[]> pts = new ArrayList<>();
        if (dayValue != null) {
            for (double[] p : dayValue) {
                if (p != null && p.length >= 2 && Double.isFinite(p[0]) && Double.isFinite(p[1])) pts.add(p);
            }
        }
        pts.sort((a, b) -> Double.compare(a[0], b[0]));
        t.points = pts.size();
        if (pts.size() < MIN_TRAJECTORY_POINTS
                || pts.get(pts.size() - 1)[0] - pts.get(0)[0] < 28) {
            t.valid = false;
            t.reasonEn = "Trajectory refused: " + pts.size() + " check-ins over "
                    + (pts.isEmpty() ? 0 : (int) (pts.get(pts.size() - 1)[0] - pts.get(0)[0]))
                    + " days (need 4+ over 28+ days).";
            t.reasonDe = "Verlauf verweigert: " + pts.size() + " Check-ins über "
                    + (pts.isEmpty() ? 0 : (int) (pts.get(pts.size() - 1)[0] - pts.get(0)[0]))
                    + " Tage (4+ über 28+ Tage nötig).";
            return t;
        }
        List<Double> slopes = new ArrayList<>();
        for (int i = 0; i < pts.size(); i++) {
            for (int j = i + 1; j < pts.size(); j++) {
                double dx = pts.get(j)[0] - pts.get(i)[0];
                if (dx > 0) slopes.add((pts.get(j)[1] - pts.get(i)[1]) / dx * 30.0);
            }
        }
        Collections.sort(slopes);
        t.valid = true;
        t.slopePer30Days = percentileOfSorted(slopes, 0.5);
        t.slopeLow = percentileOfSorted(slopes, 0.10);
        t.slopeHigh = percentileOfSorted(slopes, 0.90);
        return t;
    }

    private static double percentileOfSorted(List<Double> sorted, double q) {
        if (sorted.isEmpty()) return Double.NaN;
        double pos = q * (sorted.size() - 1);
        int lo = (int) Math.floor(pos);
        int hi = Math.min(sorted.size() - 1, lo + 1);
        return sorted.get(lo) + (sorted.get(hi) - sorted.get(lo)) * (pos - lo);
    }

    // ---- IDP linkage ----

    /** IDP focus area -> profile metrics that evidence it (stated mapping). */
    static String[] metricsForArea(String area) {
        if ("technical".equals(area)) return new String[]{"Pass completion %", "Carries", "Progressive passes"};
        if ("tactical".equals(area)) return new String[]{"Final-third entries", "Pressures", "Defensive actions"};
        if ("physical".equals(area)) return new String[]{"Pressures", "Defensive actions", "Carries"};
        return new String[0]; // psychosocial: no event metric evidences it — say so
    }

    /**
     * Next step tying an IDP goal area to the weakest readable linked
     * metric, or an honest "no metric evidences this" for psychosocial.
     */
    static String idpNextStep(String area, List<ProfileEntry> profile, boolean german) {
        String[] metrics = metricsForArea(area);
        if (metrics.length == 0) {
            return german
                    ? "Für diesen IDP-Bereich gibt es keine ehrliche Ereignis-Kennzahl — Check-ins und Gespräch bleiben die Evidenz."
                    : "No event metric honestly evidences this IDP area — check-ins and conversation stay the evidence.";
        }
        ProfileEntry weakest = null;
        if (profile != null) {
            for (ProfileEntry e : profile) {
                for (String m : metrics) {
                    if (m.equals(e.metricEn) && e.readable()
                            && (weakest == null || e.rank.percentile < weakest.rank.percentile)) {
                        weakest = e;
                    }
                }
            }
        }
        if (weakest == null) {
            return german
                    ? "IDP-Verknüpfung noch nicht lesbar: keine der verknüpften Kennzahlen hat eine Kohorte."
                    : "IDP link not readable yet: none of the linked metrics has a cohort.";
        }
        return String.format(Locale.ROOT, german
                ? "Nächster IDP-Schritt: %s ist die schwächste verknüpfte Kennzahl (%.0f. Perzentil) — Ziel und Erfolgsmaß darauf ausrichten, Review-Termin setzen."
                : "Next IDP step: %s is the weakest linked metric (%.0fth percentile) — aim the goal and its success measure there, set the review date.",
                german ? weakest.metricDe : weakest.metricEn, weakest.rank.percentile);
    }
}
