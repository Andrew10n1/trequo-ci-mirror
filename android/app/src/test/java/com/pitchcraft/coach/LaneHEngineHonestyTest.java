package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Lane H (2026-12-24) whole-surface audit regressions: engine honesty
 * guards. Zero evidence must refuse, invalid imported values must read
 * as absent, and no line may print NaN.
 */
public class LaneHEngineHonestyTest {

    @Test
    public void zeroMinutesNeverBuysCohortMeanPercentile() {
        assertTrue(Double.isNaN(PlayerEngine.shrunkPer90(0, 0, 0.50)));
        assertTrue(Double.isNaN(PlayerEngine.shrunkPer90(-1, 900, 0.50)));
        assertTrue(Double.isNaN(PlayerEngine.shrunkPer90(2, 900, Double.NaN)));
        assertFalse(Double.isNaN(PlayerEngine.shrunkPer90(2, 900, 0.50)));
    }

    @Test
    public void roleFitCountsEachMetricOnce() {
        List<PlayerEngine.ProfileEntry> profile = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            PlayerEngine.ProfileEntry e = new PlayerEngine.ProfileEntry();
            e.metricEn = "Pressures";
            e.metricDe = "Pressures";
            e.rank = BenchmarkDistribution.rank("Pressures", "Pressures", "p",
                    10.0, "cohort", cohortEntries(), true, 0.0);
            profile.add(e);
        }
        PlayerEngine.RoleFit fit = PlayerEngine.roleFit("Pressing forward", profile);
        assertFalse("one repeated metric is not three metrics", fit.valid);
        assertEquals(1, fit.metricsUsed);
    }

    private static List<BenchmarkDistribution.Entry> cohortEntries() {
        List<BenchmarkDistribution.Entry> out = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            out.add(new BenchmarkDistribution.Entry("c" + i, i + 1.0, 1.0));
        }
        return out;
    }

    @Test
    public void similarRefusesNonPositiveLimitAndNaNSubject() {
        Map<String, Double> subject = new LinkedHashMap<>();
        subject.put("xG", Double.NaN);
        Map<String, Map<String, Double>> cohort = new LinkedHashMap<>();
        for (int i = 0; i < 10; i++) {
            Map<String, Double> m = new LinkedHashMap<>();
            m.put("xG", (double) i);
            cohort.put("p" + i, m);
        }
        assertTrue(PlayerEngine.similar(subject, cohort, "me", 0).isEmpty());
        assertTrue(PlayerEngine.similar(subject, cohort, "me", -3).isEmpty());
        assertTrue(PlayerEngine.similar(subject, cohort, "me", 5).isEmpty());
    }

    @Test
    public void forecastRefusesSameTeamAndExtremeRatesStayFinite() {
        PredictiveEngine.Ratings r = new PredictiveEngine.Ratings();
        r.elo.put("A", 1500.0);
        r.played.put("A", 20);
        assertFalse(PredictiveEngine.forecast(r, "A", "A").valid);
        // Lane1 merge decision (C vs H conflict): extreme rates are refused
        // (NaN triple), not silently capped — no fabricated probabilities.
        double[] p = PredictiveEngine.outcomeProbabilities(500.0, 0.01);
        for (double v : p) assertTrue(Double.isNaN(v));
        assertTrue(Double.isNaN(PredictiveEngine.outcomeProbabilities(
                Double.NaN, 1.0)[0]));
    }

    @Test
    public void loadReadAllZeroDaysSaysNoLoadRecorded() {
        List<Double> zeros = new ArrayList<>(Collections.nCopies(21, 0.0));
        PredictiveEngine.LoadRead read = PredictiveEngine.loadRead(zeros);
        assertEquals(PredictiveEngine.LoadFlag.INSUFFICIENT_DATA, read.flag);
        assertFalse(read.line(false).isEmpty());
    }

    @Test
    public void developmentForecastSurvivesNullAndShortEntries() {
        List<double[]> pts = Arrays.asList(
                new double[]{0, 1.0}, null, new double[]{30},
                new double[]{30, 2.0}, new double[]{60, 3.0},
                new double[]{90, 4.0});
        assertTrue(PredictiveEngine.developmentForecast(pts).valid);
    }

    private static StatsBombStore.Event event(String type, String team,
                                              int minute, int second, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.period = 1;
        e.minute = minute;
        e.second = second;
        e.xg = xg;
        e.x = 90.0;
        return e;
    }

    @Test
    public void matchEngineIgnoresInvalidXgAndRefusesSameTeam() {
        List<StatsBombStore.Event> events = Arrays.asList(
                event("Shot", "Home", 10, 0, Double.NaN),
                event("Shot", "Home", 20, 0, 7.5),
                event("Shot", "Away", 30, 0, 0.40),
                null);
        MatchEngine.Report r = MatchEngine.analyse(events, "Home", "Away");
        assertTrue(r.valid);
        assertEquals(0.0, r.homeXg, 1e-9);
        assertEquals(0.40, r.awayXg, 1e-9);
        for (String line : r.lines(false)) assertFalse(line.contains("NaN"));
        assertFalse(MatchEngine.analyse(events, "Home", "Home").valid);
    }

    @Test
    public void setPieceShotXgAttributedOnceAcrossDeliveries() {
        StatsBombStore.Event corner1 = event("Pass", "Home", 10, 0, null);
        corner1.passType = "Corner";
        StatsBombStore.Event corner2 = event("Pass", "Home", 10, 3, null);
        corner2.passType = "Corner";
        List<StatsBombStore.Event> events = Arrays.asList(
                corner1, corner2,
                event("Shot", "Home", 10, 6, 0.30),
                event("Shot", "Away", 30, 0, 0.10));
        MatchEngine.Report r = MatchEngine.analyse(events, "Home", "Away");
        assertEquals(2, r.homeSetPieces.deliveries);
        assertEquals(0.30, r.homeSetPieces.xgFromDeliveries, 1e-9);
    }

    @Test
    public void oppositionPlanIgnoresOutOfRangeProfileValues() {
        CoachingEngine.OpponentProfile o = new CoachingEngine.OpponentProfile();
        o.name = null;
        o.matches = 5;
        o.ppda = -2.0;
        o.fieldTilt = 58.0; // a percent, not a share: must not print 5800%
        o.setPieceXgShare = 2.0;
        String joined = String.join("\n", CoachingEngine.oppositionPlan(o, false));
        assertFalse(joined.contains("5800"));
        assertFalse(joined.contains("NaN"));
    }

    @Test
    public void halfTimeAdjustmentsNeverPrintNaN() {
        MatchEngine.Report r = new MatchEngine.Report();
        r.valid = true;
        r.homeXg = 0.5;
        r.awayXg = 0.5;
        String joined = String.join("\n",
                CoachingEngine.halfTimeAdjustments(r, false));
        assertFalse(joined.contains("NaN"));
    }

    @Test
    public void trainingGuardsRefuseNonsenseInputs() {
        assertTrue(TrainingEngine.selectDrills("pressing", 12, 20, 0).isEmpty());
        assertTrue(TrainingEngine.selectDrills("pressing", 12, 20, -1).isEmpty());
        assertFalse(TrainingEngine.dJugendViolations(0, 0, 0, 0, false).isEmpty());
        assertFalse(TrainingEngine.dJugendViolations(-5, 10, 12, 6, false).isEmpty());
    }

    @Test
    public void conceptMasterySkipsMalformedCorrectnessFlag() {
        Map<String, ConceptMastery.Concept> concepts = ConceptMastery.aggregate(
                Arrays.asList(
                        new String[]{"l1#0", "l1", "1"},
                        new String[]{"l1#0", "l1", "yes"},
                        new String[]{"l1#0", "l1", "1"}));
        assertEquals(2, concepts.get("l1#0").outcomes);
        assertEquals(1.0, concepts.get("l1#0").score(), 1e-9);
    }

    @Test
    public void gifExportRejectsShortOrNullFrames() {
        try {
            BoardGifExport.encode(
                    Collections.singletonList(new int[10]), 16, 16, 100);
            fail("short frame must throw, not silently black-pad");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            BoardGifExport.encode(
                    Collections.<int[]>singletonList(null), 16, 16, 100);
            fail("null frame must throw IllegalArgumentException, not NPE");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }
}
