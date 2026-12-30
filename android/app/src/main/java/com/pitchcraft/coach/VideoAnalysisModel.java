package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Analysis layer data for a coach's own local video clip: bookmarks (time plus a short note) and freeze-frame
 * drawings (strokes in 0..1 frame coordinates, so they survive a different screen size). Pure data, no Android views.
 * Stored under the new pref keys "video.marks.CLIP" and "video.draw.CLIP"; no existing key is touched.
 * This is the logic half of the video workspace. It is not playback: nothing here proves a clip plays on a device.
 */
final class VideoAnalysisModel {
    static final int MAX_MARKS = 200;
    static final int MAX_STROKES_PER_FRAME = 60;
    static final int MAX_POINTS_PER_STROKE = 400;
    static final int MAX_NOTE = 140;

    private VideoAnalysisModel() {
    }

    static String marksKey(String clipId) {
        return "video.marks." + clipId;
    }

    static String drawKey(String clipId) {
        return "video.draw." + clipId;
    }

    /** Adds a bookmark, keeps the list sorted by time, drops an exact duplicate time, and caps the list. */
    static JSONArray addMark(JSONArray marks, long timeMs, String note) {
        long t = Math.max(0, timeMs);
        String n = note == null ? "" : note.trim();
        if (n.length() > MAX_NOTE) n = n.substring(0, MAX_NOTE);
        java.util.List<JSONObject> list = new java.util.ArrayList<>();
        for (int i = 0; marks != null && i < marks.length(); i++) {
            JSONObject m = marks.optJSONObject(i);
            if (m != null && m.optLong("t", -1) != t) list.add(m);
        }
        try {
            list.add(new JSONObject().put("t", t).put("note", n));
        } catch (JSONException ignored) { /* Primitive/String JSON put cannot fail here; mark list returned unchanged if it ever did. */ }
        list.sort((a, b) -> Long.compare(a.optLong("t"), b.optLong("t")));
        JSONArray out = new JSONArray();
        for (int i = 0; i < list.size() && i < MAX_MARKS; i++) out.put(list.get(i));
        return out;
    }

    static JSONArray removeMark(JSONArray marks, int index) {
        JSONArray out = new JSONArray();
        for (int i = 0; marks != null && i < marks.length(); i++) if (i != index) out.put(marks.opt(i));
        return out;
    }

    /** Index of the first bookmark strictly after timeMs, or -1. */
    static int nextMark(JSONArray marks, long timeMs) {
        for (int i = 0; marks != null && i < marks.length(); i++) {
            JSONObject m = marks.optJSONObject(i);
            if (m != null && m.optLong("t") > timeMs) return i;
        }
        return -1;
    }

    /** Index of the last bookmark strictly before timeMs, or -1. */
    static int previousMark(JSONArray marks, long timeMs) {
        int found = -1;
        for (int i = 0; marks != null && i < marks.length(); i++) {
            JSONObject m = marks.optJSONObject(i);
            if (m != null && m.optLong("t") < timeMs) found = i;
        }
        return found;
    }

    /** "m:ss" for a time in milliseconds; "h:mm:ss" past an hour. */
    static String clock(long ms) {
        long s = Math.max(0, ms) / 1000;
        long h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, sec)
                : String.format(java.util.Locale.ROOT, "%d:%02d", m, sec);
    }

    /** Adds one stroke (flat x,y pairs in 0..1) to the drawing for the frame at timeMs. Points are clamped and thinned to the cap. */
    static final String KIND_LINE = "line";
    static final String KIND_ARROW = "arrow";
    static final String KIND_CIRCLE = "circle";
    static final String KIND_NOTE = "note";
    static final int MAX_NOTE_CHARS = 60;

    /** A text label on the frame at (x, y), stored as a note stroke whose text is in "x". Blank text adds nothing. */
    static JSONArray addNote(JSONArray frames, long timeMs, float x, float y, int color, String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return frames == null ? new JSONArray() : frames;
        if (t.length() > MAX_NOTE_CHARS) t = t.substring(0, MAX_NOTE_CHARS);
        JSONArray out = addStroke(frames, timeMs, new float[] {x, y, x, y}, color, KIND_NOTE);
        for (int i = 0; i < out.length(); i++) {
            JSONObject f = out.optJSONObject(i);
            if (f == null || f.optLong("t", -1) != Math.max(0, timeMs)) continue;
            JSONArray st = f.optJSONArray("s");
            JSONObject last = st == null ? null : st.optJSONObject(st.length() - 1);
            try { if (last != null) last.put("x", t); } catch (org.json.JSONException ignored) { /* Primitive/String JSON put cannot fail here; frames returned unchanged if it ever did. */ }
        }
        return out;
    }

    static String kindOf(JSONObject stroke) {
        String k = stroke == null ? "" : stroke.optString("k", "");
        return KIND_ARROW.equals(k) || KIND_CIRCLE.equals(k) || KIND_NOTE.equals(k) ? k : KIND_LINE;
    }

    static JSONArray addStroke(JSONArray frames, long timeMs, float[] xy, int color) {
        return addStroke(frames, timeMs, xy, color, KIND_LINE);
    }

    /** Same as above with a shape kind: line (freehand), arrow (first to last point) or circle (centre first point, radius to last). */
    static JSONArray addStroke(JSONArray frames, long timeMs, float[] xy, int color, String kind) {
        if (xy == null || xy.length < 4) return frames == null ? new JSONArray() : frames;
        JSONArray pts = new JSONArray();
        int pairs = xy.length / 2;
        int step = Math.max(1, (int) Math.ceil(pairs / (double) MAX_POINTS_PER_STROKE));
        try {
            for (int i = 0; i < pairs; i += step) {
                pts.put(Math.round(Math.max(0f, Math.min(1f, xy[2 * i])) * 1000) / 1000.0);
                pts.put(Math.round(Math.max(0f, Math.min(1f, xy[2 * i + 1])) * 1000) / 1000.0);
            }
            JSONObject stroke = new JSONObject().put("c", color).put("p", pts).put("k", KIND_ARROW.equals(kind) || KIND_CIRCLE.equals(kind) || KIND_NOTE.equals(kind) ? kind : KIND_LINE);
            JSONArray out = frames == null ? new JSONArray() : frames;
            JSONObject frame = null;
            for (int i = 0; i < out.length(); i++) {
                JSONObject f = out.optJSONObject(i);
                if (f != null && f.optLong("t", -1) == Math.max(0, timeMs)) frame = f;
            }
            if (frame == null) {
                frame = new JSONObject().put("t", Math.max(0, timeMs)).put("s", new JSONArray());
                out.put(frame);
            }
            JSONArray strokes = frame.optJSONArray("s");
            if (strokes == null) { strokes = new JSONArray(); frame.put("s", strokes); }
            if (strokes.length() < MAX_STROKES_PER_FRAME) strokes.put(stroke);
            return out;
        } catch (JSONException e) {
            return frames == null ? new JSONArray() : frames;
        }
    }

    /** Strokes drawn for the frame at timeMs, or an empty array. */
    static JSONArray strokesAt(JSONArray frames, long timeMs) {
        for (int i = 0; frames != null && i < frames.length(); i++) {
            JSONObject f = frames.optJSONObject(i);
            if (f != null && f.optLong("t", -1) == timeMs) {
                JSONArray s = f.optJSONArray("s");
                return s == null ? new JSONArray() : s;
            }
        }
        return new JSONArray();
    }

    /** Removes the newest stroke on that frame (undo). Drops the frame when it has none left. */
    static JSONArray undoStroke(JSONArray frames, long timeMs) {
        JSONArray out = new JSONArray();
        for (int i = 0; frames != null && i < frames.length(); i++) {
            JSONObject f = frames.optJSONObject(i);
            if (f == null) continue;
            if (f.optLong("t", -1) == timeMs) {
                JSONArray s = f.optJSONArray("s");
                if (s != null && s.length() > 0) {
                    JSONArray rest = new JSONArray();
                    for (int k = 0; k < s.length() - 1; k++) rest.put(s.opt(k));
                    if (rest.length() == 0) continue;
                    try { f.put("s", rest); } catch (JSONException ignored) { /* JSONArray JSON put cannot fail here; frames returned unchanged if it ever did. */ }
                } else continue;
            }
            out.put(f);
        }
        return out;
    }

    /** Time of the drawn frame nearest to timeMs when it lies within toleranceMs behind it, or toleranceMs/5 ahead of it (player jitter); -1 if none. */
    static long frameTimeNear(JSONArray frames, long timeMs, long toleranceMs) {
        long best = -1, bestGap = Long.MAX_VALUE;
        for (int i = 0; frames != null && i < frames.length(); i++) {
            JSONObject f = frames.optJSONObject(i);
            if (f == null) continue;
            long t = f.optLong("t", -1);
            if (t < 0) continue;
            long behind = timeMs - t;
            if (behind > toleranceMs || behind < -Math.max(500L, toleranceMs / 5)) continue;
            long gap = Math.abs(behind);
            if (gap < bestGap) { bestGap = gap; best = t; }
        }
        return best;
    }

    /** Strokes to show at timeMs: paused uses a short tolerance, playback holds a drawing for a few seconds after its frame. */
    static JSONArray strokesNear(JSONArray frames, long timeMs, long toleranceMs) {
        long t = frameTimeNear(frames, timeMs, toleranceMs);
        return t < 0 ? new JSONArray() : strokesAt(frames, t);
    }
}
