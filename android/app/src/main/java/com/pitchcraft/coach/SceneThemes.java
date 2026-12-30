package com.pitchcraft.coach;

import java.util.Locale;

/** Picks a flat-illustration theme for a lesson from its words. Pure Java. */
final class SceneThemes {
    private SceneThemes() {
    }

    /** "press", "overload", "transition", "setpiece" or "build" (the default). */
    static String forText(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (t.contains("press") || t.contains("trigger") || t.contains("cover shadow")) return "press";
        if (t.contains("overload") || t.contains("combination") || t.contains("third")) return "overload";
        if (t.contains("transition") || t.contains("counter") || t.contains("turnover")) return "transition";
        if (t.contains("set piece") || t.contains("corner") || t.contains("free kick")) return "setpiece";
        return "build";
    }

    /** The one big word on a Learn hero for a theme. EN+DE same
     *  slice: silent English "Build." in DE was a section-D hard
     *  fail (proof matrix 2026-12-28). */
    static String bigWord(String theme, boolean german) {
        if (german) {
            if ("press".equals(theme)) return "Pressen.";
            if ("overload".equals(theme)) return "\u00DCberladen.";
            if ("transition".equals(theme)) return "Umschalten.";
            if ("setpiece".equals(theme)) return "Planen.";
            return "Aufbauen.";
        }
        return bigWord(theme);
    }

    static String bigWord(String theme) {
        if ("press".equals(theme)) return "Press.";
        if ("overload".equals(theme)) return "Overload.";
        if ("transition".equals(theme)) return "Switch.";
        if ("setpiece".equals(theme)) return "Plan.";
        return "Build.";
    }
}
