package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * The one unlock rule for lessons. A lesson whose track entry carries a {@code prerequisites}
 * array (the shipped 232-lesson licence set, from content/lessons.json) is unlocked when every listed
 * lesson is proficient (mastery &ge; 2), in this track or another. An entry with no such key
 * (older assets, hand-written fixtures) keeps the sequential rule: the first lesson is open,
 * every other one needs the previous lesson in its track.
 */
final class LessonGate {
    private LessonGate() {}

    /** The prerequisite ids of a track entry, or null when the entry has no {@code prerequisites} key. */
    static List<String> prerequisitesOf(JSONObject item) {
        if (item == null) return null;
        JSONArray arr = item.optJSONArray("prerequisites");
        if (arr == null) return null;
        List<String> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            String id = arr.optString(i, "");
            if (!id.isEmpty()) out.add(id);
        }
        return out;
    }

    /**
     * The id of the first lesson still blocking {@code item}, or null when it is unlocked.
     * {@code prevInTrack} is the previous entry in the same track (null for the first), used
     * only by the sequential fallback.
     */
    static String blocker(JSONObject item, JSONObject prevInTrack, ToIntFunction<String> mastery) {
        List<String> prereqs = prerequisitesOf(item);
        if (prereqs != null) {
            String self = item.optString("id");
            for (String id : prereqs) {
                // A self-prerequisite (duplicate track entry) can never be
                // satisfied: the lesson would be locked forever.
                if (id.equals(self)) continue;
                if (!MainActivity.isProficient(mastery.applyAsInt(id))) return id;
            }
            return null;
        }
        if (prevInTrack == null) return null;
        String prevId = prevInTrack.optString("id");
        return MainActivity.isProficient(mastery.applyAsInt(prevId)) ? null : prevId;
    }

    static boolean unlocked(JSONObject item, JSONObject prevInTrack, ToIntFunction<String> mastery) {
        return blocker(item, prevInTrack, mastery) == null;
    }

    /**
     * Display name of a lesson: from {@code track} when listed there, else from its home
     * track, else the id. The name follows the app language: stub names are one language
     * only (English t1-t8, German t9-t12), so the home track is read through the
     * TrackTranslations overlay, exactly as the catalogue rows are.
     */
    static String nameOf(MainActivity a, JSONObject track, String id) {
        JSONObject home = track;
        if (!listed(home, id) && a.curriculum != null) home = a.curriculum.findTrackForLesson(id);
        home = TrackTranslations.forView(a, home);
        JSONArray items = home == null ? null : home.optJSONArray("lessons");
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it != null && id.equals(it.optString("id"))) return LearnHubText.str(it, "name", id);
            }
        }
        return id;
    }

    private static boolean listed(JSONObject track, String id) {
        JSONArray items = track == null ? null : track.optJSONArray("lessons");
        if (items == null) return false;
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it != null && id.equals(it.optString("id"))) return true;
        }
        return false;
    }
}
