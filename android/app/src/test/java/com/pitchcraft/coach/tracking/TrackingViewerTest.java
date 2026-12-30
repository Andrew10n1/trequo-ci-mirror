package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
 * Viewer state-machine + render-model tests on synthetic frames.
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingViewerTest {

    private SnapshotInfo snapshot() {
        return new SnapshotInfo(
                TrackingSource.SKILLCORNER,
                "test",
                "2026-12-05",
                "2026-12-05",
                "MIT",
                "test",
                "test");
    }

    private TrackedMatch testMatch() {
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
                Arrays.asList(
                        new TrackedPlayer("h1", TeamSide.HOME, "H", 10, "H. One", "ST", true),
                        new TrackedPlayer("a1", TeamSide.AWAY, "A", 9, "A. One", "ST", true)),
                10.0,
                AttackDirection.PLUS_X,
                snapshot());
    }

    private List<TrackingFrame> frames(int n) {
        List<TrackingFrame> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Map<String, TrackedObject> players = new LinkedHashMap<>();
            players.put("h1", new TrackedObject(new PitchPoint(-10.0 + i, 0.0)));
            players.put("a1", new TrackedObject(new PitchPoint(10.0, 5.0)));
            out.add(new TrackingFrame(
                    100L + i,
                    i * 0.1,
                    1,
                    players,
                    new TrackedObject(new PitchPoint(-10.0 + i, 0.0)),
                    TeamSide.HOME,
                    "h1"));
        }
        return out;
    }

    private TrackingViewer.RenderPlayer findPlayer(List<TrackingViewer.RenderPlayer> players, String id) {
        for (TrackingViewer.RenderPlayer p : players) {
            if (p.playerId.equals(id)) return p;
        }
        return null;
    }

    @Test
    public void playAdvancesAndStopsAtLastFrame() {
        TrackingViewerState state = new TrackingViewerState(testMatch(), frames(10));
        assertEquals(0, state.frameIndex());
        state.play();
        assertTrue(state.playing());
        assertTrue(state.tick(100)); // 100 ms at 10 fps, 1x = 1 frame
        assertEquals(1, state.frameIndex());
        // 900 ms more reaches the end and stops.
        assertFalse(state.tick(900));
        assertEquals(9, state.frameIndex());
        assertFalse(state.playing());
    }

    @Test
    public void speedScalesAdvance() {
        TrackingViewerState state = new TrackingViewerState(testMatch(), frames(100));
        state.setSpeed(2.0);
        state.play();
        state.tick(100); // 100 ms at 10 fps * 2x = 2 frames
        assertEquals(2, state.frameIndex());
        state.setSpeed(0.5);
        state.tick(100); // 0.5 frames -> playhead 2.5 -> frame 2
        assertEquals(2, state.frameIndex());
        state.tick(100); // playhead 3.0
        assertEquals(3, state.frameIndex());
    }

    @Test
    public void scrubClampsAndPausesAtEnd() {
        TrackingViewerState state = new TrackingViewerState(testMatch(), frames(10));
        state.scrubTo(999);
        assertEquals(9, state.frameIndex());
        state.scrubTo(-5);
        assertEquals(0, state.frameIndex());
        state.play();
        state.scrubTo(9);
        assertFalse(state.playing());
    }

    @Test
    public void scrubToTimeFindsNearestFrame() {
        TrackingViewerState state = new TrackingViewerState(testMatch(), frames(10));
        state.scrubToTime(0.55); // frames at 0.5 and 0.6 — 0.5 is nearer
        assertEquals(5, state.frameIndex());
        assertEquals("0:00", state.clockLabel());
    }

    @Test
    public void stepForwardAndBackPausePlayback() {
        TrackingViewerState state = new TrackingViewerState(testMatch(), frames(10));
        state.play();
        state.stepForward();
        assertFalse(state.playing());
        assertEquals(1, state.frameIndex());
        state.stepBack();
        assertEquals(0, state.frameIndex());
        state.stepBack(); // already at 0 — stays
        assertEquals(0, state.frameIndex());
    }

    @Test
    public void playFromEndRestartsAtZero() {
        TrackingViewerState state = new TrackingViewerState(testMatch(), frames(10));
        state.scrubTo(9);
        state.play();
        assertEquals(0, state.frameIndex());
        assertTrue(state.playing());
    }

    @Test
    public void clockLabelFormatsMinutes() {
        assertEquals("0:00", TrackingViewerState.formatClock(0.0));
        assertEquals("0:07", TrackingViewerState.formatClock(7.4));
        assertEquals("1:05", TrackingViewerState.formatClock(65.0));
        assertEquals("45:00", TrackingViewerState.formatClock(2700.0));
    }

    @Test
    public void invalidSpeedIsRejected() {
        TrackingViewerState state = new TrackingViewerState(testMatch(), frames(10));
        boolean rejected = false;
        try {
            state.setSpeed(3.0);
        } catch (IllegalArgumentException e) {
            rejected = true;
        }
        assertTrue(rejected);
    }

    @Test
    public void renderModelCarriesPlayersBallAndHull() {
        TrackedMatch match = testMatch();
        TrackingViewerState state = new TrackingViewerState(match, frames(10));
        TrackingViewer.ViewerFrame viewerFrame = TrackingViewer.buildViewerFrame(state, null);
        assertEquals(100L, viewerFrame.frameIndex);
        assertEquals(2, viewerFrame.players.size());
        boolean hasCarrier = false;
        for (TrackingViewer.RenderPlayer p : viewerFrame.players) {
            if (p.isBallCarrier && p.playerId.equals("h1")) hasCarrier = true;
        }
        assertTrue(hasCarrier);
        assertEquals("H. One", findPlayer(viewerFrame.players, "h1").displayName);
        assertEquals(10, findPlayer(viewerFrame.players, "h1").shirtNumber.intValue());
        assertNotNull(viewerFrame.ball);
        // Two players per team -> hull needs >= 3 points, so no hulls.
        assertTrue(viewerFrame.hulls.isEmpty());
        assertEquals(TeamSide.HOME, viewerFrame.possessionTeam);
    }

    @Test
    public void renderModelShowsActiveRunArrows() {
        TrackedMatch match = testMatch();
        OffBallRun run = new OffBallRun(
                "r1", 1, 100L, 105L,
                0.0, 0.5,
                "a1", "A. One", TeamSide.AWAY,
                "run_ahead_of_the_ball",
                new PitchPoint(0.0, 0.0), new PitchPoint(10.0, 0.0),
                8.0);
        TrackingViewerState state = new TrackingViewerState(match, frames(10), Arrays.asList(run));
        TrackingViewer.ViewerFrame viewerFrame = TrackingViewer.buildViewerFrame(state, null);
        assertEquals(1, viewerFrame.runArrows.size());
        assertEquals("A. One", viewerFrame.runArrows.get(0).label);
        state.scrubTo(9); // frame 109 — run over
        TrackingViewer.ViewerFrame later = TrackingViewer.buildViewerFrame(state, null);
        assertTrue(later.runArrows.isEmpty());
    }

    @Test
    public void pitchControlOverlayOffByDefaultAndOnWhenEnabled() {
        TrackedMatch match = testMatch();
        TrackingViewerState state = new TrackingViewerState(match, frames(10));
        assertTrue(TrackingViewer.buildViewerFrame(state, null).pitchControlCells.isEmpty());
        state.setOverlay(TrackingViewerState.Overlay.PITCH_CONTROL, true);
        TrackingViewer.ViewerFrame withGrid = TrackingViewer.buildViewerFrame(state, null);
        assertTrue(!withGrid.pitchControlCells.isEmpty());
        assertTrue(withGrid.pitchControlHomeShare + withGrid.pitchControlAwayShare > 0.0);
    }
}
