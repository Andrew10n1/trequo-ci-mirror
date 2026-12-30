package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/* Plain JUnit, no Robolectric: covers the pure feed-staleness logic in CoachingFeed
   (isStale / formatUpdated / STALE_AFTER_MS). The tests call only java.* code paths —
   no Android class is touched — but the class under test imports android.util.Xml, so
   this still needs the normal app unit-test classpath (android.jar stubs). Written,
   not run (no Java/Android toolchain here). */
public class CoachingFeedStalenessTest {

    private static final long NOW = 1796299200000L; // noon UTC, 3 Dec 2026
    private static final long MINUTE_MS = 60 * 1000L;

    @Test public void throttleIsFifteenMinutes() {
        assertEquals(15 * 60 * 1000L, CoachingFeed.STALE_AFTER_MS);
    }

    @Test public void noTimestampIsStale() {
        assertTrue(CoachingFeed.isStale(0, NOW));
        assertTrue(CoachingFeed.isStale(-5, NOW));
    }

    @Test public void freshWithinFifteenMinutes() {
        assertFalse(CoachingFeed.isStale(NOW, NOW));
        assertFalse(CoachingFeed.isStale(NOW - 14 * MINUTE_MS, NOW));
        assertFalse(CoachingFeed.isStale(NOW - 15 * MINUTE_MS, NOW));
    }

    @Test public void staleAfterFifteenMinutes() {
        assertTrue(CoachingFeed.isStale(NOW - 15 * MINUTE_MS - 1, NOW));
        assertTrue(CoachingFeed.isStale(NOW - 60 * MINUTE_MS, NOW));
        assertTrue(CoachingFeed.isStale(NOW - 24 * 60 * MINUTE_MS, NOW));
    }

    @Test public void formatUpdated() {
        assertEquals("", CoachingFeed.formatUpdated(0));
        assertEquals("", CoachingFeed.formatUpdated(-5));
        // "d MMM yyyy, HH:mm": the day must read Dec 2026 in timezones near UTC; the time
        // part is what makes the 15-minute throttle legible.
        String formatted = CoachingFeed.formatUpdated(NOW);
        assertTrue(formatted.matches("\\d{1,2} [A-Z][a-z]{2} \\d{4}, \\d{2}:\\d{2}"));
        assertTrue(formatted.contains("Dec 2026"));
    }
}
