package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One decision point in a simulated match (Lane 1, Engine, 2026-12-03).
 *
 * <p>Pure Java, no Android imports. Immutable.
 */
public final class SimMoment {

    /** Moment kinds. "half-time" is the only kind that requires a defended adjustment. */
    public static final String KIND_KICK_OFF = "kick-off";
    public static final String KIND_ADJUSTMENT = "adjustment";
    public static final String KIND_HALF_TIME = "half-time";
    public static final String KIND_RED_CARD = "red-card";
    public static final String KIND_CHASE = "chase";
    public static final String KIND_PROTECT = "protect";

    /** Stable id, e.g. "kick-off", "adjustment-15", "half-time", "red-card-60", "final-75". */
    public final String id;
    /** Minute the moment happens (0, 15, 45, 60, 75). */
    public final int minute;
    /** Kind — see the KIND_* constants. */
    public final String kind;
    /** Short title shown in the UI, e.g. "Half-time — defend your adjustment". */
    public final String title;
    /** The situation in plain words. Never a prediction, never a score. */
    public final String situation;
    /** The options the coach can pick from. Never empty. */
    public final List<SimOption> options;

    public SimMoment(String id, int minute, String kind, String title, String situation,
                     List<SimOption> options) {
        this.id = id == null ? "" : id;
        this.minute = Math.max(0, Math.min(90, minute));
        this.kind = kind == null ? "" : kind;
        this.title = title == null ? "" : title;
        this.situation = situation == null ? "" : situation;
        if (options == null || options.isEmpty()) {
            throw new IllegalArgumentException("a moment needs at least one option");
        }
        this.options = Collections.unmodifiableList(new ArrayList<>(options));
    }

    /** True for the half-time moment: the coach must defend the adjustment in words. */
    public boolean requiresDefendedNote() {
        return KIND_HALF_TIME.equals(kind);
    }
}
