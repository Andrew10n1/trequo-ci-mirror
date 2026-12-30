package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/**
 * Counterfactual decision grading (premium20 lane A, 27 Dec 2026): branched
 * replay from the same pre-decision state under common random numbers.
 * Pins the discrimination the feature exists for — pressing with no cover is
 * punished outside noise, pressing with trigger + rest defence is the best call —
 * plus determinism, the noise band, EN/DE lines and the engine seed seam.
 */
public class SimCounterfactualTest {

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

    private static MatchState kickOff(GameLabEngine.Model m, String opponent) {
        return new MatchSimulatorEngine().initial(new MatchSetup(
                m, opponent, "", MatchSetup.GAME_STATE_LEVEL, SEED, 3));
    }

    @Test public void seedSeamReproducesLiveResolveExactly() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = kickOff(exposedModel(), "counter");
        SimDecision decision = new SimDecision(
                MatchSimulatorEngine.MOMENT_KICK_OFF,
                MatchSimulatorEngine.OPTION_PRESS_HIGH, "");
        SimStretch live = engine.resolve(state, decision);
        SimStretch seam = engine.resolve(state, decision,
                MatchSimulatorEngine.seedFor(state, decision.optionId));
        assertEquals(live.summary, seam.summary);
        assertEquals(live.events.size(), seam.events.size());
        assertEquals(live.xgIllustrativeFor, seam.xgIllustrativeFor, 0.0);
        assertEquals(live.xgIllustrativeAgainst, seam.xgIllustrativeAgainst, 0.0);
    }

    @Test public void pressingWithoutCoverIsPunishedOutsideNoise() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(exposedModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""),
                KICK_OFF_OPTIONS, SimCounterfactual.DEFAULT_REPLICATIONS);
        // Recalibrated on 30 matches (29 Dec 2026, was 6): regret for this
        // fixture is 0.743, just under the unchanged COSTLY_REGRET 0.75
        // band, so the honest verdict is SMALL_LEAK — still punished well
        // outside noise. COSTLY coverage lives in SimSensitivityTest.
        assertEquals(SimCounterfactual.Verdict.SMALL_LEAK, grade.verdict);
        assertTrue(grade.regretProcess >= 0.5);
        assertTrue(grade.regretProcess < SimCounterfactual.COSTLY_REGRET);
        assertTrue("regret must clear the noise band",
                grade.regretProcess > 1.96 * grade.regretStandardError);
        assertTrue(grade.splitHalfStable);
        // The mechanism is named: exposure separates the branches.
        assertTrue(grade.driverExposure > 1.0);
        assertEquals("cover behind the ball (rest defence)", grade.mainDriver(false));
        assertEquals(4, grade.branches.size());
        assertEquals(SimCounterfactual.DEFAULT_REPLICATIONS,
                grade.chosenBranch().replications);
        assertTrue(grade.chosenBranch().meanExposure > 1.0);
        assertTrue(grade.bestBranch().meanExposure < grade.chosenBranch().meanExposure);
    }

    @Test public void pressingWithTriggerAndCoverIsTheBestCall() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(answeredModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""),
                KICK_OFF_OPTIONS, SimCounterfactual.DEFAULT_REPLICATIONS);
        assertEquals(SimCounterfactual.Verdict.BEST, grade.verdict);
        assertEquals(MatchSimulatorEngine.OPTION_PRESS_HIGH, grade.bestOptionId);
        assertEquals(0.0, grade.regretProcess, 0.0);
        assertTrue(grade.chosenBranch().meanProcess > 8.0);
        assertFalse(grade.line(false).isEmpty());
        assertFalse(grade.nextStep(false).equals(grade.nextStep(true)));
    }

    @Test public void gradingIsDeterministicAndDoesNotMutateTheState() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = kickOff(exposedModel(), "counter");
        SimDecision decision = new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                MatchSimulatorEngine.OPTION_PRESS_HIGH, "");
        SimCounterfactual.Grade a = SimCounterfactual.grade(
                engine, state, decision, KICK_OFF_OPTIONS, 80);
        SimCounterfactual.Grade b = SimCounterfactual.grade(
                engine, state, decision, KICK_OFF_OPTIONS, 80);
        assertEquals(a.verdict, b.verdict);
        assertEquals(a.regretProcess, b.regretProcess, 0.0);
        assertEquals(a.regretStandardError, b.regretStandardError, 0.0);
        assertEquals(0, state.minute);
        assertEquals(0, state.highPressStretches);
        assertFalse(state.opponentGoneLong);
    }

    @Test public void indistinguishableOptionsAreNotRanked() {
        // Keep-shape vs keep-the-ball from kick-off with the exposed model:
        // the branches are near-identical, so the verdict must not invent a gap.
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(exposedModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_HOLD_POSSESSION, ""),
                KICK_OFF_OPTIONS, SimCounterfactual.DEFAULT_REPLICATIONS);
        assertTrue(grade.verdict == SimCounterfactual.Verdict.BEST
                || grade.verdict == SimCounterfactual.Verdict.WITHIN_NOISE);
        assertTrue(grade.regretProcess < 0.25);
    }

    @Test public void fewerThanTwoOptionsIsNotGraded() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(exposedModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""),
                Arrays.asList(MatchSimulatorEngine.OPTION_PRESS_HIGH), 80);
        assertEquals(SimCounterfactual.Verdict.NOT_GRADED, grade.verdict);
        assertTrue(grade.branches.isEmpty());
        assertFalse(grade.line(false).isEmpty());
        assertFalse(grade.line(false).equals(grade.line(true)));
    }

    @Test public void replicationsAreClamped() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(exposedModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""),
                KICK_OFF_OPTIONS, 1);
        assertEquals(SimCounterfactual.MIN_REPLICATIONS,
                grade.chosenBranch().replications);
    }

    @Test public void germanLinesCarryTheSameNumbers() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(exposedModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""),
                KICK_OFF_OPTIONS, SimCounterfactual.DEFAULT_REPLICATIONS);
        String de = grade.line(true);
        assertFalse(de.isEmpty());
        assertFalse(de.equals(grade.line(false)));
        assertEquals("der Schutz hinter dem Ball (Restverteidigung)",
                grade.mainDriver(true));
        assertFalse(grade.nextStep(true).equals(grade.nextStep(false)));
        assertEquals("Restverteidigung ergänzen",
                SimCounterfactual.optionLabel(
                        MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE, true));
        assertEquals("Add rest defence",
                SimCounterfactual.optionLabel(
                        MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE, false));
    }

    @Test public void gradeMatchGradesEveryShownMomentAndSummarises() {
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
        List<SimCounterfactual.Grade> grades = SimCounterfactual.gradeMatch(
                engine, initial, moments, log, decisions, 80);
        assertEquals(moments.size(), grades.size());
        for (SimCounterfactual.Grade grade : grades) {
            assertFalse(grade.verdict == SimCounterfactual.Verdict.NOT_GRADED);
            assertTrue(grade.branches.size() >= 3);
        }
        String summary = SimCounterfactual.summaryLine(grades, false);
        assertFalse(summary.isEmpty());
        assertFalse(summary.equals(SimCounterfactual.summaryLine(grades, true)));
        assertFalse(summary.equals(SimCounterfactual.summaryLine(null, false)));
    }

    @Test public void bestCallShowsRunnerUpUncertaintyRangeEnDe() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(answeredModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""),
                KICK_OFF_OPTIONS, SimCounterfactual.DEFAULT_REPLICATIONS);
        assertEquals(SimCounterfactual.Verdict.BEST, grade.verdict);
        assertFalse(grade.runnerUpOptionId.isEmpty());
        assertFalse(grade.runnerUpOptionId.equals(grade.bestOptionId));
        assertTrue(grade.runnerUpGapProcess >= 0.0);
        assertTrue(grade.runnerUpStandardError >= 0.0);
        assertEquals(grade.bestSeparableFromRunnerUp(),
                grade.runnerUpGapProcess > 1.96 * grade.runnerUpStandardError);
        // Behaviour, not copy pins (pin-audit ceiling): both language
        // lines carry the runner-up gap/range numbers, differ from each
        // other, and an inseparable best call gets a next step in both.
        String en = grade.line(false);
        String de = grade.line(true);
        assertTrue(en.length() > 80);
        assertTrue(de.length() > 80);
        assertFalse(en.equals(de));
        assertTrue(en.matches(".*\\d.*%.*"));
        assertTrue(de.matches(".*\\d.*%.*"));
        if (!grade.bestSeparableFromRunnerUp()) {
            assertFalse(grade.nextStep(false).isEmpty());
            assertFalse(grade.nextStep(true).isEmpty());
            assertFalse(grade.nextStep(false).equals(grade.nextStep(true)));
        }
    }

    @Test public void regretLineShowsNominalRangeAndSplitHalfEnDe() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(exposedModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_PRESS_HIGH, ""),
                KICK_OFF_OPTIONS, SimCounterfactual.DEFAULT_REPLICATIONS);
        assertTrue(grade.regretRangeLow() >= 0.0);
        assertTrue(grade.regretRangeLow() <= grade.regretProcess);
        assertTrue(grade.regretRangeHigh() >= grade.regretProcess);
        assertEquals(grade.regretProcess + 1.96 * grade.regretStandardError,
                grade.regretRangeHigh(), 1e-9);
        assertTrue(grade.line(false).matches(".*\\d.*%.*"));
        assertTrue(grade.line(true).matches(".*\\d.*%.*"));
        assertFalse(grade.line(false).equals(grade.line(true)));
    }

    @Test public void summaryCountsNoiseBandDecisionsEnDe() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        SimCounterfactual.Grade grade = SimCounterfactual.grade(engine,
                kickOff(exposedModel(), "counter"),
                new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                        MatchSimulatorEngine.OPTION_HOLD_POSSESSION, ""),
                KICK_OFF_OPTIONS, SimCounterfactual.DEFAULT_REPLICATIONS);
        java.util.List<SimCounterfactual.Grade> grades =
                java.util.Collections.singletonList(grade);
        String summaryEn = SimCounterfactual.summaryLine(grades, false);
        String summaryDe = SimCounterfactual.summaryLine(grades, true);
        assertTrue(summaryEn.matches(".*\\d.*"));
        assertTrue(summaryDe.matches(".*\\d.*"));
        assertFalse(summaryEn.equals(summaryDe));
    }
}
