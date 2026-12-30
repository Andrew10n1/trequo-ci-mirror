package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Lane 6 deepening (lesson knowledge checks), feedback loop, 2026-12-03.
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
public class KnowledgeCheckFeedbackTest {

    /** In-memory store; the real rubric's score() is pure, the fake scorer records calls. */
    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static final class FakeDataChecker implements DataChecker {
        FeedbackDataCheck.Result toReturn;
        String lastInterpretation;

        @Override
        public FeedbackDataCheck.Result check(String interpretation, MatchDataSource source) {
            lastInterpretation = interpretation;
            return toReturn;
        }
    }

    private static final class FakeScorer implements RubricScorer {
        final FeedbackRubric real;
        FeedbackRubric.RubricResult lastResult;
        String lastExerciseId;
        String lastDomain;
        FeedbackDataCheck.Result lastCheck;
        int recordCalls;
        Challenger.Challenge lastChallenge;
        String lastUnavailable;
        int recordChallengeCalls;

        FakeScorer() {
            real = new FeedbackRubric(new MapStore());
        }

        @Override
        public FeedbackRubric.RubricResult score(String observation, String interpretation,
                                                 String falsification, String principle) {
            return real.score(observation, interpretation, falsification, principle);
        }

        @Override
        public void record(FeedbackRubric.RubricResult result, String exerciseId, String domain) {
            record(result, exerciseId, domain, null);
        }

        @Override
        public void record(FeedbackRubric.RubricResult result, String exerciseId, String domain,
                           FeedbackDataCheck.Result check) {
            lastResult = result;
            lastExerciseId = exerciseId;
            lastDomain = domain;
            lastCheck = check;
            recordCalls++;
        }

        @Override
        public void recordChallenge(String exerciseId, long at, Challenger.Challenge challenge,
                                    String unavailableReason) {
            lastChallenge = challenge;
            lastUnavailable = unavailableReason;
            recordChallengeCalls++;
        }
    }

    private static final class FakeSource implements MatchDataSource {
        public int totalEvents() { return 60; }
        public boolean steady() { return true; }
        public int countOf(String type, String team) { return 0; }
        public int zoneCount(String team, int zoneIndex) { return 0; }
        public int bandCount(int band, String team) { return 0; }
        public List<String> eventTypes() { return Collections.emptyList(); }
    }

    /** Fake CoachAsk: captures the question and drives the 3-arg callbacks per its script. */
    private static final class CapturingAsk implements CoachAsk {
        String question;
        String replyToSend;
        String errorToSend;

        @Override
        public void ask(String question, Consumer<String> reply) {
            this.question = question;
            if (replyToSend != null) reply.accept(replyToSend);
        }

        @Override
        public void ask(String question, Consumer<String> onReply, Consumer<String> onError) {
            this.question = question;
            if (errorToSend != null) onError.accept(errorToSend);
            else if (replyToSend != null) onReply.accept(replyToSend);
        }
    }

    private static final class RecordingListener implements KnowledgeCheckFeedback.Listener {
        KnowledgeCheckFeedback.Result result;
        int calls;

        @Override
        public void onFeedback(KnowledgeCheckFeedback.Result result) {
            this.result = result;
            calls++;
        }
    }

    private static FeedbackDataCheck.Result checkResult(FeedbackDataCheck.Verdict verdict) {
        return new FeedbackDataCheck.Result(verdict,
                Arrays.asList("You said presses are rare — the log shows 12 presses."),
                true, Arrays.asList("press"), 1, "us");
    }

    private KnowledgeCheckFeedback build(FakeDataChecker checker, FakeScorer scorer,
                                         CapturingAsk ask) {
        CoachKReasoningChallenge challenger = ask == null
                ? null : new CoachKReasoningChallenge(ask);
        return new KnowledgeCheckFeedback(checker, challenger, scorer, new FakeSource());
    }

    // ---- Wrong answer: mind-changer, next step goes back to the principle ----

    @Test
    public void wrongAnswerGetsMindChangerChallengeAndPrincipleNextStep() {
        FakeDataChecker checker = new FakeDataChecker();
        checker.toReturn = checkResult(FeedbackDataCheck.Verdict.SUPPORTS);
        FakeScorer scorer = new FakeScorer();
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "What would have to be true for you to drop this answer?";
        RecordingListener listener = new RecordingListener();
        build(checker, scorer, ask).run("l4-12", "q1",
                "When do we press the first line?",
                "Only when their keeper has the ball.",
                false,
                "Because the keeper is the slowest player.",
                "", "Our model: press the first line.",
                Arrays.asList("Earlier: press on every goal kick."),
                listener);
        assertEquals(1, listener.calls);
        KnowledgeCheckFeedback.Result result = listener.result;
        assertFalse(result.correct);
        assertEquals("l4-12", result.lessonId);
        assertEquals("q1", result.questionId);
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, result.verdict);
        assertNotNull(result.rubric);
        assertTrue(result.hasChallenge());
        assertEquals(ask.replyToSend, result.challenge.text);
        assertTrue(result.challenge.anchor.contains("knowledge-check:l4-12:q1"));
        assertTrue(ask.question.contains("evidence that would change the user's mind"));
        assertTrue(ask.question.contains("When do we press the first line?"));
        assertTrue(ask.question.contains("Earlier: press on every goal kick."));
        assertTrue(ask.question.contains("Our model: press the first line."));
        assertTrue(result.nextStep.contains("re-read the principle"));
        // Recorded under the lesson id, like any loop exercise.
        assertEquals(1, scorer.recordCalls);
        assertEquals("l4-12", scorer.lastExerciseId);
        assertEquals("knowledge-check", scorer.lastDomain);
        assertEquals(FeedbackDataCheck.Verdict.SUPPORTS, scorer.lastCheck.verdict);
        assertEquals(1, scorer.recordChallengeCalls);
        assertEquals(ask.replyToSend, scorer.lastChallenge.text);
    }

    // ---- Right answer, thin falsification: falsification challenge, "wrong if" next step ----

    @Test
    public void rightAnswerWithThinFalsificationGetsFalsificationChallenge() {
        FakeDataChecker checker = new FakeDataChecker();
        checker.toReturn = checkResult(FeedbackDataCheck.Verdict.SUPPORTS);
        FakeScorer scorer = new FakeScorer();
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "Name the minute that would prove this wrong.";
        RecordingListener listener = new RecordingListener();
        build(checker, scorer, ask).run("l4-12", "q2",
                "When do we press the first line?",
                "When their centre-backs split wide.",
                true,
                "Splitting wide slows their build-up, so the first line can jump.",
                "", "Our model: press the first line.",
                null, listener);
        assertEquals(1, listener.calls);
        assertTrue(listener.result.correct);
        assertTrue(ask.question.contains("falsification"));
        assertTrue(ask.question.contains("minute, a count, an event"));
        assertTrue(listener.result.nextStep.contains("observable that would show it wrong"));
        assertEquals("falsification", listener.result.weakestAxis);
    }

    // ---- Right answer, strong throughout: alternative challenge, move on ----

    @Test
    public void strongRightAnswerGetsAlternativeChallengeAndMovesOn() {
        FakeDataChecker checker = new FakeDataChecker();
        checker.toReturn = checkResult(FeedbackDataCheck.Verdict.SUPPORTS);
        FakeScorer scorer = new FakeScorer();
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "The alternative: they invite the press to play over it. What separates the two?";
        RecordingListener listener = new RecordingListener();
        build(checker, scorer, ask).run("l4-12", "q3",
                "When do we press the first line?",
                "When their centre-backs split wide in the 12th minute.",
                true,
                "Splitting wide suggests their build-up is slow, so the first line can jump.",
                "Wrong if we count fewer than 5 presses in their half in the first 15 minutes.",
                "Our model: press the first line, cover the lane behind.",
                null, listener);
        assertEquals(1, listener.calls);
        assertTrue(ask.question.contains("alternative interpretation"));
        assertTrue(listener.result.nextStep.contains("move on to the practice task"));
        assertTrue(listener.result.summaryLine().startsWith("Right"));
        assertTrue(listener.result.summaryLine().contains("rubric"));
    }

    // ---- Contradicted wrong answer: next step goes back to the log ----

    @Test
    public void contradictedWrongAnswerSendsTheLearnerBackToTheLog() {
        FakeDataChecker checker = new FakeDataChecker();
        checker.toReturn = checkResult(FeedbackDataCheck.Verdict.CONTRADICTS);
        FakeScorer scorer = new FakeScorer();
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "What would change your mind?";
        RecordingListener listener = new RecordingListener();
        build(checker, scorer, ask).run("l4-12", "q1",
                "How often did we press?",
                "We rarely pressed.",
                false, "We sat off all game.", "", "",
                null, listener);
        assertEquals(FeedbackDataCheck.Verdict.CONTRADICTS, listener.result.verdict);
        assertTrue(listener.result.nextStep.contains("the log disagrees"));
    }

    // ---- Fail-closed: 503 and null challenger still deliver, still record ----

    @Test
    public void proxy503StillDeliversResultWithPlainReasonAndRecordedRubric() {
        FakeDataChecker checker = new FakeDataChecker();
        checker.toReturn = checkResult(FeedbackDataCheck.Verdict.SUPPORTS);
        FakeScorer scorer = new FakeScorer();
        CapturingAsk ask = new CapturingAsk();
        ask.errorToSend = "Coach K request failed (HTTP 503). not_configured";
        RecordingListener listener = new RecordingListener();
        build(checker, scorer, ask).run("l4-12", "q1",
                "When do we press?", "When they split wide.", false,
                "Because it slows them.", "", "Press the first line.",
                null, listener);
        assertEquals(1, listener.calls);
        assertFalse(listener.result.hasChallenge());
        assertEquals("Coach K is unavailable right now", listener.result.challengeUnavailableReason);
        assertTrue(listener.result.unavailableNote().contains("still recorded"));
        assertTrue(listener.result.unavailableNote().contains("no challenge was invented"));
        assertEquals(1, scorer.recordCalls);
        assertEquals(1, scorer.recordChallengeCalls);
        assertEquals("Coach K is unavailable right now", scorer.lastUnavailable);
    }

    @Test
    public void nullChallengerStillDeliversResult() {
        FakeDataChecker checker = new FakeDataChecker();
        checker.toReturn = checkResult(FeedbackDataCheck.Verdict.INCONCLUSIVE);
        FakeScorer scorer = new FakeScorer();
        RecordingListener listener = new RecordingListener();
        build(checker, scorer, null).run("l4-12", "q1",
                "When do we press?", "When they split wide.", true,
                "It suggests their build-up is slow.", "", "",
                null, listener);
        assertEquals(1, listener.calls);
        assertFalse(listener.result.hasChallenge());
        assertEquals("Coach K is unavailable right now", listener.result.challengeUnavailableReason);
        assertEquals(1, scorer.recordCalls);
    }

    // ---- Next step and weakest axis ----

    @Test
    public void nextStepForCoversEveryBranch() {
        assertTrue(KnowledgeCheckFeedback.nextStepFor(false, "observation",
                FeedbackDataCheck.Verdict.CONTRADICTS).contains("log disagrees"));
        assertTrue(KnowledgeCheckFeedback.nextStepFor(false, "observation",
                FeedbackDataCheck.Verdict.SUPPORTS).contains("re-read the principle"));
        assertTrue(KnowledgeCheckFeedback.nextStepFor(true, "falsification",
                FeedbackDataCheck.Verdict.SUPPORTS).contains("observable that would show it wrong"));
        assertTrue(KnowledgeCheckFeedback.nextStepFor(true, "principle",
                FeedbackDataCheck.Verdict.SUPPORTS).contains("name the principle"));
        assertTrue(KnowledgeCheckFeedback.nextStepFor(true, "observation",
                FeedbackDataCheck.Verdict.SUPPORTS).contains("move on to the practice task"));
    }

    @Test
    public void weakestAxisPicksTheLowestFirstOnATie() {
        FeedbackRubric.RubricResult r = new FeedbackRubric.RubricResult(
                8, 8, 3, 8, "", "", "", "");
        assertEquals("falsification", KnowledgeCheckFeedback.weakestAxis(r));
        FeedbackRubric.RubricResult tied = new FeedbackRubric.RubricResult(
                5, 5, 5, 5, "", "", "", "");
        assertEquals("observation", KnowledgeCheckFeedback.weakestAxis(tied));
        assertEquals("", KnowledgeCheckFeedback.weakestAxis(null));
    }

    @Test
    public void nullListenerIsToleratedAndTheCheckIsStillRecorded() {
        FakeDataChecker checker = new FakeDataChecker();
        checker.toReturn = checkResult(FeedbackDataCheck.Verdict.SUPPORTS);
        FakeScorer scorer = new FakeScorer();
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "What would change your mind?";
        build(checker, scorer, ask).run("l4-12", "q1",
                "When do we press?", "When they split wide.", true,
                "It suggests their build-up is slow.", "", "",
                null, null);
        assertEquals(1, scorer.recordCalls);
    }
}
