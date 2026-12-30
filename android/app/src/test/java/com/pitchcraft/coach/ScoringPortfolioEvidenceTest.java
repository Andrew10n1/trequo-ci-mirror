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
import java.util.Map;

/**
 * Scoring lane (#13): the portfolio is judged evidence first — improving decisions,
 * first-attempt strong decisions, covered Game Lab scenarios, self-marked reviews —
 * with counts as a secondary activity line.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScoringPortfolioEvidenceTest {

    private static final long NOW = 1_700_000_000_000L;
    private static final long DAY = 86_400_000L;

    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject attempt(String id, String verdict, long at) throws Exception {
        return new JSONObject().put("scenarioId", id).put("optionId", "o1")
                .put("verdict", verdict).put("cueReading", "complete").put("at", at);
    }

    @Test public void judgedEvidenceCountsWhatTheRecordsShow() throws Exception {
        MapKv kv = new MapKv();
        JSONArray attempts = new JSONArray()
                .put(attempt("s1", "risky", NOW - 3 * DAY))
                .put(attempt("s1", "strong", NOW - DAY))
                .put(attempt("s2", "strong", NOW - 3 * DAY));
        kv.put(DecisionEngine.KEY, new JSONObject().put("attempts", attempts).toString());
        kv.put(GameLabEngine.RESULTS_KEY, new JSONObject()
                .put("hp-buildup", new JSONObject().put("status", "covered"))
                .put("lead-80", new JSONObject().put("status", "exposed")).toString());
        JSONArray reviews = new JSONArray()
                .put(new JSONObject().put("id", "r1").put("selfMark",
                        new JSONObject().put("guideId", "ch1").put("checked", 3).put("total", 4)))
                .put(new JSONObject().put("id", "r2"));
        kv.put(MatchReviewEngine.KEY, new JSONObject().put("reviews", reviews).toString());
        PracticalPortfolio.Evidence ev = PracticalPortfolioStore.evidence(kv, Arrays.asList("l1"), 2, 1, 2);
        assertEquals(1, ev.improvingDecisions);
        assertEquals(1, ev.strongFirstAttempts);
        assertEquals(1, ev.coveredScenarios);
        assertEquals(1, ev.exposedScenarios);
        assertEquals(1, ev.selfMarkedReviews);
        assertEquals(2, ev.sessionPlans);
        assertEquals(2, ev.matchReviews);
        assertFalse(ev.isEmpty());
    }

    @Test public void emptyStoreIsEmpty() {
        MapKv kv = new MapKv();
        PracticalPortfolio.Evidence ev = PracticalPortfolioStore.evidence(kv, Arrays.asList("l1"), 0, 0, 0);
        assertTrue(ev.isEmpty());
        assertEquals(0, ev.judgedTotal());
    }
}
