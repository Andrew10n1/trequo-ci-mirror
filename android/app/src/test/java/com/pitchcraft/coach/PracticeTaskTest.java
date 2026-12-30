package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 2: practice tasks (2026-12-03). Runs under Robolectric (org.json is the Android-framework copy here).
 * Written, not run: no compile / test / device / CI is possible in this environment.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PracticeTaskTest {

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

    private static KnowledgeCheckFeedback.Result quizResult(boolean correct,
                                                            FeedbackDataCheck.Verdict verdict,
                                                            String weakestAxis) {
        return new KnowledgeCheckFeedback.Result("l1-2", "q1", correct, verdict, null, null, null,
                "Next: do the task.", weakestAxis);
    }

    @Test
    public void wrongAnswerIsDefendedNotReread() {
        PracticeTask t = PracticeTask.fromKnowledgeCheck(
                quizResult(false, FeedbackDataCheck.Verdict.SUPPORTS, "principle"));
        assertNotNull(t);
        assertEquals(PracticeTask.Kind.DEFEND_DECISION, t.kind);
        assertTrue(t.title.contains("l1-2"));
        assertTrue(t.instruction.contains("why the right answer is right"));
        assertTrue(t.instruction.contains("observable that would show it wrong"));
        assertTrue(t.check.contains("re-take is right"));
        assertEquals("quiz:l1-2:q1", t.sourceRef);
        assertFalse(t.done);
    }

    @Test
    public void contradictedWrongAnswerNamesTheLog() {
        PracticeTask t = PracticeTask.fromKnowledgeCheck(
                quizResult(false, FeedbackDataCheck.Verdict.CONTRADICTS, "interpretation"));
        assertTrue(t.instruction.contains("The log disagrees with your answer"));
    }

    @Test
    public void rightAnswerWithThinFalsificationGoesToAScenario() {
        PracticeTask t = PracticeTask.fromKnowledgeCheck(
                quizResult(true, FeedbackDataCheck.Verdict.SUPPORTS, "falsification"));
        assertEquals(PracticeTask.Kind.SOLVE_SCENARIO, t.kind);
        assertTrue(t.instruction.contains("Decision Trainer"));
        assertTrue(t.check.contains("Strong verdict"));
    }

    @Test
    public void rightAnswerWithThinPrincipleNamesIt() {
        PracticeTask t = PracticeTask.fromKnowledgeCheck(
                quizResult(true, FeedbackDataCheck.Verdict.SUPPORTS, "principle"));
        assertEquals(PracticeTask.Kind.DEFEND_DECISION, t.kind);
        assertTrue(t.title.contains("Name the principle"));
    }

    @Test
    public void rightAnswerWithThinObservationIsADrill() {
        PracticeTask t = PracticeTask.fromKnowledgeCheck(
                quizResult(true, FeedbackDataCheck.Verdict.SUPPORTS, "observation"));
        assertEquals(PracticeTask.Kind.RUN_DRILL, t.kind);
        assertTrue(t.instruction.contains("minute, the count"));
    }

    @Test
    public void taskRoundTripsThroughJson() throws Exception {
        PracticeTask t = PracticeTask.fromKnowledgeCheck(
                quizResult(false, FeedbackDataCheck.Verdict.SUPPORTS, "principle"));
        JSONObject json = t.toJson();
        PracticeTask back = PracticeTask.fromJson(json);
        assertNotNull(back);
        assertEquals(t.id, back.id);
        assertEquals(t.kind, back.kind);
        assertEquals(t.title, back.title);
        assertEquals(t.instruction, back.instruction);
        assertEquals(t.check, back.check);
        assertEquals(t.sourceRef, back.sourceRef);
        assertNull(PracticeTask.fromJson(new JSONObject("{\"id\":\"\",\"title\":\"\",\"instruction\":\"\",\"check\":\"\"}")));
        assertNull(PracticeTask.fromJson(null));
    }

    @Test
    public void debriefTaskNamesTheWeakestDomain() {
        PracticeTask t = PracticeTask.fromDebrief("falsification", "decision", "s-1");
        assertNotNull(t);
        assertEquals(PracticeTask.Kind.SOLVE_SCENARIO, t.kind);
        assertTrue(t.title.contains("falsification"));
        assertTrue(t.instruction.contains("Next session"));
        assertTrue(t.check.contains("Strong verdict"));
        assertEquals(PracticeTask.Kind.RUN_DRILL, PracticeTask.fromDebrief("observation", "decision", "s-1").kind);
        assertNull(PracticeTask.fromDebrief("", "decision", "s-1"));
        assertNull(PracticeTask.fromDebrief(null, "decision", "s-1"));
    }

    @Test
    public void scenarioTaskCarriesItsOwnCheck() {
        PracticeTask t = PracticeTask.fromScenario("sb:france-v-croatia-2018:shot-france-37",
                "Griezmann's 0.78 xG chance", "Say 0.78 xG from memory.");
        assertNotNull(t);
        assertEquals(PracticeTask.Kind.SOLVE_SCENARIO, t.kind);
        assertEquals("Say 0.78 xG from memory.", t.check);
        assertTrue(t.instruction.contains("sb:france-v-croatia-2018:shot-france-37"));
        assertNull(PracticeTask.fromScenario("", "title", "check"));
        assertNull(PracticeTask.fromScenario(null, "title", "check"));
    }

    @Test
    public void storeKeepsTasksOldestFirstAndNextUpIsTheOldestOpenOne() {
        MemoryStore kv = new MemoryStore();
        PracticeTaskStore store = new PracticeTaskStore(kv);
        assertNull(store.nextUp());
        PracticeTask first = PracticeTask.fromKnowledgeCheck(
                quizResult(false, FeedbackDataCheck.Verdict.SUPPORTS, "principle"));
        PracticeTask second = PracticeTask.fromDebrief("observation", "decision", "s-1");
        assertTrue(store.add(first));
        assertTrue(store.add(second));
        assertEquals(2, store.tasks().size());
        assertEquals(first.id, store.nextUp().id);
        assertTrue(store.markDone(first.id));
        assertEquals(second.id, store.nextUp().id);
        assertEquals(1, store.openTasks().size());
        assertFalse(store.markDone("no-such-task"));
        // The tasks survive a fresh store over the same key-value store.
        assertEquals(2, new PracticeTaskStore(kv).tasks().size());
    }

    @Test
    public void storeCapsAtFiftyAndDropsDoneFirst() {
        MemoryStore kv = new MemoryStore();
        PracticeTaskStore store = new PracticeTaskStore(kv);
        // Distinct ids by construction (timestamps can collide inside one millisecond).
        for (int i = 0; i < 51; i++) {
            store.add(new PracticeTask("pt:test:" + i, PracticeTask.Kind.RUN_DRILL,
                    "Task " + i, "Do task " + i + ".", "Task " + i + " is done.",
                    "test", "test", i, false));
        }
        assertEquals(50, store.tasks().size());
        // The oldest task was dropped (nothing was done, so oldest-first).
        assertEquals("pt:test:1", store.tasks().get(0).id);
        assertTrue(store.markDone("pt:test:1"));
        store.add(new PracticeTask("pt:test:extra", PracticeTask.Kind.RUN_DRILL,
                "Extra", "Do the extra task.", "The extra task is done.",
                "test", "test", 999, false));
        assertEquals(50, store.tasks().size());
        // The done task was dropped, not an open one.
        for (PracticeTask t : store.tasks()) assertFalse(t.done);
        assertEquals("pt:test:extra", store.tasks().get(store.tasks().size() - 1).id);
    }

    @Test
    public void storeWithNoBackingStoreLosesNothingLoudly() {
        PracticeTaskStore store = new PracticeTaskStore(null);
        assertTrue(store.tasks().isEmpty());
        assertNull(store.nextUp());
        assertFalse(store.add(PracticeTask.fromDebrief("observation", "decision", "s-1")));
        assertFalse(store.markDone("x"));
    }

    // ---- Deepening 3 (2026-12-03): a task must never point at a challenge that never arrives. ----

    /** A CoachAsk that records the question and lets the test answer it (or fail it). */
    private static final class RecordingCoach implements CoachAsk {
        java.util.function.Consumer<String> onReply;
        java.util.function.Consumer<String> onError;

        @Override
        public void ask(String question, java.util.function.Consumer<String> reply) {
            ask(question, reply, message -> reply.accept(""));
        }

        @Override
        public void ask(String question, java.util.function.Consumer<String> onReply,
                        java.util.function.Consumer<String> onError) {
            this.onReply = onReply;
            this.onError = onError;
        }
    }

    private static final class Capture implements FeedbackLoop.Listener {
        final java.util.List<FeedbackLoop.Result> stage2 = new java.util.ArrayList<>();

        @Override
        public void onDataAndRubric(FeedbackLoop.Result result) {
        }

        @Override
        public void onChallenge(FeedbackLoop.Result result) {
            stage2.add(result);
        }
    }

    /**
     * Runs the loop with texts engineered to land in the fallback branch (see
     * FeedbackRubric's deterministic scoring): a grounded observation (8), a
     * falsification with a concrete observable (9), and the two weak axes tied at
     * 4 (interpretation first) — so the task is "defend your reasoning", never a
     * scenario or a drill. The empty log keeps the verdict off CONTRADICTS.
     */
    private static FeedbackLoop.Result runFallback(boolean failCoach) {
        RecordingCoach coach = new RecordingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new org.json.JSONArray(), new MemoryStore());
        assertNotNull(loop);
        Capture capture = new Capture();
        loop.run("decision:dt-1", "decision",
                "12 turnovers logged in the middle third, first at minute 63 after a tackle.",
                "This means our press is working.",
                "If we saw 5 turnovers in our own third at 70' I would be wrong.",
                "Press or drop.",
                "Scenario dt-1 — Press or drop.", capture);
        assertEquals("stage 2 arrives only when the coach answers", 0, capture.stage2.size());
        if (failCoach) coach.onError.accept("tutor_not_configured");
        else coach.onReply.accept("What if the press, not the shape, explains it?");
        assertEquals(1, capture.stage2.size());
        return capture.stage2.get(0);
    }

    @Test
    public void unavailableLoopResultGetsAWrittenDefenceNotAChallenge() {
        FeedbackLoop.Result r = runFallback(true);
        assertFalse(r.hasChallenge());
        assertNotNull(r.challengeUnavailableReason);
        PracticeTask t = PracticeTask.fromLoopResult(r);
        assertNotNull(t);
        assertEquals(PracticeTask.Kind.DEFEND_DECISION, t.kind);
        assertTrue(t.instruction.contains("in writing"));
        assertFalse("the task must never point at a challenge that never arrives",
                t.instruction.contains("Coach K challenge"));
        assertTrue(t.check.contains("wrong if"));
    }

    @Test
    public void availableLoopResultKeepsTheChallengeInTheTask() {
        FeedbackLoop.Result r = runFallback(false);
        assertTrue(r.hasChallenge());
        PracticeTask t = PracticeTask.fromLoopResult(r);
        assertNotNull(t);
        assertTrue(t.instruction.contains("Coach K challenge"));
        assertTrue(t.check.contains("challenge is answered"));
    }

    @Test
    public void knowledgeCheckPrincipleTaskWithoutChallengeIsWritten() {
        PracticeTask t = PracticeTask.fromKnowledgeCheck(
                quizResult(true, FeedbackDataCheck.Verdict.SUPPORTS, "principle"));
        assertNotNull(t);
        assertEquals(PracticeTask.Kind.DEFEND_DECISION, t.kind);
        assertTrue(t.instruction.contains("in writing"));
        assertFalse("no challenge exists, so the task must not name one",
                t.instruction.contains("Coach K challenge"));
        assertTrue(t.check.contains("wrong if"));
    }

    @Test
    public void knowledgeCheckPrincipleTaskWithChallengeNamesIt() {
        KnowledgeCheckFeedback.Result r = new KnowledgeCheckFeedback.Result(
                "l1-2", "q1", true, FeedbackDataCheck.Verdict.SUPPORTS, null,
                new Challenger.Challenge("What would change your mind?", "knowledge-check:l1-2:q1"),
                null, "Next: do the task.", "principle");
        PracticeTask t = PracticeTask.fromKnowledgeCheck(r);
        assertNotNull(t);
        assertTrue(t.instruction.contains("Coach K challenge"));
        assertTrue(t.check.contains("challenge is answered"));
    }
}
