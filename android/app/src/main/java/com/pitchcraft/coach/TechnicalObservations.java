package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The technical evidence source for the Technical attribute: the coach's own per-player observation
 * after a D-Jugend session, on one focus, at one of three levels. Pure logic, no Android.
 *
 * <p>Honest limits: this is a coach's judgement, not a measured test. It is stored with the player
 * id, focus, level and date, so each number traces to the entry that produced it.
 */
final class TechnicalObservations {
    static final String KEY = "djugend.technical.v1";
    static final int MAX_STORED = 1000;

    /** The technical foci the coach can log. */
    static final List<String> FOCI = Arrays.asList("Ball control", "Passing", "Finishing", "Defending duels");
    /** Level 1 to 3 as the coach judges the player on that focus this session. */
    static final List<String> LEVEL_LABELS = Arrays.asList("Needs work (1)", "Secure (2)", "Strong (3)");

    private TechnicalObservations() {
    }

    /** One logged observation. */
    static final class Observation {
        final String playerId;
        final String focus;
        final int level;
        final String date;

        Observation(String playerId, String focus, int level, String date) {
            this.playerId = playerId;
            this.focus = focus;
            this.level = level;
            this.date = date;
        }
    }

    /** Appends an observation. Returns false when the focus or level is not allowed or the player is blank. */
    static boolean add(KeyValueStore kv, String playerId, String focus, int level, String date) {
        if (kv == null || playerId == null || playerId.trim().isEmpty()) return false;
        if (!FOCI.contains(focus) || level < 1 || level > 3) return false;
        if (!DailySessionStore.isValidDate(date)) return false;
        try {
            JSONArray arr = load(kv);
            JSONObject o = new JSONObject()
                    .put("playerId", playerId.trim()).put("focus", focus).put("level", level).put("at", date);
            arr.put(o);
            JSONArray trimmed = new JSONArray();
            int start = Math.max(0, arr.length() - MAX_STORED);
            for (int i = start; i < arr.length(); i++) trimmed.put(arr.get(i));
            kv.put(KEY, trimmed.toString());
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    /** The stored observations as a JSON array. Corrupt storage reads as empty. */
    static JSONArray load(KeyValueStore kv) {
        if (kv == null) return new JSONArray();
        try {
            return new JSONArray(kv.get(KEY, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    /** Observations for the given youth player ids only, oldest first. Invalid entries are dropped. */
    static List<Observation> forPlayers(JSONArray stored, Set<String> youthIds) {
        List<Observation> out = new ArrayList<>();
        if (stored == null) return out;
        for (int i = 0; i < stored.length(); i++) {
            JSONObject o = stored.optJSONObject(i);
            if (o == null) continue;
            String id = o.optString("playerId");
            int level = o.optInt("level", 0);
            if (!youthIds.contains(id) || !FOCI.contains(o.optString("focus")) || level < 1 || level > 3) continue;
            out.add(new Observation(id, o.optString("focus"), level, o.optString("at")));
        }
        return out;
    }

    /** Mean level over the observations for the youth players, or -1 when there are none. */
    static double meanLevel(JSONArray stored, Set<String> youthIds) {
        List<Observation> obs = forPlayers(stored, youthIds);
        if (obs.isEmpty()) return -1;
        double sum = 0;
        for (Observation o : obs) sum += o.level;
        return sum / obs.size();
    }

    /** The youth player ids in the player file, for filtering observations to the tab's players. */
    static Set<String> idsOf(List<JSONObject> players) {
        Set<String> ids = new HashSet<>();
        for (JSONObject p : players) {
            String id = p.optString("id");
            if (!id.isEmpty()) ids.add(id);
        }
        return ids;
    }
}
