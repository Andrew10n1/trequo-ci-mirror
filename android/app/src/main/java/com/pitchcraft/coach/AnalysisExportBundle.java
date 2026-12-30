package com.pitchcraft.coach;

import java.util.List;
import java.util.Locale;

/**
 * JSON export bundle for one match analysis (Lane C data-10,
 * 22 Dec 2026): metrics + provenance + coefficients + coverage +
 * refusals, alongside the existing Markdown/CSV export paths.
 *
 * <p>The bundle is the API-style artefact expensive tools expose:
 * another tool (R/Python/spreadsheet) can read it without scraping
 * prose. Honesty travels with the numbers — every model block
 * carries its ASSUMED/FITTED/DESCRIPTIVE label, its coefficients or
 * constants, its gate counts and its refusal when refused; coverage
 * states what fraction of the file each number rests on. Output is
 * deterministic (fixed key order, fixed number formatting, NaN as
 * JSON null) so two exports of the same pool diff cleanly. Hand-
 * rolled JSON: no new dependency, escaping tested. Pure Java.
 */
final class AnalysisExportBundle {

    static final String SCHEMA = "trequo.analysis-export/1";

    private AnalysisExportBundle() {
    }

    /**
     * Build the bundle for {@code subject} / {@code team} against
     * {@code pool}. {@code sourceLabel} is caller-stated provenance
     * (never invented here); empty becomes an explicit "not
     * recorded" string rather than a guessed source.
     */
    static String build(List<StatsBombStore.Match> pool,
                        StatsBombStore.Match subject, String team,
                        String sourceLabel) {
        String source = sourceLabel == null || sourceLabel.trim().isEmpty()
                ? "not recorded by caller"
                : sourceLabel.trim();
        int poolMatches = 0;
        int truncated = 0;
        if (pool != null) {
            for (StatsBombStore.Match m : pool) {
                if (m == null) continue;
                poolMatches++;
                if (m.truncated) truncated++;
            }
        }
        List<StatsBombStore.Event> events = subject == null
                ? null : subject.events;
        StatsBombAnalysis.TeamCounts counts =
                StatsBombAnalysis.providerCounts(events, team);
        StatsBombAnalysis.Ppda ppda = StatsBombAnalysis.ppda(events, team);
        StatsBombAnalysis.FieldTilt tilt =
                StatsBombAnalysis.fieldTilt(events, team);

        int totalEvents = 0;
        int located = 0;
        int passes = 0;
        int locatedPasses = 0;
        int pressureKnown = 0;
        int shots = 0;
        int shotsWithXg = 0;
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null) continue;
                totalEvents++;
                if (e.hasLocation()) located++;
                if ("Pass".equals(e.type)) {
                    passes++;
                    if (PassCompletionModel.features(e) != null) {
                        locatedPasses++;
                    }
                    if (e.underPressure != null) pressureKnown++;
                }
                if ("Shot".equals(e.type)) {
                    shots++;
                    if (e.xg != null) shotsWithXg++;
                }
            }
        }

        PassCompletionModel.Result xpass = PassCompletionModel.fit(pool);
        PassCompletionModel.Line xpassLine =
                PassCompletionModel.line(xpass, events, team, "");
        MatchModels.Goalkeeper gk = MatchModels.goalkeeper(events, team);
        MatchModels.SetPieceValue spv =
                MatchModels.setPieceValue(pool, subject, team);
        MatchModels.Sequences seq = MatchModels.sequences(events, team);
        MatchModels.Elo elo = MatchModels.elo(pool);
        VaepFitting.Result vaep = VaepFitting.fit(pool);
        PlayerCohorts.Pool playerPool = PlayerCohorts.pool(pool);
        PlayerCohorts.Ranking ranking = PlayerCohorts.per90Ranking(
                playerPool, PlayerCohorts.PlayerMetric.XG_PER90,
                PlayerCohorts.MIN_RANKING_MINUTES, 10);

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        field(sb, 1, "schema", quote(SCHEMA), true);
        sb.append("  \"provenance\": {\n");
        field(sb, 2, "sourceLabel", quote(source), true);
        field(sb, 2, "dataKind", quote("event data (not tracking)"), true);
        field(sb, 2, "poolMatches", num(poolMatches), true);
        field(sb, 2, "poolTruncatedExcluded", num(truncated), true);
        field(sb, 2, "subjectMatchId",
                subject == null ? "null" : num(subject.id), true);
        field(sb, 2, "subjectDate",
                quote(subject == null ? "" : nullToEmpty(subject.date)), true);
        field(sb, 2, "subjectHome",
                quote(subject == null ? "" : nullToEmpty(subject.homeTeam)),
                true);
        field(sb, 2, "subjectAway",
                quote(subject == null ? "" : nullToEmpty(subject.awayTeam)),
                true);
        field(sb, 2, "subjectTruncated",
                subject != null && subject.truncated ? "true" : "false",
                true);
        field(sb, 2, "team", quote(team == null ? "" : team), false);
        sb.append("  },\n");

        sb.append("  \"coverage\": {\n");
        field(sb, 2, "events", num(totalEvents), true);
        field(sb, 2, "locatedShare", num(share(located, totalEvents)), true);
        field(sb, 2, "passes", num(passes), true);
        field(sb, 2, "locatedPassShare",
                num(share(locatedPasses, passes)), true);
        field(sb, 2, "pressureKnownShare",
                num(share(pressureKnown, passes)), true);
        field(sb, 2, "shots", num(shots), true);
        field(sb, 2, "shotsWithProviderXgShare",
                num(share(shotsWithXg, shots)), false);
        sb.append("  },\n");

        sb.append("  \"metrics\": {\n");
        field(sb, 2, "providerXg", num(counts.xg), true);
        field(sb, 2, "shots", num(counts.shots), true);
        field(sb, 2, "passes", num(counts.passes), true);
        field(sb, 2, "completePasses", num(counts.completePasses), true);
        field(sb, 2, "shotGoals", num(counts.goals), true);
        field(sb, 2, "ppda", ppda.readable ? num(ppda.value) : "null", true);
        field(sb, 2, "ppdaOpponentPasses", num(ppda.opponentPasses), true);
        field(sb, 2, "ppdaDefensiveActions",
                num(ppda.defensiveActions), true);
        field(sb, 2, "fieldTilt", tilt.defined ? num(tilt.tilt) : "null",
                false);
        sb.append("  },\n");

        sb.append("  \"models\": {\n");

        sb.append("    \"xpass\": {\n");
        field(sb, 3, "label", quote(xpass.label(false)), true);
        field(sb, 3, "fitted", xpass.fitted ? "true" : "false", true);
        sb.append("      \"features\": ").append(stringArray(
                PassCompletionModel.FEATURES)).append(",\n");
        sb.append("      \"coefficients\": ").append(numberArray(
                xpass.coefficients)).append(",\n");
        field(sb, 3, "poolMatches", num(xpass.matches), true);
        field(sb, 3, "poolPasses", num(xpass.passes), true);
        field(sb, 3, "poolIncomplete", num(xpass.incomplete), true);
        field(sb, 3, "holdoutMatches", num(xpass.holdoutMatches), true);
        field(sb, 3, "holdoutLogLossFitted",
                num(xpass.fittedLogLoss), true);
        field(sb, 3, "holdoutLogLossBaseRate",
                num(xpass.baseRateLogLoss), true);
        field(sb, 3, "holdoutLogLossAssumed",
                num(xpass.assumedLogLoss), true);
        field(sb, 3, "holdoutMethod", quote(HoldoutSplit.METHOD_EN), true);
        field(sb, 3, "teamPasses", num(xpassLine.passes), true);
        field(sb, 3, "teamCompleted", num(xpassLine.completed), true);
        field(sb, 3, "teamExpected",
                xpassLine.refused ? "null" : num(xpassLine.expected), true);
        field(sb, 3, "refusal",
                xpass.fitted ? "null" : quote(xpass.refusalEn), false);
        sb.append("    },\n");

        sb.append("    \"vaep\": {\n");
        field(sb, 3, "label", quote(vaep.adopted
                ? "FITTED on imported pool" : VaepModel.LABEL_EN), true);
        field(sb, 3, "adopted", vaep.adopted ? "true" : "false", true);
        field(sb, 3, "poolMatches", num(vaep.matches), true);
        field(sb, 3, "poolActions", num(vaep.actions), true);
        field(sb, 3, "holdoutMatches", num(vaep.holdoutMatches), true);
        field(sb, 3, "holdoutLogLossFitted",
                num(vaep.fittedLogLoss), true);
        field(sb, 3, "holdoutLogLossShipped",
                num(vaep.shippedLogLoss), true);
        sb.append("      \"scoreCoefficients\": ")
                .append(vaep.scoreCoef == null ? "null"
                        : numberArray(vaep.scoreCoef)).append(",\n");
        sb.append("      \"concedeCoefficients\": ")
                .append(vaep.concedeCoef == null ? "null"
                        : numberArray(vaep.concedeCoef)).append(",\n");
        field(sb, 3, "reading", quote(vaep.reading), false);
        sb.append("    },\n");

        sb.append("    \"goalkeeperDescriptive\": {\n");
        field(sb, 3, "label", quote("DESCRIPTIVE (not xGOT/PSxG)"), true);
        field(sb, 3, "refused", gk.refused ? "true" : "false", true);
        field(sb, 3, "shotsFaced", num(gk.shotsFaced), true);
        field(sb, 3, "onTarget", num(gk.onTarget), true);
        field(sb, 3, "goalsConceded", num(gk.goalsConceded), true);
        field(sb, 3, "preShotXgOnTarget", num(gk.preShotXgOnTarget), true);
        field(sb, 3, "gkLocatedShots", num(gk.gkLocatedShots), true);
        field(sb, 3, "meanGkDistanceFromLineYards",
                num(gk.meanGkDistanceFromLine), false);
        sb.append("    },\n");

        sb.append("    \"setPieceValue\": {\n");
        field(sb, 3, "label", quote("DESCRIPTIVE"), true);
        field(sb, 3, "refused", spv.refused ? "true" : "false", true);
        field(sb, 3, "deliveries", num(spv.deliveries), true);
        field(sb, 3, "linkedXg", num(spv.linkedXg), true);
        field(sb, 3, "xgPerDelivery", num(spv.xgPerDelivery()), true);
        field(sb, 3, "baselineDeliveries",
                num(spv.baselineDeliveries), true);
        field(sb, 3, "baselineXgPerDelivery",
                num(spv.baselineXgPerDelivery), false);
        sb.append("    },\n");

        sb.append("    \"sequences\": {\n");
        field(sb, 3, "label", quote("DESCRIPTIVE (reconstructed possession)"),
                true);
        field(sb, 3, "refused", seq.refused ? "true" : "false", true);
        field(sb, 3, "sequences", num(seq.sequences), true);
        field(sb, 3, "reachedFinalThird", num(seq.reachedFinalThird), true);
        field(sb, 3, "reachedBox", num(seq.reachedBox), true);
        field(sb, 3, "endedShot", num(seq.endedShot), true);
        field(sb, 3, "counters", num(seq.counters), true);
        field(sb, 3, "counterThresholdSecondsAssumed",
                num(MatchModels.COUNTER_MAX_SECONDS), false);
        sb.append("    },\n");

        sb.append("    \"elo\": {\n");
        field(sb, 3, "label", quote("DESCRIPTIVE (assumed constants)"), true);
        field(sb, 3, "refused", elo.refused ? "true" : "false", true);
        field(sb, 3, "kAssumed", num(MatchModels.ELO_K), true);
        field(sb, 3, "homeAdvantageAssumed",
                num(MatchModels.ELO_HOME), true);
        field(sb, 3, "startAssumed", num(MatchModels.ELO_START), true);
        field(sb, 3, "matchesUsed", num(elo.matchesUsed), true);
        sb.append("      \"table\": [");
        for (int i = 0; i < elo.table.size(); i++) {
            MatchModels.EloLine line = elo.table.get(i);
            if (i > 0) sb.append(", ");
            sb.append("{\"team\": ").append(quote(line.team))
                    .append(", \"rating\": ").append(num(line.rating))
                    .append(", \"matches\": ").append(num(line.matches))
                    .append('}');
        }
        sb.append("]\n");
        sb.append("    }\n");
        sb.append("  },\n");

        sb.append("  \"per90RankingXg\": {\n");
        field(sb, 2, "searched", num(ranking.searched), true);
        field(sb, 2, "excludedBelowMinutes",
                num(ranking.excludedBelowMinutes), true);
        field(sb, 2, "minMinutes", num(ranking.minMinutes), true);
        sb.append("    \"rows\": [");
        for (int i = 0; i < ranking.rows.size(); i++) {
            PlayerCohorts.RankedRow row = ranking.rows.get(i);
            if (i > 0) sb.append(", ");
            sb.append("{\"player\": ").append(quote(row.line.player))
                    .append(", \"team\": ").append(quote(row.line.team))
                    .append(", \"role\": ")
                    .append(quote(row.line.role.name()))
                    .append(", \"minutes\": ").append(num(row.line.minutes))
                    .append(", \"xgPer90\": ").append(num(row.value))
                    .append('}');
        }
        sb.append("]\n");
        sb.append("  },\n");

        sb.append("  \"readings\": {\n");
        sb.append("    \"en\": ").append(stringArray(new String[]{
                xpass.reading(false), xpassLine.reading(false),
                gk.reading(false), spv.reading(false), seq.reading(false),
                elo.reading(false), ranking.reading(false)})).append(",\n");
        sb.append("    \"de\": ").append(stringArray(new String[]{
                xpass.reading(true), xpassLine.reading(true),
                gk.reading(true), spv.reading(true), seq.reading(true),
                elo.reading(true), ranking.reading(true)})).append("\n");
        sb.append("  },\n");
        // Wire-all W2: honesty travels with the export — provenance,
        // uncertainty policy, explainer registry and refusal rule.
        sb.append("  \"honesty\": {\n");
        field(sb, 2, "provenance", quote(source), true);
        field(sb, 2, "uncertaintyPolicy",
                quote("Intervals/sample stated; thin samples shrunk or refused, never point-claimed"), true);
        field(sb, 2, "exampleLabel", quote("EXAMPLE_NOT_MEASUREMENT"), true);
        field(sb, 2, "germanStatus",
                quote("CHECKED_PERSONAL_USE, native review 0"), true);
        field(sb, 2, "artefactCeiling",
                quote("self-graded; no mentor/accreditation claimed"), true);
        sb.append("    \"depthExplainers\": ").append(stringArray(new String[]{
                "elo-rating", "scoreline-model", "calibration", "shrinkage",
                "trajectory-trend", "role-fit-similarity", "momentum-read", "capability-grade",
                "sync-offset", "detection-coverage", "score-reconciliation", "load-ewma",
                "regression-to-mean", "multiple-comparisons", "missingness-truncation", "inter-coder-agreement",
                "confounding-causation", "opponent-strength-adjustment", "ranking-instability", "provider-definition-drift",
                "window-selection", "outlier-median", "survivorship-bias", "simpson-paradox",
                "data-leakage", "measurement-error-attenuation", "game-state-adjustment", "psxg-goalkeeper",
                "pressing-ppda-limits", "tracking-speed-thresholds"})).append(",\n");
        field(sb, 2, "refusalPolicy",
                quote("Refusals name the reason and the next-step route; no silent blanks"), true);
        field(sb, 2, "dataDepthRoute", quote(DataDepthModel.ROUTE), false);
        sb.append("  }\n");
        sb.append("}\n");
        return sb.toString();
    }

    // ---- deterministic JSON primitives -------------------------------------

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static double share(int part, int whole) {
        return whole == 0 ? Double.NaN : (double) part / whole;
    }

    private static void field(StringBuilder sb, int indent, String key,
                              String value, boolean comma) {
        for (int i = 0; i < indent; i++) sb.append("  ");
        sb.append(quote(key)).append(": ").append(value);
        if (comma) sb.append(',');
        sb.append('\n');
    }

    /** JSON number: integers plain, doubles fixed 6dp trimmed, NaN/Inf null. */
    static String num(double v) {
        if (!Double.isFinite(v)) return "null";
        if (v == Math.floor(v) && Math.abs(v) < 1e15) {
            return String.valueOf((long) v);
        }
        String s = String.format(Locale.ROOT, "%.6f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    static String num(long v) {
        return String.valueOf(v);
    }

    static String quote(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT,
                                "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        return sb.append('"').toString();
    }

    static String stringArray(String[] values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(quote(values[i]));
        }
        return sb.append(']').toString();
    }

    static String numberArray(double[] values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(num(values[i]));
        }
        return sb.append(']').toString();
    }
}
