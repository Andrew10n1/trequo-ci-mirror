package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/**
 * ReviewLog (engine lane): append-only history, calibration gated at n>=20
 * with n shown, no auto-fit, and the three-stage prediction hook.
 * Robolectric because the log is org.json.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReviewLogTest {

    private static final long NOW = 1764800000000L;

    @Test public void calibrationIsSilentBelowTwentyScoredReviews() {
        MapStore store = new MapStore();
        for (int i = 0; i < 19; i++) {
            ReviewLog.append(store, "l" + i, 3, 0.9, AdaptiveReview.GOOD, 1.0, -1, NOW + i);
        }
        assertEquals(19, ReviewLog.scoredCount(store));
        assertEquals("", ReviewLog.calibrationLine(store));
        ReviewLog.append(store, "l19", 3, 0.9, AdaptiveReview.GOOD, 0.5, -1, NOW + 19);
        String line = ReviewLog.calibrationLine(store);
        assertTrue(line.contains("n=20"));
        assertTrue(line.contains("model expected ~90%"));
        assertTrue(line.contains("not fitted"));
    }

    @Test public void unscoredEntriesDoNotCountTowardCalibration() {
        MapStore store = new MapStore();
        for (int i = 0; i < 25; i++) {
            ReviewLog.append(store, "l" + i, -1, -1, AdaptiveReview.GOOD, -1, -1, NOW + i);
        }
        assertEquals(0, ReviewLog.scoredCount(store));
        assertEquals("", ReviewLog.calibrationLine(store));
    }

    @Test public void personalMultiplierIsDeferredAtEveryN() {
        MapStore store = new MapStore();
        for (int i = 0; i < 40; i++) {
            ReviewLog.append(store, "l" + i, 3, 0.9, AdaptiveReview.AGAIN, 0.0, -1, NOW + i);
        }
        // Even a stark bias at n=40 does not auto-fit: evidence first.
        assertEquals(1.0, ReviewLog.personalMultiplier(store), 0.0001);
    }

    @Test public void scaffoldingFadesAsCalibrationEvidenceGrows() {
        MapStore store = new MapStore();
        assertEquals(1, ReviewLog.scaffoldLevel(store));
        for (int i = 0; i < 5; i++) {
            ReviewLog.append(store, "l" + i, 3, 0.9, AdaptiveReview.GOOD, 1.0, -1, NOW + i);
        }
        assertEquals(2, ReviewLog.scaffoldLevel(store));
        for (int i = 5; i < 20; i++) {
            ReviewLog.append(store, "l" + i, 3, 0.9, AdaptiveReview.GOOD, 1.0, -1, NOW + i);
        }
        assertEquals(3, ReviewLog.scaffoldLevel(store));
    }

    @Test public void predictionHookRecordsAndReveals() {
        MapStore store = new MapStore();
        AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.GOOD, -1, 2, 1.0, NOW);
        long later = NOW + 3 * AdaptiveReview.DAY_MS;
        String guided = ReviewLog.guidedLine(store, "l1-1", later);
        assertTrue(guided.contains("model"));
        assertTrue(guided.contains("expects ~88%"));
        assertTrue(ReviewLog.predictionPrompt(store, "l1-1", later).contains("what %"));
        ReviewLog.recordPrediction(store, "l1-1", 95, later);
        assertEquals(95, ReviewLog.recordedPrediction(store, "l1-1"));
        String reveal = ReviewLog.revealLine(95, 0.5, 0.88);
        assertTrue(reveal.contains("You predicted 95%, scored 50%"));
        assertTrue(reveal.contains("Model estimate was ~88%"));
        assertTrue(reveal.contains("Coach K"));
    }

    @Test public void malformedLogReadsAsEmpty() {
        MapStore store = new MapStore();
        store.put(ReviewLog.KEY, "not json");
        assertEquals(0, ReviewLog.entries(store).length());
        ReviewLog.append(store, "l1", 3, 0.9, AdaptiveReview.GOOD, 1.0, -1, NOW);
        assertEquals(1, ReviewLog.entries(store).length());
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
