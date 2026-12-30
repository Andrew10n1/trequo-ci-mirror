package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The public contract must give exactly the same numbers as the internal geometry it wraps. */
public class TifoStyleTest {

    @Test
    public void arrowBarbsMatchTheInternalGeometry() {
        double[] public_ = TifoStyle.arrowBarbs(10, 10, 40, 30);
        double[] internal = TifoDiagram.arrowBarbs(10, 10, 40, 30,
                TifoStyle.ARROW_BARB_DP, TifoStyle.ARROW_HALF_ANGLE_DEG);
        assertArrayEquals(internal, public_, 1e-9);
    }

    @Test
    public void zeroLengthArrowCollapsesOntoTheTip() {
        double[] barbs = TifoStyle.arrowBarbs(5, 5, 5, 5);
        assertArrayEquals(new double[]{5, 5, 5, 5}, barbs, 1e-9);
    }

    @Test
    public void nodeAndEdgeSizesMatchTheInternalGeometry() {
        assertEquals(TifoDiagram.nodeRadiusDp(4, 8), TifoStyle.nodeRadiusDp(4, 8), 1e-6);
        assertEquals(TifoDiagram.edgeWidthDp(9, 20), TifoStyle.edgeWidthDp(9, 20), 1e-6);
        assertEquals(TifoDiagram.ringRadiusDp(6f), TifoStyle.ringRadiusDp(6f), 1e-6);
    }
}
