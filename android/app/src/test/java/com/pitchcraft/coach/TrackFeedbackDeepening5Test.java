package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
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
 * Lane 6 deepening 5 (2026-12-04): the track task, the unscored-debrief task,
 * and the debrief lines quoting the rubric descriptors — plus the wiring proof
 * that the existing Lane F {@link TrackFeedback} model (not a new class: the
 * model and {@link TrackFeedbackView} already exist on this branch) feeds the
 * track task. Runs under Robolectric (org.json is the Android-framework copy here): {@link TrackFeedback#build} reads
 * stored evidence through {@link ProfileEvidence} (pure logic) only. Written,
 * not run: no compile / test / device / CI is possible in this environment.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackFeedbackDeepening5Test {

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

    private static JSONObject track() throws Exception {
        return new JSONObject("{\"id\":\"t1\",\"num\":1,\"name\":\"Test Track\",\"stage\":\"Foundation\","
                + "\"lessons\":[{\"id\":\"l1\",\"name\":\"First\"},{\"id\":\"l2\",\"name\":\"Second\"},"
                + "{\"id\":\"l3\",\"name\":\"Third\"},{\"id\":\"l4\",\"name\":\"Fourth\"}]}");
    }

    /** Same shape as the existing TrackFeedbackTest.scoredStore: l1 passing, l2 weak on observation. */
    private static MemoryStore scoredStore() {
        MemoryStore store = new MemoryStore();
        store.put("mastery.l1", "2");
        store.put("mastery.l2", "1");
        store.put("mastery.l3", "0");
        store.put("mastery.l4", "0");
        store.put("quiz.l1", "4/5");
        store.put("quiz.l2", "3/5");
        store.put("practice.submissions.l1",
                "[{\"module\":\"board\",\"passed\":true,\"assessedAt\":100,"
                        + "\"rubric\":{\"application\":8,\"specificity\":7,\"evidence\":8,\"reflection\":7}}]");
        store.put("practice.submissions.l2",
                "[{\"module\":\"board\",\"passed\":false,\"assessedAt\":200,"
                        + "\"rubric\":{\"application\":6,\"specificity\":5,\"evidence\":4,\"reflection\":6}}]");
        return store;
    }

    private static void putSubmission(MemoryStore kv, String lessonId,
                                      int evidence, int application, int reflection,
                                      int specificity) throws Exception {
        JSONArray attempts = new JSONArray(kv.get("practice.submissions." + lessonId, "[]"));
        JSONObject rubric = new JSONObject();
        rubric.put("evidence", evidence);
        rubric.put("application", application);
        rubric.put("reflection", reflection);
        rubric.put("specificity", specificity);
        JSONObject submission = new JSONObject();
        submission.put("module", "decision");
        submission.put("rubric", rubric);
        attempts.put(submission);
        kv.put("practice.submissions." + lessonId, attempts.toString());
    }

    // ---- The existing model feeds the track task (LearnHub wiring) ----

    @Test
    public void existingModelWeakestAxisFeedsTheTrackTask() throws Exception {
        TrackFeedback.Model model = TrackFeedback.build(track(), scoredStore());
        assertTrue(model.hasEvidence);
        assertNotNull(model.weakest);
        assertEquals("observation", model.weakest.key);
        assertEquals(6.0, model.weakest.mean, 0.001);
        assertTrue(model.summaryLine.contains("Weakest: Observation 6/10"));

        PracticeTask task = PracticeTask.fromTrack("t1", model.weakest.key, 0);
        assertNotNull("the model's weakest axis must produce a task", task);
        assertEquals(PracticeTask.Kind.RUN_DRILL, task.kind);
        assertTrue(task.check.contains("5 logged events"));
        assertFalse("the task never names a challenge that may never arrive",
                task.instruction.contains("Coach K challenge"));
    }

    @Test
    public void existingModelWithNoEvidenceIsHonestAndStillYieldsAFirstRunTask() throws Exception {
        TrackFeedback.Model model = TrackFeedback.build(track(), new MemoryStore());
        assertFalse(model.hasEvidence);
        assertNull(model.weakest);
        assertTrue(model.summaryLine.contains("No rubric scores yet"));

        PracticeTask task = PracticeTask.fromTrack("t1",
                model.weakest == null ? "" : model.weakest.key, 0);
        assertNotNull("no evidence still ends with a task, never a dead end", task);
        assertEquals(PracticeTask.Kind.RUN_DRILL, task.kind);
        assertTrue(task.instruction.contains("take the next lesson quiz"));
    }

    @Test
    public void existingModelSkipsAnOutOfRangeScorePerKeyNotPerSubmission() throws Exception {
        MemoryStore kv = new MemoryStore();
        // One submission whose falsification score is out of range (99): that key is
        // skipped, the in-range keys still count — nothing is zero-filled or repaired.
        putSubmission(kv, "l1", 8, 4, 99, 4);
        TrackFeedback.Model model = TrackFeedback.build(track(), kv);
        assertTrue(model.hasEvidence);
        assertEquals(1, model.withRubric);
        TrackFeedback.Dimension falsification = null;
        TrackFeedback.Dimension observation = null;
        for (TrackFeedback.Dimension d : model.dimensions) {
            if ("falsification".equals(d.key)) falsification = d;
            if ("observation".equals(d.key)) observation = d;
        }
        assertNotNull(falsification);
        assertFalse("the out-of-range score leaves no falsification evidence",
                falsification.hasEvidence);
        assertNotNull(observation);
        assertEquals(8.0, observation.mean, 0.001);
        // Interpretation mean 4 (shortfall 3) beats principle mean 4 (shortfall 2).
        assertEquals("interpretation", model.weakest.key);
    }

    @Test
    public void existingModelSkipsARubriclessSubmission() throws Exception {
        MemoryStore kv = new MemoryStore();
        JSONArray attempts = new JSONArray();
        attempts.put(new JSONObject().put("module", "decision"));
        kv.put("practice.submissions.l1", attempts.toString());
        TrackFeedback.Model model = TrackFeedback.build(track(), kv);
        assertFalse("a submission with no rubric is no evidence", model.hasEvidence);
        assertNull(model.weakest);
    }

    // ---- PracticeTask.fromTrack ----

    @Test
    public void trackTaskWithNoRunsIsAFirstRunTaskNotADeadEnd() {
        PracticeTask t = PracticeTask.fromTrack("pressing", "", 0);
        assertNotNull(t);
        assertEquals(PracticeTask.Kind.RUN_DRILL, t.kind);
        assertTrue(t.instruction.contains("take the next lesson quiz"));
        assertFalse("never points at a challenge that may never arrive",
                t.instruction.contains("Coach K challenge"));
        assertTrue(t.check.contains("wrong if"));
        assertNull(PracticeTask.fromTrack("", "falsification", 0));
        assertNull(PracticeTask.fromTrack(null, "falsification", 0));
    }

    @Test
    public void trackTaskForOneWeakAxisIsTheSingleRunJob() {
        PracticeTask fals = PracticeTask.fromTrack("pressing", "falsification", 1);
        assertNotNull(fals);
        assertEquals(PracticeTask.Kind.SOLVE_SCENARIO, fals.kind);
        assertTrue(fals.instruction.contains("StatsBomb scenario"));
        PracticeTask obs = PracticeTask.fromTrack("pressing", "observation", 1);
        assertEquals(PracticeTask.Kind.RUN_DRILL, obs.kind);
        assertTrue(obs.check.contains("5 logged events"));
        assertNull(PracticeTask.fromTrack("pressing", "not-an-axis", 1));
    }

    @Test
    public void trackTaskEscalatesOnARepeatedWeakAxis() {
        PracticeTask taught = PracticeTask.fromTrack("pressing", "principle", 2);
        assertNotNull(taught);
        assertEquals(PracticeTask.Kind.TEACH_BACK, taught.kind);
        assertTrue(taught.instruction.contains("harder this time"));
        PracticeTask compared = PracticeTask.fromTrack("pressing", "interpretation", 3);
        assertEquals(PracticeTask.Kind.COMPARE_TWO, compared.kind);
    }

    // ---- PracticeTask.fromUnscoredDebrief + SessionDebrief fallback ----

    @Test
    public void unscoredDebriefTaskIsWrittenAndSelfContained() {
        PracticeTask t = PracticeTask.fromUnscoredDebrief("s-9");
        assertNotNull(t);
        assertEquals(PracticeTask.Kind.DEFEND_DECISION, t.kind);
        assertTrue(t.instruction.contains("no rubric scores"));
        assertTrue(t.instruction.contains("s-9"));
        assertFalse(t.instruction.contains("Coach K challenge"));
        assertTrue(t.check.contains("wrong if"));
        assertNull(PracticeTask.fromUnscoredDebrief(""));
        assertNull(PracticeTask.fromUnscoredDebrief(null));
    }

    @Test
    public void debriefWithExercisesButNoScoresStillEndsWithATask() {
        List<SessionDebrief.LoopResult> results = Arrays.asList(
                SessionDebrief.LoopResult.unscored("ex-1", "decision", "unavailable", "", true),
                SessionDebrief.LoopResult.unscored("ex-2", "decision", "unavailable", "", true));
        SessionDebrief d = SessionDebrief.build("s-9", results, null, 1000L);
        assertEquals(2, d.exercises);
        assertNotNull("the debrief still ends with a task", d.focus.practiceTask);
        assertEquals(PracticeTask.Kind.DEFEND_DECISION, d.focus.practiceTask.kind);
        List<String> lines = d.focus.lines(d);
        assertTrue(lines.get(lines.size() - 1).startsWith("Practice task: "));
    }

    @Test
    public void emptySessionStillHasNoTask() {
        SessionDebrief d = SessionDebrief.build("s-0",
                Collections.<SessionDebrief.LoopResult>emptyList(), null, 1000L);
        assertEquals(0, d.exercises);
        assertTrue(d.focus.isEmpty());
        assertNull(d.focus.practiceTask);
    }

    @Test
    public void debriefFocusLinesQuoteWhatTheScoreMeans() {
        List<SessionDebrief.LoopResult> results = Arrays.asList(
                new SessionDebrief.LoopResult("ex-1", "decision", 7, 7, 3, 5,
                        "confirmed", "", false),
                new SessionDebrief.LoopResult("ex-2", "decision", 7, 7, 3, 5,
                        "confirmed", "", false));
        SessionDebrief d = SessionDebrief.build("s-1", results, null, 1000L);
        assertEquals("falsification", d.focus.domains.get(0));
        List<String> lines = d.focus.lines(d);
        assertEquals("the domain line itself is unchanged",
                "Test · 3/10 · Test the claim next", lines.get(0));
        boolean quoted = false;
        for (String line : lines) {
            if (line.startsWith("Test 3/10 means: ")) {
                quoted = true;
                assertTrue("the quoted descriptor says what a 3 on falsification means",
                        line.contains("no observable"));
            }
        }
        assertTrue("a descriptor line follows the domain line", quoted);
        assertTrue(lines.get(lines.size() - 1).startsWith("Practice task: "));
    }
}
