package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Coaching attributes out of 20, each with its named evidence source. Pure logic, no Android.
 *
 * <p>Sources and rules (each rating is traceable to what produced it):
 * <ul>
 *   <li><b>Attacking:</b> Decision Trainer attempts on in-possession principles (overload-2v1,
 *       build-up-vs-press). Verdict to level: strong 3, defensible 2, anything else 1; the mean.</li>
 *   <li><b>Defending:</b> attempts on out-of-possession principles (pressing-trigger,
 *       counterpress-rest-defence, set-piece-defence, protect-lead). Same rule.</li>
 *   <li><b>Tactical:</b> every decision attempt, the overall reading of the game model. Same rule.</li>
 *   <li><b>Youth development:</b> goals marked done over all goals set for the youth players
 *       (D-Jugend file). At least half done is level 3, at least a quarter is level 2, otherwise 1.</li>
 *   <li><b>People management:</b> youth players checked in within 14 days over all youth players. At
 *       least 80% is level 3, at least 50% is level 2, otherwise 1.</li>
 *   <li><b>Technical:</b> the coach's per-player technical observations on D-Jugend (TechnicalObservations):
 *       mean of the 1–3 levels, shown as 1–20. Unrated until one is logged.</li>
 * </ul>
 * Empty evidence is "Unrated", never 0. Level converts to 1–20 through SkillRating.
 */
final class FmAttributes {
    static final String ATTACKING = "Attacking";
    static final String DEFENDING = "Defending";
    static final String TACTICAL = "Tactical";
    static final String TECHNICAL = "Technical";
    static final String YOUTH = "Youth development";
    static final String PEOPLE = "People management";

    private static final List<String> IN_POSSESSION = Arrays.asList("overload-2v1", "build-up-vs-press");
    private static final List<String> OUT_OF_POSSESSION = Arrays.asList(
            "pressing-trigger", "counterpress-rest-defence", "set-piece-defence", "protect-lead");

    private FmAttributes() {
    }

    /** One attribute: its level (-1 when unrated), evidence count, rating and the line that shows it. */
    static final class Attribute {
        final String name;
        final String source;
        final double level;
        final int n;
        final int rating;
        final String line;

        Attribute(String name, String source, double level, int n) {
            this.name = name;
            this.source = source;
            this.level = level;
            this.n = n;
            this.rating = SkillRating.rating(level);
            this.line = name + " · " + SkillRating.describe(level, n, 0) + " · from " + source;
        }

        boolean rated() {
            return rating >= SkillRating.MIN;
        }
    }

    /** Builds every attribute. {@code youthData} is the D-Jugend player file (may be null). */
    static List<Attribute> build(JSONArray attempts, JSONArray scenarios, JSONObject youthData, String today) {
        return build(attempts, scenarios, youthData, today, null);
    }

    /** Builds every attribute, with the coach's technical observations (TechnicalObservations) as the Technical source. */
    static List<Attribute> build(JSONArray attempts, JSONArray scenarios, JSONObject youthData, String today,
                                 JSONArray technical) {
        Map<String, String> principleOf = new HashMap<>();
        if (scenarios != null) {
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject s = scenarios.optJSONObject(i);
                if (s != null) principleOf.put(s.optString("id"), s.optString("principle"));
            }
        }
        double[] inPoss = new double[2], outPoss = new double[2], all = new double[2];
        if (attempts != null) {
            for (int i = 0; i < attempts.length(); i++) {
                JSONObject a = attempts.optJSONObject(i);
                if (a == null) continue;
                double level = verdictLevel(a.optString("verdict"));
                String principle = principleOf.getOrDefault(a.optString("scenarioId"), "");
                add(all, level);
                if (IN_POSSESSION.contains(principle)) add(inPoss, level);
                if (OUT_OF_POSSESSION.contains(principle)) add(outPoss, level);
            }
        }
        List<DJugendCoaching.PlayerFeedback> youth = new ArrayList<>();
        for (JSONObject p : DJugendCoaching.youthPlayers(youthData)) youth.add(DJugendCoaching.forPlayer(p, today));

        int goalsTotal = 0, goalsDone = 0, checkedIn = 0;
        for (DJugendCoaching.PlayerFeedback f : youth) {
            goalsTotal += f.openGoals + f.doneGoals;
            goalsDone += f.doneGoals;
            if (!f.overdue()) checkedIn++;
        }

        List<Attribute> out = new ArrayList<>();
        out.add(new Attribute(ATTACKING, "Decision Trainer, in-possession principles", mean(inPoss), (int) inPoss[1]));
        out.add(new Attribute(DEFENDING, "Decision Trainer, out-of-possession principles", mean(outPoss), (int) outPoss[1]));
        out.add(new Attribute(TACTICAL, "Decision Trainer, all attempts", mean(all), (int) all[1]));
        java.util.Set<String> youthIds = TechnicalObservations.idsOf(DJugendCoaching.youthPlayers(youthData));
        out.add(new Attribute(TECHNICAL, "D-Jugend technical observations (coach-judged)",
                TechnicalObservations.meanLevel(technical, youthIds),
                TechnicalObservations.forPlayers(technical, youthIds).size()));
        out.add(new Attribute(YOUTH, "D-Jugend goals marked done", goalLevel(goalsDone, goalsTotal), goalsTotal));
        out.add(new Attribute(PEOPLE, "D-Jugend check-in coverage", coverageLevel(checkedIn, youth.size()), youth.size()));
        return out;
    }

    /** Verdict to level: strong 3, defensible 2, anything else 1. */
    static double verdictLevel(String verdict) {
        if ("strong".equals(verdict)) return 3;
        if ("defensible".equals(verdict)) return 2;
        return 1;
    }

    private static void add(double[] acc, double level) {
        acc[0] += level;
        acc[1] += 1;
    }

    private static double mean(double[] acc) {
        return acc[1] == 0 ? -1 : acc[0] / acc[1];
    }

    static double goalLevel(int done, int total) {
        if (total == 0) return -1;
        double share = done / (double) total;
        return share >= 0.5 ? 3 : share >= 0.25 ? 2 : 1;
    }

    static double coverageLevel(int checkedIn, int total) {
        if (total == 0) return -1;
        double share = checkedIn / (double) total;
        return share >= 0.8 ? 3 : share >= 0.5 ? 2 : 1;
    }
}
