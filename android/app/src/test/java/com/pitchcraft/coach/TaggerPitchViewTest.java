package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Coordinate mapping for the tagger pitch. Pure JVM: exercises {@link TaggerPitchMath}, the view's only logic. */
public class TaggerPitchViewTest {

    private static final double EPS = 1e-9;

    @Test
    public void touchAtTopLeftCornerIsOrigin() {
        double[] at = TaggerPitchMath.normalise(10f, 20f, 10f, 20f, 200f, 100f);
        assertEquals(0.0, at[0], EPS);
        assertEquals(0.0, at[1], EPS);
    }

    @Test
    public void touchAtBottomRightCornerIsOne() {
        double[] at = TaggerPitchMath.normalise(210f, 120f, 10f, 20f, 200f, 100f);
        assertEquals(1.0, at[0], EPS);
        assertEquals(1.0, at[1], EPS);
    }

    @Test
    public void touchInMiddleIsHalf() {
        double[] at = TaggerPitchMath.normalise(110f, 70f, 10f, 20f, 200f, 100f);
        assertEquals(0.5, at[0], EPS);
        assertEquals(0.5, at[1], EPS);
    }

    @Test
    public void xRunsAlongTheLengthAndYAcrossTheWidth() {
        double[] at = TaggerPitchMath.normalise(60f, 20f, 10f, 20f, 200f, 100f);
        assertEquals(0.25, at[0], EPS);
        assertEquals(0.0, at[1], EPS);
    }

    @Test
    public void touchOutsideThePitchIsClampedToTheEdge() {
        double[] left = TaggerPitchMath.normalise(-50f, 70f, 10f, 20f, 200f, 100f);
        assertEquals(0.0, left[0], EPS);
        double[] far = TaggerPitchMath.normalise(900f, 900f, 10f, 20f, 200f, 100f);
        assertEquals(1.0, far[0], EPS);
        assertEquals(1.0, far[1], EPS);
    }

    @Test
    public void zeroSizeOrNanTouchFallsBackToCentre() {
        double[] zero = TaggerPitchMath.normalise(5f, 5f, 0f, 0f, 0f, 0f);
        assertEquals(0.5, zero[0], EPS);
        assertEquals(0.5, zero[1], EPS);
        double[] nan = TaggerPitchMath.normalise(Float.NaN, 5f, 0f, 0f, 100f, 100f);
        assertEquals(0.5, nan[0], EPS);
        assertEquals(0.5, nan[1], EPS);
    }

    @Test
    public void pixelMappingIsTheInverseOfTouchMapping() {
        double[] at = TaggerPitchMath.normalise(150f, 45f, 8f, 8f, 300f, 200f);
        assertEquals(150f, TaggerPitchMath.toPixel(at[0], 8f, 300f), 1e-3f);
        assertEquals(45f, TaggerPitchMath.toPixel(at[1], 8f, 200f), 1e-3f);
    }

    @Test
    public void pixelMappingClampsToThePitch() {
        assertEquals(10f, TaggerPitchMath.toPixel(-0.3, 10f, 200f), 1e-4f);
        assertEquals(210f, TaggerPitchMath.toPixel(1.7, 10f, 200f), 1e-4f);
    }

    @Test
    public void clampTurnsNanIntoCentre() {
        assertEquals(0.5, TaggerPitchMath.clamp(Double.NaN), EPS);
        assertEquals(0.0, TaggerPitchMath.clamp(-2.0), EPS);
        assertEquals(1.0, TaggerPitchMath.clamp(2.0), EPS);
    }

    @Test
    public void defaultPlacementReadsAsCentre() {
        assertEquals("centre", TaggerPitchMath.describe(0.5, 0.5));
    }

    @Test
    public void placedPointReadsAsPercentAlongAndAcross() {
        assertEquals("72% along, 30% across", TaggerPitchMath.describe(0.72, 0.3));
        assertEquals("0% along, 100% across", TaggerPitchMath.describe(-1.0, 4.0));
    }
}
