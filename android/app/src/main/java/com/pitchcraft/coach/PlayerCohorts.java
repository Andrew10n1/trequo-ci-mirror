package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Role-matched player/team cohorts, full per-90 rankings,
 * possession-adjusted rates and similarity search over the imported
 * event pool (Lane C data-10, 22 Dec 2026).
 *
 * <p>What this closes: benchmarking previously ranked team-match
 * lines only — no position-matched player pool, no similar-player
 * search, per-90 leaders searched only inside the top-5 by volume,
 * and possession adjustment existed for one match's team line but
 * not per player. Everything here is computed from the owner's
 * imported matches only; there is no recruitment universe behind it
 * and the readings say so. Truncated (trimmed-sample) matches are
 * excluded and counted, never silently pooled.
 *
 * <p>Honesty rules, same as the rest of the data layer: minutes are
 * lineup minutes where the import carried them and the labelled
 * event-span estimate otherwise (a line that mixes both says so);
 * percentile/similarity refuse below {@link BenchmarkDistribution#MIN_COHORT}
 * usable lines with counts; the subject is excluded from its own
 * percentile cohort; similarity is descriptive geometry on
 * percentile vectors, not a scouting grade. Pure Java.
 */
final class PlayerCohorts {

    /** Exposure floor for cohort/similarity lines (one full match). */
    static final double MIN_COHORT_MINUTES = 90.0;
    /** Exposure floor for a per-90 ranking row (matches StatsBombAnalysis). */
    static final double MIN_RANKING_MINUTES = 30.0;
    /** Team-pass denominator floor for possession-adjusted player rates. */
    static final int MIN_TEAM_PASSES = 100;
    /** Matches floor for a team line in team similarity. */
    static final int MIN_TEAM_MATCHES = 3;

    private PlayerCohorts() {
    }

    /** Coarse role groups from StatsBomb position names. */
    enum Role {
        GOALKEEPER("goalkeepers", "Torhüter"),
        DEFENCE("defenders", "Verteidiger"),
        DEFENSIVE_MIDFIELD("defensive midfielders", "defensive Mittelfeldspieler"),
        MIDFIELD("midfielders", "Mittelfeldspieler"),
        ATTACKING_MIDFIELD_WING("attacking midfielders / wingers",
                "offensive Mittelfeldspieler / Flügelspieler"),
        FORWARD("forwards", "Stürmer"),
        UNKNOWN("unknown role", "unbekannte Rolle");

        final String en;
        final String de;

        Role(String en, String de) {
            this.en = en;
            this.de = de;
        }

        String label(boolean german) {
            return german ? de : en;
        }
    }

    /**
     * Map a StatsBomb position name to a role group. Keyword order
     * matters ("Center Defensive Midfield" before "Midfield",
     * "Wing Back" is defence, "Left Wing" is attack). Anything
     * unrecognised is UNKNOWN and excluded from role pools, counted.
     */
    static Role roleOf(String position) {
        if (position == null) return Role.UNKNOWN;
        String p = position.trim().toLowerCase(Locale.ROOT);
        if (p.isEmpty()) return Role.UNKNOWN;
        if (p.contains("goalkeeper")) return Role.GOALKEEPER;
        if (p.contains("defensive midfield")) return Role.DEFENSIVE_MIDFIELD;
        if (p.contains("back")) return Role.DEFENCE;
        if (p.contains("attacking midfield") || p.contains("wing")) {
            return Role.ATTACKING_MIDFIELD_WING;
        }
        if (p.contains("forward") || p.contains("striker")) return Role.FORWARD;
        if (p.contains("midfield")) return Role.MIDFIELD;
        return Role.UNKNOWN;
    }

    /** Metrics a player line can be ranked / percentiled on. */
    enum PlayerMetric {
        XG_PER90("xG per 90", "xG pro 90", true),
        SHOTS_PER90("shots per 90", "Schüsse pro 90", true),
        PROGRESSIVE_PER90("progressive passes per 90",
                "progressive Pässe pro 90", true),
        PRESSURES_PER90("pressures per 90", "Pressing-Aktionen pro 90", true),
        DEFENSIVE_PER90("defensive actions per 90",
                "Defensivaktionen pro 90", true),
        PASS_COMPLETION("pass completion %", "Passquote %", true),
        XG_PER100_TEAM_PASSES("xG per 100 team passes (possession-adjusted, descriptive)",
                "xG pro 100 Teampässe (besitzbereinigt, beschreibend)", true),
        PRESSURES_PER100_OPP_PASSES(
                "pressures per 100 opponent passes (possession-adjusted, descriptive)",
                "Pressing-Aktionen pro 100 Gegnerpässe (besitzbereinigt, beschreibend)",
                true);

        final String en;
        final String de;
        final boolean higherBetter;

        PlayerMetric(String en, String de, boolean higherBetter) {
            this.en = en;
            this.de = de;
            this.higherBetter = higherBetter;
        }

        String label(boolean german) {
            return german ? de : en;
        }
    }

    /** One player's pooled line across imported matches. */
    static final class PlayerLine {
        final String player;
        final String team;
        final Role role;
        /** Modal position name in the pool, "" when never recorded. */
        final String position;
        final int matches;
        final double minutes;
        /** True when every pooled match supplied lineup minutes. */
        final boolean lineupMinutes;
        /** True when some matches used lineup, others the estimate. */
        final boolean mixedMinutes;
        final int passes;
        final int completePasses;
        final int progressivePasses;
        final int pressures;
        final int defensiveActions;
        final int shots;
        final double xg;
        /** Team passes in matches this player appeared in (exposure proxy). */
        final int teamPasses;
        /** Opponent passes in those matches (exposure proxy). */
        final int opponentPasses;

        PlayerLine(String player, String team, Role role, String position,
                   int matches, double minutes, boolean lineupMinutes,
                   boolean mixedMinutes, int passes, int completePasses,
                   int progressivePasses, int pressures, int defensiveActions,
                   int shots, double xg, int teamPasses, int opponentPasses) {
            this.player = player;
            this.team = team;
            this.role = role;
            this.position = position;
            this.matches = matches;
            this.minutes = minutes;
            this.lineupMinutes = lineupMinutes;
            this.mixedMinutes = mixedMinutes;
            this.passes = passes;
            this.completePasses = completePasses;
            this.progressivePasses = progressivePasses;
            this.pressures = pressures;
            this.defensiveActions = defensiveActions;
            this.shots = shots;
            this.xg = xg;
            this.teamPasses = teamPasses;
            this.opponentPasses = opponentPasses;
        }

        String key() {
            return player + "" + team;
        }

        double per90(double count) {
            return minutes <= 0 ? Double.NaN : count * 90.0 / minutes;
        }

        /** Metric value, NaN when its denominator is below the stated floor. */
        double value(PlayerMetric metric) {
            switch (metric) {
                case XG_PER90: return per90(xg);
                case SHOTS_PER90: return per90(shots);
                case PROGRESSIVE_PER90: return per90(progressivePasses);
                case PRESSURES_PER90: return per90(pressures);
                case DEFENSIVE_PER90: return per90(defensiveActions);
                case PASS_COMPLETION:
                    return passes < 30 ? Double.NaN
                            : 100.0 * completePasses / passes;
                case XG_PER100_TEAM_PASSES:
                    return teamPasses < MIN_TEAM_PASSES ? Double.NaN
                            : 100.0 * xg / teamPasses;
                case PRESSURES_PER100_OPP_PASSES:
                    return opponentPasses < MIN_TEAM_PASSES ? Double.NaN
                            : 100.0 * pressures / opponentPasses;
                default: return Double.NaN;
            }
        }

        String minutesLabel(boolean german) {
            if (mixedMinutes) {
                return german
                        ? "Minuten gemischt (Aufstellung + Ereignisspanne-Schätzung)"
                        : "minutes mixed (lineup + event-span estimate)";
            }
            if (lineupMinutes) {
                return german ? "Aufstellungsminuten" : "lineup minutes";
            }
            return german
                    ? "Ereignisspanne-Schätzung, keine Aufstellungsminuten"
                    : "event-span estimate, not lineup minutes";
        }
    }

    /** Pooled player lines plus what was excluded, with counts. */
    static final class Pool {
        final List<PlayerLine> lines;
        final int matchesUsed;
        final int matchesExcludedTruncated;
        final int playersUnknownRole;

        Pool(List<PlayerLine> lines, int matchesUsed,
             int matchesExcludedTruncated, int playersUnknownRole) {
            this.lines = Collections.unmodifiableList(lines);
            this.matchesUsed = matchesUsed;
            this.matchesExcludedTruncated = matchesExcludedTruncated;
            this.playersUnknownRole = playersUnknownRole;
        }

        List<PlayerLine> roleLines(Role role, double minMinutes) {
            List<PlayerLine> out = new ArrayList<>();
            for (PlayerLine line : lines) {
                if (line.role == role && line.minutes >= minMinutes) out.add(line);
            }
            return out;
        }

        PlayerLine find(String player, String team) {
            for (PlayerLine line : lines) {
                if (line.player.equals(player)
                        && (team == null || line.team.equals(team))) return line;
            }
            return null;
        }
    }

    private static final class Acc {
        String player = "";
        String team = "";
        final Map<String, Integer> positions = new HashMap<>();
        int matches;
        double minutes;
        int lineupMatches;
        int estimateMatches;
        int passes;
        int completePasses;
        int progressivePasses;
        int pressures;
        int defensiveActions;
        int shots;
        double xg;
        int teamPasses;
        int opponentPasses;
    }

    /**
     * Pool every non-truncated imported match into player lines.
     * A player who changed team in the pool gets one line per team
     * (the team is part of the identity; merging across teams would
     * mix role and possession context).
     */
    static Pool pool(List<StatsBombStore.Match> matches) {
        Map<String, Acc> byKey = new LinkedHashMap<>();
        int used = 0;
        int truncated = 0;
        if (matches != null) {
            for (StatsBombStore.Match match : matches) {
                if (match == null || match.events == null) continue;
                if (match.truncated) {
                    truncated++;
                    continue;
                }
                used++;
                StatsBombAnalysis.Minutes minutes =
                        StatsBombAnalysis.playerMinutes(match);
                Map<String, Integer> teamPassCount = new HashMap<>();
                int totalPasses = 0;
                for (StatsBombStore.Event e : match.events) {
                    if (e != null && "Pass".equals(e.type)) {
                        teamPassCount.merge(e.team, 1, Integer::sum);
                        totalPasses++;
                    }
                }
                Map<String, Acc> inMatch = new HashMap<>();
                for (StatsBombStore.Event e : match.events) {
                    if (e == null || e.player == null || e.player.isEmpty()
                            || e.team == null || e.team.isEmpty()) continue;
                    String key = e.player + "" + e.team;
                    Acc acc = byKey.get(key);
                    if (acc == null) {
                        acc = new Acc();
                        acc.player = e.player;
                        acc.team = e.team;
                        byKey.put(key, acc);
                    }
                    if (!inMatch.containsKey(key)) {
                        inMatch.put(key, acc);
                        acc.matches++;
                        acc.minutes += minutes.of(e.player);
                        if (minutes.lineup) acc.lineupMatches++;
                        else acc.estimateMatches++;
                        int own = teamPassCount.containsKey(e.team)
                                ? teamPassCount.get(e.team) : 0;
                        acc.teamPasses += own;
                        acc.opponentPasses += totalPasses - own;
                    }
                    if (e.position != null && !e.position.trim().isEmpty()) {
                        acc.positions.merge(e.position.trim(), 1, Integer::sum);
                    }
                    switch (e.type == null ? "" : e.type) {
                        case "Pass":
                            acc.passes++;
                            if (StatsBombStore.isCompletePass(e)) {
                                acc.completePasses++;
                            }
                            if (e.hasLocation() && e.endX != null && e.endY != null
                                    && StatsBombStore.isProgressive(
                                            e.x, e.y, e.endX, e.endY,
                                            StatsBombStore.isCompletePass(e))) {
                                acc.progressivePasses++;
                            }
                            break;
                        case "Pressure":
                            acc.pressures++;
                            break;
                        case "Shot":
                            acc.shots++;
                            acc.xg += e.xg == null ? 0.0
                                    : Math.max(0.0, e.xg.doubleValue());
                            break;
                        case "Ball Recovery":
                        case "Interception":
                        case "Clearance":
                        case "Block":
                        case "Duel":
                            acc.defensiveActions++;
                            break;
                        default:
                            break;
                    }
                }
            }
        }
        List<PlayerLine> lines = new ArrayList<>();
        int unknownRole = 0;
        for (Acc acc : byKey.values()) {
            String modal = "";
            int best = -1;
            for (Map.Entry<String, Integer> en : acc.positions.entrySet()) {
                if (en.getValue() > best
                        || (en.getValue() == best && en.getKey().compareTo(modal) < 0)) {
                    best = en.getValue();
                    modal = en.getKey();
                }
            }
            Role role = roleOf(modal);
            if (role == Role.UNKNOWN) unknownRole++;
            lines.add(new PlayerLine(acc.player, acc.team, role, modal,
                    acc.matches, acc.minutes,
                    acc.estimateMatches == 0 && acc.lineupMatches > 0,
                    acc.lineupMatches > 0 && acc.estimateMatches > 0,
                    acc.passes, acc.completePasses, acc.progressivePasses,
                    acc.pressures, acc.defensiveActions, acc.shots, acc.xg,
                    acc.teamPasses, acc.opponentPasses));
        }
        Collections.sort(lines, new Comparator<PlayerLine>() {
            @Override
            public int compare(PlayerLine a, PlayerLine b) {
                int c = a.player.compareTo(b.player);
                return c != 0 ? c : a.team.compareTo(b.team);
            }
        });
        return new Pool(lines, used, truncated, unknownRole);
    }

    // ---- full per-90 ranking (beyond the old top-5 volume search) ----

    static final class RankedRow {
        final PlayerLine line;
        final double value;

        RankedRow(PlayerLine line, double value) {
            this.line = line;
            this.value = value;
        }
    }

    static final class Ranking {
        final PlayerMetric metric;
        final List<RankedRow> rows;
        /** Players actually searched (minutes floor met, value finite). */
        final int searched;
        final int excludedBelowMinutes;
        final int excludedNoValue;
        final double minMinutes;

        Ranking(PlayerMetric metric, List<RankedRow> rows, int searched,
                int excludedBelowMinutes, int excludedNoValue,
                double minMinutes) {
            this.metric = metric;
            this.rows = Collections.unmodifiableList(rows);
            this.searched = searched;
            this.excludedBelowMinutes = excludedBelowMinutes;
            this.excludedNoValue = excludedNoValue;
            this.minMinutes = minMinutes;
        }

        String reading(boolean german) {
            if (rows.isEmpty()) {
                return german
                        ? "Keine Rangliste für " + metric.label(true) + ": "
                                + searched + " Spieler über der "
                                + (int) minMinutes + "-Minuten-Grenze, "
                                + excludedBelowMinutes + " darunter."
                        : "No " + metric.label(false) + " ranking: "
                                + searched + " players over the "
                                + (int) minMinutes + "-minute floor, "
                                + excludedBelowMinutes + " below it.";
            }
            StringBuilder sb = new StringBuilder();
            sb.append(german
                    ? metric.label(true) + " — alle " + searched
                            + " Spieler mit mindestens " + (int) minMinutes
                            + " Minuten durchsucht (nicht nur die Top 5 "
                            + "nach Volumen); " + excludedBelowMinutes
                            + " unter der Grenze ausgeschlossen: "
                    : metric.label(false) + " — all " + searched
                            + " players with at least " + (int) minMinutes
                            + " minutes searched (not only the top 5 by "
                            + "volume); " + excludedBelowMinutes
                            + " below the floor excluded: ");
            for (int i = 0; i < rows.size(); i++) {
                RankedRow row = rows.get(i);
                if (i > 0) sb.append("; ");
                sb.append(i + 1).append(". ").append(row.line.player)
                        .append(" (").append(row.line.team).append(") ")
                        .append(fmt(row.value))
                        .append(german ? " in " : " in ")
                        .append(Math.round(row.line.minutes))
                        .append(german ? " Min." : " min");
            }
            sb.append(". ").append(rows.get(0).line.minutesLabel(german))
                    .append(german
                            ? ". Importierter Pool, keine Ligarangliste."
                            : ". Imported pool, not a league ranking.");
            return sb.toString();
        }
    }

    /**
     * Rank every pooled player on a metric. The search set is all
     * lines over the minutes floor — this is the fix for the old
     * leader search that only looked inside the top-5 by volume.
     */
    static Ranking per90Ranking(Pool pool, PlayerMetric metric,
                                double minMinutes, int limit) {
        List<RankedRow> rows = new ArrayList<>();
        int below = 0;
        int noValue = 0;
        if (pool != null) {
            for (PlayerLine line : pool.lines) {
                if (line.minutes < minMinutes) {
                    below++;
                    continue;
                }
                double value = line.value(metric);
                if (!Double.isFinite(value)) {
                    noValue++;
                    continue;
                }
                rows.add(new RankedRow(line, value));
            }
        }
        Collections.sort(rows, new Comparator<RankedRow>() {
            @Override
            public int compare(RankedRow a, RankedRow b) {
                int c = metric.higherBetter
                        ? Double.compare(b.value, a.value)
                        : Double.compare(a.value, b.value);
                if (c != 0) return c;
                c = Double.compare(b.line.minutes, a.line.minutes);
                if (c != 0) return c;
                return a.line.key().compareTo(b.line.key());
            }
        });
        int searched = rows.size();
        if (limit > 0 && rows.size() > limit) {
            rows = new ArrayList<>(rows.subList(0, limit));
        }
        return new Ranking(metric, rows, searched, below, noValue, minMinutes);
    }

    // ---- role-matched percentile ---------------------------------------

    /**
     * Percentile of one player against their role pool, subject
     * excluded from the cohort. Refusal (with counts) comes from
     * {@link BenchmarkDistribution} below 8 usable role lines.
     */
    static BenchmarkDistribution.Result rolePercentile(
            Pool pool, PlayerLine subject, PlayerMetric metric) {
        List<BenchmarkDistribution.Entry> entries = new ArrayList<>();
        String cohortEn = "no pool";
        if (pool != null && subject != null) {
            for (PlayerLine line : pool.roleLines(
                    subject.role, MIN_COHORT_MINUTES)) {
                if (line.key().equals(subject.key())) continue;
                entries.add(new BenchmarkDistribution.Entry(
                        line.player + " (" + line.team + ")",
                        line.value(metric), line.minutes));
            }
            cohortEn = "imported-pool " + subject.role.label(false)
                    + " with at least " + (int) MIN_COHORT_MINUTES
                    + " minutes, subject excluded (" + pool.matchesUsed
                    + " matches pooled, " + pool.matchesExcludedTruncated
                    + " trimmed excluded; not a league cohort)";
        }
        double subjectValue = subject == null ? Double.NaN
                : subject.value(metric);
        return BenchmarkDistribution.rank(metric.en, metric.de,
                subject == null ? "" : subject.player + " (" + subject.team + ")",
                subjectValue, cohortEn, entries, metric.higherBetter,
                MIN_COHORT_MINUTES);
    }

    // ---- similarity ------------------------------------------------------

    /** Metrics in the player similarity vector (percentiles, role pool). */
    static final PlayerMetric[] SIMILARITY_METRICS = {
            PlayerMetric.XG_PER90, PlayerMetric.SHOTS_PER90,
            PlayerMetric.PROGRESSIVE_PER90, PlayerMetric.PRESSURES_PER90,
            PlayerMetric.DEFENSIVE_PER90, PlayerMetric.PASS_COMPLETION};

    static final class Similar {
        final String label;
        final double cosine;
        final double euclidean;
        final double[] percentiles;
        /** Subject minus neighbour, percentile points, per metric. */
        final double[] diffs;
        /** Share of squared distance per metric; sums to 1 when apart. */
        final double[] shares;
        final String[] metricEn;
        final String[] metricDe;

        Similar(String label, double cosine, double euclidean,
                double[] percentiles, double[] subjectVector,
                String[] metricEn, String[] metricDe) {
            this.label = label;
            this.cosine = cosine;
            this.euclidean = euclidean;
            this.percentiles = percentiles;
            this.metricEn = metricEn;
            this.metricDe = metricDe;
            int k = percentiles == null ? 0 : percentiles.length;
            this.diffs = new double[k];
            this.shares = new double[k];
            double total = 0;
            for (int i = 0; i < k; i++) {
                diffs[i] = subjectVector[i] - percentiles[i];
                total += diffs[i] * diffs[i];
            }
            for (int i = 0; i < k; i++) {
                shares[i] = total <= 0 ? 0 : diffs[i] * diffs[i] / total;
            }
        }

        int closestMetric() {
            return PlayerCohortReadiness.closestMetric(diffs);
        }

        int farthestMetric() {
            return PlayerCohortReadiness.farthestMetric(diffs);
        }

        String decomposition(boolean german) {
            return PlayerCohortReadiness.decomposition(this, german);
        }
    }

    static final class Similarity {
        final boolean valid;
        final String subjectLabel;
        final int poolSize;
        final int excluded;
        final List<Similar> nearest;
        final String refusalEn;
        final String refusalDe;

        Similarity(boolean valid, String subjectLabel, int poolSize,
                   int excluded, List<Similar> nearest,
                   String refusalEn, String refusalDe) {
            this.valid = valid;
            this.subjectLabel = subjectLabel;
            this.poolSize = poolSize;
            this.excluded = excluded;
            this.nearest = Collections.unmodifiableList(nearest);
            this.refusalEn = refusalEn;
            this.refusalDe = refusalDe;
        }

        String reading(boolean german) {
            if (!valid) return german ? refusalDe : refusalEn;
            StringBuilder sb = new StringBuilder();
            sb.append(german
                    ? "Ähnlichste Profile zu " + subjectLabel + " im "
                            + "importierten Pool (n=" + poolSize
                            + ", Perzentilvektor über "
                            + SIMILARITY_METRICS.length + " Metriken, "
                            + "beschreibende Geometrie, keine "
                            + "Scouting-Bewertung): "
                    : "Closest profiles to " + subjectLabel
                            + " in the imported pool (n=" + poolSize
                            + ", percentile vector over "
                            + SIMILARITY_METRICS.length + " metrics, "
                            + "descriptive geometry, not a scouting "
                            + "grade): ");
            for (int i = 0; i < nearest.size(); i++) {
                Similar s = nearest.get(i);
                if (i > 0) sb.append("; ");
                sb.append(s.label).append(" cos ").append(fmt(s.cosine))
                        .append(german ? ", Abstand " : ", distance ")
                        .append(fmt(s.euclidean));
            }
            if (!nearest.isEmpty()) {
                sb.append(" ").append(nearest.get(0).decomposition(german));
            }
            if (poolSize < 20) {
                sb.append(german
                        ? " Kleiner Pool (n=" + poolSize
                                + "): Nachbarn sind instabil, ein importiertes "
                                + "Spiel kann die Reihenfolge ändern."
                        : " Small pool (n=" + poolSize
                                + "): neighbours are unstable, one imported "
                                + "match can reorder them.");
            }
            sb.append(german
                    ? " Ähnlichkeit sagt nichts über Niveau, Gegner oder "
                            + "Rolle außerhalb dieses Pools. Nicht gegen "
                            + "Scout-Urteile validiert."
                    : " Similarity says nothing about level, opponent or "
                            + "role outside this pool. Not validated against "
                            + "scout judgement.");
            return sb.toString();
        }
    }

    /** Mid-rank percentile (0..100) of value within values; NaN-safe. */
    static double midRankPercentile(List<Double> values, double value,
                                    boolean higherBetter) {
        int below = 0;
        int equal = 0;
        int n = 0;
        for (Double v : values) {
            if (v == null || !Double.isFinite(v)) continue;
            n++;
            if (v < value) below++;
            else if (v == value) equal++;
        }
        if (n == 0 || !Double.isFinite(value)) return Double.NaN;
        double pct = 100.0 * (below + 0.5 * equal) / n;
        return higherBetter ? pct : 100.0 - pct;
    }

    private static double[] percentileVector(
            List<PlayerLine> lines, PlayerLine subject,
            PlayerMetric[] metrics) {
        double[] vector = new double[metrics.length];
        for (int i = 0; i < metrics.length; i++) {
            List<Double> values = new ArrayList<>();
            for (PlayerLine line : lines) values.add(line.value(metrics[i]));
            vector[i] = midRankPercentile(values,
                    subject.value(metrics[i]), metrics[i].higherBetter);
        }
        return vector;
    }

    private static boolean allFinite(double[] vector) {
        for (double v : vector) if (!Double.isFinite(v)) return false;
        return true;
    }

    static double cosine(double[] a, double[] b) {
        double dot = 0;
        double na = 0;
        double nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na <= 0 || nb <= 0) return Double.NaN;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    static double euclidean(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            double d = (a[i] - b[i]) / 100.0;
            sum += d * d;
        }
        return Math.sqrt(sum);
    }

    /**
     * Similar players within the subject's role pool. Refuses below
     * 8 usable role lines or when the subject is under the minutes
     * floor / has a missing vector metric — with counts.
     */
    static Similarity similarPlayers(Pool pool, String player, String team,
                                     int limit) {
        PlayerLine subject = pool == null ? null : pool.find(player, team);
        if (subject == null) {
            return new Similarity(false, player == null ? "" : player, 0, 0,
                    Collections.<Similar>emptyList(),
                    "Similarity not shown: " + player
                            + " is not in the imported pool.",
                    "Ähnlichkeit nicht gezeigt: " + player
                            + " ist nicht im importierten Pool.");
        }
        String label = subject.player + " (" + subject.team + ", "
                + subject.role.label(false) + ")";
        List<PlayerLine> roleLines = pool.roleLines(
                subject.role, MIN_COHORT_MINUTES);
        int excluded = pool.lines.size() - roleLines.size();
        if (subject.minutes < MIN_COHORT_MINUTES) {
            return new Similarity(false, label, roleLines.size(), excluded,
                    Collections.<Similar>emptyList(),
                    "Similarity refused: " + subject.player + " has "
                            + Math.round(subject.minutes) + " pooled minutes "
                            + "(need " + (int) MIN_COHORT_MINUTES + ").",
                    "Ähnlichkeit abgelehnt: " + subject.player + " hat "
                            + Math.round(subject.minutes)
                            + " gepoolte Minuten (nötig "
                            + (int) MIN_COHORT_MINUTES + ").");
        }
        if (roleLines.size() < BenchmarkDistribution.MIN_COHORT + 1) {
            return new Similarity(false, label, roleLines.size(), excluded,
                    Collections.<Similar>emptyList(),
                    "Similarity refused: only " + roleLines.size() + " "
                            + subject.role.label(false) + " with at least "
                            + (int) MIN_COHORT_MINUTES + " minutes in the "
                            + "imported pool (need "
                            + (BenchmarkDistribution.MIN_COHORT + 1)
                            + " including the subject). Import more matches.",
                    "Ähnlichkeit abgelehnt: nur " + roleLines.size() + " "
                            + subject.role.label(true) + " mit mindestens "
                            + (int) MIN_COHORT_MINUTES + " Minuten im "
                            + "importierten Pool (nötig "
                            + (BenchmarkDistribution.MIN_COHORT + 1)
                            + " inklusive Subjekt). Mehr Spiele importieren.");
        }
        double[] subjectVector = percentileVector(
                roleLines, subject, SIMILARITY_METRICS);
        if (!allFinite(subjectVector)) {
            return new Similarity(false, label, roleLines.size(), excluded,
                    Collections.<Similar>emptyList(),
                    "Similarity refused: " + subject.player
                            + " is missing a vector metric (for example "
                            + "under 30 passes for pass completion).",
                    "Ähnlichkeit abgelehnt: " + subject.player
                            + " fehlt eine Vektormetrik (zum Beispiel "
                            + "unter 30 Pässen für die Passquote).");
        }
        String[] enLabels = new String[SIMILARITY_METRICS.length];
        String[] deLabels = new String[SIMILARITY_METRICS.length];
        for (int i = 0; i < SIMILARITY_METRICS.length; i++) {
            enLabels[i] = SIMILARITY_METRICS[i].label(false);
            deLabels[i] = SIMILARITY_METRICS[i].label(true);
        }
        List<Similar> nearest = new ArrayList<>();
        int skipped = 0;
        for (PlayerLine line : roleLines) {
            if (line.key().equals(subject.key())) continue;
            double[] vector = percentileVector(
                    roleLines, line, SIMILARITY_METRICS);
            if (!allFinite(vector)) {
                skipped++;
                continue;
            }
            nearest.add(new Similar(
                    line.player + " (" + line.team + ")",
                    cosine(subjectVector, vector),
                    euclidean(subjectVector, vector), vector, subjectVector,
                    enLabels, deLabels));
        }
        Collections.sort(nearest, new Comparator<Similar>() {
            @Override
            public int compare(Similar a, Similar b) {
                int c = Double.compare(a.euclidean, b.euclidean);
                return c != 0 ? c : a.label.compareTo(b.label);
            }
        });
        if (limit > 0 && nearest.size() > limit) {
            nearest = new ArrayList<>(nearest.subList(0, limit));
        }
        return new Similarity(true, label, roleLines.size(),
                excluded + skipped, nearest, "", "");
    }

    // ---- team similarity -------------------------------------------------

    /** One team's pooled line for similarity (means per match). */
    static final class TeamLine {
        final String team;
        final int matches;
        /** BenchmarkCohort.Metric order values, NaN when unreadable. */
        final double[] values;

        TeamLine(String team, int matches, double[] values) {
            this.team = team;
            this.matches = matches;
            this.values = values;
        }
    }

    static List<TeamLine> teamLines(List<StatsBombStore.Match> matches) {
        Map<String, double[]> sums = new LinkedHashMap<>();
        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, Integer> matchCounts = new LinkedHashMap<>();
        BenchmarkCohort.Metric[] metrics = BenchmarkCohort.Metric.values();
        if (matches != null) {
            for (StatsBombStore.Match match : matches) {
                if (match == null || match.truncated
                        || match.events == null) continue;
                for (String team : new String[]{match.homeTeam, match.awayTeam}) {
                    if (team == null || team.trim().isEmpty()) continue;
                    String name = team.trim();
                    if (!sums.containsKey(name)) {
                        sums.put(name, new double[metrics.length]);
                        counts.put(name, new int[metrics.length]);
                        matchCounts.put(name, 0);
                    }
                    matchCounts.put(name, matchCounts.get(name) + 1);
                    for (int i = 0; i < metrics.length; i++) {
                        double v = BenchmarkCohort.metricValue(
                                match, team, metrics[i]);
                        if (Double.isFinite(v)) {
                            sums.get(name)[i] += v;
                            counts.get(name)[i]++;
                        }
                    }
                }
            }
        }
        List<TeamLine> out = new ArrayList<>();
        for (String team : sums.keySet()) {
            double[] values = new double[metrics.length];
            for (int i = 0; i < metrics.length; i++) {
                values[i] = counts.get(team)[i] == 0 ? Double.NaN
                        : sums.get(team)[i] / counts.get(team)[i];
            }
            out.add(new TeamLine(team, matchCounts.get(team), values));
        }
        Collections.sort(out, new Comparator<TeamLine>() {
            @Override
            public int compare(TeamLine a, TeamLine b) {
                return a.team.compareTo(b.team);
            }
        });
        return out;
    }

    /**
     * Similar teams on percentile vectors of the benchmark metrics
     * (PPDA mirrored). Refuses below 8 teams with at least
     * {@link #MIN_TEAM_MATCHES} pooled matches each.
     */
    static Similarity similarTeams(List<StatsBombStore.Match> matches,
                                   String team, int limit) {
        List<TeamLine> all = teamLines(matches);
        List<TeamLine> usable = new ArrayList<>();
        TeamLine subject = null;
        for (TeamLine line : all) {
            if (line.team.equals(team)) subject = line;
            if (line.matches >= MIN_TEAM_MATCHES) usable.add(line);
        }
        if (subject == null) {
            return new Similarity(false, team == null ? "" : team, usable.size(),
                    all.size() - usable.size(),
                    Collections.<Similar>emptyList(),
                    "Team similarity not shown: " + team
                            + " is not in the imported pool.",
                    "Teamähnlichkeit nicht gezeigt: " + team
                            + " ist nicht im importierten Pool.");
        }
        if (subject.matches < MIN_TEAM_MATCHES
                || usable.size() < BenchmarkDistribution.MIN_COHORT + 1) {
            return new Similarity(false, team, usable.size(),
                    all.size() - usable.size(),
                    Collections.<Similar>emptyList(),
                    "Team similarity refused: " + usable.size()
                            + " teams with at least " + MIN_TEAM_MATCHES
                            + " pooled matches (need "
                            + (BenchmarkDistribution.MIN_COHORT + 1)
                            + "); " + team + " has " + subject.matches + ".",
                    "Teamähnlichkeit abgelehnt: " + usable.size()
                            + " Teams mit mindestens " + MIN_TEAM_MATCHES
                            + " gepoolten Spielen (nötig "
                            + (BenchmarkDistribution.MIN_COHORT + 1)
                            + "); " + team + " hat " + subject.matches + ".");
        }
        // Dimensions unavailable in this pool (e.g. PPDA below its
        // defensive-action floor in every match) are dropped, not
        // fatal: similarity reads the metrics the pool actually has.
        // Fewer than three usable dimensions still refuses below.
        java.util.List<BenchmarkCohort.Metric> usableMetrics = new ArrayList<>();
        for (BenchmarkCohort.Metric metric : BenchmarkCohort.Metric.values()) {
            if (!Double.isFinite(subject.values[metric.ordinal()])) continue;
            int finite = 0;
            for (TeamLine line : usable) {
                if (Double.isFinite(line.values[metric.ordinal()])) finite++;
            }
            if (finite >= BenchmarkDistribution.MIN_COHORT + 1) usableMetrics.add(metric);
        }
        BenchmarkCohort.Metric[] metrics = usableMetrics.toArray(
                new BenchmarkCohort.Metric[0]);
        double[] subjectVector = metrics.length >= 3
                ? teamVector(usable, subject, metrics) : new double[]{Double.NaN};
        if (!allFinite(subjectVector)) {
            return new Similarity(false, team, usable.size(), 0,
                    Collections.<Similar>emptyList(),
                    "Team similarity refused: " + team
                            + " is missing a vector metric in this pool.",
                    "Teamähnlichkeit abgelehnt: " + team
                            + " fehlt eine Vektormetrik in diesem Pool.");
        }
        List<Similar> nearest = new ArrayList<>();
        int skipped = 0;
        for (TeamLine line : usable) {
            if (line.team.equals(team)) continue;
            double[] vector = teamVector(usable, line, metrics);
            if (!allFinite(vector)) {
                skipped++;
                continue;
            }
            String[] en = new String[metrics.length];
            String[] de = new String[metrics.length];
            for (int i = 0; i < metrics.length; i++) {
                en[i] = metrics[i].label(false);
                de[i] = metrics[i].label(true);
            }
            nearest.add(new Similar(line.team + " (" + line.matches
                    + " matches)", cosine(subjectVector, vector),
                    euclidean(subjectVector, vector), vector, subjectVector,
                    en, de));
        }
        Collections.sort(nearest, new Comparator<Similar>() {
            @Override
            public int compare(Similar a, Similar b) {
                int c = Double.compare(a.euclidean, b.euclidean);
                return c != 0 ? c : a.label.compareTo(b.label);
            }
        });
        if (limit > 0 && nearest.size() > limit) {
            nearest = new ArrayList<>(nearest.subList(0, limit));
        }
        return new Similarity(true, team, usable.size(), skipped, nearest,
                "", "");
    }

    private static double[] teamVector(List<TeamLine> lines, TeamLine subject,
                                       BenchmarkCohort.Metric[] metrics) {
        double[] vector = new double[metrics.length];
        for (int i = 0; i < metrics.length; i++) {
            List<Double> values = new ArrayList<>();
            for (TeamLine line : lines) values.add(line.values[metrics[i].ordinal()]);
            vector[i] = midRankPercentile(values, subject.values[metrics[i].ordinal()],
                    metrics[i].higherBetter);
        }
        return vector;
    }


    static String possessionAdjustedReading(PlayerLine line, boolean german) {
        return PlayerCohortReadiness.possessionAdjustedReading(line, german);
    }

    static String fmt(double v) {
        if (!Double.isFinite(v)) return "—";
        return String.format(Locale.ROOT, "%.2f", v);
    }
}
