package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 4: the deeper reasoning-challenge kinds and the weakest-axis steering
 * (2026-12-04). Runs under Robolectric (org.json is the Android-framework copy here). Written, not run: no compile / test /
 * device / CI is possible in this environment.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachKDeepChallengeTest {

    private static final class MemoryStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();

        @Override
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }

        @Override
        public void put(String key, String value) {
            map.put(key, value);
        }
    }

    /** Fake CoachAsk: records the question and answers it at once. */
    private static final class CapturingCoach implements CoachAsk {
        final List<String> questions = new ArrayList<>();

        @Override
        public void ask(String question, java.util.function.Consumer<String> reply) {
            ask(question, reply, message -> reply.accept(""));
        }

        @Override
        public void ask(String question, java.util.function.Consumer<String> onReply,
                        java.util.function.Consumer<String> onError) {
            questions.add(question);
            onReply.accept("What if the press, not the shape, explains it?");
        }
    }

    private static final class Capture implements FeedbackLoop.Listener {
        final List<FeedbackLoop.Result> stage2 = new ArrayList<>();

        @Override
        public void onDataAndRubric(FeedbackLoop.Result result) {
        }

        @Override
        public void onChallenge(FeedbackLoop.Result result) {
            stage2.add(result);
        }
    }

    @Test
    public void deepKindsAskForWhatTheyName() {
        String gap = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.EVIDENCE_GAP, "Our press is working.",
                "scenario:dt-1", "Scenario dt-1.", null);
        assertTrue(gap.contains("missing evidence"));
        assertTrue(gap.contains("Our press is working."));

        String counter = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.COUNTER_EXAMPLE, "Our press is working.",
                "scenario:dt-1", "Scenario dt-1.", null);
        assertTrue(counter.contains("counter-example"));

        String teach = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.TEACH_IT, "Our press is working.",
                "scenario:dt-1", "Scenario dt-1.", null);
        assertTrue(teach.contains("30-second"));
    }

    @Test
    public void deepSelectorFallsBackOnASingleWeakRun() {
        assertEquals(CoachKReasoningChallenge.Kind.FALSIFICATION,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("falsification", 1));
        assertEquals(CoachKReasoningChallenge.Kind.MIND_CHANGER,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("observation", 0));
        assertEquals(CoachKReasoningChallenge.Kind.ALTERNATIVE,
                CoachKReasoningChallenge.kindForWeakestAxisDeep(null, 5));
    }

    @Test
    public void deepSelectorGoesDeeperOnARepeatWeakness() {
        assertEquals(CoachKReasoningChallenge.Kind.EVIDENCE_GAP,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("observation", 2));
        assertEquals(CoachKReasoningChallenge.Kind.COUNTER_EXAMPLE,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("interpretation", 2));
        assertEquals(CoachKReasoningChallenge.Kind.COUNTER_EXAMPLE,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("falsification", 3));
        assertEquals(CoachKReasoningChallenge.Kind.TEACH_IT,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("principle", 2));
    }

    /**
     * Texts engineered against FeedbackRubric's deterministic scoring (see the deepening-3
     * note in PracticeTaskTest): a grounded observation (8), an untied interpretation (4),
     * an empty falsification (0 — the weakest axis), a bare principle (4). The empty log
     * keeps the verdict off CONTRADICTS.
     */
    private static void runFalsificationWeak(FeedbackLoop loop, CapturingCoach coach, Capture capture) {
        loop.run("decision:dt-1", "decision",
                "12 turnovers logged in the middle third, first at minute 63 after a tackle.",
                "This means our press is working.",
                "",
                "Press or drop.",
                "Scenario dt-1 — Press or drop.", capture);
    }

    @Test
    public void secondConsecutiveWeakRunSteersTheChallengeDeeper() {
        MemoryStore kv = new MemoryStore();
        CapturingCoach coach = new CapturingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), kv);
        assertNotNull(loop);
        Capture capture = new Capture();

        runFalsificationWeak(loop, coach, capture);
        assertEquals(1, capture.stage2.size());
        assertEquals(1, coach.questions.size());
        assertTrue("a single weak run keeps the default alternative reading",
                coach.questions.get(0).contains("strongest alternative interpretation"));
        assertFalse(coach.questions.get(0).contains("counter-example"));
        // The first run already recorded falsification as weakest.
        assertEquals("falsification", WeakestAxisTracker.read(kv).lastAxis);

        runFalsificationWeak(loop, coach, capture);
        assertEquals(2, capture.stage2.size());
        assertEquals(2, coach.questions.size());
        assertEquals("falsification", WeakestAxisTracker.read(kv).steersAt());
        assertTrue("the second consecutive weak run asks for the counter-example",
                coach.questions.get(1).contains("counter-example"));
    }

    @Test
    public void aDifferentWeakAxisStopsTheSteering() {
        MemoryStore kv = new MemoryStore();
        CapturingCoach coach = new CapturingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), kv);
        assertNotNull(loop);
        Capture capture = new Capture();

        runFalsificationWeak(loop, coach, capture);
        runFalsificationWeak(loop, coach, capture);
        assertEquals("falsification", WeakestAxisTracker.read(kv).steersAt());

        // Third run: falsification is strong (9), observation is empty (0) — the weakest
        // axis changes, so the streak breaks and the challenge goes back to the default.
        loop.run("decision:dt-1", "decision",
                "",
                "This means our press is working.",
                "If we saw 5 turnovers in our own third at 70' I would be wrong.",
                "Press or drop.",
                "Scenario dt-1 — Press or drop.", capture);
        assertEquals(3, coach.questions.size());
        assertEquals("", WeakestAxisTracker.read(kv).steersAt());
        assertTrue(coach.questions.get(2).contains("strongest alternative interpretation"));
        assertFalse(coach.questions.get(2).contains("counter-example"));
    }

    @Test
    public void knowledgeCheckSteersOnARepeatedWeakPrinciple() {
        MemoryStore kv = new MemoryStore();
        CapturingCoach coach = new CapturingCoach();
        KnowledgeCheckFeedback check = KnowledgeCheckFeedback.withCoachAsk(
                coach, new JSONArray(), kv);
        assertNotNull(check);
        // Two recorded runs with principle weakest, before the check runs.
        WeakestAxisTracker.record(kv, "principle");
        WeakestAxisTracker.record(kv, "principle");

        final List<KnowledgeCheckFeedback.Result> out = new ArrayList<>();
        // Right answer; observation grounded (8), interpretation untied (4), falsification
        // concrete (9), principle empty (0 — weakest again, third in a row).
        check.run("l1-2", "q1", "What does the press win?",
                "12 turnovers in the middle third at minute 63", true,
                "This means our press is working.",
                "If we saw 5 turnovers in our own third I would be wrong.",
                "",
                java.util.Collections.<String>emptyList(), out::add);
        assertEquals(1, out.size());
        assertEquals(1, coach.questions.size());
        assertTrue("the repeated weak principle asks the learner to teach it back",
                coach.questions.get(0).contains("30-second"));
    }
}
