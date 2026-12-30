package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * Cohort benchmarking (state-of-art lane B): synthetic known-answer cases
 * worked by hand, mirroring tests/benchmark-distribution.test.js so the
 * Java and JS engines cannot drift. Cohort 1..10: median 5.5, q1 3.25,
 * q3 7.75 (type-7), MAD 2.5. Pure Java — no Robolectric needed.
 */
public class BenchmarkDistributionTest {

    private static List<BenchmarkDistribution.Entry> cohort10() {
        List<BenchmarkDistribution.Entry> out = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            out.add(new BenchmarkDistribution.Entry("T" + i, i, 900));
        }
        return out;
    }

    private static BenchmarkDistribution.Result rank(double subject, boolean higherBetter) {
        return BenchmarkDistribution.rank("xG per 90", "xG pro 90", "T8", subject,
                "synthetic cohort", cohort10(), higherBetter, 0);
    }

    @Test
    public void midRankPercentileAndSpreadMatchHandWorkedValues() {
        BenchmarkDistribution.Result r = rank(8, true);
        assertTrue(r.valid);
        assertEquals(75.0, r.percentile, 1e-9); // (7 below + 0.5 equal) / 10
        assertEquals(5.5, r.median, 1e-9);
        assertEquals(3.25, r.q1, 1e-9);
        assertEquals(7.75, r.q3, 1e-9);
        assertEquals(1.9, r.p10, 1e-9);
        assertEquals(9.1, r.p90, 1e-9);
        assertEquals(0.6745, r.robustZ, 1e-9); // 0.6745 * (8 - 5.5) / 2.5
        assertEquals(10, r.n);
        assertEquals(1.0, r.coverage, 1e-9);
        // Rank interval: SE = sqrt(0.75*0.25/10)*100 = 13.693.
        assertEquals(48.16, r.percentileLow, 0.01);
        assertEquals(100.0, r.percentileHigh, 1e-9); // clamped
        assertEquals("low", r.gradeLabel); // AnalysisConfidence: n=10
    }

    @Test
    public void lowerIsBetterMirrorsTheRank() {
        BenchmarkDistribution.Result r = BenchmarkDistribution.rank(
                "PPDA", "PPDA", "T2", 2, "synthetic cohort", cohort10(), false, 0);
        assertEquals(85.0, r.percentile, 1e-9);
        assertTrue(r.robustZ > 0);
        assertTrue(r.headlineEn().contains("85th percentile"));
        assertTrue(r.headlineDe().contains("85. Perzentil"));
    }

    @Test
    public void tiesShareMidRankAndZeroMadInventsNoZ() {
        List<BenchmarkDistribution.Entry> tied = new ArrayList<>();
        for (int i = 0; i < 10; i++) tied.add(new BenchmarkDistribution.Entry("T" + i, 5, 900));
        BenchmarkDistribution.Result r = BenchmarkDistribution.rank(
                "xG per 90", "xG pro 90", "T8", 5, "synthetic cohort", tied, true, 0);
        assertEquals(50.0, r.percentile, 1e-9);
        assertEquals(0.0, r.robustZ, 1e-9);
    }

    @Test
    public void thinCohortAndMissingSubjectRefuseInBothLanguages() {
        BenchmarkDistribution.Result thin = BenchmarkDistribution.rank(
                "xG per 90", "xG pro 90", "T8", 8, "synthetic cohort",
                cohort10().subList(0, 7), true, 0);
        assertFalse(thin.valid);
        assertTrue(thin.reasonEn.contains("only 7 usable"));
        assertTrue(thin.reasonDe.contains("nur 7 nutzbare"));
        assertTrue(Double.isNaN(thin.percentile));

        BenchmarkDistribution.Result missing = rank(Double.NaN, true);
        assertFalse(missing.valid);
        assertTrue(missing.guidedEn()[1].contains("does not prove"));
        assertTrue(missing.guidedDe()[2].contains("Nächste Prüfung"));
    }

    @Test
    public void exposureFloorAndMissingValuesAreCountedNotDropped() {
        List<BenchmarkDistribution.Entry> cohort = cohort10();
        cohort.add(new BenchmarkDistribution.Entry("thin", 50, 90));
        cohort.add(new BenchmarkDistribution.Entry("gap", Double.NaN, 900));
        cohort.add(new BenchmarkDistribution.Entry("unknown", 60, Double.NaN));
        BenchmarkDistribution.Result r = BenchmarkDistribution.rank(
                "xG per 90", "xG pro 90", "T8", 8, "synthetic cohort", cohort, true, 450);
        assertEquals(10, r.n);
        assertEquals(2, r.excludedExposure);
        assertEquals(1, r.excludedMissing);
        assertEquals(10.0 / 13.0, r.coverage, 1e-9);
        assertEquals(75.0, r.percentile, 1e-9);
    }

    @Test
    public void beeswarmIsDeterministicAndSubjectFlaggedOnce() {
        BenchmarkDistribution.Result r = rank(8, true);
        assertEquals(10, r.dots.size());
        int subjects = 0;
        for (BenchmarkDistribution.Dot d : r.dots) if (d.subject) subjects++;
        assertEquals(1, subjects);
        for (BenchmarkDistribution.Dot a : r.dots) {
            for (BenchmarkDistribution.Dot b : r.dots) {
                if (a != b && a.lane == b.lane) {
                    assertTrue(Math.abs(a.x - b.x) >= BenchmarkDistribution.DOT_GAP - 1e-12);
                }
            }
        }
        BenchmarkDistribution.Result outside = BenchmarkDistribution.rank(
                "xG per 90", "xG pro 90", "New", 8, "synthetic cohort",
                cohort10(), true, 0);
        assertEquals(11, outside.dots.size());
    }

    @Test
    public void guidedTextAndCsvCarryMethodNAndLimits() {
        BenchmarkDistribution.Result r = rank(8, true);
        String en = String.join(" ", r.guidedEn());
        assertTrue(en.contains("n=10"));
        assertTrue(en.contains("synthetic cohort"));
        assertTrue(en.contains("not adjusted for possession"));
        assertTrue(String.join(" ", r.guidedDe()).contains("Beweist nicht"));
        assertTrue(r.csvRow().startsWith("\"T8\",\"xG per 90\",8.00,75.0"));
        assertTrue(r.csvRow().contains("event data only"));
    }
}
