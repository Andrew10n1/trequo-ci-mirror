package com.pitchcraft.coach.tracking;

import static com.pitchcraft.coach.tracking.MatchAnalysisFixtures.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class PassingLanesTest {

    private static final TrackedMatch MATCH = match(
            player("C", TeamSide.HOME, "CM"),
            player("A", TeamSide.HOME, "RW"),
            player("B", TeamSide.HOME, "LW"),
            player("K", TeamSide.HOME, "TW"),
            player("D1", TeamSide.AWAY, "CB"),
            player("D2", TeamSide.AWAY, "CB"));

    private static PassingLanes.Lane laneTo(List<PassingLanes.Lane> lanes, String receiver) {
        for (PassingLanes.Lane lane : lanes) if (lane.receiverId.equals(receiver)) return lane;
        throw new AssertionError("no lane to " + receiver);
    }

    @Test
    public void defenderBetweenCarrierAndReceiverBlocksTheLane() {
        TrackingFrame f = frame(100, 4.0, seen(0, 0), "C",
                "C", seen(0, 0), "A", seen(20, 0), "B", seen(10, 10),
                "D1", seen(10, 0.5), "D2", seen(40, 30));
        List<PassingLanes.Lane> lanes = PassingLanes.forFrame(f, MATCH);
        PassingLanes.Lane blocked = laneTo(lanes, "A");
        assertEquals(PassingLanes.Status.BLOCKED, blocked.status);
        assertEquals(1, blocked.blockers.size());
        assertEquals("D1", blocked.blockers.get(0));
        assertEquals(20.0, blocked.lengthM, 1e-9);
        assertEquals(100, blocked.frameIndex);
        assertEquals(PassingLanes.Status.OPEN, laneTo(lanes, "B").status);
        assertEquals(1, PassingLanes.openCount(lanes));
    }

    @Test
    public void extrapolatedDefenderInCorridorMakesLaneUncertainNotOpen() {
        TrackingFrame f = frame(7, 0.28, seen(0, 0), "C",
                "C", seen(0, 0), "A", seen(20, 0), "B", seen(0, 10),
                "D1", unseen(10, 1.0), "D2", seen(40, 30));
        PassingLanes.Lane lane = laneTo(PassingLanes.forFrame(f, MATCH), "A");
        assertEquals(PassingLanes.Status.UNCERTAIN, lane.status);
        assertEquals(1, lane.unobservedInCorridor.size());
        assertTrue(lane.blockers.isEmpty());
    }

    @Test
    public void defenderOutsideCorridorDoesNotBlock() {
        TrackingFrame f = frame(7, 0.28, seen(0, 0), "C",
                "C", seen(0, 0), "A", seen(20, 0), "B", seen(0, 10),
                "D1", seen(10, 3.0), "D2", seen(-30, 0));
        assertEquals(PassingLanes.Status.OPEN, laneTo(PassingLanes.forFrame(f, MATCH), "A").status);
    }

    @Test
    public void defenderBeyondTheReceiverDoesNotBlock() {
        TrackingFrame f = frame(7, 0.28, seen(0, 0), "C",
                "C", seen(0, 0), "A", seen(20, 0), "B", seen(0, 10),
                "D1", seen(22, 0.5), "D2", seen(-30, 0));
        assertEquals(PassingLanes.Status.OPEN, laneTo(PassingLanes.forFrame(f, MATCH), "A").status);
    }

    @Test
    public void goalkeeperIsNotAPassingOption() {
        TrackingFrame f = frame(7, 0.28, seen(0, 0), "C",
                "C", seen(0, 0), "K", seen(-50, 0), "A", seen(20, 0));
        List<PassingLanes.Lane> lanes = PassingLanes.forFrame(f, MATCH);
        assertEquals(1, lanes.size());
        assertEquals("A", lanes.get(0).receiverId);
    }

    @Test
    public void noObservedCarrierGivesNoLanes() {
        TrackingFrame f = frame(7, 0.28, seen(0, 0), "C",
                "C", unseen(0, 0), "A", seen(20, 0));
        assertTrue(PassingLanes.forFrame(f, MATCH).isEmpty());
    }

    @Test
    public void inferredCarrierFromBallWhenNoPossessionIdStated() {
        TrackingFrame f = frame(7, 0.28, seen(0.5, 0), null,
                "C", seen(0, 0), "A", seen(20, 0));
        List<PassingLanes.Lane> lanes = PassingLanes.forFrame(f, MATCH);
        assertEquals(1, lanes.size());
        assertEquals("C", lanes.get(0).carrierId);
    }
}
