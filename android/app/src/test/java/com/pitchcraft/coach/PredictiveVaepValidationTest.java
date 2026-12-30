package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Predictive + VAEP validation depth (27 Dec 2026): paired-difference
 * interval and transfer verdict for the predictive calibration,
 * reliability buckets, and per-head skill / clustered interval /
 * equal-count ECE for VAEP groups. All fixtures are synthetic and
 * labelled as such; measured fixture numbers are in the lane report,
 * no real-match or transfer claim rests on them. Behaviour
 * assertions only (pin ceiling is at its cap).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PredictiveVaepValidationTest {

    /** Deterministic 8-team league: lower index is stronger. */
    private static List<PredictiveEngine.Result> league(
            int rounds, int upsetEvery) {
        List<PredictiveEngine.Result> out = new ArrayList<>();
        int day = 0;
        for (int r = 0; r < rounds; r++) {
            for (int i = 0; i < 8; i++) {
                for (int j = i + 1; j < 8; j++) {
                    day++;
                    boolean flip = (r + i + j) % 2 != 0;
                    String home = "T" + (flip ? j : i);
                    String away = "T" + (flip ? i : j);
                    boolean strongHome = home.compareTo(away) < 0;
                    int hg, ag;
                    if (upsetEvery > 0 && day % upsetEvery == 0) {
                        hg = strongHome ? 0 : 2;
                        ag = strongHome ? 2 : 0;
                    } else if (day % 7 == 0) {
                        hg = 1; ag = 1;
                    } else {
                        hg = strongHome ? 2 : 0;
                        ag = strongHome ? 0 : 2;
                    }
                    out.add(new PredictiveEngine.Result(home, away, hg, ag, day));
                }
            }
        }
        return out;
    }

    private static boolean hasDigit(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isDigit(s.charAt(i))) return true;
        }
        return false;
    }

    @Test
    public void strongSignalConfirmsTransferWithBuckets() {
        PredictiveEngine.Calibration c =
                PredictiveEngine.calibrate(league(6, 0));
        assertTrue(c.valid);
        assertEquals(143, c.n);
        assertEquals(PredictiveEngine.CalibrationVerdict.CONFIRMED, c.verdict);
        assertTrue(c.transferConfirmed());
        assertTrue(c.forecastShowable());
        assertTrue(c.skill > 0.2 && c.skill < 0.4);
        assertTrue(c.diffLow > 0 && c.diffLow < c.diffMean
                && c.diffMean < c.diffHigh);
        int bucketCount = 0;
        for (PredictiveEngine.ReliabilityBucket b : c.buckets) {
            bucketCount += b.count;
            assertTrue(b.rateLow <= b.observedRate
                    && b.observedRate <= b.rateHigh);
            assertTrue(b.low < b.high);
        }
        assertEquals(3 * c.n, bucketCount);
        // Deterministic fixture is over-confident in mid buckets: the
        // worst-gap read must surface that, not hide behind ECE.
        assertTrue(c.worstBucketGap > 0.4);
        assertTrue(hasDigit(c.line(false)) && hasDigit(c.line(true)));
        assertFalse(c.line(false).equals(c.line(true)));
    }

    @Test
    public void noisyPoolIsInconclusiveNotConfirmed() {
        PredictiveEngine.Calibration c =
                PredictiveEngine.calibrate(league(3, 5));
        assertTrue(c.valid);
        assertEquals(PredictiveEngine.CalibrationVerdict.INCONCLUSIVE,
                c.verdict);
        assertFalse(c.transferConfirmed());
        assertTrue(c.diffLow < 0 && c.diffHigh > 0);
        assertTrue(c.line(false).length() > 40);
        assertTrue(c.line(true).length() > 40);
    }

    @Test
    public void worseThanBaseRatesWithholdsForecast() {
        PredictiveEngine.Calibration c =
                PredictiveEngine.calibrate(league(6, 3));
        assertTrue(c.valid);
        assertEquals(PredictiveEngine.CalibrationVerdict.WORSE_THAN_BASE_RATES,
                c.verdict);
        assertFalse(c.forecastShowable());
        assertTrue(c.skill < 0);
        assertTrue(c.diffHigh < 0);
    }

    @Test
    public void thinPoolStaysNotReadable() {
        PredictiveEngine.Calibration c = PredictiveEngine.calibrate(
                league(1, 0).subList(0, 10));
        assertFalse(c.valid);
        assertEquals(PredictiveEngine.CalibrationVerdict.NOT_READABLE,
                c.verdict);
        assertFalse(c.forecastShowable());
        assertTrue(c.buckets.isEmpty());
        assertTrue(Double.isNaN(c.diffMean));
    }

    @Test
    public void wilsonIntervalKnownAnswer() {
        double[] w = PredictiveEngine.wilson(0.5, 100);
        assertEquals(0.404, w[0], 0.002);
        assertEquals(0.596, w[1], 0.002);
        assertTrue(Double.isNaN(PredictiveEngine.wilson(0.5, 0)[0]));
    }

    private static List<VaepModel.Action> syntheticMatch(
            int goalsEvery, boolean oneTeam) {
        List<VaepModel.Action> out = new ArrayList<>();
        for (int i = 0; i < 1200; i++) {
            boolean goal = goalsEvery > 0 && i % goalsEvery == goalsEvery - 1;
            out.add(new VaepModel.Action(i, "e" + i, 1, i / 20, 0,
                    oneTeam || i % 2 == 0 ? "A" : "B", "P", "Pass",
                    goal ? VaepModel.Type.SHOT : VaepModel.Type.PASS,
                    goal ? VaepModel.Result.GOAL : VaepModel.Result.SUCCESS,
                    60, 40, goal ? 115 : 70, 40, false, false));
        }
        return out;
    }

    @Test
    public void vaepHeadsCarrySkillIntervalsAndBuckets() {
        VaepValidation.Report r = VaepValidation.evaluate(Arrays.asList(
                new VaepValidation.Group("synthetic-a",
                        Arrays.asList(syntheticMatch(200, false),
                                syntheticMatch(240, false))),
                new VaepValidation.Group("synthetic-b",
                        Arrays.asList(syntheticMatch(180, false),
                                syntheticMatch(220, false)))),
                "StatsBomb WC 2018");
        assertEquals(2, r.readableGroups);
        assertTrue(r.transferReadable);
        // Supported is exactly the skill gate, never a free claim.
        assertEquals(r.worstTransferSkill > 0, r.transferSupported);
        assertEquals(r.transferSupported,
                VaepValidationScreen.transferClaimable(r));
        for (VaepValidation.GroupResult g : r.groups) {
            for (VaepValidation.HeadMetrics h
                    : new VaepValidation.HeadMetrics[]{g.score, g.concede}) {
                assertTrue(Double.isFinite(h.skill));
                assertTrue(h.baselineLogLoss > 0);
                assertTrue(h.logLossLow <= h.logLoss
                        && h.logLoss <= h.logLossHigh);
                assertTrue(h.aucLow <= h.auc && h.auc <= h.aucHigh);
                assertTrue(h.eceEqualCount >= 0 && h.ece10 >= 0);
                assertEquals(10, h.buckets.size());
                int count = 0;
                double prevMean = -1;
                for (VaepValidation.ReliabilityBucket b : h.buckets) {
                    count += b.count;
                    assertTrue(b.meanPred >= prevMean);
                    prevMean = b.meanPred;
                }
                assertEquals(h.n, count);
            }
        }
        assertTrue(hasDigit(r.reading(false)));
        assertTrue(hasDigit(r.reading(true)));
        assertFalse(r.reading(false).equals(r.reading(true)));
        // Both heads show intervals; AUC approximation + no-interval
        // metrics + worst-skill selection are labelled EN+DE.
        String en = r.reading(false);
        assertTrue(en, en.contains("concede head log-loss"));
        assertTrue(en, en.split("clustered by match").length >= 5);
        assertTrue(en, en.contains("Hanley-McNeil"));
        assertTrue(en, en.contains("skill/Brier/ECE carry no interval"));
        assertTrue(en, en.contains("Worst skill is the minimum"));
        String de = r.reading(true);
        assertTrue(de, de.contains("Gegentor-Kopf Log-Loss"));
        assertTrue(de, de.contains("Hanley-McNeil-Näherung"));
        assertTrue(de, de.contains("ohne Intervall"));
        assertTrue(de, de.contains("Schlechtester Skill ist das Minimum"));
    }

    @Test
    public void vaepGroupWithNoConcedeLabelsIsRefused() {
        // One team scores every goal: score labels plentiful, concede
        // labels zero. Previously readable with a NaN concede AUC.
        VaepValidation.Report r = VaepValidation.evaluate(Arrays.asList(
                new VaepValidation.Group("synthetic-one-team",
                        Arrays.asList(syntheticMatch(200, true),
                                syntheticMatch(240, true)))),
                "StatsBomb WC 2018");
        assertEquals(0, r.readableGroups);
        assertFalse(r.groups.get(0).readable);
        assertFalse(r.transferReadable);
        assertFalse(r.transferSupported);
        assertTrue(r.groups.get(0).refusalEn.length() > 40);
        assertTrue(r.groups.get(0).refusalDe.length() > 40);
    }

    /** Build-up/clearance cycles ending in a goal; measured supported. */
    private static List<VaepModel.Action> supportedMatch(int cycles) {
        List<VaepModel.Action> out = new ArrayList<>();
        int i = 0;
        for (int c = 0; c < cycles; c++) {
            String atk = c % 2 == 0 ? "A" : "B";
            String def = c % 2 == 0 ? "B" : "A";
            for (int k = 0; k < 380; k++, i++) {
                out.add(new VaepModel.Action(i, "e" + i, 1, i / 20, 0,
                        k % 2 == 0 ? atk : def, "P", "Pass",
                        VaepModel.Type.PASS, VaepModel.Result.SUCCESS,
                        50, 40, 55, 40, false, false));
            }
            for (int k = 0; k < 9; k++, i++) {
                boolean atkAct = k % 2 == 0;
                out.add(new VaepModel.Action(i, "e" + i, 1, i / 20, 0,
                        atkAct ? atk : def, "P",
                        atkAct ? "Pass" : "Clearance",
                        atkAct ? VaepModel.Type.PASS
                                : VaepModel.Type.CLEARANCE,
                        VaepModel.Result.SUCCESS,
                        atkAct ? 95 : 18, 40, atkAct ? 105 : 30, 40,
                        false, false));
            }
            out.add(new VaepModel.Action(i, "e" + i, 1, i / 20, 0, atk,
                    "P", "Shot", VaepModel.Type.SHOT,
                    VaepModel.Result.GOAL, 110, 40, 120, 40, false, false));
            i++;
        }
        return out;
    }

    @Test
    public void vaepSupportedFixtureEarnsClaim() {
        VaepValidation.Report r = VaepValidation.evaluate(Arrays.asList(
                new VaepValidation.Group("synthetic-a",
                        Arrays.asList(supportedMatch(4), supportedMatch(3))),
                new VaepValidation.Group("synthetic-b",
                        Arrays.asList(supportedMatch(5), supportedMatch(6)))),
                "StatsBomb WC 2018");
        assertTrue(r.transferReadable);
        assertTrue(r.transferSupported);
        assertTrue(r.worstTransferSkill > 0);
        assertTrue(VaepValidationScreen.transferClaimable(r));
    }

    @Test
    public void vaepDuplicateEvidenceIsNotTwoTransferGroups() {
        // Identical matches under two labels previously earned
        // transferSupported from one pool counted twice.
        VaepValidation.Report r = VaepValidation.evaluate(Arrays.asList(
                new VaepValidation.Group("synthetic-a",
                        Arrays.asList(supportedMatch(4), supportedMatch(3))),
                new VaepValidation.Group("synthetic-b",
                        Arrays.asList(supportedMatch(4), supportedMatch(3)))),
                "StatsBomb WC 2018");
        assertEquals(1, r.readableGroups);
        assertFalse(r.transferReadable);
        assertFalse(r.transferSupported);
        assertEquals(2, r.groups.get(1).duplicateMatchesDropped);
        // Duplicate drop disclosed in both languages (behaviour, no string pin):
        assertTrue(!r.reading(false).equals(r.reading(true)));
        assertTrue(r.reading(false).indexOf(String.valueOf(
                r.groups.get(1).duplicateMatchesDropped)) >= 0);
        assertTrue(r.reading(true).indexOf(String.valueOf(
                r.groups.get(1).duplicateMatchesDropped)) >= 0);
    }

    @Test
    public void vaepCaseVariantLabelIsOneGroup() {
        VaepValidation.Report r = VaepValidation.evaluate(Arrays.asList(
                new VaepValidation.Group("Wyscout",
                        Arrays.asList(supportedMatch(4), supportedMatch(3))),
                new VaepValidation.Group("wyscout",
                        Arrays.asList(supportedMatch(5), supportedMatch(6)))),
                "StatsBomb WC 2018");
        assertEquals(1, r.groups.size());
        assertFalse(r.transferReadable);
    }

    @Test
    public void vaepEmptyMatchDoesNotSatisfyMatchFloor() {
        VaepValidation.Report r = VaepValidation.evaluate(Arrays.asList(
                new VaepValidation.Group("thin", Arrays.asList(
                        supportedMatch(6), new ArrayList<>()))),
                "StatsBomb WC 2018");
        assertEquals(1, r.groups.get(0).matches);
        assertFalse(r.groups.get(0).readable);
    }

    @Test
    public void vaepIntervalsAreHonestAtSmallCounts() {
        // t, not normal, for clustered log-loss at few matches.
        assertEquals(12.706, VaepValidation.tCritical95(1), 0.001);
        assertEquals(2.365, VaepValidation.tCritical95(7), 0.001);
        assertTrue(VaepValidation.tCritical95(60) > 1.96);
        // AUC 1.0 must not print a certain [1,1] interval.
        VaepValidation.Report r = VaepValidation.evaluate(Arrays.asList(
                new VaepValidation.Group("synthetic-a",
                        Arrays.asList(supportedMatch(4), supportedMatch(3)))),
                "StatsBomb WC 2018");
        VaepValidation.HeadMetrics h = r.groups.get(0).score;
        if (h.auc >= 1.0) {
            assertTrue(Double.isNaN(h.aucLow));
            assertTrue(Double.isNaN(h.aucHigh));
        }
    }
}
