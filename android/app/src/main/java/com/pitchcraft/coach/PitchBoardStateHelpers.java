package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Stateless board-state JSON and position-description helpers, extracted from PitchBoardView (god-file gate). Behaviour and TalkBack wording identical. */
final class PitchBoardStateHelpers {
    private PitchBoardStateHelpers() {
    }

    static void put(JSONObject o, String k, Object v) {
        try {
            o.put(k, v);
        } catch (JSONException e) {
            throw new IllegalStateException("Tactical board data error for " + k, e);
        }
    }

    static JSONArray without(JSONArray a, int idx) {
        JSONArray r = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (i != idx) r.put(a.opt(i));
        return r;
    }

    static boolean carriesIdentity(String snapshot) {
        try {
            return new JSONObject(snapshot).has("name");
        } catch (JSONException e) {
            return false;
        }
    }

    /** Thirds of the pitch. Own goal is on the left, so "defensive third" is the left third for our team. */
    static String describePosition(JSONObject o) {
        double x = o.optDouble("x", 50), y = o.optDouble("y", 30);
        String across = x < 33.4 ? "left third" : x < 66.7 ? "middle third" : "right third";
        String down = y < 20 ? "top channel" : y < 40 ? "central channel" : "bottom channel";
        return "in the " + across + ", " + down;
    }

    /** Hudl clip-moment clock: m:ss label, "" when unlinked. */
    static String momentClock(long ms) {
        if (ms < 0) return "";
        long s = ms / 1000;
        return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
    }

    /** Parse m:ss / mm:ss typed by the coach; -1 when unreadable. */
    static long parseMomentClock(String text) {
        if (text == null) return -1;
        String[] p = text.trim().split(":");
        if (p.length != 2) return -1;
        try {
            long min = Long.parseLong(p[0].trim());
            long sec = Long.parseLong(p[1].trim());
            if (min < 0 || sec < 0 || sec > 59) return -1;
            return (min * 60 + sec) * 1000L;
        } catch (NumberFormatException e) { return -1; }
    }
}
