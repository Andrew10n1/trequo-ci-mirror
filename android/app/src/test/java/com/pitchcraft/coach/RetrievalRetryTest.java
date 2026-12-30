package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;

/** Day-scale retry queue: due past 24h, one per item, corrupt blob untouched. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RetrievalRetryTest {

    private static final class MapStore implements KeyValueStore {
        final HashMap<String, String> map = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { map.put(key, value); }
    }

    @Test public void retryIsDuePastTwentyFourHours() {
        MapStore store = new MapStore();
        long now = 1_000_000L;
        long due = RetrievalRetry.schedule(store, "l1#q0", "l1", RetrievalRetry.KIND_QUIZ, now);
        assertTrue(due - now > RetrievalRetry.DAY_MS);
        assertEquals(0, RetrievalRetry.dueCount(store, now + RetrievalRetry.DAY_MS));
        assertEquals(1, RetrievalRetry.dueCount(store, due));
        assertEquals(1, RetrievalRetry.dueForLesson(store, "l1", due).size());
        assertEquals(0, RetrievalRetry.dueForLesson(store, "l2", due).size());
    }

    @Test public void reschedulingReplacesNotPilesUp() {
        MapStore store = new MapStore();
        RetrievalRetry.schedule(store, "l1#q0", "l1", RetrievalRetry.KIND_QUIZ, 0L);
        long due = RetrievalRetry.schedule(store, "l1#q0", "l1", RetrievalRetry.KIND_QUIZ, 10_000L);
        assertEquals(1, RetrievalRetry.entries(store).length());
        assertEquals(due, RetrievalRetry.dueAt(store, "l1#q0"));
    }

    @Test public void classifyFollowsDayScaleRule() {
        long miss = 1_000_000L;
        long due = miss + RetrievalRetry.RETRY_DELAY_MS;
        assertEquals(RetrievalRetry.AttemptKind.FIRST, RetrievalRetry.classify(0, 0, miss));
        assertEquals(RetrievalRetry.AttemptKind.PRACTICE,
                RetrievalRetry.classify(miss, due, miss + 3_600_000L));
        assertEquals(RetrievalRetry.AttemptKind.FRESH_FIRST,
                RetrievalRetry.classify(miss, due, due));
        assertEquals(RetrievalRetry.AttemptKind.FRESH_FIRST,
                RetrievalRetry.classify(miss, 0, miss + RetrievalRetry.DAY_MS + 1));
    }

    @Test public void corruptBlobRefusesWriteAndStaysUntouched() {
        MapStore store = new MapStore();
        store.put(RetrievalRetry.KEY, "{broken");
        assertEquals(-1L, RetrievalRetry.schedule(store, "l1#q0", "l1",
                RetrievalRetry.KIND_QUIZ, 0L));
        assertEquals("{broken", store.get(RetrievalRetry.KEY, ""));
        assertEquals("", RetrievalRetry.scheduledLine(-1L));
    }
}
