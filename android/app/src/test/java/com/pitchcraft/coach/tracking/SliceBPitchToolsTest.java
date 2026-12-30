package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/** Hand-worked checks for R5 trails/heatmap and R17/R18 source labelling. */
public class SliceBPitchToolsTest {

    private static PitchTrailsHeatmap.Point p(double x, double y, double s) {
        return new PitchTrailsHeatmap.Point(x, y, s);
    }

    @Test
    public void trailKeepsLastPointsAtOrBeforePlayheadAndDropsOffPitch() {
        List<PitchTrailsHeatmap.Point> pts = List.of(
                p(0.1, 0.5, 1), p(0.2, 0.5, 2), p(1.4, 0.5, 3), p(0.3, 0.5, 4), p(0.4, 0.5, 9));
        List<PitchTrailsHeatmap.Point> trail = PitchTrailsHeatmap.trail(pts, 4, 2);
        assertEquals(2, trail.size());
        assertEquals(0.2, trail.get(0).x(), 0.0);
        assertEquals(0.3, trail.get(1).x(), 0.0);
        assertTrue(PitchTrailsHeatmap.trail(null, 4, 2).isEmpty());
    }

    @Test
    public void heatmapCountsCellsEdgesAndDropped() {
        PitchTrailsHeatmap.Heatmap h = PitchTrailsHeatmap.heatmap(List.of(
                p(0.0, 0.0, 0), p(0.1, 0.1, 1), p(1.0, 1.0, 2), p(-0.1, 0.5, 3),
                p(Double.NaN, 0.5, 4)), 2, 2);
        assertEquals(3, h.placed());
        assertEquals(2, h.dropped());
        assertEquals(2, h.max());
        assertEquals(1.0, h.intensity(0, 0), 0.0);
        assertEquals(0.5, h.intensity(1, 1), 0.0);
        assertTrue(h.available());
        assertFalse(PitchTrailsHeatmap.heatmap(List.of(), 4, 3).available());
    }

    @Test
    public void detectedFeedNeedsRightsAndConfidenceAndIsNeverMeasured() {
        PitchSourceLabel.Decision ok = PitchSourceLabel.decide(new PitchSourceLabel.Feed(
                PitchSourceLabel.Source.DETECTED, "own clip", 0.82, true, ""));
        assertTrue(ok.showable());
        assertTrue(ok.label().contains("Detected (not measured)"));
        assertTrue(ok.label().contains("confidence 82%"));

        assertFalse(PitchSourceLabel.decide(new PitchSourceLabel.Feed(
                PitchSourceLabel.Source.DETECTED, "embed", 0.9, false, "")).showable());
        assertFalse(PitchSourceLabel.decide(new PitchSourceLabel.Feed(
                PitchSourceLabel.Source.DETECTED, "own clip", Double.NaN, true, "")).showable());
    }

    @Test
    public void measuredFeedNeedsAttribution() {
        assertFalse(PitchSourceLabel.decide(new PitchSourceLabel.Feed(
                PitchSourceLabel.Source.MEASURED_TRACKING, "IDSSE", Double.NaN, false, "")).showable());
        PitchSourceLabel.Decision ok = PitchSourceLabel.decide(new PitchSourceLabel.Feed(
                PitchSourceLabel.Source.MEASURED_TRACKING, "IDSSE", Double.NaN, false,
                "IDSSE, CC BY 4.0"));
        assertTrue(ok.showable());
        assertTrue(ok.label().startsWith("Measured tracking · IDSSE"));
    }
}
