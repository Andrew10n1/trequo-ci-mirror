package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Known-answer tests for the retention forecast aggregation. Robolectric because the
 * memory state it reads is org.json (same reason as AdaptiveReviewTest). Predicted R
 * is AdaptiveReview's curve, R = 0.90^(elapsedDays / stabilityDays) clamped to
 * 0.01–0.99, so every expected number below is computed by hand from that formula.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RetentionForecastTest {

    private static final long NOW = 1764800000000L;
    private static final long DAY = RetentionForecast.DAY_MS;

    private static void seed(MapStore store, String id, double stability, int reps,
                             int lapses, long lastReviewedAt, long dueAt) {
        AdaptiveReview.writeState(store, id,
                new AdaptiveReview.State(stability, 5.0, reps, lapses, lastReviewedAt));
        if (dueAt > 0) store.put(LessonReview.dueKey(id), Long.toString(dueAt));
    }

    /** a: R=0.90 overdue · b: R=0.90^10≈0.3487 at-risk leech due +3d · c: R=0.99 mature due +25d. */
    private static MapStore seeded() {
        MapStore store = new MapStore();
        seed(store, "a", 10.0, 3, 0, NOW - 10 * DAY, NOW - 2 * DAY);
        seed(store, "b", 2.0, 5, 3, NOW - 20 * DAY, NOW + 3 * DAY);
        seed(store, "c", 40.0, 6, 0, NOW, NOW + 25 * DAY);
        store.put("quiz.d", "3/4"); // finished quiz but no memory state: never tracked, no invented R
        return store;
    }

    @Test public void aggregatesOnlyStoredEvidenceWithKnownAnswers() {
        RetentionForecast.Forecast f = RetentionForecast.compute(seeded(),
                Arrays.asList("a", "b", "c", "d", "a", "", null), NOW);
        assertEquals(3, f.tracked);
        assertEquals(1, f.dueNow);
        assertEquals(1, f.overdue);
        assertEquals(1, f.dueNext7);
        assertEquals(2, f.dueNext30);
        assertEquals(1, f.atRisk);
        assertEquals(1, f.mature);
        // (0.90 + 0.90^10 + 0.99) / 3 = (0.90 + 0.3486784401 + 0.99) / 3
        assertEquals(0.7462261467, f.meanR, 0.000001);
        assertEquals(NOW + 3 * DAY, f.nextDueAt);
        assertEquals(1, f.dailyBuckets[0]);
        assertEquals(1, f.dailyBuckets[3]);
        assertEquals(0, f.dailyBuckets[1]);
        assertEquals(1, f.stabilityBuckets[1]); // b: 2d
        assertEquals(1, f.stabilityBuckets[2]); // a: 10d
        assertEquals(1, f.stabilityBuckets[3]); // c: 40d
        assertEquals(1, f.worst.size());
        assertEquals("b", f.worst.get(0).lessonId);
        assertEquals(0.3486784401, f.worst.get(0).predictedR, 0.000001);
        assertEquals(1, f.leeches.size());
        assertEquals("b", f.leeches.get(0).lessonId);
        assertFalse(f.workloadWarning());
    }

    @Test public void emptyEvidenceShowsNoDashboardAndOneGuidedStep() {
        RetentionForecast.Forecast f = RetentionForecast.compute(new MapStore(),
                Arrays.asList("x", "y"), NOW);
        assertEquals(0, f.tracked);
        assertEquals(-1.0, f.meanR, 0.000001);
        assertTrue(RetentionForecast.lines(f, Locale.UK, NOW).isEmpty());
        assertTrue(RetentionForecast.nextStep(f, Locale.UK, NOW).contains("finish one lesson quiz"));
        assertTrue(RetentionForecast.nextStep(f, Locale.GERMAN, NOW).contains("Nächster Schritt"));
        assertEquals(0, RetentionForecast.compute(null, null, NOW).tracked);
    }

    @Test public void linesCarryNAndTheEstimateLabelInBothLanguages() {
        RetentionForecast.Forecast f = RetentionForecast.compute(seeded(),
                Arrays.asList("a", "b", "c"), NOW);
        List<String> en = RetentionForecast.lines(f, Locale.UK, NOW);
        assertTrue(en.get(0).contains("3 lessons tracked"));
        assertTrue(en.get(0).contains("~75%"));
        assertTrue(en.get(1).contains("Due now: 1 (1 overdue)"));
        assertTrue(en.toString().contains("not a measurement and not a grade"));
        List<String> de = RetentionForecast.lines(f, Locale.GERMAN, NOW);
        assertTrue(de.get(0).contains("3 Lektionen werden verfolgt"));
        assertTrue(de.toString().contains("kein Messwert und keine Note"));
        // Due recall outranks everything else as the guided next step.
        assertTrue(RetentionForecast.nextStep(f, Locale.UK, NOW).contains("1 due recall"));
    }

    @Test public void leechStepAndNextDueStepWhenNothingIsDue() {
        MapStore store = new MapStore();
        seed(store, "leech", 3.0, 6, 4, NOW - DAY, NOW + 2 * DAY);
        RetentionForecast.Forecast f = RetentionForecast.compute(store,
                Arrays.asList("leech"), NOW);
        assertEquals(0, f.dueNow);
        assertTrue(RetentionForecast.nextStep(f, Locale.UK, NOW).contains("teach-back"));

        MapStore calm = new MapStore();
        seed(calm, "ok", 30.0, 5, 0, NOW, NOW + 5 * DAY);
        RetentionForecast.Forecast g = RetentionForecast.compute(calm,
                Arrays.asList("ok"), NOW);
        assertTrue(RetentionForecast.nextStep(g, Locale.UK, NOW).contains("in 5 days"));
        assertTrue(RetentionForecast.nextStep(g, Locale.GERMAN, NOW).contains("in 5 Tagen"));
    }

    @Test public void workloadWarningTripsOnlyAboveTheStatedThreshold() {
        MapStore store = new MapStore();
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < RetentionForecast.WORKLOAD_WARN_7D + 1; i++) {
            String id = "w" + i;
            ids.add(id);
            seed(store, id, 5.0, 2, 0, NOW, NOW + DAY);
        }
        RetentionForecast.Forecast f = RetentionForecast.compute(store, ids, NOW);
        assertEquals(RetentionForecast.WORKLOAD_WARN_7D + 1, f.dueNext7);
        assertTrue(f.workloadWarning());
        assertTrue(RetentionForecast.lines(f, Locale.UK, NOW).toString()
                .contains("Pausing new lessons"));
    }

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();

        @Override public String get(String key, String fallback) {
            String value = values.get(key);
            return value == null ? fallback : value;
        }

        @Override public void put(String key, String value) {
            values.put(key, value);
        }
    }
}
