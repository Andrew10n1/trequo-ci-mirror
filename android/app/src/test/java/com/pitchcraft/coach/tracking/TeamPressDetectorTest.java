package com.pitchcraft.coach.tracking;

import static com.pitchcraft.coach.tracking.MatchAnalysisFixtures.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

import java.util.List;
import org.junit.Test;

public class TeamPressDetectorTest {

    private static final TrackedMatch MATCH = match(
            player("C", TeamSide.HOME, "CM"),
            player("H2", TeamSide.HOME, "CM"),
            player("A1", TeamSide.AWAY, "CB"),
            player("A2", TeamSide.AWAY, "CM"),
            player("A3", TeamSide.AWAY, "CM"),
            player("A4", TeamSide.AWAY, "CM"));

    /** Ten frames at 0.1 s steps. Ball carried by C at the origin; pressers start at the given points and close to the end points. */
    private static List<TrackingFrame> pressSequence(double[][] starts, double[][] ends) {
        java.util.List<TrackingFrame> frames = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            double t = i / 9.0;
            Object[] args = new Object[2 + 2 * starts.length];
            args[0] = "C";
            args[1] = seen(0, 0);
            for (int k = 0; k < starts.length; k++) {
                double x = starts[k][0] + (ends[k][0] - starts[k][0]) * t;
                double y = starts[k][1] + (ends[k][1] - starts[k][1]) * t;
                args[2 + 2 * k] = "A" + (k + 1);
                args[3 + 2 * k] = seen(x, y);
            }
            frames.add(frame(100 + i, i * 0.1, seen(0, 0), "C", args));
        }
        return frames;
    }

    @Test
    public void threeDefendersClosingTogetherIsATeamPress() {
        double[][] starts = {{5, 0}, {0, 4}, {-4, 0}};
        double[][] ends = {{1, 0}, {0, 1.5}, {-1.5, 0}};
        List<TeamPressDetector.PressEpisode> episodes =
                TeamPressDetector.detect(pressSequence(starts, ends), MATCH);
        assertEquals(1, episodes.size());
        TeamPressDetector.PressEpisode e = episodes.get(0);
        assertEquals(TeamSide.AWAY, e.pressingTeam);
        assertEquals("C", e.carrierId);
        assertEquals(100, e.startFrame);
        assertEquals(109, e.endFrame);
        assertEquals(0.9, e.durationS, 1e-9);
        assertEquals(3, e.peakPressers);
        assertEquals(3, e.closingPressers);
        assertEquals((5 + 4 + 4) / 3.0, e.meanDistanceStartM, 1e-9);
        assertEquals((1 + 1.5 + 1.5) / 3.0, e.meanDistanceEndM, 1e-9);
    }

    @Test
    public void oneDefenderPressingIsNotATeamPress() {
        // Only A1 is within 6 m of the carrier.
        double[][] starts = {{5, 0}, {30, 30}, {30, -30}};
        double[][] ends = {{1, 0}, {30, 30}, {30, -30}};
        assertTrue(TeamPressDetector.detect(pressSequence(starts, ends), MATCH).isEmpty());
    }

    @Test
    public void threeDefendersThatDoNotCloseIsNotAPress() {
        double[][] starts = {{5, 0}, {0, 4}, {-4, 0}};
        double[][] ends = {{5, 0}, {0, 4}, {-4, 0}};
        assertTrue(TeamPressDetector.detect(pressSequence(starts, ends), MATCH).isEmpty());
    }

    @Test
    public void shortRunBelowMinimumDurationIsDropped() {
        double[][] starts = {{5, 0}, {0, 4}, {-4, 0}};
        double[][] ends = {{1, 0}, {0, 1.5}, {-1.5, 0}};
        List<TrackingFrame> frames = pressSequence(starts, ends).subList(0, 5); // 0.4 s
        assertTrue(TeamPressDetector.detect(frames, MATCH).isEmpty());
    }

    /** One pressing frame; distances <= 0 omit that defender. Carrier C at the origin. */
    private static TrackingFrame pressFrame(long index, double time, int period,
                                            double a1, double a2, double a3, double a4) {
        java.util.List<Object> args = new java.util.ArrayList<>();
        args.add("C");
        args.add(seen(0, 0));
        double[] distances = {a1, a2, a3, a4};
        double[][] directions = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (int k = 0; k < distances.length; k++) {
            if (distances[k] <= 0) continue;
            args.add("A" + (k + 1));
            args.add(seen(directions[k][0] * distances[k], directions[k][1] * distances[k]));
        }
        TrackingFrame frame = frame(index, time, seen(0, 0), "C", args.toArray());
        return new TrackingFrame(index, time, period, frame.players, frame.ball, null, "C");
    }

    @Test
    public void longUnobservedGapDoesNotBridgeIntoOneEpisode() {
        // Two pressing frames 30 s apart are two instants, not a 30 s press.
        assertTrue(TeamPressDetector.detect(java.util.Arrays.asList(
                pressFrame(100, 0, 1, 5, 4, 4, 0),
                pressFrame(850, 30, 1, 1, 1.5, 1.5, 0)), MATCH).isEmpty());
    }

    @Test
    public void nonFiniteTimeNeverYieldsAnEpisode() {
        assertTrue(TeamPressDetector.detect(java.util.Arrays.asList(
                pressFrame(100, 0, 1, 5, 4, 4, 0),
                pressFrame(101, Double.NaN, 1, 1, 1.5, 1.5, 0)), MATCH).isEmpty());
        assertTrue(TeamPressDetector.detect(java.util.Arrays.asList(
                pressFrame(100, 0, 1, 5, 4, 4, 0),
                pressFrame(101, Double.POSITIVE_INFINITY, 1, 1, 1.5, 1.5, 0)), MATCH).isEmpty());
    }

    @Test
    public void periodChangeAndDecreasingFrameIndexSplitTheRun() {
        assertTrue(TeamPressDetector.detect(java.util.Arrays.asList(
                pressFrame(100, 0, 1, 5, 4, 4, 0),
                pressFrame(101, 0.9, 2, 1, 1.5, 1.5, 0)), MATCH).isEmpty());
        assertTrue(TeamPressDetector.detect(java.util.Arrays.asList(
                pressFrame(102, 0, 1, 5, 4, 4, 0),
                pressFrame(101, 0.45, 1, 3, 2.75, 2.75, 0),
                pressFrame(100, 0.9, 1, 1, 1.5, 1.5, 0)), MATCH).isEmpty());
    }

    @Test
    public void cumulativePressersPeakAndMeanBaseAreDisclosedSeparately() {
        // A3 leaves and A4 joins mid-episode: 4 pressed at some point, never
        // more than 3 at once, and the mean distances cover only A1 and A2.
        java.util.List<TeamPressDetector.PressEpisode> episodes = TeamPressDetector.detect(
                java.util.Arrays.asList(
                        pressFrame(100, 0, 1, 5, 4, 4, 0),
                        pressFrame(101, 0.45, 1, 3, 2.75, 0, 4),
                        pressFrame(102, 0.9, 1, 1, 1.5, 0, 2)), MATCH);
        assertEquals(1, episodes.size());
        TeamPressDetector.PressEpisode e = episodes.get(0);
        assertEquals(4, e.pressers.size());
        assertEquals(3, e.peakPressers);
        assertEquals(3, e.observedFrames);
        assertEquals(2, e.meanBase);
        assertEquals(2, e.closingPressers);
        assertFalse(Double.isNaN(e.durationS));
    }
}
