package com.pitchcraft.coach;

/**
 * One choice at a {@link SimMoment} (Lane 1, Engine, 2026-12-03).
 *
 * <p>The {@code id} is machine-readable: the engine resolves a decision by option id, so
 * ids come from the fixed vocabulary in {@link MatchSimulatorEngine} (OPTION_*). The
 * {@code label} and {@code detail} are the human-readable words shown in the UI.
 *
 * <p>Pure Java, no Android imports. Immutable.
 */
public final class SimOption {

    /** Option id from the {@link MatchSimulatorEngine} OPTION_* vocabulary. */
    public final String id;
    /** Short label, e.g. "Press high on the trigger". */
    public final String label;
    /** One line of detail: what the team actually does, e.g. "Front three jump on a back pass". */
    public final String detail;

    public SimOption(String id, String label, String detail) {
        this.id = id == null ? "" : id;
        this.label = label == null ? "" : label;
        this.detail = detail == null ? "" : detail;
    }
}
