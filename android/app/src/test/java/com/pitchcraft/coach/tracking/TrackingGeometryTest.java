package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Keeper-positioning and line-breaking-pass analytics on synthetic frames, in the
 * style of {@link TrackingAnalyticsTest}: geometry constructed so the expected
 * numbers are exact, no invented match data.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingGeometryTest {

    private static final double HALF_W = Pitch.STANDARD.halfWidth();

    // Canonical centre-origin pitch: own goal centre of a home-attacks-+x team is
    // at (-HALF_L, 0); the ball sits at the centre spot in every fixture below.
    private static final double HALF_L = Pitch.STANDARD.halfLength();

    private TrackedMatch match(TrackedPlayer... players) {
        return new TrackedMatch(
                TrackingSource.PITCH_REPLAY,
                "geom-test",
                "Home",
                "Away",
                "H",
                "A",
                null,
                null,
                null,
                Pitch.STANDARD,
                Arrays.asList(players),
                10.0,
                AttackDirection.PLUS_X,
                new SnapshotInfo(TrackingSource.PITCH_REPLAY, "geom-test",
                        "2026-12-15", "2026-12-15", "MIT", "test", "test"));
    }

    private TrackedPlayer player(String id, TeamSide team, String position) {
        return new TrackedPlayer(id, team, team == TeamSide.HOME ? "H" : "A",
                null, null, position, true);
    }

    private TrackingFrame frame(long index, Map<String, PitchPoint> players, PitchPoint ball) {
        Map<String, TrackedObject> objects = new LinkedHashMap<>();
        for (Map.Entry<String, PitchPoint> entry : players.entrySet()) {
            objects.put(entry.getKey(), new TrackedObject(entry.getValue()));
        }
        return new TrackingFrame(index, index * 0.1, 1, objects,
                ball == null ? null : new TrackedObject(ball), null, null);
    }

    private static Map<String, PitchPoint> points(Object... idPointPairs) {
        Map<String, PitchPoint> map = new LinkedHashMap<>();
        for (int i = 0; i < idPointPairs.length; i += 2) {
            map.put((String) idPointPairs[i], (PitchPoint) idPointPairs[i + 1]);
        }
        return map;
    }

    // ------------------------------------------------------------- keeper --

    @Test
    public void keeperOnBallGoalLineIsCovering() {
        // Keeper exactly on the ball→goal-centre line: ball at the centre spot (0, 0),
        // own goal centre (-52.5, 0), keeper at (-42.5, 0). Off-line distance is 0.
        TrackedMatch match = match(player("hk", TeamSide.HOME, "GK"),
                player("ak", TeamSide.AWAY, "GK"));
        TrackingFrame f = frame(0, points(
                "hk", new PitchPoint(-42.5, 0.0),
                "ak", new PitchPoint(42.5, 0.0)),
                new PitchPoint(0.0, 0.0));
        List<TrackingAnalytics.KeeperSnapshot> snaps =
                TrackingAnalytics.keeperPositions(Arrays.asList(f), match);
        assertEquals(2, snaps.size());
        TrackingAnalytics.KeeperSnapshot home = snaps.get(0);
        assertEquals("hk", home.keeperId);
        assertEquals(TeamSide.HOME, home.team);
        assertTrue(home.keeperObserved);
        assertEquals(10.0, home.depthM, 1e-9);
        assertEquals(10.0, home.goalDistanceM, 1e-9);
        assertEquals(42.5, home.ballDistanceM, 1e-9);
        assertEquals(0.0, home.offLineM, 1e-9);
        assertTrue(home.covering);
    }

    @Test
    public void keeperPulledWideIsOffTheLine() {
        TrackedMatch match = match(player("hk", TeamSide.HOME, "GK"));
        // Keeper 20 m off the ball→goal line.
        TrackingFrame f = frame(0, points(
                "hk", new PitchPoint(-42.5, -20.0)),
                new PitchPoint(0.0, 0.0));
        TrackingAnalytics.KeeperSnapshot snap =
                TrackingAnalytics.keeperPositions(Arrays.asList(f), match).get(0);
        assertEquals(20.0, snap.offLineM, 1e-9);
        assertFalse(snap.covering);
    }

    @Test
    public void awayKeeperIsMirroredIntoItsOwnGoalFrame() {
        TrackedMatch match = match(player("ak", TeamSide.AWAY, "GK"));
        // Away keeper 10 m from ITS own goal (+52.5 canonical) at (42.5, 0); the
        // attacking-frame flip maps it to (-42.5, 0), same as the home keeper's view.
        TrackingFrame f = frame(0, points(
                "ak", new PitchPoint(42.5, 0.0)),
                new PitchPoint(0.0, 0.0));
        TrackingAnalytics.KeeperSnapshot snap =
                TrackingAnalytics.keeperPositions(Arrays.asList(f), match).get(0);
        assertEquals(10.0, snap.depthM, 1e-9);
        assertEquals(42.5, snap.ballDistanceM, 1e-9);
        assertEquals(0.0, snap.offLineM, 1e-9);
        assertTrue(snap.covering);
    }

    @Test
    public void extrapolatedKeeperAndUntrackedBallAreFlaggedNotDropped() {
        TrackedMatch match = match(player("hk", TeamSide.HOME, "GK"));
        Map<String, TrackedObject> objects = new LinkedHashMap<>();
        objects.put("hk", new TrackedObject(new PitchPoint(-40.5, 0.0), false, null));
        TrackingFrame f = new TrackingFrame(0, 0.0, 1, objects, null, null, null);
        TrackingAnalytics.KeeperSnapshot snap =
                TrackingAnalytics.keeperPositions(Arrays.asList(f), match).get(0);
        assertFalse(snap.keeperObserved);
        assertFalse(snap.ballObserved);
        assertEquals(12.0, snap.depthM, 1e-9);
        assertEquals(Double.NaN, snap.offLineM, 0.0);
        assertFalse(snap.covering);
    }

    @Test
    public void teamWithoutKnownKeeperProducesNoSnapshot() {
        TrackedMatch match = match(player("h1", TeamSide.HOME, "ST"));
        List<TrackingAnalytics.KeeperSnapshot> snaps =
                TrackingAnalytics.keeperPositions(Arrays.asList(
                        frame(0, points("h1", new PitchPoint(0.0, -4.0)), null)), match);
        assertTrue(snaps.isEmpty());
    }

    // -------------------------------------------------------- line breaks --

    @Test
    public void passThroughOneDefenderBreaksOneLine() {
        TrackedMatch match = match(player("hp", TeamSide.HOME, "CM"),
                player("hr", TeamSide.HOME, "ST"),
                player("ad", TeamSide.AWAY, "RCB"));
        // Passer (-22.5, 0) → receiver (17.5, 0); AW defender at (-2.5, 0) on the line.
        List<TrackingFrame> frames = Arrays.asList(
                frame(0, points("hp", new PitchPoint(-22.5, 0.0),
                        "hr", new PitchPoint(17.5, 0.0),
                        "ad", new PitchPoint(-2.5, 0.0)), new PitchPoint(-22.5, 0.0)),
                frame(1, points("hp", new PitchPoint(-22.5, 0.0),
                        "hr", new PitchPoint(17.5, 0.0),
                        "ad", new PitchPoint(-2.5, 0.0)), new PitchPoint(17.5, 0.0)));
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames, match, null);
        assertEquals(1, summary.passes.size());
        List<TrackingAnalytics.LineBreak> breaks =
                TrackingAnalytics.lineBreaks(frames, match, summary);
        assertEquals(1, breaks.size());
        assertTrue(breaks.get(0).lineBreaking);
        assertEquals(1, breaks.get(0).linesBroken);
        assertEquals(40.0, breaks.get(0).forwardM, 1e-9);
        assertEquals(1, TrackingAnalytics.lineBreakCount(breaks, TeamSide.HOME));
        assertEquals(0, TrackingAnalytics.lineBreakCount(breaks, TeamSide.AWAY));
    }

    @Test
    public void passAroundTheDefenderBreaksNoLine() {
        TrackedMatch match = match(player("hp", TeamSide.HOME, "CM"),
                player("hr", TeamSide.HOME, "ST"),
                player("ad", TeamSide.AWAY, "RCB"));
        // Same x-range, defender 10 m off the pass line — outside the corridor.
        List<TrackingFrame> frames = Arrays.asList(
                frame(0, points("hp", new PitchPoint(-22.5, 0.0),
                        "hr", new PitchPoint(17.5, 0.0),
                        "ad", new PitchPoint(-2.5, -10.0)), new PitchPoint(-22.5, 0.0)),
                frame(1, points("hp", new PitchPoint(-22.5, 0.0),
                        "hr", new PitchPoint(17.5, 0.0),
                        "ad", new PitchPoint(-2.5, -10.0)), new PitchPoint(17.5, 0.0)));
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames, match, null);
        List<TrackingAnalytics.LineBreak> breaks =
                TrackingAnalytics.lineBreaks(frames, match, summary);
        assertEquals(1, breaks.size());
        assertFalse(breaks.get(0).lineBreaking);
        assertEquals(0, breaks.get(0).linesBroken);
    }

    @Test
    public void backwardPassThroughDefenderStillCountsByGeometry() {
        TrackedMatch match = match(player("hp", TeamSide.HOME, "CM"),
                player("hr", TeamSide.HOME, "CB"),
                player("ad", TeamSide.AWAY, "RCB"));
        // Receiver behind the passer, defender between their x values.
        List<TrackingFrame> frames = Arrays.asList(
                frame(0, points("hp", new PitchPoint(17.5, 0.0),
                        "hr", new PitchPoint(-22.5, 0.0),
                        "ad", new PitchPoint(-2.5, 0.0)), new PitchPoint(17.5, 0.0)),
                frame(1, points("hp", new PitchPoint(17.5, 0.0),
                        "hr", new PitchPoint(-22.5, 0.0),
                        "ad", new PitchPoint(-2.5, 0.0)), new PitchPoint(-22.5, 0.0)));
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames, match, null);
        List<TrackingAnalytics.LineBreak> breaks =
                TrackingAnalytics.lineBreaks(frames, match, summary);
        assertEquals(1, breaks.size());
        assertTrue(breaks.get(0).lineBreaking);
        assertEquals(-40.0, breaks.get(0).forwardM, 1e-9);
    }

    @Test
    public void teammateOnTheLineIsNotAnOpposingLine() {
        TrackedMatch match = match(player("hp", TeamSide.HOME, "CM"),
                player("hr", TeamSide.HOME, "ST"),
                player("hm", TeamSide.HOME, "CM"));
        List<TrackingFrame> frames = Arrays.asList(
                frame(0, points("hp", new PitchPoint(-22.5, 0.0),
                        "hr", new PitchPoint(17.5, 0.0),
                        "hm", new PitchPoint(-2.5, 0.0)), new PitchPoint(-22.5, 0.0)),
                frame(1, points("hp", new PitchPoint(-22.5, 0.0),
                        "hr", new PitchPoint(17.5, 0.0),
                        "hm", new PitchPoint(-2.5, 0.0)), new PitchPoint(17.5, 0.0)));
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames, match, null);
        List<TrackingAnalytics.LineBreak> breaks =
                TrackingAnalytics.lineBreaks(frames, match, summary);
        assertEquals(1, breaks.size());
        assertFalse(breaks.get(0).lineBreaking);
    }
}
