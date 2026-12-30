package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane D physical/shape analytics on constructed motion, so the
 * expected numbers are exact: constant speed, sprint, accel/decel
 * ramps, gaps, ID-jump exclusion, extrapolated exclusion, team shape
 * with its visible-player denominator.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingPhysicalAnalyticsTest {

    private TrackedMatch match(TrackedPlayer... players) {
        return new TrackedMatch(TrackingSource.PITCH_REPLAY, "test", "Home", "Away",
                "H", "A", null, null, null, Pitch.STANDARD, Arrays.asList(players),
                10.0, AttackDirection.PLUS_X, null);
    }

    private TrackedPlayer player(String id, TeamSide team) {
        return new TrackedPlayer(id, team, team == TeamSide.HOME ? "H" : "A",
                null, null, null, true);
    }

    /** Frames at 10 fps; positions[i] is {x, y} per player id order. */
    private List<TrackingFrame> frames(String[] ids, double[][][] positions) {
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < positions.length; i++) {
            Map<String, TrackedObject> players = new LinkedHashMap<>();
            for (int p = 0; p < ids.length; p++) {
                players.put(ids[p], new TrackedObject(
                        new PitchPoint(positions[i][p][0], positions[i][p][1])));
            }
            frames.add(new TrackingFrame(i, i * 0.1, 1, players, null, null, null));
        }
        return frames;
    }

    private TrackingPhysicalAnalytics.PlayerLine lineFor(
            TrackingPhysicalAnalytics.Report report, String id) {
        for (TrackingPhysicalAnalytics.PlayerLine line : report.players) {
            if (line.playerId.equals(id)) return line;
        }
        return null;
    }

    @Test
    public void constantHighSpeedRunIsExact() {
        // 6 m/s for 2 s at 10 fps: 12 m, all high-speed, no sprint.
        double[][][] positions = new double[21][1][2];
        for (int i = 0; i < 21; i++) {
            positions[i][0][0] = -20.0 + 0.6 * i;
            positions[i][0][1] = 0.0;
        }
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames(new String[]{"1"}, positions),
                match(player("1", TeamSide.HOME)),
                TrackingAnalytics.allFrames(), true);
        TrackingPhysicalAnalytics.PlayerLine line = lineFor(report, "1");
        assertEquals(12.0, line.distanceM, 1e-9);
        assertEquals(12.0, line.highSpeedDistanceM, 1e-9);
        assertEquals(0.0, line.sprintDistanceM, 1e-9);
        assertEquals(6.0, line.topSpeedSmoothedMps, 1e-9);
        assertEquals(6.0, line.topSpeedRawMps, 1e-9);
        assertEquals(1, line.highSpeedEfforts);
        assertEquals(0, line.sprintEfforts);
        assertEquals(0, line.accelCount);
        assertEquals(0, line.decelCount);
        assertEquals(2.0, line.trackedSeconds, 1e-9);
        assertEquals(1.0, line.coverage, 1e-9);
        assertTrue(report.speedReliable);
        assertEquals(10.0, report.effectiveFps, 1e-9);
        assertTrue(line.lineEn().contains("Descriptive for this window only"));
        assertTrue(line.lineDe().contains("beschreibend"));
    }

    @Test
    public void sprintEffortCountsOnce() {
        // 8 m/s for 1 s: 8 m sprint distance, one sprint effort.
        double[][][] positions = new double[11][1][2];
        for (int i = 0; i < 11; i++) {
            positions[i][0][0] = -10.0 + 0.8 * i;
        }
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames(new String[]{"1"}, positions),
                match(player("1", TeamSide.HOME)),
                TrackingAnalytics.allFrames(), true);
        TrackingPhysicalAnalytics.PlayerLine line = lineFor(report, "1");
        assertEquals(8.0, line.sprintDistanceM, 1e-9);
        assertEquals(1, line.sprintEfforts);
        assertEquals(8.0, line.topSpeedSmoothedMps, 1e-9);
    }

    @Test
    public void shortBurstIsNotAnEffort() {
        // 8 m/s for 0.3 s only: below the 0.5 s effort floor.
        double[][][] positions = new double[4][1][2];
        for (int i = 0; i < 4; i++) {
            positions[i][0][0] = 0.8 * i;
        }
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames(new String[]{"1"}, positions),
                match(player("1", TeamSide.HOME)),
                TrackingAnalytics.allFrames(), true);
        assertEquals(0, lineFor(report, "1").sprintEfforts);
        assertEquals(2.4, lineFor(report, "1").sprintDistanceM, 1e-9);
    }

    @Test
    public void accelAndDecelRampsCountOnceEach() {
        // Player 1: x = 2.5 t^2 (a = +5 m/s^2). Player 2: x = 5t - 2.5 t^2
        // (a = -5 m/s^2). One episode each at the 2.5 m/s^2 threshold.
        double[][][] positions = new double[11][2][2];
        for (int i = 0; i < 11; i++) {
            double t = i * 0.1;
            positions[i][0][0] = 2.5 * t * t;
            positions[i][1][0] = 5.0 * t - 2.5 * t * t;
            positions[i][1][1] = 5.0;
        }
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames(new String[]{"1", "2"}, positions),
                match(player("1", TeamSide.HOME), player("2", TeamSide.AWAY)),
                TrackingAnalytics.allFrames(), true);
        assertEquals(1, lineFor(report, "1").accelCount);
        assertEquals(0, lineFor(report, "1").decelCount);
        assertEquals(1, lineFor(report, "2").decelCount);
        assertEquals(0, lineFor(report, "2").accelCount);
    }

    @Test
    public void gapBreaksTrackAndJumpIsExcludedAndCounted() {
        List<TrackingFrame> frames = new ArrayList<>();
        double[][] samples = {
                {0.0, 0.0}, {0.1, 0.6},          // 6 m/s segment
                {3.0, 10.0}, {3.1, 10.6},        // gap, then 6 m/s
                {3.2, 15.6},                     // 50 m/s jump: excluded
                {3.3, 16.2}};                    // 6 m/s again
        for (int i = 0; i < samples.length; i++) {
            Map<String, TrackedObject> players = new LinkedHashMap<>();
            players.put("1", new TrackedObject(new PitchPoint(samples[i][1], 0)));
            frames.add(new TrackingFrame(i, samples[i][0], 1, players,
                    null, null, null));
        }
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames, match(player("1", TeamSide.HOME)),
                TrackingAnalytics.allFrames(), true);
        TrackingPhysicalAnalytics.PlayerLine line = lineFor(report, "1");
        assertEquals(1.8, line.distanceM, 1e-9);
        assertEquals(1, line.gapsSkipped);
        assertEquals(1, line.jumpSegmentsExcluded);
        assertEquals(5.0, line.jumpDistanceExcludedM, 1e-9);
        assertEquals(6.0, line.topSpeedRawMps, 1e-9);
    }

    @Test
    public void extrapolatedPositionsNeverCount() {
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            Map<String, TrackedObject> players = new LinkedHashMap<>();
            players.put("1", new TrackedObject(new PitchPoint(0.6 * i, 0)));
            // Player 2 only ever extrapolated, sprinting on paper.
            players.put("2", new TrackedObject(new PitchPoint(0.9 * i, 5),
                    false, null));
            frames.add(new TrackingFrame(i, i * 0.1, 1, players, null, null, null));
        }
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames, match(player("1", TeamSide.HOME), player("2", TeamSide.AWAY)),
                TrackingAnalytics.allFrames(), true);
        assertEquals(1, report.players.size());
        assertEquals("1", report.players.get(0).playerId);
    }

    @Test
    public void teamShapeLineAndSpaceAreExactOnSymmetricFrame() {
        // Home rectangle x in [-40,-20], y in [-10,10]; away mirrored.
        String[] ids = {"1", "2", "3", "4", "5", "6", "7", "8"};
        double[][] home = {{-40, -10}, {-40, 10}, {-20, -10}, {-20, 10}};
        double[][] away = {{40, -10}, {40, 10}, {20, -10}, {20, 10}};
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Map<String, TrackedObject> players = new LinkedHashMap<>();
            for (int p = 0; p < 4; p++) {
                players.put(ids[p], new TrackedObject(
                        new PitchPoint(home[p][0], home[p][1])));
                players.put(ids[p + 4], new TrackedObject(
                        new PitchPoint(away[p][0], away[p][1])));
            }
            // Ball on a home player: home in possession every frame.
            frames.add(new TrackingFrame(i, i * 0.1, 1, players,
                    new TrackedObject(new PitchPoint(-40, -10)), null, null));
        }
        TrackedMatch match = match(
                player("1", TeamSide.HOME), player("2", TeamSide.HOME),
                player("3", TeamSide.HOME), player("4", TeamSide.HOME),
                player("5", TeamSide.AWAY), player("6", TeamSide.AWAY),
                player("7", TeamSide.AWAY), player("8", TeamSide.AWAY));
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames, match, TrackingAnalytics.allFrames(), true);
        TrackingPhysicalAnalytics.TeamLine homeLine = report.home;
        assertEquals(20, homeLine.framesUsed);
        assertEquals(4.0, homeLine.meanVisible, 1e-9);
        assertEquals(-30.0, homeLine.centroidX, 1e-9);
        assertEquals(0.0, homeLine.centroidY, 1e-9);
        assertEquals(20.0, homeLine.meanWidthM, 1e-9);
        assertEquals(20.0, homeLine.meanLengthM, 1e-9);
        assertEquals(Math.hypot(10, 10), homeLine.meanCompactnessM, 1e-9);
        assertEquals(400.0, homeLine.meanHullAreaM2, 1e-9);
        // Deepest four mean x = -30; home attacks +x, own goal at -52.5.
        assertEquals(22.5, homeLine.defensiveLineHeightM, 1e-9);
        assertEquals(20, homeLine.lineFramesUsed);
        assertEquals(20, homeLine.withBallFrames);
        assertEquals(0, homeLine.withoutBallFrames);
        assertTrue(Double.isNaN(homeLine.compactnessWithoutBallM));
        // Symmetric frame: space share near half for both sides.
        assertTrue(homeLine.spaceControlShare > 0.45
                && homeLine.spaceControlShare < 0.55);
        assertTrue(report.away.spaceControlShare > 0.45
                && report.away.spaceControlShare < 0.55);
        assertTrue(homeLine.spaceFramesSampled > 0);
        assertTrue(homeLine.lineEn(true).contains("visible players/frame"));
    }

    @Test
    public void lineHeightRefusedWhenDirectionUnstated() {
        String[] ids = {"1", "2", "3", "4"};
        double[][][] positions = new double[5][4][2];
        double[][] home = {{-40, -10}, {-40, 10}, {-20, -10}, {-20, 10}};
        for (int i = 0; i < 5; i++) {
            for (int p = 0; p < 4; p++) {
                positions[i][p][0] = home[p][0];
                positions[i][p][1] = home[p][1];
            }
        }
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames(ids, positions),
                match(player("1", TeamSide.HOME), player("2", TeamSide.HOME),
                        player("3", TeamSide.HOME), player("4", TeamSide.HOME)),
                TrackingAnalytics.allFrames(), false);
        assertTrue(Double.isNaN(report.home.defensiveLineHeightM));
        assertEquals(-30.0, report.home.deepestFourMeanX, 1e-9);
        assertTrue(report.home.lineEn(false)
                .contains("attacking direction not stated"));
        assertFalse(report.directionKnown);
    }

    @Test
    public void slowSamplingFlagsSpeedUnreliable() {
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Map<String, TrackedObject> players = new LinkedHashMap<>();
            players.put("1", new TrackedObject(new PitchPoint(i * 3.0, 0)));
            frames.add(new TrackingFrame(i, i * 0.5, 1, players, null, null, null));
        }
        TrackingPhysicalAnalytics.Report report = TrackingPhysicalAnalytics.compute(
                frames, match(player("1", TeamSide.HOME)),
                TrackingAnalytics.allFrames(), true);
        assertEquals(0.5, report.medianDtS, 1e-9);
        assertFalse(report.speedReliable);
        assertTrue(report.methodNoteEn().contains("unreliable"));
        assertTrue(report.methodNoteDe().contains("unzuverlässig"));
    }
}
