package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Uncertainty and reliability (analysis-pro upgrade): Wilson intervals, the
 * approx. xG goal-count range, shrinkage, reliability grades and calibration,
 * checked against values worked out by hand, plus the wiring that carries
 * them into the readout, report, StatsBomb readings and guided evidence.
 * Robolectric like the other analysis tests: the wiring checks touch
 * org.json, which is the Android-framework copy in this project.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalysisConfidenceTest {

    // ------------------------------------------------------------- Wilson

    @Test
    public void wilsonIntervalMatchesHandWorkedValues() {
        AnalysisConfidence.Interval half = AnalysisConfidence.wilson(5, 10);
        assertEquals(0.5, half.estimate, 1e-9);
        assertEquals(0.236593, half.low, 1e-6);
        assertEquals(0.763407, half.high, 1e-6);

        AnalysisConfidence.Interval fifty = AnalysisConfidence.wilson(50, 100);
        assertEquals(0.403832, fifty.low, 1e-6);
        assertEquals(0.596168, fifty.high, 1e-6);

        // The same share on a bigger sample is a narrower interval.
        assertTrue(fifty.width() < half.width());
    }

    @Test
    public void wilsonBehavesAtZeroAndOneHundredPercent() {
        AnalysisConfidence.Interval none = AnalysisConfidence.wilson(0, 10);
        assertEquals(0.0, none.low, 1e-9);
        assertEquals(0.277533, none.high, 1e-6);

        AnalysisConfidence.Interval all = AnalysisConfidence.wilson(10, 10);
        assertEquals(0.722467, all.low, 1e-6);
        assertEquals(1.0, all.high, 1e-9);
    }

    @Test
    public void wilsonIsUndefinedWithoutCasesAndNeverClampsCounts() {
        AnalysisConfidence.Interval empty = AnalysisConfidence.wilson(0, 0);
        assertFalse(empty.defined());
        assertTrue(Double.isNaN(empty.estimate));
        assertLabel(AnalysisConfidence.proportionReading("Share", 0, 0), "n=0");

        // Impossible counts are a data error: unknown, never clamped to
        // 0% or 100% (15 of 10 is not a 100% share).
        for (int[] bad : new int[][]{{15, 10}, {-1, 10}, {5, -10}, {5, 0}}) {
            AnalysisConfidence.Interval in = AnalysisConfidence.wilson(bad[0], bad[1]);
            assertFalse(in.defined());
            assertTrue(Double.isNaN(in.estimate));
            assertLabel(AnalysisConfidence.proportionReading("Share", bad[0], bad[1]),
                    "never clamped");
            assertLabel(AnalysisConfidence.proportionReading("Anteil", bad[0], bad[1], true),
                    "nie auf 0 % oder 100 % geklemmt");
        }
        assertTrue(AnalysisConfidence.wilson(0, 10).defined());
        assertTrue(AnalysisConfidence.wilson(10, 10).defined());
        // percent() states unusable shares as unknown, never 0%/100%.
        assertFalse(AnalysisConfidence.percent(1.5, false).contains("100%"));
        assertFalse(AnalysisConfidence.percent(-0.2, false).contains("0%"));
        assertFalse(AnalysisConfidence.percent(Double.POSITIVE_INFINITY, true).contains("100%"));
        assertEquals("50%", AnalysisConfidence.percent(0.5, false));
    }

    @Test
    public void proportionReadingCarriesCountIntervalAndN() {
        String line = AnalysisConfidence.proportionReading("Forward share", 8, 10);
        assertLabel(line, "8 of 10");
        assertLabel(line, "80%");
        assertLabel(line, "Wilson interval");
        assertLabel(line, "n=10");
    }

    // ----------------------------------------------------------------- xG

    @Test
    public void xgSumRangeMatchesHandWorkedValues() {
        // mean 1.69, variance .25*.75 + .78*.22 + .56*.44 + .10*.90 = .6956,
        // sd 0.834, range 1.69 +/- 1.96*0.834.
        AnalysisConfidence.XgSum sum = AnalysisConfidence.xgSum(
                new double[]{0.25, 0.78, 0.56, 0.10});
        assertEquals(4, sum.shots);
        assertEquals(0, sum.excluded);
        assertEquals(1.69, sum.sum, 1e-9);
        assertEquals(0.833966, sum.sd, 1e-6);
        assertEquals(0.055456, sum.low, 1e-6);
        assertEquals(3.324544, sum.high, 1e-6);
    }

    @Test
    public void xgSumRangeClipsToPossibleGoalCounts() {
        double[] ten = new double[10];
        java.util.Arrays.fill(ten, 0.10);
        AnalysisConfidence.XgSum sum = AnalysisConfidence.xgSum(ten);
        assertEquals(1.0, sum.sum, 1e-9);
        assertEquals(0.0, sum.low, 1e-9);
        assertEquals(2.859385, sum.high, 1e-6);
    }

    @Test
    public void xgSumExcludesMalformedValuesAndLabelsTheApproximation() {
        AnalysisConfidence.XgSum sum = AnalysisConfidence.xgSum(
                new double[]{0.5, Double.NaN, Double.POSITIVE_INFINITY});
        assertEquals(1, sum.shots);
        assertEquals(2, sum.excluded);
        String reading = sum.reading("Your xG");
        assertLabel(reading, "Approx.");
        assertLabel(reading, "not uncertainty in the provider xG model");

        // Finite but outside [0,1] is unusable too: excluded and stated,
        // never clamped to a certain 1.00 or a recorded 0.00. Recorded
        // 0.00 itself stays a usable shot.
        AnalysisConfidence.XgSum mixed = AnalysisConfidence.xgSum(
                new double[]{0.5, 1.5, -0.2, 0.0});
        assertEquals(2, mixed.shots);
        assertEquals(2, mixed.excluded);
        assertEquals(0.5, mixed.sum, 1e-9);
        assertTrue(mixed.reading("xG", false).contains("2 value(s) were unusable"));
        assertTrue(mixed.reading("xG", false).contains("never clamped"));
        assertTrue(mixed.reading("xG", true).contains("2 Wert(e) waren unverwertbar"));
        assertTrue(mixed.reading("xG", true).contains("nie auf 0 oder 1 geklemmt"));
        AnalysisConfidence.XgSum allBad = AnalysisConfidence.xgSum(
                new double[]{1.5, Double.NaN});
        assertFalse(allBad.defined());
        assertEquals(2, allBad.excluded);
        assertTrue(allBad.reading("xG", false).contains("2 value(s) were unusable"));
        assertTrue(allBad.reading("xG", true).contains("unverwertbar"));

        assertFalse(AnalysisConfidence.xgSum((double[]) null).defined());
        assertTrue(AnalysisConfidence.xgSum(new double[0]).reading("xG")
                .contains("no shots with provider xG"));
    }

    // ------------------------------------------------------------ shrinkage

    @Test
    public void shrinkagePullsSmallSamplesHarder() {
        // (8 + 0.5*20) / (10 + 20) = 0.6; (80 + 10) / 120 = 0.75.
        assertEquals(0.6, AnalysisConfidence.shrunkRate(8, 10, 0.5, 20), 1e-9);
        assertEquals(0.75, AnalysisConfidence.shrunkRate(80, 100, 0.5, 20), 1e-9);
        assertEquals(10.0 / 30.0, AnalysisConfidence.shrinkageWeight(10, 20), 1e-9);
        // No data and no prior is undefined, never a silent 0 or 50%.
        assertTrue(Double.isNaN(AnalysisConfidence.shrunkRate(0, 0, 0.5, 0)));
        String line = AnalysisConfidence.shrinkageReading(
                "Zone share", 8, 10, 0.5, 20, "the league average");
        assertLabel(line, "the league average");
        assertLabel(line, "assumption");
        // Unusable counts/prior/strength: NaN + stated EN+DE, never clamped.
        assertTrue(Double.isNaN(AnalysisConfidence.shrunkRate(15, 10, 0.5, 20)));
        assertTrue(Double.isNaN(AnalysisConfidence.shrunkRate(-1, 10, 0.5, 20)));
        assertTrue(Double.isNaN(AnalysisConfidence.shrunkRate(5, 10, 1.5, 20)));
        assertTrue(Double.isNaN(AnalysisConfidence.shrunkRate(5, 10, 0.5, -1)));
        assertTrue(Double.isNaN(AnalysisConfidence.shrunkMean(80, -5, 50, 5)));
        assertTrue(Double.isNaN(AnalysisConfidence.shrunkMean(Double.NaN, 5, 50, 5)));
        assertTrue(Double.isNaN(AnalysisConfidence.shrinkageWeight(-1, 20)));
        assertLabel(AnalysisConfidence.shrinkageReading(
                "Zone share", 15, 10, 0.5, 20, "the league average"), "never clamped");
        assertLabel(AnalysisConfidence.shrinkageReading(
                "Zonenanteil", 15, 10, 0.5, 20, "der Ligaschnitt", true), "nie geklemmt");
    }

    // ----------------------------------------------------------- reliability

    @Test
    public void reliabilityGradeFollowsNAndCoverageCaps() {
        assertEquals(AnalysisConfidence.Grade.INSUFFICIENT, AnalysisConfidence.grade(0, 1.0));
        assertEquals(AnalysisConfidence.Grade.VERY_LOW, AnalysisConfidence.grade(5, 1.0));
        assertEquals(AnalysisConfidence.Grade.LOW, AnalysisConfidence.grade(20, 1.0));
        assertEquals(AnalysisConfidence.Grade.MODERATE, AnalysisConfidence.grade(50, 1.0));
        assertEquals(AnalysisConfidence.Grade.HIGH, AnalysisConfidence.grade(500, 1.0));
        // A large but mostly-missing sample cannot grade high.
        assertEquals(AnalysisConfidence.Grade.VERY_LOW, AnalysisConfidence.grade(500, 0.4));
        assertEquals(AnalysisConfidence.Grade.LOW, AnalysisConfidence.grade(500, 0.7));
        // Unknown coverage caps at moderate.
        assertEquals(AnalysisConfidence.Grade.MODERATE, AnalysisConfidence.grade(500));
        assertEquals(AnalysisConfidence.Grade.INSUFFICIENT, AnalysisConfidence.grade(500, 0.0));
    }

    @Test
    public void unusableCoverageIsUnknownNeverClamped() {
        // 1.5 / +Infinity used to clamp to 100% (HIGH-eligible at n=500);
        // -0.2 used to clamp to 0% (INSUFFICIENT). Both are unusable, so
        // completeness is unknown and the grade caps at moderate.
        assertEquals(AnalysisConfidence.Grade.MODERATE, AnalysisConfidence.grade(500, 1.5));
        assertEquals(AnalysisConfidence.Grade.MODERATE,
                AnalysisConfidence.grade(500, Double.POSITIVE_INFINITY));
        assertEquals(AnalysisConfidence.Grade.MODERATE, AnalysisConfidence.grade(500, -0.2));
        assertEquals(AnalysisConfidence.Grade.MODERATE,
                AnalysisConfidence.grade(500, Double.NEGATIVE_INFINITY));
        // Boundaries stay usable.
        assertEquals(AnalysisConfidence.Grade.HIGH, AnalysisConfidence.grade(500, 1.0));
        assertEquals(AnalysisConfidence.Grade.INSUFFICIENT, AnalysisConfidence.grade(500, 0.0));
        String en = AnalysisConfidence.reliabilityReading("this tilt", 500, 1.5, null, false);
        assertTrue(en, en.contains("coverage unknown"));
        assertTrue(en, en.contains("never clamped to 0% or 100%"));
        assertTrue(en, !en.contains("coverage 100%"));
        String de = AnalysisConfidence.reliabilityReading("diese Neigung", 500, -0.2, null, true);
        assertTrue(de, de.contains("unbekannt"));
        assertTrue(de, de.contains("nie auf 0 % oder 100 % geklemmt"));
        String methods = AnalysisConfidence.methodsBlock("Import", 500, 1.5, "", false);
        assertTrue(methods, methods.contains("unknown"));
        assertTrue(methods, methods.contains("never clamped to 0% or 100%"));
        String methodsDe = AnalysisConfidence.methodsBlock("Import", 500, 1.5, "", true);
        assertTrue(methodsDe, methodsDe.contains("nie auf 0 % oder 100 % geklemmt"));
        // Plain unknown (NaN) carries no invalid-value note.
        String unknown = AnalysisConfidence.reliabilityReading("this tilt", 500, Double.NaN, null, false);
        assertTrue(unknown, !unknown.contains("unusable"));
    }

    @Test
    public void reliabilityReadingStatesNAndTheLimit() {
        String line = AnalysisConfidence.reliabilityReading("this tilt", 3, Double.NaN);
        assertLabel(line, "very low");
        assertLabel(line, "n=3");
        assertLabel(line, "coverage unknown");
        assertTrue(line, line.contains("not") || line.contains("does not make"));
    }

    // ----------------------------------------------------------- calibration

    @Test
    public void brierAndEceMatchHandWorkedValues() {
        double[] p = {0.9, 0.1, 0.5};
        boolean[] y = {true, false, true};
        assertEquals(0.09, AnalysisConfidence.brier(p, y), 1e-9);
        // Each case alone in its bin: (0.1 + 0.1 + 0.5) / 3.
        assertEquals(0.233333, AnalysisConfidence.expectedCalibrationError(p, y, 10), 1e-6);

        double[] p2 = {0.2, 0.2, 0.8, 0.8};
        int[] y2 = {0, 1, 1, 1};
        assertEquals(0.19, AnalysisConfidence.brier(p2, y2), 1e-9);
        // Two bins: 0.5*|0.2-0.5| + 0.5*|0.8-1.0| = 0.25.
        assertEquals(0.25, AnalysisConfidence.expectedCalibrationError(p2, y2, 2), 1e-9);
    }

    @Test
    public void calibrationIsUndefinedWithoutScoredCases() {
        assertTrue(Double.isNaN(AnalysisConfidence.brier(null, (boolean[]) null)));
        assertTrue(Double.isNaN(AnalysisConfidence.brier(
                new double[]{0.5}, new boolean[]{true, false})));
        AnalysisConfidence.Calibration c = AnalysisConfidence.calibration(
                new double[]{0.9, 0.1, 0.5}, new boolean[]{true, false, true}, 10);
        assertTrue(c.defined());
        assertEquals(3, c.n);
        assertEquals(2.0 / 3.0, c.baseRate, 1e-9);
        String line = c.reading("Shot xG calibration");
        assertLabel(line, "10 bins");
        assertLabel(line, "n=3");
        assertLabel(line, "unstable");
    }

    @Test
    public void calibrationExcludesUnusablePairsNeverClampsOrCoerces() {
        // 1.5 / -0.2 used to clamp to 1.0 / 0.0 and score as certain
        // forecasts; NaN / infinite pairs vanished uncounted; int
        // outcomes 2 / -1 used to coerce to a goal. All are unusable:
        // excluded, counted and stated EN+DE, like the JS
        // calibrationCheck dropped count. Boundaries 0.0 / 1.0 stay.
        AnalysisConfidence.Calibration c = AnalysisConfidence.calibration(
                new double[]{0.9, 1.5, -0.2, Double.NaN,
                        Double.POSITIVE_INFINITY, 0.0, 1.0},
                new boolean[]{true, true, false, false, true, false, true}, 10);
        assertEquals(3, c.n);
        assertEquals(4, c.excluded);
        // Only (0.9,1), (0.0,0), (1.0,1) score: (0.01 + 0 + 0) / 3.
        assertEquals(0.01 / 3.0, c.brier, 1e-9);
        assertEquals(2.0 / 3.0, c.baseRate, 1e-9);
        String en = c.reading("Shot xG calibration", false);
        assertTrue(en, en.contains("4 pair(s) were unusable"));
        assertTrue(en, en.contains("never clamped to 0 or 1"));
        String de = c.reading("Shot xG calibration", true);
        assertTrue(de, de.contains("4 Paar(e) waren unverwertbar"));
        assertTrue(de, de.contains("nie auf 0 oder 1 geklemmt"));

        AnalysisConfidence.Calibration ints = AnalysisConfidence.calibration(
                new double[]{0.5, 0.5, 0.5, 0.5},
                new int[]{1, 2, -1, 0}, 10);
        assertEquals(2, ints.n);
        assertEquals(2, ints.excluded);
        assertEquals(0.25, ints.brier, 1e-9);

        // Nothing usable: undefined, and the reading still states why.
        AnalysisConfidence.Calibration none = AnalysisConfidence.calibration(
                new double[]{1.5, -0.2}, new boolean[]{true, false}, 10);
        assertFalse(none.defined());
        assertEquals(0, none.n);
        assertEquals(2, none.excluded);
        assertTrue(Double.isNaN(none.brier));
        assertTrue(none.reading("Shot xG calibration", false)
                .contains("2 pair(s) were unusable"));
        assertTrue(none.reading("Shot xG calibration", true)
                .contains("2 Paar(e) waren unverwertbar"));

        // Mismatched sides score nothing and count the longer side.
        AnalysisConfidence.Calibration mismatch = AnalysisConfidence.calibration(
                new double[]{0.5}, new boolean[]{true, false}, 10);
        assertFalse(mismatch.defined());
        assertEquals(2, mismatch.excluded);
    }

    // ---------------------------------------------------------- interpretation

    @Test
    public void guidedInterpretationHasAllThreeLines() {
        String text = AnalysisConfidence.proportionInterpretation(
                "Forward share", 8, 10, "watch the build-up sequences.").text();
        assertTrue(text.startsWith("Means:"));
        assertLabel(text, "Does not prove:");
        assertLabel(text, "Next check: watch the build-up sequences.");

        AnalysisConfidence.XgSum sum = AnalysisConfidence.xgSum(new double[]{0.25, 0.78});
        String xgText = AnalysisConfidence.xgInterpretation("France", sum, 1).text();
        assertLabel(xgText, "Does not prove:");
        assertLabel(xgText, "Next check:");
    }

    // ---------------------------------------------------------------- export

    @Test
    public void methodsFooterCarriesProvenanceNAndCaveatsOnce() {
        String out = AnalysisConfidence.withMethodsFooter(
                "Report body.", "StatsBomb Open Data", 120, 0.5, "Trimmed sample.");
        assertLabel(out, "Source: StatsBomb Open Data.");
        assertLabel(out, "n=120");
        assertLabel(out, "coverage 50%");
        assertLabel(out, "Trimmed sample.");
        assertLabel(out, "not tracking data");
        assertLabel(out, "Wilson");
        // Appending again does not duplicate the block.
        String twice = AnalysisConfidence.withMethodsFooter(
                out, "StatsBomb Open Data", 120, 0.5, "");
        assertEquals(out, twice);
        // Unrecorded provenance is said plainly, never invented.
        assertTrue(AnalysisConfidence.methodsBlock("", 0, Double.NaN, "")
                .contains("not recorded with this report"));
    }

    // ---------------------------------------------------------------- wiring

    @Test
    public void matchDataReportReadsCarryConfidenceAndExportCarriesFooter() {
        List<MatchDataReport.Event> events = new ArrayList<>();
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 20, 0.25));
        events.add(new MatchDataReport.Event("goal", "us", "attacking third", 37, 0.78));
        events.add(new MatchDataReport.Event("shot", "them", "attacking third", 68, 0.56));
        events.add(new MatchDataReport.Event("shot", "us", "attacking third", 80));
        MatchDataReport report = MatchDataReport.of(events);

        assertEquals(2, report.xgUncertainty("us").shots);
        assertEquals(1, report.shotsWithoutXgUs);
        assertEquals(1.03, report.xgUncertainty("us").sum, 1e-9);

        List<String> keys = new ArrayList<>();
        for (MatchDataReport.Read read : report.structuredReads()) keys.add(read.key);
        assertTrue(keys.toString(), keys.contains("xg-uncertainty"));
        assertTrue(keys.toString(), keys.contains("confidence"));
        assertTrue(keys.toString(), keys.contains("guided-interpretation"));
        // The thin-log caution stays the last read, as before.
        assertEquals("thin-log", keys.get(keys.size() - 1));

        assertTrue(report.xgCalibration().defined());
        assertEquals(3, report.xgCalibration().n);
        String export = report.exportText("Hand log");
        assertLabel(export, "4 events");
        assertLabel(export, "Methods, provenance and caveats");
        assertLabel(export, "Source: Hand log.");
        assertLabel(export, "not tracking data");
        assertLabel(export, "Means:");
    }

    @Test
    public void analysisReadoutNotesCarryIntervalsAndGuidance() throws Exception {
        JSONArray events = new JSONArray();
        for (int i = 0; i < 4; i++) {
            JSONObject e = new JSONObject();
            e.put("team", "us");
            e.put("period", 1);
            e.put("zone", "Defensive third");
            e.put("type", "Turnover");
            events.put(e);
        }
        JSONObject shot = new JSONObject();
        shot.put("team", "them");
        shot.put("period", 2);
        shot.put("zone", "Attacking third");
        shot.put("type", "Shot");
        events.put(shot);

        AnalysisReadout readout = AnalysisReadout.of(events);
        String notes = String.join("\n", readout.notes);
        assertLabel(notes, "Wilson interval");
        assertLabel(notes, "Reliability of zone reads from this log");
        assertLabel(notes, "Does not prove:");
        assertLabel(notes, "Next check:");
    }

    @Test
    public void statsBombReadingsCarryIntervalsAndRanges() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(shotAt("France", 0.25, "Goal"));
        events.add(shotAt("France", 0.10, "Saved"));
        events.add(passAt("France", 90.0));
        events.add(passAt("France", 85.0));
        events.add(passAt("Croatia", 95.0));

        String xg = StatsBombAnalysis.teamXgReading(events, "France");
        assertLabel(xg, "0.35 xG from 2 shots");
        assertLabel(xg, "Approx. 95% goal-count range");
        assertLabel(xg, "Does not prove:");
        assertLabel(xg, "Calibration not shown: 2 shots is too few"); // D-18 gate

        String tilt = StatsBombAnalysis.fieldTilt(events, "France").reading();
        assertLabel(tilt, "67%");
        assertLabel(tilt, "Wilson interval");
        assertLabel(tilt, "not tracking");

        String pressing = StatsBombAnalysis.pressingReading(
                new ArrayList<>(), 12, "France");
        assertLabel(pressing, "no press met the ball");
        assertLabel(pressing, "Wilson interval");
    }

    @Test
    public void guidedInterpretationAndTerritoryCountsAreWired() {
        String text = GuidedMatchAnalysis.phaseInterpretation("pressing").text();
        assertLabel(text, "Means:");
        assertLabel(text, "Does not prove:");
        assertLabel(text, "Next check:");

        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(passAt("France", 90.0));
        events.add(passAt("France", 50.0));
        int[] counts = GuidedMatchAnalysis.territoryCounts(events, "France");
        assertEquals(1, counts[0]);
        assertEquals(2, counts[1]);
        assertEquals(0.5, GuidedMatchAnalysis.territoryShare(events, "France"), 1e-9);

        assertEquals(4, AnalysisGuide.steps().size());
        assertFalse(AnalysisGuide.confidenceGuide().isEmpty());
        assertLabel(AnalysisGuide.confidenceGuide().get(2), "not tracking");
    }

    private static StatsBombStore.Event passAt(String team, double x) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Pass";
        e.team = team;
        e.x = x;
        e.y = 40.0;
        e.endX = x + 5.0;
        e.endY = 40.0;
        return e;
    }

    private static StatsBombStore.Event shotAt(String team, double xg, String outcome) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = "Shot";
        e.team = team;
        e.x = 105.0;
        e.y = 40.0;
        e.xg = xg;
        e.outcome = outcome;
        return e;
    }

    /** Label assertion with the missing text in the failure message. */
    private static void assertLabel(String text, String needle) {
        assertTrue("missing label: " + needle + " in: " + text,
                text != null && text.contains(needle));
    }
}
