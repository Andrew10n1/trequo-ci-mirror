package com.pitchcraft.coach;

/**
 * One thing that happened inside a simulated stretch (Lane 1, Engine, 2026-12-03).
 *
 * <p>Coordinates are pitch positions for the UI to plot: x 0..100 (our goal to theirs),
 * y 0..60 (one touchline to the other). They are schematic — the simulator is a training
 * model, not a tracking feed.
 *
 * <p>Pure Java, no Android imports. Immutable.
 */
public final class SimEvent {

    /** Event types. */
    public static final String TYPE_CHANCE = "chance";
    public static final String TYPE_GOAL = "goal";
    public static final String TYPE_TRIGGER = "trigger";
    public static final String TYPE_EXPOSURE = "exposure";
    public static final String TYPE_SETPIECE = "setpiece";
    public static final String TYPE_CARD = "card";
    public static final String TYPE_SUB = "sub";

    /** Minute the event happened. */
    public final int minute;
    /** Type — one of the TYPE_* constants. */
    public final String type;
    /** "us" or "them". */
    public final String team;
    /** Plain-words description, e.g. "Long ball over the press — their striker is in behind". */
    public final String text;
    /** Pitch x 0..100, our goal to theirs. */
    public final int x;
    /** Pitch y 0..60, touchline to touchline. */
    public final int y;
    /**
     * Illustrative shot xG for shot events (chance / goal / exposure / set-piece shot),
     * drawn from the calibrated distribution (Lane S1, 12 Dec 2026); -1 when the event
     * is not a shot or carries no xG. Label "illustrative" wherever shown.
     */
    public final double xg;
    /** Play pattern of a shot event (SimCalibration.PATTERN_*); "" when not a shot. */
    public final String pattern;

    public SimEvent(int minute, String type, String team, String text, int x, int y) {
        this(minute, type, team, text, x, y, -1.0, "");
    }

    public SimEvent(int minute, String type, String team, String text, int x, int y,
                    double xg, String pattern) {
        this.minute = Math.max(0, Math.min(90, minute));
        this.type = type == null ? "" : type;
        this.team = team == null ? "" : team;
        this.text = text == null ? "" : text;
        this.x = Math.max(0, Math.min(100, x));
        this.y = Math.max(0, Math.min(60, y));
        this.xg = xg;
        this.pattern = pattern == null ? "" : pattern;
    }
}
