package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ConfidenceCalibrationTest {

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();

        @Override public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }

        @Override public void put(String key, String value) {
            map.put(key, value);
        }
    }

    @Test public void levelsAreClampedAndNamedPlainly() {
        assertEquals(ConfidenceCalibration.GUESSING, ConfidenceCalibration.clampLevel(-3));
        assertEquals(ConfidenceCalibration.CERTAIN, ConfidenceCalibration.clampLevel(9));
        assertEquals("Guessing", ConfidenceCalibration.label(1, false));
        assertEquals("Fairly sure", ConfidenceCalibration.label(2, false));
        assertEquals("Certain", ConfidenceCalibration.label(3, false));
    }

    @Test public void confidentErrorCountsTwiceAndReturnsSooner() {
        long now = 1_000_000L;
        long base = now + 7L * 24 * 60 * 60 * 1000;
        assertTrue(ConfidenceCalibration.overconfidentWrong(ConfidenceCalibration.CERTAIN, false));
        assertEquals(2, ConfidenceCalibration.diagnosisWeight(ConfidenceCalibration.CERTAIN, false));
        assertEquals(1, ConfidenceCalibration.diagnosisWeight(ConfidenceCalibration.CERTAIN, true));
        long due = ConfidenceCalibration.requeueDueAt(ConfidenceCalibration.CERTAIN, false, base, now);
        assertTrue("pulled forward", due < base);
        assertTrue("still a real gap", due >= now + ConfidenceCalibration.MIN_REQUEUE_MS);
    }

    @Test public void correctAndUnsureAnswersKeepTheBaseDueTime() {
        long now = 5_000L;
        long base = now + 100_000L;
        assertEquals(base, ConfidenceCalibration.requeueDueAt(ConfidenceCalibration.CERTAIN, true, base, now));
        assertEquals(base, ConfidenceCalibration.requeueDueAt(ConfidenceCalibration.GUESSING, true, base, now));
        assertTrue(ConfidenceCalibration.underconfidentRight(ConfidenceCalibration.GUESSING, true));
        assertEquals(1, ConfidenceCalibration.diagnosisWeight(ConfidenceCalibration.GUESSING, true));
    }

    @Test public void recordsSurviveAndTheSummaryStatesCountsAndN() {
        MapStore store = new MapStore();
        assertTrue(ConfidenceCalibration.record(store, "s1", "pressing", 3, false, true, 100L));
        assertTrue(ConfidenceCalibration.record(store, "s2", "pressing", 3, true, true, 200L));
        assertTrue(ConfidenceCalibration.record(store, "s3", "rest defence", 1, true, false, 300L));
        assertTrue(ConfidenceCalibration.record(store, "s4", "rest defence", 1, false, false, 400L));
        assertEquals(4, ConfidenceCalibration.count(store));
        // Full-line equality (stronger than contains pins): counts, space-separated
        // sentences, sooner-not-first, recognition only with a right guess, named scope.
        assertEquals("When you said certain (2 times), you were right 1 time. "
                + "1 of those confident answers were wrong, so they come back sooner. "
                + "Guessing was right 1 of 2 times \u2014 right by recognition rather than recall. "
                + "Whole logged history; scheduling reads only the last 30 certain taps.",
                ConfidenceCalibration.summaryLine(store));
    }

    @Test public void certainAccuracyIsMinusOneWithNoCertainTaps() {
        MapStore store = new MapStore();
        assertEquals(-1, ConfidenceCalibration.certainAccuracy(store), 0.0001);
        assertEquals(-1, ConfidenceCalibration.certainAccuracy(null), 0.0001);
        assertTrue(ConfidenceCalibration.record(store, "s1", "pressing", 1, true, true, 100L));
        assertTrue(ConfidenceCalibration.record(store, "s2", "pressing", 2, true, true, 200L));
        assertEquals(-1, ConfidenceCalibration.certainAccuracy(store), 0.0001);
        assertTrue(ConfidenceCalibration.record(store, "s3", "pressing", 3, false, true, 300L));
        assertTrue(ConfidenceCalibration.record(store, "s4", "pressing", 3, true, true, 400L));
        // Audit Area 3 (12 Dec 2026): 2 certain taps are below the minimum n — the aggregate
        // must not speak yet (one certain-wrong tap used to read as 0% everywhere).
        assertEquals(-1, ConfidenceCalibration.certainAccuracy(store), 0.0001);
        store.put(ConfidenceCalibration.KEY, "not json");
        assertEquals(-1, ConfidenceCalibration.certainAccuracy(store), 0.0001);
    }

    @Test public void certainAccuracyNeedsMinimumNAndRolls() {
        MapStore store = new MapStore();
        for (int i = 0; i < ConfidenceCalibration.MIN_CERTAIN_N - 1; i++) {
            assertTrue(ConfidenceCalibration.record(store, "c" + i, "pressing", 3, false, true, i));
        }
        assertEquals("9 certain-wrong taps still do not steer the schedule",
                -1, ConfidenceCalibration.certainAccuracy(store), 0.0001);
        assertTrue(ConfidenceCalibration.record(store, "c9", "pressing", 3, false, true, 99L));
        assertEquals(0.0, ConfidenceCalibration.certainAccuracy(store), 0.0001);
        // Rolling window: once the last ROLLING_CERTAIN_WINDOW certain taps are all right,
        // the old wrong ones no longer count.
        for (int i = 0; i < ConfidenceCalibration.ROLLING_CERTAIN_WINDOW; i++) {
            assertTrue(ConfidenceCalibration.record(store, "r" + i, "pressing", 3, true, true, 100L + i));
        }
        assertEquals(1.0, ConfidenceCalibration.certainAccuracy(store), 0.0001);
    }

    @Test public void malformedPayloadReadsAsNoHistoryAndBadInputIsRefused() {
        MapStore store = new MapStore();
        store.put(ConfidenceCalibration.KEY, "not json");
        assertEquals(0, ConfidenceCalibration.count(store));
        assertEquals("", ConfidenceCalibration.summaryLine(store));
        assertFalse(ConfidenceCalibration.record(store, "  ", "pressing", 3, true, true, 1L));
        assertFalse(ConfidenceCalibration.record(null, "s1", "pressing", 3, true, true, 1L));
    }

    @Test public void theLogIsCappedWithoutLosingTheNewestEntry() {
        MapStore store = new MapStore();
        for (int i = 0; i < ConfidenceCalibration.MAX_ENTRIES + 5; i++) {
            assertTrue(ConfidenceCalibration.record(store, "s" + i, "pressing", 2, true, true, i));
        }
        assertEquals(ConfidenceCalibration.MAX_ENTRIES, ConfidenceCalibration.count(store));
        org.json.JSONArray items = ConfidenceCalibration.entries(store);
        assertEquals("s" + (ConfidenceCalibration.MAX_ENTRIES + 4),
                items.optJSONObject(items.length() - 1).optString("id"));
    }

    @Test public void guessingNeverRightGetsNoRecognitionReadingEnOrDe() {
        MapStore store = new MapStore();
        for (int i = 0; i < 5; i++) {
            assertTrue(ConfidenceCalibration.record(store, "g" + i, "pressing", 1, false, true, i));
        }
        // 0 right cannot be right by recognition: full lines, EN+DE.
        assertEquals("Guessing was right 0 of 5 times. "
                + "Whole logged history; scheduling reads only the last 30 certain taps.",
                ConfidenceCalibration.summaryLine(store, false));
        assertEquals("Geraten war 0 von 5 Mal richtig. "
                + "Gesamte protokollierte Historie; die Planung liest nur die letzten 30 sicheren Antworten.",
                ConfidenceCalibration.summaryLine(store, true));
    }

    @Test public void germanSummaryAndLabelsSpeakGerman() {
        MapStore store = new MapStore();
        assertTrue(ConfidenceCalibration.record(store, "s1", "pressing", 3, false, true, 100L));
        assertTrue(ConfidenceCalibration.record(store, "s2", "pressing", 3, true, true, 200L));
        assertTrue(ConfidenceCalibration.record(store, "s3", "rest defence", 1, true, false, 300L));
        assertTrue(ConfidenceCalibration.record(store, "s4", "rest defence", 1, false, false, 400L));
        assertEquals("Als du sicher gesagt hast (2 Mal), lagst du 1 Mal richtig. "
                + "1 dieser sicheren Antworten waren falsch, deshalb kommen sie fr\u00fcher zur\u00fcck. "
                + "Geraten war 1 von 2 Mal richtig \u2014 eher Wiedererkennen als Abrufen. "
                + "Gesamte protokollierte Historie; die Planung liest nur die letzten 30 sicheren Antworten.",
                ConfidenceCalibration.summaryLine(store, true));
        assertEquals("Geraten", ConfidenceCalibration.label(1, true));
        assertEquals("Ziemlich sicher", ConfidenceCalibration.label(2, true));
        assertEquals("Sicher", ConfidenceCalibration.label(3, true));
    }
}
