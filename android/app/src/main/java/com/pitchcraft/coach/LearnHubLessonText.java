package com.pitchcraft.coach;

import org.json.JSONException;
import org.json.JSONObject;

/** Stateless lesson-text and assessor-score helpers, extracted from LearnHub (god-file gate). Behaviour identical. */
final class LearnHubLessonText {
    private LearnHubLessonText() {
    }

    static String joinTags(java.util.List<String> tags) {
        StringBuilder sb = new StringBuilder();
        for (String tag : tags) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(tag);
        }
        return sb.toString();
    }

    // Optional lesson text with an Android org.json guard: optString on a
    // JSON-null field returns the literal string "null" on Android, so a
    // nullable field is checked with isNull before it is read.
    static String optionalText(JSONObject object, String key) {
        return object == null || object.isNull(key) ? "" : object.optString(key).trim();
    }

    static String realMatchAnchorText(JSONObject lesson) {
        JSONObject anchor = lesson == null ? null : lesson.optJSONObject("realMatchAnchor");
        if (anchor == null) return "";
        String match = optionalText(anchor, "match");
        String sequence = optionalText(anchor, "sequence");
        if (match.isEmpty()) return sequence;
        if (sequence.isEmpty()) return match;
        return match + " — " + sequence;
    }

    /**
     * Rejects an assessor reply that lacks a numeric 0-10 score for any key, so a missing or malformed field is never
     * stored as a score of 0 and never feeds mastery. The callers keep the raw reply as feedback text only.
     */
    static void requireScores(JSONObject result, String... keys) throws JSONException {
        for (String key : keys) {
            Object value = result.opt(key);
            if (!(value instanceof Number)) throw new JSONException("Missing numeric " + key + " score.");
            double n = ((Number) value).doubleValue();
            if (Double.isNaN(n) || n < 0 || n > 10) throw new JSONException("Out-of-range " + key + " score.");
        }
    }
}
