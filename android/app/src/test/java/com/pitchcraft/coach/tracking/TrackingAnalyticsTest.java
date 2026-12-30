package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Analytics tests on synthetic frames (no invented match data — the
 * geometry is constructed so the expected numbers are exact).
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingAnalyticsTest {

    private TrackedMatch matchWithPlayers(TrackedPlayer... players) {
        return new TrackedMatch(
                TrackingSource.SKILLCORNER,
                "test",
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
                new SnapshotInfo(
                        TrackingSource.SKILLCORNER,
                        "test",
                        "2026-12-05",
                        "2026-12-05",
                        "MIT",
                        "test",
                        "test"));
    }

    private TrackedPlayer player(String id, TeamSide team) {
        return new TrackedPlayer(id, team, team == TeamSide.HOME ? "H" : "A", null, null, null, true);
    }

    private TrackingFrame frame(long index, double time, Map<String, PitchPoint> players) {
        return frame(index, time, players, null, null, null);
    }

    private TrackingFrame frame(long index, double time, Map<String, PitchPoint> players,
                                PitchPoint ball, String possessionPlayerId, TeamSide possessionTeam) {
        Map<String, TrackedObject> objects = new LinkedHashMap<>();
        for (Map.Entry<String, PitchPoint> entry : players.entrySet()) {
            objects.put(entry.getKey(), new TrackedObject(entry.getValue()));
        }
        return new TrackingFrame(
                index,
                time,
                1,
                objects,
                ball == null ? null : new TrackedObject(ball),
                possessionTeam,
                possessionPlayerId);
    }

    private static Map<String, PitchPoint> points(String id1, PitchPoint p1) {
        Map<String, PitchPoint> map = new LinkedHashMap<>();
        map.put(id1, p1);
        return map;
    }

    private static Map<String, PitchPoint> points(String id1, PitchPoint p1, String id2, PitchPoint p2) {
        Map<String, PitchPoint> map = new LinkedHashMap<>();
        map.put(id1, p1);
        map.put(id2, p2);
        return map;
    }

    private static Map<String, PitchPoint> points(String id1, PitchPoint p1, String id2, PitchPoint p2,
                                                  String id3, PitchPoint p3) {
        Map<String, PitchPoint> map = new LinkedHashMap<>();
        map.put(id1, p1);
        map.put(id2, p2);
        map.put(id3, p3);
        return map;
    }

    @Test
    public void teamShapeMeasuresLengthWidthCentroid() {
        TrackedMatch match = matchWithPlayers(player("h1", TeamSide.HOME), player("h2", TeamSide.HOME));
        TrackingFrame f = frame(1, 0.0, points("h1", new PitchPoint(-10.0, -5.0),
                "h2", new PitchPoint(10.0, 5.0)));
        TrackingAnalytics.TeamShape shape = TrackingAnalytics.teamShape(f, TeamSide.HOME, match);
        assertNotNull(shape);
        assertEquals(0.0, shape.centroid.x, 1e-9);
        assertEquals(0.0, shape.centroid.y, 1e-9);
        assertEquals(20.0, shape.length, 1e-9);
        assertEquals(10.0, shape.width, 1e-9);
        assertEquals(2, shape.playerCount);
    }

    @Test
    public void teamShapeReturnsNullWithNoPlayers() {
        TrackedMatch match = matchWithPlayers(player("h1", TeamSide.HOME));
        TrackingFrame f = frame(1, 0.0, Collections.<String, PitchPoint>emptyMap());
        assertNull(TrackingAnalytics.teamShape(f, TeamSide.HOME, match));
    }

    @Test
    public void convexHullDropsInteriorPoints() {
        List<PitchPoint> pts = Arrays.asList(
                new PitchPoint(0.0, 0.0), new PitchPoint(10.0, 0.0), new PitchPoint(10.0, 10.0),
                new PitchPoint(0.0, 10.0), new PitchPoint(5.0, 5.0));
        List<PitchPoint> hull = TrackingAnalytics.convexHull(pts);
        assertEquals(4, hull.size());
        boolean hasInterior = false;
        for (PitchPoint p : hull) {
            if (p.x == 5.0 && p.y == 5.0) hasInterior = true;
        }
        assertTrue(!hasInterior);
    }

    @Test
    public void speedsFromDisplacement() {
        TrackingFrame prev = frame(1, 0.0, points("h1", new PitchPoint(0.0, 0.0)));
        TrackingFrame cur = frame(2, 0.1, points("h1", new PitchPoint(1.0, 0.0)));
        Map<String, Double> speeds = TrackingAnalytics.speeds(prev, cur, 10.0);
        Double speed = speeds.get("h1");
        assertEquals(10.0, speed == null ? 0.0 : speed, 1e-9); // 1 m in 0.1 s
    }

    @Test
    public void distanceCoveredAccumulates() {
        List<TrackingFrame> frames = Arrays.asList(
                frame(1, 0.0, points("h1", new PitchPoint(0.0, 0.0))),
                frame(2, 0.1, points("h1", new PitchPoint(3.0, 4.0))),
                frame(3, 0.2, points("h1", new PitchPoint(3.0, 8.0))));
        assertEquals(9.0, TrackingAnalytics.distanceCovered(frames, "h1"), 1e-9);
    }

    @Test
    public void pressingSnapshotFiresWhenDefendersCloseIn() {
        TrackedMatch match = matchWithPlayers(
                player("carrier", TeamSide.HOME),
                player("d1", TeamSide.AWAY),
                player("d2", TeamSide.AWAY));
        TrackingFrame prev = frame(
                1, 0.0,
                points("carrier", new PitchPoint(0.0, 0.0),
                        "d1", new PitchPoint(8.0, 0.0),
                        "d2", new PitchPoint(9.0, 0.0)),
                new PitchPoint(0.0, 0.0), "carrier", TeamSide.HOME);
        TrackingFrame cur = frame(
                2, 0.1,
                points("carrier", new PitchPoint(0.0, 0.0),
                        "d1", new PitchPoint(2.0, 0.0),
                        "d2", new PitchPoint(4.0, 0.0)),
                new PitchPoint(0.0, 0.0), "carrier", TeamSide.HOME);
        TrackingAnalytics.PressingSnapshot snap = TrackingAnalytics.pressingSnapshot(prev, cur, match);
        assertNotNull(snap);
        assertEquals("carrier", snap.ballCarrierId);
        assertEquals(2.0, snap.nearestOpponentDistance == null ? 0.0 : snap.nearestOpponentDistance, 1e-9);
        // Nearest defender closed from 8 m to 2 m in 0.1 s = 60 m/s.
        assertEquals(60.0, snap.nearestOpponentClosingSpeed == null ? 0.0 : snap.nearestOpponentClosingSpeed, 1e-9);
        assertEquals(Arrays.asList("d1"), snap.pressersClose);
        assertEquals(Arrays.asList("d1", "d2"), snap.pressersWide);
        assertEquals(true, snap.pressTriggered);
    }

    @Test
    public void pressingSnapshotNeedsBall() {
        TrackedMatch match = matchWithPlayers(player("h1", TeamSide.HOME));
        TrackingFrame f = frame(1, 0.0, points("h1", new PitchPoint(0.0, 0.0)), null, null, null);
        assertNull(TrackingAnalytics.pressingSnapshot(null, f, match));
    }

    @Test
    public void derivedOffBallRunNeedsSustainedHighSpeedTowardsGoal() {
        TrackedMatch match = matchWithPlayers(player("runner", TeamSide.HOME), player("other", TeamSide.AWAY));
        // Runner sprints +x at 6 m/s for 1 s (10 fps): 10 frames.
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i <= 10; i++) {
            frames.add(frame(
                    (long) i, i * 0.1,
                    points("runner", new PitchPoint(-20.0 + i * 0.6, 0.0),
                            "other", new PitchPoint(30.0, 0.0)),
                    new PitchPoint(30.0, 0.0), null, null));
        }
        List<OffBallRun> runs = TrackingAnalytics.deriveOffBallRuns(frames, match);
        assertEquals(1, runs.size());
        OffBallRun run = runs.get(0);
        assertEquals("runner", run.playerId);
        assertEquals("derived", run.subtype);
        assertTrue((run.peakSpeedMps == null ? 0.0 : run.peakSpeedMps) >= 5.5);
        assertTrue(run.end.x > run.start.x); // towards the +x goal
    }

    @Test
    public void derivedOffBallRunIgnoresBallCarrier() {
        TrackedMatch match = matchWithPlayers(player("carrier", TeamSide.HOME));
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i <= 10; i++) {
            // Carrier sprints WITH the ball — not an off-ball run.
            PitchPoint point = new PitchPoint(-20.0 + i * 0.6, 0.0);
            frames.add(frame((long) i, i * 0.1, points("carrier", point), point, null, null));
        }
        assertEquals(0, TrackingAnalytics.deriveOffBallRuns(frames, match).size());
    }

    @Test
    public void pitchControlSplitsPitchBetweenTeams() {
        TrackedMatch match = matchWithPlayers(player("h1", TeamSide.HOME), player("a1", TeamSide.AWAY));
        TrackingFrame f = frame(
                1, 0.0,
                points("h1", new PitchPoint(-50.0, 0.0), "a1", new PitchPoint(50.0, 0.0)));
        TrackingAnalytics.PitchControlGrid grid = TrackingAnalytics.pitchControl(f, match, 10, 2);
        assertEquals(10, grid.cols);
        assertEquals(2, grid.rows);
        // Left half home, right half away.
        assertEquals(TeamSide.HOME, grid.owners.get(0).get(0));
        assertEquals(TeamSide.AWAY, grid.owners.get(0).get(9));
        assertTrue(grid.homeShare > 0.4 && grid.homeShare < 0.6);
        assertTrue(grid.awayShare > 0.4 && grid.awayShare < 0.6);
        assertEquals(TeamSide.HOME, grid.ownerAt(new PitchPoint(-40.0, 0.0)));
        assertEquals(TeamSide.AWAY, grid.ownerAt(new PitchPoint(40.0, 0.0)));
    }
}
