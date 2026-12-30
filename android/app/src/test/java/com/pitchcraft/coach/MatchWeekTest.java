package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/** Match-week microcycle: build, RPE load, taper/monotony flags, persistence. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchWeekTest {

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = values.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { values.put(key, value); }
    }

    @Test
    public void buildCreatesSixDaysWithTaper() {
        MatchWeek.Week w = MatchWeek.build("Rival FC", "Press their left build-up", 1500, 0, false, false);
        assertEquals(6, w.days.size());
        assertEquals("MD-4", w.days.get(0).code);
        assertEquals("MD+1", w.days.get(5).code);
        assertTrue(w.day("MD-1").plannedLoad < w.day("MD-2").plannedLoad);
        assertTrue(w.plannedTotal() > 0);
        assertTrue(w.nextStep(false).contains("MD-4"));
        assertTrue(w.nextStep(true).contains("Nächster Schritt"));
    }

    @Test
    public void actualLoadIsRpeTimesMinutesAndFlagsTaperBreak() {
        MatchWeek.Week w = MatchWeek.build("Rival FC", "Focus", 1500, 0, false, false);
        w.day("MD-2").minutes = 60; w.day("MD-2").rpe = 5;   // 300
        w.day("MD-1").minutes = 90; w.day("MD-1").rpe = 8;   // 720 > MD-2
        assertEquals(1020, w.actualTotal());
        assertTrue(w.warnings(false).toString().contains("taper broken"));
    }

    @Test
    public void lowReadinessWithHighLoadWarnsWithoutMedicalClaim() {
        MatchWeek.Week w = MatchWeek.build("Rival FC", "Focus", 1500, 0, false, false);
        MatchWeek.Day d = w.day("MD-3");
        d.minutes = 90; d.rpe = 8; d.sleep = 2; d.soreness = 2; d.mood = 2;
        assertEquals(2.0, d.readiness(), 0.001);
        assertTrue(w.warnings(false).toString().contains("not a medical judgement"));
    }

    @Test
    public void saveRoundTripsAndCorruptBlobIsNeverOverwritten() {
        MapStore store = new MapStore();
        MatchWeek weeks = new MatchWeek(store);
        MatchWeek.Week w = MatchWeek.build("Rival FC", "Focus", 1500, 0, false, false);
        w.day("MD-4").minutes = 75; w.day("MD-4").rpe = 7; w.day("MD-4").done = true;
        assertNotNull(weeks.save(w));
        assertEquals(1, weeks.all().size());
        assertEquals(525, weeks.all().get(0).actualTotal());

        store.put(MatchWeek.KEY, "{corrupt");
        assertNull(weeks.save(MatchWeek.build("Other", "Focus", 1000, 0, false, false)));
        assertEquals("{corrupt", store.get(MatchWeek.KEY, ""));
    }

    @Test
    public void emptyOpponentIsRefused() {
        assertNull(new MatchWeek(new MapStore())
                .save(MatchWeek.build("  ", "Focus", 1000, 0, false, false)));
    }
}
