package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * Lane 8 five engines: known-answer cases worked by hand. Predictive
 * constants are pinned to the backtest (WC2018+Euro2020 selection,
 * WC2022+Euro2024 out-of-sample log-loss 1.072 vs 1.108 base rates);
 * changing a constant must update that evidence, not just this test.
 * Pure Java — no Robolectric needed (EnginesPanel is CI-compiled).
 */
public class Lane8EnginesTest {

    // ---------- Match engine ----------

    private static StatsBombStore.Event ev(String type, String team, int minute,
                                           double x, Double xg) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type; e.team = team; e.minute = minute; e.period = minute >= 45 ? 2 : 1;
        e.x = x; e.xg = xg;
        return e;
    }

    @Test
    public void matchEngineReadsChanceQualityAndRefusesTrimmedPhases() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        StatsBombStore.Event goal = ev("Shot", "Home", 10, 108, 0.40);
        goal.outcome = "Goal";
        events.add(goal);
        events.add(ev("Shot", "Home", 20, 95, 0.05));
        events.add(ev("Shot", "Away", 30, 100, 0.35));
        MatchEngine.Report r = MatchEngine.analyse(events, "Home", "Away");
        assertTrue(r.valid);
        assertTrue(r.trimmed);
        assertEquals(1, r.homeGoals);
        assertEquals(0.45, r.homeXg, 1e-9);
        assertEquals(1, r.homeChances.bigChances);
        assertEquals(0.225, r.homeChances.xgPerShot(), 1e-9);
        String joined = String.join("\n", r.lines(false));
        assertTrue(joined.contains("phase and pressing reads refused"));
        assertTrue(String.join("\n", r.lines(true)).contains("verweigert"));
    }

    @Test
    public void matchEngineSetPieceThreatAndSubImpactRefusal() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        StatsBombStore.Event corner = ev("Pass", "Home", 12, 120, null);
        corner.passType = "Corner"; corner.second = 0;
        events.add(corner);
        StatsBombStore.Event header = ev("Shot", "Home", 12, 112, 0.20);
        header.second = 5; header.playPattern = "From Corner";
        events.add(header);
        StatsBombStore.Event lateSub = ev("Substitution", "Home", 88, 60, null);
        lateSub.player = "Off"; lateSub.replacement = "On";
        events.add(lateSub);
        events.add(ev("Shot", "Away", 90, 100, 0.10));
        MatchEngine.Report r = MatchEngine.analyse(events, "Home", "Away");
        assertEquals(1, r.homeSetPieces.deliveries);
        assertEquals(1, r.homeSetPieces.deliveriesWithShot);
        assertEquals(0.20, r.homeSetPieces.xgPerDelivery(), 1e-9);
        assertEquals(1, r.subs.size());
        assertFalse(r.subs.get(0).readable); // under 10 min after
    }

    @Test
    public void matchEngineRefusesEmpty() {
        assertFalse(MatchEngine.analyse(new ArrayList<>(), "H", "A").valid);
        assertFalse(MatchEngine.analyse(null, "H", "A").valid);
    }

    // ---------- Player engine ----------

    @Test
    public void shrinkagePullsCameoTowardCohortMean() {
        // 2 goals in 90 min, cohort mean 0.40/90, prior 450 min:
        // (2 + 0.4*5) / (90+450) * 90 = 4/540*90 = 0.666...
        assertEquals(0.6667, PlayerEngine.shrunkPer90(2, 90, 0.40), 1e-3);
        // 20 goals in 2700 min barely moves: (20+2)/(3150)*90 = 0.6286
        assertEquals(0.6286, PlayerEngine.shrunkPer90(20, 2700, 0.40), 1e-3);
    }

    @Test
    public void profileRanksShrunkRateAndRoleFitRefusesThin() {
        Map<String, List<Double>> cohort = new HashMap<>();
        List<Double> xg = new ArrayList<>();
        for (int i = 1; i <= 10; i++) xg.add(i * 0.1);
        cohort.put("xG", xg);
        List<PlayerEngine.MetricLine> lines = Arrays.asList(
                new PlayerEngine.MetricLine("xG", "xG", 9, 900, true));
        List<PlayerEngine.ProfileEntry> profile =
                PlayerEngine.profile("P", lines, cohort, "synthetic cohort");
        assertTrue(profile.get(0).readable());
        assertTrue(profile.get(0).line(false).contains("percentile"));
        assertTrue(profile.get(0).line(true).contains("Perzentil"));
        // Only one template metric readable -> role fit refuses.
        assertFalse(PlayerEngine.roleFit("Pressing forward", profile).valid);
        assertFalse(PlayerEngine.roleFit("Nope", profile).valid);
    }

    @Test
    public void similarityNeedsCohortAndSharedMetrics() {
        Map<String, Double> subject = new HashMap<>();
        subject.put("xG", 0.5); subject.put("xA", 0.3);
        subject.put("Pressures", 20.0); subject.put("Carries", 30.0);
        Map<String, Map<String, Double>> cohort = new HashMap<>();
        for (int i = 0; i < 9; i++) {
            Map<String, Double> m = new HashMap<>(subject);
            m.put("xG", 0.5 + i * 0.05);
            cohort.put("P" + i, m);
        }
        List<PlayerEngine.Similar> sim = PlayerEngine.similar(subject, cohort, "Subject", 3);
        assertEquals(3, sim.size());
        assertEquals("P0", sim.get(0).label);
        assertEquals(0.0, sim.get(0).distance, 1e-9);
        assertTrue(PlayerEngine.similar(subject, new HashMap<>(), "Subject", 3).isEmpty());
    }

    @Test
    public void trajectoryTheilSenAndRefusal() {
        List<double[]> pts = Arrays.asList(
                new double[]{0, 1}, new double[]{30, 2},
                new double[]{60, 3}, new double[]{90, 4});
        PlayerEngine.Trajectory t = PlayerEngine.trajectory(pts);
        assertTrue(t.valid);
        assertEquals(1.0, t.slopePer30Days, 1e-9);
        assertFalse(PlayerEngine.trajectory(pts.subList(0, 3)).valid);
        assertTrue(PlayerEngine.idpNextStep("psychosocial", null, false)
                .contains("No event metric"));
    }

    // ---------- Predictive engine ----------

    @Test
    public void predictiveConstantsPinnedToBacktest() {
        assertEquals(25.0, PredictiveEngine.K, 0.0);
        assertEquals(0.70, PredictiveEngine.BETA, 0.0);
        assertEquals(1.32, PredictiveEngine.MU, 0.0);
        assertEquals(-0.05, PredictiveEngine.RHO, 0.0);
    }

    @Test
    public void equalTeamsGiveSymmetricProbabilities() {
        double[] p = PredictiveEngine.outcomeProbabilities(1.32, 1.32);
        assertEquals(p[0], p[2], 1e-9);
        assertEquals(1.0, p[0] + p[1] + p[2], 1e-9);
        assertTrue(p[1] > 0.20 && p[1] < 0.30); // draw share at mu=1.32
    }

    @Test
    public void forecastRefusesThinRatingsAndIntervalsWiden() {
        List<PredictiveEngine.Result> history = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            history.add(new PredictiveEngine.Result("A", "B", 2, 0, i * 7));
        }
        PredictiveEngine.Ratings r = PredictiveEngine.rate(history);
        assertFalse(PredictiveEngine.forecast(r, "A", "B").valid); // n=4 < 5
        history.add(new PredictiveEngine.Result("A", "B", 2, 0, 28));
        history.add(new PredictiveEngine.Result("A", "B", 2, 0, 35));
        r = PredictiveEngine.rate(history);
        PredictiveEngine.Forecast f = PredictiveEngine.forecast(r, "A", "B");
        assertTrue(f.valid);
        assertTrue(f.pHome > f.pAway);
        assertTrue(f.pHomeLow < f.pHome && f.pHome < f.pHomeHigh);
        assertTrue(f.line(true).contains("ASSUMED"));
    }

    @Test
    public void calibrationRefusesSmallPool() {
        List<PredictiveEngine.Result> history = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            history.add(new PredictiveEngine.Result("A", "B", 1, 1, i * 7));
        }
        PredictiveEngine.Calibration c = PredictiveEngine.calibrate(history);
        assertFalse(c.valid);
        assertTrue(c.line(false).contains("not readable"));
    }

    @Test
    public void loadReadFlagsAndRefuses() {
        List<Double> steady = new ArrayList<>();
        for (int i = 0; i < 28; i++) steady.add(300.0);
        assertEquals(PredictiveEngine.LoadFlag.STEADY,
                PredictiveEngine.loadRead(steady).flag);
        List<Double> spike = new ArrayList<>(steady);
        for (int i = 0; i < 7; i++) spike.add(900.0);
        PredictiveEngine.LoadRead read = PredictiveEngine.loadRead(spike);
        assertTrue(read.flag == PredictiveEngine.LoadFlag.WATCH
                || read.flag == PredictiveEngine.LoadFlag.EASE_OFF);
        assertTrue(read.line(false).contains("not a medical judgement"));
        assertEquals(PredictiveEngine.LoadFlag.INSUFFICIENT_DATA,
                PredictiveEngine.loadRead(steady.subList(0, 10)).flag);
    }

    @Test
    public void developmentForecastDampsTrend() {
        List<double[]> pts = Arrays.asList(
                new double[]{0, 1}, new double[]{30, 2},
                new double[]{60, 3}, new double[]{90, 4});
        PredictiveEngine.DevelopmentForecast f =
                PredictiveEngine.developmentForecast(pts);
        assertTrue(f.valid);
        assertEquals(4.0, f.current, 1e-9);
        // Undamped would be 7.0; damped horizon ~1.86 units of 30d.
        assertTrue(f.in90Days > 5.0 && f.in90Days < 6.5);
    }

    // ---------- Training engine ----------

    @Test
    public void microcycleTargetsTaperAndRefuse() {
        List<TrainingEngine.DayTarget> targets =
                TrainingEngine.microcycleTargets(600, false);
        assertEquals(6, targets.size());
        assertEquals(600, targets.get(4).loadUnits);       // MD
        assertEquals(210, targets.get(3).loadUnits);       // MD-1 taper 0.35
        assertTrue(targets.get(1).loadUnits > targets.get(0).loadUnits); // MD-3 peak
        assertTrue(TrainingEngine.microcycleTargets(0, false).isEmpty());
        List<TrainingEngine.DayTarget> congested =
                TrainingEngine.microcycleTargets(600, true);
        assertTrue(congested.get(0).loadUnits < targets.get(0).loadUnits);
    }

    @Test
    public void drillSelectionExcludesImpossibleNumbers() {
        List<TrainingEngine.DrillPick> picks =
                TrainingEngine.selectDrills("Possession", 8, 20, 5);
        assertFalse(picks.isEmpty());
        for (TrainingEngine.DrillPick p : picks) {
            assertTrue(p.drill.players <= 8);
            assertFalse(p.reasonsEn.isEmpty());
            assertFalse(p.reasonsDe.isEmpty());
        }
        assertTrue(TrainingEngine.selectDrills("Possession", 0, 20, 5).isEmpty());
    }

    @Test
    public void dJugendViolationsFire() {
        assertFalse(TrainingEngine.dJugendViolations(120, 30, 20, 2, false).isEmpty());
        assertTrue(TrainingEngine.dJugendViolations(75, 12, 14, 8, false).isEmpty());
        assertEquals(3, TrainingEngine.dJugendStandingLines(true).size());
        assertEquals(6, TrainingEngine.ladder("playing out", false).size());
    }

    // ---------- Coaching engine ----------

    @Test
    public void nextStepsRankByStatedWeights() {
        CoachingEngine.Signal s = new CoachingEngine.Signal();
        s.retentionAtRisk = 3;
        s.idpReviewsOverdue = 1;
        s.matchWeekUnfinished = true;
        s.matchWeekNextDay = "MD-2";
        List<CoachingEngine.Recommendation> steps = CoachingEngine.nextSteps(s);
        assertEquals("idp", steps.get(0).route);
        assertEquals("matchweek", steps.get(1).route);
        assertEquals("learn", steps.get(2).route);
        // Empty signal: honest default, never an empty dead end.
        assertEquals(1, CoachingEngine.nextSteps(new CoachingEngine.Signal()).size());
    }

    @Test
    public void oppositionPlanRefusesThinEvidence() {
        CoachingEngine.OpponentProfile o = new CoachingEngine.OpponentProfile();
        o.name = "Rivals"; o.matches = 2; o.ppda = 7.0;
        assertTrue(CoachingEngine.oppositionPlan(o, false).get(0).contains("refused"));
        o.matches = 6;
        List<String> plan = CoachingEngine.oppositionPlan(o, false);
        assertTrue(plan.get(0).contains("press hard"));
        assertTrue(plan.get(plan.size() - 1).contains("ASSUMED"));
    }

    @Test
    public void coachKPackIsBoundedAndLabelled() {
        CoachingEngine.Signal s = new CoachingEngine.Signal();
        s.idpReviewsOverdue = 2;
        String pack = CoachingEngine.coachKContextPack(s, new HashMap<>(), false);
        assertTrue(pack.length() <= CoachKContext.MAX_CONTEXT_CHARS);
        assertTrue(pack.contains("Honesty line"));
        assertFalse(CoachingEngine.gameModelGaps(new HashMap<>()).isEmpty());
    }
}
