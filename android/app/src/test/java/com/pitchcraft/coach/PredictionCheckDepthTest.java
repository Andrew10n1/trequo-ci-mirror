package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 — Data Depth (FEAT-15): the two new prediction-check types, the
 * string-typed store recording, and the >=10 signal rule.
 *
 * <p>Every number here was read off the bundled France v Croatia 2018 final
 * sample (match 8658, 78 events) as parsed by {@link StatsBombStore}: 23 shots
 * with provider xG, median shot xG 0.055 (the Lovren 47' Wayward shot), 11
 * shots over the median and 12 under or equal. The sample is a TRIMMED sample
 * (sample=true, totalEvents=2978), so NEXT_EVENT_TYPE must refuse it and
 * NEXT_SHOT_XG_OVER_UNDER must still work — shots are complete in the sample,
 * events are not.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PredictionCheckDepthTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    /** Candidate locations for the bundled sample, in the order tried. */
    static final String[] SAMPLE_PATHS = {
        "sample-france-croatia-2018-final.json",
        "src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
        "android/app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
        "harness-app/src/main/assets/statsbomb/sample-france-croatia-2018-final.json",
    };

    /** The bundled sample, parsed once with the real parser. Fails loudly when missing. */
    static List<StatsBombStore.Event> sampleEvents() throws Exception {
        File found = null;
        List<String> tried = new ArrayList<>();
        for (String p : SAMPLE_PATHS) {
            tried.add(p);
            File f = new File(p);
            if (f.isFile()) { found = f; break; }
        }
        if (found == null) {
            File dir = new File(System.getProperty("user.dir")).getAbsoluteFile();
            for (int up = 0; up < 6 && found == null; up++) {
                File f = new File(dir, SAMPLE_PATHS[0]);
                tried.add(f.getPath());
                if (f.isFile()) found = f;
                dir = dir.getParentFile();
                if (dir == null) break;
            }
        }
        assertNotNull("Bundled sample not found. Tried: " + tried, found);
        String json = new String(Files.readAllBytes(found.toPath()), StandardCharsets.UTF_8);
        StatsBombStore.Match m = StatsBombStore.parseMatch(json);
        assertNotNull("Bundled sample did not parse", m);
        assertEquals(8658L, m.id);
        return m.events;
    }

    /** The bundled sample match itself (for the full-stream gate). */
    static StatsBombStore.Match sampleMatch() throws Exception {
        File found = null;
        for (String p : SAMPLE_PATHS) {
            File f = new File(p);
            if (f.isFile()) { found = f; break; }
        }
        assertNotNull("Bundled sample not found", found);
        String json = new String(Files.readAllBytes(found.toPath()), StandardCharsets.UTF_8);
        return StatsBombStore.parseMatch(json);
    }

    @Test
    public void sampleIsNotAFullStream() throws Exception {
        StatsBombStore.Match m = sampleMatch();
        assertTrue(m.sample);
        assertEquals(2978, m.totalEvents);
        assertEquals(78, m.events.size());
        assertFalse(PredictionCheck.isFullStream(m));
        assertFalse(PredictionCheck.isFullStream(null));
        // A stub match holding its full count is a full stream.
        StatsBombStore.Match full = new StatsBombStore.Match();
        full.sample = false;
        full.totalEvents = 2;
        full.events.add(new StatsBombStore.Event());
        full.events.add(new StatsBombStore.Event());
        assertTrue(PredictionCheck.isFullStream(full));
        // Fewer stored events than the full count is not.
        full.events.remove(1);
        assertFalse(PredictionCheck.isFullStream(full));
    }

    @Test
    public void xgThresholdIsTheMedianShotXg() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        assertEquals(0.055352274, PredictionCheck.xgThreshold(events), 0.000000001);
        assertEquals(77, PredictionCheck.lastXgShotPosition(events));
        assertEquals(-1.0, PredictionCheck.xgThreshold(new ArrayList<>()), 0.0);
        assertEquals(-1.0, PredictionCheck.xgThreshold(null), 0.0);
        // A stream with no shot carrying xG has no line.
        List<StatsBombStore.Event> noXg = new ArrayList<>();
        StatsBombStore.Event shot = new StatsBombStore.Event();
        shot.type = "Shot";
        noXg.add(shot);
        assertEquals(-1.0, PredictionCheck.xgThreshold(noXg), 0.0);
        assertEquals(-1, PredictionCheck.nextXgShotPosition(noXg, 0));
    }

    @Test
    public void nextShotXgOverUnderResolvesFromTheRealStream() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        // The first 55 freeze points all share the same next shot: Vida 20',
        // xG 0.128, over the 0.055 median.
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 0));
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 54));
        // After the Vida shot: Perisic goal 0.084, still over.
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 55));
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 56));
        // After the Perisic goal: Griezmann penalty 0.783, over.
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 57));
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 58));
        // After the penalty: the next shot is a low-xG one, under.
        assertEquals("Under", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 62));
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 69));
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 72));
        assertEquals("Under", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 76));
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 77)); // no shot after the last
        assertTrue(PredictionCheck.isCorrect(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 0, "Over"));
        assertFalse(PredictionCheck.isCorrect(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 0, "Under"));
        // The three-argument resolve (no full-stream flag) answers the XG check
        // the same way: the median line does not depend on stream completeness.
        assertEquals("Over", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 0));
    }

    @Test
    public void xgFreezePointsAndBaseRates() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        List<Integer> points = PredictionCheck.freezePositions(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER);
        assertEquals(77, points.size());
        assertEquals(0, points.get(0).intValue());
        assertEquals(76, points.get(points.size() - 1).intValue());
        // 65 of 77 freeze points resolve Over, 12 Under: the two base rates sum to 1.
        assertEquals(65.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, "Over"), 0.0001);
        assertEquals(12.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, "Under"), 0.0001);
        assertEquals(Arrays.asList("Over", "Under"), PredictionCheck.values(events,
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER));
        assertTrue(PredictionCheck.values(new ArrayList<>(),
                PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER).isEmpty());
    }

    @Test
    public void nextEventTypeNeedsTheFullStream() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        // Without a full stream: no freeze points, no answers, no resolve.
        assertTrue(PredictionCheck.freezePositions(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE).isEmpty());
        assertTrue(PredictionCheck.freezePositions(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, false).isEmpty());
        assertTrue(PredictionCheck.values(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE).isEmpty());
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, 0));
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, 0, false));
        assertEquals(0.0, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, "Pass", false), 0.0);
        // With a full stream (the sample's own events, read as if complete):
        // every position before the last is a freeze point.
        assertEquals(77, PredictionCheck.freezePositions(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, true).size());
        assertEquals(Arrays.asList("Carry", "Pass", "Duel", "Clearance", "Ball Recovery", "Shot"),
                PredictionCheck.values(events, PredictionCheck.Type.NEXT_EVENT_TYPE, true));
        assertEquals("Carry", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, 0, true)); // Brozovic Carry at pos 1
        assertEquals("Shot", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, 54, true)); // Vida shot at pos 55
        assertEquals("", PredictionCheck.resolve(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, 77, true));
        // Base rates over the 77 freeze points sum to 1 across the six types.
        assertEquals(29.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, "Pass", true), 0.0001);
        assertEquals(23.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, "Shot", true), 0.0001);
        assertEquals(10.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, "Carry", true), 0.0001);
        assertEquals(5.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, "Duel", true), 0.0001);
        assertEquals(5.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, "Clearance", true), 0.0001);
        assertEquals(5.0 / 77, PredictionCheck.baseRate(events,
                PredictionCheck.Type.NEXT_EVENT_TYPE, "Ball Recovery", true), 0.0001);
    }

    @Test
    public void newQuestionsNameTheAskAndTheLine() throws Exception {
        List<StatsBombStore.Event> events = sampleEvents();
        double threshold = PredictionCheck.xgThreshold(events);
        String xg = PredictionCheck.question(PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER,
                events.get(54), "France", "Croatia", threshold);
        assertTrue(xg.contains("0.055"));
        assertTrue(xg.contains("next shot"));
        assertTrue(xg.contains("France"));
        assertFalse(xg.contains("1-0")); // never a sample-derived scoreline
        String xgNoLine = PredictionCheck.question(PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER,
                events.get(54), "France", "Croatia");
        assertTrue(xgNoLine.contains("median shot xG"));
        String ev = PredictionCheck.question(PredictionCheck.Type.NEXT_EVENT_TYPE,
                events.get(54), "France", "Croatia");
        assertTrue(ev.contains("what happens next"));
        assertTrue(PredictionCheck.scopeNote(PredictionCheck.Type.NEXT_EVENT_TYPE, false)
                .contains("full event stream"));
        assertTrue(PredictionCheck.scopeNote(PredictionCheck.Type.NEXT_EVENT_TYPE, true)
                .contains("full StatsBomb"));
        assertTrue(PredictionCheck.scopeNote(PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER)
                .contains("median"));
        assertTrue(PredictionCheck.scopeNote(PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER)
                .contains("statsbomb_xg"));
    }

    @Test
    public void storeRecordsNewTypesByName() {
        MapStore mapStore = new MapStore();
        PredictionCheckStore store = new PredictionCheckStore(mapStore);
        // Recorded by string name; counted and rated by both spellings.
        assertTrue(store.recordByName("NEXT_SHOT_XG_OVER_UNDER", 0, 8658, "Over", "Over", 1000));
        assertTrue(store.recordByName("NEXT_SHOT_XG_OVER_UNDER", 1, 8658, "Under", "Over", 2000));
        assertTrue(store.recordByName("NEXT_EVENT_TYPE", 0, 8658, "Pass", "Pass", 3000));
        assertEquals(3, store.count());
        assertEquals(2, store.countByName("NEXT_SHOT_XG_OVER_UNDER"));
        assertEquals(2, store.count(PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER));
        assertEquals(1, store.count(PredictionCheck.Type.NEXT_EVENT_TYPE));
        assertEquals(1.0 / 2, store.rollingRateByName("NEXT_SHOT_XG_OVER_UNDER", 0), 0.0001);
        assertEquals(1.0 / 2, store.rollingRate(PredictionCheck.Type.NEXT_SHOT_XG_OVER_UNDER, 0), 0.0001);
        assertEquals(1.0, store.rollingRateByName("NEXT_EVENT_TYPE", 0), 0.0);
        assertEquals(-1.0, store.rollingRateByName("NEXT_GOAL_TEAM", 0), 0.0);
        assertEquals(-1.0, store.rollingRateByName("", 0), 0.0);
        assertEquals(-1.0, store.rollingRateByName(null, 0), 0.0);
        assertEquals(0, store.countByName(""));
        assertEquals(0, store.countByName(null));
        assertFalse(store.recordByName("", 0, 8658, "Over", "Over", 4000));
        assertFalse(store.recordByName(null, 0, 8658, "Over", "Over", 4000));
        // A Type-recorded attempt is visible to the string count: one store.
        assertTrue(store.record(PredictionCheck.Type.NEXT_SHOT_TEAM, 0, 8658, "Croatia", "Croatia", 5000));
        assertEquals(1, store.countByName("NEXT_SHOT_TEAM"));
    }

    @Test
    public void signalNeedsTenPredictions() {
        assertEquals(PredictionCheckSignal.Verdict.NOT_ENOUGH_DATA,
                PredictionCheckSignal.verdict(9, 1.0, 0.5));
        assertEquals(PredictionCheckSignal.Verdict.NOT_ENOUGH_DATA,
                PredictionCheckSignal.verdict(0, -1.0, 0.5));
        assertEquals(PredictionCheckSignal.Verdict.NOT_ENOUGH_DATA,
                PredictionCheckSignal.verdict(10, -1.0, 0.5));
        assertEquals(PredictionCheckSignal.Verdict.ABOVE_BASE,
                PredictionCheckSignal.verdict(10, 0.9, 0.5));
        assertEquals(PredictionCheckSignal.Verdict.AT_BASE,
                PredictionCheckSignal.verdict(10, 0.5, 0.5));
        assertEquals(PredictionCheckSignal.Verdict.BELOW_BASE,
                PredictionCheckSignal.verdict(10, 0.2, 0.5));
        assertEquals(10, PredictionCheckSignal.MIN_ATTEMPTS_FOR_SIGNAL);
        assertFalse(PredictionCheckSignal.isSignal(PredictionCheckSignal.Verdict.NOT_ENOUGH_DATA));
        assertTrue(PredictionCheckSignal.isSignal(PredictionCheckSignal.Verdict.ABOVE_BASE));
        assertFalse(PredictionCheckSignal.isSignal(null));
        // The XG base rate on the sample is 65/77 Over: 9 of 10 right is above it.
        assertEquals(PredictionCheckSignal.Verdict.ABOVE_BASE,
                PredictionCheckSignal.verdict(10, 0.9, 65.0 / 77));
        assertEquals(PredictionCheckSignal.Verdict.BELOW_BASE,
                PredictionCheckSignal.verdict(10, 0.5, 65.0 / 77));
        String line = PredictionCheckSignal.line(PredictionCheckSignal.Verdict.NOT_ENOUGH_DATA,
                3, 1.0, 0.5);
        assertTrue(line.contains("3 of 10"));
        String above = PredictionCheckSignal.line(PredictionCheckSignal.Verdict.ABOVE_BASE,
                10, 0.9, 0.5);
        assertTrue(above.contains("90%"));
        assertTrue(above.contains("50%"));
        assertTrue(above.contains("above the base rate"));
        assertEquals("—", PredictionCheckSignal.pct(-1.0));
        assertEquals("50%", PredictionCheckSignal.pct(0.5));
        assertEquals("", PredictionCheckSignal.line(null, 10, 0.9, 0.5));
    }
}
