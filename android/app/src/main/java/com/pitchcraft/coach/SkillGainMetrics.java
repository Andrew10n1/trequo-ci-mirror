package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Skill-gain metrics (scoring lane, #15, 4 Dec 2026).
 *
 * <p>What a coach can actually do, measured from data the app already stores — never from
 * completion counts and never from a Coach K estimate. Three signals, each labelled with
 * its sample size and limits wherever it is shown:
 * <ul>
 *   <li>Retrieval accuracy over the last 14 days per lesson ({@code retrieval.log.v1}) —
 *       recall of lesson questions, not applied skill.</li>
 *   <li>First-attempt "strong" rate in the Decision Trainer ({@code decision.v1}) — the
 *       earliest attempt per scenario, so legacy attempts without a {@code first} flag
 *       still count; a retry never inflates the rate.</li>
 *   <li>Transfer pass rate — lessons with a stored transfer pass ({@code transfer.<id>})
 *       over lessons with a stored transfer assessment ({@code transfer.rubric.<id>}).</li>
 * </ul>
 * <p>Stale mastery: a lesson whose recent retrieval accuracy falls below half over at
 * least {@link #MIN_QUESTIONS} questions is flagged ({@code mastery.stale.<id>} = "1").
 * The flag is a prompt to re-check, never a silent rewrite of mastery — mastery itself
 * only moves through SkillGate (quiz + recall + practice) and its demotion on a failed
 * due recall. When accuracy recovers, the flag is cleared to "0".
 *
 * <p>Pure Java, no Android classes.
 */
final class SkillGainMetrics {

    /** Retrieval window: the last 14 days. */
    static final long WINDOW_MS = 14L * 24 * 60 * 60 * 1000;
    /** A stale flag needs at least this many recent questions — fewer is noise, not signal. */
    static final int MIN_QUESTIONS = 3;
    /** Stale when recent accuracy is below half. */
    static final double STALE_BELOW = 0.5;

    private SkillGainMetrics() {
    }

    /** Retrieval entries for one lesson inside the window: {correct, total}. */
    static int[] retrievalAccuracy(KeyValueStore store, String lessonId, long nowMs) {
        int correct = 0, total = 0;
        if (store == null || lessonId == null) return new int[]{0, 0};
        try {
            JSONArray log = new JSONArray(store.get(LearnRetrieval.LOG_KEY, "[]"));
            for (int i = 0; i < log.length(); i++) {
                JSONObject e = log.optJSONObject(i);
                if (e == null || !lessonId.equals(e.optString("lessonId"))) continue;
                long at = e.optLong("at", 0);
                if (at <= 0 || at > nowMs || at <= nowMs - WINDOW_MS) continue;
                total++;
                if (e.optBoolean("correct", false)) correct++;
            }
        } catch (Exception ignored) {
            return new int[]{0, 0};
        }
        return new int[]{correct, total};
    }

    /** Lesson ids with retrieval entries inside the window (the fallback universe when no lesson list is supplied). */
    static List<String> lessonIdsWithRetrieval(KeyValueStore store, long nowMs) {
        List<String> out = new ArrayList<>();
        if (store == null) return out;
        try {
            JSONArray log = new JSONArray(store.get(LearnRetrieval.LOG_KEY, "[]"));
            for (int i = 0; i < log.length(); i++) {
                JSONObject e = log.optJSONObject(i);
                if (e == null) continue;
                long at = e.optLong("at", 0);
                if (at <= 0 || at > nowMs || at <= nowMs - WINDOW_MS) continue;
                String id = e.optString("lessonId");
                if (!id.isEmpty() && !out.contains(id)) out.add(id);
            }
        } catch (Exception ignored) {
            return out;
        }
        return out;
    }

    /** True when the lesson's recent retrieval accuracy is below half over at least MIN_QUESTIONS questions. */
    static boolean isStale(KeyValueStore store, String lessonId, long nowMs) {
        int[] acc = retrievalAccuracy(store, lessonId, nowMs);
        return acc[1] >= MIN_QUESTIONS && acc[0] < STALE_BELOW * acc[1];
    }

    /** Lessons (from the given universe) flagged stale by recent retrieval. */
    static List<String> staleMasteryIds(KeyValueStore store, List<String> lessonIds, long nowMs) {
        List<String> out = new ArrayList<>();
        if (lessonIds == null) return out;
        for (String id : lessonIds) if (isStale(store, id, nowMs)) out.add(id);
        return out;
    }

    /** First-attempt "strong" rate in the Decision Trainer: {strong, total} over the earliest attempt per scenario. */
    static int[] firstAttemptStrongRate(KeyValueStore store) {
        int strong = 0, total = 0;
        if (store == null) return new int[]{0, 0};
        try {
            JSONArray attempts = new JSONObject(store.get(DecisionEngine.KEY, "{}")).optJSONArray("attempts");
            if (attempts == null) return new int[]{0, 0};
            Map<String, JSONObject> earliest = new LinkedHashMap<>();
            for (int i = 0; i < attempts.length(); i++) {
                JSONObject a = attempts.optJSONObject(i);
                if (a == null) continue;
                String id = a.optString("scenarioId");
                if (id.isEmpty()) continue;
                JSONObject prev = earliest.get(id);
                if (prev == null || a.optLong("at", 0) < prev.optLong("at", 0)) earliest.put(id, a);
            }
            for (JSONObject a : earliest.values()) {
                total++;
                if ("strong".equals(a.optString("verdict"))) strong++;
            }
        } catch (Exception ignored) {
            return new int[]{0, 0};
        }
        return new int[]{strong, total};
    }

    /** Transfer passes: {lessons with a stored transfer pass, lessons with a stored transfer assessment}. */
    static int[] transferPasses(KeyValueStore store, List<String> lessonIds) {
        int passed = 0, assessed = 0;
        if (store == null || lessonIds == null) return new int[]{0, 0};
        for (String id : lessonIds) {
            if (store.getInt("transfer.rubric." + id, -1) >= 0) {
                assessed++;
                if (store.getInt("transfer." + id, 0) > 0) passed++;
            }
        }
        return new int[]{passed, assessed};
    }
}
