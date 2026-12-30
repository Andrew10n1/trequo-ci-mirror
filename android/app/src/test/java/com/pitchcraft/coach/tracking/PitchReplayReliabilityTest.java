package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Phase 3 elite reliability gates: import validation with counted refusals,
 * event+tracking sync withholding (never edge-clamping), velocity pitch
 * control labelling/gating, and complete replay controls. Synthetic ground
 * truth throughout; no provider data, no fabricated tracking.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PitchReplayReliabilityTest {

    private static void assertContains(String haystack, String needle) {
        assertTrue("expected <" + needle + "> in <" + haystack + ">",
                haystack != null && haystack.contains(needle));
    }

    private static TrackedMatch match(int home, int away) {
        List<TrackedPlayer> players = new ArrayList<>();
        for (int i = 0; i < home; i++) {
            players.add(new TrackedPlayer("h" + i, TeamSide.HOME, "home", i + 1,
                    "H" + i, i == 0 ? "TW" : "", true));
        }
        for (int i = 0; i < away; i++) {
            players.add(new TrackedPlayer("a" + i, TeamSide.AWAY, "away", i + 1,
                    "A" + i, i == 0 ? "TW" : "", true));
        }
        return new TrackedMatch(TrackingSource.SKILLCORNER, "synthetic", "Home",
                "Away", "home", "away", "", null, null, Pitch.STANDARD, players,
                10.0, AttackDirection.PLUS_X, null);
    }

    private static TrackingFrame frame(long idx, double t, int period,
                                       int home, int away) {
        Map<String, TrackedObject> objects = new LinkedHashMap<>();
        for (int i = 0; i < home; i++) {
            objects.put("h" + i, new TrackedObject(
                    new PitchPoint(-40 + i * 3, -20 + i * 4)));
        }
        for (int i = 0; i < away; i++) {
            objects.put("a" + i, new TrackedObject(
                    new PitchPoint(40 - i * 3, -20 + i * 4)));
        }
        return new TrackingFrame(idx, t, period, objects,
                new TrackedObject(new PitchPoint(0, 0)), null, null);
    }

    // ---------------------------------------------------------- pitch control

    @Test
    public void nearestIsLabelledVoronoiNeverPitchControl() {
        PitchControlModel.Result result = PitchControlModel.compute(
                frame(0, 0, 1, 11, 11), null, match(11, 11),
                PitchControlModel.Mode.NEAREST, 21, 14,
                new PitchControlModel.Buffer());
        assertContains(result.readout(false), "Voronoi");
        assertContains(result.readout(false), "not pitch control");
        assertContains(result.readout(true), "keine Raumkontrolle");
    }

    @Test
    public void velocityUnknownIsStatedNotImplied() {
        PitchControlModel.Result result = PitchControlModel.compute(
                frame(0, 0, 1, 11, 11), null, match(11, 11),
                PitchControlModel.Mode.VELOCITY, 21, 14,
                new PitchControlModel.Buffer());
        assertEquals(0, result.velocityKnown);
        assertContains(result.readout(false), "velocity unknown");
    }

    @Test
    public void glitchStaleAndCrossPeriodVelocitiesRefused() {
        TrackedMatch match = match(11, 11);
        PitchControlModel.Buffer buffer = new PitchControlModel.Buffer();
        Map<String, TrackedObject> moved =
                new LinkedHashMap<>(frame(1, 0.1, 1, 11, 11).players);
        moved.put("h5", new TrackedObject(new PitchPoint(20, 0)));
        PitchControlModel.Result glitch = PitchControlModel.compute(
                new TrackingFrame(1, 0.1, 1, moved, null, null, null),
                frame(0, 0, 1, 11, 11), match,
                PitchControlModel.Mode.VELOCITY, 21, 14, buffer);
        assertTrue(glitch.velocityGlitchExcluded >= 1);

        PitchControlModel.Result stale = PitchControlModel.compute(
                frame(2, 5, 1, 11, 11), frame(1, 0, 1, 11, 11), match,
                PitchControlModel.Mode.VELOCITY, 21, 14, buffer);
        assertEquals(0, stale.velocityKnown);

        PitchControlModel.Result crossPeriod = PitchControlModel.compute(
                frame(2, 0.1, 2, 11, 11), frame(1, 0, 1, 11, 11), match,
                PitchControlModel.Mode.VELOCITY, 21, 14, buffer);
        assertEquals(0, crossPeriod.velocityKnown);
    }

    @Test
    public void impossiblyManyObservedIsNotQuotable() {
        PitchControlModel.Result result = PitchControlModel.compute(
                frame(0, 0, 1, 12, 11), null, match(12, 11),
                PitchControlModel.Mode.VELOCITY, 21, 14,
                new PitchControlModel.Buffer());
        assertFalse(result.sufficient);
        assertContains(result.readout(false), "detection/ID error");
    }

    @Test
    public void spaceChangeGates() {
        TrackedMatch match = match(11, 11);
        PitchControlModel.Buffer buffer = new PitchControlModel.Buffer();
        PitchControlModel.Result full = PitchControlModel.compute(
                frame(0, 0, 1, 11, 11), null, match,
                PitchControlModel.Mode.VELOCITY, 21, 14, buffer);
        PitchControlModel.Result sparse = PitchControlModel.compute(
                frame(0, 0, 1, 3, 3), null, match,
                PitchControlModel.Mode.VELOCITY, 21, 14, buffer);
        PitchControlModel.Result nearest = PitchControlModel.compute(
                frame(0, 0, 1, 11, 11), null, match,
                PitchControlModel.Mode.NEAREST, 21, 14, buffer);
        assertFalse(PitchControlModel.spaceChange(sparse, full, 5).quotable);
        assertFalse(PitchControlModel.spaceChange(nearest, full, 5).quotable);
        assertFalse(PitchControlModel.spaceChange(full, full, -1).quotable);
        // Same frame quoted as a 5 s change is invented elapsed time.
        assertFalse(PitchControlModel.spaceChange(full, full, 5).quotable);
        PitchControlModel.Result later = PitchControlModel.compute(
                frame(50, 5, 1, 11, 11), null, match,
                PitchControlModel.Mode.VELOCITY, 21, 14, buffer);
        assertTrue(PitchControlModel.spaceChange(full, later, 5).quotable);
    }

    // ------------------------------------------------------------------- sync

    private static List<TrackingFrame> ballFrames(int count, double fps) {
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            frames.add(new TrackingFrame(i, i / fps, 1, new LinkedHashMap<>(),
                    new TrackedObject(new PitchPoint(-40 + 0.4 * i, 0)),
                    null, null));
        }
        return frames;
    }

    private static TrackingEvent event(String id, int period, double t) {
        return new TrackingEvent(id, period, t, "Pass", null, TeamSide.HOME,
                null, null, null, null, null, null);
    }

    @Test
    public void syncWithholdsUnreliableWithCountsNeverClamps() {
        ReplaySync sync = new ReplaySync(ballFrames(100, 10), List.of(
                event("in", 1, 5.0),
                event("after", 1, 60.0),
                event("in", 1, 6.0),
                event("badperiod", 9, 5.0),
                event("p2", 2, 5.0)), 0);
        ReplaySync.Reliability reliability = sync.reliability();
        assertEquals(1, reliability.placed);
        assertEquals(1, reliability.withheldOutside);
        assertEquals(1, reliability.withheldDuplicate);
        assertEquals(1, reliability.withheldInvalid);
        assertEquals(1, reliability.withheldNoPeriod);
        assertTrue(reliability.combinedAllowed);
        for (ReplaySync.Marker marker : sync.markers()) {
            if (marker.event.id.equals("after")) {
                assertEquals(-1, marker.position);
                assertFalse(marker.reliable);
                assertContains(marker.withholdNote(false), "withheld");
            }
        }
        assertContains(sync.syncNote(false), "withheld");
        assertContains(sync.syncNote(false), "never guessed");
    }

    @Test
    public void offsetEstimateRefusedWhenBallNeverNear() {
        List<TrackingEvent> far = new ArrayList<>();
        for (int k = 0; k < 5; k++) {
            far.add(new TrackingEvent("f" + k, 1, 2.0 + k, "Pass", null,
                    TeamSide.HOME, null, null, new PitchPoint(50, 30), null,
                    null, null));
        }
        ReplaySync.OffsetEstimate estimate =
                new ReplaySync(ballFrames(100, 10), far, 0).estimateOffset();
        assertEquals(0, estimate.used);
        assertFalse(estimate.reliable);
        assertContains(estimate.note(false), "refused");
    }

    @Test
    public void offsetClampedToCoachRange() {
        assertEquals(ReplaySync.MAX_OFFSET_S,
                new ReplaySync(ballFrames(10, 10), List.of(), 9999)
                        .offsetSeconds(), 1e-9);
    }

    // ------------------------------------------------------------ clip import

    private static String clipJson(String frames) {
        return "{\"contract\":\"trequo.tracking-clip/1\","
                + "\"fromContract\":\"pitch-replay/match.json@1\","
                + "\"formatVersion\":1,\"fps\":25,\"nFrames\":10,"
                + "\"pitch\":{\"length\":105,\"width\":68},\"source\":\"test\","
                + "\"home\":{\"name\":\"H\",\"colour\":\"#E8B33D\"},"
                + "\"away\":{\"name\":\"A\",\"colour\":\"#7FB2E5\"},"
                + "\"segments\":[{\"startFrame\":0,\"endFrame\":9,"
                + "\"usable\":true}],\"frames\":[" + frames + "]}";
    }

    private static String fr(int f, double t, String tracks) {
        return "{\"frame\":" + f + ",\"t\":" + t + ",\"tracks\":[" + tracks + "]}";
    }

    private static String tr(int id, String role, double x, double y) {
        return "{\"id\":" + id + ",\"role\":\"" + role + "\",\"x\":" + x
                + ",\"y\":" + y + ",\"observed\":true}";
    }

    private static void assertClipRefused(String json, String contains) {
        try {
            PitchReplayClip.parse(json);
            fail("clip should have been refused: " + contains);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(contains));
        }
    }

    @Test
    public void clipValidationCountedRefusals() {
        assertClipRefused(clipJson(fr(0, 0, tr(1, "home", 500, 0))),
                "outside pitch");
        assertClipRefused(clipJson(fr(0, 0,
                "{\"id\":1,\"role\":\"home\",\"x\":0,\"y\":0,\"observed\":true,"
                        + "\"confidence\":1.7}")), "confidence");
        assertClipRefused(clipJson(fr(0, 0, tr(1, "home", -10, 0)) + ","
                + fr(1, 0.04, tr(1, "away", 10, 0))), "role flip");
        assertClipRefused(clipJson(fr(0, 0, tr(-3, "home", 0, 0))),
                "negative track id");
        assertClipRefused(clipJson(fr(0, 1.0, tr(1, "home", 0, 0)) + ","
                + fr(1, 0.5, tr(1, "home", 0, 0))), "timestamp");
        assertClipRefused(clipJson(fr(0, 0, tr(1, "home", 0, 0)) + ","
                + fr(1, 30.0, tr(1, "home", 0, 0))), "sampling");
        StringBuilder many = new StringBuilder();
        for (int i = 1; i <= 12; i++) {
            if (i > 1) many.append(',');
            many.append(tr(i, "home", -40 + i, 0));
        }
        assertClipRefused(clipJson(fr(0, 0, many.toString())), "more than 11");
    }

    @Test
    public void clipPeriodFieldAndClockReset() {
        String json = clipJson(
                "{\"frame\":0,\"period\":1,\"t\":2700,\"tracks\":["
                        + tr(1, "home", 0, 0) + "]},"
                        + "{\"frame\":1,\"period\":2,\"t\":0.04,\"tracks\":["
                        + tr(1, "home", 0, 0) + "]}");
        PitchReplayClip.Clip clip = PitchReplayClip.parse(json);
        assertEquals(1, clip.frames.get(0).period);
        assertEquals(2, clip.frames.get(1).period);
    }

    @Test
    public void csvVisibilityAndIdentityGates() {
        String csv = "frame,team,player,x,y,t,observed,period\n"
                + "0,home,h1,-10,0,0,true,1\n0,away,a1,10,0,0,true,1\n"
                + "1,home,h1,-9,0,0.04,false,1\n1,away,a1,10,0,0.04,true,1\n"
                + "5,home,h1,-5,0,0.2,true,1\n5,away,a1,10,0,0.2,true,1\n";
        TrackingImport.Result result = TrackingImport.fromCsv(csv, "x.csv");
        assertContains(result.reading, "3 missing frame");
        assertCsvRefused("frame,team,player,x,y,observed\n0,home,h1,0,0,maybe\n",
                "observed must be");
        assertCsvRefused("frame,team,player,x,y\n0,home,h1,0,0\n0,home,h1,1,0\n",
                "duplicate row");
        assertCsvRefused("frame,team,player,x,y\n0,home,h1,0,0\n1,away,h1,1,0\n",
                "flip");
        assertCsvRefused("frame,team,player,x,y,t\n0,home,h1,0,0,2.0\n"
                + "1,home,h1,0,0,1.0\n", "do not increase");
    }

    private static void assertCsvRefused(String csv, String contains) {
        try {
            TrackingImport.fromCsv(csv, "x.csv");
            fail("csv should have been refused: " + contains);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(contains));
        }
    }

    // ----------------------------------------------------------------- viewer

    @Test
    public void viewerLoopPeriodAndTimestampTick() {
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 10; i++) frames.add(frame(100 + i, i * 0.1, 1, 1, 1));
        for (int i = 0; i < 10; i++) frames.add(frame(200 + i, i * 0.1, 2, 1, 1));
        TrackingViewerState state = new TrackingViewerState(match(1, 1), frames);
        assertEquals(List.of(1, 2), state.periods());
        assertTrue(state.scrubToPeriod(2));
        assertEquals(10, state.frameIndex());
        assertTrue(state.scrubToTime(2, 0.55));
        assertEquals(15, state.frameIndex());
        state.setLoop(true);
        state.scrubTo(19);
        state.play();
        assertTrue(state.tick(500));
        assertTrue(state.playing());
        assertTrue(state.frameIndex() < 19);
        // Sparse sampling plays at true speed, not match fps.
        TrackingViewerState sparse = new TrackingViewerState(match(1, 1),
                List.of(frame(0, 0, 1, 1, 1), frame(1, 1, 1, 1, 1),
                        frame(2, 2, 1, 1, 1)));
        sparse.play();
        sparse.tick(1000);
        assertEquals(1, sparse.frameIndex());
    }

    @Test
    public void noPossessionChangeAcrossPeriodBoundary() {
        Map<String, TrackedObject> first = new LinkedHashMap<>();
        first.put("h0", new TrackedObject(new PitchPoint(0, 0)));
        first.put("a0", new TrackedObject(new PitchPoint(20, 0)));
        Map<String, TrackedObject> second = new LinkedHashMap<>();
        second.put("h0", new TrackedObject(new PitchPoint(20, 0)));
        second.put("a0", new TrackedObject(new PitchPoint(0, 0)));
        TrackingAnalytics.PossessionSummary summary = TrackingAnalytics.possession(
                List.of(new TrackingFrame(10, 2700, 1, first,
                                new TrackedObject(new PitchPoint(0, 0)),
                                null, null),
                        new TrackingFrame(11, 0.04, 2, second,
                                new TrackedObject(new PitchPoint(0, 0)),
                                null, null)),
                match(11, 11));
        assertTrue(summary.passes.isEmpty());
        assertTrue(summary.turnovers.isEmpty());
    }
}
