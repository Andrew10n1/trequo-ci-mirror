package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The one pitch model: every source normalises to 120 x 80 on import, away team flipped. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PitchNormalizerTest {

    @Test
    public void statsBombIsIdentityClamped() {
        double[] p = PitchNormalizer.fromStatsBomb(60.0, 40.0);
        assertEquals(60.0, p[0], 0.001);
        assertEquals(40.0, p[1], 0.001);
        double[] c = PitchNormalizer.fromStatsBomb(200.0, -5.0);
        assertEquals(120.0, c[0], 0.001);
        assertEquals(0.0, c[1], 0.001);
    }

    @Test
    public void statsBombNullIsNaN() {
        double[] p = PitchNormalizer.fromStatsBomb(null, 40.0);
        assertTrue(Double.isNaN(p[0]));
    }

    @Test
    public void elevenFootyScalesMetres() {
        // Attacked goal centre (105, 34) metres -> (120, 40) on the model pitch.
        double[] g = PitchNormalizer.from11Footy(105.0, 34.0);
        assertEquals(120.0, g[0], 0.001);
        assertEquals(40.0, g[1], 0.001);
        // Own goal line (0, 0) -> (0, 0).
        double[] o = PitchNormalizer.from11Footy(0.0, 0.0);
        assertEquals(0.0, o[0], 0.001);
        assertEquals(0.0, o[1], 0.001);
        // Centre spot (52.5, 34) -> (60, 40).
        double[] c = PitchNormalizer.from11Footy(52.5, 34.0);
        assertEquals(60.0, c[0], 0.001);
        assertEquals(40.0, c[1], 0.001);
    }

    @Test
    public void flipMirrorsBothAxes() {
        double[] f = PitchNormalizer.flip(120.0, 40.0);
        assertEquals(0.0, f[0], 0.001);
        assertEquals(40.0, f[1], 0.001);
        double[] g = PitchNormalizer.flip(90.0, 10.0);
        assertEquals(30.0, g[0], 0.001);
        assertEquals(70.0, g[1], 0.001);
    }

    @Test
    public void toFixedFlipsOnlyAway() {
        double[] home = PitchNormalizer.toFixed(90.0, 10.0, false);
        assertEquals(90.0, home[0], 0.001);
        double[] away = PitchNormalizer.toFixed(90.0, 10.0, true);
        assertEquals(30.0, away[0], 0.001);
        assertEquals(70.0, away[1], 0.001);
    }

    @Test
    public void scale100ScalesOnly() {
        double[] p = PitchNormalizer.scale100(100.0, 50.0);
        assertEquals(120.0, p[0], 0.001);
        assertEquals(40.0, p[1], 0.001);
    }
}
