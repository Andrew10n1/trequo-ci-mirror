package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GameLab result persistence (audit P1 #8, 5 Dec 2026). Runs under Robolectric,
 * not plain JUnit: this class and the production code call org.json, and under
 * plain JUnit the unit-test classpath serves android.jar's org.json stubs, so
 * every JSONObject/JSONArray call throws RuntimeException("Stub!") — all 11
 * tests failed exactly that way in CI run #366. The runner swaps in the real
 * org.json (android-all), the same pattern as every other org.json test in
 * the repo (see AGENTS.md: a test class touching org.json needs the runner
 * plus @Config(sdk = 34)).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GameLabResultsTest {

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> map = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { map.put(key, value); }
    }

    private static GameLabEngine.Model emptyModel() {
        return new GameLabEngine.Model();
    }

    private static GameLabEngine.Result run(String scenarioId, GameLabEngine.Model m) {
        for (GameLabEngine.Scenario s : GameLabEngine.SCENARIOS) {
            if (s.id.equals(scenarioId)) return GameLabEngine.run(m, s);
        }
        throw new IllegalArgumentException("unknown scenario " + scenarioId);
    }

    @Test public void stressTestRunIsPersistedAndReadable() {
        MapStore store = new MapStore();
        GameLabEngine.Result r = run("hp-buildup", emptyModel());
        assertEquals("exposed", r.status);
        GameLabResults.recordStressTest(store, r, 1000L);
        JSONObject latest = GameLabResults.latestFor(store, "hp-buildup");
        assertNotNull(latest);
        assertEquals("hp-buildup", latest.optString("scenarioId"));
        assertEquals("exposed", latest.optString("status"));
        assertEquals(1000L, latest.optLong("at"));
        assertEquals(r.open.size(), latest.optJSONArray("open").length());
        assertTrue(latest.optJSONArray("open").length() > 0);
        assertEquals(1, GameLabResults.read(store).length());
    }

    @Test public void coveredRunIsStoredAndNotExposed() {
        MapStore store = new MapStore();
        GameLabEngine.Model m = emptyModel();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("buildUp", "keeperHolds", "longBall");
        m.roles.get("buildUp").put(0, "sweeperKeeper");
        GameLabEngine.Result r = run("hp-buildup", m);
        assertEquals("covered", r.status);
        GameLabResults.recordStressTest(store, r, 2000L);
        JSONObject agg = GameLabResults.aggregate(store);
        assertEquals(0, agg.optJSONArray("exposed").length());
        assertEquals(0, agg.optJSONArray("partial").length());
        assertEquals("covered", agg.optJSONObject("scenarios").optJSONObject("hp-buildup").optString("status"));
        assertEquals(1, agg.optJSONObject("scenarios").optJSONObject("hp-buildup").optInt("runs"));
    }

    @Test public void latestRunWinsAndRunsAreCounted() {
        MapStore store = new MapStore();
        GameLabResults.recordStressTest(store, run("lb-patience", emptyModel()), 1000L);
        GameLabEngine.Model m = emptyModel();
        m.add("attack", "wideReceiver", "switchPlay");
        m.roles.get("attack").put(1, "widePlayer");
        GameLabResults.recordStressTest(store, run("lb-patience", m), 2000L);
        assertEquals(2, GameLabResults.read(store).length());
        JSONObject latest = GameLabResults.latestFor(store, "lb-patience");
        assertEquals(2000L, latest.optLong("at"));
        JSONObject agg = GameLabResults.aggregate(store);
        assertEquals(2, agg.optJSONObject("scenarios").optJSONObject("lb-patience").optInt("runs"));
        assertEquals(latest.optString("status"),
                agg.optJSONObject("scenarios").optJSONObject("lb-patience").optString("status"));
    }

    @Test public void aggregateListsExposedAndPartialSeparately() {
        MapStore store = new MapStore();
        GameLabResults.recordStressTest(store, run("hp-buildup", emptyModel()), 1000L); // exposed
        GameLabEngine.Model m = emptyModel();
        m.add("defend", "backPass", "press");
        GameLabResults.recordStressTest(store, run("pos-press", m), 2000L); // partial or exposed
        JSONObject agg = GameLabResults.aggregate(store);
        JSONArray exposed = agg.optJSONArray("exposed");
        JSONArray partial = agg.optJSONArray("partial");
        List<String> all = new ArrayList<>();
        for (int i = 0; i < exposed.length(); i++) all.add(exposed.optString(i));
        for (int i = 0; i < partial.length(); i++) all.add(partial.optString(i));
        assertTrue(all.contains("hp-buildup"));
        assertTrue(all.contains("pos-press"));
        assertFalse(exposed.length() == 0 && partial.length() == 0);
        // No scenario appears in both lists.
        for (int i = 0; i < exposed.length(); i++) {
            assertFalse(partial.toString().contains("\"" + exposed.optString(i) + "\""));
        }
    }

    @Test public void naStatusIsRecordedButNotListedAsExposedOrPartial() {
        MapStore store = new MapStore();
        GameLabEngine.Result r = run("late-game", emptyModel()); // no press: does not apply
        assertEquals("na", r.status);
        GameLabResults.recordStressTest(store, r, 3000L);
        JSONObject agg = GameLabResults.aggregate(store);
        assertEquals("na", agg.optJSONObject("scenarios").optJSONObject("late-game").optString("status"));
        assertEquals(0, agg.optJSONArray("exposed").length());
        assertEquals(0, agg.optJSONArray("partial").length());
    }

    @Test public void sparringRecordedOnceUntilFlagsChange() {
        MapStore store = new MapStore();
        List<String[]> flags = Arrays.asList(
                new String[]{"high", "Pressing with no declared cover", "why", "try"},
                new String[]{"med", "Press has no opponent cue", "why", "try"});
        GameLabResults.recordSparringIfChanged(store, flags, 0, 1000L);
        assertEquals(1, GameLabResults.read(store).length());
        GameLabResults.recordSparringIfChanged(store, flags, 0, 2000L);
        assertEquals("unchanged flags must not append", 1, GameLabResults.read(store).length());
        List<String[]> changed = Arrays.<String[]>asList(new String[]{"high", "Pressing with no declared cover", "why", "try"});
        GameLabResults.recordSparringIfChanged(store, changed, 0, 3000L);
        assertEquals(2, GameLabResults.read(store).length());
        JSONObject sp = GameLabResults.latestSparring(store);
        assertEquals(3000L, sp.optLong("at"));
        assertEquals(0, sp.optInt("opp"));
        assertEquals(1, sp.optJSONArray("flags").length());
        JSONObject agg = GameLabResults.aggregate(store);
        assertTrue(agg.has("sparring"));
        assertEquals(1, agg.optJSONObject("sparring").optJSONArray("flags").length());
    }

    @Test public void sparringWithDifferentOpponentIsAChange() {
        MapStore store = new MapStore();
        List<String[]> flags = Arrays.<String[]>asList(new String[]{"med", "Empty core phases", "why", "try"});
        GameLabResults.recordSparringIfChanged(store, flags, 0, 1000L);
        GameLabResults.recordSparringIfChanged(store, flags, 2, 2000L);
        assertEquals(2, GameLabResults.read(store).length());
    }

    @Test public void corruptStoredLogReadsAsEmptyAndDoesNotThrow() {
        MapStore store = new MapStore();
        store.put(GameLabResults.KEY, "not json at all {{{");
        assertEquals(0, GameLabResults.read(store).length());
        assertNull(GameLabResults.latestFor(store, "hp-buildup"));
        assertNull(GameLabResults.latestSparring(store));
        JSONObject agg = GameLabResults.aggregate(store);
        assertEquals(0, agg.optJSONObject("scenarios").length());
        assertEquals(0, agg.optJSONArray("exposed").length());
        // Recording over a corrupt log recovers instead of failing.
        GameLabResults.recordStressTest(store, run("hp-buildup", emptyModel()), 1000L);
        assertEquals(1, GameLabResults.read(store).length());
    }

    @Test public void logIsCappedAtTwoHundredKeepingTheNewest() {
        MapStore store = new MapStore();
        for (int i = 0; i < 205; i++) {
            GameLabResults.recordStressTest(store, run("hp-buildup", emptyModel()), 1000L + i);
        }
        JSONArray all = GameLabResults.read(store);
        assertEquals(GameLabResults.LOG_LIMIT, all.length());
        assertEquals(1000L + 5, all.optJSONObject(0).optLong("at"));
        assertEquals(1000L + 204, all.optJSONObject(all.length() - 1).optLong("at"));
    }

    @Test public void nullInputsWriteNothingAndDoNotThrow() {
        MapStore store = new MapStore();
        GameLabResults.recordStressTest(null, run("hp-buildup", emptyModel()), 1000L);
        GameLabResults.recordStressTest(store, null, 1000L);
        GameLabResults.recordSparringIfChanged(store, null, 0, 1000L);
        GameLabResults.recordSparringIfChanged(null, new ArrayList<String[]>(), 0, 1000L);
        assertEquals(0, GameLabResults.read(store).length());
        assertEquals(0, GameLabResults.read(null).length());
        assertNull(GameLabResults.latestFor(store, null));
    }

    @Test public void emptyStoreAggregatesToEmpty() {
        MapStore store = new MapStore();
        JSONObject agg = GameLabResults.aggregate(store);
        assertEquals(0, agg.optJSONObject("scenarios").length());
        assertEquals(0, agg.optJSONArray("exposed").length());
        assertEquals(0, agg.optJSONArray("partial").length());
        assertFalse(agg.has("sparring"));
    }
}
