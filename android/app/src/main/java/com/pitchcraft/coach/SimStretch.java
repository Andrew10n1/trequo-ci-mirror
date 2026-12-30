package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The outcome of one stretch of a simulated match (Lane 1, Engine, 2026-12-03).
 *
 * <p>Honesty, in the field names: the xG-style numbers are
 * {@code xgIllustrativeFor} / {@code xgIllustrativeAgainst} — <b>illustrative training
 * numbers, not a prediction</b>. The simulator is a training model. It never outputs win
 * probabilities and never claims to predict real results. Any UI that shows these numbers
 * must label them "illustrative" (see CONTRACT.md §5).
 *
 * <p>Pure Java, no Android imports. Immutable except for the state it carries forward:
 * {@code nextState} is the state the next stretch starts from.
 */
public final class SimStretch {

    /** Events in this stretch, in minute order. */
    public final List<SimEvent> events;
    /**
     * Illustrative training xG for us in this stretch. A coaching number, not a prediction.
     * Label it "illustrative" in the UI.
     */
    public final double xgIllustrativeFor;
    /** Illustrative training xG against us in this stretch. See {@link #xgIllustrativeFor}. */
    public final double xgIllustrativeAgainst;
    /** Pressing triggers we won the ball from (our triggers that fired). */
    public final int triggersFor;
    /** Pressing triggers the opponent won the ball from (their triggers that fired). */
    public final int triggersAgainst;
    /**
     * How many times our rest defence was exposed in this stretch — the opponent got in
     * behind our last line of cover. 0 means the model answered it; higher means it did not.
     */
    public final int restDefenceExposed;
    /** Momentum after this stretch, -5..5. */
    public final int momentum;
    /** Plain-words summary of the stretch, including what the model answered and what it did not. */
    public final String summary;
    /** State the next stretch starts from. Never null. */
    public final MatchState nextState;
    /**
     * True when the decision that produced this stretch carried a defended note.
     * At half-time this is the record the debrief lane reads: a defended adjustment vs none.
     */
    public final boolean defendedNotePresent;

    public SimStretch(List<SimEvent> events, double xgIllustrativeFor, double xgIllustrativeAgainst,
                      int triggersFor, int triggersAgainst, int restDefenceExposed,
                      int momentum, String summary, MatchState nextState,
                      boolean defendedNotePresent) {
        if (events == null) events = new ArrayList<>();
        this.events = Collections.unmodifiableList(new ArrayList<>(events));
        this.xgIllustrativeFor = Math.max(0.0, xgIllustrativeFor);
        this.xgIllustrativeAgainst = Math.max(0.0, xgIllustrativeAgainst);
        this.triggersFor = Math.max(0, triggersFor);
        this.triggersAgainst = Math.max(0, triggersAgainst);
        this.restDefenceExposed = Math.max(0, restDefenceExposed);
        this.momentum = Math.max(-5, Math.min(5, momentum));
        this.summary = summary == null ? "" : summary;
        if (nextState == null) throw new IllegalArgumentException("nextState must not be null");
        this.nextState = nextState;
        this.defendedNotePresent = defendedNotePresent;
    }

    /** Total illustrative xG in the stretch (both teams). */
    public double xgIllustrativeTotal() {
        return xgIllustrativeFor + xgIllustrativeAgainst;
    }
}
