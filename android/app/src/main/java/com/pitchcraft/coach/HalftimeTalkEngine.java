package com.pitchcraft.coach;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Facts for the France–Croatia 2018 final half-time practice. */
final class HalftimeTalkEngine {
    static final String SCORE_SOURCE_URL = "https://www.fff.fr/selection/matchs/1266-france-croatie.html";
    static final String COACH_VIDEO_URL = "https://www.youtube.com/watch?v=f26gGzv0-Qs";
    static final String COACH_REPORT_URL = "https://www.indiatoday.in/sports/fifa-world-cup-2018/story/watch-didier-deschamps-half-time-speech-before-france-won-world-cup-1292845-2018-07-22";
    static final String COACH_TACTICAL_REPORT_URL = "https://www.sportsjoe.ie/football/didier-deschamps-world-cup-final-half-time-team-talk-finally-released-169041";
    static final long TIME_LIMIT_MS = 5 * 60 * 1000L;

    // The FFF match record places France 2–1 ahead at the break. The bundled StatsBomb sample
    // contains every shot but omits Mandžukić's first-half own-goal event, so the score cannot
    // safely be reconstructed from that trimmed event list.
    private static final int HALF_TIME_HOME_GOALS = 2;
    private static final int HALF_TIME_AWAY_GOALS = 1;

    static final class Result {
        String homeTeam;
        String awayTeam;
        int halfTimeHomeGoals;
        int halfTimeAwayGoals;
        Integer finalHomeGoals;
        Integer finalAwayGoals;
        int firstHalfHomeShots;
        int firstHalfAwayShots;
        int secondHalfHomeShots;
        int secondHalfAwayShots;
        int secondHalfHomeGoals;
        int secondHalfAwayGoals;
        double firstHalfHomeXg;
        double firstHalfAwayXg;
        double secondHalfHomeXg;
        double secondHalfAwayXg;
        boolean firstHalfHomeXgComplete = true;
        boolean firstHalfAwayXgComplete = true;
        boolean secondHalfHomeXgComplete = true;
        boolean secondHalfAwayXgComplete = true;
        boolean sample;
        boolean truncated;
        int eventsInStore;
        int totalEvents;
        long refreshedAtMs;
        String matchTitle;
        String attribution;

        String coverageLine() {
            if (sample) {
                return "StatsBomb sample: " + eventsInStore + " of " + totalEvents
                        + " events. Every shot is included, so shot totals are complete. Provider xG is shown only when every shot in that half has a value; other event totals are partial.";
            }
            String line = "StatsBomb event data: " + eventsInStore + " events.";
            return truncated ? line + " The stored event list is truncated, so shot totals may be incomplete." : line;
        }

        boolean hasFinalScore() {
            return finalHomeGoals != null && finalAwayGoals != null;
        }

        String freshnessLine() {
            if (refreshedAtMs <= 0) {
                return sample ? "Bundled offline sample; no successful refresh is recorded."
                        : "No successful StatsBomb refresh is recorded for this copy.";
            }
            String date = new SimpleDateFormat("d MMM yyyy", Locale.getDefault())
                    .format(new Date(refreshedAtMs));
            return "Last successful StatsBomb refresh: " + date + ".";
        }

        String xg(double value) {
            return String.format(Locale.ROOT, "%.2f", value);
        }
    }

    private HalftimeTalkEngine() {
    }

    static boolean supports(StatsBombStore.Match match) {
        return match != null
                && match.id == StatsBombStore.SAMPLE_MATCH_ID
                && "France".equalsIgnoreCase(match.homeTeam)
                && "Croatia".equalsIgnoreCase(match.awayTeam);
    }

    static Result analyse(StatsBombStore.Match match) {
        if (!supports(match)) return null;
        Result out = new Result();
        out.homeTeam = match.homeTeam;
        out.awayTeam = match.awayTeam;
        out.halfTimeHomeGoals = HALF_TIME_HOME_GOALS;
        out.halfTimeAwayGoals = HALF_TIME_AWAY_GOALS;
        out.finalHomeGoals = match.homeScore;
        out.finalAwayGoals = match.awayScore;
        out.sample = match.sample;
        out.truncated = match.truncated;
        out.eventsInStore = match.events == null ? 0 : match.events.size();
        out.totalEvents = match.totalEvents;
        out.refreshedAtMs = match.refreshedAtMs;
        out.matchTitle = matchTitle(match);
        out.attribution = StatsBombStore.attribution(match);

        List<StatsBombStore.Event> events = match.events;
        if (events != null) {
            for (StatsBombStore.Event event : events) {
                if (event == null || !"Shot".equals(event.type)) continue;
                boolean home = match.homeTeam.equals(event.team);
                boolean away = match.awayTeam.equals(event.team);
                if (!home && !away) continue;
                if (event.period == 1) {
                    if (home) out.firstHalfHomeShots++;
                    else out.firstHalfAwayShots++;
                    if (event.xg == null) {
                        if (home) out.firstHalfHomeXgComplete = false;
                        else out.firstHalfAwayXgComplete = false;
                    } else if (home) {
                        out.firstHalfHomeXg += event.xg;
                    } else {
                        out.firstHalfAwayXg += event.xg;
                    }
                } else if (event.period == 2) {
                    if (home) out.secondHalfHomeShots++;
                    else out.secondHalfAwayShots++;
                    if (event.xg == null) {
                        if (home) out.secondHalfHomeXgComplete = false;
                        else out.secondHalfAwayXgComplete = false;
                    } else if (home) {
                        out.secondHalfHomeXg += event.xg;
                    } else {
                        out.secondHalfAwayXg += event.xg;
                    }
                }
            }
        }

        // Use the official full-time score plus the sourced half-time score. This preserves the
        // own goal that is absent from the bundled trimmed event list.
        if (match.homeScore != null) {
            out.secondHalfHomeGoals = Math.max(0, match.homeScore - out.halfTimeHomeGoals);
        }
        if (match.awayScore != null) {
            out.secondHalfAwayGoals = Math.max(0, match.awayScore - out.halfTimeAwayGoals);
        }
        return out;
    }

    private static String matchTitle(StatsBombStore.Match match) {
        StringBuilder title = new StringBuilder(match.homeTeam).append(" v ").append(match.awayTeam);
        if (!match.competition.isEmpty()) title.append(" · ").append(match.competition);
        if (!match.season.isEmpty()) title.append(' ').append(match.season);
        if (!match.stage.isEmpty()) title.append(" · ").append(match.stage);
        if (!match.date.isEmpty()) title.append(" · ").append(match.date);
        return title.toString();
    }
}
