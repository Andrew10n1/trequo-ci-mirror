package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scoring lane (#15): skill-gain metrics are measured from stored data — retrieval
 * accuracy over the last 14 days, first-attempt strong rate, transfer passes — and a
 * lesson whose recent retrieval falls below half over >= 3 questions is flagged stale.
 * The flag never rewrites mastery.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScoringSkillGainTest {

    private static final long NOW = 1_700_000_000_000L;
    private static final long DAY = 86_400_000L;

    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
        public int getInt(String k, int f) {
            String v = m.get(k);
            if (v == null) return f;
            try { return Integer.parseInt(v.trim()); } catch (Exception e) { return f; }
        }
    }

    private static void logRetrieval(MapKv kv, String lessonId, boolean correct, long at) throws Exception {
        JSONArray log = new JSONArray(kv.get(LearnRetrieval.LOG_KEY, "[]"));
        JSONObject e = new JSONObject();
        e.put("lessonId", lessonId);
        e.put("q", 0);
        e.put("correct", correct);
        e.put("at", at);
        log.put(e);
        kv.put(LearnRetrieval.LOG_KEY, log.toString());
    }

    private static void putAttempts(MapKv kv, JSONObject... attempts) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject x : attempts) a.put(x);
        kv.put(DecisionEngine.KEY, new JSONObject().put("attempts", a).toString());
    }

    private static JSONObject attempt(String id, String verdict, long at) throws Exception {
        return new JSONObject().put("scenarioId", id).put("optionId", "o1")
                .put("verdict", verdict).put("cueReading", "complete").put("at", at);
    }

    @Test public void retrievalAccuracyUsesOnlyTheLastFourteenDays() throws Exception {
        MapKv kv = new MapKv();
        logRetrieval(kv, "l1", true, NOW - 20 * DAY); // outside the window: ignored
        logRetrieval(kv, "l1", true, NOW - DAY);
        logRetrieval(kv, "l1", false, NOW - 2 * DAY);
        logRetrieval(kv, "l2", true, NOW - DAY);
        assertEquals(1, SkillGainMetrics.retrievalAccuracy(kv, "l1", NOW)[0]);
        assertEquals(2, SkillGainMetrics.retrievalAccuracy(kv, "l1", NOW)[1]);
        assertEquals(0, SkillGainMetrics.retrievalAccuracy(kv, "unknown", NOW)[1]);
        List<String> ids = SkillGainMetrics.lessonIdsWithRetrieval(kv, NOW);
        assertEquals(Arrays.asList("l1", "l2"), ids);
    }

    @Test public void staleNeedsThreeQuestionsBelowHalf() throws Exception {
        MapKv kv = new MapKv();
        logRetrieval(kv, "l1", true, NOW - DAY);
        logRetrieval(kv, "l1", false, NOW - DAY);
        logRetrieval(kv, "l1", false, NOW - DAY);
        assertTrue(SkillGainMetrics.isStale(kv, "l1", NOW));
        assertEquals(Arrays.asList("l1"), SkillGainMetrics.staleMasteryIds(kv, Arrays.asList("l1", "l2"), NOW));
        MapKv kv2 = new MapKv();
        logRetrieval(kv2, "l1", true, NOW - DAY);
        logRetrieval(kv2, "l1", false, NOW - DAY);
        assertFalse("two questions are noise, not signal", SkillGainMetrics.isStale(kv2, "l1", NOW));
        MapKv kv3 = new MapKv();
        logRetrieval(kv3, "l1", true, NOW - DAY);
        logRetrieval(kv3, "l1", true, NOW - DAY);
        logRetrieval(kv3, "l1", false, NOW - DAY);
        assertFalse("two of three correct is not stale", SkillGainMetrics.isStale(kv3, "l1", NOW));
    }

    @Test public void firstAttemptStrongRateUsesTheEarliestAttempt() throws Exception {
        MapKv kv = new MapKv();
        putAttempts(kv,
                attempt("s1", "strong", NOW - 3 * DAY),
                attempt("s1", "risky", NOW - DAY),
                attempt("s2", "risky", NOW - 3 * DAY),
                attempt("s2", "strong", NOW - DAY));
        int[] rate = SkillGainMetrics.firstAttemptStrongRate(kv);
        assertEquals(1, rate[0]);
        assertEquals(2, rate[1]);
    }

    @Test public void transferPassesCountAssessedLessons() {
        MapKv kv = new MapKv();
        kv.put("transfer.rubric.l1", "8");
        kv.put("transfer.l1", "1");
        kv.put("transfer.rubric.l2", "6");
        kv.put("transfer.l2", "0");
        int[] passes = SkillGainMetrics.transferPasses(kv, Arrays.asList("l1", "l2", "l3"));
        assertEquals(1, passes[0]);
        assertEquals(2, passes[1]);
    }
}
