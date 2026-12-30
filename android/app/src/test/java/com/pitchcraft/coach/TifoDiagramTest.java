package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Pure-geometry checks for the Tifo whiteboard diagrams. Plain JUnit, no Robolectric. */
public class TifoDiagramTest {
    private static final double DELTA = 1e-9;

    @Test public void barbsPointBackFromTheTip() {
        // A horizontal line to the right: both barbs sit left of the tip, one above, one below.
        double[] b = TifoDiagram.arrowBarbs(0, 0, 10, 0, 5, 30);
        assertEquals(10 - 5 * Math.cos(Math.toRadians(30)), b[0], DELTA);
        assertEquals(-5 * Math.sin(Math.toRadians(30)), b[1], DELTA);
        assertEquals(10 - 5 * Math.cos(Math.toRadians(30)), b[2], DELTA);
        assertEquals(5 * Math.sin(Math.toRadians(30)), b[3], DELTA);
        assertTrue(b[0] < 10 && b[2] < 10);
    }

    @Test public void barbsAreSymmetricAboutTheLine() {
        double[] b = TifoDiagram.arrowBarbs(2, 3, 8, 9, 4, 30);
        // Midpoint of the two barb endpoints lies on the line, behind the tip.
        double mx = (b[0] + b[2]) / 2, my = (b[1] + b[3]) / 2;
        // On the line from (2,3) to (8,9): y - 3 == x - 2.
        assertEquals(mx - 2, my - 3, DELTA);
        assertTrue(mx < 8 && my < 9);
        // Each barb is exactly barbLen from the tip.
        assertEquals(4, Math.hypot(b[0] - 8, b[1] - 9), DELTA);
        assertEquals(4, Math.hypot(b[2] - 8, b[3] - 9), DELTA);
    }

    @Test public void zeroLengthLineCollapsesOntoTheTip() {
        double[] b = TifoDiagram.arrowBarbs(5, 5, 5, 5, 5, 30);
        assertEquals(5, b[0], DELTA);
        assertEquals(5, b[1], DELTA);
        assertEquals(5, b[2], DELTA);
        assertEquals(5, b[3], DELTA);
    }

    @Test public void nonPositiveBarbLengthDrawsNothing() {
        double[] b = TifoDiagram.arrowBarbs(0, 0, 10, 0, 0, 30);
        assertEquals(10, b[0], DELTA);
        assertEquals(0, b[1], DELTA);
    }

    @Test public void nodeRadiusGrowsWithVolumeAndIsBounded() {
        assertEquals(3f, TifoDiagram.nodeRadiusDp(0, 10), 0f);
        assertEquals(8f, TifoDiagram.nodeRadiusDp(10, 10), 0f);
        assertEquals(3f + 5f * (float) Math.sqrt(0.5), TifoDiagram.nodeRadiusDp(5, 10), 1e-6f);
        assertEquals(8f, TifoDiagram.nodeRadiusDp(99, 10), 0f);
        assertEquals(3f, TifoDiagram.nodeRadiusDp(4, 0), 0f);
    }

    @Test public void edgeWidthGrowsWithUseAndIsBounded() {
        assertEquals(1f, TifoDiagram.edgeWidthDp(0, 6), 0f);
        assertEquals(3f, TifoDiagram.edgeWidthDp(6, 6), 0f);
        assertEquals(1f + 2f * (float) Math.sqrt(0.5), TifoDiagram.edgeWidthDp(3, 6), 1e-6f);
        assertEquals(3f, TifoDiagram.edgeWidthDp(99, 6), 0f);
        assertEquals(1f, TifoDiagram.edgeWidthDp(2, 0), 0f);
    }

    @Test public void curveBowsPerpendicularAndClamps() {
        double[] c = TifoDiagram.curveControl(0, 0, 10, 0, 0.2);
        assertEquals(5, c[0], DELTA);
        assertEquals(2, c[1], DELTA);
        double[] clamped = TifoDiagram.curveControl(0, 0, 10, 0, 9);
        assertEquals(3.5, clamped[1], DELTA);
        double[] zero = TifoDiagram.curveControl(4, 4, 4, 4, 0.2);
        assertEquals(4, zero[0], DELTA);
    }

    @Test public void trimStopsAtNodeRings() {
        double[] seg = TifoDiagram.trimEnds(0, 0, 10, 0, 2, 3);
        assertEquals(2, seg[0], DELTA);
        assertEquals(7, seg[2], DELTA);
        double[] capped = TifoDiagram.trimEnds(0, 0, 10, 0, 99, 99);
        assertEquals(4.5, capped[0], DELTA);
        assertEquals(5.5, capped[2], DELTA);
    }

    @Test public void labelCentreClampsInsidePitch() {
        assertEquals(10, TifoDiagram.clampLabelCentre(0, 20, 0, 100), DELTA);
        assertEquals(90, TifoDiagram.clampLabelCentre(100, 20, 0, 100), DELTA);
        assertEquals(50, TifoDiagram.clampLabelCentre(50, 200, 0, 100), DELTA);
    }

    @Test public void ringClearsItsDot() {
        assertEquals(8f, TifoDiagram.ringRadiusDp(6f), 0f);
        assertEquals(5f, TifoDiagram.ringRadiusDp(3f), 0f);
    }
}
