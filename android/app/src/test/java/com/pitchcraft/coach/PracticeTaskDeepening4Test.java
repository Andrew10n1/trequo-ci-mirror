package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 4: the new practice-task kinds and the weakest-axis steering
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
public class PracticeTaskDeepening4Test {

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

    /** Fake CoachAsk: answers the challenge at once. */
    private static final class AnsweringCoach implements CoachAsk {
        @Override
        public void ask(String question, java.util.function.Consumer<String> reply) {
            ask(question, reply, message -> reply.accept(""));
        }

        @Override
        public void ask(String question, java.util.function.Consumer<String> onReply,
                        java.util.function.Consumer<String> onError) {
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

    private static WeakestAxisTracker.Summary summaryWithStreak(MemoryStore kv, String axis, int n) {
        for (int i = 0; i < n; i++) WeakestAxisTracker.record(kv, axis);
        return WeakestAxisTracker.read(kv);
    }

    @Test
    public void newKindsSurviveTheJsonRoundTrip() throws Exception {
        for (PracticeTask.Kind kind : new PracticeTask.Kind[]{
                PracticeTask.Kind.WATCH_AND_LOG, PracticeTask.Kind.TEACH_BACK,
                PracticeTask.Kind.FIND_COUNTER_EXAMPLE, PracticeTask.Kind.COMPARE_TWO}) {
            PracticeTask t = new PracticeTask("pt:test:" + kind, kind, "Title " + kind,
                    "Do the " + kind + " job.", "The " + kind + " job is done.",
                    "test", "test", 1L, false);
            PracticeTask back = PracticeTask.fromJson(t.toJson());
            assertNotNull(back);
            assertEquals(kind, back.kind);
            assertEquals(t.title, back.title);
        }
    }

    @Test
    public void unknownKindStillFallsBackToARunDrill() throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", "pt:test:old");
        o.put("kind", "SOME_FUTURE_KIND");
        o.put("title", "Old task");
        o.put("instruction", "Do the old job.");
        o.put("check", "The old job is done.");
        assertEquals(PracticeTask.Kind.RUN_DRILL, PracticeTask.fromJson(o).kind);
    }

    /**
     * Runs the real loop twice with texts engineered so one axis is weakest (see
     * CoachKDeepChallengeTest for the scoring notes), and returns both stage-2 results
     * plus the store, so the test can ask for the task after run 1 (no streak) and
     * after run 2 (streak of 2).
     */
    private static final class TwoRuns {
        final MemoryStore kv = new MemoryStore();
        final FeedbackLoop.Result first;
        final FeedbackLoop.Result second;
        /** The tracker snapshot right after run 1 (streak 1 — no steering yet). */
        final WeakestAxisTracker.Summary summaryAfterFirst;
        /** The tracker snapshot right after run 2 (streak 2 — steering applies). */
        final WeakestAxisTracker.Summary summaryAfterSecond;

        TwoRuns(String observation, String interpretation, String falsification, String principle) {
            FeedbackLoop loop = FeedbackLoop.withCoachAsk(new AnsweringCoach(), new JSONArray(), kv);
            assertNotNull(loop);
            Capture capture = new Capture();
            loop.run("decision:dt-1", "decision", observation, interpretation,
                    falsification, principle, "Scenario dt-1 — Press or drop.", capture);
            summaryAfterFirst = WeakestAxisTracker.read(kv);
            loop.run("decision:dt-1", "decision", observation, interpretation,
                    falsification, principle, "Scenario dt-1 — Press or drop.", capture);
            summaryAfterSecond = WeakestAxisTracker.read(kv);
            first = capture.stage2.get(0);
            second = capture.stage2.get(1);
        }
    }

    private static final String GROUNDED_OBS =
            "12 turnovers logged in the middle third, first at minute 63 after a tackle.";
    private static final String UNTIED_INTER = "This means our press is working.";
    private static final String CONCRETE_FALS =
            "If we saw 5 turnovers in our own third at 70' I would be wrong.";
    private static final String BARE_PRINCIPLE = "Press or drop.";

    @Test
    public void repeatedWeakFalsificationEarnsTheCounterExample() {
        TwoRuns runs = new TwoRuns(GROUNDED_OBS, UNTIED_INTER, "", BARE_PRINCIPLE);
        // Run 1: no streak yet — the single-run job, a scenario.
        PracticeTask first = PracticeTask.fromLoopResult(runs.first, runs.summaryAfterFirst);
        assertEquals("", runs.summaryAfterFirst.steersAt());
        assertEquals(PracticeTask.Kind.SOLVE_SCENARIO, first.kind);
        // Run 2: falsification weakest twice running — find the counter-example.
        assertEquals("falsification", runs.summaryAfterSecond.steersAt());
        PracticeTask second = PracticeTask.fromLoopResult(runs.second, runs.summaryAfterSecond);
        assertEquals(PracticeTask.Kind.FIND_COUNTER_EXAMPLE, second.kind);
        assertTrue(second.instruction.contains("search the log"));
        assertTrue(second.check.contains("counter-example"));
    }

    @Test
    public void repeatedWeakObservationEarnsWatchAndLog() {
        TwoRuns runs = new TwoRuns("", UNTIED_INTER, CONCRETE_FALS, BARE_PRINCIPLE);
        PracticeTask second = PracticeTask.fromLoopResult(runs.second, runs.summaryAfterSecond);
        assertEquals(PracticeTask.Kind.WATCH_AND_LOG, second.kind);
        assertTrue(second.instruction.contains("log the 3 events around it"));
        assertTrue(second.check.contains("3 logged events around the minute"));
    }

    @Test
    public void repeatedWeakInterpretationEarnsTheComparison() {
        TwoRuns runs = new TwoRuns(GROUNDED_OBS, "", CONCRETE_FALS, BARE_PRINCIPLE);
        PracticeTask second = PracticeTask.fromLoopResult(runs.second, runs.summaryAfterSecond);
        assertEquals(PracticeTask.Kind.COMPARE_TWO, second.kind);
        assertTrue(second.check.contains("one cue that separates the two readings"));
    }

    @Test
    public void repeatedWeakPrincipleEarnsTeachBack() {
        TwoRuns runs = new TwoRuns(GROUNDED_OBS, UNTIED_INTER, CONCRETE_FALS, "");
        PracticeTask second = PracticeTask.fromLoopResult(runs.second, runs.summaryAfterSecond);
        assertEquals(PracticeTask.Kind.TEACH_BACK, second.kind);
        assertTrue(second.instruction.contains("30-second instruction"));
        assertTrue(second.check.contains("fits in 30 seconds"));
    }

    @Test
    public void noSummaryMeansTheOldSingleRunTask() {
        TwoRuns runs = new TwoRuns(GROUNDED_OBS, UNTIED_INTER, "", BARE_PRINCIPLE);
        PracticeTask t = PracticeTask.fromLoopResult(runs.second, null);
        assertEquals(PracticeTask.Kind.SOLVE_SCENARIO, t.kind);
    }

    @Test
    public void knowledgeCheckSteersOnlyWhenTheAnswerWasRight() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.Summary streak =
                summaryWithStreak(kv, "principle", 2);
        KnowledgeCheckFeedback.Result right = new KnowledgeCheckFeedback.Result(
                "l1-2", "q1", true, FeedbackDataCheck.Verdict.SUPPORTS, null, null, null,
                "Next: do the task.", "principle");
        PracticeTask taught = PracticeTask.fromKnowledgeCheck(right, streak);
        assertEquals(PracticeTask.Kind.TEACH_BACK, taught.kind);

        KnowledgeCheckFeedback.Result wrong = new KnowledgeCheckFeedback.Result(
                "l1-2", "q1", false, FeedbackDataCheck.Verdict.CONTRADICTS, null, null, null,
                "Next: do the task.", "principle");
        PracticeTask defended = PracticeTask.fromKnowledgeCheck(wrong, streak);
        assertEquals(PracticeTask.Kind.DEFEND_DECISION, defended.kind);
        assertTrue("a contradicted wrong answer is defended first, never steered",
                defended.instruction.contains("The log disagrees with your answer"));
    }

    @Test
    public void debriefRepeatsEscalateAndSinglesDoNot() {
        PracticeTask single = PracticeTask.fromDebrief("falsification", "decision", "s-1", 1);
        PracticeTask old = PracticeTask.fromDebrief("falsification", "decision", "s-1");
        assertEquals(old.kind, single.kind);
        assertEquals(PracticeTask.Kind.SOLVE_SCENARIO, single.kind);
        assertEquals(old.check, single.check);

        PracticeTask repeated = PracticeTask.fromDebrief("falsification", "decision", "s-1", 2);
        assertEquals(PracticeTask.Kind.FIND_COUNTER_EXAMPLE, repeated.kind);
        assertTrue(repeated.title.contains("falsification"));
        assertTrue(repeated.instruction.contains("Next session"));
        assertTrue(repeated.instruction.contains("weakest again"));
        assertTrue(repeated.check.contains("counter-example"));

        assertEquals(PracticeTask.Kind.WATCH_AND_LOG,
                PracticeTask.fromDebrief("observation", "decision", "s-1", 2).kind);
        assertEquals(PracticeTask.Kind.COMPARE_TWO,
                PracticeTask.fromDebrief("interpretation", "decision", "s-1", 2).kind);
        assertEquals(PracticeTask.Kind.TEACH_BACK,
                PracticeTask.fromDebrief("principle", "decision", "s-1", 2).kind);
        assertNull(PracticeTask.fromDebrief("", "decision", "s-1", 2));
    }
}
