package com.pitchcraft.coach;

/**
 * "What happened next" gating for in-match decisions (Lane S4, 12 Dec 2026).
 *
 * <p>The loop is decide → commit → consequence plays out → debrief, and the gate is
 * what makes it a decision instead of a menu: the consequence ({@link SimStretch})
 * is unreachable until the coach commits, the committed call cannot be changed or
 * undone after the consequence is seen (no undo-scumming), and re-deciding the same
 * moment is a new gate, judged under first-attempt discipline.
 *
 * <p>State machine, one gate per moment:
 * <pre>
 *   DECIDING --commit(decision, now)--&gt; COMMITTED --reveal(stretch)--&gt; REVEALED
 *   REVEALED --debriefed()--&gt; DEBRIEFED
 * </pre>
 * Illegal moves fail closed and say so: committing twice, revealing before
 * committing, or asking for the consequence while still deciding all return
 * false/null and change nothing. {@link #consequence()} returns null until
 * REVEALED — there is no peek API to misuse.
 *
 * <p><b>First-attempt discipline</b> matches the app-wide day-scale rule
 * ({@link DecisionEngine}: a same-day retry is practice, not a first attempt; a
 * retry more than 24h later, or at/after the item's due time, counts fresh).
 * {@link #isFirstAttempt(long, long, long)} is that rule as a pure function so
 * every surface applies it identically; only first attempts become scaffolding
 * evidence ({@link ScaffoldingEvidenceStore} enforces it again at write time).
 *
 * <p>Pure Java, no Android imports. Not thread-safe: one gate per moment on the
 * UI thread, like the screen that owns it.
 */
final class DecisionCommitGate {

    enum Phase { DECIDING, COMMITTED, REVEALED, DEBRIEFED }

    /** Day-scale first-attempt window: 24 hours, as in DecisionEngine. */
    static final long DAY_MS = 24L * 60 * 60 * 1000;

    private final String momentId;
    private Phase phase = Phase.DECIDING;
    private SimDecision committed;
    private long committedAt;
    private SimStretch consequence;

    DecisionCommitGate(String momentId) {
        this.momentId = momentId == null ? "" : momentId;
    }

    String momentId() {
        return momentId;
    }

    Phase phase() {
        return phase;
    }

    boolean isDeciding() {
        return phase == Phase.DECIDING;
    }

    /** True once a call is locked in, whatever happens after. */
    boolean isCommitted() {
        return phase != Phase.DECIDING;
    }

    /**
     * Locks the call in. Only legal while DECIDING, only for this gate's moment,
     * only with a chosen option. After this returns true the decision is final:
     * there is deliberately no uncommit, edit or undo.
     */
    boolean commit(SimDecision decision, long now) {
        if (phase != Phase.DECIDING || decision == null) return false;
        if (!momentId.equals(decision.momentId)) return false;
        if (decision.optionId == null || decision.optionId.isEmpty()) return false;
        committed = decision;
        committedAt = Math.max(0L, now);
        phase = Phase.COMMITTED;
        return true;
    }

    /** The committed decision, or null while still deciding. */
    SimDecision committedDecision() {
        return committed;
    }

    /** When the call was locked in (epoch ms), 0 while still deciding. */
    long committedAt() {
        return committedAt;
    }

    /**
     * Plays the consequence out. Only legal after commitment — this is the gate:
     * the stretch the engine resolved cannot enter the screen before the call is
     * locked, so nothing about what happened next can leak into the decision.
     */
    boolean reveal(SimStretch stretch) {
        if (phase != Phase.COMMITTED || stretch == null) return false;
        consequence = stretch;
        phase = Phase.REVEALED;
        return true;
    }

    /** The consequence, or null until revealed. No peeking: null is the answer. */
    SimStretch consequence() {
        return phase == Phase.REVEALED || phase == Phase.DEBRIEFED ? consequence : null;
    }

    /** Marks the debrief done. Only legal after the consequence was revealed. */
    boolean debriefed() {
        if (phase != Phase.REVEALED) return false;
        phase = Phase.DEBRIEFED;
        return true;
    }

    /** Learner-facing line for the gate state, e.g. before the commit button. */
    String line() {
        return line(false);
    }

    /** German twin of {@link #line()} (german-engine2); English stays the default. */
    String line(boolean german) {
        switch (phase) {
            case DECIDING:
                return german
                        ? "Entscheide dich, dann leg dich fest — was als Nächstes "
                                + "passiert, wird erst gezeigt, wenn die Entscheidung "
                                + "steht. Kein Zurück: Genau das macht sie zu einer "
                                + "Entscheidung."
                        : "Decide, then commit — what happens next is revealed only after "
                                + "the call is locked. No undo: that is what makes it a decision.";
            case COMMITTED:
                return german ? "Entscheidung steht. Die Konsequenz spielt sich aus…"
                        : "Call locked. Playing the consequence out…";
            case REVEALED:
                return german
                        ? "Konsequenz gezeigt. Die Nachbesprechung beurteilt die "
                                + "Entscheidung, nicht den Ausgang."
                        : "Consequence revealed. The debrief judges the call, not the bounce.";
            default:
                return german
                        ? "Nachbesprochen und in deinem Entscheidungsportfolio "
                                + "festgehalten."
                        : "Debriefed and recorded in your decision portfolio.";
        }
    }

    /**
     * Day-scale first-attempt rule, identical to {@link DecisionEngine}'s: no
     * previous attempt at this moment/scenario is a first attempt; a retry more
     * than 24h after the previous attempt is fresh; a retry at or after a genuine
     * scheduled due time (due after the previous attempt, not the
     * practise-straight-away case) is fresh. Everything else is practice.
     *
     * @param previousAttemptAt epoch ms of the last attempt, 0/negative when none
     * @param previousDueAt     scheduled revisit time of the last attempt, 0 when none
     * @param now               epoch ms of this attempt
     */
    static boolean isFirstAttempt(long previousAttemptAt, long previousDueAt, long now) {
        if (previousAttemptAt <= 0) return true;
        if (now - previousAttemptAt > DAY_MS) return true;
        return previousDueAt > previousAttemptAt && now >= previousDueAt;
    }
}
