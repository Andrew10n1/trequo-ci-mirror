package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Evidence for completed session-player parts (lane L4, P3; lesson standard section 4).
 * One record per lesson, part and date, stored through KeyValueStore under
 * "session.evidence.v1.&lt;lessonId&gt;" as a JSON array. A repeat of the same lesson, part and date
 * is not stored twice. Written only from a learner's tap, never on render.
 *
 * Named SessionPlayerEvidence because SessionEvidence already exists (Session Designer counts).
 */
final class SessionPlayerEvidence {
    static final String KEY_PREFIX = "session.evidence.v1.";

    /** Lesson standard section 4: lesson, analysis or practice. */
    enum Source { LESSON, ANALYSIS, PRACTICE }

    static final class Record {
        final String lessonId;
        final SessionSteps.Part part;
        final String date;
        final Source source;

        Record(String lessonId, SessionSteps.Part part, String date, Source source) {
            this.lessonId = lessonId;
            this.part = part;
            this.date = date;
            this.source = source;
        }
    }

    private SessionPlayerEvidence() {
    }

    /** The transfer task is practice; the four lesson parts are lesson work. Analysis is not a session part. */
    static Source sourceFor(SessionSteps.Part part) {
        return part == SessionSteps.Part.TRANSFER ? Source.PRACTICE : Source.LESSON;
    }

    /**
     * Stores one record. Returns true only when a new record was stored. False means a duplicate
     * (same lesson, part and date), or invalid input (blank lesson, null part, bad yyyy-MM-dd date).
     */
    static boolean record(KeyValueStore store, String lessonId, SessionSteps.Part part, String date) {
        if (store == null || part == null || lessonId == null || lessonId.trim().isEmpty()
                || !DailySessionStore.isValidDate(date)) {
            return false;
        }
        List<Record> existing = load(store, lessonId);
        for (Record r : existing) {
            if (r.part == part && r.date.equals(date)) return false;
        }
        existing.add(new Record(lessonId, part, date, sourceFor(part)));
        JSONArray out = new JSONArray();
        try {
            for (Record r : existing) {
                JSONObject o = new JSONObject();
                o.put("part", r.part.name());
                o.put("date", r.date);
                o.put("source", r.source.name());
                out.put(o);
            }
        } catch (JSONException e) {
            return false;
        }
        store.put(KEY_PREFIX + lessonId, out.toString());
        return true;
    }

    /** All stored records for one lesson, in stored order. A corrupt payload reads as empty, as in DailySessionStore. */
    static List<Record> load(KeyValueStore store, String lessonId) {
        List<Record> out = new ArrayList<>();
        if (store == null || lessonId == null || lessonId.trim().isEmpty()) return out;
        String raw = store.get(KEY_PREFIX + lessonId, "");
        if (raw == null || raw.trim().isEmpty()) return out;
        JSONArray array;
        try {
            array = new JSONArray(raw);
        } catch (JSONException e) {
            return out;
        }
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) continue;
            SessionSteps.Part part = partOf(o.optString("part", ""));
            String date = o.optString("date", "");
            if (part == null || !DailySessionStore.isValidDate(date)) continue;
            out.add(new Record(lessonId, part, date, sourceFor(part)));
        }
        return out;
    }

    private static SessionSteps.Part partOf(String name) {
        for (SessionSteps.Part part : SessionSteps.Part.values()) {
            if (part.name().equals(name)) return part;
        }
        return null;
    }
}
