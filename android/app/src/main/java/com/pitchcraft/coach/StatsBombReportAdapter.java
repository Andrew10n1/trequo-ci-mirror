package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * StatsBomb events read through the existing match-data arithmetic. The events come from Lane
 * 1's {@link StatsBombStore} — its parser, its 120 x 80 coordinates, its fixed-pitch flip —
 * never from a second parser in this lane. Nothing here duplicates {@link MatchDataReport}:
 * the adapter translates one {@code StatsBombStore.Event} into one
 * {@code MatchDataReport.Event} and hands the list to {@code MatchDataReport.of(...)}, so the
 * bands, thirds, tallies, small-log caution and "questions, not findings" reads are exactly
 * the ones the logged-event report already produces. {@link MatchDataReport} carries the
 * xG arithmetic (provider xG summed per team/half, cumulative by minute); this adapter
 * only supplies the provider values on shots.
 *
 * Mapping, one event = one report event:
 * <ul>
 *   <li>Team: the focus team (the side the user is studying) reads as "us", the other side as
 *   "them" — the same two-sided shape the logged report expects.</li>
 *   <li>Type: a shot whose outcome is a goal reads as "goal" (one tally per event, goal taking
 *   precedence over shot, the way a logged "Goal" event counts once — see
 *   {@link StatsBombStore#isGoal}); other shots "shot"; passes "pass"; carries, duels,
 *   recoveries, interceptions, clearances, fouls and presses keep their own names; anything
 *   else keeps its StatsBomb type name, lower-cased.</li>
 *   <li>Third: {@link StatsBombStore#third(Double)} on the event's raw x. Raw StatsBomb
 *   coordinates always attack right (the possessing team attacks toward x = 120), so the
 *   third is read in the possessing team's frame for both sides — a focus-team event at
 *   x &gt; 80 sits in the focus team's attacking third, and an opposition event at x &gt; 80
 *   sits in the opposition's attacking third. An event with no location has no third, the
 *   same as a logged event with no zone.</li>
 *   <li>xG: a shot's StatsBomb provider xG rides through ({@link MatchDataReport.Event#xg});
 *   every other event carries 0, and {@link MatchDataReport} only sums xG for "shot" and
 *   "goal" types, so the totals are the provider's numbers, labelled as such.</li>
 * </ul>
 */
final class StatsBombReportAdapter {

    private StatsBombReportAdapter() {
    }

    /** The report for a StatsBomb event list, computed by {@link MatchDataReport} itself. */
    static MatchDataReport reportFor(List<StatsBombStore.Event> events, String focusTeam) {
        return MatchDataReport.of(toReportEvents(events, focusTeam));
    }

    static List<MatchDataReport.Event> toReportEvents(List<StatsBombStore.Event> events, String focusTeam) {
        List<MatchDataReport.Event> out = new ArrayList<>();
        if (events == null) return out;
        for (StatsBombStore.Event e : events) {
            if (e == null) continue;
            String team = focusTeam != null && focusTeam.equals(e.team) ? "us" : "them";
            // Provider xG rides with the shot (a goal is a shot that scored — "Shot" covers
            // both report types). Anything that is not a shot carries 0: xG is never invented.
            double xg = "Shot".equals(e.type) && e.xg != null ? e.xg : 0;
            // Passer/recipient ride with a pass (the trimmed sample's 30 passes, 29 with a
            // recipient, are the real network — see the format doc). Anything that is not a
            // pass carries neither: a pair is never inferred.
            String passer = "";
            String recipient = "";
            if ("Pass".equals(e.type)) {
                passer = e.player == null ? "" : e.player;
                recipient = e.recipient == null ? "" : e.recipient;
            }
            out.add(new MatchDataReport.Event(typeFor(e), team, zoneFor(e), e.minute, xg, passer, recipient));
        }
        return out;
    }

    /** The report type one StatsBomb event counts as. One event, one tally. */
    static String typeFor(StatsBombStore.Event e) {
        if (StatsBombStore.isGoal(e)) return "goal";
        if ("Shot".equals(e.type)) return "shot";
        if ("Pass".equals(e.type)) return "pass";
        String t = e.type == null ? "" : e.type.trim().toLowerCase(java.util.Locale.ROOT);
        if ("carry".equals(t)) return "carry";
        if ("duel".equals(t)) return "duel";
        if ("ball recovery".equals(t)) return "recovery";
        if ("interception".equals(t)) return "interception";
        if ("clearance".equals(t)) return "clearance";
        if ("foul committed".equals(t)) return "foul";
        if ("pressure".equals(t)) return "press";
        return t;
    }

    /** Third from the event's raw x, or "" when there is no location. */
    static String zoneFor(StatsBombStore.Event e) {
        String third = StatsBombStore.third(e.x);
        return third.isEmpty() ? "" : third + " third";
    }

    static List<StatsBombStore.Event> passesOf(List<StatsBombStore.Event> events) {
        List<StatsBombStore.Event> out = new ArrayList<>();
        if (events == null) return out;
        for (StatsBombStore.Event e : events) if (e != null && "Pass".equals(e.type)) out.add(e);
        return out;
    }

    static List<StatsBombStore.Event> shotsOf(List<StatsBombStore.Event> events) {
        List<StatsBombStore.Event> out = new ArrayList<>();
        if (events == null) return out;
        for (StatsBombStore.Event e : events) if (e != null && "Shot".equals(e.type)) out.add(e);
        return out;
    }

    /** How many events count as this report type for one side ("us" = focus team). */
    static int countType(List<StatsBombStore.Event> events, String focusTeam, String reportType, String side) {
        int n = 0;
        if (events == null) return 0;
        for (StatsBombStore.Event e : events) {
            if (e == null) continue;
            boolean us = focusTeam != null && focusTeam.equals(e.team);
            if ("us".equals(side) != us) continue;
            if (reportType.equals(typeFor(e))) n++;
        }
        return n;
    }

    /** Events in the attacking third for one side, for the compare strip. */
    static int countAttackingThird(List<StatsBombStore.Event> events, String focusTeam, String side) {
        int n = 0;
        if (events == null) return 0;
        for (StatsBombStore.Event e : events) {
            if (e == null || !"attacking".equals(StatsBombStore.third(e.x))) continue;
            boolean us = focusTeam != null && focusTeam.equals(e.team);
            if ("us".equals(side) != us) continue;
            n++;
        }
        return n;
    }
}
