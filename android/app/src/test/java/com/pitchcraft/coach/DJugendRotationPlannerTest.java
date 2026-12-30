package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Checklist D-Jugend rotation model: worked examples from dj-14. */
public class DJugendRotationPlannerTest {
    @Test public void twelveKidsNineVsNineReachesGoal() {
        DJugendRotationPlanner.Rotation r = DJugendRotationPlanner.plan(12, 9, 60);
        assertEquals(45.0, r.minutesPerChild, 0.001);
        assertEquals(0.75, r.share, 0.001);
        assertTrue(r.reachesTrequoGoal);
        assertTrue(r.rotationLabel().length() > 40);
    }

    @Test public void sixteenKidsHonestlyUnderGoal() {
        DJugendRotationPlanner.Rotation r = DJugendRotationPlanner.plan(16, 9, 60);
        assertEquals(33.75, r.minutesPerChild, 0.001);
        assertFalse(r.reachesTrequoGoal);
        assertTrue(r.rotationLabel().length() > 40);
    }

    @Test public void twinSevenVsSevenEveryonePlays() {
        DJugendRotationPlanner.Rotation r = DJugendRotationPlanner.plan(14, 14, 60);
        assertEquals(60.0, r.minutesPerChild, 0.001);
        assertEquals(0, DJugendRotationPlanner.blockMinutes(r));
    }
}
