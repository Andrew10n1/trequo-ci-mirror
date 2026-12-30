package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Full-time debrief tests (Lane 4, Match Simulator, 2026-12-03).
 *
 * <p>Robolectric, repo style. The scorer is the real {@link FeedbackRubric} over an
 * in-memory {@link KeyValueStore}; the challenger is a fake that answers synchronously
 * (so stage 2 lands inside {@code runDebrief}) and mimics the real
 * {@link CoachKChallenge} on a blank answer (unavailable, never a faked challenge).
 * Fixtures are hand-built stretches, not engine runs, so each test controls exactly
 * what the log says. Records are asserted through {@link PracticalPortfolioStore}
 * reads — the debrief never writes {@code portfolio.v1} or
 * {@code practice.submissions} directly, so a record found there proves the scorer
 * path. Written, not run here (see MANIFEST.md).
 */
@RunWith(RobolectricTestRunner.class)
public class MatchSimulatorDebriefTest {

    /** In-memory store: {@code matchsim.difficulty.v1} and the portfolio live here. */
    static final class MemoryStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();

        @Override
        public String get(String key, String fallback) {
            String v = values.get(key);
            return v == null ? fallback : v;
        }

        @Override
        public void put(String key, String value) {
            values.put(key, value);
        }
    }

    /** Canned Coach K: captures the request, answers at once, unavailable on blank. */
    static final class FakeChallenger implements Challenger {
        static final String CANNED = "Canned challenge: what if the press is beaten again?";
        String answer;
        String anchor;
        String context;
        List<String> dataLines;
        int requests;

        @Override
        public void request(String answer, String exerciseContext,
                            List<String> dataLines, Callback cb) {
            request(answer, "", exerciseContext, dataLines, cb);
        }

        @Override
        public void request(String answer, String anchor, String exerciseContext,
                            List<String> dataLines, Callback cb) {
            requests++;
            this.answer = answer;
            this.anchor = anchor;
            this.context = exerciseContext;
            this.dataLines = dataLines == null ? new ArrayList<String>() : new ArrayList<>(dataLines);
            if (cb == null) return;
            if (answer == null || answer.trim().isEmpty()) {
                cb.onUnavailable(CoachKChallenge.UNAVAILABLE);
            } else {
                cb.onChallenge(new Challenge(CANNED, anchor));
            }
        }
    }

    static final class Collected implements MatchSimulatorDebrief.Listener {
        MatchSimulatorDebrief.Outcome stage1;
        MatchSimulatorDebrief.Outcome stage2;

        @Override
        public void onStage1(MatchSimulatorDebrief.Outcome outcome) {
            stage1 = outcome;
        }

        @Override
        public void onStage2(MatchSimulatorDebrief.Outcome outcome) {
            stage2 = outcome;
        }
    }

    // ---- Fixtures: press high, no rest defence, 1-1 vs the high-press team ----

    private GameLabEngine.Model pressNoCoverModel() {
        GameLabEngine.Model model = new GameLabEngine.Model();
        model.add("defend", "backPass", "press");
        return model;
    }

    private OpponentProfile highPress() {
        return MatchSimulatorEngine.defaultProfile("highPress");
    }

    private MatchState stateAt(int minute, int forGoals, int againstGoals,
                               GameLabEngine.Model model, OpponentProfile opp) {
        return new MatchState(minute, forGoals, againstGoals, 0, 0, 0, 0,
                "4-3-3", model, opp, 3, 7L);
    }

    /** Four stretches parallel to the four decisions; the half-time stretch is index 2. */
    private List<SimStretch> stretches(GameLabEngine.Model model, OpponentProfile opp,
                                       boolean halfTimeNotePresent) {
        MatchState s15 = stateAt(15, 0, 0, model, opp);
        MatchState s45 = stateAt(45, 0, 0, model, opp);
        MatchState s60 = stateAt(60, 0, 1, model, opp);
        MatchState fin = stateAt(90, 1, 1, model, opp);
        fin.highPressStretches = 3;
        fin.opponentGoneLong = true;
        fin.fatigueFor = 71;
        fin.fatigueAgainst = 60;
        fin.subsUsed = 2;
        fin.momentum = -1;

        List<SimStretch> out = new ArrayList<>();
        List<SimEvent> e1 = new ArrayList<>();
        e1.add(new SimEvent(8, SimEvent.TYPE_TRIGGER, "us", "Press wins it on the back pass", 70, 30));
        e1.add(new SimEvent(12, SimEvent.TYPE_TRIGGER, "us", "Press wins it again", 75, 20));
        e1.add(new SimEvent(14, SimEvent.TYPE_EXPOSURE, "them", "In behind our cover", 15, 30));
        out.add(new SimStretch(e1, 0.3, 0.1, 2, 0, 1, 1, "Press wins it, but exposed once.", s15, false));
        List<SimEvent> e2 = new ArrayList<>();
        e2.add(new SimEvent(30, SimEvent.TYPE_TRIGGER, "us", "Press wins it", 68, 40));
        e2.add(new SimEvent(38, SimEvent.TYPE_EXPOSURE, "them", "In behind again", 12, 25));
        out.add(new SimStretch(e2, 0.2, 0.3, 1, 0, 1, 0, "Same pattern.", s45, false));
        List<SimEvent> e3 = new ArrayList<>();
        e3.add(new SimEvent(52, SimEvent.TYPE_EXPOSURE, "them", "In behind from a long ball", 10, 32));
        e3.add(new SimEvent(55, SimEvent.TYPE_CHANCE, "them", "Big chance", 20, 30));
        e3.add(new SimEvent(57, SimEvent.TYPE_GOAL, "them", "Goal against", 8, 34));
        out.add(new SimStretch(e3, 0.1, 0.5, 0, 1, 1, -2,
                "Exposed again, goal against.", s60, halfTimeNotePresent));
        List<SimEvent> e4 = new ArrayList<>();
        e4.add(new SimEvent(80, SimEvent.TYPE_CHANCE, "us", "Chance for us", 85, 30));
        e4.add(new SimEvent(82, SimEvent.TYPE_GOAL, "us", "Goal for us", 88, 32));
        e4.add(new SimEvent(86, SimEvent.TYPE_EXPOSURE, "them", "In behind late", 14, 28));
        e4.add(new SimEvent(88, SimEvent.TYPE_SETPIECE, "them", "Corner, improvised", 90, 20));
        out.add(new SimStretch(e4, 0.4, 0.2, 0, 0, 1, -1,
                "Late goal for us, exposed once more.", fin, false));
        return out;
    }

    private List<SimDecision> decisions(String halfTimeNote) {
        List<SimDecision> out = new ArrayList<>();
        out.add(new SimDecision(MatchSimulatorEngine.MOMENT_KICK_OFF,
                MatchSimulatorEngine.OPTION_PRESS_HIGH, ""));
        out.add(new SimDecision(MatchSimulatorEngine.MOMENT_ADJUSTMENT_15,
                MatchSimulatorEngine.OPTION_KEEP_SHAPE, ""));
        out.add(new SimDecision(MatchSimulatorEngine.MOMENT_HALF_TIME,
                MatchSimulatorEngine.OPTION_KEEP_SHAPE, halfTimeNote));
        out.add(new SimDecision(MatchSimulatorEngine.MOMENT_FINAL_75,
                MatchSimulatorEngine.OPTION_KEEP_SHAPE, ""));
        return out;
    }

    private MatchState finalState(GameLabEngine.Model model, OpponentProfile opp) {
        MatchState fin = stateAt(90, 1, 1, model, opp);
        fin.highPressStretches = 3;
        fin.opponentGoneLong = true;
        fin.fatigueFor = 71;
        fin.fatigueAgainst = 60;
        fin.subsUsed = 2;
        fin.momentum = -1;
        return fin;
    }

    private PracticalPortfolio.RubricExercise recordFor(KeyValueStore store, String exerciseId) {
        PracticalPortfolio portfolio = new PracticalPortfolioStore(store).load();
        PracticalPortfolio.RubricExercise found = null;
        for (PracticalPortfolio.RubricExercise e : portfolio.rubricExercises) {
            if (exerciseId.equals(e.exerciseId)) found = e;
        }
        return found;
    }

    // ---- Tests ----

    @Test
    public void pressHighNoCover_exposesRestDefence_andRecordsLowFalsification() {
        MemoryStore store = new MemoryStore();
        FakeChallenger challenger = new FakeChallenger();
        GameLabEngine.Model model = pressNoCoverModel();
        OpponentProfile opp = highPress();
        long startedAt = System.currentTimeMillis() - 60_000L;
        Collected collected = new Collected();
        MatchSimulatorDebrief debrief = new MatchSimulatorDebrief(store, challenger);
        MatchSimulatorDebrief.Outcome outcome = debrief.runDebrief("test-press",
                finalState(model, opp), stretches(model, opp, true),
                decisions("We will keep pressing high"), "cup semi-final, away",
                startedAt, collected);

        assertNotNull(outcome);
        assertNotNull(collected.stage1);
        assertNotNull(collected.stage2);
        // The audit: press held (triggers fired), rest defence exposed 4 times.
        assertNotNull(outcome.exploited);
        assertEquals("restDefence", outcome.exploited.action);
        assertEquals(MatchSimulatorDebrief.FindingStatus.EXPOSED, outcome.exploited.status);
        assertEquals(4, outcome.exploited.exposureCount);
        boolean pressHeld = false;
        for (MatchSimulatorDebrief.PrincipleFinding f : outcome.findings) {
            if ("press".equals(f.action)) {
                assertEquals(MatchSimulatorDebrief.FindingStatus.HELD, f.status);
                pressHeld = true;
            }
        }
        assertTrue(pressHeld);
        // The opponent adapted to the press.
        assertTrue(outcome.adaptations.size() > 0);
        // The record landed in portfolio.v1 via the scorer (never a direct write):
        // a bare defended claim ("We will keep pressing high") has no claim marker
        // (interpretation 3) and states no test (falsification 2).
        PracticalPortfolio.RubricExercise record =
                recordFor(store, "match-sim-test-press");
        assertNotNull(record);
        assertEquals("match-simulator", record.domain);
        assertTrue(record.interpretation <= 3);
        assertTrue(record.falsification <= 3);
        assertEquals(FakeChallenger.CANNED, record.challengeText);
        assertEquals(MatchSimulatorDebrief.ANCHOR_HALF_TIME, record.challengeAnchor);
        assertFalse(store.get("practice.submissions.match-sim-test-press", "").isEmpty());
        // Both loop axes low: difficulty falls from the default 3 to 2.
        assertEquals(2, MatchSimulatorDebrief.readDifficulty(store));
        assertEquals(3, outcome.difficultyBefore);
        assertEquals(2, outcome.difficultyAfter);
    }

    @Test
    public void defendedNote_reachesChallengerVerbatim_atHalfTimeAnchor() {
        MemoryStore store = new MemoryStore();
        FakeChallenger challenger = new FakeChallenger();
        GameLabEngine.Model model = pressNoCoverModel();
        OpponentProfile opp = highPress();
        String note = "We will drop deep and press only on back passes in the middle third; "
                + "wrong if they play through us 3 times — count the line breaks.";
        Collected collected = new Collected();
        new MatchSimulatorDebrief(store, challenger).runDebrief("test-verbatim",
                finalState(model, opp), stretches(model, opp, true),
                decisions(note), "cup semi-final, away",
                System.currentTimeMillis() - 60_000L, collected);

        assertEquals(1, challenger.requests);
        assertEquals(note, challenger.answer);
        assertEquals(MatchSimulatorDebrief.ANCHOR_HALF_TIME, challenger.anchor);
        assertTrue(challenger.context.contains("High-press team"));
        assertTrue(challenger.context.contains("1-1"));
        assertNotNull(collected.stage2);
        assertNotNull(collected.stage2.challenge);
        assertEquals(MatchSimulatorDebrief.ANCHOR_HALF_TIME, collected.stage2.challenge.anchor);
    }

    @Test
    public void difficulty_risesAfterStrongMatch_fallsAfterWeakOne_holdsWhenMixed() {
        GameLabEngine.Model model = pressNoCoverModel();
        OpponentProfile opp = highPress();

        // Strong: a qualified claim tied to the log, plus a stated test with a
        // concrete observable ("wrong if ... 3 times ... count the line breaks").
        MemoryStore strongStore = new MemoryStore();
        new MatchSimulatorDebrief(strongStore, new FakeChallenger()).runDebrief("test-strong",
                finalState(model, opp), stretches(model, opp, true),
                decisions("Our press suggests we forced turnovers in the attacking third; "
                        + "it could work if we keep cover. Wrong if they play through us "
                        + "3 times in the second half — count the line breaks."),
                "", System.currentTimeMillis() - 60_000L, null);
        PracticalPortfolio.RubricExercise strong = recordFor(strongStore, "match-sim-test-strong");
        assertNotNull(strong);
        assertTrue(strong.interpretation >= 7);
        assertTrue(strong.falsification >= 7);
        assertEquals(4, MatchSimulatorDebrief.readDifficulty(strongStore));

        // Weak: a bare claim with no test.
        MemoryStore weakStore = new MemoryStore();
        new MatchSimulatorDebrief(weakStore, new FakeChallenger()).runDebrief("test-weak",
                finalState(model, opp), stretches(model, opp, true),
                decisions("We were good and we will keep going."),
                "", System.currentTimeMillis() - 60_000L, null);
        PracticalPortfolio.RubricExercise weak = recordFor(weakStore, "match-sim-test-weak");
        assertNotNull(weak);
        assertTrue(weak.interpretation <= 3);
        assertTrue(weak.falsification <= 3);
        assertEquals(2, MatchSimulatorDebrief.readDifficulty(weakStore));

        // Mixed: a strong reading, no test stated — difficulty holds at 3.
        MemoryStore mixedStore = new MemoryStore();
        new MatchSimulatorDebrief(mixedStore, new FakeChallenger()).runDebrief("test-mixed",
                finalState(model, opp), stretches(model, opp, true),
                decisions("Our press suggests we controlled the attacking third."),
                "", System.currentTimeMillis() - 60_000L, null);
        PracticalPortfolio.RubricExercise mixed = recordFor(mixedStore, "match-sim-test-mixed");
        assertNotNull(mixed);
        assertTrue(mixed.interpretation >= 7);
        assertTrue(mixed.falsification <= 3);
        assertEquals(3, MatchSimulatorDebrief.readDifficulty(mixedStore));
    }

    @Test
    public void missingNote_recordedAsAbsent_challengeUnavailable() {
        MemoryStore store = new MemoryStore();
        FakeChallenger challenger = new FakeChallenger();
        GameLabEngine.Model model = pressNoCoverModel();
        OpponentProfile opp = highPress();
        Collected collected = new Collected();
        MatchSimulatorDebrief.Outcome outcome =
                new MatchSimulatorDebrief(store, challenger).runDebrief("test-absent",
                        finalState(model, opp), stretches(model, opp, false),
                        decisions(""), "", System.currentTimeMillis() - 60_000L, collected);

        assertFalse(outcome.defendedNotePresent);
        assertEquals("", outcome.defendedNote);
        assertEquals("", outcome.interpretation);
        assertEquals(1, challenger.requests);
        assertEquals("", challenger.answer);
        assertNotNull(collected.stage2);
        assertNull(collected.stage2.challenge);
        assertFalse(collected.stage2.challengeUnavailable.isEmpty());
        // The record still lands, with the no-test line scoring low — the absence is
        // recorded, never filled in with an invented note.
        PracticalPortfolio.RubricExercise record =
                recordFor(store, "match-sim-test-absent");
        assertNotNull(record);
        assertTrue(record.falsification <= 3);
        assertFalse(record.challengeUnavailable.isEmpty());
    }

    @Test
    public void standaloneSessionClose_storesNextFocusFromWeakestDomains() {
        MemoryStore store = new MemoryStore();
        GameLabEngine.Model model = pressNoCoverModel();
        OpponentProfile opp = highPress();
        long startedAt = System.currentTimeMillis() - 60_000L;
        new MatchSimulatorDebrief(store, new FakeChallenger()).runDebrief("test-focus",
                finalState(model, opp), stretches(model, opp, true),
                decisions("We will keep pressing high"), "",
                startedAt, null);
        SessionDebrief debrief = MatchSimulatorDebrief.closeStandaloneSession(store,
                "match-sim-test-focus-session", "match-sim-test-focus",
                startedAt, System.currentTimeMillis());
        assertNotNull(debrief);
        assertTrue(debrief.hasRubric());
        SessionDebrief.NextSessionFocus focus =
                MatchSimulatorDebrief.nextFocus(store);
        assertNotNull(focus);
        // Weakest first: falsification (2), then interpretation (3).
        assertTrue(focus.domains.contains("falsification"));
        assertEquals("falsification", focus.domains.get(0));
        assertFalse(focus.exerciseTypes.isEmpty());
    }

    @Test
    public void observation_namesLastGoalMinuteOnlyWhenAGoalWasScored() {
        List<SimEvent> withGoal = new ArrayList<>();
        withGoal.add(new SimEvent(61, SimEvent.TYPE_GOAL, "us",
                "Finished the cut-back", 80, 30));
        withGoal.add(new SimEvent(73, SimEvent.TYPE_TRIGGER, "us",
                "Won the second ball", 60, 30));
        String scored = MatchSimulatorDebrief.buildObservation(null, withGoal, 1.2, 0.8);
        assertTrue(scored.contains("Goals 1 for us, 0 against"));
        assertTrue(scored.contains("last goal minute 61"));
        assertFalse(scored.contains("last event minute"));

        List<SimEvent> noGoal = new ArrayList<>();
        noGoal.add(new SimEvent(73, SimEvent.TYPE_TRIGGER, "us",
                "Won the second ball", 60, 30));
        String goalless = MatchSimulatorDebrief.buildObservation(null, noGoal, 0.4, 0.3);
        assertTrue(goalless.contains("Goals 0 for us, 0 against"));
        assertFalse(goalless.contains("last goal minute"));
        assertTrue(goalless.contains("last event minute 73"));

        String empty = MatchSimulatorDebrief.buildObservation(
                null, new ArrayList<SimEvent>(), 0.0, 0.0);
        assertFalse(empty.contains("last goal minute"));
        assertFalse(empty.contains("last event minute"));
    }
}
