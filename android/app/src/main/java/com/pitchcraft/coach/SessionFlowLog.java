package com.pitchcraft.coach;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One summary per day for the session player, stored as JSON under "session.flow.v1.&lt;date&gt;".
 * Lesson parts also go to {@link SessionPlayerEvidence}; this record covers the whole flow
 * (recall, decisions, drills, reflection). Written only from a learner's tap.
 */
final class SessionFlowLog {
    static final String KEY_PREFIX = "session.flow.v1.";

    private SessionFlowLog() {
    }

    static void save(KeyValueStore store, String date, SessionFlow flow) {
        if (store == null || flow == null || !DailySessionStore.isValidDate(date)) return;
        try {
            JSONObject o = new JSONObject();
            o.put("evidence", flow.evidenceEarned());
            o.put("possible", flow.evidencePossible());
            o.put("correct", flow.correctCount());
            o.put("answered", flow.answeredQuestions());
            o.put("feel", flow.feel());
            o.put("note", flow.note());
            store.put(KEY_PREFIX + date, o.toString());
        } catch (JSONException ignored) {
            // put(String, int/String) with a fixed key cannot fail.
        }
    }

    /** Evidence earned in the saved summary for a date, or -1 when none is stored or it is corrupt. */
    static int evidence(KeyValueStore store, String date) {
        if (store == null || !DailySessionStore.isValidDate(date)) return -1;
        String raw = store.get(KEY_PREFIX + date, "");
        if (raw == null || raw.isEmpty()) return -1;
        try {
            return new JSONObject(raw).optInt("evidence", -1);
        } catch (JSONException e) {
            return -1;
        }
    }
}
