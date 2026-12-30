package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain reading of the Match Study event log (Nov 26 2026, Instinct). Implemented, not compiled or run.
 * It counts what was logged and attaches the limit of each count. It never states opponent shape or cause:
 * every note is a hypothesis to check against video. Counts are of logged events, not of the match.
 */
final class AnalysisReadout {
    static final String[] THIRDS = {"Defensive third", "Middle third", "Attacking third"};

    int total;
    int us;
    int them;
    /** [third][0 = us, 1 = opponent]; events with an unknown zone are counted in unplaced. */
    final int[][] third = new int[3][2];
    int unplaced;
    int firstHalf;
    int secondHalf;
    /** Events whose team/period was missing or unrecognised: counted in total, never guessed. */
    int unknownTeam;
    int unknownPeriod;
    /** "Type count", most frequent first, ties by name, so the order is the same on every render. */
    final List<String> breakdown = new ArrayList<>();
    final List<String> notes = new ArrayList<>();

    static String teamLabel(String raw) {
        return teamLabelFor(raw, AnalysisConfidence.german());
    }

    static String teamLabelFor(String raw, boolean german) {
        return AnalysisReadoutCopy.readoutCopy(german, "us".equals(raw)
                ? AnalysisReadoutCopy.C_TEAM_US
                : "them".equals(raw) || "opponent".equals(raw)
                        ? AnalysisReadoutCopy.C_TEAM_OPPONENT
                        : AnalysisReadoutCopy.C_TEAM_UNKNOWN);
    }

    static String periodLabel(int period) {
        return periodLabelFor(period, AnalysisConfidence.german());
    }

    static String periodLabelFor(int period, boolean german) {
        return AnalysisReadoutCopy.readoutCopy(german, period == 1
                ? AnalysisReadoutCopy.C_PERIOD_FIRST
                : period == 2 ? AnalysisReadoutCopy.C_PERIOD_SECOND
                        : AnalysisReadoutCopy.C_PERIOD_UNKNOWN);
    }

    /** Display name of a third; THIRDS stays the canonical stored zone. */
    static String thirdLabelFor(int third, boolean german) {
        return AnalysisReadoutCopy.readoutCopy(german,
                AnalysisReadoutCopy.C_THIRD_DEFENSIVE + third);
    }

    static AnalysisReadout of(JSONArray events) {
        return ofFor(events, AnalysisConfidence.german());
    }

    static AnalysisReadout ofFor(JSONArray events, boolean german) {
        AnalysisReadout r = new AnalysisReadout();
        Map<String, Integer> counts = new HashMap<>();
        int zoneKnown = 0, ourTurnovers = 0, ourTurnoversDeep = 0, ourShots = 0, theirShots = 0;
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            r.total++;
            String team = e.optString("team");
            boolean ours = "us".equals(team);
            boolean theirs = "them".equals(team) || "opponent".equals(team);
            if (ours) r.us++; else if (theirs) r.them++; else r.unknownTeam++;
            int period = e.optInt("period");
            if (period == 1) r.firstHalf++; else if (period == 2) r.secondHalf++; else r.unknownPeriod++;
            int t = thirdIndex(e.optString("zone"));
            if (t >= 0) zoneKnown++;
            if (t < 0 || (!ours && !theirs)) r.unplaced++; else r.third[t][ours ? 0 : 1]++;
            String type = e.optString("type").trim();
            if (type.isEmpty()) type = "Untyped";
            counts.put(type, counts.containsKey(type) ? counts.get(type) + 1 : 1);
            if (ours && "Turnover".equals(type)) {
                ourTurnovers++;
                if (t == 0) ourTurnoversDeep++;
            }
            if ("Shot".equals(type) || "Chance".equals(type) || "Goal".equals(type)) {
                if (ours) ourShots++; else if (theirs) theirShots++;
            }
        }
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        Collections.sort(sorted, (x, y) -> {
            int c = y.getValue().compareTo(x.getValue());
            return c != 0 ? c : x.getKey().compareTo(y.getKey());
        });
        for (Map.Entry<String, Integer> en : sorted) {
            String shown = "Untyped".equals(en.getKey())
                    ? AnalysisReadoutCopy.readoutCopy(german, AnalysisReadoutCopy.C_UNTYPED)
                    : en.getKey();
            r.breakdown.add(shown + " " + en.getValue());
        }

        if (r.total == 0) return r;
        if (r.unknownTeam > 0 || r.unknownPeriod > 0) {
            r.notes.add(AnalysisReadoutCopy.readoutFmt(german,
                    AnalysisReadoutCopy.C_NOTE_UNKNOWN, r.unknownTeam, r.unknownPeriod));
        }
        r.notes.add(AnalysisReadoutCopy.readoutFmt(german, r.total == 1
                ? AnalysisReadoutCopy.C_NOTE_LOGGED_ONE
                : AnalysisReadoutCopy.C_NOTE_LOGGED_MANY, r.total));
        if (ourTurnovers > 0) {
            r.notes.add(AnalysisReadoutCopy.readoutFmt(german,
                    AnalysisReadoutCopy.C_NOTE_TURNOVERS, ourTurnoversDeep, ourTurnovers));
        }
        if (ourShots + theirShots > 0) {
            r.notes.add(AnalysisReadoutCopy.readoutFmt(german,
                    AnalysisReadoutCopy.C_NOTE_SHOTS, ourShots, theirShots));
        }
        if (r.firstHalf > 0 && r.secondHalf > 0) {
            r.notes.add(AnalysisReadoutCopy.readoutFmt(german,
                    AnalysisReadoutCopy.C_NOTE_HALVES, r.firstHalf, r.secondHalf));
        }
        // Confidence (analysis-pro upgrade): every share above gets its n and
        // interval, and the log gets a reliability grade. Coverage here is
        // field completeness (a zone recorded), never completeness of the
        // match itself, which a hand log cannot know.
        double zoneCoverage = r.total == 0 ? Double.NaN
                : (double) zoneKnown / r.total;
        r.notes.add(AnalysisConfidence.proportionReading(
                AnalysisReadoutCopy.readoutCopy(german, AnalysisReadoutCopy.C_SHARE_EVENTS),
                r.us, r.total, german) + " "
                + AnalysisConfidence.reliabilityReading(
                        AnalysisReadoutCopy.readoutCopy(german,
                                AnalysisReadoutCopy.C_RELIABILITY_WHAT),
                        r.total, zoneCoverage,
                        AnalysisReadoutCopy.readoutCopy(german,
                                AnalysisReadoutCopy.C_COVERAGE_LABEL), german));
        if (ourTurnovers > 0) {
            r.notes.add(AnalysisConfidence.proportionReading(
                    AnalysisReadoutCopy.readoutCopy(german,
                            AnalysisReadoutCopy.C_SHARE_TURNOVERS),
                    ourTurnoversDeep, ourTurnovers, german) + " "
                    + AnalysisConfidence.shrinkageReading(
                            AnalysisReadoutCopy.readoutCopy(german,
                                    AnalysisReadoutCopy.C_SHRINKAGE_LABEL),
                            ourTurnoversDeep, ourTurnovers, 1.0 / 3.0, 30,
                            AnalysisReadoutCopy.readoutCopy(german,
                                    AnalysisReadoutCopy.C_PRIOR_LABEL), german));
        }
        if (ourShots + theirShots > 0) {
            r.notes.add(AnalysisConfidence.proportionReading(
                    AnalysisReadoutCopy.readoutCopy(german, AnalysisReadoutCopy.C_SHARE_SHOTS),
                    ourShots, ourShots + theirShots, german));
        }
        r.notes.add(AnalysisConfidence.interpretation(
                AnalysisReadoutCopy.readoutCopy(german, AnalysisReadoutCopy.C_INTERP_MEANS),
                AnalysisReadoutCopy.readoutCopy(german, AnalysisReadoutCopy.C_INTERP_NOT),
                AnalysisReadoutCopy.readoutCopy(german, AnalysisReadoutCopy.C_INTERP_NEXT),
                german).textFor(german));
        return r;
    }

    static int thirdIndex(String zone) {
        for (int i = 0; i < THIRDS.length; i++) if (THIRDS[i].equals(zone)) return i;
        return -1;
    }
}
