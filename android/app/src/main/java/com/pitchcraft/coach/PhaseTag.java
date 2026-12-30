package com.pitchcraft.coach;

import java.util.Locale;

/**
 * Phase-of-play tag from data we actually have: the provider's playPattern where present, else a
 * transparent event-order heuristic. This is OUR tag, never StatsBomb's "Phases of Play" or
 * Impect's "Packing® Zones"; the label says so. "Unknown" is a valid, honest bucket — an event
 * with no usable pattern is never guessed into a phase.
 */
final class PhaseTag {

    enum Phase { BUILD_UP, ATTACK, DEFEND, TRANSITION, SET_PIECE, UNKNOWN }

    private PhaseTag() {
    }

    static Phase tag(StatsBombStore.Event e) {
        if (e == null) return Phase.UNKNOWN;
        String pattern = e.playPattern == null ? "" : e.playPattern.toLowerCase(Locale.ROOT);
        if (pattern.contains("corner") || pattern.contains("free kick") || pattern.contains("throw")
                || pattern.contains("penalty") || pattern.contains("set piece")) return Phase.SET_PIECE;
        if (pattern.contains("build") || pattern.contains("from back")) return Phase.BUILD_UP;
        if (pattern.contains("attacking") || pattern.contains("final third")) return Phase.ATTACK;
        if (pattern.contains("defend") || pattern.contains("press")) return Phase.DEFEND;
        if (pattern.contains("transition") || pattern.contains("counter")) return Phase.TRANSITION;
        // Event-order heuristic, labelled as such by the UI: a ball recovery starts build-up,
        // a pass/carry in the attacking third is attack, a pressure is defending.
        String type = e.type == null ? "" : e.type.toLowerCase(Locale.ROOT);
        boolean high = e.x != null && e.x.doubleValue() >= 80.0;
        if ("ball recovery".equals(type) || "interception".equals(type)) return Phase.BUILD_UP;
        if (high && ("pass".equals(type) || "carry".equals(type) || "shot".equals(type))) return Phase.ATTACK;
        if ("pressure".equals(type) || "duel".equals(type) || "clearance".equals(type)) return Phase.DEFEND;
        return Phase.UNKNOWN;
    }

    static String label(Phase p) {
        if (p == null) return "Unknown";
        switch (p) {
            case BUILD_UP: return "Build-up";
            case ATTACK: return "Attack";
            case DEFEND: return "Defend";
            case TRANSITION: return "Transition";
            case SET_PIECE: return "Set piece";
            case UNKNOWN:
            default: return "Unknown";
        }
    }
}
