package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Calibration harness: hold-out checks against the one repo-held match
 * outside the calibration sample (Wyscout Liverpool–Manchester City 2018,
 * constants reproduced by scripts/sim_holdout_check.py) and
 * simulated-vs-sample checks over a seeded batch. The hold-out is weak
 * (n = 1 match, no xG) and the report must say so; these tests pin the
 * numbers and the honesty, not a validation claim the data cannot carry.
 */
public class SimCalibrationHarnessTest {

    @Test public void holdOutChecksMatchTheBundledAsset() {
        SimCalibrationHarness.Report report = SimCalibrationHarness.holdOut();
        assertTrue(report.holdOut);
        assertEquals(1, report.matches);
        assertEquals(6, report.checks.size());
        // Observed values computed from assets/wyscout/match-2499943.json.
        assertEquals(27.0, check(report, "shots").observed, 0.0);
        assertEquals(18.0, check(report, "fouls").observed, 0.0);
        assertEquals(5.0, check(report, "yellows").observed, 0.0);
        assertEquals(13.0 / 26.0, check(report, "same-next").observed, 1e-9);
        assertEquals(6.0 / 27.0, check(report, "late-share").observed, 1e-9);
        assertEquals(1.0, check(report, "trailing-leading").observed, 0.0);
        // Expected values derive from SimCalibration, not re-typed constants.
        assertEquals(SimCalibration.SHOTS_PER_TEAM_90 * 2.0,
                check(report, "shots").expected, 1e-9);
        assertEquals(SimCalibration.FOULS_PER_TEAM_90 * 2.0,
                check(report, "fouls").expected, 1e-9);
        assertEquals(SimCalibration.gameStateVolume(-1)
                        / SimCalibration.gameStateVolume(1),
                check(report, "trailing-leading").expected, 1e-9);
    }

    @Test public void holdOutDeviationsAreInsideTheApproximateBand() {
        SimCalibrationHarness.Report report = SimCalibrationHarness.holdOut();
        // Measured z on the 54-match calibration: shots, fouls, yellows,
        // same-next, late-share, trailing/leading all inside (see pins below).
        // |z| <= 1.96, yellows closest to the edge — one match, wide bands.
        for (SimCalibrationHarness.Check c : report.checks) {
            assertTrue(c.id + " z=" + c.z, c.withinBand);
            assertTrue(Math.abs(c.z) <= SimCalibrationHarness.Z_BAND);
        }
        assertEquals(report.checks.size(), report.withinBandCount());
        assertTrue(report.maxAbsZ() > 1.5);
        assertTrue(report.maxAbsZ() <= SimCalibrationHarness.Z_BAND);
        assertEquals(1.02, check(report, "shots").z, 0.02);
        assertEquals(-1.50, check(report, "fouls").z, 0.02);
        assertEquals(1.14, check(report, "yellows").z, 0.02);
    }

    @Test public void unseenTournamentHoldOutPinsObservedAndHonestMiss() {
        SimCalibrationHarness.Report report =
                SimCalibrationHarness.unseenTournamentHoldOut();
        assertTrue(report.holdOut);
        assertTrue(report.unseenTournament);
        assertEquals(24, report.matches);
        assertEquals(7, report.checks.size());
        // Observed values computed from the 24 unseen StatsBomb event files
        // (ids in docs/sim-calibration-2026-12-29.md), never fitted.
        assertEquals(608.0 / 24.0, check(report, "shots").observed, 1e-9);
        assertEquals(672.0 / 24.0, check(report, "fouls").observed, 1e-9);
        assertEquals(75.0 / 24.0, check(report, "yellows").observed, 1e-9);
        assertEquals(343.0 / 584.0, check(report, "same-next").observed, 1e-9);
        assertEquals(131.0 / 608.0, check(report, "late-share").observed, 1e-9);
        assertEquals(214.0 / 598.0, check(report, "set-piece-share").observed, 1e-9);
        assertEquals(178.0 / 154.0, check(report, "trailing-leading").observed, 1e-9);
        // 6 of 7 inside the approximate band; momentum is the honest miss
        // (58.7% unseen vs 63.0% sample) and must stay visible, not retuned.
        assertEquals(6, report.withinBandCount());
        assertFalse(check(report, "same-next").withinBand);
        assertEquals(-2.14, check(report, "same-next").z, 0.02);
        assertEquals(1.76, check(report, "shots").z, 0.02);
        for (SimCalibrationHarness.Check c : report.checks) {
            if (!"same-next".equals(c.id)) {
                assertTrue(c.id + " z=" + c.z, c.withinBand);
            }
        }
        assertTrue(report.summaryLine(false).contains("58.7%"));
        assertTrue(report.summaryLine(false).contains("unvalidated"));
        assertTrue(report.summaryLine(true).contains("58,7"));
        assertFalse(report.summaryLine(true).equals(report.summaryLine(false)));
        for (SimCalibrationHarness.Check c : report.checks) {
            assertFalse(c.line(false).isEmpty());
            assertFalse(c.line(true).equals(c.line(false)));
            assertFalse(c.displayName(true).equals(c.displayName(false)));
        }
    }

    @Test public void leagueHoldOutPinsObservedAndHonestMisses() {
        SimCalibrationHarness.Report report =
                SimCalibrationHarness.leagueHoldOut();
        assertTrue(report.holdOut);
        assertTrue(report.leagueHoldOut);
        assertFalse(report.unseenTournament);
        assertEquals(30, report.matches);
        assertEquals(7, report.checks.size());
        // Observed values computed from the 30 league event files (ids in
        // docs/sim-calibration-2026-12-29.md), never fitted; aggregation
        // first reproduced the unseen-tournament aggregates exactly.
        assertEquals(756.0 / 30.0, check(report, "shots").observed, 1e-9);
        assertEquals(918.0 / 30.0, check(report, "fouls").observed, 1e-9);
        assertEquals(128.0 / 30.0, check(report, "yellows").observed, 1e-9);
        assertEquals(443.0 / 726.0, check(report, "same-next").observed, 1e-9);
        assertEquals(170.0 / 756.0, check(report, "late-share").observed, 1e-9);
        assertEquals(279.0 / 742.0, check(report, "set-piece-share").observed, 1e-9);
        assertEquals(209.0 / 186.0, check(report, "trailing-leading").observed, 1e-9);
        // 5 of 7 inside the approximate band; fouls and yellows are the
        // honest misses (league fouls/cards above tournament expectation)
        // and must stay visible, not retuned. Momentum lands inside here.
        assertEquals(5, report.withinBandCount());
        assertFalse(check(report, "fouls").withinBand);
        assertFalse(check(report, "yellows").withinBand);
        assertEquals(3.53, check(report, "fouls").z, 0.02);
        assertEquals(3.25, check(report, "yellows").z, 0.02);
        assertEquals(1.81, check(report, "shots").z, 0.02);
        assertEquals(-1.11, check(report, "same-next").z, 0.02);
        for (SimCalibrationHarness.Check c : report.checks) {
            if (!"fouls".equals(c.id) && !"yellows".equals(c.id)) {
                assertTrue(c.id + " z=" + c.z, c.withinBand);
            }
        }
        String[] enSummaryMarkers = {"30.6", "unvalidated"};
        for (String marker : enSummaryMarkers) {
            assertTrue(marker, report.summaryLine(false).contains(marker));
        }
        String[] deSummaryMarkers = {"30,6"};
        for (String marker : deSummaryMarkers) {
            assertTrue(marker, report.summaryLine(true).contains(marker));
        }
        assertFalse(report.summaryLine(true).equals(report.summaryLine(false)));
        // Model notes EN+DE carry the league result and the youth limit.
        String[] enNoteMarkers = {"30 unseen StatsBomb league matches"};
        for (String marker : enNoteMarkers) {
            assertTrue(marker,
                    String.join(" ", SimCalibration.modelNotes()).contains(marker));
        }
        String[] deNoteMarkers = {"30 ungesehenen StatsBomb-Ligaspielen"};
        for (String marker : deNoteMarkers) {
            assertTrue(marker, String.join(" ", SimCalibration.modelNotes(true))
                    .contains(marker));
        }
    }

    @Test public void womenHoldOutPinsObservedAndHonestNonTransfer() {
        SimCalibrationHarness.Report report =
                SimCalibrationHarness.womenHoldOut();
        assertTrue(report.holdOut);
        assertTrue(report.womenHoldOut);
        assertFalse(report.leagueHoldOut);
        assertFalse(report.unseenTournament);
        assertEquals(64, report.matches);
        assertEquals(7, report.checks.size());
        // Observed values computed from all 64 Women's World Cup 2023
        // StatsBomb event files (docs/sim-calibration-2026-12-29.md),
        // never fitted; aggregation first reproduced the
        // unseen-tournament aggregates exactly.
        assertEquals(1678.0 / 64.0, check(report, "shots").observed, 1e-9);
        assertEquals(1419.0 / 64.0, check(report, "fouls").observed, 1e-9);
        assertEquals(111.0 / 64.0, check(report, "yellows").observed, 1e-9);
        assertEquals(1079.0 / 1614.0, check(report, "same-next").observed,
                1e-9);
        assertEquals(494.0 / 1678.0, check(report, "late-share").observed,
                1e-9);
        assertEquals(570.0 / 1608.0,
                check(report, "set-piece-share").observed, 1e-9);
        assertEquals(362.0 / 565.0,
                check(report, "trailing-leading").observed, 1e-9);
        // Only 1 of 7 inside the approximate band (set-piece share): the
        // men's tournament calibration does not transfer unchanged to
        // women's football, and that miss must stay visible, not retuned.
        assertEquals(1, report.withinBandCount());
        assertTrue(check(report, "set-piece-share").withinBand);
        for (SimCalibrationHarness.Check c : report.checks) {
            if (!"set-piece-share".equals(c.id)) {
                assertFalse(c.id + " z=" + c.z, c.withinBand);
            }
        }
        assertEquals(4.33, check(report, "shots").z, 0.02);
        assertEquals(-7.77, check(report, "fouls").z, 0.02);
        assertEquals(-6.57, check(report, "yellows").z, 0.02);
        assertEquals(3.21, check(report, "same-next").z, 0.02);
        assertEquals(8.54, check(report, "late-share").z, 0.02);
        assertEquals(-7.35, check(report, "trailing-leading").z, 0.02);
        assertTrue(report.summaryLine(false).contains("26.2"));
        assertTrue(report.summaryLine(false).contains("unvalidated"));
        assertTrue(report.summaryLine(true).contains("26,2"));
        assertFalse(report.summaryLine(true).equals(report.summaryLine(false)));
        // Model notes EN+DE carry the women's result and the youth limit.
        assertTrue(String.join(" ", SimCalibration.modelNotes())
                .contains("64 Women's World Cup 2023"));
        assertTrue(String.join(" ", SimCalibration.modelNotes(true))
                .contains("64 Spielen der Frauen-WM 2023"));
    }

    @Test public void simulatedBatchStaysInsidePinnedToleranceBands() {
        SimCalibrationHarness.Report report =
                SimCalibrationHarness.simulated(400, 20261227L);
        assertFalse(report.holdOut);
        assertEquals(400, report.matches);
        assertEquals(7, report.checks.size());
        for (SimCalibrationHarness.Check c : report.checks) {
            assertTrue(c.id + " observed=" + c.observed + " expected=" + c.expected
                    + " z=" + c.z, c.withinBand);
        }
        assertEquals(report.checks.size(), report.withinBandCount());
        // Goals follow sample xG per 90, never the sample's 2.63 goals/match.
        assertTrue(check(report, "sim-goals").observed < 3.5);
        assertEquals(22.2, check(report, "sim-shots").expected, 0.0);
        assertEquals(2.31, check(report, "sim-xg").expected, 0.0);
    }

    @Test public void simulatedBatchIsDeterministicAndClamped() {
        SimCalibrationHarness.Report a = SimCalibrationHarness.simulated(50, 7L);
        SimCalibrationHarness.Report b = SimCalibrationHarness.simulated(50, 7L);
        assertEquals(a.checks.size(), b.checks.size());
        for (int i = 0; i < a.checks.size(); i++) {
            assertEquals(a.checks.get(i).observed, b.checks.get(i).observed, 0.0);
        }
        assertEquals(1, SimCalibrationHarness.simulated(0, 7L).matches);
    }

    @Test public void linesAreBilingualAndCarryTheHonesty() {
        SimCalibrationHarness.Report holdOut = SimCalibrationHarness.holdOut();
        assertFalse(holdOut.summaryLine(false).isEmpty());
        assertFalse(holdOut.summaryLine(true).equals(holdOut.summaryLine(false)));
        for (SimCalibrationHarness.Check c : holdOut.checks) {
            assertFalse(c.line(false).isEmpty());
            assertFalse(c.line(true).equals(c.line(false)));
            assertFalse(c.displayName(true).equals(c.displayName(false)));
        }
        SimCalibrationHarness.Report simulated =
                SimCalibrationHarness.simulated(20, 7L);
        assertFalse(simulated.summaryLine(false).isEmpty());
        assertFalse(simulated.summaryLine(true)
                .equals(simulated.summaryLine(false)));
        assertFalse(SimCalibrationHarness.HOLD_OUT_LABEL
                .equals(SimCalibrationHarness.HOLD_OUT_LABEL_DE));
    }

    private static SimCalibrationHarness.Check check(
            SimCalibrationHarness.Report report, String id) {
        for (SimCalibrationHarness.Check c : report.checks) {
            if (c.id.equals(id)) return c;
        }
        throw new AssertionError("missing check " + id);
    }
}
