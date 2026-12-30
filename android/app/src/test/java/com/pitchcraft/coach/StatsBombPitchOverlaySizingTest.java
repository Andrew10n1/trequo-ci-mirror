package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Sizing rules for the StatsBomb pitch overlays. Pure functions; no Android drawing involved. */
public class StatsBombPitchOverlaySizingTest {

    @Test
    public void shotRadiusStartsAtThreeDpAndCapsAtTwelve() {
        assertEquals(3.0, StatsBombPitchOverlays.radiusForXg(0.0, false), 1e-9);
        assertEquals(12.0, StatsBombPitchOverlays.radiusForXg(1.0, false), 1e-9);
        assertEquals(12.0, StatsBombPitchOverlays.radiusForXg(5.0, false), 1e-9);
    }

    @Test
    public void goalsNeverDrawSmallerThanSixDp() {
        assertEquals(6.0, StatsBombPitchOverlays.radiusForXg(0.0, true), 1e-9);
    }

    @Test
    public void negativeXgIsTreatedAsZero() {
        assertEquals(3.0, StatsBombPitchOverlays.radiusForXg(-0.4, false), 1e-9);
    }

    @Test
    public void edgeWidthBandsAreAbsoluteAndCapped() {
        assertEquals(1.5, StatsBombPitchOverlays.dataEdgeWidthDp(1), 1e-9);
        assertEquals(2.5, StatsBombPitchOverlays.dataEdgeWidthDp(4), 1e-9);
        assertEquals(3.5, StatsBombPitchOverlays.dataEdgeWidthDp(9), 1e-9);
        assertEquals(5.0, StatsBombPitchOverlays.dataEdgeWidthDp(19), 1e-9);
        assertEquals(6.5, StatsBombPitchOverlays.dataEdgeWidthDp(40), 1e-9);
    }

    @Test
    public void arrowBarbIsNeverBelowFiveDp() {
        assertEquals(5.0, StatsBombPitchOverlays.dataBarbDp(1.5), 1e-9);
        assertEquals(13.0, StatsBombPitchOverlays.dataBarbDp(6.5), 1e-9);
    }

    @Test
    public void goldOnlyFromTwentyUses() {
        assertFalse(StatsBombPitchOverlays.isGoldLink(19));
        assertTrue(StatsBombPitchOverlays.isGoldLink(20));
    }
}
