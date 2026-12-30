package com.pitchcraft.coach;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The D-Jugend lesson set (assets/djugend_lessons.json, generated from curriculum.json). These lessons
 * are shown on the D-Jugend tab and left out of the Daily session plan. The lesson text is not changed.
 */
final class DJugendLessons {
    private static final String ASSET = "djugend_lessons.json";

    private DJugendLessons() {}

    /** Lesson ids for the D-Jugend tab; empty if the asset cannot be read. */
    static List<String> ids(Context c) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONObject(read(c)).optJSONArray("lessonIds");
            if (arr == null) return out;
            for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
        } catch (JSONException | IOException e) {
            return new ArrayList<>(); // unreadable list: no D-Jugend lessons, and the Daily plan keeps all lessons
        }
        return out;
    }

    /** A copy of the lessons tree without the D-Jugend lessons; the source tree is not changed. */
    static JSONObject withoutDJugend(Context c, JSONObject lessons) {
        List<String> remove = ids(c);
        if (remove.isEmpty()) return lessons;
        JSONObject copy = new JSONObject();
        Iterator<String> keys = lessons.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            if (!remove.contains(k)) {
                try { copy.put(k, lessons.opt(k)); } catch (JSONException ignored) { /* key came from the same object */ }
            }
        }
        return copy;
    }

    private static String read(Context c) throws IOException {
        try (InputStream in = c.getAssets().open(ASSET)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            for (int n; (n = in.read(chunk)) > 0; ) buf.write(chunk, 0, n);
            return buf.toString("UTF-8");
        }
    }
}
