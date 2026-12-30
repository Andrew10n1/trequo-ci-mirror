package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/** Snapshot codec round-trip, clamps, corrupt fail-closed. */
public class RouteP5P7StateTest {

    @Test public void roundTripPreservesDraftChipAndPlayback() {
        RouteP5P7State s = new RouteP5P7State("coach", 420,
                "Why | press % broke?", 5, "LESSON", "Pressing triggers",
                "tutor", "q1", "", "", "lesson-7", -1, 1f, false, 0);
        RouteP5P7State back = RouteP5P7State.decode(s.encode());
        assertEquals(s, back);
        assertTrue(back.hasPendingQuestion());
        assertTrue(back.hasContextChip());
        assertFalse(back.hasPlayback());

        RouteP5P7State video = new RouteP5P7State("VideoPlayerActivity", 0,
                "", 0, "", "", "", "", "", "", "match-1",
                83_000L, 1.5f, true, 2);
        assertEquals(video, RouteP5P7State.decode(video.encode()));
        assertTrue(video.hasPlayback());
    }

    @Test public void clampsAtConstruction() {
        RouteP5P7State s = new RouteP5P7State("notebook", -10, "abc", 99,
                null, null, null, null, null, null, null,
                -5, 99f, true, -1);
        assertEquals(0, s.scrollY);
        assertEquals(3, s.cursor);
        assertEquals(-1L, s.playbackPositionMs);
        assertEquals(4f, s.playbackRate, 0.001f);
        assertFalse(s.playbackPlaying); // no playback, cannot be playing
        assertEquals(0, s.stepIndex);
        assertEquals("", s.contextTitle);
    }

    @Test public void corruptDecodesToNullFailClosed() {
        assertNull(RouteP5P7State.decode(null));
        assertNull(RouteP5P7State.decode(""));
        assertNull(RouteP5P7State.decode("p5p7state.v1|coach"));
        assertNull(RouteP5P7State.decode("other.v9|a|0||0|||||||"
                + "|-1|1.0|0|0"));
        assertNull(RouteP5P7State.readFrom(null));
        RouteP5P7State empty = RouteP5P7State.empty("sync");
        assertEquals(empty, RouteP5P7State.decode(empty.encode()));
    }
}
