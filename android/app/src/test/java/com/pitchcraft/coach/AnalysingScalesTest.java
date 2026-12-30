package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Analysing scales (spec §3.2/§3.4): absolute edge bands, scaled barbs, xG radii.
 * Plain JUnit, no Robolectric — the scales are pure functions.
 */
public class AnalysingScalesTest {
    private static final double DELTA = 1e-9;

    @Test public void dataEdgeWidthFollowsTheAbsoluteBands() {
        assertEquals(1.5, StatsBombPitchOverlays.dataEdgeWidthDp(0), DELTA);
        assertEquals(1.5, StatsBombPitchOverlays.dataEdgeWidthDp(1), DELTA);
        assertEquals(2.5, StatsBombPitchOverlays.dataEdgeWidthDp(2), DELTA);
        assertEquals(2.5, StatsBombPitchOverlays.dataEdgeWidthDp(4), DELTA);
        assertEquals(3.5, StatsBombPitchOverlays.dataEdgeWidthDp(5), DELTA);
        assertEquals(3.5, StatsBombPitchOverlays.dataEdgeWidthDp(9), DELTA);
        assertEquals(5.0, StatsBombPitchOverlays.dataEdgeWidthDp(10), DELTA);
        assertEquals(5.0, StatsBombPitchOverlays.dataEdgeWidthDp(19), DELTA);
        // 20+ tops out at 6.5 dp: above that the exact count carries the information.
        assertEquals(6.5, StatsBombPitchOverlays.dataEdgeWidthDp(20), DELTA);
        assertEquals(6.5, StatsBombPitchOverlays.dataEdgeWidthDp(40), DELTA);
    }

    @Test public void dataBarbScalesWithEdgeWidthAndNeverShrinksBelowFive() {
        assertEquals(5.0, StatsBombPitchOverlays.dataBarbDp(1.5), DELTA);
        assertEquals(5.0, StatsBombPitchOverlays.dataBarbDp(2.5), DELTA);
        assertEquals(7.0, StatsBombPitchOverlays.dataBarbDp(3.5), DELTA);
        assertEquals(10.0, StatsBombPitchOverlays.dataBarbDp(5.0), DELTA);
        assertEquals(13.0, StatsBombPitchOverlays.dataBarbDp(6.5), DELTA);
    }

    @Test public void goldLinksAreTheTwentyPlusBandOnly() {
        assertTrue(!StatsBombPitchOverlays.isGoldLink(19));
        assertTrue(StatsBombPitchOverlays.isGoldLink(20));
        assertTrue(StatsBombPitchOverlays.isGoldLink(40));
    }

    @Test public void xgRadiusKeyMatchesTheLegendValues() {
        // The legend size key (spec §3.4) is radiusForXg: 0.05 -> 3.45, 0.25 -> 5.25, 0.75 -> 9.75.
        assertEquals(3.45, StatsBombPitchOverlays.radiusForXg(0.05, false), DELTA);
        assertEquals(5.25, StatsBombPitchOverlays.radiusForXg(0.25, false), DELTA);
        assertEquals(9.75, StatsBombPitchOverlays.radiusForXg(0.75, false), DELTA);
        // And the kept scale itself: 3 + 9 * xG, capped at 12, goal floored at 6.
        assertEquals(3.0, StatsBombPitchOverlays.radiusForXg(0.0, false), DELTA);
        assertEquals(12.0, StatsBombPitchOverlays.radiusForXg(1.5, false), DELTA);
        assertEquals(6.0, StatsBombPitchOverlays.radiusForXg(0.0, true), DELTA);
    }
}
