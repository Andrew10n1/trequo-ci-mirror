package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ClipWindowTest {

    @Test public void aNewWindowCoversTheWholeClipAtFullSpeed() {
        ClipWindow w = new ClipWindow(90_000L);
        assertEquals(0L, w.inMs);
        assertEquals(90_000L, w.outMs);
        assertEquals(1f, w.speed(), 0.001f);
        assertEquals("1\u00d7", ClipWindow.speedLabel(w.speed()));
    }

    @Test public void inAndOutPointsClampInsteadOfCrossing() {
        ClipWindow w = new ClipWindow(10_000L);
        assertTrue(w.setIn(4_000L));
        assertTrue(w.setOut(8_000L));
        assertFalse(w.setIn(4_000L));
        w.setOut(4_000L);
        assertEquals(4_000L + ClipWindow.FRAME_MS, w.outMs);
        w.setIn(99_999L);
        assertEquals(w.outMs - ClipWindow.FRAME_MS, w.inMs);
        w.setOut(-50L);
        assertEquals(w.inMs + ClipWindow.FRAME_MS, w.outMs);
    }

    @Test public void steppingIsFortyMillisecondsAndStaysInsideTheWindow() {
        ClipWindow w = new ClipWindow(10_000L);
        w.setIn(1_000L);
        w.setOut(2_000L);
        assertEquals(1_040L, w.step(1_000L, 1));
        assertEquals("cannot step before the in point", 1_000L, w.step(1_000L, -1));
        assertEquals(2_000L, w.step(1_960L, 10));
        assertEquals(1_000L, w.step(1_040L, -10));
        assertEquals(2_000L, w.seekSeconds(1_000L, 5));
        assertEquals(1_000L, w.seekSeconds(1_500L, -5));
        assertTrue(w.contains(1_500L));
        assertFalse(w.contains(2_500L));
    }

    @Test public void speedsCycleThroughTheThreeOfferedValues() {
        ClipWindow w = new ClipWindow(1_000L);
        assertEquals(0, w.cycleSpeed());
        assertEquals(0.25f, w.speed(), 0.001f);
        assertEquals(1, w.cycleSpeed());
        assertEquals(0.5f, w.speed(), 0.001f);
        assertEquals(2, w.cycleSpeed());
        assertEquals(1f, w.speed(), 0.001f);
        assertFalse(w.setSpeedIndex(7));
        assertTrue(w.setSpeedIndex(0));
        assertEquals("0.25\u00d7", ClipWindow.speedLabel(0.25f));
        assertEquals("0.5\u00d7", ClipWindow.speedLabel(0.5f));
    }

    @Test public void clockIsMinuteSecondWithNoNegativeWraparound() {
        assertEquals("1:05", ClipWindow.clock(65_000L));
        assertEquals("0:00", ClipWindow.clock(-4L));
        assertEquals("12:00", ClipWindow.clock(720_000L));
    }
}
