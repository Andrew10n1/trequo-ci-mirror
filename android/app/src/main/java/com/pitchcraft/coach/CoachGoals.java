package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The coach's own current goals for the Profile hub (spec 16 "current goals"). Trequo profile lane, Instinct, 2026-11-26.
 * Pure logic over a JSON string kept under the new key {@link #KEY}. Goals are free text the user typed. They stay on
 * this device in the normal backup and are never sent to Coach K. Not related to the Players and Welfare goals.
 * Implemented, not compiled or run.
 */
final class CoachGoals {
    static final String KEY = "profile.goals.v1";
    static final int MAX_OPEN = 3;
    static final int MAX_TOTAL = 6;
    static final int MAX_CHARS = 120;

    static final class Goal {
        final String text;
        final boolean done;
        final long at;

        Goal(String text, boolean done, long at) {
            this.text = text;
            this.done = done;
            this.at = at;
        }
    }

    private CoachGoals() {
    }

    static List<Goal> read(String stored) {
        List<Goal> out = new ArrayList<>();
        if (stored == null || stored.trim().isEmpty()) return out;
        try {
            JSONArray array = new JSONArray(stored);
            for (int i = 0; i < array.length() && out.size() < MAX_TOTAL; i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                String text = clean(item.optString("text", ""));
                if (text.isEmpty()) continue;
                out.add(new Goal(text, item.optBoolean("done", false), item.optLong("at", 0L)));
            }
        } catch (JSONException e) {
            return new ArrayList<>();
        }
        return out;
    }

    static String write(List<Goal> goals) {
        JSONArray array = new JSONArray();
        for (Goal goal : goals) {
            try {
                array.put(new JSONObject().put("text", goal.text).put("done", goal.done).put("at", goal.at));
            } catch (JSONException ignored) {
                // a goal that cannot be encoded is dropped rather than corrupting the list
            }
        }
        return array.toString();
    }

    static int openCount(List<Goal> goals) {
        int n = 0;
        for (Goal goal : goals) if (!goal.done) n++;
        return n;
    }

    /** Returns a new list with the goal added, or the same contents when the text is empty, a duplicate, or a cap is reached. */
    static List<Goal> add(List<Goal> goals, String text, long now) {
        List<Goal> out = new ArrayList<>(goals);
        String clean = clean(text);
        if (clean.isEmpty() || openCount(goals) >= MAX_OPEN || goals.size() >= MAX_TOTAL) return out;
        for (Goal goal : goals) if (goal.text.equalsIgnoreCase(clean)) return out;
        out.add(new Goal(clean, false, now));
        return out;
    }

    static List<Goal> toggleDone(List<Goal> goals, int index) {
        List<Goal> out = new ArrayList<>(goals);
        if (index < 0 || index >= out.size()) return out;
        Goal goal = out.get(index);
        if (goal.done && openCount(goals) >= MAX_OPEN) return out;
        out.set(index, new Goal(goal.text, !goal.done, goal.at));
        return out;
    }

    static List<Goal> remove(List<Goal> goals, int index) {
        List<Goal> out = new ArrayList<>(goals);
        if (index >= 0 && index < out.size()) out.remove(index);
        return out;
    }

    static String clean(String text) {
        if (text == null) return "";
        String t = text.replaceAll("\\s+", " ").trim();
        return t.length() <= MAX_CHARS ? t : t.substring(0, MAX_CHARS).trim();
    }
}
