package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * Tests for the guided decision loop (Lane S4, 12 Dec 2026):
 * {@link DecisionForecast} predicted impact before committing,
 * {@link DecisionCommitGate} what-happened-next gating + first-attempt rule,
 * {@link DecisionDebrief} rubric quality separated from outcome luck.
 * Pure logic — plain JUnit, no Robolectric.
 */
public class GuidedDecisionLoopTest {

    private static GameLabEngine.Model model(boolean restDefence, boolean pressTrigger) {
        GameLabEngine.Model m = new GameLabEngine.Model();
        if (pressTrigger) m.add("defend", "backPass", "press");
        if (restDefence) m.add("attack", "ballWon", "restDefence");
        m.add("attack", "ballWon", "switchPlay");
        return m;
    }

    private static MatchState state(int minute, int gf, int ga, int momentum,
                                    int fatigue, int subs, GameLabEngine.Model m,
                                    String oppStyle) {
        OpponentProfile opp = new OpponentProfile(oppStyle, oppStyle + " team", "4-4-2",
                oppStyle, "authored", "training opponent", 0.5, "", new String[0]);
        return new MatchState(minute, gf, ga, momentum, fatigue, 40, subs, "4-3-3",
                m, opp, 3, 42L);
    }

    private static SimMoment moment(String kind, int minute) {
        List<SimOption> opts = new ArrayList<>();
        opts.add(new SimOption("keep-shape", "Keep shape", ""));
        return new SimMoment(kind + "-" + minute, minute, kind, "Moment", "Situation", opts);
    }

    private static SimStretch stretch(MatchState next, double xgFor, double xgAgainst) {
        return new SimStretch(new ArrayList<>(), xgFor, xgAgainst, 0, 0, 0,
                next.momentum, "summary", next, true);
    }

    // ---- Forecast: stated before committing, bands not fake precision ----

    @Test
    public void forecastStatesImpactWithUncertaintyAndNoFakePrecision() {
        MatchState s = state(60, 0, 0, 0, 70, 1, model(false, true), "counter");
        SimOption sub = new SimOption(MatchSimulatorEngine.OPTION_SUB_FRESH_LEGS,
                "Fresh legs", "");
        DecisionForecast.Impact impact = DecisionForecast.forOption(
                s, moment(SimMoment.KIND_ADJUSTMENT, 60), sub);
        assertEquals(DecisionForecast.Direction.HELPS_US, impact.direction);
        assertTrue(impact.line().contains("Modelled estimate"));
        assertTrue(impact.line().contains("uncertainty"));
        assertTrue(impact.line().contains("Not a prediction"));
        assertTrue(impact.line().contains("Likely buys:"));
        assertTrue(impact.line().contains("Likely costs:"));
        assertFalse("no percentages — bands are the honest unit",
                impact.line().contains("%"));
    }

    @Test
    public void substitutionForecastReadsFatigueAndSubsLeft() {
        MatchState tired = state(70, 1, 0, 0, 80, 2, model(true, true), "possession");
        assertEquals(DecisionForecast.Direction.HELPS_US,
                DecisionForecast.forSubstitution(tired, 70).direction);
        MatchState noneLeft = state(70, 1, 0, 0, 80, 5, model(true, true), "possession");
        DecisionForecast.Impact none = DecisionForecast.forSubstitution(noneLeft, 70);
        assertEquals(DecisionForecast.Direction.NEUTRAL, none.direction);
        assertTrue(none.upside.contains("no substitutions left"));
        // Early sub on fresh legs is a trade, and the cost says why.
        MatchState early = state(30, 0, 0, 0, 20, 0, model(true, true), "possession");
        assertTrue(DecisionForecast.forSubstitution(early, 30).cost.contains("half-time"));
    }

    @Test
    public void talkForecastReadsTheRoom() {
        MatchState rattled = state(45, 0, 1, -3, 50, 0, model(true, true), "highPress");
        DecisionForecast.TalkChoice calm =
                DecisionForecast.talkById(DecisionForecast.TALK_CALM_FIX);
        assertEquals(DecisionForecast.Direction.HELPS_US,
                DecisionForecast.forTalk(rattled, calm).direction);
        DecisionForecast.TalkChoice trust =
                DecisionForecast.talkById(DecisionForecast.TALK_TRUST_MODEL);
        // Trusting a losing plan points their way — stated before committing.
        assertEquals(DecisionForecast.Direction.HELPS_THEM,
                DecisionForecast.forTalk(rattled, trust).direction);
        assertEquals(4, DecisionForecast.talkChoices().size());
    }

    @Test
    public void routineForecastNamesRestDefenceCost() {
        MatchState uncovered = state(45, 0, 0, 0, 40, 0, model(false, true), "counter");
        DecisionForecast.RoutineChoice farPost = DecisionForecast.routineChoices().get(1);
        DecisionForecast.Impact impact = DecisionForecast.forRoutine(uncovered, farPost);
        assertTrue(impact.cost.contains("nothing stays home"));
        assertTrue(impact.upside.contains("no set-piece routine"));
        assertEquals(4, DecisionForecast.routineChoices().size());
        for (DecisionForecast.RoutineChoice r : DecisionForecast.routineChoices()) {
            assertTrue(SetPieceRoutine.validDelivery(r.delivery));
        }
    }

    @Test
    public void keepIntensityOnTiredLegsForecastsTheirWay() {
        MatchState s = state(60, 0, 0, 0, 85, 0, model(false, true), "highPress");
        DecisionForecast.Impact impact = DecisionForecast.forOption(s,
                moment(SimMoment.KIND_RED_CARD, 60),
                new SimOption(MatchSimulatorEngine.OPTION_KEEP_INTENSITY, "Keep it up", ""));
        assertEquals(DecisionForecast.Direction.HELPS_THEM, impact.direction);
        assertTrue(impact.cost.contains("card"));
    }

    // ---- Gate: no peeking, no undo, day-scale first attempts ----

    @Test
    public void consequenceIsUnreachableBeforeCommitment() {
        DecisionCommitGate gate = new DecisionCommitGate("half-time");
        MatchState next = state(60, 1, 0, 1, 50, 0, model(true, true), "counter");
        assertNull(gate.consequence());
        assertFalse("reveal before commit must fail closed",
                gate.reveal(stretch(next, 0.4, 0.1)));
        assertNull(gate.consequence());
        assertTrue(gate.commit(new SimDecision("half-time", "switch-play", "because"), 1000L));
        assertNull("committed is not revealed", gate.consequence());
        assertTrue(gate.reveal(stretch(next, 0.4, 0.1)));
        assertNotNull(gate.consequence());
        assertTrue(gate.debriefed());
    }

    @Test
    public void committedCallCannotBeChangedOrUndone() {
        DecisionCommitGate gate = new DecisionCommitGate("final-75");
        assertTrue(gate.commit(new SimDecision("final-75", "push-for-goal", ""), 1000L));
        assertFalse(gate.commit(new SimDecision("final-75", "protect-lead", ""), 2000L));
        assertEquals("push-for-goal", gate.committedDecision().optionId);
        // Wrong moment / empty option never commit.
        DecisionCommitGate other = new DecisionCommitGate("final-75");
        assertFalse(other.commit(new SimDecision("half-time", "switch-play", ""), 1000L));
        assertFalse(other.commit(new SimDecision("final-75", "", ""), 1000L));
        assertTrue(other.isDeciding());
    }

    @Test
    public void firstAttemptDayScaleRule() {
        long day = DecisionCommitGate.DAY_MS;
        long t0 = 1_000_000L;
        assertTrue(DecisionCommitGate.isFirstAttempt(0, 0, t0));
        assertFalse("same-day retry is practice",
                DecisionCommitGate.isFirstAttempt(t0, 0, t0 + 60_000L));
        assertFalse("exactly 24h is not more than 24h",
                DecisionCommitGate.isFirstAttempt(t0, 0, t0 + day));
        assertTrue(DecisionCommitGate.isFirstAttempt(t0, 0, t0 + day + 1));
        // A genuine scheduled due time reached counts fresh…
        assertTrue(DecisionCommitGate.isFirstAttempt(t0, t0 + 3 * day, t0 + 3 * day));
        // …but the practise-straight-away case (due == attempt) does not.
        assertFalse(DecisionCommitGate.isFirstAttempt(t0, t0, t0 + 60_000L));
    }

    // ---- Debrief: quality separated from luck ----

    @Test
    public void goodCallCanConcedeAndDebriefSaysSo() {
        MatchState before = state(75, 0, 1, -1, 55, 2, model(true, true), "lowBlock");
        SimMoment chase = moment(SimMoment.KIND_CHASE, 75);
        SimOption push = new SimOption(MatchSimulatorEngine.OPTION_PUSH_FOR_GOAL,
                "Push for the goal", "");
        SimDecision decision = new SimDecision(chase.id, push.id,
                "Because they sit in and the space behind us is the price: cover stays "
                        + "home, but if they clear long our tired legs cannot recover, "
                        + "so the counter is the risk I am accepting.");
        MatchState after = state(90, 0, 2, -3, 70, 2, model(true, true), "lowBlock");
        DecisionDebrief.Review review = DecisionDebrief.review(before, chase, push,
                decision, null, stretch(after, 0.5, 0.2));
        assertTrue("quality judged at commit time", review.overall >= 6.5);
        assertEquals(DecisionDebrief.LUCK_GOOD_CRUEL, review.luckWord);
        assertTrue(review.headline().contains("good call can concede"));
        assertTrue(review.text().contains("Keep the read"));
    }

    @Test
    public void badCallCanScoreAndDebriefRefusesTheWrongLesson() {
        MatchState before = state(60, 0, 0, 0, 90, 0, model(false, true), "highPress");
        SimMoment crisis = moment(SimMoment.KIND_RED_CARD, 60);
        SimOption keep = new SimOption(MatchSimulatorEngine.OPTION_KEEP_INTENSITY,
                "Keep the intensity", "");
        SimDecision decision = new SimDecision(crisis.id, keep.id, "");
        MatchState after = state(75, 1, 0, 2, 100, 0, model(false, true), "highPress");
        DecisionDebrief.Review review = DecisionDebrief.review(before, crisis, keep,
                decision, null, stretch(after, 0.6, 0.1));
        assertTrue(review.overall < DecisionDebrief.SHAKY_CALL_BELOW + 1.5);
        assertEquals(DecisionDebrief.LUCK_SHAKY_KIND, review.luckWord);
        assertTrue(review.text().contains("do not learn from it"));
    }

    @Test
    public void outcomeNeverMovesTheRubricScore() {
        MatchState before = state(45, 1, 1, 0, 50, 0, model(false, true), "counter");
        SimMoment ht = moment(SimMoment.KIND_HALF_TIME, 45);
        SimOption rest = new SimOption(MatchSimulatorEngine.OPTION_ADD_REST_DEFENCE,
                "Add rest defence", "");
        SimDecision decision = new SimDecision(ht.id, rest.id,
                "Their counter runs through the space behind our full-back; cover stops "
                        + "the break, but we lose a cross target — that is the trade.");
        MatchState scored = state(60, 2, 1, 2, 60, 0, model(false, true), "counter");
        MatchState conceded = state(60, 1, 2, -2, 60, 0, model(false, true), "counter");
        DecisionDebrief.Review a = DecisionDebrief.review(before, ht, rest, decision,
                null, stretch(scored, 0.8, 0.1),
                DecisionForecast.talkById(DecisionForecast.TALK_CALM_FIX), null);
        DecisionDebrief.Review b = DecisionDebrief.review(before, ht, rest, decision,
                null, stretch(conceded, 0.1, 0.8),
                DecisionForecast.talkById(DecisionForecast.TALK_CALM_FIX), null);
        assertEquals(a.overall, b.overall, 0.001);
        assertEquals(DecisionDebrief.LUCK_GOOD_REWARDED, a.luckWord);
        assertEquals(DecisionDebrief.LUCK_GOOD_CRUEL, b.luckWord);
    }

    @Test
    public void workedExampleAndPromptTeachTheReadNotTheAnswer() {
        String example = DecisionForecast.workedExampleHalfTime();
        assertTrue(example.contains("hypothetical"));
        assertTrue(example.contains("Predicted impact before committing"));
        String prompt = DecisionForecast.assistantPrompt(
                state(45, 0, 0, 0, 40, 0, model(true, true), "counter"),
                moment(SimMoment.KIND_HALF_TIME, 45));
        assertTrue(prompt.contains("Assistant coach"));
        assertTrue(prompt.contains("?"));
    }
}
