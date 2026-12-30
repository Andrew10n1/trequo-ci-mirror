package com.pitchcraft.coach;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Loads the D-Jugend content and the stored players for the tab. Children's data stays on the device. */
final class DJugendData {
    static final String PLAYER_FILE = "pitchcraft_playerdev";
    static final String PLAYER_KEY = "data.v1";

    final MainActivity a;
    final KeyValueStore kv;
    private List<DJugendDrillLibrary.Drill> library;
    private List<DJugendGuide.Item> guide;

    DJugendData(MainActivity a) {
        this.a = a;
        this.kv = new StoreKeyValue(a.store);
    }

    List<DJugendDrillLibrary.Drill> library() {
        if (library == null) {
            library = DJugendDrillLibrary.load(DJugendTrack.load(a, "djugend_drills_de.json"),
                    DJugendTrack.load(a, "djugend_drill_library.json"));
        }
        return library;
    }

    List<DJugendGuide.Item> guide() {
        if (guide == null) guide = DJugendGuide.load(DJugendTrack.load(a, "djugend_guide.json"));
        return guide;
    }

    JSONObject track() {
        return DJugendTrack.load(a, "djugend_track.json");
    }

    JSONObject scenario() {
        return DJugendTrack.load(a, "djugend_scenario.json");
    }

    JSONObject observationSheet() {
        return DJugendTrack.load(a, "djugend_observation.json");
    }

    List<JSONObject> players() {
        return DJugendCoaching.youthPlayers(DJugendCoachingView.loadData(a));
    }

    /** Writes one changed player back into the stored player file (matched by id, else alias). */
    boolean savePlayer(JSONObject updated) {
        try {
            JSONObject data = DJugendCoachingView.loadData(a);
            JSONArray arr = data == null ? null : data.optJSONArray("players");
            if (arr == null) return false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject p = arr.optJSONObject(i);
                if (p != null && sameKid(p, updated)) {
                    arr.put(i, updated);
                    a.getSharedPreferences(PLAYER_FILE, Context.MODE_PRIVATE).edit()
                            .putString(PLAYER_KEY, data.toString()).apply();
                    return true;
                }
            }
        } catch (Exception e) {
            return false;
        }
        return false;
    }

    static boolean sameKid(JSONObject x, JSONObject y) {
        String ix = x.optString("id"), iy = y.optString("id");
        if (!ix.isEmpty() || !iy.isEmpty()) return ix.equals(iy);
        return x.optString("alias").equals(y.optString("alias"));
    }

    /** The area most players need to practise, or "" when no player has a measured focus. */
    static String suggestedFocus(List<JSONObject> players, String today) {
        java.util.Map<String, Integer> count = new java.util.LinkedHashMap<>();
        for (JSONObject p : players) {
            String f = DJugendDevelopment.forPlayer(p, today).focusArea;
            if (!f.isEmpty()) count.put(f, count.containsKey(f) ? count.get(f) + 1 : 1);
        }
        String best = "";
        int n = 0;
        for (java.util.Map.Entry<String, Integer> e : count.entrySet()) {
            if (e.getValue() > n) {
                n = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    static List<String> areaIds() {
        return new ArrayList<>(DJugendDevelopment.AREAS);
    }
}
