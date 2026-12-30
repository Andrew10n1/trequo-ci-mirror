package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Learner-picked interests for the daily planner (engine lane, 12 Dec 2026).
 *
 * <p>Until now {@code DailySessionPlanner.Inputs.interestIds} was never
 * populated: there was no interest store, so the interest weight could not
 * fire. This is the tiny store behind it — the learner follows <em>themes</em>
 * (the canonical {@link ThemeTags} vocabulary, picked on Home) and the store
 * expands a followed theme to the lesson/scenario ids that carry it, which is
 * what the planner consumes. Following is a preference, never evidence: it
 * adds a capped, cost-scaled bonus in the planner and can never outrank a
 * protected due recall.
 *
 * <p>State is one JSON array of canonical theme names under
 * {@code interest.follow.v1}. A malformed store reads as "follows nothing",
 * never as a guessed preference.
 */
final class InterestStore {

    static final String KEY = "interest.follow.v1";

    private InterestStore() {
    }

    /** Followed canonical themes, in the order they were followed. */
    static List<String> followedThemes(KeyValueStore store) {
        List<String> out = new ArrayList<>();
        if (store == null) return out;
        try {
            String raw = store.get(KEY, "");
            if (raw == null || raw.trim().isEmpty()) return out;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String theme = ThemeTags.canonical(arr.optString(i));
                if (!theme.isEmpty() && !out.contains(theme)) out.add(theme);
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return out;
    }

    static boolean follows(KeyValueStore store, String theme) {
        String canonical = ThemeTags.canonical(theme);
        return !canonical.isEmpty() && followedThemes(store).contains(canonical);
    }

    /** Toggles one theme; returns true when it is followed after the toggle. */
    static boolean toggleTheme(KeyValueStore store, String theme) {
        if (store == null) return false;
        String canonical = ThemeTags.canonical(theme);
        if (canonical.isEmpty()) return false;
        List<String> followed = followedThemes(store);
        boolean nowFollowed;
        if (followed.contains(canonical)) {
            followed.remove(canonical);
            nowFollowed = false;
        } else {
            followed.add(canonical);
            nowFollowed = true;
        }
        JSONArray arr = new JSONArray();
        for (String t : followed) arr.put(t);
        store.put(KEY, arr.toString());
        return nowFollowed;
    }

    /**
     * Lesson/scenario ids carrying a followed theme: lessons via their
     * track's canonical theme, scenarios via their authored theme. Empty
     * when nothing is followed — no interest weight is invented.
     */
    static Set<String> interestIds(KeyValueStore store, JSONArray tracks, JSONArray scenarios) {
        Set<String> out = new LinkedHashSet<>();
        List<String> followed = followedThemes(store);
        if (followed.isEmpty()) return out;
        if (tracks != null) {
            for (int i = 0; i < tracks.length(); i++) {
                JSONObject track = tracks.optJSONObject(i);
                if (track == null || !followed.contains(ThemeTags.canonical(track.optString("name")))) {
                    continue;
                }
                JSONArray lessons = track.optJSONArray("lessons");
                if (lessons == null) continue;
                for (int j = 0; j < lessons.length(); j++) {
                    JSONObject lesson = lessons.optJSONObject(j);
                    if (lesson != null && !lesson.optString("id").isEmpty()) {
                        out.add(lesson.optString("id"));
                    }
                }
            }
        }
        if (scenarios != null) {
            for (int i = 0; i < scenarios.length(); i++) {
                JSONObject scenario = scenarios.optJSONObject(i);
                if (scenario != null && !scenario.optString("id").isEmpty()
                        && followed.contains(ThemeTags.canonical(scenario.optString("theme")))) {
                    out.add(scenario.optString("id"));
                }
            }
        }
        return out;
    }
}
