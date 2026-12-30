package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Lane B (Coach K challenges), feedback loop, 2026-12-03. Plain JVM, no Android classes.
 * Written, not run: no compile / test / device / CI is possible in this environment.
 */
public class CoachKChallengeTest {

    private static final String ANSWER = "We should press high because their build-up is slow.";
    private static final String EXERCISE =
            "Scenario dt-07 — Press or drop. Interpretation: their centre-backs split wide. "
                    + "Alternative: drop into a mid-block. What would disprove it: quick vertical "
                    + "passes beating the first line.";
    private static final String ANCHOR = "pitch-zone:left-half-space";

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
            // Both null: manual mode — the test drives the captured consumers itself.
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

    private static List<String> longDataLines(int count, int each) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < count; i++) lines.add("line-" + i + " " + repeated('d', each));
        return lines;
    }

    // ---- Context building ----

    @Test
    public void buildsRequestContainingAnswerAnchorContextAndDataLines() {
        List<String> data = Arrays.asList("Duels won 60% in our half.", "12 turnovers, 9 in midfield.");
        String question = CoachKChallenge.buildQuestion(ANSWER, ANCHOR, EXERCISE, data);
        assertTrue(question.contains(ANSWER));
        assertTrue(question.contains(ANCHOR));
        assertTrue(question.contains("Scenario dt-07"));
        assertTrue(question.contains("Alternative: drop into a mid-block"));
        assertTrue(question.contains("What would disprove it"));
        assertTrue(question.contains("Duels won 60% in our half."));
        assertTrue(question.contains("12 turnovers, 9 in midfield."));
    }

    @Test
    public void promptAsksForOneCounterArgumentAndTheSettlingQuestionOnly() {
        String question = CoachKChallenge.buildQuestion(ANSWER, ANCHOR, EXERCISE, null);
        assertTrue(question.contains("one counter-argument"));
        assertTrue(question.contains("single question that settles it"));
        assertTrue(question.contains("under 120 words"));
        assertTrue(question.contains("No preamble, no chat."));
    }

    @Test
    public void buildContextStaysWithinBudgetAndMarksMissingFacts() {
        List<String> data = longDataLines(40, 100);
        String ctx = CoachKChallenge.buildContext(repeated('x', 3000), data);
        assertTrue(ctx.length() <= CoachKChallenge.MAX_CONTEXT_CHARS);
        assertTrue(ctx.contains("not recorded") || ctx.contains("Exercise:"));
        assertTrue(CoachKChallenge.buildContext("", null).contains("not recorded"));
        assertTrue(CoachKChallenge.buildContext(null, null).contains("not recorded"));
    }

    @Test
    public void truncationDropsDataLinesBeforeExerciseContext() {
        // Just over budget: the exercise must survive whole, the tail data lines must go.
        List<String> data = longDataLines(10, 200);
        String ctx = CoachKChallenge.buildContext(EXERCISE, data);
        assertTrue(ctx.length() <= CoachKChallenge.MAX_CONTEXT_CHARS);
        assertTrue(ctx.contains(EXERCISE));
        assertTrue(ctx.contains("line-0"));
        assertFalse(ctx.contains("line-9"));
    }

    @Test
    public void truncationKeepsTheAnswerWhole() {
        List<String> data = longDataLines(40, 200);
        String question = CoachKChallenge.buildQuestion(ANSWER, ANCHOR, EXERCISE, data);
        assertTrue(question.contains(ANSWER));
        String ctx = CoachKChallenge.buildContext(EXERCISE, data);
        assertTrue(ctx.length() <= CoachKChallenge.MAX_CONTEXT_CHARS);
    }

    @Test
    public void hugeExerciseContextIsClippedButAnswerSurvives() {
        String huge = repeated('e', 3000);
        String question = CoachKChallenge.buildQuestion(ANSWER, ANCHOR, huge, null);
        assertTrue(question.contains(ANSWER));
        assertTrue(CoachKChallenge.buildContext(huge, null).length()
                <= CoachKChallenge.MAX_CONTEXT_CHARS);
        assertTrue(CoachKChallenge.buildContext(huge, null).contains("…"));
    }

    // ---- Live path (fake CoachAsk) ----

    @Test
    public void requestDeliversAnchoredChallengeThroughCoachAsk() {
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "Counter: their keeper goes long over the press. What do you do when the first line is beaten?";
        RecordingCallback cb = new RecordingCallback();
        new CoachKChallenge(ask).request(ANSWER, ANCHOR, EXERCISE,
                Arrays.asList("Duels won 60%."), cb);
        assertEquals(1, ask.calls);
        assertTrue(ask.question.contains(ANSWER));
        assertTrue(ask.question.contains(ANCHOR));
        assertTrue(ask.question.contains("Duels won 60%."));
        assertEquals(1, cb.challengeCalls);
        assertEquals(0, cb.unavailableCalls);
        assertEquals(ask.replyToSend, cb.challenge.text);
        assertEquals(ANCHOR, cb.challenge.anchor);
        assertTrue(cb.challenge.isAnchored());
    }

    @Test
    public void fourArgumentRequestDeliversUndockedChallenge() {
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "Counter: they play through. What settles it?";
        RecordingCallback cb = new RecordingCallback();
        new CoachKChallenge(ask).request(ANSWER, EXERCISE, null, cb);
        assertEquals(1, cb.challengeCalls);
        assertEquals("", cb.challenge.anchor);
        assertFalse(cb.challenge.isAnchored());
    }

    @Test
    public void request503NotConfiguredCallsOnUnavailableNeverOnChallenge() {
        CapturingAsk ask = new CapturingAsk();
        ask.errorToSend = "Coach K request failed (HTTP 503). not_configured";
        RecordingCallback cb = new RecordingCallback();
        new CoachKChallenge(ask).request(ANSWER, ANCHOR, EXERCISE, null, cb);
        assertEquals(0, cb.challengeCalls);
        assertEquals(1, cb.unavailableCalls);
        assertEquals("Coach K is unavailable right now", cb.unavailableReason);
    }

    @Test
    public void request401And429CallOnUnavailable() {
        for (String error : Arrays.asList(
                "Coach K rejected the access token (HTTP 401).",
                "Too many Coach K requests. Wait a minute and try again.")) {
            CapturingAsk ask = new CapturingAsk();
            ask.errorToSend = error;
            RecordingCallback cb = new RecordingCallback();
            new CoachKChallenge(ask).request(ANSWER, ANCHOR, EXERCISE, null, cb);
            assertEquals(0, cb.challengeCalls);
            assertEquals(1, cb.unavailableCalls);
            assertEquals("Coach K is unavailable right now", cb.unavailableReason);
        }
    }

    @Test
    public void emptyReplyCallsOnUnavailable() {
        for (String reply : Arrays.asList("", "   ")) {
            CapturingAsk ask = new CapturingAsk();
            ask.replyToSend = reply;
            RecordingCallback cb = new RecordingCallback();
            new CoachKChallenge(ask).request(ANSWER, ANCHOR, EXERCISE, null, cb);
            assertEquals(0, cb.challengeCalls);
            assertEquals(1, cb.unavailableCalls);
        }
    }

    @Test
    public void coachAskThrowingCallsOnUnavailableWithoutCrashing() {
        CapturingAsk ask = new CapturingAsk();
        ask.throwOnAsk = new RuntimeException("network down");
        RecordingCallback cb = new RecordingCallback();
        new CoachKChallenge(ask).request(ANSWER, ANCHOR, EXERCISE, null, cb);
        assertEquals(0, cb.challengeCalls);
        assertEquals(1, cb.unavailableCalls);
        assertEquals("Coach K is unavailable right now", cb.unavailableReason);
    }

    @Test
    public void blankAnswerCallsOnUnavailableWithoutCallingCoachAsk() {
        for (String answer : Arrays.asList("", "   ", null)) {
            CapturingAsk ask = new CapturingAsk();
            RecordingCallback cb = new RecordingCallback();
            new CoachKChallenge(ask).request(answer, ANCHOR, EXERCISE, null, cb);
            assertEquals(0, ask.calls);
            assertEquals(0, cb.challengeCalls);
            assertEquals(1, cb.unavailableCalls);
        }
    }

    @Test
    public void nullAnchorContextAndDataLinesAreTolerated() {
        CapturingAsk ask = new CapturingAsk();
        ask.replyToSend = "Counter: they go long. What settles it?";
        RecordingCallback cb = new RecordingCallback();
        new CoachKChallenge(ask).request(ANSWER, null, null, null, cb);
        assertEquals(1, ask.calls);
        assertTrue(ask.question.contains(ANSWER));
        assertTrue(ask.question.contains("not recorded"));
        assertEquals(1, cb.challengeCalls);
        assertEquals("", cb.challenge.anchor);
    }

    @Test
    public void callbacksFireAtMostOnceEvenIfCoachAskCallsBoth() {
        CapturingAsk ask = new CapturingAsk(); // manual mode: both consumers left undriven
        RecordingCallback cb = new RecordingCallback();
        new CoachKChallenge(ask).request(ANSWER, ANCHOR, EXERCISE, null, cb);
        ask.onReply.accept("Counter: they go long. What settles it?");
        ask.onError.accept("late 503");
        assertEquals(1, cb.challengeCalls);
        assertEquals(0, cb.unavailableCalls);
    }

    @Test(expected = IllegalArgumentException.class)
    public void constructorRejectsNullCoachAsk() {
        new CoachKChallenge(null);
    }
}
