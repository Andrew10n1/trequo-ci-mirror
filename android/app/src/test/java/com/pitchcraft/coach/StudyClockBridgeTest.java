package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

/**
 * Plain JUnit tests for {@link StudyClockBridge} — no Robolectric, no Android runtime:
 * the bridge holds only a {@link VideoClock} reference and plain longs, so it runs on
 * the JVM as-is (Lane C, 3 Dec 2026).
 *
 * <p>What is pinned here: publish replaces, publishFixed freezes a moment with
 * {@code isPlaying} false, clear resets to NONE, null publishes NONE, and
 * {@link StudyClockBridge#live()} never returns null. What is NOT tested here: the
 * activity lifecycle wiring itself ({@code StudyVideoActivity.onResume}/{@code onPause})
 * — that needs a device or Robolectric and is verified by hand on the device pass.
 */
public class StudyClockBridgeTest {

    /** A controllable clock so publish() can be checked for identity, not just values. */
    private static final class FixedClock implements VideoClock {
        private final long positionMs;
        private final long durationMs;
        private final boolean playing;

        FixedClock(long positionMs, long durationMs, boolean playing) {
            this.positionMs = positionMs;
            this.durationMs = durationMs;
            this.playing = playing;
        }

        @Override public long currentPositionMs() { return positionMs; }
        @Override public long durationMs() { return durationMs; }
        @Override public boolean isPlaying() { return playing; }
    }

    @Before public void resetBridge() {
        StudyClockBridge.clear();
    }

    @Test public void liveStartsAsNone() {
        VideoClock live = StudyClockBridge.live();
        assertNotNull(live);
        assertEquals(-1, live.currentPositionMs());
        assertEquals(0, live.durationMs());
        assertFalse(live.isPlaying());
    }

    @Test public void publishReplacesLiveClock() {
        VideoClock clock = new FixedClock(123_000, 540_000, true);
        StudyClockBridge.publish(clock);
        assertSame(clock, StudyClockBridge.live());
        assertEquals(123_000, StudyClockBridge.live().currentPositionMs());
        assertEquals(540_000, StudyClockBridge.live().durationMs());
        assertTrue(StudyClockBridge.live().isPlaying());
    }

    @Test public void publishReplacesPreviousPublish() {
        VideoClock first = new FixedClock(10_000, 100_000, true);
        VideoClock second = new FixedClock(20_000, 100_000, false);
        StudyClockBridge.publish(first);
        StudyClockBridge.publish(second);
        assertSame(second, StudyClockBridge.live());
    }

    @Test public void publishNullPublishesNone() {
        StudyClockBridge.publish(new FixedClock(5_000, 60_000, true));
        StudyClockBridge.publish(null);
        VideoClock live = StudyClockBridge.live();
        assertNotNull(live);
        assertEquals(-1, live.currentPositionMs());
        assertEquals(0, live.durationMs());
        assertFalse(live.isPlaying());
    }

    @Test public void publishFixedFreezesPositionAndDuration() {
        StudyClockBridge.publishFixed(187_000, 642_000);
        VideoClock live = StudyClockBridge.live();
        assertEquals(187_000, live.currentPositionMs());
        assertEquals(642_000, live.durationMs());
        assertFalse(live.isPlaying());
    }

    @Test public void publishFixedClampsNegativeValuesToZero() {
        StudyClockBridge.publishFixed(-1, -500);
        VideoClock live = StudyClockBridge.live();
        assertEquals(0, live.currentPositionMs());
        assertEquals(0, live.durationMs());
        assertFalse(live.isPlaying());
    }

    @Test public void publishReplacesFrozenMoment() {
        StudyClockBridge.publishFixed(187_000, 642_000);
        VideoClock live = new FixedClock(1_000, 642_000, true);
        StudyClockBridge.publish(live);
        assertSame(live, StudyClockBridge.live());
        assertTrue(StudyClockBridge.live().isPlaying());
    }

    @Test public void publishFixedReplacesLiveClock() {
        StudyClockBridge.publish(new FixedClock(1_000, 642_000, true));
        StudyClockBridge.publishFixed(187_000, 642_000);
        VideoClock live = StudyClockBridge.live();
        assertEquals(187_000, live.currentPositionMs());
        assertFalse(live.isPlaying());
    }

    @Test public void clearResetsToNone() {
        StudyClockBridge.publish(new FixedClock(5_000, 60_000, true));
        StudyClockBridge.clear();
        VideoClock live = StudyClockBridge.live();
        assertNotNull(live);
        assertEquals(-1, live.currentPositionMs());
        assertEquals(0, live.durationMs());
        assertFalse(live.isPlaying());
    }

    @Test public void clearAfterPublishFixedResetsToNone() {
        StudyClockBridge.publishFixed(187_000, 642_000);
        StudyClockBridge.clear();
        assertEquals(-1, StudyClockBridge.live().currentPositionMs());
    }
}
