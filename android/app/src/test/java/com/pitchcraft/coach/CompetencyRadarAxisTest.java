package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

/**
 * Lane E (3 Dec 2026). Plain JVM: CompetencyRadarView.axisIndexAt is pure geometry.
 * Written, not run (no toolchain here). Axis 0 is the top of the radar (12 o'clock).
 */
public class CompetencyRadarAxisTest {
    @Test
    public void tapAtTopHitsAxisZero() {
        assertEquals(0, CompetencyRadarView.axisIndexAt(300, 300, 150, 30, 6));
    }

    @Test
    public void tapAtBottomHitsAxisThree() {
        assertEquals(3, CompetencyRadarView.axisIndexAt(300, 300, 150, 270, 6));
    }

    @Test
    public void tapAtCentreHitsNothing() {
        assertEquals(-1, CompetencyRadarView.axisIndexAt(300, 300, 150, 150, 6));
    }

    @Test
    public void tapOutsideTheRadarHitsNothing() {
        assertEquals(-1, CompetencyRadarView.axisIndexAt(300, 300, 5, 5, 6));
    }

    @Test
    public void fewerThanThreeAxesHitsNothing() {
        assertEquals(-1, CompetencyRadarView.axisIndexAt(300, 300, 150, 30, 2));
    }
}
