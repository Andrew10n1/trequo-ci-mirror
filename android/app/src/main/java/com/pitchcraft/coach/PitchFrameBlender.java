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

    /** Board23 crossfade, one direction from -> to over
     *  t 0..1: matched markers travel whole, markers only
     *  in {@code from} fade out where they stand, markers
     *  only in {@code to} fade in where they will stand.
     *  The old base/other swap popped every unmatched
     *  marker at the blend midpoint -- deleting or placing
     *  one marker read as a teleport halfway through the
     *  morph. Every item is a copy carrying "alpha" 0..1;
     *  stored phases are never written. */
    static JSONArray crossfadeObjects(JSONArray from,
            JSONArray to, float t) {
        JSONArray out = new JSONArray();
        java.util.Map<String, JSONObject> toMap =
                new java.util.HashMap<>();
        java.util.Map<String, Integer> tc =
                new java.util.HashMap<>();
        if (to != null) for (int i = 0; i < to.length(); i++) {
            JSONObject o = to.optJSONObject(i);
            if (o != null) toMap.put(objectKey(o, tc), o);
        }
        java.util.Set<String> matched =
                new java.util.HashSet<>();
        java.util.Map<String, Integer> fc =
                new java.util.HashMap<>();
        if (from != null) for (int i = 0; i < from.length(); i++) {
            JSONObject o = from.optJSONObject(i);
            if (o == null) continue;
            String key = objectKey(o, fc);
            JSONObject partner = toMap.get(key);
            try {
                JSONObject copy = new JSONObject(o.toString());
                if (partner != null) {
                    matched.add(key);
                    copy.put("x", lerp(o.optDouble("x", 50),
                            partner.optDouble("x", 50), t));
                    copy.put("y", lerp(o.optDouble("y", 30),
                            partner.optDouble("y", 30), t));
                    copy.put("alpha", 1.0);
                } else {
                    copy.put("alpha", 1.0 - t);
                }
                out.put(copy);
            } catch (JSONException e) {
                out.put(o);
            }
        }
        java.util.Map<String, Integer> tc2 =
                new java.util.HashMap<>();
        if (to != null) for (int i = 0; i < to.length(); i++) {
            JSONObject o = to.optJSONObject(i);
            if (o == null) continue;
            if (matched.contains(objectKey(o, tc2))) continue;
            try {
                JSONObject copy = new JSONObject(o.toString());
                copy.put("alpha", (double) t);
                out.put(copy);
            } catch (JSONException e) {
                out.put(o);
            }
        }
        return out;
    }

    /** Arrows crossfade by index+type, same grammar:
     *  matched arrows travel, unmatched fade in place. */
    static JSONArray crossfadeArrows(JSONArray from,
            JSONArray to, float t) {
        JSONArray out = new JSONArray();
        int n = Math.max(from == null ? 0 : from.length(),
                to == null ? 0 : to.length());
        for (int i = 0; i < n; i++) {
            JSONObject a = from == null ? null
                    : from.optJSONObject(i);
            JSONObject b = to == null ? null
                    : to.optJSONObject(i);
            boolean pair = a != null && b != null
                    && a.optString("type")
                            .equals(b.optString("type"));
            try {
                if (pair) {
                    JSONObject copy =
                            new JSONObject(a.toString());
                    JSONArray af = a.optJSONArray("from");
                    JSONArray at = a.optJSONArray("to");
                    JSONArray bf = b.optJSONArray("from");
                    JSONArray bt = b.optJSONArray("to");
                    if (af != null && at != null && bf != null
                            && bt != null && af.length() >= 2
                            && at.length() >= 2
                            && bf.length() >= 2
                            && bt.length() >= 2) {
                        copy.put("from", point(
                                lerp(af.optDouble(0),
                                        bf.optDouble(0), t),
                                lerp(af.optDouble(1),
                                        bf.optDouble(1), t)));
                        copy.put("to", point(
                                lerp(at.optDouble(0),
                                        bt.optDouble(0), t),
                                lerp(at.optDouble(1),
                                        bt.optDouble(1), t)));
                    }
                    copy.put("alpha", 1.0);
                    out.put(copy);
                } else {
                    if (a != null) {
                        JSONObject copy =
                                new JSONObject(a.toString());
                        copy.put("alpha", 1.0 - t);
                        out.put(copy);
                    }
                    if (b != null) {
                        JSONObject copy =
                                new JSONObject(b.toString());
                        copy.put("alpha", (double) t);
                        out.put(copy);
                    }
                }
            } catch (JSONException e) {
                if (a != null) out.put(a);
            }
        }
        return out;
    }

    /** Zones crossfade by index+type, same grammar. */
    static JSONArray crossfadeZones(JSONArray from,
            JSONArray to, float t) {
        JSONArray out = new JSONArray();
        String[] keys = {"x1", "y1", "x2", "y2"};
        int n = Math.max(from == null ? 0 : from.length(),
                to == null ? 0 : to.length());
        for (int i = 0; i < n; i++) {
            JSONObject a = from == null ? null
                    : from.optJSONObject(i);
            JSONObject b = to == null ? null
                    : to.optJSONObject(i);
            boolean pair = a != null && b != null
                    && a.optString("type")
                            .equals(b.optString("type"));
            try {
                if (pair) {
                    JSONObject copy =
                            new JSONObject(a.toString());
                    for (String k : keys) {
                        copy.put(k, lerp(a.optDouble(k),
                                b.optDouble(k), t));
                    }
                    copy.put("alpha", 1.0);
                    out.put(copy);
                } else {
                    if (a != null) {
                        JSONObject copy =
                                new JSONObject(a.toString());
                        copy.put("alpha", 1.0 - t);
                        out.put(copy);
                    }
                    if (b != null) {
                        JSONObject copy =
                                new JSONObject(b.toString());
                        copy.put("alpha", (double) t);
                        out.put(copy);
                    }
                }
            } catch (JSONException e) {
                if (a != null) out.put(a);
            }
        }
        return out;
    }

    /** Doodle strokes cannot lerp, so each stroke fades
     *  in place: from-strokes out, to-strokes in, copies
     *  only (the old blend returned stored strokes by
     *  reference; writing alpha there would pollute the
     *  saved board). Identical stroke sets stay whole. */
    static JSONArray crossfadeDoodles(JSONArray from,
            JSONArray to, float t) {
        JSONArray out = new JSONArray();
        boolean same = String.valueOf(from)
                .equals(String.valueOf(to));
        try {
            if (from != null) for (int i = 0;
                    i < from.length(); i++) {
                JSONObject d = from.optJSONObject(i);
                if (d == null) continue;
                JSONObject copy = new JSONObject(d.toString());
                copy.put("alpha", same ? 1.0 : 1.0 - t);
                out.put(copy);
            }
            if (!same && to != null) for (int i = 0;
                    i < to.length(); i++) {
                JSONObject d = to.optJSONObject(i);
                if (d == null) continue;
                JSONObject copy = new JSONObject(d.toString());
                copy.put("alpha", (double) t);
                out.put(copy);
            }
        } catch (JSONException e) {
            return from == null ? new JSONArray() : from;
        }
        return out;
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
