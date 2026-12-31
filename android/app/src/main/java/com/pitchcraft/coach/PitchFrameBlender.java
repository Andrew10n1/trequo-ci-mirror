package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Phase-frame blending for the tactical board, extracted unchanged in behaviour from
 * {@link PitchBoardView} (audit item 6, 10 Dec 2026, base main b2d535b). PitchBoardView keeps
 * the playback state machine ({@code buildFrame} still owns the hold/smoothstep timing and
 * calls these helpers); this class owns only the pure frame math, so it can be unit-tested
 * without a View: players are matched by type, team and label (balls, cones and notes by
 * order), so deleting an object in a later phase does not shift the others.
 *
 * <p>Programmatic Views are a deliberate choice and are unchanged by this extraction.
 */
final class PitchFrameBlender {

    static double lerp(double a, double b, float t) {
        return a + (b - a) * t;
    }

    static String objectKey(JSONObject o, java.util.Map<String, Integer> counts) {
        String type = o.optString("type", "player");
        String k = "player".equals(type) ? type + "|" + o.optString("team", "us") + "|" + o.optString("label", "")
                : type + "|" + o.optString("team", "us");
        Integer n = counts.get(k);
        int idx = n == null ? 0 : n;
        counts.put(k, idx + 1);
        return k + "#" + idx;
    }

    static JSONArray blendObjects(JSONArray base, JSONArray other, float t) {
        JSONArray out = new JSONArray();
        if (base == null) return out;
        java.util.Map<String, JSONObject> map = new java.util.HashMap<>();
        java.util.Map<String, Integer> oc = new java.util.HashMap<>();
        if (other != null) for (int i = 0; i < other.length(); i++) {
            JSONObject o = other.optJSONObject(i);
            if (o != null) map.put(objectKey(o, oc), o);
        }
        java.util.Map<String, Integer> bc = new java.util.HashMap<>();
        for (int i = 0; i < base.length(); i++) {
            JSONObject o = base.optJSONObject(i);
            if (o == null) continue;
            JSONObject partner = map.get(objectKey(o, bc));
            try {
                JSONObject copy = new JSONObject(o.toString());
                if (partner != null) {
                    copy.put("x", lerp(o.optDouble("x", 50), partner.optDouble("x", 50), t));
                    copy.put("y", lerp(o.optDouble("y", 30), partner.optDouble("y", 30), t));
                }
                out.put(copy);
            } catch (JSONException e) {
                out.put(o);
            }
        }
        return out;
    }

    static JSONArray blendArrows(JSONArray base, JSONArray other, float t) {
        JSONArray out = new JSONArray();
        if (base == null) return out;
        for (int i = 0; i < base.length(); i++) {
            JSONObject a = base.optJSONObject(i);
            if (a == null) continue;
            JSONObject b = other == null ? null : other.optJSONObject(i);
            try {
                JSONObject copy = new JSONObject(a.toString());
                JSONArray af = a.optJSONArray("from"), at = a.optJSONArray("to");
                if (b != null && a.optString("type").equals(b.optString("type")) && af != null && at != null) {
                    JSONArray bf = b.optJSONArray("from"), bt = b.optJSONArray("to");
                    if (bf != null && bt != null && bf.length() >= 2 && bt.length() >= 2 && af.length() >= 2 && at.length() >= 2) {
                        copy.put("from", point(lerp(af.optDouble(0), bf.optDouble(0), t), lerp(af.optDouble(1), bf.optDouble(1), t)));
                        copy.put("to", point(lerp(at.optDouble(0), bt.optDouble(0), t), lerp(at.optDouble(1), bt.optDouble(1), t)));
                    }
                }
                out.put(copy);
            } catch (JSONException e) {
                out.put(a);
            }
        }
        return out;
    }

    static JSONArray blendZones(JSONArray base, JSONArray other, float t) {
        JSONArray out = new JSONArray();
        if (base == null) return out;
        String[] keys = {"x1", "y1", "x2", "y2"};
        for (int i = 0; i < base.length(); i++) {
            JSONObject a = base.optJSONObject(i);
            if (a == null) continue;
            JSONObject b = other == null ? null : other.optJSONObject(i);
            try {
                JSONObject copy = new JSONObject(a.toString());
                if (b != null && a.optString("type").equals(b.optString("type"))) {
                    for (String k : keys) copy.put(k, lerp(a.optDouble(k), b.optDouble(k), t));
                }
                out.put(copy);
            } catch (JSONException e) {
                out.put(a);
            }
        }
        return out;
    }

    /** Doodle strokes are handwriting: unmatched strokes
     *  cannot lerp, so a blend carries the base phase's
     *  strokes whole (the caller's base/other swap hands
     *  over at the midpoint, same grammar as arrows and
     *  zones). Before board21 blends dropped doodles, so
     *  every glide/morph made them vanish then reappear.
     *  Returned by reference: frame drawing only reads
     *  them, and editing is locked while a frame shows. */
    static JSONArray blendDoodles(JSONArray base, JSONArray other) {
        return base == null ? new JSONArray() : base;
    }

    static JSONObject emptyPhase() {
        try {
            return new JSONObject().put("name", "Phase 1").put("objects", new JSONArray())
                    .put("arrows", new JSONArray()).put("zones", new JSONArray())
                    .put("doodles", new JSONArray());
        } catch (JSONException e) {
            throw new IllegalStateException("Could not initialize tactical board phase.", e);
        }
    }

    static JSONArray point(double x, double y) {
        try {
            return new JSONArray().put(x).put(y);
        } catch (JSONException e) {
            throw new IllegalStateException("Tactical board point error", e);
        }
    }
}
