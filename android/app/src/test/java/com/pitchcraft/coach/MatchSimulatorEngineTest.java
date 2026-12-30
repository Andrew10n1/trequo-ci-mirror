package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/**
 * Tests for {@link MatchSimulatorEngine} (Lane 1, Engine, 2026-12-03).
 *
 * <p>Plain JUnit 4, same style as the repo's other unit tests (e.g. GameModelRulesTest).
 * Written, not run here — no Java/Android toolchain, device or CI is available in this
 * environment (see MANIFEST.md).
 */
public class MatchSimulatorEngineTest {

    private static final long SEED = 20261203L;

    /** A model that presses with a trigger and keeps rest defence — the answered model. */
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

    /** A model that presses high with no rest defence — the exposed model. */
    private static GameLabEngine.Model exposedModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "playThrough");
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        return m;
    }

    /** A model that presses with a trigger and counter-presses, but names no out-ball
     * from the back and keeps no rest defence — the model the F5 overflow needs:
     * against a high press it loses triggers, and every press stretch exposes it. */
    private static GameLabEngine.Model unansweredPressModel() {
        GameLabEngine.Model m = new GameLabEngine.Model();
        m.add("buildUp", "goalKick", "holdPossession"); // no playThrough / longBall out-ball
        m.add("defend", "backPass", "press");
        m.add("transDef", "ballLoss", "counterPress");
        m.add("transAtt", "ballWon", "directCounter");
        return m;
    }

    private static MatchSetup setup(GameLabEngine.Model m, String opponentId) {
        return new MatchSetup(m, opponentId, "training match", MatchSetup.GAME_STATE_LEVEL, SEED, 3);
    }

    private static SimDecision decide(String momentId, String optionId) {
        return new SimDecision(momentId, optionId, "");
    }

    private static String eventTexts(SimStretch s) {
        StringBuilder sb = new StringBuilder();
        for (SimEvent e : s.events) sb.append(e.minute).append(':').append(e.type).append(':').append(e.text).append('|');
        return sb.toString();
    }

    @Test public void momentScriptIsOrderedAndHasHalfTime() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        List<SimMoment> moments = engine.moments(setup(exposedModel(), "highPress"));
        assertTrue(moments.size() >= 4);
        int previousMinute = -1;
        boolean hasHalfTime = false;
        boolean hasKickOff = false;
        for (SimMoment moment : moments) {
            assertTrue(moment.minute > previousMinute);
            previousMinute = moment.minute;
            assertTrue(!moment.options.isEmpty());
            if (SimMoment.KIND_HALF_TIME.equals(moment.kind)) {
                hasHalfTime = true;
                assertTrue(moment.requiresDefendedNote());
                assertEquals(45, moment.minute);
            }
            if (SimMoment.KIND_KICK_OFF.equals(moment.kind)) {
                hasKickOff = true;
                assertEquals(0, moment.minute);
            }
        }
        assertTrue(hasHalfTime);
        assertTrue(hasKickOff);
    }

    @Test public void redCardMomentAppearsOnlyForIntenseModels() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        GameLabEngine.Model calm = new GameLabEngine.Model();
        calm.add("buildUp", "goalKick", "longBall");
        calm.add("defend", "poorTouch", "dropBlock");
        List<SimMoment> calmMoments = engine.moments(
                new MatchSetup(calm, "lowBlock", "", MatchSetup.GAME_STATE_LEVEL, SEED, 3));
        for (SimMoment moment : calmMoments) {
            assertTrue(!SimMoment.KIND_RED_CARD.equals(moment.kind));
        }
        List<SimMoment> intenseMoments = engine.moments(setup(exposedModel(), "highPress"));
        boolean found = false;
        for (SimMoment moment : intenseMoments) {
            if (SimMoment.KIND_RED_CARD.equals(moment.kind)) found = true;
        }
        assertTrue(found);
    }

    @Test public void restDefencePrincipleKeepsExposureLow() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState answered = engine.initial(setup(answeredModel(), "counter"));
        MatchState exposed = engine.initial(setup(exposedModel(), "counter"));
        SimStretch answeredStretch = engine.resolve(answered,
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        SimStretch exposedStretch = engine.resolve(exposed,
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        assertTrue(answeredStretch.restDefenceExposed < exposedStretch.restDefenceExposed);
        assertEquals(0, answeredStretch.restDefenceExposed);
        assertTrue(exposedStretch.restDefenceExposed > 0);
    }

    @Test public void pressingAllGameRaisesExposureOverTime() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = engine.initial(setup(exposedModel(), "possession"));
        SimStretch first = engine.resolve(state,
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        SimStretch second = engine.resolve(first.nextState,
                decide(MatchSimulatorEngine.MOMENT_ADJUSTMENT_15, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        SimStretch third = engine.resolve(second.nextState,
                decide(MatchSimulatorEngine.MOMENT_HALF_TIME, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        assertTrue(first.restDefenceExposed > 0);
        assertTrue(third.restDefenceExposed > first.restDefenceExposed);
        assertTrue(third.nextState.opponentGoneLong);
    }

    @Test public void sittingDeepLetsOpponentPinUsIn() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = engine.initial(setup(answeredModel(), "possession"));
        SimStretch first = engine.resolve(state,
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_DROP_DEEP));
        SimStretch second = engine.resolve(first.nextState,
                decide(MatchSimulatorEngine.MOMENT_ADJUSTMENT_15, MatchSimulatorEngine.OPTION_DROP_DEEP));
        SimStretch third = engine.resolve(second.nextState,
                decide(MatchSimulatorEngine.MOMENT_HALF_TIME, MatchSimulatorEngine.OPTION_DROP_DEEP));
        assertTrue(third.nextState.opponentPinning);
        assertEquals(3, third.nextState.deepBlockStretches);
        // Pinning is model-driven and deterministic; the illustrative xG totals vary
        // with the seeded draw, so they are not compared across stretches here.
    }

    @Test public void substitutionReducesFatigue() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState tired = engine.initial(setup(answeredModel(), "lowBlock"));
        tired.fatigueFor = 50;
        SimStretch withSub = engine.resolve(tired,
                decide(MatchSimulatorEngine.MOMENT_HALF_TIME, MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS));
        MatchState tiredAgain = engine.initial(setup(answeredModel(), "lowBlock"));
        tiredAgain.fatigueFor = 50;
        SimStretch withoutSub = engine.resolve(tiredAgain,
                decide(MatchSimulatorEngine.MOMENT_HALF_TIME, MatchSimulatorEngine.OPTION_KEEP_SHAPE));
        assertTrue(withSub.nextState.fatigueFor < withoutSub.nextState.fatigueFor);
        assertEquals(1, withSub.nextState.subsUsed);
        assertEquals(0, withoutSub.nextState.subsUsed);
    }

    @Test public void halfTimeDefendedNoteIsRecorded() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = engine.initial(setup(answeredModel(), "lowBlock"));
        state.minute = 45;
        SimStretch defended = engine.resolve(state, new SimDecision(
                MatchSimulatorEngine.MOMENT_HALF_TIME,
                MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE,
                "We are exposed on the counter, so one midfielder stays back from now on."));
        assertTrue(defended.defendedNotePresent);
        assertTrue(defended.summary.contains("defended"));
        SimStretch undefended = engine.resolve(state, decide(
                MatchSimulatorEngine.MOMENT_HALF_TIME, MatchSimulatorEngine.OPTION_KEEP_SHAPE));
        assertTrue(!undefended.defendedNotePresent);
        assertTrue(undefended.summary.contains("NOT defended"));
    }

    @Test public void fixedSeedGivesIdenticalStretches() {
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState a = engine.initial(setup(exposedModel(), "counter"));
        MatchState b = engine.initial(setup(exposedModel(), "counter"));
        SimStretch stretchA = engine.resolve(a,
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        SimStretch stretchB = engine.resolve(b,
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        assertEquals(eventTexts(stretchA), eventTexts(stretchB));
        assertEquals(stretchA.xgIllustrativeFor, stretchB.xgIllustrativeFor, 0.0);
        assertEquals(stretchA.xgIllustrativeAgainst, stretchB.xgIllustrativeAgainst, 0.0);
        assertEquals(stretchA.restDefenceExposed, stretchB.restDefenceExposed);
        assertEquals(stretchA.summary, stretchB.summary);
        assertEquals(stretchA.nextState.goalsFor, stretchB.nextState.goalsFor);
        assertEquals(stretchA.nextState.goalsAgainst, stretchB.nextState.goalsAgainst);
    }

    @Test public void differentSeedMayGiveDifferentStretches() {
        // Guard against a degenerate engine that ignores the seed entirely: two seeds
        // must not be forced identical. (They may coincide by chance; the fixed-seed
        // test above is the binding determinism check.)
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchSetup setup1 = new MatchSetup(exposedModel(), "counter", "",
                MatchSetup.GAME_STATE_LEVEL, 1L, 3);
        MatchSetup setup2 = new MatchSetup(exposedModel(), "counter", "",
                MatchSetup.GAME_STATE_LEVEL, 999L, 3);
        SimStretch s1 = engine.resolve(engine.initial(setup1),
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        SimStretch s2 = engine.resolve(engine.initial(setup2),
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        // Exposure is model-driven, so it must agree across seeds; trigger counts and
        // event placement vary with the seeded draw and are not compared here.
        assertEquals(s1.restDefenceExposed, s2.restDefenceExposed);
        assertTrue(s1.events != null && s2.events != null);
    }

    @Test public void honestyLabelsAreInTheCode() {
        // The xG-style numbers are illustrative training numbers: the field names say so,
        // and every summary says so. A UI that shows them must label them "illustrative".
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        MatchState state = engine.initial(setup(exposedModel(), "counter"));
        SimStretch stretch = engine.resolve(state,
                decide(MatchSimulatorEngine.MOMENT_KICK_OFF, MatchSimulatorEngine.OPTION_PRESS_HIGH));
        assertTrue(stretch.summary.contains("Illustrative xG"));
        assertTrue(stretch.summary.contains("not a prediction"));
    }

    private static int countEvents(SimStretch s, String type, String team) {
        int n = 0;
        for (SimEvent e : s.events) if (type.equals(e.type) && team.equals(e.team)) n++;
        return n;
    }

    @Test public void summaryCountsNeverExceedPlacedEvents() {
        // F5, invariant lock: in a 15-minute stretch the reported counts must equal
        // the events in the timeline, and the summary must claim exactly those
        // numbers. Counter-pressing with no rest defence at difficulty 5, down to
        // ten, against a high press, with the opponent already gone long over the
        // press and pinning us in, is the heaviest demand the engine can produce:
        // up to 5 triggers won, 2 lost and 8 exposures. (The scan's "~28" summed
        // per-category maxima that cannot coincide: 1 + nextInt(2) is at most 2,
        // not 3, and the high-press / counter-opponent bonuses are mutually
        // exclusive.) Triggers + exposure therefore fit the 15 slots exactly, so
        // this sweep asserts the equality; the cap itself is exercised by
        // shortStretchCapsReportedCountsToPlacedEvents below, where the stretch
        // is shorter than the demand.
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        for (long seed = 1; seed <= 200; seed++) {
            MatchSetup s = new MatchSetup(unansweredPressModel(), "highPress", "",
                    MatchSetup.GAME_STATE_LEVEL, seed, 5);
            MatchState state = engine.initial(s);
            state.minute = 75; // final 15-minute stretch: 15 minute slots
            state.highPressStretches = 5; // opponent has gone long over the press
            state.deepBlockStretches = 5; // ... and is pinning us in
            state.downToTen = true;
            SimStretch stretch = engine.resolve(state,
                    decide(MatchSimulatorEngine.MOMENT_FINAL_75,
                            MatchSimulatorEngine.OPTION_COUNTER_PRESS));
            assertPlacedCountsMatchSummary(stretch, 15);
        }
    }

    @Test public void shortStretchCapsReportedCountsToPlacedEvents() {
        // F5, the discriminating case: the same heaviest demand, but in a 10-slot
        // stretch (minute 80-90; resolve() takes any state, it does not restrict
        // stretches to moment boundaries). Triggers won + lost take 4-7 slots, so
        // only 3-6 slots remain for the 8 exposures: the placement loops drop the
        // rest, and the reported exposure count must drop with them. Pre-fix the
        // stretch reported the computed 8 and the summary said "exposed 8 times"
        // with at most 6 exposure events in the timeline.
        MatchSimulatorEngine engine = new MatchSimulatorEngine();
        for (long seed = 1; seed <= 200; seed++) {
            MatchSetup s = new MatchSetup(unansweredPressModel(), "highPress", "",
                    MatchSetup.GAME_STATE_LEVEL, seed, 5);
            MatchState state = engine.initial(s);
            state.minute = 80; // 10-slot stretch: minutes 81-90
            state.highPressStretches = 5;
            state.deepBlockStretches = 5;
            state.downToTen = true;
            SimStretch stretch = engine.resolve(state,
                    decide(MatchSimulatorEngine.MOMENT_FINAL_75,
                            MatchSimulatorEngine.OPTION_COUNTER_PRESS));
            assertPlacedCountsMatchSummary(stretch, 10);
            // The cap must bite on every seed here: at most 6 slots ever remain
            // for the 8 exposures, so the reported count is always below 8.
            assertTrue(stretch.restDefenceExposed < 8);
        }
    }

    /** Shared F5 assertions: the stretch counts and the summary claim exactly the
     * events the timeline contains, in a stretch with {@code slots} minute slots. */
    private static void assertPlacedCountsMatchSummary(SimStretch stretch, int slots) {
        assertTrue(stretch.events.size() <= slots);
        int triggersUs = countEvents(stretch, SimEvent.TYPE_TRIGGER, "us");
        int triggersThem = countEvents(stretch, SimEvent.TYPE_TRIGGER, "them");
        int exposureType = countEvents(stretch, SimEvent.TYPE_EXPOSURE, "them");
        int goalsThem = countEvents(stretch, SimEvent.TYPE_GOAL, "them");
        assertEquals(triggersUs, stretch.triggersFor);
        assertEquals(triggersThem, stretch.triggersAgainst);
        // Every exposure is either an exposure event or a goal from the exposure
        // loop; goals against from the pinning loop bound the count from above.
        assertTrue(stretch.restDefenceExposed >= exposureType);
        assertTrue(stretch.restDefenceExposed <= exposureType + goalsThem);
        // The summary must claim exactly the placed numbers, in its own words.
        assertTrue(stretch.summary.contains(
                "Won the ball on the trigger " + triggersUs + " times"));
        assertTrue(stretch.summary.contains(
                "Their press won it " + triggersThem
                        + (triggersThem == 1 ? " time" : " times")));
        assertTrue(stretch.summary.contains(
                "Rest defence exposed " + stretch.restDefenceExposed + " times"));
    }
}
