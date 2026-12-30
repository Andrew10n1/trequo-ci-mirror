package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 2: the feedback loop is built with the reasoning challenger
 * (2026-12-03). Runs under Robolectric (org.json is the Android-framework copy here). Written, not run: no compile / test /
 * device / CI is possible in this environment.
 *
 * The wiring under test is one line in {@link FeedbackLoop#withCoachAsk}: the loop
 * must challenge the reasoning (falsification / alternative / mind-changer), not the
 * answer alone. The test reads the question the loop actually sends to Coach K.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedbackLoopReasoningTest {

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

    /** A CoachAsk that records the question and lets the test answer it (or fail it). */
    private static final class RecordingCoach implements CoachAsk {
        String question;
        Consumer<String> onReply;
        Consumer<String> onError;

        @Override
        public void ask(String question, Consumer<String> reply) {
            ask(question, reply, message -> reply.accept(""));
        }

        @Override
        public void ask(String question, Consumer<String> onReply, Consumer<String> onError) {
            this.question = question;
            this.onReply = onReply;
            this.onError = onError;
        }
    }

    private static final class Capture implements FeedbackLoop.Listener {
        final List<FeedbackLoop.Result> stage1 = new ArrayList<>();
        final List<FeedbackLoop.Result> stage2 = new ArrayList<>();

        @Override
        public void onDataAndRubric(FeedbackLoop.Result result) {
            stage1.add(result);
        }

        @Override
        public void onChallenge(FeedbackLoop.Result result) {
            stage2.add(result);
        }
    }

    @Test
    public void withCoachAskChallengesTheReasoningNotJustTheAnswer() {
        RecordingCoach coach = new RecordingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), new MemoryStore());
        assertNotNull(loop);
        Capture capture = new Capture();
        loop.run("decision:dt-1", "decision", "Press high",
                "Our turnovers are in the middle third.", "If we saw turnovers in our own third I would be wrong.",
                "Press or drop.", "Scenario dt-1 — Press or drop.", capture);
        assertEquals(1, capture.stage1.size());
        assertNotNull(coach.question);
        // The default kind is the alternative reading: the strongest alternative
        // interpretation of the same events, and the evidence that separates the two.
        assertTrue(coach.question.contains("strongest alternative interpretation"));
        assertTrue(coach.question.contains("Our turnovers are in the middle third."));
        // The answer travels verbatim and first, after the instruction.
        assertTrue(coach.question.indexOf("Our turnovers are in the middle third.")
                > coach.question.indexOf("Challenge the reasoning"));
        coach.onReply.accept("What if the press, not the shape, explains it? Check the next log.");
        assertEquals(1, capture.stage2.size());
        assertTrue(capture.stage2.get(0).hasChallenge());
        assertEquals("What if the press, not the shape, explains it? Check the next log.",
                capture.stage2.get(0).challenge.text);
    }

    @Test
    public void coachFailureStillDeliversStageOneAndStatesUnavailable() {
        RecordingCoach coach = new RecordingCoach();
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(coach, new JSONArray(), new MemoryStore());
        assertNotNull(loop);
        Capture capture = new Capture();
        loop.run("decision:dt-1", "decision", "Press high",
                "Our turnovers are in the middle third.", "", "Press or drop.",
                "Scenario dt-1 — Press or drop.", capture);
        assertEquals(1, capture.stage1.size());
        assertNotNull(coach.question);
        coach.onError.accept("tutor_not_configured");
        assertEquals(1, capture.stage2.size());
        assertFalse(capture.stage2.get(0).hasChallenge());
        assertEquals(CoachKChallenge.UNAVAILABLE, capture.stage2.get(0).challengeUnavailableReason);
    }

    @Test
    public void nullCoachYieldsAnUnavailableChallengeNeverACrash() {
        FeedbackLoop loop = FeedbackLoop.withCoachAsk(null, new JSONArray(), new MemoryStore());
        assertNotNull(loop);
        Capture capture = new Capture();
        loop.run("decision:dt-1", "decision", "Press high",
                "Our turnovers are in the middle third.", "", "Press or drop.",
                "Scenario dt-1 — Press or drop.", capture);
        assertEquals(1, capture.stage1.size());
        assertEquals(1, capture.stage2.size());
        assertFalse(capture.stage2.get(0).hasChallenge());
    }
}
