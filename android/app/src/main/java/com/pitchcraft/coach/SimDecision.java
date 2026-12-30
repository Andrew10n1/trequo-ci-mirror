package com.pitchcraft.coach;

/**
 * The coach's decision at one {@link SimMoment} (Lane 1, Engine, 2026-12-03).
 *
 * <p>{@code defendedNote} is the coach's own words defending the choice. It is required at
 * half-time (see {@link SimMoment#requiresDefendedNote()}): the engine records whether a
 * note was present in the resulting {@link SimStretch}, and the debrief lane reads it.
 * A missing note is never invented — it is recorded as absent.
 *
 * <p>Pure Java, no Android imports. Immutable.
 */
public final class SimDecision {

    /** Id of the moment this decision answers. */
    public final String momentId;
    /** Id of the chosen {@link SimOption}. */
    public final String optionId;
    /** The coach's defence of the choice, in their own words. "" when none was given. */
    public final String defendedNote;

    public SimDecision(String momentId, String optionId, String defendedNote) {
        this.momentId = momentId == null ? "" : momentId;
        this.optionId = optionId == null ? "" : optionId;
        this.defendedNote = defendedNote == null ? "" : defendedNote.trim();
    }

    /** True when the coach wrote a defence for this decision. */
    public boolean hasDefendedNote() {
        return !defendedNote.isEmpty();
    }
}
