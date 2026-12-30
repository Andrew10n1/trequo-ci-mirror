package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Coach K + viva turn logic for P5 (ROUTE-P4-P7-SPEC.md section 3):
 * the pure state machine behind CoachKScreen/CoachKVivaScreen
 * binding, so the honesty rules are testable without a device.
 *
 * <p>Rules encoded: a sent question resolves to answer-or-honest-
 * error, never a spinner forever and never a duplicated send (retry
 * reuses the same pending id; a second send while pending is
 * ignored); offline/error keeps the question queued for return and
 * never fabricates an answer, citation or figure; evidence lines
 * keep their CoachKEvidenceLabels tags (Fact (recorded) /
 * Interpretation) and untagged lines are labelled unavailable, not
 * upgraded to fact; answer blocks stagger on arrival only -- text
 * is readable the instant it exists, no typewriter, stagger is
 * skippable to settled; viva feedback is structurally absent before
 * commit (the gate holds no feedback string until the learner
 * commits, so it cannot leak into hierarchy, labels, TalkBack or
 * saved state -- spec 1.2/3, P2 discipline).
 *
 * <p>Never asks for, reads or stores the Coach K token; availability
 * wording delegates to CoachKAvailability. The Coach K phone test
 * remains owner-deferred -- nothing here re-adds it. Pure Java.
 */
final class CoachKTurnModel {

    enum Phase { EMPTY, DRAFT, PENDING, ANSWERED, FAILED_QUEUED }

    private Phase phase = Phase.EMPTY;
    private String draft = "";
    private String pendingId = "";
    private String pendingQuestion = "";
    private CoachKAvailability.State failure;
    private int sendCount; // real sends only; ignored duplicates do not count

    Phase phase() { return phase; }
    String draft() { return draft; }
    String pendingId() { return pendingId; }
    String pendingQuestion() { return pendingQuestion; }
    CoachKAvailability.State failure() { return failure; }
    int sendCount() { return sendCount; }
    boolean isPending() { return phase == Phase.PENDING; }

    /** Typing never triggers motion or a send; draft survives everything. */
    void setDraft(String text) {
        draft = text == null ? "" : text;
        if (phase == Phase.EMPTY || phase == Phase.DRAFT) {
            phase = draft.trim().isEmpty() ? Phase.EMPTY : Phase.DRAFT;
        }
    }

    /**
     * Send the draft under a caller-supplied id (persisted in
     * RouteP5P7State.pendingQuestionId). Returns false -- ignored --
     * when blank or already pending, so rapid taps / re-entry after
     * backgrounding cannot duplicate the send.
     */
    boolean send(String id) {
        if (phase == Phase.PENDING || draft.trim().isEmpty()
                || id == null || id.isEmpty()) return false;
        pendingId = id;
        pendingQuestion = draft.trim();
        failure = null;
        phase = Phase.PENDING;
        sendCount++;
        return true;
    }

    /** Answer arrived for the pending id; stale ids are dropped. */
    boolean onAnswered(String id) {
        if (phase != Phase.PENDING || !pendingId.equals(id)) return false;
        phase = Phase.ANSWERED;
        draft = "";
        pendingId = "";
        pendingQuestion = "";
        failure = null;
        return true;
    }

    /**
     * Failure/offline: question stays queued verbatim for retry,
     * state named honestly via CoachKAvailability. No canned answer
     * is substituted, ever.
     */
    boolean onFailed(String id, CoachKAvailability.State state) {
        if (phase != Phase.PENDING || !pendingId.equals(id)) return false;
        phase = Phase.FAILED_QUEUED;
        failure = state == null ? CoachKAvailability.State.UNAVAILABLE : state;
        draft = pendingQuestion; // back in the composer, cursor restore upstream
        return true;
    }

    /** Retry reuses the SAME pending id: idempotent, never a second question. */
    boolean retry() {
        if (phase != Phase.FAILED_QUEUED || pendingId.isEmpty()) return false;
        phase = Phase.PENDING;
        failure = null;
        sendCount++;
        return true;
    }

    /** Honest status sentence; empty when there is nothing to report. */
    String statusLine() {
        return statusLine(false);
    }

    String statusLine(boolean german) {
        switch (phase) {
            case PENDING: return german ? "Coach K antwortet." : "Coach K is answering.";
            case FAILED_QUEUED:
                return CoachKAvailability.title(failure, german) + ". "
                        + CoachKAvailability.message(failure, german)
                        + (german ? " Deine Frage bleibt unten erhalten."
                                  : " Your question is kept below.");
            case ANSWERED: return german ? "Coach K hat geantwortet." : "Coach K answered.";
            default: return "";
        }
    }

    // -- Evidence labelling: tags preserved, never upgraded. --

    enum Evidence { FACT, INTERPRETATION, UNAVAILABLE }

    static Evidence classifyLine(String line) {
        if (line == null) return Evidence.UNAVAILABLE;
        String t = line.trim();
        if (t.startsWith(CoachKEvidenceLabels.FACT_TAG)) return Evidence.FACT;
        if (t.startsWith(CoachKEvidenceLabels.INTERPRETATION_TAG)) {
            return Evidence.INTERPRETATION;
        }
        return Evidence.UNAVAILABLE; // untagged != fact; say so, invent nothing
    }

    /** Split an answer into arrival blocks, order preserved, blanks dropped. */
    static List<String> answerBlocks(String answer) {
        List<String> out = new ArrayList<>();
        if (answer == null) return Collections.unmodifiableList(out);
        for (String block : answer.split("\\n\\s*\\n")) {
            String t = block.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return Collections.unmodifiableList(out);
    }

    /**
     * Arrival delay for block i (Awwwards TYPE_STAGGER 250). Typing
     * gets no stagger and no typewriter; tap/scroll settles all
     * blocks instantly upstream. Animation-off = 0 for every block.
     */
    static long blockDelayMs(int index, boolean animationsEnabled) {
        if (!animationsEnabled || index <= 0) return 0L;
        return (long) MotionTokens.TYPE_STAGGER_MS * index;
    }

    /**
     * Viva commit-before-reveal gate. Before commit there is no
     * feedback object at all -- {@link #feedback()} is null and the
     * committed text is the only learner content. Commit is
     * idempotent (recorded once); grading text is supplied by the
     * existing CoachKViva rubric after commit, never precomputed
     * into saved state here.
     */
    static final class VivaGate {
        private String committed; // null until commit
        private String feedback;  // null until commit, by construction

        boolean isCommitted() { return committed != null; }
        String committed() { return committed; }
        String feedback() { return feedback; }

        /** Commit the defence; blank rejected, second commit ignored. */
        boolean commit(String defence, String rubricFeedback) {
            if (committed != null || defence == null
                    || defence.trim().isEmpty()) return false;
            committed = defence.trim();
            feedback = rubricFeedback == null ? "" : rubricFeedback;
            return true;
        }

        /** Restore after process death: committed turns only, no draft feedback. */
        static VivaGate restored(String committedDefence, String rubricFeedback) {
            VivaGate g = new VivaGate();
            if (committedDefence != null && !committedDefence.trim().isEmpty()) {
                g.commit(committedDefence, rubricFeedback);
            }
            return g;
        }
    }
}
