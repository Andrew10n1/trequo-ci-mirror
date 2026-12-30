package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coach K challenges for the feedback loop (Lane B, 2026-12-03).
 *
 * <p>Fixes the challenger path's missing context. Today MainActivity.coachAsk()
 * (MainActivity.java:427-453 at main HEAD e6a9a5b3) calls
 * {@code CoachApi.ask(endpoint, token, "challenger", "", question)} — the system-message
 * context argument is the empty string — and the two call sites
 * (DecisionTrainerScreen.java:273, MatchReviewScreen.java:348) send only a one-line summary
 * ({@code DecisionEngine.coachSummary} / {@code MatchReviewEngine.coachSummary}) as the user
 * message. So the model argues against a bare summary with no exercise context and no recorded
 * data. This class sends the learner's actual answer plus the exercise context (scenario id and
 * label, interpretation / alternative / what would disprove it, where present) plus the data
 * summary lines, through the same {@link CoachAsk} hook — no second HTTP client, no change to
 * api/tutor.js.
 *
 * <p>Mode: "challenger" is sent through {@link CoachAsk#askThread} (C-14,
 * solve-partials 2026-12-22) and also prefixed in the question for legacy
 * hooks. The proxy's challenger prompt
 * (api/tutor.js: "Argue against the user's tactical conclusion. Give the strongest
 * counter-argument, the evidence that would disprove their read, and the alternative
 * interpretation they have not considered. End with the question that settles it.") does the
 * arguing; this class only supplies the facts and asks for it short.
 *
 * <p>Delivery is a compact anchored card, not a chat: {@link Challenger.Challenge} carries the
 * reply text (one counter-argument + the settling question) and the anchor it is bound to, so
 * the surface lane docks it beside the visual it disputes (pitch zone, rubric axis, data line —
 * see CONTRACT.md). No conversation thread is opened and no follow-up is offered as chat; a
 * retry re-issues the same anchored request.
 *
 * <p>Budget: the proxy slices a system message to 2000 chars (api/tutor.js:215) and
 * {@link CoachApi} prepends ~297 chars of guard text before the context, so the context block
 * built here is capped at {@link #MAX_CONTEXT_CHARS} = 1500 — the same cap
 * {@link CoachContextBuilder} uses for the same reason. Truncation drops data lines first
 * (from the end), then the exercise context; the learner's answer is never truncated and is
 * placed first in the question, so even a proxy-side slice of the user message (4000 chars,
 * api/tutor.js:218) keeps the answer.
 *
 * <p>Fail-closed: any failure — 503 not_configured / tutor_not_configured, 401, 429, network
 * failure, empty reply, any exception from the proxy or from the CoachAsk — calls
 * onUnavailable with the plain reason {@link #UNAVAILABLE}. Nothing is synthesised locally
 * and no generic text is ever presented as a challenge to the specific claim. The 3-argument
 * {@link CoachAsk} form is used so failures arrive on onError, distinct from a reply; the
 * supplied CoachAsk must override it (MainActivity does). A legacy CoachAsk that folds
 * failures into the reply text cannot be told apart from a real reply — do not pass one.
 *
 * <p>Pure Java, no Android classes; callbacks run on whatever thread the CoachAsk uses
 * (the UI thread via MainActivity). Implemented, not compiled or run.
 */
final class CoachKChallenge implements Challenger {

    /** Mode the supplied CoachAsk must already use (fixed in MainActivity.coachAsk()). */
    static final String MODE = "challenger";

    /** Plain reason handed to onUnavailable. It never carries provider or error details. */
    static final String UNAVAILABLE = "Coach K is unavailable right now";

    static final String NOT_RECORDED = "not recorded";

    /**
     * Cap on the built context block (exercise context + data lines). 1500 leaves room for
     * CoachApi's ~297-char guard prefix inside the proxy's 2000-char system-message slice.
     */
    static final int MAX_CONTEXT_CHARS = 1500;

    private final CoachAsk coachAsk;

    CoachKChallenge(CoachAsk coachAsk) {
        if (coachAsk == null) throw new IllegalArgumentException("CoachAsk must not be null.");
        this.coachAsk = coachAsk;
    }

    /**
     * The context block: exercise context plus data lines, labelled, missing facts marked
     * "not recorded" so the model has nothing to fill in. Never longer than
     * {@link #MAX_CONTEXT_CHARS}. Data lines are dropped from the end first; only when none
     * are left is the exercise context clipped (with a "…" mark, as CoachContextBuilder does).
     * The learner's answer is not part of this block and is never touched by it.
     */
    static String buildContext(String exerciseContext, List<String> dataLines) {
        String exercise = exerciseContext == null ? "" : exerciseContext.trim();
        List<String> lines = new ArrayList<>();
        if (dataLines != null) {
            for (String line : dataLines) {
                if (line != null && !line.trim().isEmpty()) lines.add(line.trim());
            }
        }
        while (true) {
            String built = assembleContext(exercise, lines);
            if (built.length() <= MAX_CONTEXT_CHARS) return built;
            if (!lines.isEmpty()) {
                lines.remove(lines.size() - 1);
                continue;
            }
            String head = "Exercise: ";
            String tail = "\nRecorded data: " + NOT_RECORDED;
            int room = MAX_CONTEXT_CHARS - head.length() - tail.length() - 1; // 1 for "…"
            if (room < 0) room = 0;
            return head + exercise.substring(0, Math.min(exercise.length(), room)) + "…" + tail;
        }
    }

    private static String assembleContext(String exercise, List<String> lines) {
        StringBuilder out = new StringBuilder();
        out.append("Exercise: ").append(exercise.isEmpty() ? NOT_RECORDED : exercise);
        if (lines.isEmpty()) {
            out.append("\nRecorded data: ").append(NOT_RECORDED);
        } else {
            out.append("\nRecorded data:");
            for (String line : lines) out.append("\n- ").append(line);
        }
        return out.toString();
    }

    /**
     * The full question sent through {@link CoachAsk}: a brevity instruction (one
     * counter-argument, then the single question that settles it, under 120 words — the
     * challenger mode already ends with the settling question), the anchor the claim sits at,
     * the learner's answer verbatim and first, then the context block. Pure builder, no
     * validation: {@link #request} rejects a blank answer before building. The answer is
     * never truncated; only the context block is budgeted.
     */
    /** Modes the question builder accepts (audit C-14: mode is explicit, not implied). */
    static final java.util.Set<String> KNOWN_MODES = new java.util.HashSet<>(
            java.util.Arrays.asList("challenger", "tutor", "viva"));

    /**
     * Mode-explicit form (audit C-14). The CoachAsk interface still carries
     * no mode parameter, so the mode travels in the question prefix the
     * worker already parses; unknown modes fall back to challenger rather
     * than inventing a worker mode. Golden questions:
     * content/coachk-golden-questions.json (not yet run on device/worker).
     */
    static String buildQuestion(String mode, String answer, String anchor,
            String exerciseContext, List<String> dataLines) {
        String safeMode = KNOWN_MODES.contains(mode) ? mode : MODE;
        return buildQuestionWithMode(safeMode, answer, anchor, exerciseContext, dataLines);
    }

    static String buildQuestion(String answer, String anchor,
            String exerciseContext, List<String> dataLines) {
        return buildQuestionWithMode(MODE, answer, anchor, exerciseContext, dataLines);
    }

    private static String buildQuestionWithMode(String mode, String answer, String anchor,
            String exerciseContext, List<String> dataLines) {
        String text = answer == null ? "" : answer;
        String at = anchor == null || anchor.trim().isEmpty()
                ? "the exercise as a whole" : anchor.trim();
        return "[mode=" + mode + "] Challenge this conclusion about " + at
                + ". Give one counter-argument, then the single question that settles it. "
                + "Cite the lesson claim or recorded data you rely on; if you cannot cite "
                + "one, say so instead of inventing a source. Keep it short (under 120 words). "
                + "No preamble, no chat.\n\n" + text + "\n\n"
                + buildContext(exerciseContext, dataLines);
    }

    /** Four-argument form: undocked challenge, delivered beside the exercise as a whole. */
    static String buildQuestion(String answer, String exerciseContext, List<String> dataLines) {
        return buildQuestion(answer, "", exerciseContext, dataLines);
    }

    @Override
    public void request(String answer, String exerciseContext, List<String> dataLines, Callback cb) {
        request(answer, "", exerciseContext, dataLines, cb);
    }

    @Override
    public void request(String answer, String anchor, String exerciseContext,
            List<String> dataLines, Callback cb) {
        if (cb == null) return;
        String text = answer == null ? "" : answer.trim();
        if (text.isEmpty()) {
            // Nothing to challenge. Unavailable, not a faked challenge and not a crash.
            cb.onUnavailable(UNAVAILABLE);
            return;
        }
        final String dock = anchor == null ? "" : anchor;
        final Callback callback = cb;
        final AtomicBoolean done = new AtomicBoolean(false);
        java.util.function.Consumer<String> onReply = reply -> {
            if (!done.compareAndSet(false, true)) return;
            if (reply == null || reply.trim().isEmpty()) {
                callback.onUnavailable(UNAVAILABLE);
            } else {
                callback.onChallenge(new Challenge(reply, dock));
            }
        };
        java.util.function.Consumer<String> onError = error -> {
            if (!done.compareAndSet(false, true)) return;
            // Any failure: 503 not_configured, 401, 429, network, anything else. The error
            // text is never forwarded and never shown as a challenge.
            callback.onUnavailable(UNAVAILABLE);
        };
        final String question;
        try {
            question = buildQuestion(answer, dock, exerciseContext, dataLines);
        } catch (RuntimeException e) {
            if (done.compareAndSet(false, true)) callback.onUnavailable(UNAVAILABLE);
            return;
        }
        try {
            // C-14: mode travels through the interface (askThread), not only
        // in the question prefix; legacy hooks delegate and drop it.
        coachAsk.askThread(MODE, java.util.Collections.emptyList(), question,
                delta -> { }, onReply, onError);
        } catch (RuntimeException e) {
            if (done.compareAndSet(false, true)) callback.onUnavailable(UNAVAILABLE);
        }
    }
}
