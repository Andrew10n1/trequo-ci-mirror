package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Saved study matches. Additive key {@code "study.sessions.v1"}: one JSON object holding the
 * sessions in the order they were saved. A corrupt record reads as no sessions, never a crash —
 * the same fail-soft rule {@code MatchClipStore} uses — and a save/remove refuses to overwrite
 * a corrupt record, leaving the blob untouched (the F6 wipe class, J11).
 *
 * Sessions are links built by the study list from a curated match and its StatsBomb data
 * (see {@link StudySession#link}); the store only keeps them. The data itself stays in the
 * StatsBomb store, the video in the curated list.
 */
final class StudySessionStore {
    static final String KEY = "study.sessions.v1";
    static final int MAX_SESSIONS = 50;

    private final KeyValueStore store;

    StudySessionStore(KeyValueStore store) {
        this.store = store;
    }

    List<StudySession> all() {
        return parse(store.get(KEY, ""));
    }

    int count() {
        return all().size();
    }

    StudySession load(String id) {
        if (id == null || id.isEmpty()) return null;
        for (StudySession s : all()) if (id.equals(s.id)) return s;
        return null;
    }

    /** Saves a session, replacing any earlier one with the same id. Returns false when refused. */
    boolean save(StudySession session) {
        if (session == null || session.id == null || session.id.isEmpty()) return false;
        List<StudySession> sessions = parseStrict(store.get(KEY, ""));
        if (sessions == null) {
            // J11: the stored value is corrupt — refuse the write and leave the blob
            // untouched instead of writing back only this session (the F6 wipe class).
            android.util.Log.w("TrequoStudy", "Study match not saved: stored matches are corrupt, keeping the blob untouched");
            return false;
        }
        for (int i = sessions.size() - 1; i >= 0; i--) {
            if (session.id.equals(sessions.get(i).id)) sessions.remove(i);
        }
        if (sessions.size() >= MAX_SESSIONS) sessions.remove(0);
        sessions.add(session);
        write(sessions);
        return true;
    }

    void remove(String id) {
        if (id == null) return;
        List<StudySession> sessions = parseStrict(store.get(KEY, ""));
        if (sessions == null) {
            android.util.Log.w("TrequoStudy", "Study match not removed: stored matches are corrupt, keeping the blob untouched");
            return;
        }
        for (int i = sessions.size() - 1; i >= 0; i--) {
            if (id.equals(sessions.get(i).id)) sessions.remove(i);
        }
        write(sessions);
    }

    private void write(List<StudySession> sessions) {
        try {
            JSONArray arr = new JSONArray();
            for (StudySession s : sessions) arr.put(s.toJson());
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("sessions", arr);
            store.put(KEY, root.toString());
        } catch (JSONException e) {
            android.util.Log.w("TrequoStudy", "Study matches not saved");
        }
    }

    /**
     * Fail-soft read: a corrupt value reads as no sessions, never a crash. Writers must
     * not use this — see {@link #parseStrict}, which returns null on corruption so a
     * save refuses instead of overwriting the stored sessions with only the new one.
     */
    static List<StudySession> parse(String raw) {
        List<StudySession> parsed = parseStrict(raw);
        return parsed == null ? new ArrayList<>() : parsed;
    }

    /**
     * Strict read for writers: the parsed list, or null when {@code raw} is non-blank but
     * cannot be parsed at all, or is a valid JSON object with no {@code sessions} key /
     * a {@code sessions} value that is not an array. Blank input is a genuinely empty
     * store, not corruption. Same rule as {@code StatsBombStore.parseStrict} (F6/J17).
     */
    static List<StudySession> parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            JSONObject root = new JSONObject(raw);
            if (!root.has("sessions")) return null;
            JSONArray arr = root.optJSONArray("sessions");
            if (arr == null) return null;
            List<StudySession> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                StudySession s = StudySession.fromJson(o);
                if (s.id == null || s.id.isEmpty()) continue;
                out.add(s);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }
}
