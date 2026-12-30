package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Written 2026-11-26 by Instinct. Not run: testing is paused. */
public class BarChartFractionsTest {
    @Test public void scalesFromZeroToLargest() {
        float[] f = BarChartView.fractions(new float[]{2f, 4f, 0f}, 0f);
        assertEquals(0.5f, f[0], 0.0001f);
        assertEquals(1f, f[1], 0.0001f);
        assertEquals(0f, f[2], 0.0001f);
    }

    @Test public void explicitMaxIsHonouredAndClamped() {
        float[] f = BarChartView.fractions(new float[]{5f, 20f, -3f}, 10f);
        assertEquals(0.5f, f[0], 0.0001f);
        assertEquals(1f, f[1], 0.0001f);
        assertEquals(0f, f[2], 0.0001f);
    }

    @Test public void allZeroGivesNoBars() {
        assertEquals(0f, BarChartView.fractions(new float[]{0f, 0f}, 0f)[1], 0f);
    }
}
