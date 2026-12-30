package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coach K reasoning challenges for the feedback loop (Lane 6 deepening, 2026-12-03).
 *
 * <p>What the plain challenger ({@link CoachKChallenge}) does not do: it asks for one
 * counter-argument to the answer. A counter-argument challenges the conclusion; it does not
 * challenge the reasoning behind it. This class asks for the reasoning instead, in ten
 * kinds: three single-run kinds, three deeper kinds for the axis that keeps coming back
 * weakest (deepening 4), and four deepest kinds for the axis that is still weakest after
 * the deeper press (deepening 5, streak of {@link #DEEPEST_STREAK} or more):
 * <ul>
 *   <li>{@link Kind#FALSIFICATION} — the one observable (a minute, a count, an event) that
 *       would show the reading wrong, named concretely, not as a vague "check again".</li>
 *   <li>{@link Kind#ALTERNATIVE} — the strongest alternative interpretation of the same
 *       events, the reading the user has not considered, and the evidence that would
 *       separate the two readings.</li>
 *   <li>{@link Kind#MIND_CHANGER} — the evidence that would change the user's mind, asked
 *       for directly: what would have to be true for them to drop this reading.</li>
 *   <li>{@link Kind#EVIDENCE_GAP} — the missing evidence: the one fact to go and log or
 *       watch before this reading could be trusted.</li>
 *   <li>{@link Kind#COUNTER_EXAMPLE} — one concrete moment where this reading would fail,
 *       and why it does or does not apply here.</li>
 *   <li>{@link Kind#TEACH_IT} — the reading taught back as the 30-second instruction a
 *       teammate could act on.</li>
 *   <li>{@link Kind#STEELMAN_OPPONENT} — the opposite reading argued as if the user
 *       believed it: the strongest case against their own call, then the cue that would
 *       settle it. Distinct from ALTERNATIVE (which asks for the alternative) and from
 *       COUNTER_EXAMPLE (which asks for one failing moment): this asks the learner to
 *       inhabit the opposition and argue it at full strength.</li>
 *   <li>{@link Kind#EVIDENCE_FIRST} — the evidence before any reading: list only the
 *       logged facts first, with no interpretation attached, then the one reading those
 *       facts support. Distinct from EVIDENCE_GAP (which asks what is missing): this
 *       asks what is already there, stated cleanly, before any claim is made.</li>
 *   <li>{@link Kind#COUNTERFACTUAL_REPLAY} — the same moment replayed with one fact
 *       changed (a different minute, a different count, a different third): what changes
 *       about the reading, and what does not. Distinct from COUNTER_EXAMPLE (one failing
 *       moment in the real log): this changes the facts and watches the reading move.</li>
 *   <li>{@link Kind#BLIND_SPOT} — the unexamined assumption: the one thing the reading
 *       assumes that was never checked, and how to check it. Distinct from TEACH_IT
 *       (which restates the reading as an instruction): this asks what the reading
 *       silently takes for granted.</li>
 * </ul>
 *
 * <p>Richer context: the plain challenger sends the exercise context plus the data lines.
 * This class sends the full exercise context through {@link RichContext} — the scenario, the
 * user's prior attempts at the same exercise, the data verdict behind the answer, and the
 * relevant principle — encoded as one labelled block ({@link RichContext#encode()}) that is
 * passed as the exercise context, so it travels through the same budgeted
 * {@link CoachKChallenge#buildContext} path (1500 chars, data lines dropped first, the
 * answer never truncated). Nothing is invented: a missing fact is marked "not recorded",
 * exactly as the plain challenger does.
 *
 * <p>Delivery is the same contract as {@link CoachKChallenge}: one anchored card, not a chat,
 * through the same {@link CoachAsk} hook in challenger mode — no second HTTP client, no
 * change to api/tutor.js. Fail-closed, identically: any failure — 503 not_configured /
 * tutor_not_configured, 401, 429, network failure, empty reply, any exception — calls
 * onUnavailable with the plain reason {@link CoachKChallenge#UNAVAILABLE}. Nothing is
 * synthesised locally and no generic text is ever presented as a challenge to the specific
 * claim. {@link #unavailableNote(String)} adds the one plain sentence callers show beside
 * the recorded data check and rubric: the loop still recorded everything, and no challenge
 * was invented in its place.
 *
 * <p>Drop-in: this class implements {@link Challenger}, so a {@link FeedbackLoop} built with
 * it challenges the reasoning on every surface (Decision Trainer, Match Review, lesson
 * knowledge checks, session debrief, track-level feedback) with no change to the loop.
 * The kind is chosen per run: {@link #withKind(Kind)} returns a challenger fixed to one
 * kind, {@link #kindForWeakestAxis(String)} maps the loop's weakest rubric axis to the
 * kind that presses on it, {@link #kindForWeakestAxisDeep(String, int)} goes deeper when
 * the same axis has been weakest twice running (see {@link WeakestAxisTracker}), and
 * {@link #kindForQuizOutcome(boolean, int)} maps a knowledge check outcome to its kind.
 * The default kind is {@link Kind#ALTERNATIVE} — the closest reasoning form of the plain
 * challenger's one counter-argument.
 *
 * <p>Pure Java, no Android classes; callbacks run on whatever thread the CoachAsk uses.
 * Implemented, not compiled or run.
 */
final class CoachKReasoningChallenge implements Challenger {

    /** What the challenge asks for: the reasoning behind the answer, not just the answer. */
    enum Kind {
        /** The observable that would show this reading wrong. */
        FALSIFICATION,
        /** The strongest alternative reading of the same events. */
        ALTERNATIVE,
        /** The evidence that would change the user's mind. */
        MIND_CHANGER,
        /** The missing evidence: the one fact to go and log or watch before trusting this reading. */
        EVIDENCE_GAP,
        /** The counter-example: one concrete moment where this reading would fail. */
        COUNTER_EXAMPLE,
        /** Teach it back: the reading restated as the 30-second instruction a teammate could act on. */
        TEACH_IT,
        /** Steelman the opponent: argue the opposite reading as if you believed it, at full strength. */
        STEELMAN_OPPONENT,
        /** Evidence first: list only the logged facts, with no reading attached, then the one reading they support. */
        EVIDENCE_FIRST,
        /** Counterfactual replay: the same moment with one fact changed — what moves, and what does not. */
        COUNTERFACTUAL_REPLAY,
        /** Blind spot: the one assumption the reading takes for granted that was never checked. */
        BLIND_SPOT
    }

    /** Default kind for the plain {@link Challenger#request} path: the alternative reading. */
    static final Kind DEFAULT_KIND = Kind.ALTERNATIVE;

    /**
     * Consecutive weak runs on one axis before the challenge changes form entirely
     * (Lane 6 deepening 5): at {@link WeakestAxisTracker#STEER_STREAK} the challenge goes
     * deeper (see {@link #kindForWeakestAxisDeep}); at this streak the single-run press
     * and the deeper press have both failed to move the axis, so the challenge stops
     * repeating either and asks a different thinking move instead.
     */
    static final int DEEPEST_STREAK = 4;

    /**
     * The label every self-contained fallback challenge carries (Lane 6 deepening 5):
     * the fallback is written by the app, from the kind alone, never by Coach K — it says
     * so in its first sentence, so it can never be mistaken for a Coach K reply.
     */
    static final String FALLBACK_LABEL =
            "Coach K is unavailable — this is not a Coach K reply. Do it yourself instead: ";

    /**
     * The self-contained fallback challenge for one kind (Lane 6 deepening 5): the
     * learner's own work, needing only their own reading and the log — no model, no
     * invented facts, no claim about the match. It is delivered only together with the
     * plain unavailable state (see {@link FeedbackLoop} and {@link KnowledgeCheckFeedback}),
     * never as a challenge from Coach K. Null kind falls back to the default kind.
     */
    static String fallbackChallenge(Kind kind) {
        Kind use = kind == null ? DEFAULT_KIND : kind;
        String job;
        if (use == Kind.FALSIFICATION) {
            job = "Write the one observable — a minute, a count, an event — that would show "
                    + "your reading wrong, and where you would look for it.";
        } else if (use == Kind.MIND_CHANGER) {
            job = "Write what would have to be true for you to drop this reading.";
        } else if (use == Kind.EVIDENCE_GAP) {
            job = "Write the one fact — a minute, a count, a moment to watch — you would need "
                    + "to log or watch before trusting this reading.";
        } else if (use == Kind.COUNTER_EXAMPLE) {
            job = "Write one concrete moment where this reading would fail, and why it does or "
                    + "does not apply here.";
        } else if (use == Kind.TEACH_IT) {
            job = "Write the reading as the 30-second instruction a teammate could act on — "
                    + "what to do, where, when. If it cannot be said as an instruction, write "
                    + "what is missing.";
        } else if (use == Kind.STEELMAN_OPPONENT) {
            job = "Argue the opposite reading as if you believed it — the strongest case "
                    + "against your own call — then write the cue that would settle it.";
        } else if (use == Kind.EVIDENCE_FIRST) {
            job = "List only the logged facts first — minutes, counts, events — with no "
                    + "reading attached. Then write the one reading those facts support.";
        } else if (use == Kind.COUNTERFACTUAL_REPLAY) {
            job = "Replay the same moment with one fact changed — a different minute, a "
                    + "different count, a different third. Write what changes about your "
                    + "reading, and what does not.";
        } else if (use == Kind.BLIND_SPOT) {
            job = "Write the one thing your reading assumes that was never checked. Then write "
                    + "how you would check it.";
        } else {
            job = "Write the strongest alternative reading of the same events, and the one cue "
                    + "that would separate the two readings.";
        }
        return FALLBACK_LABEL + job;
    }

    /**
     * The full exercise context for a reasoning challenge: the scenario, the user's prior
     * attempts at the same exercise, the data verdict behind the answer, and the relevant
     * principle. Everything is optional — missing facts encode as "not recorded" so the
     * model has nothing to fill in.
     */
    static final class RichContext {
        final String scenario;
        final List<String> priorAttempts;
        final String dataVerdict;
        final String principle;

        RichContext(String scenario, List<String> priorAttempts, String dataVerdict, String principle) {
            this.scenario = scenario == null ? "" : scenario.trim();
            this.priorAttempts = priorAttempts == null
                    ? new ArrayList<String>() : new ArrayList<>(priorAttempts);
            this.dataVerdict = dataVerdict == null ? "" : dataVerdict.trim();
            this.principle = principle == null ? "" : principle.trim();
        }

        /**
         * The labelled block sent as the exercise context. Prior attempts are kept to the
         * last two and clipped to 200 chars each, so the block stays small before the
         * 1500-char budget in {@link CoachKChallenge#buildContext} applies. Never null.
         */
        String encode() {
            StringBuilder out = new StringBuilder();
            out.append("Scenario: ").append(scenario.isEmpty()
                    ? CoachKChallenge.NOT_RECORDED : scenario);
            out.append("\nPrior attempts: ");
            List<String> kept = new ArrayList<>();
            for (String attempt : priorAttempts) {
                if (attempt != null && !attempt.trim().isEmpty()) kept.add(attempt.trim());
            }
            if (kept.isEmpty()) {
                out.append(CoachKChallenge.NOT_RECORDED);
            } else {
                int from = Math.max(0, kept.size() - 2);
                for (int i = from; i < kept.size(); i++) {
                    String attempt = kept.get(i);
                    if (attempt.length() > 200) attempt = attempt.substring(0, 200) + "…";
                    out.append("\n- ").append(attempt);
                }
            }
            out.append("\nData verdict: ").append(dataVerdict.isEmpty()
                    ? CoachKChallenge.NOT_RECORDED : dataVerdict);
            out.append("\nPrinciple: ").append(principle.isEmpty()
                    ? CoachKChallenge.NOT_RECORDED : principle);
            return out.toString();
        }
    }

    /** Encodes a full context without constructing the challenger (callers may reuse it). */
    static String buildRichContext(String scenario, List<String> priorAttempts,
                                   String dataVerdict, String principle) {
        return new RichContext(scenario, priorAttempts, dataVerdict, principle).encode();
    }

    /**
     * The kind that presses on the loop's weakest rubric axis: a weak falsification needs
     * the falsification asked for; a weak interpretation needs the alternative reading; a
     * weak observation or principle needs the evidence that would change the mind (the
     * answer is not grounded enough to argue about yet). Unknown or null axis: ALTERNATIVE.
     */
    static Kind kindForWeakestAxis(String axis) {
        if ("falsification".equals(axis)) return Kind.FALSIFICATION;
        if ("interpretation".equals(axis)) return Kind.ALTERNATIVE;
        if ("observation".equals(axis)) return Kind.MIND_CHANGER;
        if ("principle".equals(axis)) return Kind.ALTERNATIVE;
        return Kind.ALTERNATIVE;
    }

    /**
     * The kind that presses on a weakest axis that keeps coming back (Lane 6 deepening 4):
     * the same axis weakest on {@code consecutiveWeakRuns} recorded runs in a row — the
     * run just recorded included. A single weak run ({@code consecutiveWeakRuns} below 2)
     * is noise, so it falls back to {@link #kindForWeakestAxis(String)} and the challenge
     * stays the same as a first weak run would earn. Two or more in a row means the
     * single-run press did not move the axis, so the challenge goes deeper: a weak
     * observation is sent to look for the missing evidence, a weak interpretation or
     * falsification to find the counter-example, a weak principle to teach it back.
     * At {@link #DEEPEST_STREAK} or more (Lane 6 deepening 5) the deeper press has also
     * failed to move the axis, so the challenge changes form entirely instead of
     * repeating it: a weak observation lists the evidence first, a weak interpretation
     * steelmans the opponent, a weak falsification replays the moment with one fact
     * changed, a weak principle names its blind spot. Unknown or null axis: ALTERNATIVE.
     */
    static Kind kindForWeakestAxisDeep(String axis, int consecutiveWeakRuns) {
        if (consecutiveWeakRuns < WeakestAxisTracker.STEER_STREAK) return kindForWeakestAxis(axis);
        if (consecutiveWeakRuns >= DEEPEST_STREAK) {
            if ("observation".equals(axis)) return Kind.EVIDENCE_FIRST;
            if ("interpretation".equals(axis)) return Kind.STEELMAN_OPPONENT;
            if ("falsification".equals(axis)) return Kind.COUNTERFACTUAL_REPLAY;
            if ("principle".equals(axis)) return Kind.BLIND_SPOT;
            return Kind.ALTERNATIVE;
        }
        if ("observation".equals(axis)) return Kind.EVIDENCE_GAP;
        if ("interpretation".equals(axis)) return Kind.COUNTER_EXAMPLE;
        if ("falsification".equals(axis)) return Kind.COUNTER_EXAMPLE;
        if ("principle".equals(axis)) return Kind.TEACH_IT;
        return Kind.ALTERNATIVE;
    }

    /**
     * The kind for a lesson knowledge check: a wrong answer needs the mind-changer (what
     * would have to be true for the right answer to be wrong is backwards — the user must
     * say what would change their mind toward the right answer); a right answer with a
     * thin falsification (below the pass line of 6) needs the falsification; anything else
     * gets the alternative reading.
     */
    static Kind kindForQuizOutcome(boolean correct, int falsificationScore) {
        if (!correct) return Kind.MIND_CHANGER;
        if (falsificationScore < 6) return Kind.FALSIFICATION;
        return Kind.ALTERNATIVE;
    }

    /**
     * The plain sentence shown beside the recorded data check and rubric when Coach K is
     * unavailable: the loop still recorded everything, and no challenge was invented in
     * its place. The reason is the plain one ({@link CoachKChallenge#UNAVAILABLE}); no
     * provider or error detail ever leaks into it.
     */
    static String unavailableNote(String reason) {
        String safe = reason == null || reason.trim().isEmpty()
                ? CoachKChallenge.UNAVAILABLE : reason.trim();
        return safe + " — the data check and the rubric on this answer were still recorded, "
                + "and no challenge was invented in its place. Try again when Coach K is back.";
    }

    /**
     * The kind-specific instruction, then the answer verbatim and first, then the context
     * block. The answer is never truncated; only the context block is budgeted (see
     * {@link CoachKChallenge#buildContext}).
     */
    static String buildQuestion(Kind kind, String answer, String anchor,
                                String exerciseContext, List<String> dataLines) {
        Kind use = kind == null ? DEFAULT_KIND : kind;
        String at = anchor == null || anchor.trim().isEmpty()
                ? "the exercise as a whole" : anchor.trim();
        String instruction;
        if (use == Kind.FALSIFICATION) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Ask for the falsification: the one observable — a minute, a count, an "
                    + "event — that would show this reading wrong. Name it concretely, no vague "
                    + "\"check again\". Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else if (use == Kind.MIND_CHANGER) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Name the evidence that would change the user's mind, and ask for it "
                    + "directly: what would have to be true for them to drop this reading. "
                    + "Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else if (use == Kind.EVIDENCE_GAP) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Ask for the missing evidence: the one fact — a minute, a count, a "
                    + "moment to watch — the user would need to log or watch before this "
                    + "reading could be trusted. Name it concretely, no vague \"look closer\". "
                    + "Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else if (use == Kind.COUNTER_EXAMPLE) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Ask for the counter-example: one concrete moment — from the log or a "
                    + "scenario — where this reading would fail, and why it does or does not "
                    + "apply here. Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else if (use == Kind.TEACH_IT) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Ask the user to teach it back: restate the reading as the 30-second "
                    + "instruction a teammate could act on — what to do, where, when. If it "
                    + "cannot be said as an instruction, say what is missing. "
                    + "Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else if (use == Kind.STEELMAN_OPPONENT) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Ask the user to steelman the opponent: argue the opposite reading as if "
                    + "they believed it — the strongest case against their own call, not a weak "
                    + "version of it — then name the one cue that would settle it. "
                    + "Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else if (use == Kind.EVIDENCE_FIRST) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Ask for the evidence first: list only the logged facts — minutes, counts, "
                    + "events — with no reading attached, and only then the one reading those "
                    + "facts support. No interpretation before the facts. "
                    + "Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else if (use == Kind.COUNTERFACTUAL_REPLAY) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Ask for a counterfactual replay: replay the same moment with one fact "
                    + "changed — a different minute, a different count, a different third — and "
                    + "say what changes about the reading, and what does not. "
                    + "Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else if (use == Kind.BLIND_SPOT) {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Ask for the blind spot: the one thing this reading assumes that was never "
                    + "checked — the unexamined premise it silently rests on — and how the user "
                    + "would check it. "
                    + "Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        } else {
            instruction = "Challenge the reasoning, not just the answer, about " + at + ". "
                    + "Give the strongest alternative interpretation of the same events — the "
                    + "reading the user has not considered — and the evidence that would "
                    + "separate the two readings. Then the single question that settles it. "
                    + "Keep it short (under 120 words). No preamble, no chat.";
        }
        String text = answer == null ? "" : answer;
        return instruction + "\n\n" + text + "\n\n"
                + CoachKChallenge.buildContext(exerciseContext, dataLines);
    }

    private final CoachAsk coachAsk;
    private final Kind kind;

    CoachKReasoningChallenge(CoachAsk coachAsk) {
        this(coachAsk, DEFAULT_KIND);
    }

    CoachKReasoningChallenge(CoachAsk coachAsk, Kind kind) {
        if (coachAsk == null) throw new IllegalArgumentException("CoachAsk must not be null.");
        this.coachAsk = coachAsk;
        this.kind = kind == null ? DEFAULT_KIND : kind;
    }

    /** A challenger fixed to one kind, sharing this instance's CoachAsk hook. */
    CoachKReasoningChallenge withKind(Kind kind) {
        return new CoachKReasoningChallenge(coachAsk, kind);
    }

    Kind kind() {
        return kind;
    }

    /** Explicit-kind form: the kind is chosen per run (e.g. from the quiz outcome). */
    void requestKind(Kind kind, String answer, String anchor, String exerciseContext,
                     List<String> dataLines, Challenger.Callback cb) {
        requestWithKind(kind, answer, anchor, exerciseContext, dataLines, cb);
    }

    @Override
    public void request(String answer, String exerciseContext, List<String> dataLines, Callback cb) {
        request(answer, "", exerciseContext, dataLines, cb);
    }

    @Override
    public void request(String answer, String anchor, String exerciseContext,
                        List<String> dataLines, Callback cb) {
        requestWithKind(this.kind, answer, anchor, exerciseContext, dataLines, cb);
    }

    private void requestWithKind(Kind kind, String answer, String anchor, String exerciseContext,
                                 List<String> dataLines, Callback cb) {
        if (cb == null) return;
        String text = answer == null ? "" : answer.trim();
        if (text.isEmpty()) {
            // Nothing to challenge. Unavailable, not a faked challenge and not a crash.
            cb.onUnavailable(CoachKChallenge.UNAVAILABLE);
            return;
        }
        final String dock = anchor == null ? "" : anchor;
        final Callback callback = cb;
        final AtomicBoolean done = new AtomicBoolean(false);
        java.util.function.Consumer<String> onReply = reply -> {
            if (!done.compareAndSet(false, true)) return;
            if (reply == null || reply.trim().isEmpty()) {
                callback.onUnavailable(CoachKChallenge.UNAVAILABLE);
            } else {
                callback.onChallenge(new Challenge(reply, dock));
            }
        };
        java.util.function.Consumer<String> onError = error -> {
            if (!done.compareAndSet(false, true)) return;
            // Any failure: 503 not_configured, 401, 429, network, anything else. The error
            // text is never forwarded and never shown as a challenge.
            callback.onUnavailable(CoachKChallenge.UNAVAILABLE);
        };
        final String question;
        try {
            question = buildQuestion(kind, answer, dock, exerciseContext, dataLines);
        } catch (RuntimeException e) {
            if (done.compareAndSet(false, true)) callback.onUnavailable(CoachKChallenge.UNAVAILABLE);
            return;
        }
        try {
            coachAsk.ask(question, onReply, onError);
        } catch (RuntimeException e) {
            if (done.compareAndSet(false, true)) callback.onUnavailable(CoachKChallenge.UNAVAILABLE);
        }
    }
}
