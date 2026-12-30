package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * One scheduled retrieval retry per missed item (teach-back + quiz debrief lane, 12 Dec 2026).
 *
 * <p>Day-scale first-attempt rule (owner decision, 5 Dec 2026): a same-day retry is practice,
 * not a first attempt; a retry more than 24h later (or at/after the due time) counts as a fresh
 * first attempt. So a retry scheduled here is due {@link #RETRY_DELAY_MS} after the miss — just
 * past 24h — never in an hour. This deliberately does NOT call
 * {@link RetrievalSchedule#grade}: that engine makes a wrong concept due after its 1h minimum
 * gap, which would surface the same question as same-day practice and blur the first-attempt
 * record. The lesson-level schedule ({@link LessonReview}) is also left untouched: a missed
 * question is not a whole-lesson reassessment.
 *
 * <p>Storage is one JSON array under {@link #KEY} through {@link KeyValueStore}, so this runs on
 * a plain JVM. A corrupt stored blob is never overwritten (the retrieval-log rule): writes refuse
 * and return -1, reads return empty. Scheduling the same item again replaces its entry — one
 * retry per item, no pile-up, no guilt mechanics.
 */
final class RetrievalRetry {

    static final String KEY = "trequo.retrieval-retry.v1";
    static final long DAY_MS = 24L * 60L * 60L * 1000L;
    /** Just past a day, so answering at the due time is a fresh first attempt, not practice. */
    static final long RETRY_DELAY_MS = DAY_MS + 60L * 60L * 1000L;
    static final int MAX_ENTRIES = 200;

    static final String KIND_QUIZ = "quiz";
    static final String KIND_TEACHBACK = "teachback";

    /** How an attempt at a previously missed item counts. */
    enum AttemptKind {
        /** No previous miss on record. */
        FIRST,
        /** Same-day (or before the due time): practice, does not replace the first attempt. */
        PRACTICE,
        /** More than 24h after the miss, or at/after the due time: a fresh first attempt. */
        FRESH_FIRST
    }

    private RetrievalRetry() {
    }

    /** Strict read for writers: null when the stored blob is non-blank but unparseable. */
    static JSONArray parseStrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new JSONArray();
        try {
            return new JSONArray(raw);
        } catch (Exception e) {
            return null;
        }
    }

    static JSONArray entries(KeyValueStore store) {
        if (store == null) return new JSONArray();
        JSONArray parsed = parseStrict(store.get(KEY, "[]"));
        return parsed == null ? new JSONArray() : parsed;
    }

    private static String safe(JSONObject o, String field) {
        if (o == null || o.isNull(field)) return "";
        String v = o.optString(field, "");
        return v == null ? "" : v;
    }

    /**
     * Schedules (or reschedules) the one retry for an item. Returns the due time in epoch
     * millis, or -1 when nothing was stored (blank ids, corrupt blob, write failure) — the
     * caller must then not claim a retry was scheduled.
     */
    static long schedule(KeyValueStore store, String itemId, String lessonId, String kind, long now) {
        if (store == null || itemId == null || itemId.trim().isEmpty()
                || lessonId == null || lessonId.trim().isEmpty()) return -1L;
        JSONArray old = parseStrict(store.get(KEY, "[]"));
        if (old == null) return -1L; // corrupt blob: keep it untouched, never wipe the queue
        long due = now + RETRY_DELAY_MS;
        try {
            JSONArray kept = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject e = old.optJSONObject(i);
                if (e != null && !itemId.trim().equals(safe(e, "id"))) kept.put(e);
            }
            kept.put(new JSONObject()
                    .put("id", itemId.trim())
                    .put("lesson", lessonId.trim())
                    .put("kind", kind == null ? "" : kind.trim())
                    .put("missedAt", now)
                    .put("due", due));
            JSONArray capped = new JSONArray();
            for (int i = Math.max(0, kept.length() - MAX_ENTRIES); i < kept.length(); i++) {
                capped.put(kept.get(i));
            }
            store.put(KEY, capped.toString());
            return due;
        } catch (Exception e) {
            return -1L;
        }
    }

    /** The stored entry for an item, or null. */
    static JSONObject entry(KeyValueStore store, String itemId) {
        if (itemId == null) return null;
        JSONArray all = entries(store);
        for (int i = 0; i < all.length(); i++) {
            JSONObject e = all.optJSONObject(i);
            if (e != null && itemId.trim().equals(safe(e, "id"))) return e;
        }
        return null;
    }

    static long dueAt(KeyValueStore store, String itemId) {
        JSONObject e = entry(store, itemId);
        return e == null ? 0L : e.optLong("due", 0L);
    }

    /** Removes an item's retry (answered fresh and right, or superseded). True when removed. */
    static boolean clear(KeyValueStore store, String itemId) {
        if (store == null || itemId == null) return false;
        JSONArray old = parseStrict(store.get(KEY, "[]"));
        if (old == null) return false;
        try {
            JSONArray kept = new JSONArray();
            boolean removed = false;
            for (int i = 0; i < old.length(); i++) {
                JSONObject e = old.optJSONObject(i);
                if (e != null && itemId.trim().equals(safe(e, "id"))) {
                    removed = true;
                } else if (e != null) {
                    kept.put(e);
                }
            }
            if (removed) store.put(KEY, kept.toString());
            return removed;
        } catch (Exception e) {
            return false;
        }
    }

    /** Entries due at or before {@code now}, oldest due first. */
    static List<JSONObject> due(KeyValueStore store, long now) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray all = entries(store);
        for (int i = 0; i < all.length(); i++) {
            JSONObject e = all.optJSONObject(i);
            if (e != null && e.optLong("due", 0L) > 0 && e.optLong("due", 0L) <= now) out.add(e);
        }
        out.sort((x, y) -> Long.compare(x.optLong("due", 0L), y.optLong("due", 0L)));
        return out;
    }

    static int dueCount(KeyValueStore store, long now) {
        return due(store, now).size();
    }

    /** Due entries for one lesson (the reader card and quiz result read these). */
    static List<JSONObject> dueForLesson(KeyValueStore store, String lessonId, long now) {
        List<JSONObject> out = new ArrayList<>();
        if (lessonId == null) return out;
        for (JSONObject e : due(store, now)) {
            if (lessonId.trim().equals(safe(e, "lesson"))) out.add(e);
        }
        return out;
    }

    /**
     * Classifies an attempt against the day-scale rule. {@code lastMissAt} 0 means no miss on
     * record. At/after the due time counts fresh even if the clock maths is borderline.
     */
    static AttemptKind classify(long lastMissAt, long dueAt, long now) {
        if (lastMissAt <= 0) return AttemptKind.FIRST;
        if (dueAt > 0 && now >= dueAt) return AttemptKind.FRESH_FIRST;
        if (now - lastMissAt > DAY_MS) return AttemptKind.FRESH_FIRST;
        return AttemptKind.PRACTICE;
    }

    /** Plain line for a scheduled retry; empty when {@code due} says nothing was scheduled. */
    static String scheduledLine(long due) {
        if (due <= 0) return "";
        return "One retrieval retry is scheduled for tomorrow (more than 24 hours from now), "
                + "so it counts as a fresh first attempt. Retrying today is practice only.";
    }
}
