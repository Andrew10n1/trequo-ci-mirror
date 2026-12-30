package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Audit item 3 (10 Dec 2026): "tested next time" — a prediction checked
 * against the next imported StatsBomb match. Written, not run: no compile /
 * test / device / CI is possible in this environment.
 *
 * Fixture matches are the 28-event StatsBombAnalysisTest fixture twice: the
 * source match (8658, 2018-07-15) and a later import of the same events
 * (8659, 2018-07-16). Counts below are counted from that fixture, not typed:
 * France 5 shots, 0.55 xG, 1 goal, 3 progressive passes, 2 pressing
 * triggers, 0 final-third ball wins.
 */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OutcomeCheckTest {

    static final class MapStore implements KeyValueStore {
        private final Map<String, String> map = new HashMap<>();

        @Override
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }

        @Override
        public void put(String key, String value) {
            map.put(key, value);
        }
    }

    private static StatsBombStore.Match match(long id, String date) {
        String json = StatsBombAnalysisTest.FIXTURE
                .replace("\"id\":8658", "\"id\":" + id)
                .replace("2018-07-15", date);
        StatsBombStore.Match m = StatsBombStore.parseMatch(json);
        assertNotNull(m);
        assertEquals(id, m.id);
        return m;
    }

    private static List<StatsBombStore.Match> both() {
        List<StatsBombStore.Match> matches = new ArrayList<>();
        matches.add(match(8658L, "2018-07-15"));
        matches.add(match(8659L, "2018-07-16"));
        return matches;
    }

    // ---- Record ----

    @Test
    public void recordNeedsATestablePrediction() {
        MapStore store = new MapStore();
        assertNull(OutcomeCheck.record(store, 1000L, "matchlab", "  ", "France",
                OutcomeCheck.Metric.SHOTS, 5, true, 0, 8658L));
        assertNull(OutcomeCheck.record(store, 1000L, "matchlab", "We shoot more", " ",
                OutcomeCheck.Metric.SHOTS, 5, true, 0, 8658L));
        assertNull(OutcomeCheck.record(store, 1000L, "matchlab", "We shoot more", "France",
                OutcomeCheck.Metric.SHOTS, Double.NaN, true, 0, 8658L));
        OutcomeCheck.Check c = OutcomeCheck.record(store, 1000L, "matchlab",
                "We shoot more", "France", OutcomeCheck.Metric.SHOTS, 5, true, 0, 8658L);
        assertNotNull(c);
        assertEquals(OutcomeCheck.Status.PENDING, c.status);
        assertEquals(1, OutcomeCheck.all(store).size());
        assertEquals(1, OutcomeCheck.pending(store).size());
    }

    // ---- Metrics are counted from the fixture ----

    @Test
    public void metricsAreCountedFromRealEvents() {
        List<StatsBombStore.Event> events = both().get(0).events;
        assertEquals(5.0, OutcomeCheck.observe(OutcomeCheck.Metric.SHOTS, events, "France"), 0.001);
        assertEquals(0.55, OutcomeCheck.observe(OutcomeCheck.Metric.TEAM_XG, events, "France"), 0.001);
        assertEquals(1.0, OutcomeCheck.observe(OutcomeCheck.Metric.GOALS, events, "France"), 0.001);
        assertEquals(3.0, OutcomeCheck.observe(OutcomeCheck.Metric.PROGRESSIVE_PASSES, events, "France"), 0.001);
        assertEquals(2.0, OutcomeCheck.observe(OutcomeCheck.Metric.PRESSING_TRIGGERS, events, "France"), 0.001);
        assertEquals(0.0, OutcomeCheck.observe(OutcomeCheck.Metric.FINAL_THIRD_WINS, events, "France"), 0.001);
        // xT cannot be fitted on 28 events: uncheckable, never a made-up number.
        assertNull(OutcomeCheck.observe(OutcomeCheck.Metric.XT_TOTAL, events, "France"));
        assertNull(OutcomeCheck.observe(null, events, "France"));
        assertNull(OutcomeCheck.observe(OutcomeCheck.Metric.SHOTS, null, "France"));
    }

    // ---- Check ----

    @Test
    public void noLaterMatchStaysPending() {
        MapStore store = new MapStore();
        OutcomeCheck.record(store, 1000L, "matchlab", "We shoot more", "France",
                OutcomeCheck.Metric.SHOTS, 5, true, 0, 8658L);
        List<StatsBombStore.Match> onlySource = new ArrayList<>();
        onlySource.add(match(8658L, "2018-07-15"));
        assertTrue(OutcomeCheck.checkAll(store, onlySource, 2000L).isEmpty());
        assertEquals(OutcomeCheck.Status.PENDING, OutcomeCheck.all(store).get(0).status);
    }

    @Test
    public void laterMatchConfirmsOrRefutes() {
        MapStore store = new MapStore();
        OutcomeCheck.record(store, 1000L, "matchlab", "We shoot at least 5 times", "France",
                OutcomeCheck.Metric.SHOTS, 5, true, 0, 8658L);
        OutcomeCheck.record(store, 1001L, "matchlab", "We win the ball high 10 times", "France",
                OutcomeCheck.Metric.FINAL_THIRD_WINS, 10, true, 0, 8658L);
        OutcomeCheck.record(store, 1002L, "matchlab", "We keep xG under 0.5", "France",
                OutcomeCheck.Metric.TEAM_XG, 0.5, false, 0, 8658L);
        List<OutcomeCheck.Check> changed = OutcomeCheck.checkAll(store, both(), 2000L);
        assertEquals(3, changed.size());
        // 5 shots happened: confirmed. 0 final-third wins: refuted. 0.55 xG is not <= 0.5: refuted.
        assertEquals(OutcomeCheck.Status.CONFIRMED, changed.get(0).status);
        assertEquals(5.0, changed.get(0).observed, 0.001);
        assertEquals(8659L, changed.get(0).checkedMatchId);
        assertEquals(OutcomeCheck.Status.REFUTED, changed.get(1).status);
        assertEquals(0.0, changed.get(1).observed, 0.001);
        assertEquals(OutcomeCheck.Status.REFUTED, changed.get(2).status);
        assertEquals(0.55, changed.get(2).observed, 0.001);
        // Checking again changes nothing: judged checks are final.
        assertTrue(OutcomeCheck.checkAll(store, both(), 3000L).isEmpty());
        // Lines say what happened.
        assertTrue(OutcomeCheck.line(changed.get(0)).contains("Confirmed: 5 happened."));
        assertTrue(OutcomeCheck.line(changed.get(1)).contains("Did not happen: 0."));
    }

    @Test
    public void namedMatchIsTheOnlyJudge() {
        MapStore store = new MapStore();
        OutcomeCheck.record(store, 1000L, "matchlab", "We shoot", "France",
                OutcomeCheck.Metric.SHOTS, 5, true, 8659L, 8658L);
        List<OutcomeCheck.Check> changed = OutcomeCheck.checkAll(store, both(), 2000L);
        assertEquals(1, changed.size());
        assertEquals(8659L, changed.get(0).checkedMatchId);
    }

    @Test
    public void xtCheckIsUncheckableOnThinData() {
        MapStore store = new MapStore();
        OutcomeCheck.record(store, 1000L, "matchlab", "We create xT", "France",
                OutcomeCheck.Metric.XT_TOTAL, 1.0, true, 0, 8658L);
        List<OutcomeCheck.Check> changed = OutcomeCheck.checkAll(store, both(), 2000L);
        assertEquals(1, changed.size());
        assertEquals(OutcomeCheck.Status.UNCHECKABLE, changed.get(0).status);
        assertTrue(changed.get(0).note.contains("too few"));
        assertTrue(OutcomeCheck.line(changed.get(0)).contains("Could not be checked"));
    }

    @Test
    public void corruptStoreReadsAsNoChecks() {
        MapStore store = new MapStore();
        store.put(OutcomeCheck.KEY, "{not json");
        assertTrue(OutcomeCheck.all(store).isEmpty());
        // One bad record does not hide the good ones.
        store.put(OutcomeCheck.KEY,
                "{\"v\":1,\"checks\":[{\"metric\":\"NOPE\"},"
                        + "{\"id\":\"oc-1\",\"createdAtMs\":1000,\"source\":\"matchlab\","
                        + "\"title\":\"We shoot\",\"team\":\"France\",\"metric\":\"SHOTS\","
                        + "\"threshold\":5,\"atLeast\":true,\"checkMatchId\":0,"
                        + "\"sourceMatchId\":8658,\"status\":\"PENDING\"}]}");
        assertEquals(1, OutcomeCheck.all(store).size());
        assertEquals("We shoot", OutcomeCheck.all(store).get(0).title);
    }
}
