package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Possession, passes, heatmaps and trails on tracking frames, plus the honesty
 * rules they share: observed positions only, usable frames only, no shape below
 * three non-collinear players.
 *
 * Fixture: ball fixed near the home goal area, home 7 (who is extrapolated in
 * frame 1), home 8, away 9, frame 3 an unusable stretch, and frames 8 and 10
 * separated by a gap.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingClipAnalyticsTest {

    private static final TrackingAnalytics.FrameUse USABLE = frameIndex -> frameIndex != 3;

    @Test
    public void possessionTakesTheNearestObservedPlayer() {
        List<TrackingFrame> frames = frames();
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames, match(), USABLE);

        assertEquals(9, frames.size());
        // Frame 3 is unusable, so it is skipped rather than counted as play.
        assertEquals(1, summary.skippedFrames);
        assertEquals(8, summary.frames.size());
        assertEquals("7", readingAt(summary, 0).playerId);
        assertEquals(TeamSide.HOME, readingAt(summary, 0).team);
    }

    @Test
    public void extrapolatedNearestPlayerNeverOwnsTheBall() {
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames(), match(), USABLE);
        // Frame 1: home 7 sits 0.2 m from the ball but is extrapolated, so the
        // observed away 9 at 0.1 m owns it instead.
        TrackingAnalytics.PossessionFrame frameOne = readingAt(summary, 1);
        assertEquals("9", frameOne.playerId);
        assertEquals(TeamSide.AWAY, frameOne.team);
    }

    @Test
    public void equalDistanceIsOwnedByNobody() {
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames(), match(), USABLE);
        // Frame 2: home 7 and away 9 are both 0.5 m from the ball.
        assertNull(readingAt(summary, 2).playerId);
        assertNull(readingAt(summary, 2).team);
        assertFalse(readingAt(summary, 2).owned());
    }

    @Test
    public void looseBallIsNotHandedToATeam() {
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames(), match(), USABLE);
        // Frame 4: the ball is at (10,10), nobody within 2.5 m.
        assertNull(readingAt(summary, 4).playerId);
        assertEquals(2, summary.unownedFrames);
    }

    @Test
    public void shareUsesOwnedFramesOnly() {
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames(), match(), USABLE);
        // Home owns frames 0, 5, 6, 8 and 10; away owns frame 1.
        assertEquals(5, summary.homeFrames);
        assertEquals(1, summary.awayFrames);
        // 5 home / (5 + 1) and 1 / 6: unowned frames are not a team.
        assertEquals(5.0 / 6.0, summary.homeShare, 1e-9);
        assertEquals(1.0 / 6.0, summary.awayShare, 1e-9);
    }

    @Test
    public void passesAreSameTeamAndTightlyAdjacent() {
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames(), match(), USABLE);

        assertEquals("one same-team change: 7 -> 8 in frame 6",
                1, summary.passes.size());
        TrackingAnalytics.PassEvent pass = summary.passes.get(0);
        assertEquals(6L, pass.frameIndex);
        assertEquals(TeamSide.HOME, pass.team);
        assertEquals("7", pass.fromPlayerId);
        assertEquals("8", pass.toPlayerId);
        assertFalse(pass.turnover);

        // Frames 8 and 10 are not consecutive, so they cannot make a pass.
        for (TrackingAnalytics.PassEvent event : summary.passes) {
            assertTrue(event.frameIndex != 10L);
        }
        assertEquals(1, summary.passCount(TeamSide.HOME));
        assertEquals(0, summary.passCount(TeamSide.AWAY));
    }

    @Test
    public void changeOfTeamIsATurnoverNotAPass() {
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames(), match(), USABLE);
        assertEquals(1, summary.turnovers.size());
        TrackingAnalytics.PassEvent turnover = summary.turnovers.get(0);
        assertEquals(1L, turnover.frameIndex);
        assertEquals(TeamSide.HOME, turnover.team);
        assertEquals("7", turnover.fromPlayerId);
        assertEquals("9", turnover.toPlayerId);
        assertEquals(1, summary.turnoverCount(TeamSide.HOME));
    }

    @Test
    public void noReadingCrossesAnUnusableStretch() {
        TrackingAnalytics.PossessionSummary usableOnly =
                TrackingAnalytics.possession(frames(), match(), USABLE);
        TrackingAnalytics.PossessionSummary everything =
                TrackingAnalytics.possession(frames(), match(), TrackingAnalytics.allFrames());
        assertEquals(1, usableOnly.skippedFrames);
        assertEquals(0, everything.skippedFrames);
        assertEquals(8, usableOnly.frames.size());
        assertEquals(9, everything.frames.size());
        // Frame 2 is unowned and frame 3 is unusable, so the usable run has no
        // pass from frame 2 to frame 4.
        for (TrackingAnalytics.PassEvent event : usableOnly.passes) {
            assertTrue(event.frameIndex != 4L);
        }
    }

    @Test
    public void heatmapGridIsThreeMetreCellsOnTheCanonicalPitch() {
        TrackingAnalytics.Heatmap heatmap =
                TrackingAnalytics.heatmap(frames(), match(), USABLE);
        // ceil(105 / 3) = 35 columns, ceil(68 / 3) = 23 rows.
        assertEquals(35, heatmap.cols);
        assertEquals(23, heatmap.rows);

        // Home at x=-4.5, y=0 lands in col 16, row 11: frames 0, 2 and 4 are the
        // observed, usable samples there (frame 1 is extrapolated, 3 unusable).
        assertEquals(3, heatmap.count(TeamSide.HOME, 16, 11));
        // Away lands there twice: 9 at -4.1 (frame 1) and -3.5 (frame 2).
        assertEquals(2, heatmap.count(TeamSide.AWAY, 16, 11));
        // Ball at (-4, 0) lands in the same cell, three usable frames.
        assertEquals(3, heatmap.ball[11 * heatmap.cols + 16]);
    }

    @Test
    public void heatmapCountsOffPitchInsteadOfClampingIt() {
        List<TrackingFrame> frames = new ArrayList<>();
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        players.put("7", at(60.0, 0.0, true));
        frames.add(new TrackingFrame(0, 0.0, 1, players, null, null, null));

        TrackingAnalytics.Heatmap heatmap =
                TrackingAnalytics.heatmap(frames, match(), TrackingAnalytics.allFrames());
        assertEquals(1, heatmap.offPitchSamples);
        assertEquals(0, heatmap.homeSamples);
        assertEquals(-1, heatmap.peakIndex(TeamSide.HOME));
        assertEquals(0.0, heatmap.peakShare(TeamSide.HOME), 1e-9);
    }

    @Test
    public void trailsKeepObservedUsablePointsOnly() {
        List<TrackingAnalytics.Trail> trails =
                TrackingAnalytics.trails(frames(), match(), 6, 3.0, USABLE);
        assertEquals(3, trails.size());
        // Sorted by track id: 7, 8, 9.
        assertEquals("7", trails.get(0).playerId);
        assertEquals("8", trails.get(1).playerId);
        assertEquals("9", trails.get(2).playerId);

        // Home 7: frames 0, 2, 4 and 5 (frame 1 extrapolated, frame 3 unusable).
        assertEquals(4, trails.get(0).points.size());
        assertEquals(TeamSide.HOME, trails.get(0).team);
        assertEquals(-4.5, trails.get(0).points.get(0).x, 1e-9);
        assertEquals(0.5, trails.get(0).points.get(3).x, 1e-9);
        // Away 9: frames 0, 1, 2, 4, 5 and 6 — nine is present in every frame
        // until the window ends at frame 6.
        assertEquals(6, trails.get(2).points.size());
    }

    @Test
    public void trailWindowFollowsTheFrameRate() {
        // 0.04 s at 25 fps = a 1-frame window, so frames 5 and 6 are inside it:
        // home 7 appears once (frame 5), home 8 once (frame 6) and away 9 twice.
        List<TrackingAnalytics.Trail> trails =
                TrackingAnalytics.trails(frames(), match(), 6, 0.04, USABLE);
        assertEquals(3, trails.size());
        assertEquals("7", trails.get(0).playerId);
        assertEquals(1, trails.get(0).points.size());
        assertEquals(0.5, trails.get(0).points.get(0).x, 1e-9);
        assertEquals("9", trails.get(2).playerId);
        assertEquals(2, trails.get(2).points.size());
        assertEquals(8.0, trails.get(2).points.get(1).x, 1e-9);
        assertEquals(25.0, TrackingAnalytics.estimateFps(frames()), 1e-9);
    }

    @Test
    public void shapeNeedsThreeNonCollinearPlayers() {
        assertTrue(TrackingAnalytics.drawableHull(List.of(
                at(0, 0, true).point, at(1, 0, true).point, at(2, 0, true).point)).isEmpty());
        assertTrue(TrackingAnalytics.drawableHull(List.of(
                at(0, 0, true).point, at(1, 0, true).point)).isEmpty());
        assertEquals(4, TrackingAnalytics.drawableHull(List.of(
                at(-10, -10, true).point, at(10, -10, true).point,
                at(10, 10, true).point, at(-10, 10, true).point)).size());
    }

    // --------------------------------------------------------------- fixtures --

    /** Reading for an absolute frame index; the summary list skips unusable frames. */
    private static TrackingAnalytics.PossessionFrame readingAt(
            TrackingAnalytics.PossessionSummary summary, long frameIndex) {
        for (TrackingAnalytics.PossessionFrame reading : summary.frames) {
            if (reading.frameIndex == frameIndex) {
                return reading;
            }
        }
        throw new AssertionError("no possession reading for frame " + frameIndex);
    }

    private static List<TrackingFrame> frames() {
        List<TrackingFrame> frames = new ArrayList<>();
        frames.add(frame(0, -4.0, 0.0, at(-4.5, 0.0, true), at(4.0, 0.0, true)));
        frames.add(frame(1, -4.0, 0.0, at(-4.2, 0.0, false), at(-4.1, 0.0, true)));
        frames.add(frame(2, -4.0, 0.0, at(-4.5, 0.0, true), at(-3.5, 0.0, true)));
        frames.add(frame(3, -4.0, 0.0, at(-4.5, 0.0, true), at(4.0, 0.0, true)));
        frames.add(frame(4, 10.0, 10.0, at(-4.5, 0.0, true), at(4.0, 0.0, true)));
        frames.add(frame(5, 0.0, 0.0, at(0.5, 0.0, true), at(8.0, 0.0, true)));
        frames.add(homeEightFrame(6, -0.5, 8.0));
        frames.add(frame(8, 0.0, 0.0, at(0.5, 0.0, true), at(8.0, 0.0, true)));
        frames.add(homeEightFrame(10, -0.5, 8.0));
        return frames;
    }

    private static TrackingFrame frame(long index, double ballX, double ballY,
                                       TrackedObject homeSeven, TrackedObject awayNine) {
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        players.put("7", homeSeven);
        players.put("9", awayNine);
        return new TrackingFrame(index, index * 0.04, 1, players,
                new TrackedObject(new PitchPoint(ballX, ballY), true, null), null, null);
    }

    private static TrackingFrame homeEightFrame(long index, double eightX, double nineX) {
        Map<String, TrackedObject> players = new LinkedHashMap<>();
        players.put("8", at(eightX, 0.0, true));
        players.put("9", at(nineX, 0.0, true));
        return new TrackingFrame(index, index * 0.04, 1, players,
                new TrackedObject(new PitchPoint(0.0, 0.0), true, null), null, null);
    }

    private static TrackedObject at(double x, double y, boolean observed) {
        return new TrackedObject(new PitchPoint(x, y), observed, null);
    }

    private static TrackedMatch match() {
        List<TrackedPlayer> players = new ArrayList<>();
        players.add(new TrackedPlayer("7", TeamSide.HOME, null, null, null, null, false));
        players.add(new TrackedPlayer("8", TeamSide.HOME, null, null, null, null, false));
        players.add(new TrackedPlayer("9", TeamSide.AWAY, null, null, null, null, false));
        return new TrackedMatch(TrackingSource.PITCH_REPLAY, null, "Home FC", "Away FC",
                null, null, null, null, null, Pitch.STANDARD, players, 25.0,
                AttackDirection.PLUS_X,
                new SnapshotInfo(TrackingSource.PITCH_REPLAY, "unit-test clip", null, null,
                        "MIT", "unit test", null));
    }
}
