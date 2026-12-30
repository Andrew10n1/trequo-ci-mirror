package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
 * Lane 9 Pitch Replay elite: synthetic ground truth + format fixtures.
 * Synthetic scenes are constructed so the correct answer is known before the
 * model runs (mirror symmetry = 50%, all-home-half = home majority, a known
 * +1.20 s clock offset to recover, a sprinting player beating a stationary
 * one to a cell). Format fixtures are hand-written in each provider's shape;
 * no provider data is bundled.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PitchReplayEliteTest {

    // ------------------------------------------------------------ fixtures --

    private static TrackedMatch match11v11() {
        List<TrackedPlayer> players = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            players.add(new TrackedPlayer("h" + i, TeamSide.HOME, "home", i + 1,
                    "H" + i, i == 0 ? "TW" : "", true));
            players.add(new TrackedPlayer("a" + i, TeamSide.AWAY, "away", i + 1,
                    "A" + i, i == 0 ? "TW" : "", true));
        }
        return new TrackedMatch(TrackingSource.SKILLCORNER, "synthetic", "Home", "Away",
                "home", "away", "", null, null, Pitch.STANDARD, players, 10.0,
                AttackDirection.PLUS_X, null);
    }

    /** Mirror-symmetric 11v11: home at (-x,y), away at (x,y) for each pair. */
    private static TrackingFrame symmetricFrame(long index, double time) {
        double[][] spots = {
                {-50, 0}, {-38, -18}, {-38, 18}, {-30, -6}, {-30, 6},
                {-18, -22}, {-18, 22}, {-12, -8}, {-12, 8}, {-6, -14}, {-6, 14}};
        Map<String, TrackedObject> objects = new LinkedHashMap<>();
        for (int i = 0; i < 11; i++) {
            objects.put("h" + i, new TrackedObject(new PitchPoint(spots[i][0], spots[i][1])));
            objects.put("a" + i, new TrackedObject(new PitchPoint(-spots[i][0], spots[i][1])));
        }
        return new TrackingFrame(index, time, 1, objects,
                new TrackedObject(new PitchPoint(0, 0)), null, null);
    }

    // --------------------------------------------------------- pitch control --

    @Test
    public void symmetricSceneIsExactlyFiftyPercent() {
        TrackedMatch match = match11v11();
        PitchControlModel.Buffer buffer = new PitchControlModel.Buffer();
        for (PitchControlModel.Mode mode : PitchControlModel.Mode.values()) {
            PitchControlModel.Result result = PitchControlModel.compute(
                    symmetricFrame(0, 0), null, match, mode, 42, 28, buffer);
            assertTrue(result.sufficient);
            assertEquals("mode " + mode, 0.5, result.homeShare, 0.02);
            assertEquals(22, result.observedHome + result.observedAway);
            assertEquals(1.0, result.coverage, 1e-9);
        }
    }

    @Test
    public void homeCrowdingFinalThirdWinsThatThird() {
        TrackedMatch match = match11v11();
        TrackingFrame base = symmetricFrame(0, 0);
        Map<String, TrackedObject> objects = new LinkedHashMap<>();
        for (Map.Entry<String, TrackedObject> e : base.players.entrySet()) {
            double x = e.getValue().point.x;
            // Shift every home outfielder 25 m upfield; keepers stay.
            if (e.getKey().startsWith("h") && !e.getKey().equals("h0")) x += 35;
            objects.put(e.getKey(), new TrackedObject(new PitchPoint(x, e.getValue().point.y)));
        }
        TrackingFrame crowded = new TrackingFrame(1, 0.1, 1, objects, base.ball, null, null);
        PitchControlModel.Buffer buffer = new PitchControlModel.Buffer();
        PitchControlModel.Result result = PitchControlModel.compute(
                crowded, base, match, PitchControlModel.Mode.VELOCITY, 42, 28, buffer);
        PitchControlModel.Result baseline = PitchControlModel.compute(
                base, null, match, PitchControlModel.Mode.VELOCITY, 42, 28, buffer);
        assertTrue("home share " + result.homeShare, result.homeShare > 0.55);
        assertTrue("final third " + result.homeShareFinalThird
                        + " vs baseline " + baseline.homeShareFinalThird,
                result.homeShareFinalThird > baseline.homeShareFinalThird + 0.15);
    }

    @Test
    public void velocityBeatsStationaryToACell() {
        TrackedMatch match = match11v11();
        // h9 and a9 equidistant (10 m) from the centre spot; h9 sprinting at it.
        TrackingFrame prev = duelFrame(-10, 10, 0.0);
        TrackingFrame now = duelFrame(-8, 10, 0.25); // h9 moved 2 m in 0.25 s = 8 m/s
        PitchControlModel.Buffer buffer = new PitchControlModel.Buffer();
        double still = PitchControlModel.controlAt(now, null, match,
                PitchControlModel.Mode.TIME_TO_INTERCEPT, new PitchPoint(0, 0), buffer);
        double moving = PitchControlModel.controlAt(now, prev, match,
                PitchControlModel.Mode.VELOCITY, new PitchPoint(0, 0), buffer);
        assertTrue("velocity " + moving + " should beat still " + still, moving > still);
        assertTrue(moving > 0.5);
    }

    private static TrackingFrame duelFrame(double homeX, double awayX, double time) {
        Map<String, TrackedObject> objects = new LinkedHashMap<>();
        // Fillers far away, symmetric, so only h9/a9 contest the centre.
        for (int i = 0; i < 11; i++) {
            if (i == 9) continue;
            objects.put("h" + i, new TrackedObject(new PitchPoint(-50 + i, -30)));
            objects.put("a" + i, new TrackedObject(new PitchPoint(50 - i, -30)));
        }
        objects.put("h9", new TrackedObject(new PitchPoint(homeX, 0)));
        objects.put("a9", new TrackedObject(new PitchPoint(awayX, 0)));
        return new TrackingFrame(0, time, 1, objects,
                new TrackedObject(new PitchPoint(0, 0)), null, null);
    }

    @Test
    public void extrapolatedPlayersExcludedAndCoverageReported() {
        TrackedMatch match = match11v11();
        TrackingFrame base = symmetricFrame(0, 0);
        Map<String, TrackedObject> objects = new LinkedHashMap<>(base.players);
        for (int i = 1; i <= 8; i++) {
            TrackedObject o = objects.get("a" + i);
            objects.put("a" + i, new TrackedObject(o.point, false, null, null));
        }
        TrackingFrame sparse = new TrackingFrame(0, 0, 1, objects, base.ball, null, null);
        PitchControlModel.Result result = PitchControlModel.compute(
                sparse, null, match, PitchControlModel.Mode.VELOCITY, 21, 14,
                new PitchControlModel.Buffer());
        assertEquals(8, result.extrapolatedExcluded);
        assertEquals(3, result.observedAway);
        assertFalse(result.sufficient);
        assertTrue(result.readout(false).contains("not quotable"));
        assertTrue(result.readout(true).contains("nicht belastbar"));
    }

    @Test
    public void gridCappedAndBufferReused() {
        TrackedMatch match = match11v11();
        PitchControlModel.Buffer buffer = new PitchControlModel.Buffer();
        PitchControlModel.Result result = PitchControlModel.compute(
                symmetricFrame(0, 0), null, match, PitchControlModel.Mode.VELOCITY,
                500, 500, buffer);
        assertEquals(PitchControlModel.MAX_COLS, result.cols);
        assertEquals(PitchControlModel.MAX_ROWS, result.rows);
    }

    @Test
    public void spaceChangeSigns() {
        TrackedMatch match = match11v11();
        PitchControlModel.Buffer buffer = new PitchControlModel.Buffer();
        PitchControlModel.Result before = PitchControlModel.compute(
                symmetricFrame(0, 0), null, match, PitchControlModel.Mode.VELOCITY,
                42, 28, buffer);
        TrackingFrame base = symmetricFrame(1, 5);
        Map<String, TrackedObject> objects = new LinkedHashMap<>();
        for (Map.Entry<String, TrackedObject> e : base.players.entrySet()) {
            double x = e.getValue().point.x + (e.getKey().startsWith("h") ? 10 : 0);
            objects.put(e.getKey(), new TrackedObject(new PitchPoint(x, e.getValue().point.y)));
        }
        PitchControlModel.Result after = PitchControlModel.compute(
                new TrackingFrame(1, 5, 1, objects, base.ball, null, null), base, match,
                PitchControlModel.Mode.VELOCITY, 42, 28, buffer);
        PitchControlModel.SpaceChange change =
                PitchControlModel.spaceChange(before, after, 5.0);
        assertTrue(change.homeDeltaPp > 0);
        assertTrue(change.readout(false).contains("space"));
        assertTrue(change.readout(true).contains("Raum"));
    }

    // ------------------------------------------------------------------ sync --

    private static List<TrackingFrame> ballFrames(int count, double fps) {
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double t = i / fps;
            // Ball travels +x at 4 m/s, y = sin curve; known ground truth path.
            frames.add(new TrackingFrame(i, t, 1, new LinkedHashMap<>(),
                    new TrackedObject(new PitchPoint(-40 + 4 * t, 10 * Math.sin(t))),
                    null, null));
        }
        return frames;
    }

    @Test
    public void classifyProviderVocabulary() {
        assertEquals(ReplaySync.Kind.PASS, ReplaySync.classify("Pass", "Ground Pass"));
        assertEquals(ReplaySync.Kind.SET_PIECE, ReplaySync.classify("Pass", "Corner"));
        assertEquals(ReplaySync.Kind.SHOT, ReplaySync.classify("Shot", null));
        assertEquals(ReplaySync.Kind.PRESSURE, ReplaySync.classify("Pressure", null));
        assertEquals(ReplaySync.Kind.PRESSURE,
                ReplaySync.classify("player_possession", "counterpress"));
        assertEquals(ReplaySync.Kind.SET_PIECE, ReplaySync.classify("PASS", "FREE KICK"));
        assertEquals(ReplaySync.Kind.CARRY, ReplaySync.classify("Carry", null));
        assertEquals(ReplaySync.Kind.DUEL, ReplaySync.classify("derived_turnover", null));
        assertEquals(ReplaySync.Kind.OTHER, ReplaySync.classify("Starting XI", null));
    }

    @Test
    public void frameAnchoredEventsIgnoreOffset() {
        List<TrackingFrame> frames = ballFrames(100, 10);
        TrackingEvent anchored = new TrackingEvent("e1", 1, 999.0, "Pass", null,
                TeamSide.HOME, "h9", null, null, null, 42L, null);
        ReplaySync sync = new ReplaySync(frames, List.of(anchored), 3.0);
        assertEquals(42, sync.markers().get(0).position);
        assertTrue(sync.markers().get(0).frameAnchored);
    }

    @Test
    public void recoversKnownClockOffset() {
        double fps = 25;
        List<TrackingFrame> frames = ballFrames(500, fps); // 20 s
        double trueOffset = 1.20; // event clock runs 1.2 s behind tracking
        List<TrackingEvent> events = new ArrayList<>();
        for (int k = 0; k < 6; k++) {
            double trackingTime = 3.0 + k * 2.5;
            PitchPoint ball = new PitchPoint(-40 + 4 * trackingTime,
                    10 * Math.sin(trackingTime));
            events.add(new TrackingEvent("e" + k, 1, trackingTime - trueOffset,
                    "Pass", null, TeamSide.HOME, "h9", null, ball, null, null, null));
        }
        ReplaySync sync = new ReplaySync(frames, events, 0);
        ReplaySync.OffsetEstimate estimate = sync.estimateOffset();
        assertEquals(6, estimate.used);
        assertEquals(trueOffset, estimate.offsetSeconds, 0.08);
        assertTrue("median ball distance " + estimate.medianBallDistanceM,
                estimate.medianBallDistanceM < 0.5);
        ReplaySync corrected = sync.withOffset(estimate.offsetSeconds);
        // After correction each event lands within one frame of its ball point.
        for (ReplaySync.Marker marker : corrected.markers()) {
            TrackingFrame frame = frames.get(marker.position);
            assertTrue(frame.ball.point.distanceTo(marker.event.start) < 0.5);
        }
    }

    @Test
    public void offsetEstimateRefusesTooFewEvents() {
        List<TrackingFrame> frames = ballFrames(100, 10);
        TrackingEvent only = new TrackingEvent("e", 1, 1.0, "Pass", null,
                TeamSide.HOME, null, null, new PitchPoint(0, 0), null, null, null);
        ReplaySync.OffsetEstimate estimate =
                new ReplaySync(frames, List.of(only), 0).estimateOffset();
        assertEquals(0, estimate.used);
    }

    @Test
    public void markersNavigationAndLabels() {
        List<TrackingFrame> frames = ballFrames(200, 10);
        List<TrackingEvent> events = List.of(
                new TrackingEvent("a", 1, 2.0, "Pass", null, TeamSide.HOME,
                        null, null, null, null, null, null),
                new TrackingEvent("b", 1, 8.0, "Shot", null, TeamSide.AWAY,
                        null, null, null, null, null, null),
                new TrackingEvent("c", 1, 15.0, "Pressure", null, TeamSide.HOME,
                        null, null, null, null, null, null));
        ReplaySync sync = new ReplaySync(frames, events, 0);
        assertEquals(3, sync.markers().size());
        assertEquals(20, sync.markers().get(0).position);
        assertEquals(80, sync.nextPosition(20));
        assertEquals(20, sync.previousPosition(80));
        assertEquals(-1, sync.nextPosition(150));
        assertEquals("b", sync.currentAt(100).event.id);
        assertNull(sync.currentAt(10));
        assertEquals(1, sync.count(ReplaySync.Kind.SHOT));
        assertTrue(ReplaySync.label(sync.markers().get(1), false).contains("Shot"));
        assertTrue(ReplaySync.label(sync.markers().get(1), true).contains("Schuss"));
        assertTrue(sync.syncNote(false).contains("never guessed"));
        assertTrue(sync.syncNote(true).contains("nie geraten"));
    }

    // -------------------------------------------------------------- overlays --

    @Test
    public void shapeDefensiveLineAndCompactness() {
        TrackedMatch match = match11v11();
        ReplayOverlays.Shape home = ReplayOverlays.shape(symmetricFrame(0, 0),
                TeamSide.HOME, match);
        assertTrue(home.sufficient);
        // Back line centre x=-38 (two centre-backs at -38, full-backs -30 is
        // within the 5 m line gap? -38 to -30 is 8 m, so back line is -38).
        assertEquals(52.5 - 38, home.defensiveLineHeightM, 0.01);
        assertTrue(home.compactnessM > 0);
        assertTrue(home.readout(false).contains("defensive line"));
        assertTrue(home.readout(true).contains("Abwehrlinie"));
    }

    @Test
    public void speedTrailsCappedAt25Fps() {
        TrackedMatch match = match11v11();
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 250; i++) { // 10 s at 25 fps, h9 runs at 5 m/s
            TrackingFrame base = symmetricFrame(i, i / 25.0);
            Map<String, TrackedObject> objects = new LinkedHashMap<>(base.players);
            objects.put("h9", new TrackedObject(new PitchPoint(-25 + 5 * (i / 25.0), 0)));
            frames.add(new TrackingFrame(i, i / 25.0, 1, objects, base.ball, null, null));
        }
        List<ReplayOverlays.SpeedTrail> trails =
                ReplayOverlays.speedTrails(frames, 249, 10.0, match);
        ReplayOverlays.SpeedTrail h9 = null;
        for (ReplayOverlays.SpeedTrail trail : trails) {
            assertTrue(trail.xs.length <= ReplayOverlays.MAX_TRAIL_POINTS);
            if (trail.playerId.equals("h9")) h9 = trail;
        }
        assertNotNull(h9);
        assertEquals(5.0, h9.topSpeedMps, 0.3);
    }

    @Test
    public void heatAccumulatorIncrementalEqualsRebuild() {
        TrackedMatch match = match11v11();
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 50; i++) frames.add(symmetricFrame(i, i / 10.0));
        ReplayOverlays.HeatAccumulator incremental = new ReplayOverlays.HeatAccumulator(21, 14);
        for (int i = 0; i < 50; i++) incremental.addFrame(frames.get(i), match);
        ReplayOverlays.HeatAccumulator rebuilt = new ReplayOverlays.HeatAccumulator(21, 14);
        rebuilt.rebuildTo(frames, 49, match);
        assertEquals(incremental.max(), rebuilt.max());
        assertEquals(50, rebuilt.framesAdded());
        int homeTotal = 0;
        for (int cell : rebuilt.home) homeTotal += cell;
        assertEquals(50 * 11, homeTotal);
    }

    @Test
    public void talkBackLineCarriesEventControlShape() {
        TrackedMatch match = match11v11();
        TrackingFrame frame = symmetricFrame(0, 754);
        PitchControlModel.Result control = PitchControlModel.compute(frame, null, match,
                PitchControlModel.Mode.VELOCITY, 21, 14, new PitchControlModel.Buffer());
        ReplaySync sync = new ReplaySync(List.of(frame), List.of(
                new TrackingEvent("e", 1, 754, "Shot", null, TeamSide.HOME,
                        null, null, null, null, null, null)), 0);
        String line = ReplayOverlays.talkBackLine(frame, sync.currentAt(0), control,
                ReplayOverlays.shape(frame, TeamSide.HOME, match),
                ReplayOverlays.shape(frame, TeamSide.AWAY, match), false);
        assertTrue(line.contains("12:34"));
        assertTrue(line.contains("Shot"));
        assertTrue(line.contains("Pitch control home 50%"));
        assertTrue(line.contains("defensive line"));
    }

    // --------------------------------------------------------------- Metrica --

    private static String metricaTeamCsv(String team, int frames) {
        StringBuilder sb = new StringBuilder();
        sb.append(",,,").append(team).append(",,,,,,\n");
        sb.append(",,,1,,2,,3,,\n");
        sb.append("Period,Frame,Time [s],Player1,,Player2,,Player3,,Ball,\n");
        for (int i = 0; i < frames; i++) {
            double u = 0.1 + 0.001 * i;
            sb.append("1,").append(i).append(',').append(i / 25.0)
                    .append(',').append(u).append(",0.5")
                    .append(',').append(u + 0.1).append(",0.4")
                    .append(",NaN,NaN")
                    .append(',').append(u + 0.05).append(",0.5\n");
        }
        return sb.toString();
    }

    @Test
    public void metricaImportParsesWideCsvAndEvents() {
        String events = "Team,Type,Subtype,Period,Start Frame,End Frame,From,To,"
                + "Start X,Start Y,End X,End Y\n"
                + "Home,PASS,,1,25,40,Player1,Player2,0.15,0.5,0.25,0.4\n"
                + "Away,SHOT,ON TARGET,1,60,61,Player2,,0.8,0.5,,\n";
        MetricaImport.Result result = MetricaImport.importSample(
                metricaTeamCsv("Home", 100), metricaTeamCsv("Away", 100), events, "game-1");
        assertEquals(100, result.frames.size());
        assertEquals(1, result.stride);
        assertEquals(6, result.match.players.size());
        // Player3 is NaN: absent, not invented. 2 home + 2 away observed.
        assertEquals(4, result.frames.get(0).players.size());
        assertNotNull(result.frames.get(0).ball);
        assertEquals(2, result.events.size());
        assertEquals(25L, (long) result.events.get(0).frameStart);
        assertEquals(1.0, result.events.get(0).timeSeconds, 1e-9);
        // u=0.1 -> x=(0.1-0.5)*105 = -42; v=0.5 -> y=0.
        PitchPoint p = result.frames.get(0).players.get("home-Player1").point;
        assertEquals(-42.0, p.x, 0.01);
        assertEquals(0.0, p.y, 0.01);
        assertTrue(MetricaImport.licenceLabel(false).contains("licence unclear"));
        assertTrue(MetricaImport.licenceLabel(true).contains("Lizenz ungeklärt"));
        // Events are frame-anchored in sync.
        ReplaySync sync = new ReplaySync(result.frames, result.events, 0);
        assertEquals(25, sync.markers().get(0).position);
        assertEquals(ReplaySync.Kind.SHOT, sync.markers().get(1).kind);
    }

    @Test
    public void metricaFrameCapDownsamplesAndReports() {
        int frames = TrackingImport.MAX_FRAMES * 2 + 10;
        MetricaImport.Result result = MetricaImport.importSample(
                metricaTeamCsv("Home", frames), metricaTeamCsv("Away", frames), null, "big");
        assertEquals(3, result.stride);
        assertTrue(result.frames.size() <= TrackingImport.MAX_FRAMES);
        assertTrue(result.capNote(false).contains("every 3th"));
    }

    // ------------------------------------------------------------ StatsBomb --

    @Test
    public void statsBomb360FreezeFramesAreEventData() {
        String events = "["
                + "{\"id\":\"e1\",\"period\":1,\"timestamp\":\"00:12:34.500\","
                + "\"type\":{\"name\":\"Pass\"},\"team\":{\"name\":\"Home FC\"},"
                + "\"player\":{\"id\":7,\"name\":\"Seven\"},\"location\":[60,40],"
                + "\"pass\":{\"type\":{\"name\":\"Corner\"},\"end_location\":[110,30]}},"
                + "{\"id\":\"e2\",\"period\":1,\"timestamp\":\"00:13:00.000\","
                + "\"type\":{\"name\":\"Shot\"},\"team\":{\"name\":\"Away FC\"},"
                + "\"location\":[100,40]}"
                + "]";
        String threeSixty = "[{\"event_uuid\":\"e1\",\"visible_area\":[0,0,120,80],"
                + "\"freeze_frame\":["
                + "{\"teammate\":true,\"actor\":true,\"keeper\":false,\"location\":[60,40]},"
                + "{\"teammate\":true,\"actor\":false,\"keeper\":true,\"location\":[5,40]},"
                + "{\"teammate\":false,\"actor\":false,\"keeper\":false,\"location\":[70,35]}"
                + "]}]";
        StatsBomb360Import.Result result = StatsBomb360Import.importMatch(
                events, threeSixty, "Home FC", "test-match");
        assertEquals(2, result.events.size());
        assertEquals(1, result.eventsWithFreeze);
        assertEquals(3.0, result.meanVisiblePlayers, 1e-9);
        assertEquals(754.5, result.events.get(0).timeSeconds, 1e-9);
        assertEquals("Corner", result.events.get(0).subtype);
        // Centre spot maps to canonical origin.
        assertEquals(0.0, result.events.get(0).start.x, 1e-9);
        assertEquals(0.0, result.events.get(0).start.y, 1e-9);
        TrackingFrame freeze = result.freezeFrames.get(0);
        assertEquals(3, freeze.players.size());
        // Keeper flag -> TW position so shape code excludes him.
        boolean keeperSeen = false;
        for (TrackedPlayer player : result.match.players) {
            if ("TW".equals(player.position)) keeperSeen = true;
        }
        assertTrue(keeperSeen);
        assertTrue(StatsBomb360Import.dataLabel(false).contains("not tracking"));
        assertTrue(result.coverageNote(true).contains("nicht geschätzt"));
        // Sparse freeze frame: pitch control must refuse to quote a %.
        PitchControlModel.Result control = PitchControlModel.compute(freeze, null,
                result.match, PitchControlModel.Mode.VELOCITY, 21, 14,
                new PitchControlModel.Buffer());
        assertFalse(control.sufficient);
    }

    // ------------------------------------------------------- SkillCorner sync --

    @Test
    public void skillCornerDynamicEventsSyncByFrame() {
        // Minimal dynamic-events fixture in the provider's column shape.
        String csv = "event_id,event_type,event_subtype,period,time_start,frame_start,"
                + "frame_end,x_start,y_start,x_end,y_end,team_shortname,player_id,player_name\n"
                + "1,player_possession,,1,00:10.0,100,130,-10,5,0,0,HOM,9,Nine\n"
                + "2,off_ball_run,run_in_behind,1,00:12.0,120,150,0,0,20,0,HOM,11,Eleven\n";
        SkillCornerParser.MatchMeta meta = new SkillCornerParser.MatchMeta(
                "1", "2025-01-01", "10", "HOM", "Home", "20", "AWY", "Away",
                null, null, 105, 68, List.of(), Map.of(), Map.of(), "ball");
        List<TrackingEvent> events = SkillCornerParser.parseDynamicEventsCsv(csv, meta);
        assertEquals(2, events.size());
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            frames.add(new TrackingFrame(50 + i, i / 10.0, 1,
                    new LinkedHashMap<>(), null, null, null));
        }
        ReplaySync sync = new ReplaySync(frames, events, 0);
        assertEquals(50, sync.markers().get(0).position); // frame 100 at index 50
        assertTrue(sync.markers().get(0).frameAnchored);
        assertEquals(ReplaySync.Kind.CARRY, sync.markers().get(0).kind);
    }

    // ---------------------------------------------------------------- export --

    @Test
    public void exportCarriesLabelsAndControl() {
        TrackedMatch match = match11v11();
        List<TrackingFrame> frames = List.of(symmetricFrame(0, 0), symmetricFrame(1, 0.1));
        ReplaySync sync = new ReplaySync(frames, List.of(
                new TrackingEvent("e1", 1, 0.1, "Shot", null, TeamSide.HOME,
                        "h9", null, new PitchPoint(0, 0), null, 1L, null)), 0.2);
        PitchControlModel.Result control = PitchControlModel.compute(frames.get(1),
                frames.get(0), match, PitchControlModel.Mode.VELOCITY, 21, 14,
                new PitchControlModel.Buffer());
        String json = ReplayExport.frameJson(frames, 1, match, sync, control,
                "SkillCorner Open Data (MIT)");
        assertTrue(json.contains(ReplayExport.CONTRACT));
        assertTrue(json.contains("\"personalUseOnly\": true"));
        assertTrue(json.contains("\"kind\": \"SHOT\""));
        assertTrue(json.contains("Broadcast estimate, not GPS"));
        assertTrue(json.contains("\"syncOffsetSeconds\": 0.200"));
        String clip = ReplayExport.clipJson(frames, match, sync, "test");
        assertTrue(clip.contains("\"framesExported\": 2"));
    }

    @Test
    public void derivedEventsLabelledDerived() {
        TrackedMatch match = match11v11();
        List<TrackingFrame> frames = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            TrackingFrame base = symmetricFrame(i, i / 10.0);
            // Ball sits with h9 for 15 frames, then with a9: one turnover.
            PitchPoint ball = i < 15 ? new PitchPoint(-6, 14) : new PitchPoint(6, 14);
            frames.add(new TrackingFrame(i, i / 10.0, 1, base.players,
                    new TrackedObject(ball), null, null));
        }
        TrackingAnalytics.PossessionSummary summary =
                TrackingAnalytics.possession(frames, match, TrackingAnalytics.allFrames());
        List<TrackingEvent> derived = ReplaySync.derivedEvents(summary, frames);
        assertFalse(derived.isEmpty());
        for (TrackingEvent event : derived) {
            assertTrue(event.type.startsWith("derived_"));
        }
        ReplaySync sync = new ReplaySync(frames, derived, 0);
        assertTrue(ReplaySync.label(sync.markers().get(0), false).contains("derived"));
        assertTrue(ReplaySync.label(sync.markers().get(0), true).contains("abgeleitet"));
    }
}
