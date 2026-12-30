package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;
import org.junit.Test;

/**
 * Runs the passing-lane, team-shape, press and pitch-control analysis on the bundled IDSSE
 * teaching sample (DFL-MAT-J03WMX, a 10-second window of the 1. FC Köln v FC Bayern München
 * match on 27 May 2023). Data: DFL, Bassek et al. (2025), CC BY 4.0,
 * https://doi.org/10.1038/s41597-025-04505-y. A window of frames, not a whole match, so
 * these assertions check that the analysis runs on real measured data and that its outputs
 * stay within their definitions.
 */
public class MatchAnalysisIdsseSampleTest {

    private static final String MATCH_ID = "DFL-MAT-J03WMX";
    private static final String DIR = "src/main/assets/tracking/idsse/";

    private static IdsseTeachingSample.Loaded load() throws Exception {
        long[] w = IdsseTeachingSample.window(MATCH_ID);
        String positions = DIR + MATCH_ID + "-positions-frames-" + w[0] + "-" + w[1] + ".xml";
        try (InputStream mi = new FileInputStream(DIR + MATCH_ID + "-matchinformation.xml");
             InputStream pos = new FileInputStream(positions)) {
            return IdsseTeachingSample.load(MATCH_ID, mi, pos);
        }
    }

    private static TrackedMatch match(IdsseTeachingSample.Loaded loaded) {
        SnapshotInfo snapshot = new SnapshotInfo(TrackingSource.IDSSE, "IDSSE teaching sample",
                "2023-05-27", "2026-12-16", IdsseTeachingSample.LICENCE,
                IdsseTeachingSample.ATTRIBUTION, "https://doi.org/10.1038/s41597-025-04505-y");
        return loaded.meta.toTrackedMatch(snapshot);
    }

    @Test
    public void analysisRunsOnMeasuredFramesAndStaysWithinItsDefinitions() throws Exception {
        IdsseTeachingSample.Loaded loaded = load();
        TrackedMatch match = match(loaded);
        List<TrackingFrame> frames = loaded.frames;
        assertTrue(frames.size() > 200);

        int framesWithLanes = 0;
        int framesWithBothShapes = 0;
        for (TrackingFrame frame : frames) {
            List<PassingLanes.Lane> lanes = PassingLanes.forFrame(frame, match);
            if (!lanes.isEmpty()) framesWithLanes++;
            for (PassingLanes.Lane lane : lanes) {
                assertTrue(lane.lengthM >= 0);
                if (lane.status == PassingLanes.Status.BLOCKED) assertTrue(!lane.blockers.isEmpty());
            }
            TeamShapeLines home = TeamShapeLines.of(frame, TeamSide.HOME, match);
            TeamShapeLines away = TeamShapeLines.of(frame, TeamSide.AWAY, match);
            if (home.sufficient && away.sufficient) framesWithBothShapes++;
            if (home.sufficient) assertTrue(home.widthM > 0 && home.widthM <= 68.0);
            TimeToInterceptControl.Grid grid = TimeToInterceptControl.compute(frame, match, 21, 14);
            assertTrue(grid.homeShare >= 0 && grid.homeShare <= 1);
        }
        assertTrue("some frames should have passing lanes", framesWithLanes > 0);
        assertTrue("both teams should have a reportable shape in some frame", framesWithBothShapes > 0);

        List<TeamPressDetector.PressEpisode> presses = TeamPressDetector.detect(frames, match);
        for (TeamPressDetector.PressEpisode e : presses) {
            assertTrue(e.durationS >= TeamPressDetector.MIN_DURATION_S);
            assertTrue(e.closingPressers >= TeamPressDetector.MIN_CLOSING);
        }
        assertEquals(loaded.meta.matchId, MATCH_ID);
    }

    /** Prints one worked example for the evidence check: a frame, its open lanes and team shapes. */
    @Test
    public void exampleFindingWithEvidence() throws Exception {
        IdsseTeachingSample.Loaded loaded = load();
        TrackedMatch match = match(loaded);
        for (TrackingFrame frame : loaded.frames) {
            List<PassingLanes.Lane> lanes = PassingLanes.forFrame(frame, match);
            if (PassingLanes.openCount(lanes) == 0) continue;
            PassingLanes.Lane first = null;
            for (PassingLanes.Lane lane : lanes) if (lane.status == PassingLanes.Status.OPEN) { first = lane; break; }
            TrackedPlayer carrier = match.playerById(first.carrierId);
            TrackedPlayer receiver = match.playerById(first.receiverId);
            System.out.println("EXAMPLE frame=" + frame.frameIndex + " t=" + frame.timeSeconds
                    + "s " + carrier.displayName + " (" + carrier.team + ") -> "
                    + receiver.displayName + " length=" + String.format("%.1f", first.lengthM)
                    + "m status=" + first.status + " open lanes this frame="
                    + PassingLanes.openCount(lanes) + "/" + lanes.size());
            TeamShapeLines home = TeamShapeLines.of(frame, TeamSide.HOME, match);
            TeamShapeLines away = TeamShapeLines.of(frame, TeamSide.AWAY, match);
            System.out.println("EXAMPLE shape home sufficient=" + home.sufficient + " width="
                    + String.format("%.1f", home.widthM) + "m depth=" + String.format("%.1f", home.depthM)
                    + "m lines=" + home.lineSizes + " | away sufficient=" + away.sufficient
                    + " width=" + String.format("%.1f", away.widthM) + "m depth="
                    + String.format("%.1f", away.depthM) + "m lines=" + away.lineSizes);
            return;
        }
        System.out.println("EXAMPLE none: no frame in the window had an open lane");
    }

    /** Counts team-press episodes in the window, for the report. */
    @Test
    public void pressEpisodesInWindow() throws Exception {
        IdsseTeachingSample.Loaded loaded = load();
        List<TeamPressDetector.PressEpisode> presses = TeamPressDetector.detect(loaded.frames, match(loaded));
        System.out.println("EXAMPLE press episodes in 10 s window: " + presses.size());
        for (TeamPressDetector.PressEpisode e : presses) {
            System.out.println("EXAMPLE press frames " + e.startFrame + "-" + e.endFrame + " team="
                    + e.pressingTeam + " pressers=" + e.pressers.size() + " closing=" + e.closingPressers);
        }
    }
}
