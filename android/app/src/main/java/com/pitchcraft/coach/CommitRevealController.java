package com.pitchcraft.coach;

import android.os.Bundle;

/**
 * Commit-before-reveal surface state for P3 Decide (and the commit-gated
 * P2 routes: review, guidedmatch, halftime). Generalises the surface
 * discipline of DecisionCommitGate -- which stays the matchsim evidence
 * gate -- to every freeze -&gt; commit -&gt; shape-reveal -&gt; debrief surface.
 *
 * <p>Structural, not visual: the reveal payload supplier is only invoked
 * after an explicit commit, so the answer is absent from the view
 * hierarchy, labels, TalkBack order and saved state before commit. There
 * is no peek API. Selection before confirm is reversible; after commit
 * there is deliberately no un-commit (re-deciding is a new attempt under
 * existing first-attempt discipline). Cancelling the reveal *animation*
 * settles to REVEALED, never back to choosing.
 *
 * <p>State is independent of animation: rotation/background/process death
 * re-render the settled or stepped phase from {@link #saveTo(Bundle)}.
 * The Bundle carries phase + committed choice only, never the payload.
 * Not thread-safe: one controller per moment on the UI thread.
 */
final class CommitRevealController {

    enum Phase { CHOOSING, COMMITTED, REVEALING, REVEALED, DEBRIEFED }

    /** Supplies the consequence/verdict; invoked only after commit. */
    interface RevealSupplier { Object reveal(String committedChoiceId); }

    private final String momentId;
    private Phase phase = Phase.CHOOSING;
    private String selectedChoiceId;   // reversible, pre-confirm
    private String committedChoiceId;  // locked at confirm
    private float revealFraction = 0f; // animation position only, never the answer
    private Object payload;            // null until reveal() post-commit
    private boolean progressRecorded;  // confirm/reveal side effects fire once

    CommitRevealController(String momentId) {
        this.momentId = momentId == null ? "" : momentId;
    }

    String momentId() { return momentId; }
    Phase phase() { return phase; }
    String selectedChoiceId() { return selectedChoiceId; }
    String committedChoiceId() { return committedChoiceId; }
    float revealFraction() { return revealFraction; }
    boolean isCommitted() { return phase != Phase.CHOOSING; }
    boolean progressRecorded() { return progressRecorded; }

    /** Reversible selection; identical wording per option is the caller's label rule. */
    boolean select(String choiceId) {
        if (phase != Phase.CHOOSING || choiceId == null || choiceId.isEmpty()) return false;
        selectedChoiceId = choiceId;
        return true;
    }

    /** Locks the selection. Idempotent: rapid double-confirm commits once. */
    boolean confirm() {
        if (phase != Phase.CHOOSING || selectedChoiceId == null) return false;
        committedChoiceId = selectedChoiceId;
        phase = Phase.COMMITTED;
        return true;
    }

    /**
     * Starts the reveal and only now materialises the payload. Returns
     * null before commit -- callers must render nothing answer-shaped.
     */
    Object beginReveal(RevealSupplier supplier) {
        if (phase == Phase.CHOOSING || supplier == null) return null;
        if (payload == null) payload = supplier.reveal(committedChoiceId);
        if (phase == Phase.COMMITTED) phase = Phase.REVEALING;
        return payload;
    }

    /** Payload if already materialised post-commit, else null. No supplier, no peek. */
    Object payloadIfRevealed() {
        return (phase == Phase.REVEALING || phase == Phase.REVEALED || phase == Phase.DEBRIEFED)
                ? payload : null;
    }

    void setRevealFraction(float f) {
        if (phase == Phase.REVEALING) revealFraction = MotionTokens.clamp01(f);
    }

    /** Reveal animation finished (or animation-off stepped end state). */
    boolean settleReveal() {
        if (phase != Phase.REVEALING && phase != Phase.COMMITTED) return false;
        revealFraction = 1f;
        phase = Phase.REVEALED;
        progressRecorded = true;
        return true;
    }

    /**
     * Cancel/reverse (Back, dock tap, rapid input) mid-transition: settle
     * to the nearest honest end state. Pre-commit stays CHOOSING with the
     * reversible selection kept; post-commit settles REVEALED. Never
     * un-commits, never leaves a half-revealed answer as the end state.
     */
    Phase cancelTransition() {
        if (phase == Phase.REVEALING || phase == Phase.COMMITTED) settleReveal();
        return phase;
    }

    boolean debriefed() {
        if (phase != Phase.REVEALED) return false;
        phase = Phase.DEBRIEFED;
        return true;
    }

    /** Back handling: true if the controller consumed Back as cancel/settle. */
    boolean onBack() {
        if (phase == Phase.REVEALING) { cancelTransition(); return true; }
        return false; // CHOOSING/REVEALED/DEBRIEFED: navigation Back applies
    }

    // -- Save / restore: phase + choice only, never the payload. --

    private static final String K_MOMENT = "commitReveal.moment";
    private static final String K_PHASE = "commitReveal.phase";
    private static final String K_SELECTED = "commitReveal.selected";
    private static final String K_COMMITTED = "commitReveal.committed";
    private static final String K_PROGRESS = "commitReveal.progress";

    void saveTo(Bundle out) {
        if (out == null) return;
        out.putString(K_MOMENT, momentId);
        // A mid-reveal snapshot restores as REVEALED (settled), not half-open.
        Phase saved = phase == Phase.REVEALING ? Phase.REVEALED : phase;
        out.putString(K_PHASE, saved.name());
        out.putString(K_SELECTED, selectedChoiceId);
        out.putString(K_COMMITTED, committedChoiceId);
        out.putBoolean(K_PROGRESS, progressRecorded || saved == Phase.REVEALED
                || saved == Phase.DEBRIEFED);
    }

    /** Restores into a fresh controller for the same moment; payload re-supplied on render. */
    static CommitRevealController restore(Bundle in, String momentId) {
        CommitRevealController c = new CommitRevealController(momentId);
        if (in == null) return c;
        if (momentId != null && !momentId.equals(in.getString(K_MOMENT))) return c;
        try {
            Phase p = Phase.valueOf(in.getString(K_PHASE, Phase.CHOOSING.name()));
            c.phase = p == Phase.REVEALING ? Phase.REVEALED : p;
        } catch (Exception e) {
            c.phase = Phase.CHOOSING;
        }
        c.selectedChoiceId = in.getString(K_SELECTED);
        c.committedChoiceId = in.getString(K_COMMITTED);
        if (c.phase != Phase.CHOOSING && c.committedChoiceId == null) {
            // Corrupt snapshot: fail closed to choosing rather than reveal nothing.
            c.phase = Phase.CHOOSING;
        }
        if (c.phase == Phase.REVEALED || c.phase == Phase.DEBRIEFED) c.revealFraction = 1f;
        c.progressRecorded = in.getBoolean(K_PROGRESS, false);
        return c;
    }
}
