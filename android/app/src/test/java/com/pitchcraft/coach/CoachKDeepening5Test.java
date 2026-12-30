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
 * Lane 6 deepening 5 (2026-12-04): the four deepest reasoning-challenge kinds, the
 * per-track weakest axis, and the self-contained fallback challenge on a 503.
 * Runs under Robolectric (org.json is the Android-framework copy here). Written, not run: no compile / test / device / CI is
 * possible in this environment.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CoachKDeepening5Test {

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

    /** Fake CoachAsk: records the question and fails it, as a proxy 503 would. */
    private static final class FailingCoach implements CoachAsk {
        final List<String> questions = new ArrayList<>();

        @Override
        public void ask(String question, java.util.function.Consumer<String> reply) {
            ask(question, reply, message -> reply.accept(""));
        }

        @Override
        public void ask(String question, java.util.function.Consumer<String> onReply,
                        java.util.function.Consumer<String> onError) {
            questions.add(question);
            onError.accept("tutor_not_configured");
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

    // ---- (a) The four deepest kinds ----

    @Test
    public void deepestKindsAskForWhatTheyName() {
        String steelman = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.STEELMAN_OPPONENT, "Our press is working.",
                "scenario:dt-1", "Scenario dt-1.", null);
        assertTrue(steelman.contains("steelman the opponent"));
        assertTrue(steelman.contains("Our press is working."));

        String first = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.EVIDENCE_FIRST, "Our press is working.",
                "scenario:dt-1", "Scenario dt-1.", null);
        assertTrue(first.contains("evidence first"));
        assertTrue(first.contains("no reading attached"));

        String replay = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.COUNTERFACTUAL_REPLAY, "Our press is working.",
                "scenario:dt-1", "Scenario dt-1.", null);
        assertTrue(replay.contains("counterfactual replay"));
        assertTrue(replay.contains("one fact changed"));

        String blind = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.BLIND_SPOT, "Our press is working.",
                "scenario:dt-1", "Scenario dt-1.", null);
        assertTrue(blind.contains("blind spot"));
        assertTrue(blind.contains("never checked"));
    }

    @Test
    public void deepSelectorChangesFormAtFourInARow() {
        assertEquals(CoachKReasoningChallenge.Kind.EVIDENCE_FIRST,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("observation", 4));
        assertEquals(CoachKReasoningChallenge.Kind.STEELMAN_OPPONENT,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("interpretation", 4));
        assertEquals(CoachKReasoningChallenge.Kind.COUNTERFACTUAL_REPLAY,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("falsification", 4));
        assertEquals(CoachKReasoningChallenge.Kind.BLIND_SPOT,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("principle", 5));
        assertEquals(CoachKReasoningChallenge.Kind.ALTERNATIVE,
                CoachKReasoningChallenge.kindForWeakestAxisDeep(null, 9));
    }

    @Test
    public void deepSelectorKeepsTheStreakThreeKinds() {
        // Deepening 4 pinned these; deepening 5 only adds the streak-4 tier above them.
        assertEquals(CoachKReasoningChallenge.Kind.EVIDENCE_GAP,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("observation", 3));
        assertEquals(CoachKReasoningChallenge.Kind.COUNTER_EXAMPLE,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("interpretation", 3));
        assertEquals(CoachKReasoningChallenge.Kind.COUNTER_EXAMPLE,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("falsification", 3));
        assertEquals(CoachKReasoningChallenge.Kind.TEACH_IT,
                CoachKReasoningChallenge.kindForWeakestAxisDeep("principle", 3));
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
    public void fourthConsecutiveWeakRunReplaysInsteadOfRepeating() {
        MemoryStore kv = new MemoryStore();
        CapturingCoach coach = new CapturingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), kv);
        assertNotNull(loop);
        Capture capture = new Capture();

        runFalsificationWeak(loop, coach, capture);
        runFalsificationWeak(loop, coach, capture);
        runFalsificationWeak(loop, coach, capture);
        assertEquals(3, coach.questions.size());
        assertTrue("third run still asks for the counter-example",
                coach.questions.get(2).contains("counter-example"));
        assertFalse(coach.questions.get(2).contains("counterfactual replay"));

        runFalsificationWeak(loop, coach, capture);
        assertEquals(4, coach.questions.size());
        assertEquals(4, WeakestAxisTracker.read(kv).streak);
        assertTrue("fourth run replays the moment with one fact changed",
                coach.questions.get(3).contains("counterfactual replay"));
        assertFalse("the replay is a different move from the counter-example",
                coach.questions.get(3).contains("counter-example"));
    }

    // ---- (c) Per-track weakest axis ----

    @Test
    public void perTrackHistoriesAreSeparate() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.recordForTrack(kv, "track-a", "falsification");
        WeakestAxisTracker.recordForTrack(kv, "track-a", "falsification");
        WeakestAxisTracker.recordForTrack(kv, "track-b", "observation");
        assertEquals(2, WeakestAxisTracker.readForTrack(kv, "track-a").streak);
        assertEquals("falsification", WeakestAxisTracker.readForTrack(kv, "track-a").steersAt());
        assertEquals(1, WeakestAxisTracker.readForTrack(kv, "track-b").streak);
        assertEquals("", WeakestAxisTracker.readForTrack(kv, "track-b").steersAt());
        assertEquals("no runs for an unknown track", 0,
                WeakestAxisTracker.readForTrack(kv, "track-c").runs);
        // The global history is untouched by per-track recording.
        assertEquals(0, WeakestAxisTracker.read(kv).runs);
    }

    @Test
    public void perTrackHistoryIsCappedAndBlankTracksIgnored() {
        MemoryStore kv = new MemoryStore();
        for (int i = 0; i < 12; i++) {
            WeakestAxisTracker.recordForTrack(kv, "track-a", "falsification");
        }
        assertEquals(10, WeakestAxisTracker.readForTrack(kv, "track-a").runs);
        WeakestAxisTracker.recordForTrack(kv, "", "falsification");
        WeakestAxisTracker.recordForTrack(kv, null, "falsification");
        WeakestAxisTracker.recordForTrack(kv, "track-a", "not-an-axis");
        assertEquals(10, WeakestAxisTracker.readForTrack(kv, "track-a").runs);
        assertEquals(0, WeakestAxisTracker.readForTrack(kv, "").runs);
        assertEquals(0, WeakestAxisTracker.readForTrack(null, "track-a").runs);
    }

    @Test
    public void readSteeringPrefersTheTrackThenFallsBackToGlobal() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.record(kv, "observation");
        WeakestAxisTracker.record(kv, "observation");
        WeakestAxisTracker.recordForTrack(kv, "track-a", "falsification");
        WeakestAxisTracker.recordForTrack(kv, "track-a", "falsification");
        assertEquals("the steering track wins when it steers",
                "falsification", WeakestAxisTracker.readSteering(kv, "track-a").steersAt());
        assertEquals("a track that does not steer falls back to the global picture",
                "observation", WeakestAxisTracker.readSteering(kv, "track-b").steersAt());
        assertEquals("a blank track is the global picture",
                "observation", WeakestAxisTracker.readSteering(kv, "").steersAt());
    }

    @Test
    public void rubricRecordFeedsTheTrackAsWellAsTheGlobalHistory() {
        MemoryStore kv = new MemoryStore();
        FeedbackRubric rubric = new FeedbackRubric(kv);
        FeedbackRubric.RubricResult lowFalsification =
                new FeedbackRubric.RubricResult(8, 4, 0, 4, "", "", "", "");
        rubric.record(lowFalsification, "ex-1", "decision", null, "track-1");
        assertEquals(1, rubric.weakestAxisSummary().runs);
        assertEquals(1, rubric.weakestAxisSummaryForTrack("track-1").runs);
        assertEquals("falsification",
                rubric.weakestAxisSummaryForTrack("track-1").lastAxis);
        assertEquals("another track sees nothing", 0,
                rubric.weakestAxisSummaryForTrack("track-2").runs);
        assertEquals("a blank track records globally only", 0,
                rubric.weakestAxisSummaryForTrack("").runs);
        rubric.record(lowFalsification, "ex-1", "decision", null, "track-1");
        assertEquals(2, rubric.weakestAxisSummaryForTrack("track-1").streak);
        assertEquals("falsification", rubric.weakestAxisSummaryForTrack("track-1").steersAt());
    }

    @Test
    public void loopSteeringReadsTheTrackFirst() {
        MemoryStore kv = new MemoryStore();
        // Global: falsification twice. Track "decision": falsification four times.
        WeakestAxisTracker.record(kv, "falsification");
        WeakestAxisTracker.record(kv, "falsification");
        for (int i = 0; i < 4; i++) {
            WeakestAxisTracker.recordForTrack(kv, "decision", "falsification");
        }
        CapturingCoach coach = new CapturingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), kv);
        assertNotNull(loop);
        Capture capture = new Capture();
        runFalsificationWeak(loop, coach, capture);
        assertEquals(1, coach.questions.size());
        // The track streak is now 5 (deepest tier); the global streak is 3 (deep tier).
        // The question proves the track was read first.
        assertTrue(coach.questions.get(0).contains("counterfactual replay"));
        assertFalse(coach.questions.get(0).contains("counter-example"));
    }

    @Test
    public void loopSteeringFallsBackToGlobalWhenTheTrackDoesNotSteer() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.record(kv, "falsification");
        WeakestAxisTracker.record(kv, "falsification");
        WeakestAxisTracker.recordForTrack(kv, "decision", "observation");
        CapturingCoach coach = new CapturingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), kv);
        assertNotNull(loop);
        Capture capture = new Capture();
        runFalsificationWeak(loop, coach, capture);
        assertEquals(1, coach.questions.size());
        assertTrue("global falsification streak steers when the track does not",
                coach.questions.get(0).contains("counter-example"));
        assertFalse(coach.questions.get(0).contains("counterfactual replay"));
    }

    @Test
    public void trackIdForLessonFindsTheLessonsTrack() throws Exception {
        JSONArray tracks = new JSONArray(
                "[{\"id\":\"pressing\",\"lessons\":[{\"id\":\"l1\"},{\"id\":\"l2\"}]},"
                        + "{\"id\":\"build-up\",\"lessons\":[{\"id\":\"l3\"}]}]");
        assertEquals("pressing", KnowledgeCheckFeedback.trackIdForLesson(tracks, "l2"));
        assertEquals("build-up", KnowledgeCheckFeedback.trackIdForLesson(tracks, "l3"));
        assertEquals("", KnowledgeCheckFeedback.trackIdForLesson(tracks, "l9"));
        assertEquals("", KnowledgeCheckFeedback.trackIdForLesson(null, "l1"));
        assertEquals("", KnowledgeCheckFeedback.trackIdForLesson(tracks, ""));
    }

    // ---- (e) Coach K 503: unavailable state plus a self-contained fallback ----

    @Test
    public void loopFallbackChallengeIsLabelledNotCoachK() {
        assertTrue(CoachKReasoningChallenge.fallbackChallenge(null)
                .contains("not a Coach K reply"));
        assertTrue(CoachKReasoningChallenge.fallbackChallenge(
                CoachKReasoningChallenge.Kind.STEELMAN_OPPONENT)
                .contains("strongest case against your own call"));
        assertTrue(CoachKReasoningChallenge.fallbackChallenge(
                CoachKReasoningChallenge.Kind.EVIDENCE_FIRST)
                .contains("logged facts first"));
        assertTrue(CoachKReasoningChallenge.fallbackChallenge(
                CoachKReasoningChallenge.Kind.COUNTERFACTUAL_REPLAY)
                .contains("one fact changed"));
        assertTrue(CoachKReasoningChallenge.fallbackChallenge(
                CoachKReasoningChallenge.Kind.BLIND_SPOT)
                .contains("never checked"));
    }

    @Test
    public void failingCoachStillDeliversUnavailablePlusFallback() {
        MemoryStore kv = new MemoryStore();
        FailingCoach coach = new FailingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), kv);
        assertNotNull(loop);
        Capture capture = new Capture();
        loop.run("decision:dt-1", "decision",
                "12 turnovers logged in the middle third, first at minute 63 after a tackle.",
                "This means our press is working.",
                "If we saw 5 turnovers in our own third at 70' I would be wrong.",
                "Press or drop.",
                "Scenario dt-1 — Press or drop.", capture);
        assertEquals(1, capture.stage2.size());
        FeedbackLoop.Result r = capture.stage2.get(0);
        assertFalse("no faked challenge", r.hasChallenge());
        assertEquals(CoachKChallenge.UNAVAILABLE, r.challengeUnavailableReason);
        assertTrue("the fallback is present", r.fallbackChallenge != null
                && !r.fallbackChallenge.isEmpty());
        assertTrue(r.fallbackChallenge.contains("not a Coach K reply"));
        assertTrue("first run asks the default alternative reading, as a fallback",
                r.fallbackChallenge.contains("strongest alternative reading"));
        assertTrue("the fallback is recorded in the JSON for the debrief",
                r.toJson().optString("fallbackChallenge", "").contains("not a Coach K reply"));
    }

    @Test
    public void answeringCoachCarriesNoFallback() {
        MemoryStore kv = new MemoryStore();
        CapturingCoach coach = new CapturingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), kv);
        assertNotNull(loop);
        Capture capture = new Capture();
        loop.run("decision:dt-1", "decision",
                "12 turnovers logged in the middle third, first at minute 63 after a tackle.",
                "This means our press is working.",
                "If we saw 5 turnovers in our own third at 70' I would be wrong.",
                "Press or drop.",
                "Scenario dt-1 — Press or drop.", capture);
        assertEquals(1, capture.stage2.size());
        FeedbackLoop.Result r = capture.stage2.get(0);
        assertTrue(r.hasChallenge());
        assertEquals("", r.fallbackChallenge);
        assertFalse(r.toJson().has("fallbackChallenge"));
    }

    @Test
    public void knowledgeCheckFailureStillDeliversUnavailablePlusFallback() {
        MemoryStore kv = new MemoryStore();
        FailingCoach coach = new FailingCoach();
        KnowledgeCheckFeedback check = KnowledgeCheckFeedback.withCoachAsk(
                coach, new JSONArray(), kv);
        assertNotNull(check);
        final List<KnowledgeCheckFeedback.Result> out = new ArrayList<>();
        check.run("l1-2", "q1", "What does the press win?",
                "12 turnovers in the middle third at minute 63", true,
                "This means our press is working.",
                "If we saw 5 turnovers in our own third I would be wrong.",
                "Our model is to press after losing the ball.",
                java.util.Collections.<String>emptyList(), out::add);
        assertEquals(1, out.size());
        KnowledgeCheckFeedback.Result r = out.get(0);
        assertFalse(r.hasChallenge());
        assertEquals(CoachKChallenge.UNAVAILABLE, r.challengeUnavailableReason);
        assertTrue(r.fallbackChallenge.contains("not a Coach K reply"));
        assertTrue(r.fallbackChallenge.contains("strongest alternative reading"));
    }
}
