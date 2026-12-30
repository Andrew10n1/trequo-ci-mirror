package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

/**
 * Coach observations for the match-analysis areas (2026-11-26, Instinct; implemented, not compiled or run).
 * Stored additively under "match.analysis.v1"; no existing key is touched. A note set belongs to a match log by event
 * identity, the same rule Match Review follow-up uses: the hash of each event's creation time, type, team and minute.
 * A set is reused while the current log still contains any of its events. A new match (no shared events) starts a
 * new set, so notes never carry over to the wrong match. Events without a creation time have no identity, so notes
 * cannot be saved for them. These are the coach's words, not analytics.
 */
final class MatchAnalysisNotes {
    static final String KEY = "match.analysis.v1";
    private static final int MAX_SETS = 20;
    static final int MAX_LEN = 600;

    private MatchAnalysisNotes() {
    }

    /** Identity of the current log, or an empty set when no event carries a creation time. */
    static Set<String> idsOf(JSONArray events) {
        Set<String> ids = new HashSet<>();
        for (int i = 0; events != null && i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e == null) continue;
            long ts = e.optLong("time", e.optLong("t", 0));
            if (ts > 0) ids.add(MatchReviewEngine.eventId(ts, e));
        }
        return ids;
    }

    private static JSONObject load(KeyValueStore store) {
        try {
            JSONObject o = new JSONObject(store.get(KEY, "{}"));
            if (o.optJSONArray("sets") == null) o.put("sets", new JSONArray());
            return o;
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static int indexOf(JSONObject root, Set<String> ids) {
        JSONArray sets = root.optJSONArray("sets");
        if (sets == null || ids.isEmpty()) return -1;
        for (int i = sets.length() - 1; i >= 0; i--) {
            JSONObject s = sets.optJSONObject(i);
            JSONArray stored = s == null ? null : s.optJSONArray("ids");
            for (int k = 0; stored != null && k < stored.length(); k++) if (ids.contains(stored.optString(k))) return i;
        }
        return -1;
    }

    /** Saved observation for an area of this match log, or an empty string. */
    static String get(KeyValueStore store, Set<String> ids, String areaId) {
        JSONObject root = load(store);
        int at = indexOf(root, ids);
        if (at < 0) return "";
        JSONObject areas = root.optJSONArray("sets").optJSONObject(at).optJSONObject("areas");
        return areas == null ? "" : areas.optString(areaId, "");
    }

    /** Saves or clears an observation. Returns false when the log has no identity to attach it to. */
    static boolean put(KeyValueStore store, Set<String> ids, String areaId, String text, long now) {
        if (ids.isEmpty()) return false;
        String clean = text == null ? "" : text.trim();
        if (clean.length() > MAX_LEN) clean = clean.substring(0, MAX_LEN);
        JSONObject root = load(store);
        try {
            JSONArray sets = root.optJSONArray("sets");
            if (sets == null) sets = new JSONArray();
            int at = indexOf(root, ids);
            JSONObject set;
            if (at >= 0) {
                set = sets.optJSONObject(at);
            } else {
                if (clean.isEmpty()) return true;
                set = new JSONObject().put("areas", new JSONObject());
                sets.put(set);
            }
            Set<String> union = new HashSet<>(ids);
            JSONArray stored = set.optJSONArray("ids");
            for (int k = 0; stored != null && k < stored.length(); k++) union.add(stored.optString(k));
            set.put("ids", new JSONArray(union));
            set.put("at", now);
            JSONObject areas = set.optJSONObject("areas");
            if (areas == null) areas = new JSONObject();
            if (clean.isEmpty()) areas.remove(areaId); else areas.put(areaId, clean);
            set.put("areas", areas);
            // Most recently edited set goes last, then keep only the newest MAX_SETS: editing an older match never drops it.
            JSONArray ordered = new JSONArray();
            for (int i = 0; i < sets.length(); i++) if (sets.opt(i) != set) ordered.put(sets.opt(i));
            ordered.put(set);
            JSONArray kept = new JSONArray();
            for (int i = Math.max(0, ordered.length() - MAX_SETS); i < ordered.length(); i++) kept.put(ordered.opt(i));
            root.put("v", 1);
            root.put("sets", kept);
            store.put(KEY, root.toString());
            return true;
        } catch (JSONException e) {
            return false;
        }
    }
}
