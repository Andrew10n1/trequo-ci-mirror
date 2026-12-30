package com.pitchcraft.coach;

import org.json.JSONArray;

import java.util.List;
import java.util.Locale;

/**
 * Coach-written KPI → stored-data check (2026-12-14). The coach types a KPI in their own words
 * against a match they logged; this class looks for an observed count using the SAME functions
 * the analysis surfaces use. It reports OBSERVED / NO DATA / NOT CHECKABLE — never "you improved",
 * never a score, never a claim about performance. Pure logic: no Views, no store writes.
 *
 * <p>This closes the loop premium tools do not offer a coach: write a principle in your game model,
 * then see what the stored evidence actually says about it. A keyword match is a HYPOTHESIS about
 * which count is relevant — it is labelled as such, and the number it returns is a count from the
 * log, not a verdict on the principle.
 */
final class ModelKpiCheck {

    enum Status { OBSERVED, NO_DATA, NOT_CHECKABLE }

    static final class Result {
        final Status status;
        final String metric;
        final String reading;
        final int count;

        Result(Status status, String metric, String reading, int count) {
            this.status = status;
            this.metric = metric == null ? "" : metric;
            this.reading = reading == null ? "" : reading;
            this.count = count;
        }
    }

    private ModelKpiCheck() {
    }

    /** Conversation from the stored event array to pure report events. */
    static Result check(String kpi, JSONArray events) {
        return check(kpi, events == null ? null : MatchDataReport.parseEvents(events));
    }

    /** Pure check over parsed events (no JSON dependency at the test boundary). An empty KPI or
     *  an empty log is NOT_CHECKABLE / NO_DATA — never an invented zero. */
    static Result check(String kpi, List<MatchDataReport.Event> events) {
        if (kpi == null || kpi.trim().isEmpty() || events == null || events.isEmpty()) {
            return new Result(Status.NO_DATA, "", "No KPI written or no match events logged yet.", 0);
        }
        String text = kpi.toLowerCase(Locale.ROOT);
        MatchDataReport report = MatchDataReport.of(events);

        // Press / high press → pressure events logged by the coach.
        if (containsAny(text, "press", "ganz", "analyse", "anpress")) {
            int n = report.countOf("pressure", "us");
            return observed("Pressures (logged)", n,
                    "Pressure events logged · " + report.n + " events in this match.");
        }
        // Recover / win the ball high → final-third ball wins by zone, not invented positions.
        if (containsAny(text, "recover", "ball win", "gewinn", "turnover", "errong")) {
            int n = report.countOfTypeInZone("recovery", "us", 2);
            return observed("Recoveries in attacking third (logged)", n,
                    "Attacking-third recoveries · logged zones, not exact spots.");
        }
        // Build out / play from the back → passes logged in the defensive third.
        if (containsAny(text, "build", "ausbau", "spielaufbau", "from the back", "short pass", "pass")) {
            int n = report.countOfTypeInZone("pass", "us", 0);
            return observed("Passes from defensive third (logged)", n,
                    "Build-up passes · defensive-third count from the log.");
        }
        // Shots / finish → logged shots.
        if (containsAny(text, "shot", "finish", "tor", "chance", "schuss")) {
            int n = report.countOf("shot", "us");
            return observed("Shots (logged)", n,
                    "Shot count from the log · chance quality only where xG was recorded.");
        }
        // Default: no honest mapping — say so, do not guess a number.
        return new Result(Status.NOT_CHECKABLE, "",
                "This KPI has no count in the current log. Write it against a pressure, recovery, pass or shot to check it.",
                0);
    }

    private static Result observed(String metric, int count, String reading) {
        return new Result(Status.OBSERVED, metric, reading, count);
    }

    private static boolean containsAny(String text, String... keys) {
        for (String k : keys) if (text.contains(k)) return true;
        return false;
    }

    /** One display line, with the status word first. Kept here so the UI never has to invent it. */
    static String display(Result r) {
        switch (r.status) {
            case OBSERVED:
                return "OBSERVED · " + r.metric + ": " + r.count + ". " + r.reading;
            case NOT_CHECKABLE:
                return "NOT CHECKABLE · " + r.reading;
            case NO_DATA:
            default:
                return "NO DATA · " + r.reading;
        }
    }
}
