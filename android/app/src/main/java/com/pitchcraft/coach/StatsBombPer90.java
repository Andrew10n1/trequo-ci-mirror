package com.pitchcraft.coach;
import java.util.ArrayList;
import java.util.List;
/**
 * Per-90, minutes and opponent-shrinkage readings for
 * {@link StatsBombAnalysis} (god-file split, fix-all lane 5 2026-12-24),
 * moved verbatim (W4 integration: nested-type/method
 * references qualified — extraction as landed did not compile). StatsBombAnalysis keeps delegating wrappers with the
 * original signatures, so no caller changed.
 */
final class StatsBombPer90 {
    private StatsBombPer90() { }

    /**
     * D-22 event-span minutes estimate per player (fallback only):
     * first-to-last on-ball event span. Labelled estimate — exposure
     * for per-90, never exact minutes. Lineup minutes from
     * Starting XI/subs ({@link StatsBombStore.Match#lineupMinutes})
     * are preferred wherever the import carried them.
     */
    static java.util.Map<String, Double> playerMinutesEstimate(
            List<StatsBombStore.Event> events) {
        java.util.Map<String, double[]> span = new java.util.HashMap<>();
        for (StatsBombStore.Event e : StatsBombAnalysis.ordered(events)) {
            if (e == null) continue;
            if (e.player == null || e.player.isEmpty()) continue;
            double t = e.minute + e.second / 60.0;
            double[] s = span.get(e.player);
            if (s == null) { s = new double[]{t, t}; span.put(e.player, s); }
            s[0] = Math.min(s[0], t); s[1] = Math.max(s[1], t);
        }
        java.util.Map<String, Double> out = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, double[]> en : span.entrySet()) {
            out.put(en.getKey(), Math.max(0.0, en.getValue()[1] - en.getValue()[0]));
        }
        return out;
    }


    static StatsBombAnalysis.Minutes playerMinutes(StatsBombStore.Match match) {
        if (match != null && match.lineupMinutes != null
                && !match.lineupMinutes.isEmpty()) {
            return new StatsBombAnalysis.Minutes(match.lineupMinutes, true);
        }
        return new StatsBombAnalysis.Minutes(playerMinutesEstimate(
                match == null ? null : match.events), false);
    }

    /** D-22 surface line: volume leader and per-90 leader side by side, so a
        ranking never silently rewards minutes. Refusals keep counts. */
    static String per90LeaderReading(List<StatsBombStore.Event> events, String team) {
        return per90LeaderReading(events, team, false);
    }

    static String per90LeaderReading(List<StatsBombStore.Event> events, String team,
                                     boolean german) {
        return per90LeaderReading(events, team,
                new StatsBombAnalysis.Minutes(playerMinutesEstimate(events), false), german);
    }

    /** Match-aware per-90: lineup minutes when the import carried them. */
    static String per90LeaderReading(StatsBombStore.Match match, String team) {
        return per90LeaderReading(match, team, false);
    }

    static String per90LeaderReading(StatsBombStore.Match match, String team,
                                     boolean german) {
        if (match == null) {
            return team + (german ? " pro 90: kein Spiel." : " per-90: no match.");
        }
        return per90LeaderReading(match.events, team, playerMinutes(match), german);
    }

    private static String per90LeaderReading(List<StatsBombStore.Event> events,
                                             String team, StatsBombAnalysis.Minutes minutes,
                                             boolean german) {
        // Lane C: limit 0 = every player searched. The old top-5
        // volume cut could hide the true per-90 leader while the
        // label claimed an unqualified leader.
        List<StatsBombAnalysis.PlayerCount> pressers = StatsBombAnalysis.topPressers(events, team, 0);
        if (pressers.isEmpty()) {
            return german
                    ? team + " pro 90: keine Pressingaktionen aufgezeichnet, daher"
                            + " keine Pro-90-Rangliste."
                    : team + " per-90: no pressures recorded, so no per-90 ranking.";
        }
        StatsBombAnalysis.PlayerCount volume = pressers.get(0);
        StringBuilder sb = new StringBuilder(team)
                .append(german ? " Pressingaktionen: Spitzenreiter gesamt "
                        : " pressures: volume leader ")
                .append(volume.player).append(" (").append(volume.count).append("). ");
        String bestPlayer = "";
        double bestRate = -1;
        int bestCount = 0;
        double bestMinutes = 0;
        int eligible = 0;
        for (StatsBombAnalysis.PlayerCount p : pressers) {
            double m = minutes.of(p.player);
            if (m >= 30.0) {
                eligible++;
                if (p.count * 90.0 / m > bestRate) {
                    bestRate = p.count * 90.0 / m;
                    bestPlayer = p.player; bestCount = p.count; bestMinutes = m;
                }
            }
        }
        if (bestPlayer.isEmpty()) {
            sb.append(per90Reading(volume.player, "pressures", volume.count,
                    minutes.of(volume.player), minutes.lineup, german));
        } else if (german) {
            sb.append("Pro-90-Spitzenreiter (alle ").append(eligible)
                    .append(" Spieler mit mindestens 30 Minuten durchsucht, nicht"
                            + " nur die Top 5 nach Volumen): ")
                    .append(per90Reading(bestPlayer, "pressures", bestCount,
                            bestMinutes, minutes.lineup, german));
        } else {
            sb.append("Per-90 leader (all ").append(eligible)
                    .append(" players with >=30 minutes searched, not "
                            + "only the top 5 by volume): ")
                    .append(per90Reading(bestPlayer, "pressures", bestCount,
                            bestMinutes, minutes.lineup, german));
        }
        // D-22: per-90 leaders beyond pressures, same minutes source.
        sb.append(" ").append(per90MetricLeader(events, team, minutes,
                "progressive passes", german));
        sb.append(" ").append(per90MetricLeader(events, team, minutes, "shots", german));
        return sb.toString();
    }

    /** Volume vs per-90 leader for one count metric; refusal keeps counts. */
    private static String per90MetricLeader(List<StatsBombStore.Event> events,
                                            String team, StatsBombAnalysis.Minutes minutes,
                                            String metric, boolean german) {
        java.util.Map<String, Integer> counts = new java.util.HashMap<>();
        if ("progressive passes".equals(metric)) {
            for (StatsBombStore.MapPoint p : StatsBombAnalysis.progressivePasses(events, team)) {
                if (p.player != null && !p.player.isEmpty()) {
                    counts.merge(p.player, 1, Integer::sum);
                }
            }
        } else {
            for (StatsBombStore.Event e : StatsBombAnalysis.ordered(events)) {
                if (e != null && team != null && team.equals(e.team)
                        && "Shot".equals(e.type)
                        && e.player != null && !e.player.isEmpty()) {
                    counts.merge(e.player, 1, Integer::sum);
                }
            }
        }
        if (counts.isEmpty()) {
            return german
                    ? team + " " + metricLabel(metric, true)
                            + ": keine aufgezeichnet, keine Pro-90-Rangliste."
                    : team + " " + metric + ": none recorded, no per-90 ranking.";
        }
        // Lane C: limit 0 = every player searched (see pressures).
        List<StatsBombAnalysis.PlayerCount> ranked = StatsBombAnalysis.topCounts(counts, 0);
        StatsBombAnalysis.PlayerCount volume = ranked.get(0);
        String bestPlayer = "";
        double bestRate = -1;
        int bestCount = 0;
        double bestMinutes = 0;
        int eligible = 0;
        for (StatsBombAnalysis.PlayerCount p : ranked) {
            double m = minutes.of(p.player);
            if (m >= 30.0) {
                eligible++;
                if (p.count * 90.0 / m > bestRate) {
                    bestRate = p.count * 90.0 / m;
                    bestPlayer = p.player; bestCount = p.count; bestMinutes = m;
                }
            }
        }
        if (bestPlayer.isEmpty()) {
            if (german) {
                return team + " " + metricLabel(metric, true)
                        + ": Spitzenreiter gesamt " + volume.player
                        + " (" + volume.count + "). "
                        + per90Reading(volume.player, metric, volume.count,
                                minutes.of(volume.player), minutes.lineup, true);
            }
            return team + " " + metric + ": volume leader " + volume.player
                    + " (" + volume.count + "). "
                    + per90Reading(volume.player, metric, volume.count,
                            minutes.of(volume.player), minutes.lineup, false);
        }
        if (german) {
            return team + " " + metricLabel(metric, true)
                    + ": Spitzenreiter gesamt " + volume.player
                    + " (" + volume.count + "); Pro-90-Spitzenreiter (alle " + eligible
                    + " Spieler mit mindestens 30 Minuten durchsucht, nicht nur"
                    + " die Top 5 nach Volumen) "
                    + per90Reading(bestPlayer, metric, bestCount, bestMinutes,
                            minutes.lineup, true);
        }
        return team + " " + metric + ": volume leader " + volume.player
                + " (" + volume.count + "); per-90 leader (all " + eligible
                + " players with >=30 minutes searched, not only the "
                + "top 5 by volume) "
                + per90Reading(bestPlayer, metric, bestCount, bestMinutes,
                        minutes.lineup, false);
    }

    /**
     * D-16 fitted shrinkage: leave-one-match-out choice of k over
     * {0, 0.5, 1, 2, 3, 5, 8, 13, 21} predicting each team-match
     * line's metric-against from the opponent's other matches.
     * Rows are {oppSumOther, oppMatchesOther, poolMeanOther, actual}.
     * Returns {k, looMseAtK, looMseAtAssumed, lines} or null when
     * fewer than 12 predictable lines (k then stays ASSUMED 3).
     */
    static double[] fitShrinkageK(List<double[]> rows) {
        if (rows == null || rows.size() < 12) return null;
        double[] candidates = {0, 0.5, 1, 2, 3, 5, 8, 13, 21};
        double bestK = StatsBombAnalysis.ASSUMED_SHRINKAGE_K;
        double bestMse = Double.MAX_VALUE;
        double assumedMse = Double.NaN;
        for (double k : candidates) {
            double se = 0;
            for (double[] row : rows) {
                double pred = (row[0] + k * row[2]) / (row[1] + k);
                se += (pred - row[3]) * (pred - row[3]);
            }
            double mse = se / rows.size();
            if (k == StatsBombAnalysis.ASSUMED_SHRINKAGE_K) assumedMse = mse;
            if (mse < bestMse) {
                bestMse = mse;
                bestK = k;
            }
        }
        return new double[]{bestK, bestMse, assumedMse, rows.size()};
    }

    /** LOO rows for provider-xG-against over the usable pool. */
    private static List<double[]> opponentXgRows(
            List<StatsBombStore.Match> usable) {
        List<double[]> rows = new ArrayList<>();
        for (StatsBombStore.Match match : usable) {
            for (String team : new String[]{match.homeTeam, match.awayTeam}) {
                if (team == null || team.isEmpty()) continue;
                String opponent = team.equals(match.homeTeam)
                        ? match.awayTeam : match.homeTeam;
                if (opponent == null || opponent.isEmpty()) continue;
                double oppSum = 0;
                int oppMatches = 0;
                double poolSum = 0;
                int poolLines = 0;
                for (StatsBombStore.Match other : usable) {
                    if (other == match) continue;
                    for (String t : new String[]{other.homeTeam, other.awayTeam}) {
                        if (t == null || t.isEmpty()) continue;
                        String third = t.equals(other.homeTeam)
                                ? other.awayTeam : other.homeTeam;
                        poolSum += StatsBombAnalysis.teamXg(other.events, third);
                        poolLines++;
                    }
                    if (opponent.equals(other.homeTeam)
                            || opponent.equals(other.awayTeam)) {
                        String third = opponent.equals(other.homeTeam)
                                ? other.awayTeam : other.homeTeam;
                        oppSum += StatsBombAnalysis.teamXg(other.events, third);
                        oppMatches++;
                    }
                }
                if (oppMatches >= StatsBombAnalysis.MIN_OPPONENT_MATCHES && poolLines > 0) {
                    rows.add(new double[]{oppSum, oppMatches,
                            poolSum / poolLines, StatsBombAnalysis.teamXg(match.events, team)});
                }
            }
        }
        return rows;
    }

    /**
     * D-16 opponent-strength prior from the imported pool: the opponent's
     * provider-xG conceded per match in OTHER imported matches, shrunk
     * toward the pool mean. Shrinkage k is fitted by leave-one-match-out
     * CV when the pool carries at least 12 predictable lines, else
     * ASSUMED k=3 — the reading says which, with the LOO errors.
     * Adjusted xG = raw xG scaled by poolMean / shrunkOpponentConceded.
     * Refuses with counts below {@link #StatsBombAnalysis.MIN_OPPONENT_MATCHES} other
     * opponent matches; descriptive, not causal, never a fitted Elo.
     */
    static String opponentAdjustedXgReading(List<StatsBombStore.Match> pool,
                                            StatsBombStore.Match match, String team) {
        return opponentAdjustedXgReading(pool, match, team, false);
    }

    static String opponentAdjustedXgReading(List<StatsBombStore.Match> pool,
                                            StatsBombStore.Match match, String team,
                                            boolean german) {
        if (pool == null || match == null || team == null) {
            return german
                    ? "Gegnerbereinigtes xG nicht gezeigt: kein importierter Pool."
                    : "Opponent-adjusted xG not shown: no imported pool.";
        }
        String opponent = team.equals(match.homeTeam) ? match.awayTeam : match.homeTeam;
        double raw = StatsBombAnalysis.teamXg(match.events, team);
        List<StatsBombStore.Match> usable = new ArrayList<>();
        double poolConcededSum = 0;
        int poolTeamMatches = 0;
        double oppConcededSum = 0;
        int oppMatches = 0;
        for (StatsBombStore.Match m : pool) {
            if (m == null || m.truncated || m.events == null) continue;
            usable.add(m);
            if (m == match) continue;
            for (String t : new String[]{m.homeTeam, m.awayTeam}) {
                if (t == null || t.isEmpty()) continue;
                String other = t.equals(m.homeTeam) ? m.awayTeam : m.homeTeam;
                poolConcededSum += StatsBombAnalysis.teamXg(m.events, other);
                poolTeamMatches++;
            }
            if (opponent != null && (opponent.equals(m.homeTeam)
                    || opponent.equals(m.awayTeam))) {
                String other = opponent.equals(m.homeTeam) ? m.awayTeam : m.homeTeam;
                oppConcededSum += StatsBombAnalysis.teamXg(m.events, other);
                oppMatches++;
            }
        }
        if (oppMatches < StatsBombAnalysis.MIN_OPPONENT_MATCHES || poolTeamMatches == 0) {
            if (german) {
                return team + " gegnerbereinigtes xG nicht gezeigt: " + oppMatches
                        + " andere importierte Spiele für " + opponent
                        + " (mindestens " + StatsBombAnalysis.MIN_OPPONENT_MATCHES
                        + " nötig). Rohes xG " + xgText(raw, true)
                        + " bleibt unbereinigt; importiere mehr Spiele mit diesem Gegner.";
            }
            return team + " opponent-adjusted xG not shown: " + oppMatches
                    + " other imported matches for " + opponent + " (need "
                    + StatsBombAnalysis.MIN_OPPONENT_MATCHES + "). Raw xG "
                    + StatsBombAnalysis.formatXg(raw) + " stays unadjusted; import more matches "
                    + "involving this opponent.";
        }
        double poolMean = poolConcededSum / poolTeamMatches;
        double[] fitted = fitShrinkageK(opponentXgRows(usable));
        double k = fitted == null ? StatsBombAnalysis.ASSUMED_SHRINKAGE_K : fitted[0];
        double shrunk = (oppConcededSum + k * poolMean) / (oppMatches + k);
        if (shrunk <= 0 || poolMean <= 0) {
            if (german) {
                return team + " gegnerbereinigtes xG nicht gezeigt: Gegner ließ in "
                        + oppMatches + " anderen Spielen kein Provider-xG zu. Rohes xG "
                        + xgText(raw, true) + " bleibt unbereinigt.";
            }
            return team + " opponent-adjusted xG not shown: opponent conceded no "
                    + "provider xG in " + oppMatches + " other matches. Raw xG "
                    + StatsBombAnalysis.formatXg(raw) + " stays unadjusted.";
        }
        double adjusted = raw * poolMean / shrunk;
        if (german) {
            String kLabelDe = fitted == null
                    ? "ANGENOMMENE Schrumpfung k=3 (Pool zu dünn, um k zu fitten:"
                            + " 12 vorhersagbare Team-Spiel-Zeilen nötig)"
                    : "Schrumpfung k=" + trimK(k).replace('.', ',')
                            + " per Leave-one-match-out-CV auf " + (int) fitted[3]
                            + " Zeilen gefittet (LOO-MSE " + xgText(fitted[1], true)
                            + " vs. k=3 " + xgText(fitted[2], true) + ")";
            return team + " xG " + xgText(raw, true) + " roh, " + xgText(adjusted, true)
                    + " gegnerbereinigt (" + kLabelDe + "; " + opponent
                    + " ließ " + xgText(oppConcededSum / oppMatches, true)
                    + " xG/Spiel in " + oppMatches
                    + " anderen importierten Spielen zu, Pool "
                    + xgText(poolMean, true)
                    + "). Deskriptiver Prior, kein gefittetes Stärkemodell.";
        }
        String kLabel = fitted == null
                ? "ASSUMED shrinkage k=3 (pool too thin to fit k: need 12 "
                        + "predictable team-match lines)"
                : "shrinkage k=" + trimK(k) + " fitted by leave-one-match-out "
                        + "CV on " + (int) fitted[3] + " lines (LOO MSE "
                        + StatsBombAnalysis.formatXg(fitted[1]) + " vs k=3 " + StatsBombAnalysis.formatXg(fitted[2]) + ")";
        return team + " xG " + StatsBombAnalysis.formatXg(raw) + " raw, " + StatsBombAnalysis.formatXg(adjusted)
                + " opponent-adjusted (" + kLabel + "; " + opponent
                + " conceded " + StatsBombAnalysis.formatXg(oppConcededSum / oppMatches)
                + " xG/match in " + oppMatches + " other imported matches vs pool "
                + StatsBombAnalysis.formatXg(poolMean) + "). Descriptive prior, not a fitted "
                + "strength model.";
    }

    /** Lane C deep-model reading; body in StatsBombDeepRead. */
    static String deepModelsReading(List<StatsBombStore.Match> pool,
                                    StatsBombStore.Match match, String team, boolean german) {
        return StatsBombDeepRead.deepModelsReading(pool, match, team, german);
    }

    /** Lane C JSON export bundle; body in StatsBombDeepRead. */
    static String exportBundleJson(List<StatsBombStore.Match> pool,
                                   StatsBombStore.Match match, String team, String sourceLabel) {
        return StatsBombDeepRead.exportBundleJson(pool, match, team, sourceLabel);
    }


    static String trimK(double k) {
        return k == Math.floor(k) ? String.valueOf((long) k)
                : String.format(java.util.Locale.ROOT, "%.1f", k);
    }

    static String per90Reading(String player, String metric, int count, double minutes) {
        return per90Reading(player, metric, count, minutes, false, false);
    }

    static String per90Reading(String player, String metric, int count,
                               double minutes, boolean lineupMinutes) {
        return per90Reading(player, metric, count, minutes, lineupMinutes, false);
    }

    static String per90Reading(String player, String metric, int count,
                               double minutes, boolean lineupMinutes, boolean german) {
        if (german) {
            String kindDe = lineupMinutes ? "Aufstellungsminuten" : "geschätzten Minuten";
            String label = metricLabel(metric, true);
            if (minutes < 30.0) {
                return player + " " + label + ": " + count + " in "
                        + (lineupMinutes ? "" : "~") + Math.round(minutes) + " " + kindDe
                        + " — pro 90 unter 30 Minuten verweigert (eine Rangliste"
                        + " nach Volumen würde irreführen).";
            }
            return player + " " + label + ": " + count + " in "
                    + (lineupMinutes ? "" : "~") + Math.round(minutes) + " " + kindDe
                    + " = " + String.format(java.util.Locale.ROOT, "%.2f",
                            count * 90.0 / minutes).replace('.', ',') + " pro 90 ("
                    + (lineupMinutes
                            ? "Aufstellungsminuten aus Startelf + Auswechslungen"
                            : "Schätzung aus der Ereignisspanne, keine Aufstellungsminuten")
                    + ").";
        }
        String kind = lineupMinutes ? "lineup minutes" : "estimated minutes";
        if (minutes < 30.0) {
            return player + " " + metric + ": " + count + " in "
                    + (lineupMinutes ? "" : "~") + Math.round(minutes) + " " + kind
                    + " — per-90 refused below 30 minutes (volume ranking "
                    + "would mislead).";
        }
        return player + " " + metric + ": " + count + " in "
                + (lineupMinutes ? "" : "~") + Math.round(minutes) + " " + kind
                + " = " + String.format(java.util.Locale.ROOT, "%.2f",
                        count * 90.0 / minutes) + " per 90 ("
                + (lineupMinutes
                        ? "lineup minutes from Starting XI + substitutions"
                        : "event-span estimate, not lineup minutes")
                + ").";
    }

    /** Display label for a per-90 metric key; unknown keys pass through. */
    private static String metricLabel(String metric, boolean german) {
        if (!german || metric == null) return metric;
        switch (metric) {
            case "pressures": return "Pressingaktionen";
            case "progressive passes": return "progressive Pässe";
            case "shots": return "Schüsse";
            default: return metric;
        }
    }

    /** formatXg with DE decimal comma; an unknown total stays named. */
    private static String xgText(double value, boolean german) {
        String text = StatsBombAnalysis.formatXg(value);
        if (!german) return text;
        return "unknown".equals(text) ? "unbekannt" : text.replace('.', ',');
    }

}
