package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The weekly practice plan (state-of-the-art review, D-3; 6 Dec 2026).
 *
 * <p>One deep block a week, the rest short retrievals, all measured in minutes rather than
 * scheduled days: a coach with one free evening should not be told to train on Tuesday. The plan
 * is therefore a budget over the week, and its block sizes come from the learner's own completed
 * sessions ({@link DailySessionStore} minutes) — never from a stopwatch the app does not run and
 * never from a guess dressed as evidence.
 *
 * <p>Rules the caller can rely on:
 * <ul>
 *   <li>The deep block is a single contiguous block, never split, because the point of it is the
 *       uninterrupted work.</li>
 *   <li>Short blocks exist only when there are due concepts to retrieve; no due work means no
 *       filler, and the plan says so.</li>
 *   <li>The total never exceeds the weekly budget the learner stated.</li>
 *   <li>With no measured sessions the block is the default 30 minutes and the evidence line says
 *       the duration is a default, not a measurement.</li>
 *   <li>A budget too small for the deep block returns a plan with {@code fits=false} and no
 *       invented work; the screen then asks for a larger budget instead of trimming the block.</li>
 * </ul>
 */
final class WeeklyPlan {

    static final int DEFAULT_DEEP_MIN = 30;
    static final int MIN_DEEP_MIN = 25;
    static final int MAX_DEEP_MIN = 45;
    static final int SHORT_MIN = 8;
    static final int MAX_SHORT_BLOCKS = 4;
    /** Days of completed sessions the median is taken from; older work says less about now. */
    static final int MEASURE_DAYS = 14;

    private WeeklyPlan() {
    }

    /**
     * Builds the week's plan.
     *
     * @param store         session store; may be null, which reads as "no measured sessions"
     * @param weeklyMinutes the minutes the learner says they have this week
     * @param dueConcepts   how many concepts are due for retrieval
     * @param now           epoch millis, used only to pick the measured window
     */
    static JSONObject build(KeyValueStore store, int weeklyMinutes, int dueConcepts, long now) {
        JSONObject out = new JSONObject();
        int budget = Math.max(0, weeklyMinutes);
        List<Integer> measured = measuredSessions(store, now);
        int deep;
        String evidence;
        if (measured.isEmpty()) {
            deep = DEFAULT_DEEP_MIN;
            evidence = "No completed sessions measured yet, so the deep block is the " + DEFAULT_DEEP_MIN
                    + "-minute default, not a measured length.";
        } else {
            int median = median(measured);
            deep = clamp(Math.round(median * 2f), MIN_DEEP_MIN, MAX_DEEP_MIN);
            evidence = "Deep block sized from your last " + measured.size()
                    + " completed session(s): median " + median + " min, so " + deep + " min.";
        }
        boolean fits = budget >= deep;
        int shorts = 0;
        if (fits) {
            int left = budget - deep;
            shorts = Math.min(Math.min(Math.max(0, dueConcepts), MAX_SHORT_BLOCKS), left / SHORT_MIN);
        }
        int shortMinutes = shorts * SHORT_MIN;
        try {
            out.put("fits", fits);
            out.put("budget", budget);
            out.put("deepMinutes", deep);
            out.put("shortBlocks", shorts);
            out.put("shortMinutes", shortMinutes);
            out.put("totalMinutes", fits ? deep + shortMinutes : 0);
            out.put("dueConcepts", Math.max(0, dueConcepts));
            out.put("evidence", evidence);
            out.put("line", line(fits, budget, deep, shorts, dueConcepts));
        } catch (Exception ignored) {
            // JSONObject.put on primitives cannot fail; an unexpected JVM returns the empty plan.
        }
        return out;
    }

    /** The one line a card shows: what the week holds, in the learner's own numbers. */
    static String line(boolean fits, int budget, int deep, int shorts, int dueConcepts) {
        if (!fits) {
            return "One deep block needs " + deep + " minutes and you have " + budget
                    + " this week. Raise the budget, or keep the week as short retrievals.";
        }
        StringBuilder b = new StringBuilder();
        b.append("One deep block of ").append(deep).append(" min");
        if (shorts == 0) {
            b.append(dueConcepts > 0
                    ? ", then short retrievals as the budget allows."
                    : ", and nothing else: no concepts are due for retrieval.");
        } else {
            b.append(", then ").append(shorts).append(shorts == 1 ? " short retrieval" : " short retrievals")
                    .append(" of ").append(SHORT_MIN).append(" min");
            if (shorts < dueConcepts) b.append(" (").append(dueConcepts).append(" due)");
            b.append(".");
        }
        return b.toString();
    }

    /** Completed minutes on the days that had any, newest first, inside the measured window. */
    static List<Integer> measuredSessions(KeyValueStore store, long now) {
        List<Integer> out = new ArrayList<>();
        if (store == null) return out;
        try {
            DailySessionStore daily = new DailySessionStore(store);
            String day = DailySessionStore.dateString(now);
            for (int i = 0; i < MEASURE_DAYS && !day.isEmpty(); i++) {
                JSONObject entry = daily.entryFor(day);
                if (entry != null) {
                    int minutes = Math.max(0, entry.optInt("minutesDone", 0));
                    if (minutes > 0) out.add(minutes);
                }
                day = DailySessionStore.prevDate(day);
            }
        } catch (Exception ignored) {
            // An unreadable store reads as no measurements; the evidence line then says so.
        }
        return out;
    }

    /** Completed minutes per measured day, for a caller that wants the raw window. */
    static JSONArray measuredDays(KeyValueStore store, long now) {
        JSONArray out = new JSONArray();
        for (int m : measuredSessions(store, now)) out.put(m);
        return out;
    }

    /** Median of a non-empty list, rounded down for an even count; the input is not modified. */
    static int median(List<Integer> values) {
        if (values == null || values.isEmpty()) return 0;
        List<Integer> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
