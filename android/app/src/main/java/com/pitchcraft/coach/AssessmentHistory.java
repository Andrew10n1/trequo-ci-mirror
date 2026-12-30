package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Practice assessment history for Profile and Growth (spec 16 "assessment history"). Trequo profile lane, Instinct, 2026-11-26.
 * Reads the attempt records LearnHub already stores under practice.submissions.&lt;lessonId&gt; (last 10 per lesson).
 * Shows only fields that are stored: module, the four rubric scores, passed and assessedAt. It never returns the learner's
 * answer or artifact text. A record without assessedAt is listed last with no date, never with an invented one. Every
 * score is an AI estimate at the time of the attempt, not a validated measure.
 * Implemented, not compiled or run.
 */
final class AssessmentHistory {
    static final class Entry {
        String lessonId = "";
        String module = "";
        boolean passed;
        /** Milliseconds, or 0 when the record has no assessedAt. */
        long at;
        boolean hasScores;
        double application;
        double specificity;
        double evidence;
        double reflection;
    }

    private AssessmentHistory() {
    }

    /** Newest first. Undated records sort after dated ones. At most {@code limit} entries (limit under 1 means no entries). */
    static List<Entry> collect(List<String> lessonIds, KeyValueStore store, int limit) {
        List<Entry> all = new ArrayList<>();
        if (lessonIds == null) return all;
        for (String id : lessonIds) {
            String stored = store.get("practice.submissions." + id, "");
            if (stored == null || stored.trim().isEmpty()) continue;
            try {
                JSONArray array = new JSONArray(stored);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject item = array.optJSONObject(i);
                    if (item == null) continue;
                    Entry entry = new Entry();
                    entry.lessonId = id;
                    entry.module = item.optString("module", "");
                    entry.passed = item.optBoolean("passed", false);
                    entry.at = Math.max(0L, item.optLong("assessedAt", 0L));
                    JSONObject rubric = item.optJSONObject("rubric");
                    if (rubric != null) {
                        entry.hasScores = true;
                        entry.application = rubric.optDouble("application", 0);
                        entry.specificity = rubric.optDouble("specificity", 0);
                        entry.evidence = rubric.optDouble("evidence", 0);
                        entry.reflection = rubric.optDouble("reflection", 0);
                    }
                    all.add(entry);
                }
            } catch (JSONException ignored) {
                // unreadable history for one lesson is skipped, not repaired
            }
        }
        Collections.sort(all, new Comparator<Entry>() {
            @Override
            public int compare(Entry x, Entry y) {
                return Long.compare(y.at, x.at);
            }
        });
        if (limit < 1) return new ArrayList<>();
        return all.size() <= limit ? all : new ArrayList<>(all.subList(0, limit));
    }

    static String line(Entry e, String lessonTitle, String dateText) {
        StringBuilder out = new StringBuilder();
        out.append(lessonTitle == null || lessonTitle.isEmpty() ? e.lessonId : lessonTitle);
        if (!e.module.isEmpty()) out.append(" · ").append(e.module);
        out.append(" · ").append(dateText == null || dateText.isEmpty() ? "date not recorded" : dateText);
        out.append(" · ").append(e.passed ? "passed" : "keep refining").append(" (AI estimate)");
        if (e.hasScores) {
            out.append(" · application ").append(score(e.application)).append("/10, specificity ").append(score(e.specificity))
                    .append("/10, evidence ").append(score(e.evidence)).append("/10, reflection ").append(score(e.reflection)).append("/10");
        }
        return out.toString();
    }

    private static String score(double value) {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.format(java.util.Locale.ROOT, "%.1f", value);
    }
}
