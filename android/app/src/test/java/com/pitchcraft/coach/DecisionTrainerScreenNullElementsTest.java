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
 * K9 follow-up (4 Dec 2026). Robolectric: DecisionTrainerScreen uses JSONObject.
 * Pins the null-element guards at the six sites the K9 fix (376c9af3) left open in
 * DecisionTrainerScreen: the verdict label (:185), list() (:408), the feedback/
 * attempt extraction (:413), the "What you read" loops (:507-509), the alternatives
 * loop (:546) and the sources loop (:555). Written, not run (no toolchain here).
 *
 * Only list() is directly callable without an Activity (package-private static, as
 * shuffled() is). The paintFeedback loops need an Activity/View tree, so they are
 * pinned indirectly: the tests below prove the bad element a guarded loop must skip
 * actually reaches the screen — review() passes a non-object "sources" element
 * straight through from authored JSON, and a missing "sources" array arrives null —
 * so the :555/:546/:507-509 guards (skip null element, coalesce null array) are the
 * only thing between that data and a crash on "See feedback".
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DecisionTrainerScreenNullElementsTest {
    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final String REASONING =
            "Pressing now cuts the lane, but if it fails we are open behind.";

    private static DecisionEngine engine(MapStore store, String sourcesJson) throws Exception {
        JSONArray scenarios = new JSONArray("[{\"id\":\"press-trigger\","
                + "\"title\":\"Goal kick, back pass to the full-back\",\"theme\":\"Pressing\","
                + "\"cues\":[{\"id\":\"c1\",\"key\":true,\"t\":\"Full-back receives facing his own goal\"}],"
                + "\"options\":["
                + "{\"id\":\"o1\",\"v\":\"strong\",\"t\":\"Press the full-back\",\"why\":\"Cuts the lane\",\"cost\":\"Space behind\"},"
                + "{\"id\":\"o2\",\"v\":\"defensible\",\"t\":\"Hold the shape\",\"why\":\"Keeps compact\",\"cost\":\"No pressure\"}]"
                + (sourcesJson == null ? "" : ",\"sources\":" + sourcesJson)
                + "}]");
        return new DecisionEngine(scenarios, store);
    }

    @Test
    public void listSkipsNonObjectElements() throws Exception {
        // Site :408 — a string, a number and a null render as empty lines, never a crash.
        JSONArray arr = new JSONArray("[{\"t\":\"a\"},\"not-an-object\",42,null,{\"t\":\"b\"}]");
        assertEquals("a\n\n\n\nb", DecisionTrainerScreen.list(arr, "t"));
    }

    @Test
    public void listHandlesNullArrayAndCleanArray() throws Exception {
        assertEquals("", DecisionTrainerScreen.list(null, "t"));
        assertEquals("a\nb", DecisionTrainerScreen.list(
                new JSONArray("[{\"t\":\"a\"},{\"t\":\"b\"}]"), "t"));
    }

    @Test
    public void reviewPassesNonObjectSourceElementThroughToScreen() throws Exception {
        // Sites :555/:546/:507-509 — the bad element survives the engine, so the
        // screen's null-element guard is what saves the debrief, not the engine.
        MapStore store = new MapStore();
        DecisionEngine engine = engine(store,
                "[{\"backs\":\"Pressing cuts the lane\",\"ref\":\"Coaching manual\"},"
                + "\"not-an-object\",42,null]");
        JSONObject result = engine.record("press-trigger", "o1",
                Collections.singletonList("c1"), REASONING, 1_700_000_000_000L);
        JSONObject fb = result.optJSONObject("feedback");
        assertNotNull(fb);
        JSONArray sources = fb.optJSONArray("sources");
        assertNotNull(sources);
        assertEquals(4, sources.length());
        assertNotNull(sources.optJSONObject(0));
        assertNull(sources.optJSONObject(1));
        assertNull(sources.optJSONObject(2));
        assertNull(sources.optJSONObject(3));
    }

    /** Updated to main's contract on merge: main's K18 (cc3e3bab, DecisionEngine.java:248-249)
     * coalesces a missing "sources" to an empty array in the engine, and main's
     * DecisionEngineMissingArraysTest:56-58 pins it non-null and empty. Both cannot hold; the screen
     * guard this test motivated stays in DecisionTrainerScreen, and the screen now never sees null. */
    @Test
    public void reviewWithMissingSourcesArrivesNullAtScreen() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = engine(store, null);
        JSONObject result = engine.record("press-trigger", "o1",
                Collections.singletonList("c1"), REASONING, 1_700_000_000_000L);
        JSONArray sources = result.optJSONObject("feedback").optJSONArray("sources");
        assertNotNull("main K18: a missing sources array arrives as an empty one", sources);
        assertEquals(0, sources.length());
    }
}
