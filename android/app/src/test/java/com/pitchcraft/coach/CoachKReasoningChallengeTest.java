package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Lane 6 deepening (Coach K reasoning challenges), feedback loop, 2026-12-03.
 * Plain JVM, no Android classes. Written, not run: no compile / test / device / CI is
 * possible in this environment.
 */
public class CoachKReasoningChallengeTest {

    private static final String ANSWER = "We should press high because their build-up is slow.";
    private static final String SCENARIO = "Scenario dt-07 — Press or drop.";
    private static final String PRINCIPLE = "Our model: press the first line, cover the lane behind.";

    /** Fake CoachAsk: captures the question and drives the 3-arg callbacks per its script. */
    private static final class CapturingAsk implements CoachAsk {
        String question;
        Consumer<String> onReply;
        Consumer<String> onError;
        int calls;
        String replyToSend;
        String errorToSend;
        RuntimeException throwOnAsk;

        @Override
        public void ask(String question, Consumer<String> reply) {
            calls++;
            this.question = question;
            if (replyToSend != null) reply.accept(replyToSend);
        }

        @Override
        public void ask(String question, Consumer<String> onReply, Consumer<String> onError) {
            calls++;
            this.question = question;
            this.onReply = onReply;
            this.onError = onError;
            if (throwOnAsk != null) throw throwOnAsk;
            if (errorToSend != null) onError.accept(errorToSend);
            else if (replyToSend != null) onReply.accept(replyToSend);
        }
    }

    private static final class RecordingCallback implements Challenger.Callback {
        Challenger.Challenge challenge;
        String unavailableReason;
        int challengeCalls;
        int unavailableCalls;

        @Override
        public void onChallenge(Challenger.Challenge challenge) {
            this.challenge = challenge;
            challengeCalls++;
        }

        @Override
        public void onUnavailable(String reason) {
            this.unavailableReason = reason;
            unavailableCalls++;
        }
    }

    private static String repeated(char c, int n) {
        StringBuilder b = new StringBuilder(n);
        for (int i = 0; i < n; i++) b.append(c);
        return b.toString();
    }

    // ---- Rich context ----

    @Test
    public void richContextEncodesScenarioAttemptsVerdictAndPrinciple() {
        List<String> attempts = Arrays.asList(
                "First try: drop into a mid-block.",
                "Second try: press high, their build-up is slow.");
        String encoded = CoachKReasoningChallenge.buildRichContext(
                SCENARIO, attempts, "CONTRADICTS", PRINCIPLE);
        assertTrue(encoded.contains("Scenario: " + SCENARIO));
        assertLabel(encoded, "First try: drop into a mid-block.");
        assertLabel(encoded, "Second try: press high");
        assertLabel(encoded, "Data verdict: CONTRADICTS");
        assertTrue(encoded.contains("Principle: " + PRINCIPLE));
    }

    @Test
    public void richContextMarksMissingFactsNotRecordedAndKeepsLastTwoAttempts() {
        List<String> attempts = Arrays.asList("old one", "middle one", "latest one");
        String encoded = CoachKReasoningChallenge.buildRichContext(
                "", attempts, "", null);
        assertLabel(encoded, "Scenario: not recorded");
        assertLabel(encoded, "Data verdict: not recorded");
        assertLabel(encoded, "Principle: not recorded");
        assertLabel(encoded, "middle one");
        assertLabel(encoded, "latest one");
        assertFalse(encoded.contains("old one"));
    }

    @Test
    public void richContextClipsLongAttempts() {
        String encoded = CoachKReasoningChallenge.buildRichContext(
                SCENARIO, Arrays.asList(repeated('a', 500)), "", "");
        assertLabel(encoded, "…");
        assertFalse(encoded.contains(repeated('a', 500)));
    }

    @Test
    public void richContextStaysWithinThePlainChallengerBudget() {
        List<String> attempts = Arrays.asList(repeated('a', 1000), repeated('b', 1000));
        String encoded = CoachKReasoningChallenge.buildRichContext(
                repeated('s', 1000), attempts, repeated('v', 500), repeated('p', 500));
        String ctx = CoachKChallenge.buildContext(encoded, null);
        assertTrue(ctx.length() <= CoachKChallenge.MAX_CONTEXT_CHARS);
    }

    // ---- Kind questions ----

    @Test
    public void falsificationQuestionAsksForTheObservableThatWouldShowItWrong() {
        String q = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.FALSIFICATION, ANSWER, "", SCENARIO, null);
        assertTrue(q.contains(ANSWER));
        assertLabel(q, "falsification");
        assertLabel(q, "minute, a count, an event");
        assertLabel(q, "single question that settles it");
        assertLabel(q, "under 120 words");
    }

    @Test
    public void alternativeQuestionAsksForTheUnconsideredReadingAndWhatSeparatesThem() {
        String q = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.ALTERNATIVE, ANSWER, "", SCENARIO, null);
        assertLabel(q, "alternative interpretation");
        assertLabel(q, "has not considered");
        assertLabel(q, "separate the two readings");
    }

    @Test
    public void mindChangerQuestionAsksForTheEvidenceThatWouldChangeTheMind() {
        String q = CoachKReasoningChallenge.buildQuestion(
                CoachKReasoningChallenge.Kind.MIND_CHANGER, ANSWER, "", SCENARIO, null);
        assertLabel(q, "evidence that would change the user's mind");
        assertLabel(q, "drop this reading");
    }

    @Test
    public void eachKindKeepsTheAnswerWholeAndFirst() {
        for (CoachKReasoningChallenge.Kind kind : CoachKReasoningChallenge.Kind.values()) {
            String q = CoachKReasoningChallenge.buildQuestion(kind, ANSWER, "", SCENARIO,
                    Arrays.asList("Duels won 60%."));
            assertTrue(q.contains(ANSWER));
            // buildContext labels the context block "Exercise: " (CoachKChallenge.java:111,
            // pinned by CoachKChallengeTest:115) — "Scenario:" never appears in a
            // buildQuestion result; the earlier literal was wrong, the behaviour is right.
            assertTrue(q.indexOf(ANSWER) < q.indexOf("Exercise:"));
            assertLabel(q, "Duels won 60%.");
        }
    }

    // ---- Kind selection ----

    @Test
    public void kindForWeakestAxisPressesOnThatAxis() {
        assertEquals(CoachKReasoningChallenge.Kind.FALSIFICATION,
                CoachKReasoningChallenge.kindForWeakestAxis("falsification"));
        assertEquals(CoachKReasoningChallenge.Kind.ALTERNATIVE,
                CoachKReasoningChallenge.kindForWeakestAxis("interpretation"));
        assertEquals(CoachKReasoningChallenge.Kind.MIND_CHANGER,
                CoachKReasoningChallenge.kindForWeakestAxis("observation"));
        assertEquals(CoachKReasoningChallenge.Kind.ALTERNATIVE,
                CoachKReasoningChallenge.kindForWeakestAxis("principle"));
        assertEquals(CoachKReasoningChallenge.Kind.ALTERNATIVE,
                CoachKReasoningChallenge.kindForWeakestAxis(null));
    }

    @Test
    public void kindForQuizOutcomeMapsWrongThinAndHeldAnswers() {
        assertEquals(CoachKReasoningChallenge.Kind.MIND_CHANGER,
                CoachKReasoningChallenge.kindForQuizOutcome(false, 9));
        assertEquals(CoachKReasoningChallenge.Kind.FALSIFICATION,
                CoachKReasoningChallenge.kindForQuizOutcome(true, 3));
        assertEquals(CoachKReasoningChallenge.Kind.ALTERNATIVE,
                CoachKReasoningChallenge.kindForQuizOutcome(true, 8));
    }

    // ---- Live path (fake CoachAsk) ----

    @Test
    public void requestKindSendsTheKindQuestionAndDeliversTheAnchoredChallenge() {
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "What would you need to see in the first 15 minutes to drop the press?";
        RecordingCallback cb = new RecordingCallback();
        CoachKReasoningChallenge challenger = new CoachKReasoningChallenge(ask);
        challenger.requestKind(CoachKReasoningChallenge.Kind.MIND_CHANGER, ANSWER,
                "rubric:falsification", SCENARIO, Arrays.asList("12 turnovers."), cb);
        assertEquals(1, ask.calls);
        assertLabel(ask.question, "evidence that would change the user's mind");
        assertTrue(ask.question.contains(ANSWER));
        assertLabel(ask.question, "12 turnovers.");
        assertEquals(1, cb.challengeCalls);
        assertEquals(ask.replyToSend, cb.challenge.text);
        assertEquals("rubric:falsification", cb.challenge.anchor);
    }

    @Test
    public void withKindFixesTheKindForThePlainRequestPath() {
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "Name the minute that would prove you wrong.";
        RecordingCallback cb = new RecordingCallback();
        new CoachKReasoningChallenge(ask)
                .withKind(CoachKReasoningChallenge.Kind.FALSIFICATION)
                .request(ANSWER, "", SCENARIO, null, cb);
        assertLabel(ask.question, "falsification");
        assertEquals(1, cb.challengeCalls);
    }

    @Test
    public void defaultKindIsTheAlternativeReading() {
        assertEquals(CoachKReasoningChallenge.Kind.ALTERNATIVE,
                new CoachKReasoningChallenge(new CapturingAsk()).kind());
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "Counter-reading: they invite the press. What settles it?";
        RecordingCallback cb = new RecordingCallback();
        new CoachKReasoningChallenge(ask).request(ANSWER, "", SCENARIO, null, cb);
        assertLabel(ask.question, "alternative interpretation");
    }

    @Test
    public void request503CallsOnUnavailableNeverOnChallenge() {
        CapturingAsk ask = new CapturingAsk();
        ask.errorToSend = "Coach K request failed (HTTP 503). not_configured";
        RecordingCallback cb = new RecordingCallback();
        new CoachKReasoningChallenge(ask).request(ANSWER, "", SCENARIO, null, cb);
        assertEquals(0, cb.challengeCalls);
        assertEquals(1, cb.unavailableCalls);
        assertEquals("Coach K is unavailable right now", cb.unavailableReason);
    }

    @Test
    public void emptyReplyAndThrowingAskCallOnUnavailable() {
        CapturingAsk empty = new CapturingAsk();
        empty.replyToSend = "   ";
        RecordingCallback cb1 = new RecordingCallback();
        new CoachKReasoningChallenge(empty).request(ANSWER, "", SCENARIO, null, cb1);
        assertEquals(0, cb1.challengeCalls);
        assertEquals(1, cb1.unavailableCalls);

        CapturingAsk throwing = new CapturingAsk();
        throwing.throwOnAsk = new RuntimeException("network down");
        RecordingCallback cb2 = new RecordingCallback();
        new CoachKReasoningChallenge(throwing).request(ANSWER, "", SCENARIO, null, cb2);
        assertEquals(0, cb2.challengeCalls);
        assertEquals(1, cb2.unavailableCalls);
    }

    @Test
    public void blankAnswerCallsOnUnavailableWithoutCallingCoachAsk() {
        CapturingAsk ask = new CapturingAsk();
        RecordingCallback cb = new RecordingCallback();
        new CoachKReasoningChallenge(ask).request("   ", "", SCENARIO, null, cb);
        assertEquals(0, ask.calls);
        assertEquals(0, cb.challengeCalls);
        assertEquals(1, cb.unavailableCalls);
    }

    @Test
    public void callbacksFireAtMostOnceEvenIfCoachAskCallsBoth() {
        CapturingAsk ask = new CapturingAsk(); // manual mode: both consumers left undriven
        RecordingCallback cb = new RecordingCallback();
        new CoachKReasoningChallenge(ask).request(ANSWER, "", SCENARIO, null, cb);
        ask.onReply.accept("What would change your mind?");
        ask.onError.accept("late 503");
        assertEquals(1, cb.challengeCalls);
        assertEquals(0, cb.unavailableCalls);
    }

    @Test
    public void unavailableNoteExplainsThatEverythingWasStillRecorded() {
        String note = CoachKReasoningChallenge.unavailableNote("Coach K is unavailable right now");
        assertTrue(note.startsWith("Coach K is unavailable right now"));
        assertLabel(note, "still recorded");
        assertLabel(note, "no challenge was invented");
        assertFalse(note.contains("503"));
        assertFalse(note.contains("not_configured"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void constructorRejectsNullCoachAsk() {
        new CoachKReasoningChallenge(null);
    }

    /** Label assertion with the missing text in the failure message. */
    private static void assertLabel(String text, String needle) {
        assertTrue("missing label: " + needle + " in: " + text,
                text != null && text.contains(needle));
    }
}
