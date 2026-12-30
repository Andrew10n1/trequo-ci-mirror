package com.pitchcraft.coach;

import java.util.Arrays;

/**
 * One opponent the Match Simulator can play against (assembly merge, 3 Dec 2026).
 *
 * <p>Merged from the two lane versions into this one type — Lane 1 (Engine) defined the
 * shared field names and the null-safe constructor; Lane 2 (Opponents) owns the profile
 * data and added {@link #isStatsBomb()} / {@link #lineLabel()}. Do not create a second
 * copy: two top-level classes with this name in this package is a compile error.
 *
 * <p>Field names are fixed by the lane contract — do not rename them:
 * {@code id, name, formation, style, source, sourceNote, lineHeight, weakness, strengths}.
 *
 * <p>Honesty: a profile describes a shape and a style to train against. It never claims to
 * predict anything. {@code source} is exactly "statsbomb" (derived from real StatsBomb open
 * data — the numbers are in {@code sourceNote}) or "authored" (a generic archetype, said so
 * plainly). The engine's built-in fallback profiles name their source as
 * "GameLabEngine OPP_* (training model)".
 *
 * <p>Pure Java, no Android imports.
 */
public final class OpponentProfile {

    /** Stable id, used in the stored setup ({@code matchsim.setup.v1}). */
    public final String id;
    /** Display name, e.g. "France · World Cup Final 2018". */
    public final String name;
    /** Shape, always one of {@link GameLabEngine#FORMATIONS}. */
    public final String formation;
    /**
     * Playing style. One of the {@link GameLabEngine} opponent keys
     * ("highPress", "lowBlock", "counter", "possession") or a Lane 2 style string.
     */
    public final String style;
    /** Where this profile came from: exactly "statsbomb" or "authored", never blank. */
    public final String source;
    /** One line on what the source is and is not — shown in the UI next to the profile. */
    public final String sourceNote;
    /** How high the opponent's line sits, 0..1 (same scale as {@link GameLabEngine#OPP_LINE}). */
    public final double lineHeight;
    /** The action this opponent is vulnerable to, one of {@link GameLabEngine#ACTIONS}. */
    public final String weakness;
    /** What this opponent is good at, as action/quality strings. Copied on construction. */
    public final String[] strengths;

    public OpponentProfile(String id, String name, String formation, String style,
                           String source, String sourceNote, double lineHeight,
                           String weakness, String[] strengths) {
        this.id = id == null ? "" : id;
        this.name = name == null ? "" : name;
        this.formation = formation == null || formation.isEmpty() ? "4-4-2" : formation;
        this.style = style == null ? "" : style;
        this.source = source == null || source.isEmpty() ? "unknown" : source;
        this.sourceNote = sourceNote == null ? "" : sourceNote;
        this.lineHeight = Math.max(0.0, Math.min(1.0, lineHeight));
        this.weakness = weakness == null ? "" : weakness;
        this.strengths = strengths == null ? new String[0] : Arrays.copyOf(strengths, strengths.length);
    }

    /** True when this profile is derived from real StatsBomb open data. */
    public boolean isStatsBomb() { return "statsbomb".equals(source); }

    /** "High line" / "Mid line" / "Mid-low line" / "Deep line", from the 0..1 line height. */
    public String lineLabel() {
        if (lineHeight >= 0.7) return "High line";
        if (lineHeight >= 0.5) return "Mid line";
        if (lineHeight >= 0.35) return "Mid-low line";
        return "Deep line";
    }
}
