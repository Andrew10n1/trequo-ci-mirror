package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** DecisionEngine.attemptsSince: the daily debrief's read of today's attempts.
    Engine + org.json; runs under Robolectric like the other DecisionEngine tests so
    JSONObject resolves to the real implementation, not the android.jar stub. */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE)
public class DecisionEngineAttemptsTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static DecisionEngine engine(KeyValueStore store) throws Exception {
        JSONObject scenario = new JSONObject();
        scenario.put("id", "s1");
        scenario.put("title", "Pressing auslösen");
        scenario.put("setup", "Der Gegner spielt hinten raus.");
        JSONArray options = new JSONArray();
        options.put(new JSONObject().put("id", "o1").put("t", "Pressen").put("v", "strong")
                .put("why", "Der Passweg ist zu").put("cost", "Raum hinter der Kette"));
        options.put(new JSONObject().put("id", "o2").put("t", "Abwarten").put("v", "defensible")
                .put("why", "Sicherer").put("cost", "Kein Ballgewinn"));
        scenario.put("options", options);
        JSONArray cues = new JSONArray();
        cues.put(new JSONObject().put("id", "c1").put("t", "Auslöser erkannt").put("key", true));
        scenario.put("cues", cues);
        scenario.put("sources", new JSONArray());
        JSONArray scenarios = new JSONArray();
        scenarios.put(scenario);
        return new DecisionEngine(scenarios, store);
    }

    @Test
    public void attemptsSinceReturnsOnlyAttemptsFromThenOn() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine engine = engine(store);
        long t1 = 1700000000000L;
        long t2 = t1 + 60_000L;
        engine.record("s1", "o1", java.util.Arrays.asList("c1"),
                "Wir pressen, weil der Auslöser da ist — aber wenn es scheitert, ist Raum dahinter.", t1);
        engine.record("s1", "o2", java.util.Arrays.asList("c1"),
                "Wir warten ab, weil der Passweg zu ist — aber der Ballgewinn bleibt aus.", t2);

        List<JSONObject> all = engine.attemptsSince(0);
        assertEquals(2, all.size());
        List<JSONObject> sinceT2 = engine.attemptsSince(t2);
        assertEquals(1, sinceT2.size());
        assertEquals("o2", sinceT2.get(0).optString("optionId"));
        assertTrue(engine.attemptsSince(t2 + 1).isEmpty());
    }

    @Test
    public void attemptsSinceIsEmptyWithoutAttempts() throws Exception {
        DecisionEngine engine = engine(new MapStore());
        assertTrue(engine.attemptsSince(0).isEmpty());
    }

    @Test
    public void attemptsSinceSurvivesReload() throws Exception {
        MapStore store = new MapStore();
        DecisionEngine first = engine(store);
        long t = 1700000000000L;
        first.record("s1", "o1", java.util.Arrays.asList("c1"),
                "Wir pressen, weil der Auslöser da ist — aber wenn es scheitert, ist Raum dahinter.", t);
        DecisionEngine reloaded = engine(store);
        List<JSONObject> found = reloaded.attemptsSince(t);
        assertEquals(1, found.size());
        assertEquals("strong", found.get(0).optString("verdict"));
    }
}
