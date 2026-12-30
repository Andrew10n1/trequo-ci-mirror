package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Pitch-corner homography: known answers for a full frame and a trapezoid. */
public class PitchCornerCalibrationTest {

    private static final double EPS = 1e-6;

    @Test
    public void fullFrameMapsCornersToPitchCorners() {
        PitchCornerCalibration c = PitchCornerCalibration.fromCorners(new double[]{0, 0, 1, 0, 1, 1, 0, 1});
        assertNotNull(c);
        assertPoint(0, 0, c.frameToPitch(0, 0));
        assertPoint(105, 0, c.frameToPitch(1, 0));
        assertPoint(105, 68, c.frameToPitch(1, 1));
        assertPoint(0, 68, c.frameToPitch(0, 1));
    }

    @Test
    public void fullFrameCentreIsHalfwayPoint() {
        PitchCornerCalibration c = PitchCornerCalibration.fromCorners(new double[]{0, 0, 1, 0, 1, 1, 0, 1});
        assertPoint(52.5, 34, c.frameToPitch(0.5, 0.5));
    }

    @Test
    public void trapezoidCornersMapToPitchCornersAndInverseRoundTrips() {
        // Broadcast-style view: far touchline is shorter than the near one.
        double[] corners = {0.25, 0.30, 0.75, 0.30, 0.95, 0.90, 0.05, 0.90};
        PitchCornerCalibration c = PitchCornerCalibration.fromCorners(corners);
        assertNotNull(c);
        assertPoint(0, 0, c.frameToPitch(0.25, 0.30));
        assertPoint(105, 68, c.frameToPitch(0.95, 0.90));
        double[] back = c.pitchToFrame(52.5, 34);
        double[] forward = c.frameToPitch(back[0], back[1]);
        assertPoint(52.5, 34, forward);
        assertTrue(c.containsFramePoint(0.5, 0.6));
        assertFalse(c.containsFramePoint(0.5, 0.1));
    }

    @Test
    public void rejectsCollinearOrOutOfRangeCorners() {
        assertNull(PitchCornerCalibration.fromCorners(new double[]{0, 0, 0.5, 0, 1, 0, 0.5, 0.5}));
        assertNull(PitchCornerCalibration.fromCorners(new double[]{0, 0, 1.5, 0, 1, 1, 0, 1}));
        assertNull(PitchCornerCalibration.fromCorners(new double[]{0, 0, 1, 0, 1, 1}));
        assertNull(PitchCornerCalibration.fromCorners(null));
    }

    @Test
    public void rejectsSelfCrossingBowtie() {
        // Points 2 and 3 swapped: the quadrilateral crosses itself.
        assertNull(PitchCornerCalibration.fromCorners(new double[]{0, 0, 1, 1, 1, 0, 0, 1}));
    }

    @Test
    public void rejectsTinyArea() {
        assertNull(PitchCornerCalibration.fromCorners(new double[]{0.4, 0.4, 0.45, 0.4, 0.45, 0.45, 0.4, 0.45}));
    }

    private static void assertPoint(double x, double y, double[] p) {
        assertNotNull(p);
        assertEquals(x, p[0], EPS);
        assertEquals(y, p[1], EPS);
    }
}
