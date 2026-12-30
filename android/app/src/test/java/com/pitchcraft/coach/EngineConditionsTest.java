package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

/**
 * Tests for the conditions and lineup layer added on top of the calibrated engine.
 * DRY must reproduce the calibration default exactly; wetter surfaces must sit inside
 * the labelled-assumption direction (fewer shots, more fouls, faster momentum decay)
 * without leaving the calibrated tolerance band.
 *
 * <p>Pure JUnit, no Android/org.json.
 */
public class EngineConditionsTest {

    private static final int MATCHES = 2000;

    private static double[] totals(CalibratedMatchEngine.Conditions c) {
        long shots = 0, fouls = 0;
        for (int i = 0; i < MATCHES; i++) {
            CalibratedMatchEngine.Result r = CalibratedMatchEngine.simulate(
                    20261212L + i, 1.0, 1.0, 1.0, 1.0, c);
            shots += r.totalShots();
            fouls += r.yellows; // proxies foul volume via its fixed share
        }
        return new double[]{shots / (double) MATCHES, fouls / (double) MATCHES};
    }

    @Test public void dryReproducesCalibrationDefault() {
        CalibratedMatchEngine.Result viaConditions = CalibratedMatchEngine.simulate(
                42L, 1.0, 1.0, 1.0, 1.0, CalibratedMatchEngine.Conditions.DRY);
        CalibratedMatchEngine.Result plain = CalibratedMatchEngine.simulate(42L);
        assertEquals(plain.totalGoals(), viaConditions.totalGoals());
        assertEquals(plain.totalShots(), viaConditions.totalShots());
        assertEquals(plain.yellows, viaConditions.yellows);
        assertEquals(plain.xgFor, viaConditions.xgFor, 1e-12);
    }

    @Test public void wetterSurfacesMeanFewerShotsAndMoreDisciplineEvents() {
        double[] dry = totals(CalibratedMatchEngine.Conditions.DRY);
        double[] wet = totals(CalibratedMatchEngine.Conditions.WET);
        double[] heavy = totals(CalibratedMatchEngine.Conditions.HEAVY);
        assertTrue("wet shots " + wet[0] + " < dry " + dry[0], wet[0] < dry[0]);
        assertTrue("heavy shots " + heavy[0] + " < wet " + wet[0], heavy[0] < wet[0]);
        assertTrue("wet fouls/yellows " + wet[1] + " > dry " + dry[1], wet[1] > dry[1]);
        assertTrue("heavy yellows " + heavy[1] + " > wet " + wet[1], heavy[1] > wet[1]);
    }

    @Test public void wetMomentumFadesFasterThanDry() {
        // One seed is not comparable: different multipliers change the Poisson draws,
        // so sequences diverge. Over many seeds the stationary |momentum| scales with
        // the memory constant, so wet (9' memory, 0.97 volume, 0.95 quality) must sit
        // clearly below dry (12' memory) in expectation.
        double dryTail = 0.0, wetTail = 0.0;
        for (int i = 0; i < MATCHES; i++) {
            CalibratedMatchEngine.Result dry = CalibratedMatchEngine.simulate(
                    20261212L + i, 1.0, 1.0, 1.0, 1.0, CalibratedMatchEngine.Conditions.DRY);
            CalibratedMatchEngine.Result wet = CalibratedMatchEngine.simulate(
                    20261212L + i, 1.0, 1.0, 1.0, 1.0, CalibratedMatchEngine.Conditions.WET);
            for (int m = 75; m <= 90; m++) {
                dryTail += Math.abs(dry.momentumByMinute[m]);
                wetTail += Math.abs(wet.momentumByMinute[m]);
            }
        }
        assertTrue("wet |momentum| " + wetTail + " < dry " + dryTail, wetTail < dryTail);
    }

    @Test public void emptyLineupComposesToNeutral() {
        CalibratedMatchEngine.Lineup empty = new CalibratedMatchEngine.Lineup(null);
        assertEquals(1.0, empty.attackMultiplier(), 1e-9);
        assertEquals(1.0, empty.defenceMultiplier(), 1e-9);
        CalibratedMatchEngine.Result viaLineup = CalibratedMatchEngine.simulate(
                42L, empty, empty, CalibratedMatchEngine.Conditions.DRY);
        CalibratedMatchEngine.Result plain = CalibratedMatchEngine.simulate(42L);
        assertEquals(plain.totalShots(), viaLineup.totalShots());
    }

    @Test public void lineupMeanComposesToOneForEvenSquad() {
        CalibratedMatchEngine.Lineup squad = new CalibratedMatchEngine.Lineup(Arrays.asList(
                new CalibratedMatchEngine.PlayerFactor("A", 1.4, 0.7),
                new CalibratedMatchEngine.PlayerFactor("B", 0.6, 1.3)));
        assertEquals(1.0, squad.attackMultiplier(), 1e-9);
        assertEquals(1.0, squad.defenceMultiplier(), 1e-9);
        assertEquals(2, squad.players().size());
        assertEquals(Collections.emptyList(),
                new CalibratedMatchEngine.Lineup(Collections.emptyList()).players());
    }
}
