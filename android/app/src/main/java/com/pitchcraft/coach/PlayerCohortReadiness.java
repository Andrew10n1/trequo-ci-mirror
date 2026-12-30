package com.pitchcraft.coach;

import static com.pitchcraft.coach.PlayerCohorts.MIN_COHORT_MINUTES;
import static com.pitchcraft.coach.PlayerCohorts.MIN_TEAM_PASSES;
import static com.pitchcraft.coach.PlayerCohorts.PlayerLine;
import static com.pitchcraft.coach.PlayerCohorts.PlayerMetric;
import static com.pitchcraft.coach.PlayerCohorts.Pool;
import static com.pitchcraft.coach.PlayerCohorts.Role;
import static com.pitchcraft.coach.PlayerCohorts.Similarity;
import static com.pitchcraft.coach.PlayerCohorts.fmt;
import static com.pitchcraft.coach.PlayerCohorts.similarPlayers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Player cohort readiness slice (27 Dec 2026), split from
 * {@link PlayerCohorts} so neither file crosses the god-file gate:
 * shrunk role percentile with sample-size/confidence labels,
 * import-pool validator, similarity distance decomposition, and the
 * synthetic EXAMPLE_NOT_MEASUREMENT demo cohort. No shipped real
 * player pool exists in the assets; real reads use the owner's
 * imported pool only and refuse below the stated floors. Pure Java.
 */
final class PlayerCohortReadiness {

    private PlayerCohortReadiness() {
    }

    static int closestMetric(double[] diffs) {
        int best = -1;
        for (int i = 0; i < diffs.length; i++) {
            if (best < 0 || Math.abs(diffs[i]) < Math.abs(diffs[best])) best = i;
        }
        return best;
    }

    static int farthestMetric(double[] diffs) {
        int best = -1;
        for (int i = 0; i < diffs.length; i++) {
            if (best < 0 || Math.abs(diffs[i]) > Math.abs(diffs[best])) best = i;
        }
        return best;
    }

    /** Distance decomposition: what matches, what separates. */
    static String decomposition(PlayerCohorts.Similar similar, boolean german) {
        int near = similar.closestMetric();
        int far = similar.farthestMetric();
        if (near < 0) return "";
        String nearLabel = german ? similar.metricDe[near] : similar.metricEn[near];
        String farLabel = german ? similar.metricDe[far] : similar.metricEn[far];
        return german
                ? "Nächste Übereinstimmung " + nearLabel + " ("
                        + fmt(Math.abs(similar.diffs[near]))
                        + " Perzentilpunkte, " + Math.round(100 * similar.shares[near])
                        + "% des Abstandsquadrats); größte Trennung "
                        + farLabel + " (" + fmt(Math.abs(similar.diffs[far]))
                        + " Punkte, " + Math.round(100 * similar.shares[far]) + "%)."
                : "Closest match " + nearLabel + " ("
                        + fmt(Math.abs(similar.diffs[near]))
                        + " percentile points, " + Math.round(100 * similar.shares[near])
                        + "% of squared distance); biggest separation "
                        + farLabel + " (" + fmt(Math.abs(similar.diffs[far]))
                        + " points, " + Math.round(100 * similar.shares[far]) + "%).";
    }

    // ---- shrunk percentile, pool validator, labelled demo cohort -------
    // No shipped real player pool exists in the assets (the bundled
    // sample match is trimmed and excluded above), so percentiles and
    // similarity read the owner's imported pool only. The demo cohort
    // below is synthetic teaching material, labelled
    // EXAMPLE_NOT_MEASUREMENT in every reading, never a real player.

    /** Prior exposure blended toward the role mean (matches PlayerEngine). */
    static final double SHRINKAGE_PRIOR_MINUTES = 450.0;
    static final double SHRINKAGE_PRIOR_PASSES = 200.0;
    /** Subject floor for a shrunk read; below it even shrinkage refuses. */
    static final double MIN_SUBJECT_MINUTES = 30.0;
    static final String DEMO_LABEL = "EXAMPLE_NOT_MEASUREMENT";

    private static String[] metricLabels(PlayerMetric[] metrics, boolean german) {
        String[] out = new String[metrics.length];
        for (int i = 0; i < metrics.length; i++) out[i] = metrics[i].label(german);
        return out;
    }

    private static double exposureOf(PlayerLine line, PlayerMetric metric) {
        switch (metric) {
            case PASS_COMPLETION: return line.passes;
            case XG_PER100_TEAM_PASSES: return line.teamPasses;
            case PRESSURES_PER100_OPP_PASSES: return line.opponentPasses;
            default: return line.minutes;
        }
    }

    private static double priorOf(PlayerMetric metric) {
        switch (metric) {
            case PASS_COMPLETION:
            case XG_PER100_TEAM_PASSES:
            case PRESSURES_PER100_OPP_PASSES:
                return SHRINKAGE_PRIOR_PASSES;
            default:
                return SHRINKAGE_PRIOR_MINUTES;
        }
    }

    /** Pull a rate toward the role mean; weight grows with exposure. */
    static double shrink(double value, double exposure, double roleMean,
                         double prior) {
        if (!Double.isFinite(value) || !Double.isFinite(roleMean)
                || exposure <= 0 || prior <= 0) return Double.NaN;
        return (value * exposure + roleMean * prior) / (exposure + prior);
    }

    static final class ShrunkPercentile {
        final boolean valid;
        final PlayerMetric metric;
        final String subjectLabel;
        final Role role;
        /** Cohort lines ranked against, subject excluded. */
        final int n;
        final double subjectMinutes;
        final double rawValue;
        final double shrunkValue;
        final double roleMean;
        /** Share of the read coming from the subject's own exposure. */
        final double ownWeight;
        final BenchmarkDistribution.Result rank;
        final String refusalEn;
        final String refusalDe;

        ShrunkPercentile(boolean valid, PlayerMetric metric, String subjectLabel,
                         Role role, int n, double subjectMinutes, double rawValue,
                         double shrunkValue, double roleMean, double ownWeight,
                         BenchmarkDistribution.Result rank,
                         String refusalEn, String refusalDe) {
            this.valid = valid;
            this.metric = metric;
            this.subjectLabel = subjectLabel;
            this.role = role;
            this.n = n;
            this.subjectMinutes = subjectMinutes;
            this.rawValue = rawValue;
            this.shrunkValue = shrunkValue;
            this.roleMean = roleMean;
            this.ownWeight = ownWeight;
            this.rank = rank;
            this.refusalEn = refusalEn;
            this.refusalDe = refusalDe;
        }

        /** LOW / MEDIUM / HIGH from cohort size and subject exposure. */
        String confidence() {
            if (!valid) return "NONE";
            if (n >= 30 && subjectMinutes >= 900) return "HIGH";
            if (n >= 15 && subjectMinutes >= 450) return "MEDIUM";
            return "LOW";
        }

        String reading(boolean german) {
            if (!valid) return german ? refusalDe : refusalEn;
            long own = Math.round(100 * ownWeight);
            if (german) {
                return subjectLabel + ": " + metric.label(true) + " roh "
                        + fmt(rawValue) + ", zur Rollenmitte geschrumpft "
                        + fmt(shrunkValue) + " (Rollenmittel " + fmt(roleMean)
                        + ", eigenes Gewicht " + own + "% bei "
                        + Math.round(subjectMinutes) + " Minuten; Prior "
                        + (int) priorOf(metric) + " ASSUMED) = "
                        + Math.round(rank.percentile) + ". Perzentil ["
                        + Math.round(rank.percentileLow) + "–"
                        + Math.round(rank.percentileHigh) + "] gegen n=" + n
                        + " importierte " + role.label(true)
                        + " (Subjekt ausgeschlossen), Sicherheit "
                        + confidence() + ". Kleine Stichprobe wird zur "
                        + "Rollenmitte gezogen statt extrem zu lesen; kein "
                        + "Ligaperzentil, Rollenvorlage unvalidiert.";
            }
            return subjectLabel + ": " + metric.label(false) + " raw "
                    + fmt(rawValue) + ", shrunk toward the role mean "
                    + fmt(shrunkValue) + " (role mean " + fmt(roleMean)
                    + ", own weight " + own + "% at "
                    + Math.round(subjectMinutes) + " minutes; prior "
                    + (int) priorOf(metric) + " ASSUMED) = "
                    + Math.round(rank.percentile) + "th percentile ["
                    + Math.round(rank.percentileLow) + "–"
                    + Math.round(rank.percentileHigh) + "] vs n=" + n
                    + " imported " + role.label(false)
                    + " (subject excluded), confidence " + confidence()
                    + ". Small samples are pulled to the role mean instead "
                    + "of reading extreme; not a league percentile, role "
                    + "template unvalidated.";
        }
    }

    /**
     * Percentile with shrinkage: subject and every cohort line are
     * pulled toward the role mean by their own exposure before ranking,
     * so a 35-minute cameo cannot buy a top percentile. Refuses below
     * {@link BenchmarkDistribution#MIN_COHORT} cohort lines, below the
     * subject minutes floor, or without a finite subject value.
     */
    static ShrunkPercentile shrunkRolePercentile(
            Pool pool, PlayerLine subject, PlayerMetric metric) {
        String label = subject == null ? ""
                : subject.player + " (" + subject.team + ")";
        Role role = subject == null ? Role.UNKNOWN : subject.role;
        List<PlayerLine> cohort = new ArrayList<>();
        if (pool != null && subject != null && role != Role.UNKNOWN) {
            for (PlayerLine line : pool.roleLines(role, MIN_COHORT_MINUTES)) {
                if (!line.key().equals(subject.key())
                        && Double.isFinite(line.value(metric))) cohort.add(line);
            }
        }
        double raw = subject == null ? Double.NaN : subject.value(metric);
        String whyEn;
        String whyDe;
        if (subject == null || role == Role.UNKNOWN) {
            whyEn = "Percentile refused: no subject with a known role.";
            whyDe = "Perzentil abgelehnt: kein Subjekt mit bekannter Rolle.";
        } else if (subject.minutes < MIN_SUBJECT_MINUTES
                || !Double.isFinite(raw)) {
            whyEn = "Percentile refused: " + subject.player + " has "
                    + Math.round(subject.minutes) + " pooled minutes / no "
                    + "finite " + metric.label(false) + " (need "
                    + (int) MIN_SUBJECT_MINUTES + " minutes).";
            whyDe = "Perzentil abgelehnt: " + subject.player + " hat "
                    + Math.round(subject.minutes)
                    + " gepoolte Minuten / keinen endlichen Wert für "
                    + metric.label(true) + " (nötig "
                    + (int) MIN_SUBJECT_MINUTES + " Minuten).";
        } else if (cohort.size() < BenchmarkDistribution.MIN_COHORT) {
            whyEn = "Percentile refused: only n=" + cohort.size()
                    + " imported " + role.label(false) + " with at least "
                    + (int) MIN_COHORT_MINUTES + " minutes (need "
                    + BenchmarkDistribution.MIN_COHORT
                    + ", subject excluded). No shipped cohort exists; "
                    + "import more matches of this role.";
            whyDe = "Perzentil abgelehnt: nur n=" + cohort.size()
                    + " importierte " + role.label(true) + " mit mindestens "
                    + (int) MIN_COHORT_MINUTES + " Minuten (nötig "
                    + BenchmarkDistribution.MIN_COHORT
                    + ", Subjekt ausgeschlossen). Es gibt keine "
                    + "mitgelieferte Kohorte; mehr Spiele dieser Rolle "
                    + "importieren.";
        } else {
            whyEn = "";
            whyDe = "";
        }
        if (!whyEn.isEmpty()) {
            return new ShrunkPercentile(false, metric, label, role,
                    cohort.size(), subject == null ? 0 : subject.minutes,
                    raw, Double.NaN, Double.NaN, 0, null, whyEn, whyDe);
        }
        double sum = 0;
        for (PlayerLine line : cohort) sum += line.value(metric);
        double roleMean = sum / cohort.size();
        double prior = priorOf(metric);
        double exposure = exposureOf(subject, metric);
        double shrunk = shrink(raw, exposure, roleMean, prior);
        List<BenchmarkDistribution.Entry> entries = new ArrayList<>();
        for (PlayerLine line : cohort) {
            entries.add(new BenchmarkDistribution.Entry(
                    line.player + " (" + line.team + ")",
                    shrink(line.value(metric), exposureOf(line, metric),
                            roleMean, prior),
                    line.minutes));
        }
        BenchmarkDistribution.Result rank = BenchmarkDistribution.rank(
                metric.en, metric.de, label, shrunk,
                "imported-pool " + role.label(false) + ", shrunk rates, "
                        + "subject excluded; not a league cohort",
                entries, metric.higherBetter, 0.0);
        return new ShrunkPercentile(rank.valid, metric, label, role,
                cohort.size(), subject.minutes, raw, shrunk, roleMean,
                exposure / (exposure + prior), rank,
                rank.valid ? "" : rank.reasonEn,
                rank.valid ? "" : rank.reasonDe);
    }

    /** Import-pool readiness: which roles can be read, which refuse. */
    static final class PoolReadiness {
        final int matchesUsed;
        final int matchesExcludedTruncated;
        final int totalLines;
        final int unknownRole;
        /** Usable lines (>= cohort minutes) per role, UNKNOWN excluded. */
        final Map<Role, Integer> usableByRole;
        final int rolesReady;

        PoolReadiness(Pool pool) {
            this.matchesUsed = pool == null ? 0 : pool.matchesUsed;
            this.matchesExcludedTruncated = pool == null ? 0
                    : pool.matchesExcludedTruncated;
            this.totalLines = pool == null ? 0 : pool.lines.size();
            this.unknownRole = pool == null ? 0 : pool.playersUnknownRole;
            Map<Role, Integer> counts = new LinkedHashMap<>();
            int ready = 0;
            for (Role role : Role.values()) {
                if (role == Role.UNKNOWN) continue;
                int usable = pool == null ? 0
                        : pool.roleLines(role, MIN_COHORT_MINUTES).size();
                counts.put(role, usable);
                // +1: the subject sits inside the pool, cohort excludes it.
                if (usable >= BenchmarkDistribution.MIN_COHORT + 1) ready++;
            }
            this.usableByRole = Collections.unmodifiableMap(counts);
            this.rolesReady = ready;
        }

        boolean anyReady() {
            return rolesReady > 0;
        }

        String verdict() {
            if (rolesReady >= 4) return "READY";
            return rolesReady > 0 ? "PARTIAL" : "REFUSED";
        }

        String reading(boolean german) {
            StringBuilder sb = new StringBuilder();
            sb.append(german
                    ? "Spieler-Kohortenpool " + verdict() + ": "
                            + matchesUsed + " importierte Spiele gepoolt ("
                            + matchesExcludedTruncated
                            + " gekürzte ausgeschlossen), " + totalLines
                            + " Spielerzeilen, " + unknownRole
                            + " unbekannte Rolle. Nutzbar (mindestens "
                            + (int) MIN_COHORT_MINUTES + " Minuten) je Rolle: "
                    : "Player cohort pool " + verdict() + ": " + matchesUsed
                            + " imported matches pooled ("
                            + matchesExcludedTruncated
                            + " trimmed excluded), " + totalLines
                            + " player lines, " + unknownRole
                            + " unknown role. Usable (at least "
                            + (int) MIN_COHORT_MINUTES
                            + " minutes) per role: ");
            boolean first = true;
            for (Map.Entry<Role, Integer> e : usableByRole.entrySet()) {
                if (!first) sb.append(", ");
                first = false;
                sb.append(e.getKey().label(german)).append(" ")
                        .append(e.getValue());
                int need = BenchmarkDistribution.MIN_COHORT + 1 - e.getValue();
                if (need > 0) {
                    sb.append(german ? " (noch " + need + " nötig)"
                            : " (need " + need + " more)");
                }
            }
            sb.append(german
                    ? ". Perzentil/Ähnlichkeit lesen nur bereite Rollen und "
                            + "lehnen sonst mit Zählung ab; importierter "
                            + "Pool, keine Ligakohorte, keine mitgelieferte "
                            + "Spielerkohorte."
                    : ". Percentile/similarity read ready roles only and "
                            + "refuse with counts otherwise; imported pool, "
                            + "not a league cohort, no shipped player "
                            + "cohort.");
            return sb.toString();
        }
    }

    static PoolReadiness validatePool(Pool pool) {
        return new PoolReadiness(pool);
    }

    /**
     * Deterministic synthetic forwards for learning the read. Names are
     * EXAMPLE-nn, values are a stated formula, and every reading carries
     * {@link #DEMO_LABEL}; this is never a measurement of real players.
     */
    static Pool demoPool() {
        List<PlayerLine> lines = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            double minutes = 270.0 + 90.0 * i;
            int shots = 4 + 3 * i;
            lines.add(new PlayerLine(
                    "EXAMPLE-" + (i < 10 ? "0" : "") + i, DEMO_LABEL,
                    Role.FORWARD, "Center Forward", 3 + i, minutes,
                    false, false, 120 + 40 * i, 90 + 31 * i, 6 + 2 * i,
                    8 + 3 * i, 3 + i, shots, 0.18 * shots, 900 + 200 * i,
                    800 + 180 * i));
        }
        return new Pool(lines, 0, 0, 0);
    }

    static String demoCohortReading(boolean german) {
        Pool demo = demoPool();
        PlayerLine subject = demo.find("EXAMPLE-09", DEMO_LABEL);
        ShrunkPercentile pct = shrunkRolePercentile(
                demo, subject, PlayerMetric.XG_PER90);
        Similarity sim = similarPlayers(demo, "EXAMPLE-09", DEMO_LABEL, 3);
        String body = pct.reading(german) + " " + sim.reading(german);
        return german
                ? DEMO_LABEL + " — synthetische Beispielkohorte (12 "
                        + "erfundene EXAMPLE-Zeilen, Formelwerte, keine "
                        + "echten Spieler, keine Messung), nur zum Lernen "
                        + "der Lesart: " + body + " " + DEMO_LABEL
                        + ": durch importierte Spiele ersetzen, bevor "
                        + "irgendetwas daraus geschlossen wird."
                : DEMO_LABEL + " — synthetic demo cohort (12 invented "
                        + "EXAMPLE lines, formula values, not real players, "
                        + "not a measurement), for learning the read only: "
                        + body + " " + DEMO_LABEL
                        + ": replace with imported matches before drawing "
                        + "any conclusion from it.";
    }

    /**
     * Possession-adjusted rates beside the raw per-90, descriptive:
     * the denominator is team/opponent passes in matches the player
     * appeared in (an exposure proxy — the file does not say the
     * player was on the pitch for every one of those passes).
     */
    static String possessionAdjustedReading(PlayerLine line, boolean german) {
        if (line == null) {
            return german ? "Keine besitzbereinigte Rate: kein Spieler."
                    : "No possession-adjusted rate: no player.";
        }
        double xgPer100 = line.value(PlayerMetric.XG_PER100_TEAM_PASSES);
        double pressPer100 = line.value(
                PlayerMetric.PRESSURES_PER100_OPP_PASSES);
        if (!Double.isFinite(xgPer100) && !Double.isFinite(pressPer100)) {
            return german
                    ? "Besitzbereinigte Raten für " + line.player
                            + " abgelehnt: " + line.teamPasses
                            + " Teampässe / " + line.opponentPasses
                            + " Gegnerpässe in seinen Spielen (nötig je "
                            + MIN_TEAM_PASSES + ")."
                    : "Possession-adjusted rates refused for " + line.player
                            + ": " + line.teamPasses + " team passes / "
                            + line.opponentPasses + " opponent passes in "
                            + "their matches (need " + MIN_TEAM_PASSES
                            + " each).";
        }
        return german
                ? line.player + " besitzbereinigt (beschreibend): "
                        + fmt(xgPer100) + " xG pro 100 Teampässe ("
                        + line.teamPasses + " Pässe; roh "
                        + fmt(line.value(PlayerMetric.XG_PER90))
                        + " xG pro 90), " + fmt(pressPer100)
                        + " Pressing-Aktionen pro 100 Gegnerpässe ("
                        + line.opponentPasses + "). Nenner sind Pässe in "
                        + "Spielen mit Einsatz — Näherung, keine "
                        + "Einsatzminuten-Korrektur und kein Kausalmodell."
                : line.player + " possession-adjusted (descriptive): "
                        + fmt(xgPer100) + " xG per 100 team passes ("
                        + line.teamPasses + " passes; raw "
                        + fmt(line.value(PlayerMetric.XG_PER90))
                        + " xG per 90), " + fmt(pressPer100)
                        + " pressures per 100 opponent passes ("
                        + line.opponentPasses + "). Denominators are "
                        + "passes in matches the player appeared in — an "
                        + "exposure proxy, not a minutes correction or a "
                        + "causal model.";
    }

}
