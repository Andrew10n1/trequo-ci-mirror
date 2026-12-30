package com.pitchcraft.coach;

/* K18 (2026-12-04) + F8 scope extension: a scenario that omits cues/options/sources
   entirely, and a non-object element in the scenarios array, must never NPE.
   Before the fix, review() dereferenced s.optJSONArray("cues"/"options") and stored
   a null "sources" that DecisionTrainerScreen then called .length() on; queue(),
   struggles() and triedCount() dereferenced scenarios.optJSONObject(i) without a
   null check. Written, not run here (no Java/Android toolchain on this VM). */

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

// Robolectric: these tests touch org.json, which is only a stub on the plain JVM —
// without the runner every test errors before its first assertion (2026-12-04).
@RunWith(RobolectricTestRunner.class)
public class DecisionEngineMissingArraysTest {
    static final class MapKv implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject scenarioWithOptionOnly() throws Exception {
        JSONObject s = new JSONObject();
        s.put("id", "s1");
        s.put("title", "Press or drop");
        s.put("setup", "Opponent builds from the back.");
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o1").put("t", "Press high").put("v", "strong")
                .put("why", "Forces a long ball.").put("cost", "Space behind."));
        s.put("options", options);
        return s;
    }

    private static JSONArray scenarios(Object... items) {
        JSONArray a = new JSONArray();
        for (Object o : items) a.put(o);
        return a;
    }

    @Test public void reviewWithOptionButNoCuesOrSources() throws Exception {
        DecisionEngine e = new DecisionEngine(scenarios(scenarioWithOptionOnly()), new MapKv());
        JSONObject fb = e.review("s1", "o1", null, "We press high because the risk is worth it here: the long ball gives us the second ball");
        assertEquals("strong", fb.optString("verdict"));
        assertEquals("complete", fb.optString("cueReading"));
        assertNotNull("sources must be an array, never null (the feedback screen calls length() on it)",
                fb.optJSONArray("sources"));
        assertEquals(0, fb.optJSONArray("sources").length());
        assertEquals(0, fb.optJSONArray("noticed").length());
        assertEquals(0, fb.optJSONArray("missed").length());
    }

    @Test public void reviewWithNoOptionsArrayThrowsUnknownOptionNotNpe() throws Exception {
        JSONObject bare = new JSONObject().put("id", "s1").put("title", "No options");
        DecisionEngine e = new DecisionEngine(scenarios(bare), new MapKv());
        try {
            e.review("s1", "o1", null, "We press high because the risk is worth it here");
            fail("review with no options array must throw Unknown option");
        } catch (IllegalArgumentException expected) {
            assertEquals("Unknown option", expected.getMessage());
        }
    }

    @Test public void nullScenariosArrayIsAnEmptyTrainer() {
        DecisionEngine e = new DecisionEngine(null, new MapKv());
        assertEquals(0, e.scenarios().length());
        assertTrue(e.queue(0L).isEmpty());
        assertEquals(0, e.triedCount());
    }

    @Test public void queueStrugglesTriedCountSkipNonObjectElements() throws Exception {
        DecisionEngine e = new DecisionEngine(
                scenarios("not-an-object", 42, scenarioWithOptionOnly()), new MapKv());
        assertEquals(Collections.singletonList("s1"), e.queue(0L));
        assertTrue(e.struggles().isEmpty());
        assertEquals(0, e.triedCount());
        assertFalse(e.hasAttempts());
    }

    @Test public void coachSummaryWithUnknownOptionIdDoesNotNpe() throws Exception {
        MapKv store = new MapKv();
        // Seed a stored attempt whose option is no longer in the scenario's options.
        JSONObject attempt = new JSONObject()
                .put("id", "dt-1").put("scenarioId", "s1").put("optionId", "gone")
                .put("reasoning", "We chose to press high and committed to it")
                .put("verdict", "strong").put("cueReading", "complete")
                .put("at", 1L).put("due", 0L).put("box", 0);
        store.put(DecisionEngine.KEY, new JSONObject()
                .put("attempts", new JSONArray().put(attempt)).toString());
        DecisionEngine e = new DecisionEngine(scenarios(scenarioWithOptionOnly()), store);
        String summary = e.coachSummary("s1");
        assertTrue(summary.contains("Press or drop"));
        assertTrue("the missing choice is named, not a crash",
                summary.contains("(option no longer in this scenario)"));
    }

    @Test public void recordWithMissingCuesStillPersists() throws Exception {
        DecisionEngine e = new DecisionEngine(scenarios(scenarioWithOptionOnly()), new MapKv());
        JSONObject out = e.record("s1", "o1", Arrays.asList("no-such-cue"),
                "We press high because the risk is worth it here: the long ball gives us the second ball", 1000L);
        assertEquals("strong", out.optJSONObject("feedback").optString("verdict"));
        assertEquals(1, e.triedCount());
    }
}
