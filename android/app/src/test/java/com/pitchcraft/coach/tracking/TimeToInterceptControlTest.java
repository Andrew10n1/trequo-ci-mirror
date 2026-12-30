package com.pitchcraft.coach.tracking;

import static com.pitchcraft.coach.tracking.MatchAnalysisFixtures.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TimeToInterceptControlTest {

    private static final TrackedMatch MATCH = match(
            player("H1", TeamSide.HOME, "CM"),
            player("A1", TeamSide.AWAY, "CM"));

    @Test
    public void eachHalfOfThePitchGoesToTheNearerTeam() {
        TrackingFrame f = frame(5, 0.2, null, null, "H1", seen(-40, 0), "A1", seen(40, 0));
        TimeToInterceptControl.Grid g = TimeToInterceptControl.compute(f, MATCH, 2, 1);
        assertEquals(5, g.frameIndex);
        assertTrue(g.homeProbability[0][0] > 0.99);   // left cell, home is nearer
        assertTrue(g.homeProbability[0][1] < 0.01);   // right cell, away is nearer
        assertEquals(1, g.homeCells);
        assertEquals(1, g.awayCells);
        assertEquals(0.5, g.homeShare, 0.01);
    }

    @Test
    public void aCellEquidistantFromBothTeamsIsEven() {
        TrackingFrame f = frame(5, 0.2, null, null, "H1", seen(-10, 0), "A1", seen(10, 0));
        TimeToInterceptControl.Grid g = TimeToInterceptControl.compute(f, MATCH, 1, 1);
        assertEquals(0.5, g.homeProbability[0][0], 1e-9);
    }

    @Test
    public void extrapolatedPlayersDoNotCount() {
        TrackingFrame f = frame(5, 0.2, null, null, "H1", unseen(-40, 0), "A1", seen(40, 0));
        TimeToInterceptControl.Grid g = TimeToInterceptControl.compute(f, MATCH, 2, 1);
        assertEquals(0.5, g.homeProbability[0][0], 1e-9);   // no observed home player
    }

    @Test
    public void interceptTimeIsReactionPlusDistanceOverSpeed() {
        assertEquals(0.7 + 10.0 / 5.0,
                TimeToInterceptControl.timeTo(new PitchPoint(0, 0), new PitchPoint(10, 0)), 1e-9);
    }
}
