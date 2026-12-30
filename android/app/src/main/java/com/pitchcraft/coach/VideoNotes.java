package com.pitchcraft.coach;

import com.pitchcraft.coach.hub.HubStorage;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The coach's own notes at a video timecode, kept per official link (R11), through {@link HubStorage}.
 * Own key prefix, not TagStore: tags feed the match model, and a note must never count as a match event.
 */
final class VideoNotes {
    static final String PREFIX = "hub.video.notes.v1.";
    static final int MAX_TEXT = 500;

    /** One note at a whole-second timecode. */
    static final class Note {
        final double seconds;
        final String text;

        Note(double seconds, String text) {
            this.seconds = seconds;
            this.text = text;
        }
    }

    private final HubStorage storage;

    VideoNotes(HubStorage storage) {
        this.storage = storage;
    }

    /** Notes for the link in timecode order. Unreadable data gives no notes, never guessed ones. */
    List<Note> load(String link) {
        List<Note> notes = new ArrayList<>();
        String raw = storage.get(key(link), "");
        if (raw.isEmpty()) return notes;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                double seconds = o.optDouble("s", -1);
                String text = o.optString("t", "");
                if (seconds >= 0 && !text.isEmpty()) notes.add(new Note(seconds, text));
            }
        } catch (JSONException ignored) {
            // unreadable notes: shown as none
        }
        Collections.sort(notes, (x, y) -> Double.compare(x.seconds, y.seconds));
        return notes;
    }

    /** Adds and saves one note. False when the timecode or text is not valid. */
    boolean add(String link, double seconds, String text) {
        String clean = text == null ? "" : text.trim();
        if (!(seconds >= 0) || Double.isInfinite(seconds) || clean.isEmpty() || clean.length() > MAX_TEXT) {
            return false;
        }
        List<Note> notes = load(link);
        notes.add(new Note(seconds, clean));
        JSONArray arr = new JSONArray();
        try {
            for (Note note : notes) {
                arr.put(new JSONObject().put("s", note.seconds).put("t", note.text));
            }
        } catch (JSONException e) {
            return false;
        }
        storage.put(key(link), arr.toString());
        return true;
    }

    /** A timecode as seconds: "ss", "m:ss" or "h:mm:ss". Returns -1 when it is not one. */
    static double parseClock(String text) {
        if (text == null) return -1;
        String[] parts = text.trim().split(":", -1);
        if (parts.length > 3) return -1;
        double total = 0;
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].matches("\\d{1,4}")) return -1;
            int value = Integer.parseInt(parts[i]);
            if (i > 0 && value >= 60) return -1;
            total = total * 60 + value;
        }
        return total;
    }

    private static String key(String link) {
        return PREFIX + link.trim();
    }
}
