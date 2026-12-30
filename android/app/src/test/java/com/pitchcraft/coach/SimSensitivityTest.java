package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/**
 * Difficulty- and calibration-sensitivity grading: a counterfactual verdict
 * must survive difficulty ±1 and ±15% calibrated chance volume/quality, or
 * the effective verdict is WITHIN_NOISE. Pins the engine scale seam (1.0 is
 * identity, perturbed scales actually move chance creation), the
 * downgrade-only rule, difficulty clamping, determinism, EN/DE lines and
 * whole-match analysis.
 */
public class SimSensitivityTest {

    private static final long SEED = 42L;
    private static final List<String> KICK_OFF_OPTIONS = Arrays.asList(
            MatchSimulatorEngine.OPTION_PRESS_HIGH,
            MatchSimulatorEngine.OPTION_KEEP_SHAPE,
            MatchSimulatorEngine.OPTION_DROP_DEEP,
            MatchSimulatorEngine.OPTION_HOLD_POSSESSION);

    /** Presses with a trigger, counter-presses, keeps no rest defence. */
    private static GameLabEngine.Model exposedModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        return m;
    }

    /** Presses with a trigger and keeps rest defence — the answered model. */
    private static GameLabEngine.Model answeredModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("buildUp", "keeperHolds", "longBall");
        m.add("attack", "wideReceiver", "switchPlay");
        m.add("attack", "ballLoss", "restDefence");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        m.add("transAtt", "ballWon", "directCounter");
        m.roles.get("attack").put(5, "holdingSix");
        return m;
    }

    private static MatchState kickOff(GameLabEngine.Model m, int difficulty) {
        return new MatchSimulatorEngine().initial(new MatchSetup(
                m, "counter", "", MatchSetup.GAME_STATE_LEVEL, SEED, difficulty));
    }

    private static SimDecision pressHigh() {
        return new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                MatchSimulatorEngine.OPTION_PRESS_HIGH, "");
    }

    @Test public void scaleSeamAtOneReproducesLiveResolveExactly() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = kickOff(exposedModel(), 3);
        SimStretch live = engine.resolve(state, pressHigh());
        SimStretch seam = engine.resolve(state, pressHigh(),
                MatchSimulatorEngine.seedFor(state, pressHigh().optionId), 1.0, 1.0);
        assertEquals(live.summary, seam.summary);
        assertEquals(live.events.size(), seam.events.size());
        assertEquals(live.xgIllustrativeFor, seam.xgIllustrativeFor, 0.0);
        assertEquals(live.xgIllustrativeAgainst, seam.xgIllustrativeAgainst, 0.0);
        // Clamping: absurd scales cannot invent a different sport.
        assertEquals(1.0, MatchSimulatorEngine.clampScale(Double.NaN), 0.0);
        assertEquals(1.0, MatchSimulatorEngine.clampScale(-3.0), 0.0);
        assertEquals(2.0, MatchSimulatorEngine.clampScale(9.0), 0.0);
        assertEquals(0.5, MatchSimulatorEngine.clampScale(0.1), 0.0);
    }

    @Test public void perturbedScalesMoveChanceCreationAndQuality() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = kickOff(answeredModel(), 3);
        double xgVolumeDown = 0, xgVolumeUp = 0, xgQualityDown = 0, xgQualityUp = 0;
        int shotsVolumeDown = 0, shotsVolumeUp = 0;
        for (int k = 0; k < 300; k++) {
            long seed = 1000L + k;
            SimStretch vd = engine.resolve(state, pressHigh(), seed, 0.85, 1.0);
            SimStretch vu = engine.resolve(state, pressHigh(), seed, 1.15, 1.0);
            SimStretch qd = engine.resolve(state, pressHigh(), seed, 1.0, 0.85);
            SimStretch qu = engine.resolve(state, pressHigh(), seed, 1.0, 1.15);
            xgVolumeDown += vd.xgIllustrativeTotal();
            xgVolumeUp += vu.xgIllustrativeTotal();
            xgQualityDown += qd.xgIllustrativeTotal();
            xgQualityUp += qu.xgIllustrativeTotal();
            shotsVolumeDown += shotCount(vd);
            shotsVolumeUp += shotCount(vu);
        }
        assertTrue("volume up must create more illustrative xG",
                xgVolumeUp > xgVolumeDown);
        assertTrue("volume up must create at least as many shots",
                shotsVolumeUp >= shotsVolumeDown);
        assertTrue("quality up must raise illustrative xG",
                xgQualityUp > xgQualityDown);
    }

    private static int shotCount(SimStretch stretch) {
        int n = 0;
        for (SimEvent e : stretch.events) if (e.xg >= 0) n++;
        return n;
    }

    @Test public void costlyPressGradeIsTestedUnderAllSixPerturbations() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimSensitivity.Result result = SimSensitivity.analyse(engine,
                kickOff(exposedModel(), 3), pressHigh(), KICK_OFF_OPTIONS,
                SimSensitivity.DEFAULT_REPLICATIONS);
        // Calibration sample 30/689 -> 54/1274 (train 10) moved this fixture's
        // regret to 0.724, just under the 0.75 COSTLY threshold: SMALL_LEAK.
        assertEquals(SimCounterfactual.Verdict.SMALL_LEAK, result.baseline.verdict);
        assertTrue(result.baseline.regretProcess >= 0.70
                && result.baseline.regretProcess < SimCounterfactual.COSTLY_REGRET);
        assertEquals(6, result.outcomes.size());
        // Flip counts recomputed from the outcomes must match the artefact.
        int bestFlips = 0, verdictFlips = 0;
        for (SimSensitivity.Outcome o : result.outcomes) {
            if (!o.grade.bestOptionId.equals(result.baseline.bestOptionId)) bestFlips++;
            if (o.grade.verdict != result.baseline.verdict) verdictFlips++;
        }
        assertEquals(bestFlips, result.bestFlips);
        assertEquals(verdictFlips, result.verdictFlips);
        assertTrue(result.worstRegret >= result.baseline.regretProcess);
        assertTrue(result.bestRegret <= result.baseline.regretProcess);
        // Downgrade-only: robust keeps the verdict, fragile is WITHIN_NOISE.
        if (result.stability == SimSensitivity.Stability.ROBUST) {
            assertEquals(SimCounterfactual.Verdict.SMALL_LEAK, result.effectiveVerdict());
            assertEquals("", result.flippingLabels(false));
        } else {
            assertEquals(SimCounterfactual.Verdict.WITHIN_NOISE,
                    result.effectiveVerdict());
            assertFalse(result.flippingLabels(false).isEmpty());
            assertFalse(result.flippingLabels(true)
                    .equals(result.flippingLabels(false)));
        }
        assertFalse(result.line(false).isEmpty());
        assertFalse(result.line(true).equals(result.line(false)));
        assertFalse(result.nextStep(true).equals(result.nextStep(false)));
    }

    @Test public void answeredPressStaysBestOrIsHonestlyDowngraded() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimSensitivity.Result result = SimSensitivity.analyse(engine,
                kickOff(answeredModel(), 3), pressHigh(), KICK_OFF_OPTIONS,
                SimSensitivity.DEFAULT_REPLICATIONS);
        assertEquals(SimCounterfactual.Verdict.BEST, result.baseline.verdict);
        assertEquals(MatchSimulatorEngine.OPTION_PRESS_HIGH,
                result.baseline.bestOptionId);
        // Sensitivity may only downgrade BEST to WITHIN_NOISE, never invent
        // a COSTLY verdict the unperturbed grade did not reach.
        assertTrue(result.effectiveVerdict() == SimCounterfactual.Verdict.BEST
                || result.effectiveVerdict() == SimCounterfactual.Verdict.WITHIN_NOISE);
    }

    @Test public void difficultyPerturbationsClampAtTheEnds() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimSensitivity.Result easy = SimSensitivity.analyse(engine,
                kickOff(exposedModel(), 1), pressHigh(), KICK_OFF_OPTIONS, 40);
        assertEquals(5, easy.outcomes.size());
        for (SimSensitivity.Outcome o : easy.outcomes) {
            assertFalse(o.perturbation == SimSensitivity.Perturbation.DIFFICULTY_DOWN);
        }
        SimSensitivity.Result hard = SimSensitivity.analyse(engine,
                kickOff(exposedModel(), 5), pressHigh(), KICK_OFF_OPTIONS, 40);
        assertEquals(5, hard.outcomes.size());
        for (SimSensitivity.Outcome o : hard.outcomes) {
            assertFalse(o.perturbation == SimSensitivity.Perturbation.DIFFICULTY_UP);
        }
    }

    @Test public void ungradedDecisionIsNotSensitivityTested() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimSensitivity.Result result = SimSensitivity.analyse(engine,
                kickOff(exposedModel(), 3), pressHigh(),
                Arrays.asList(MatchSimulatorEngine.OPTION_PRESS_HIGH), 40);
        assertEquals(SimSensitivity.Stability.NOT_GRADED, result.stability);
        assertEquals(SimCounterfactual.Verdict.NOT_GRADED, result.effectiveVerdict());
        assertTrue(result.outcomes.isEmpty());
        assertFalse(result.line(false).isEmpty());
        assertFalse(result.line(true).equals(result.line(false)));
    }

    @Test public void analysisIsDeterministicAndDoesNotMutateTheState() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = kickOff(exposedModel(), 3);
        SimSensitivity.Result a = SimSensitivity.analyse(
                engine, state, pressHigh(), KICK_OFF_OPTIONS, 60);
        SimSensitivity.Result b = SimSensitivity.analyse(
                engine, state, pressHigh(), KICK_OFF_OPTIONS, 60);
        assertEquals(a.stability, b.stability);
        assertEquals(a.bestFlips, b.bestFlips);
        assertEquals(a.verdictFlips, b.verdictFlips);
        assertEquals(a.worstRegret, b.worstRegret, 0.0);
        assertEquals(3, state.difficulty);
        assertEquals(0, state.minute);
        assertEquals(0, state.highPressStretches);
        assertFalse(state.opponentGoneLong);
    }

    @Test public void samplingBandIsDerivedFromTheShippedSampleNeverHardCoded() {
        // Band = 1.96/sqrt(SAMPLE_SHOTS), recomputed here from the constants
        // so a future sample expansion cannot leave stale copy behind (the
        // pre-fix line claimed +/-15% sat inside a 134-shot sample's
        // uncertainty long after the sample had grown past it).
        double expected = 1.96 / Math.sqrt(SimCalibration.SAMPLE_SHOTS);
        assertEquals(expected, SimSensitivity.samplingBand95(), 1e-12);
        String en = SimSensitivity.perturbationRelation(false);
        String de = SimSensitivity.perturbationRelation(true);
        // Exact relation strings, derived from the shipped constants so a
        // future sample expansion cannot leave stale copy behind.
        boolean beyond = SimSensitivity.PERTURBATION > expected;
        assertEquals(String.format(java.util.Locale.ROOT,
                "a \u00b115%% stress %s the calibration sample's approx. \u00b1%.1f%% "
                        + "sampling band (%d matches, %d shots)",
                beyond ? "beyond" : "inside", expected * 100.0,
                SimCalibration.SAMPLE_MATCHES, SimCalibration.SAMPLE_SHOTS), en);
        assertEquals(String.format(java.util.Locale.GERMAN,
                "\u00b115 %%-Stresstest %s des ungef\u00e4hren \u00b1%.1f %%-"
                        + "Stichprobenbands der Kalibrierung (%d Spiele, %d Sch\u00fcsse)",
                beyond ? "jenseits" : "innerhalb", expected * 100.0,
                SimCalibration.SAMPLE_MATCHES, SimCalibration.SAMPLE_SHOTS), de);
        assertFalse(en.equals(de));
    }

    @Test public void replicationsAreClamped() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimSensitivity.Result result = SimSensitivity.analyse(engine,
                kickOff(exposedModel(), 3), pressHigh(), KICK_OFF_OPTIONS, 1);
        assertEquals(SimSensitivity.MIN_REPLICATIONS, result.replications);
        assertEquals(SimSensitivity.MIN_REPLICATIONS,
                result.baseline.chosenBranch().replications);
    }

    @Test public void analyseMatchCoversEveryMomentAndSummarises() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup = new MatchSetup(exposedModel(), "counter", "",
                MatchSetup.GAME_STATE_LEVEL, SEED, 3);
        List<SimMoment> moments = engine.moments(setup);
        MatchState state = engine.initial(setup);
        MatchState initial = state;
        List<SimStretch> log = new ArrayList<>();
        List<SimDecision> decisions = new ArrayList<>();
        for (SimMoment moment : moments) {
            SimDecision decision = new SimDecision(moment.id, moment.options.get(0).id,
                    MatchSimulatorEngine.MOMENT_HALF_TIME.equals(moment.id)
                            ? "cover behind the ball" : "");
            SimStretch stretch = engine.resolve(state, decision);
            log.add(stretch);
            decisions.add(decision);
            state = stretch.nextState;
        }
        List<SimSensitivity.Result> results = SimSensitivity.analyseMatch(
                engine, initial, moments, log, decisions, 40);
        assertEquals(moments.size(), results.size());
        int robust = 0;
        for (SimSensitivity.Result r : results) {
            assertFalse(r.stability == SimSensitivity.Stability.NOT_GRADED);
            assertEquals(6, r.outcomes.size());
            if (r.stability == SimSensitivity.Stability.ROBUST) robust++;
            // Effective verdict is always baseline or WITHIN_NOISE.
            assertTrue(r.effectiveVerdict() == r.baseline.verdict
                    || r.effectiveVerdict() == SimCounterfactual.Verdict.WITHIN_NOISE);
        }
        String summary = SimSensitivity.summaryLine(results, false);
        assertFalse(summary.isEmpty());
        assertFalse(summary.equals(SimSensitivity.summaryLine(results, true)));
        assertFalse(summary.equals(SimSensitivity.summaryLine(null, false)));
        assertTrue(robust >= 0 && robust <= results.size());
    }
}
