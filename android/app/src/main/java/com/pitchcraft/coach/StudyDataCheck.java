package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

/**
 * The feedback loop's data-check, StatsBomb side.
 *
 * The loop already has a check: {@code MatchReviewEngine.check(JSONObject)} takes a
 * {@code facts} object built by {@code MatchReviewEngine.facts(JSONArray)} from the logged
 * event log. This interface is the same plug-in point for real data — a StatsBomb event list
 * in, a {@code facts} object out, in exactly the shape {@code check()} already consumes
 * ({@code n, us, them, half, zones, enough, caution, ids}). The feedback-loop coordinator
 * feeds these facts to {@code check()} unchanged; if that coordinator lands a different
 * interface, adapt this class to it. Do not build a second check.
 *
 * <p>Events come from Lane 1's {@link StatsBombStore} (its parser, its coordinate rule). One
 * tally per event, the same rule the log facts use: a shot whose outcome is a goal counts as
 * "goal", not as both "shot" and "goal". Types with no counterpart in the review's ten
 * ({@code goal, shot, chance, pass, linebreak, cross, turnover, tackle, recovery, press})
 * still count in {@code n}, the halves and the thirds, but in no per-type tally — again the
 * same as the log facts, which only count a type it recognises. Thirds use the raw x
 * (see {@link StatsBombReportAdapter}): the possessing team's frame, so each side's
 * attacking third is its own. Event identities are the StatsBomb event ids, which are stable
 * across re-imports, so clips tied to them survive.
 */
interface StudyDataCheck {
    /** Facts for a StatsBomb event list, in the shape {@code MatchReviewEngine.check()} reads. */
    JSONObject factsFor(List<StatsBombStore.Event> events, String focusTeam);
}

/** Builds review facts from StatsBomb events, in the shape {@code MatchReviewEngine} returns. */
final class StatsBombDataCheck implements StudyDataCheck {
    static final int MIN_EVENTS = MatchReviewEngine.MIN_EVENTS;

    @Override
    public JSONObject factsFor(List<StatsBombStore.Event> events, String focusTeam) {
        JSONObject us = blank(), them = blank();
        JSONObject h1 = obj("us", 0, "them", 0), h2 = obj("us", 0, "them", 0);
        JSONObject zu = obj("defensive", 0, "middle", 0, "attacking", 0);
        JSONObject zt = obj("defensive", 0, "middle", 0, "attacking", 0);
        int n = events == null ? 0 : events.size();
        JSONArray ids = new JSONArray();
        if (events != null) {
            for (StatsBombStore.Event e : events) {
                if (e == null) continue;
                boolean isThem = !(focusTeam != null && focusTeam.equals(e.team));
                JSONObject side = isThem ? them : us;
                String t = factType(e);
                if (t != null) inc(side, t);
                // J12: StatsBomb periods are 1 (first half), 2 (second half), 3/4 (extra
                // time), 5 (penalties). Extra time counts with the second half; penalties
                // count in the totals above but in neither half of the split.
                if (e.period == 5) {
                    // penalties: excluded from the half split
                } else if (e.period == 2 || e.period == 3 || e.period == 4) {
                    inc(h2, isThem ? "them" : "us");
                } else {
                    inc(h1, isThem ? "them" : "us");
                }
                String zone = StatsBombStore.third(e.x);
                if (!zone.isEmpty()) inc(isThem ? zt : zu, zone);
                if (e.id != null && !e.id.isEmpty()) ids.put(e.id);
            }
        }
        boolean enough = n >= MIN_EVENTS;
        String caution = enough ? "" : "Only " + n + " events are recorded (about " + MIN_EVENTS
                + " would give a steadier picture). Treat any pattern as a question to check, not a finding.";
        return obj("n", n, "us", us, "them", them, "half", obj("1", h1, "2", h2),
                "zones", obj("us", zu, "them", zt), "enough", enough, "caution", caution, "ids", ids);
    }

    /** One tally per event, or null when the review's ten types have no counterpart. */
    private static String factType(StatsBombStore.Event e) {
        if (StatsBombStore.isGoal(e)) return "goal";
        if ("Shot".equals(e.type)) return "shot";
        if ("Pass".equals(e.type)) return "pass";
        String t = e.type == null ? "" : e.type.trim().toLowerCase(java.util.Locale.ROOT);
        if ("ball recovery".equals(t)) return "recovery";
        if ("pressure".equals(t)) return "press";
        return null;
    }

    private static JSONObject blank() {
        JSONObject o = new JSONObject();
        try {
            for (String t : MatchReviewEngine.TYPES) o.put(t, 0);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return o;
    }

    private static void inc(JSONObject o, String key) {
        try {
            o.put(key, o.optInt(key) + 1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JSONObject obj(Object... kv) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < kv.length; i += 2) o.put(String.valueOf(kv[i]), kv[i + 1]);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return o;
    }
}
