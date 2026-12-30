package com.pitchcraft.coach.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Coordinate mapping tests. Every expected value is pinned by a fact
 * verified live on 5 Dec 2026 (see the tracking lane NOTES.md):
 * - SkillCorner centre-origin metres: identity on a 105x68 pitch.
 * - Metrica (0.5, 0.5) is the kick-off spot and must map to (0, 0).
 * - IDSSE kick-off event (52.5, 34.0) must map to (0, 0).
 *
 * Ported from Kotlin to Java in the integration lane (5 Dec 2026); the app
 * is Java-only, so no Kotlin was added to the build.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PitchMappingTest {

    private void assertPoint(double expectedX, double expectedY, PitchPoint actual) {
        assertEquals(expectedX, actual.x, 1e-9);
        assertEquals(expectedY, actual.y, 1e-9);
    }

    @Test
    public void skillcornerIsIdentityOn105x68Pitch() {
        assertPoint(-27.8, 1.92, PitchMapping.skillCornerToCanonical(-27.8, 1.92));
        assertPoint(0.0, 0.0, PitchMapping.skillCornerToCanonical(0.0, 0.0));
        // Ball at 56.18 in the real frame 2717: just beyond the +x line,
        // mapping must not clamp it.
        assertPoint(56.18, 27.12, PitchMapping.skillCornerToCanonical(56.18, 27.12));
    }

    @Test
    public void skillcornerScalesNonStandardPitchToCanonical() {
        // A 100x64 pitch: scale to 105x68.
        assertPoint(52.5, 34.0, PitchMapping.skillCornerToCanonical(50.0, 32.0, 100.0, 64.0));
        assertPoint(-52.5, -34.0, PitchMapping.skillCornerToCanonical(-50.0, -32.0, 100.0, 64.0));
    }

    @Test
    public void metricaKickoffSpotMapsToCentre() {
        assertPoint(0.0, 0.0, PitchMapping.metricaToCanonical(0.5, 0.5));
    }

    @Test
    public void metricaCornersMapToPitchCorners() {
        // (0,0) top-left -> (-52.5, +34); (1,1) bottom-right -> (+52.5, -34).
        assertPoint(-52.5, 34.0, PitchMapping.metricaToCanonical(0.0, 0.0));
        assertPoint(52.5, -34.0, PitchMapping.metricaToCanonical(1.0, 1.0));
        assertPoint(52.5, 34.0, PitchMapping.metricaToCanonical(1.0, 0.0));
        assertPoint(-52.5, -34.0, PitchMapping.metricaToCanonical(0.0, 1.0));
    }

    @Test
    public void metricaRoundTripsThroughCanonical() {
        double originalU = 0.32648; // real Game 1 values
        double originalV = 0.65322;
        PitchPoint canonical = PitchMapping.metricaToCanonical(originalU, originalV);
        PitchMapping.MetricaPoint back = PitchMapping.canonicalToMetrica(canonical);
        assertEquals(originalU, back.u, 1e-9);
        assertEquals(originalV, back.v, 1e-9);
    }

    @Test
    public void idsseEventKickoffMapsToCentre() {
        // Real J03WMX kick-off: X-Position 52.50, Y-Position 34.00.
        assertPoint(0.0, 0.0, PitchMapping.idsseEventToCanonical(52.5, 34.0));
        assertPoint(-52.5, -34.0, PitchMapping.idsseEventToCanonical(0.0, 0.0));
        assertPoint(52.5, 34.0, PitchMapping.idsseEventToCanonical(105.0, 68.0));
    }

    @Test
    public void idsseTrackingIsIdentityOn105x68Pitch() {
        // Real J03WMX referee frame: X 19.95, Y -34.45 (just off the pitch).
        assertPoint(19.95, -34.45, PitchMapping.idsseTrackingToCanonical(19.95, -34.45));
    }

    @Test
    public void attackDirectionFlipsAtHalfTime() {
        AttackDirection homeP1 = PitchMapping.attackDirection(TeamSide.HOME, 1, AttackDirection.PLUS_X);
        AttackDirection homeP2 = PitchMapping.attackDirection(TeamSide.HOME, 2, AttackDirection.PLUS_X);
        AttackDirection awayP1 = PitchMapping.attackDirection(TeamSide.AWAY, 1, AttackDirection.PLUS_X);
        assertEquals(AttackDirection.PLUS_X, homeP1);
        assertEquals(AttackDirection.MINUS_X, homeP2);
        assertEquals(AttackDirection.MINUS_X, awayP1);
    }

    @Test
    public void attackingFrameAlwaysPointsPlusXAtGoalAttacked() {
        PitchPoint point = new PitchPoint(10.0, 5.0);
        PitchPoint flipped = PitchMapping.toAttackingFrame(point, TeamSide.AWAY, 1, AttackDirection.PLUS_X);
        assertPoint(-10.0, -5.0, flipped);
        PitchPoint kept = PitchMapping.toAttackingFrame(point, TeamSide.HOME, 1, AttackDirection.PLUS_X);
        assertPoint(10.0, 5.0, kept);
    }

    @Test
    public void pitchContainsChecksBounds() {
        assertTrue(Pitch.STANDARD.contains(new PitchPoint(0.0, 0.0)));
        assertTrue(Pitch.STANDARD.contains(new PitchPoint(52.5, 34.0)));
        assertTrue(!Pitch.STANDARD.contains(new PitchPoint(52.51, 0.0)));
        assertTrue(!Pitch.STANDARD.contains(new PitchPoint(0.0, -34.01)));
    }
}
