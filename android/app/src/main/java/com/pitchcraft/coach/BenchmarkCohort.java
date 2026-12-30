package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Cohort builders for {@link BenchmarkDistribution} (state-of-art lane E,
 * 22 Dec 2026): the screen-facing half the engine deliberately left out.
 *
 * <p>Three builders, each with provenance in its label, none inventing data:
 * <ul>
 *   <li>{@link #fromImportedMatches} — one team-match line per team per
 *       imported event match in {@link StatsBombStore}, computed with the
 *       existing {@link StatsBombAnalysis} definitions. Score-only catalogue
 *       matches carry no event metrics, so they are NOT a cohort source here;
 *       a catalogue line must first be imported as events. Trimmed
 *       (truncated) matches and unreadable metrics enter as non-finite
 *       entries so the engine excludes and counts them, never silently.</li>
 *   <li>{@link #parseManual} — the coach's own typed values, labelled manual.
 *       Unparseable lines are returned as errors with line numbers, never
 *       dropped quietly.</li>
 *   <li>{@link #sample} — a deterministic illustrative cohort, labelled
 *       SAMPLE / BEISPIEL in every label, headline and CSV row. It exists so
 *       the screen can be learned before eight real lines exist; it is never
 *       presented as real teams.</li>
 * </ul>
 *
 * <p>Metrics are only ones Trequo already computes (provider xG/shots/pass
 * counts, Trequo-computed PPDA and field tilt, progressive passes,
 * pressures). PPDA is lower-is-better; every other metric here is
 * higher-is-better. Pure Java, no Android classes.
 */
final class BenchmarkCohort {

    private BenchmarkCohort() {
    }

    enum Metric {
        XG("Team xG per match", "Team-xG pro Spiel", true),
        SHOTS("Shots per match", "Schüsse pro Spiel", true),
        PASS_COMPLETION("Pass completion %", "Passquote %", true),
        PPDA("PPDA (lower presses harder)", "PPDA (niedriger presst härter)", false),
        FIELD_TILT("Field tilt %", "Field Tilt %", true),
        PROGRESSIVE_PASSES("Progressive passes per match",
                "Progressive Pässe pro Spiel", true),
        PRESSURES("Pressures per match", "Pressing-Aktionen pro Spiel", true);

        final String en;
        final String de;
        final boolean higherBetter;

        Metric(String en, String de, boolean higherBetter) {
            this.en = en;
            this.de = de;
            this.higherBetter = higherBetter;
        }

        String label(boolean german) {
            return german ? de : en;
        }

        static Metric fromName(String name) {
            if (name != null) {
                for (Metric m : values()) if (m.name().equals(name)) return m;
            }
            return XG;
        }
    }

    enum Source {IMPORTED, IMPORTED_ADJUSTED, MANUAL, SAMPLE}

    static Source sourceFromName(String name) {
        if (name != null) {
            for (Source s : Source.values()) if (s.name().equals(name)) return s;
        }
        return Source.IMPORTED;
    }

    /** A built cohort plus its provenance labels and any parse errors. */
    static final class Cohort {
        final Source source;
        final Metric metric;
        final List<BenchmarkDistribution.Entry> entries;
        final String labelEn;
        final String labelDe;
        final List<String> errors;

        Cohort(Source source, Metric metric,
               List<BenchmarkDistribution.Entry> entries,
               String labelEn, String labelDe, List<String> errors) {
            this.source = source;
            this.metric = metric;
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
            this.labelEn = labelEn;
            this.labelDe = labelDe;
            this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
        }

        String label(boolean german) {
            return german ? labelDe : labelEn;
        }

        /** Rank a subject against this cohort via the existing engine. */
        BenchmarkDistribution.Result rank(String subjectLabel, double subjectValue) {
            return BenchmarkDistribution.rank(metric.en, metric.de, subjectLabel,
                    subjectValue, labelEn, entries, metric.higherBetter, 0.0);
        }

        /**
         * D-14: when the subject was picked from a cohort line, that line is
         * excluded from the cohort (no self-inclusion); n drops by one and
         * the label says so. No matching line = plain rank.
         */
        BenchmarkDistribution.Result rankExcludingSubject(String subjectLabel,
                double subjectValue) {
            List<BenchmarkDistribution.Entry> rest = new ArrayList<>();
            boolean excluded = false;
            for (BenchmarkDistribution.Entry e : entries) {
                if (!excluded && subjectLabel != null
                        && subjectLabel.equals(e.label)) { excluded = true; continue; }
                rest.add(e);
            }
            if (!excluded) return rank(subjectLabel, subjectValue);
            return BenchmarkDistribution.rank(metric.en, metric.de, subjectLabel,
                    subjectValue, labelEn + " (subject line excluded from cohort)",
                    rest, metric.higherBetter, 0.0);
        }
    }

    // ---- imported event matches -------------------------------------------

    /**
     * One entry per team per match. Exposure is 1 match per line; the two
     * lines of one match are not independent, which the label states.
     * A truncated match contributes non-finite entries (excluded + counted
     * by the engine) because its counts are the sample's, not the match's.
     */
    static Cohort fromImportedMatches(List<StatsBombStore.Match> matches, Metric metric) {
        List<BenchmarkDistribution.Entry> entries = new ArrayList<>();
        int matchCount = 0;
        if (matches != null) {
            for (StatsBombStore.Match match : matches) {
                if (match == null) continue;
                matchCount++;
                for (String team : new String[]{match.homeTeam, match.awayTeam}) {
                    if (team == null || team.trim().isEmpty()) continue;
                    double value = match.truncated
                            ? Double.NaN : metricValue(match, team, metric);
                    entries.add(new BenchmarkDistribution.Entry(
                            entryLabel(match, team), value, 1.0));
                }
            }
        }
        String en = "imported event matches, team-match lines ("
                + matchCount + " matches on device; both teams per match, "
                + "so lines are not independent; NOT opponent-strength adjusted)";
        String de = "importierte Ereignis-Spiele, Team-Spiel-Zeilen ("
                + matchCount + " Spiele auf dem Gerät; beide Teams pro Spiel, "
                + "Zeilen sind nicht unabhängig; NICHT gegnerbereinigt)";
        return new Cohort(Source.IMPORTED, metric, entries, en, de,
                Collections.<String>emptyList());
    }

    /**
     * D-16 opponent-adjusted imported cohort (offensive volume metrics only):
     * each line is scaled by poolMean / opponentPrior, where the opponent
     * prior is that opponent's mean metric-against in OTHER imported
     * matches, shrunk toward the pool mean. Shrinkage k is fitted by
     * leave-one-match-out CV (StatsBombAnalysis.fitShrinkageK) when the
     * pool carries at least 12 predictable lines, else ASSUMED k=3; the
     * cohort label says which. Lines whose opponent has fewer than
     * MIN_OPPONENT_MATCHES (3, unified with DataDepth) other matches
     * enter non-finite (excluded and counted). Descriptive prior.
     */
    static Cohort fromImportedMatchesAdjusted(List<StatsBombStore.Match> matches,
                                              Metric metric) {
        List<BenchmarkDistribution.Entry> entries = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        boolean adjustable = metric == Metric.XG || metric == Metric.SHOTS
                || metric == Metric.PROGRESSIVE_PASSES || metric == Metric.PRESSURES;
        if (!adjustable) {
            errors.add("Opponent adjustment is not defined for " + metric.en
                    + " (rate/pressing metrics need a different prior); "
                    + "lines are excluded, not faked.");
        }
        List<StatsBombStore.Match> usable = new ArrayList<>();
        if (matches != null) {
            for (StatsBombStore.Match m : matches) {
                if (m != null && !m.truncated && m.events != null) usable.add(m);
            }
        }
        double poolSum = 0;
        int poolLines = 0;
        // Lane C: per-match sums so each line's pool mean can exclude
        // its own match (leave-one-match-out, matching opponentRows).
        // The old pool mean included the subject match, shrinking
        // every adjusted line toward itself.
        java.util.Map<StatsBombStore.Match, double[]> matchSums =
                new java.util.IdentityHashMap<>();
        for (StatsBombStore.Match m : usable) {
            double[] own = new double[2];
            for (String t : new String[]{m.homeTeam, m.awayTeam}) {
                if (t == null || t.trim().isEmpty()) continue;
                double v = metricValue(m, t, metric);
                if (Double.isFinite(v)) {
                    poolSum += v; poolLines++;
                    own[0] += v; own[1]++;
                }
            }
            matchSums.put(m, own);
        }
        double[] fittedK = adjustable
                ? StatsBombAnalysis.fitShrinkageK(
                        opponentRows(usable, metric)) : null;
        double shrinkK = fittedK == null
                ? StatsBombAnalysis.ASSUMED_SHRINKAGE_K : fittedK[0];
        for (StatsBombStore.Match match : usable) {
            for (String team : new String[]{match.homeTeam, match.awayTeam}) {
                if (team == null || team.trim().isEmpty()) continue;
                double value = Double.NaN;
                double[] ownSums = matchSums.get(match);
                double looLines = poolLines - (ownSums == null ? 0 : ownSums[1]);
                double poolMean = looLines > 0
                        ? (poolSum - (ownSums == null ? 0 : ownSums[0]))
                                / looLines
                        : Double.NaN;
                if (adjustable && Double.isFinite(poolMean) && poolMean > 0) {
                    String opponent = team.equals(match.homeTeam)
                            ? match.awayTeam : match.homeTeam;
                    double oppSum = 0;
                    int oppMatches = 0;
                    for (StatsBombStore.Match other : usable) {
                        if (other == match) continue;
                        if (opponent == null || !(opponent.equals(other.homeTeam)
                                || opponent.equals(other.awayTeam))) continue;
                        String third = opponent.equals(other.homeTeam)
                                ? other.awayTeam : other.homeTeam;
                        double against = metricValue(other, third, metric);
                        if (Double.isFinite(against)) {
                            oppSum += against;
                            oppMatches++;
                        }
                    }
                    double raw = metricValue(match, team, metric);
                    if (oppMatches >= StatsBombAnalysis.MIN_OPPONENT_MATCHES
                            && Double.isFinite(raw)) {
                        double prior = (oppSum + shrinkK * poolMean)
                                / (oppMatches + shrinkK);
                        if (prior > 0) value = raw * poolMean / prior;
                    }
                }
                entries.add(new BenchmarkDistribution.Entry(
                        entryLabel(match, team) + " · opp-adjusted", value, 1.0));
            }
        }
        String kEn = fittedK == null
                ? "ASSUMED shrinkage k=3 (pool too thin to fit k)"
                : "shrinkage k=" + StatsBombAnalysis.trimK(shrinkK)
                        + " fitted by leave-one-match-out CV on "
                        + (int) fittedK[3] + " lines (LOO MSE "
                        + String.format(Locale.ROOT, "%.3f", fittedK[1])
                        + " vs k=3 "
                        + String.format(Locale.ROOT, "%.3f", fittedK[2]) + ")";
        String kDe = fittedK == null
                ? "ANGENOMMENE Schrumpfung k=3 (Pool zu dünn, um k anzupassen)"
                : "Schrumpfung k=" + StatsBombAnalysis.trimK(shrinkK)
                        + " per Leave-one-match-out-CV angepasst (" 
                        + (int) fittedK[3] + " Zeilen)";
        String en = "imported event matches, opponent-adjusted team-match lines ("
                + usable.size() + " matches; " + kEn + ", opponent "
                + "prior from other imported matches, pool mean "
                + "excludes the subject match (leave-one-match-out), "
                + "lines with <"
                + StatsBombAnalysis.MIN_OPPONENT_MATCHES + " opponent "
                + "matches excluded and counted)";
        String de = "importierte Ereignis-Spiele, gegnerbereinigte "
                + "Team-Spiel-Zeilen (" + usable.size() + " Spiele; " + kDe
                + ", Gegner-Prior aus anderen importierten "
                + "Spielen, Poolmittel ohne das Subjektspiel "
                + "(Leave-one-match-out), Zeilen mit <"
                + StatsBombAnalysis.MIN_OPPONENT_MATCHES
                + " Gegnerspielen ausgeschlossen und gezählt)";
        return new Cohort(Source.IMPORTED_ADJUSTED, metric, entries, en, de, errors);
    }

    /** LOO rows {oppSumOther, oppMatchesOther, poolMeanOther, actual}
     *  for one metric, for StatsBombAnalysis.fitShrinkageK. */
    private static List<double[]> opponentRows(
            List<StatsBombStore.Match> usable, Metric metric) {
        List<double[]> rows = new ArrayList<>();
        for (StatsBombStore.Match match : usable) {
            for (String team : new String[]{match.homeTeam, match.awayTeam}) {
                if (team == null || team.trim().isEmpty()) continue;
                String opponent = team.equals(match.homeTeam)
                        ? match.awayTeam : match.homeTeam;
                if (opponent == null || opponent.trim().isEmpty()) continue;
                double oppSum = 0;
                int oppMatches = 0;
                double poolSum = 0;
                int poolLines = 0;
                for (StatsBombStore.Match other : usable) {
                    if (other == match) continue;
                    for (String t : new String[]{other.homeTeam, other.awayTeam}) {
                        if (t == null || t.trim().isEmpty()) continue;
                        String third = t.equals(other.homeTeam)
                                ? other.awayTeam : other.homeTeam;
                        double v = metricValue(other, third, metric);
                        if (Double.isFinite(v)) {
                            poolSum += v;
                            poolLines++;
                        }
                    }
                    if (opponent.equals(other.homeTeam)
                            || opponent.equals(other.awayTeam)) {
                        String third = opponent.equals(other.homeTeam)
                                ? other.awayTeam : other.homeTeam;
                        double against = metricValue(other, third, metric);
                        if (Double.isFinite(against)) {
                            oppSum += against;
                            oppMatches++;
                        }
                    }
                }
                double actual = metricValue(match, team, metric);
                if (oppMatches >= StatsBombAnalysis.MIN_OPPONENT_MATCHES
                        && poolLines > 0 && Double.isFinite(actual)) {
                    rows.add(new double[]{oppSum, oppMatches,
                            poolSum / poolLines, actual});
                }
            }
        }
        return rows;
    }

    private static String entryLabel(StatsBombStore.Match match, String team) {
        StringBuilder sb = new StringBuilder(team.trim());
        if (match.competition != null && !match.competition.trim().isEmpty()) {
            sb.append(" · ").append(match.competition.trim());
            if (match.season != null && !match.season.trim().isEmpty()) {
                sb.append(' ').append(match.season.trim());
            }
        }
        if (match.date != null && !match.date.trim().isEmpty()) {
            sb.append(" · ").append(match.date.trim());
        }
        if (match.sample) sb.append(" · bundled sample");
        if (match.truncated) sb.append(" · trimmed, excluded");
        return sb.toString();
    }

    /** Existing definitions only; NaN when the metric is unreadable here. */
    static double metricValue(StatsBombStore.Match match, String team, Metric metric) {
        List<StatsBombStore.Event> events = match.events;
        switch (metric) {
            case XG:
                return StatsBombAnalysis.providerCounts(events, team).xg;
            case SHOTS:
                return StatsBombAnalysis.providerCounts(events, team).shots;
            case PASS_COMPLETION: {
                StatsBombAnalysis.TeamCounts counts =
                        StatsBombAnalysis.providerCounts(events, team);
                return counts.passes == 0 ? Double.NaN
                        : 100.0 * counts.completePasses / counts.passes;
            }
            case PPDA: {
                StatsBombAnalysis.Ppda ppda = StatsBombAnalysis.ppda(events, team);
                return ppda.readable ? ppda.value : Double.NaN;
            }
            case FIELD_TILT: {
                StatsBombAnalysis.FieldTilt tilt =
                        StatsBombAnalysis.fieldTilt(events, team);
                return tilt.defined ? tilt.tilt * 100.0 : Double.NaN;
            }
            case PROGRESSIVE_PASSES:
                return StatsBombAnalysis.progressivePasses(events, team).size();
            case PRESSURES:
                return StatsBombAnalysis.pressures(events, team).size();
            default:
                return Double.NaN;
        }
    }

    // ---- manual values ------------------------------------------------------

    static final int MAX_MANUAL_ENTRIES = 500;

    /**
     * Parse typed cohort values, one per line:
     * {@code Label; 1,23} or {@code Label, 1.23} or a bare {@code 1.23}
     * (auto-labelled "Manual 1", ...). An optional third field is exposure
     * (minutes/matches). Blank lines and {@code #} comments are skipped;
     * anything else unparseable is an error naming its line, never a
     * silent drop. The cohort is labelled manual with the coach's own
     * cohort name, so a typed pool can never pose as imported data.
     */
    static Cohort parseManual(String text, String cohortName, Metric metric) {
        List<BenchmarkDistribution.Entry> entries = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        String name = cohortName == null || cohortName.trim().isEmpty()
                ? "manual cohort" : cohortName.trim();
        if (text != null) {
            String[] lines = text.split("\\R", -1);
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (entries.size() >= MAX_MANUAL_ENTRIES) {
                    errors.add("line " + (i + 1) + ": over the "
                            + MAX_MANUAL_ENTRIES + "-entry limit, not read");
                    break;
                }
                BenchmarkDistribution.Entry entry =
                        parseManualLine(line, entries.size() + 1);
                if (entry == null) {
                    errors.add("line " + (i + 1) + ": could not read \"" + line
                            + "\" (want: Label; value)");
                } else {
                    entries.add(entry);
                }
            }
        }
        return new Cohort(Source.MANUAL, metric, entries,
                "manual values typed by the coach: " + name,
                "manuell eingetragene Werte des Trainers: " + name, errors);
    }

    private static BenchmarkDistribution.Entry parseManualLine(String line, int ordinal) {
        String[] parts = line.contains(";") ? line.split(";", -1)
                : line.split(",", -1);
        // "Label, 1.23" splits in two; a German decimal "1,23" also splits
        // in two but its left half is numeric, which tells them apart.
        String label;
        String valueText;
        String exposureText = null;
        if (parts.length == 1) {
            label = "Manual " + ordinal;
            valueText = parts[0];
        } else if (parts.length == 2 && parseNumber(parts[0]) != null
                && !line.contains(";")) {
            label = "Manual " + ordinal;
            valueText = parts[0] + "." + parts[1];
        } else if (parts.length == 2 || parts.length == 3) {
            label = parts[0].trim();
            valueText = parts[1];
            if (parts.length == 3) exposureText = parts[2];
            if (label.isEmpty()) label = "Manual " + ordinal;
        } else {
            return null;
        }
        Double value = parseNumber(valueText);
        if (value == null) return null;
        double exposure = Double.NaN;
        if (exposureText != null) {
            Double parsed = parseNumber(exposureText);
            if (parsed == null) return null;
            exposure = parsed;
        }
        return new BenchmarkDistribution.Entry(label, value, exposure);
    }

    /** Accepts 1.23 and 1,23; rejects text, NaN and infinities. */
    static Double parseNumber(String raw) {
        if (raw == null) return null;
        String s = raw.trim().replace(',', '.');
        if (s.isEmpty()) return null;
        try {
            double v = Double.parseDouble(s);
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---- labelled sample ----------------------------------------------------

    /**
     * Deterministic illustrative values so the screen can be learned.
     * Every label says SAMPLE; these are not real teams or matches.
     */
    static Cohort sample(Metric metric) {
        double[] base = {0.62, 0.88, 1.05, 1.21, 1.34, 1.47,
                1.58, 1.72, 1.90, 2.08, 2.31, 2.64};
        // D-14: plausible per-metric ranges, never impossible values
        // (the old scale put pass completion at 110.9%).
        double lo, hi;
        switch (metric) {
            case SHOTS: lo = 6; hi = 21; break;
            case PASS_COMPLETION: lo = 58; hi = 92; break;
            case PPDA: lo = 6; hi = 18; break;
            case FIELD_TILT: lo = 32; hi = 68; break;
            case PROGRESSIVE_PASSES: lo = 12; hi = 48; break;
            case PRESSURES: lo = 40; hi = 180; break;
            case XG:
            default: lo = 0.4; hi = 2.8; break;
        }
        List<BenchmarkDistribution.Entry> entries = new ArrayList<>();
        for (int i = 0; i < base.length; i++) {
            double frac = (base[i] - base[0]) / (base[base.length - 1] - base[0]);
            entries.add(new BenchmarkDistribution.Entry(
                    "SAMPLE " + (i + 1) + " (illustrative, not a real team)",
                    lo + frac * (hi - lo), Double.NaN));
        }
        return new Cohort(Source.SAMPLE, metric, entries,
                "SAMPLE cohort (illustrative values, not real teams)",
                "BEISPIEL-Vergleichsgruppe (anschauliche Werte, keine echten Teams)",
                Collections.<String>emptyList());
    }

    // ---- chart text alternative + CSV --------------------------------------

    /**
     * TalkBack text alternative for the beeswarm: everything the dots show,
     * in words — headline, spread, exclusions and the subject marker.
     */
    static String chartTextAlternative(BenchmarkDistribution.Result result,
                                       boolean german) {
        if (!result.valid) {
            return german ? result.headlineDe() : result.headlineEn();
        }
        StringBuilder sb = new StringBuilder();
        sb.append(german ? result.headlineDe() : result.headlineEn());
        if (german) {
            sb.append(String.format(Locale.ROOT,
                    " Verteilung: Median %s, mittlere Hälfte %s bis %s, "
                            + "10. bis 90. Perzentil der Werte %s bis %s. "
                            + "%d nutzbare Einträge, %d ausgeschlossen "
                            + "(%d fehlend, %d zu wenig Einsatzzeit). "
                            + "Der markierte Wert ist %s mit %s.",
                    num(result.median), num(result.q1), num(result.q3),
                    num(result.p10), num(result.p90), result.n,
                    result.excludedMissing + result.excludedExposure,
                    result.excludedMissing, result.excludedExposure,
                    result.subjectLabel, num(result.subjectValue)));
        } else {
            sb.append(String.format(Locale.ROOT,
                    " Distribution: median %s, middle half %s to %s, "
                            + "10th to 90th percentile of values %s to %s. "
                            + "%d usable entries, %d excluded "
                            + "(%d missing, %d below exposure floor). "
                            + "The marked value is %s at %s.",
                    num(result.median), num(result.q1), num(result.q3),
                    num(result.p10), num(result.p90), result.n,
                    result.excludedMissing + result.excludedExposure,
                    result.excludedMissing, result.excludedExposure,
                    result.subjectLabel, num(result.subjectValue)));
        }
        return sb.toString();
    }

    /** CSV document reusing the engine's row, with cohort provenance. */
    static String csvDocument(Cohort cohort, BenchmarkDistribution.Result result) {
        StringBuilder sb = new StringBuilder();
        sb.append("subject,metric,subject_value,percentile,percentile_low,"
                + "percentile_high,n,cohort,reliability,method\n");
        sb.append(result.csvRow()).append('\n');
        sb.append("# cohort source: ").append(cohort.source.name())
                .append("; ").append(cohort.labelEn).append('\n');
        sb.append("cohort_label,cohort_value,exposure\n");
        for (BenchmarkDistribution.Entry e : cohort.entries) {
            sb.append(csv(e.label)).append(',')
                    .append(Double.isFinite(e.value) ? num(e.value) : "")
                    .append(',')
                    .append(Double.isFinite(e.exposure) ? num(e.exposure) : "")
                    .append('\n');
        }
        return sb.toString();
    }

    private static String csv(String s) {
        return "\"" + (s == null ? "" : s).replace("\"", "\"\"") + "\"";
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
