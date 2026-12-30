package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Audit item 3 (10 Dec 2026): event-to-video sync, both directions, and the
 * kick-off calibration record. Written, not run: no compile / test / device /
 * CI is possible in this environment.
 */
// Runs under Robolectric, like the other StatsBomb/Study tests: the checks use
// org.json, which is the Android-framework copy in this project (there is no
// separate org.json dependency), so plain JUnit only sees android.jar stubs.
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EventVideoSyncTest {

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

    private static List<StatsBombStore.Event> events() {
        StatsBombStore.Match m = StatsBombStore.parseMatch(StatsBombAnalysisTest.FIXTURE);
        assertNotNull(m);
        return m.events;
    }

    // ---- Event -> video ----

    @Test
    public void eventVideoMsAddsTheKickoffOffset() {
        List<StatsBombStore.Event> events = events();
        // p1: France pass, 1'00". p5: France pass, 15'00".
        assertEquals(60_000L, EventVideoSync.matchMs(events.get(0)));
        assertEquals(180_000L, EventVideoSync.eventVideoMs(events.get(0), 120_000L));
        assertEquals(900_000L, EventVideoSync.matchMs(events.get(7)));
        assertEquals(900_000L, EventVideoSync.eventVideoMs(events.get(7), 0L));
        assertEquals(0L, EventVideoSync.matchMs(null));
    }

    // ---- Video -> event ----

    @Test
    public void nearestEventFindsTheMomentOnScreen() {
        List<StatsBombStore.Event> events = events();
        // Video 2'59" with a 2'00" kick-off offset = match 0'59", 1s from p1 (1'00").
        StatsBombStore.Event at = EventVideoSync.nearestEvent(events, 179_000L, 120_000L, 10);
        assertNotNull(at);
        assertEquals("p1", at.id);
        // 3'05" video = match 1'05": p1 is 5s away and r1 4s away, so with a 2s
        // tolerance nothing is "at" it.
        assertNull(EventVideoSync.nearestEvent(events, 185_000L, 120_000L, 2));
        // Before kick-off: no event.
        assertNull(EventVideoSync.nearestEvent(events, 30_000L, 120_000L, 10));
        assertNull(EventVideoSync.nearestEvent(null, 185_000L, 120_000L, 10));
    }

    @Test
    public void minuteAtVideoMsUndoesTheOffset() {
        assertEquals(15, EventVideoSync.minuteAtVideoMs(1_020_000L, 120_000L));
        assertEquals(0, EventVideoSync.minuteAtVideoMs(60_000L, 120_000L));
    }

    @Test
    public void eventsNearVideoMsListsTheWindow() {
        // 30'00" with no offset: pr1 (30'00" Pressure) and pm1's follow-up are in
        // the window; the 25' shot is not.
        List<StatsBombStore.Event> near =
                EventVideoSync.eventsNearVideoMs(events(), 1_800_000L, 0L, 10);
        assertFalse(near.isEmpty());
        boolean hasPressure = false;
        for (StatsBombStore.Event e : near) if ("pr1".equals(e.id)) hasPressure = true;
        assertTrue(hasPressure);
    }

    // ---- Calibration ----

    @Test
    public void uncalibratedIsUncalibratedAndCalibrateRoundTrips() {
        MapStore store = new MapStore();
        assertFalse(EventVideoSync.isCalibrated(store, 8658L, "yt-france-croatia"));
        assertNull(EventVideoSync.calibrationFor(store, 8658L, "yt-france-croatia"));
        assertEquals(0L, EventVideoSync.offsetFor(store, 8658L, "yt-france-croatia"));

        EventVideoSync.Calibration c =
                EventVideoSync.calibrate(store, 8658L, "yt-france-croatia", 95_000L, 1_000L);
        assertNotNull(c);
        assertEquals(95_000L, c.offsetMs);
        assertEquals(95_000L, c.videoMsAtCalibration);
        assertTrue(EventVideoSync.isCalibrated(store, 8658L, "yt-france-croatia"));
        assertEquals(95_000L, EventVideoSync.offsetFor(store, 8658L, "yt-france-croatia"));
        // Another video is a different calibration.
        assertFalse(EventVideoSync.isCalibrated(store, 8658L, "yt-other"));
        // Re-calibrating replaces, never duplicates.
        EventVideoSync.calibrate(store, 8658L, "yt-france-croatia", 97_000L, 2_000L);
        assertEquals(97_000L, EventVideoSync.offsetFor(store, 8658L, "yt-france-croatia"));
        assertEquals(1, EventVideoSync.all(store).size());
        // A corrupt record reads as no calibrations, never a crash.
        store.put(EventVideoSync.KEY, "{not json");
        assertTrue(EventVideoSync.all(store).isEmpty());
    }
}
