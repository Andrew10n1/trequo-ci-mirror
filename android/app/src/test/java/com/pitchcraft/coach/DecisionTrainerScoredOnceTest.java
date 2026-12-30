package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane E (3 Dec 2026). Robolectric: DecisionEngine uses JSONObject.
 * The scored-once rule: one record() call persists exactly one attempt with one verdict, and a
 * retry minutes later (same sitting) cannot climb the revisit ladder. Written, not run (no toolchain here).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DecisionTrainerScoredOnceTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static DecisionEngine engine(MapStore store) throws Exception {
        // Fixture updated to main's Rubric v2 contract (a2e38dbf, DecisionEngine.java:266-272 +
        // :344-346): a correct pick only climbs the box with reasoningScore >= 2, scored against the
        // scenario's authored reasoningKeywords — a scenario without the sets fails those checks. The
        // keywords below are words REASONING already uses; no assertion changed.
        JSONArray scenarios = new JSONArray("[{\"id\":\"press-trigger\","
                + "\"title\":\"Goal kick, back pass to the full-back\",\"theme\":\"Pressing\","
                + "\"reasoningKeywords\":{\"cue\":[\"lane\"],\"cost\":[\"open behind\"],"
                + "\"change\":[\"if\"],\"opponent\":[\"full-back\"]},"
                + "\"cues\":[{\"id\":\"c1\",\"key\":true,\"t\":\"Full-back receives facing his own goal\"}],"
                + "\"options\":["
                + "{\"id\":\"o1\",\"v\":\"strong\",\"t\":\"Press the full-back\",\"why\":\"Cuts the lane\",\"cost\":\"Space behind\"},"
                + "{\"id\":\"o2\",\"v\":\"defensible\",\"t\":\"Hold the shape\",\"why\":\"Keeps compact\",\"cost\":\"No pressure\"}]}]");
        return new DecisionEngine(scenarios, store);
    }

    private static final String REASONING =
            "Pressing now cuts the lane, but if it fails we are open behind.";

    @Test
    public void oneRecordIsOneAttemptWithOneVerdict() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = engine(store);
        JSONObject result = engine.record("press-trigger", "o1",
                Collections.singletonList("c1"), REASONING, 1_700_000_000_000L);
        assertEquals(1, engine.triedCount());
        assertEquals("strong", result.optJSONObject("attempt").optString("verdict"));
        assertEquals("Strong fit", result.optJSONObject("feedback").optString("verdictLabel"));
        assertEquals("o1", engine.last("press-trigger").optString("optionId"));
    }

    @Test
    public void sameSittingRetryDoesNotClimbTheBox() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = engine(store);
        long t0 = 1_700_000_000_000L;
        JSONObject first = engine.record("press-trigger", "o1",
                Collections.singletonList("c1"), REASONING, t0);
        assertEquals(1, first.optJSONObject("attempt").optInt("box"));
        JSONObject retry = engine.record("press-trigger", "o1",
                Collections.singletonList("c1"), REASONING, t0 + 60_000L);
        assertEquals(1, retry.optJSONObject("attempt").optInt("box"));
        assertEquals(1, engine.triedCount());
    }

    @Test
    public void reasoningShorterThanFifteenCharsIsRefused() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = engine(store);
        try {
            engine.record("press-trigger", "o1", Collections.singletonList("c1"), "Press now", 1_700_000_000_000L);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertEquals(0, engine.triedCount());
        }
    }

    @Test
    public void optionTagsDisambiguateRepeatedMoves() throws Exception {
        JSONObject press = new JSONObject().put("t", "Press the full-back now");
        JSONObject pressAgain = new JSONObject().put("t", "Press the centre-back instead");
        JSONObject hold = new JSONObject().put("t", "Hold the shape");
        java.util.List<JSONObject> options = java.util.Arrays.asList(press, pressAgain, hold);
        assertEquals("Press — Press the full-back", DecisionTrainerScreen.optionTag(press, options));
        assertEquals("Press — Press the centre-back", DecisionTrainerScreen.optionTag(pressAgain, options));
        assertEquals("Hold", DecisionTrainerScreen.optionTag(hold, options));
    }

    @Test
    public void shuffledSkipsNonObjectElements() throws Exception {
        // T4 (F8): a cue/option list with a string, a number and a null renders only the objects.
        JSONArray arr = new JSONArray("[{\"id\":\"a\"},\"not-an-object\",42,null,{\"id\":\"b\"}]");
        java.util.List<JSONObject> out = DecisionTrainerScreen.shuffled(arr, 7L);
        assertEquals(2, out.size());
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (JSONObject o : out) ids.add(o.optString("id"));
        assertTrue(ids.contains("a"));
        assertTrue(ids.contains("b"));
        assertTrue(DecisionTrainerScreen.shuffled(null, 1L).isEmpty());
    }
}
