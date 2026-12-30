package com.pitchcraft.coach;

/**
 * The shared theme vocabulary for the diagnosis loop (I-1, I-2, I-5; 5 Dec 2026).
 *
 * <p>On main the only authored theme tags are the six {@code theme} values in
 * {@code decision_scenarios.json} (Pressing, Final third, Build-up, Transition, Game management,
 * Set pieces). The other surfaces use their own labels — curriculum track names, GameLab phase
 * ids, Match Review problem hints — so this class canonicalises them onto one vocabulary.
 * The mapping rules are explicit, small, and pinned by ThemeTagsTest; anything they do not
 * recognise passes through unchanged under its own label, so an unmapped theme can still agree
 * across two surfaces that use the same raw label. The proper fix is authored {@code theme}
 * tags per lesson in the curriculum source (js/tracks.js); until that lands, this
 * canonicalisation is the bridge, and it must never silently re-label evidence — the
 * triangulation trail always shows the surface's raw label alongside the canonical theme.
 */
final class ThemeTags {
    static final String PRESSING = "Pressing";
    static final String FINAL_THIRD = "Final third";
    static final String BUILD_UP = "Build-up";
    static final String TRANSITION = "Transition";
    static final String GAME_MANAGEMENT = "Game management";
    static final String SET_PIECES = "Set pieces";
    static final String ATTACK = "Attack";
    static final String DEFEND = "Defend";

    static final String[] CANONICAL = {PRESSING, FINAL_THIRD, BUILD_UP, TRANSITION,
            GAME_MANAGEMENT, SET_PIECES, ATTACK, DEFEND};

    private ThemeTags() {
    }

    /** Canonical theme for a raw surface label, or the trimmed raw label when unrecognised. Never null. */
    static String canonical(String raw) {
        if (raw == null) return "";
        String label = raw.trim();
        if (label.isEmpty()) return "";
        for (String c : CANONICAL) if (c.equalsIgnoreCase(label)) return c;
        String low = label.toLowerCase(java.util.Locale.ROOT);
        if (low.contains("set piece")) return SET_PIECES;
        if (low.contains("final third")) return FINAL_THIRD;
        if (low.contains("game management") || low.contains("protect the lead")
                || low.contains("protecting a lead")) return GAME_MANAGEMENT;
        // "counter" before "press": the app's own counterpress scenario is themed Transition,
        // and a counter-press topic is a transition topic here, not a pressing one.
        if (low.contains("transition") || low.contains("counter")) return TRANSITION;
        if (low.contains("press")) return PRESSING;
        if (low.contains("build")) return BUILD_UP;
        if (low.contains("defen")) return DEFEND;
        if (low.contains("attack")) return ATTACK;
        return label;
    }

    /**
     * Authored theme for a GameLab stress-test scenario id (GameLabEngine.SCENARIOS).
     * The mapping follows what each scenario tests: hp-buildup is a build-up test, lb-patience a
     * final-third test, ct-loss a transition test, pos-press a pressing test, late-game a
     * pressing-plan-under-fatigue test, lead-80 a game-management test. Unknown ids return "".
     */
    static String gameLabScenarioTheme(String scenarioId) {
        if (scenarioId == null) return "";
        if ("hp-buildup".equals(scenarioId)) return BUILD_UP;
        if ("lb-patience".equals(scenarioId)) return FINAL_THIRD;
        if ("ct-loss".equals(scenarioId)) return TRANSITION;
        if ("pos-press".equals(scenarioId)) return PRESSING;
        if ("late-game".equals(scenarioId)) return PRESSING;
        if ("lead-80".equals(scenarioId)) return GAME_MANAGEMENT;
        return "";
    }

    /** Theme for a GameLab phase id (GameLabEngine.PHASES). Unknown phases return "". */
    static String gameLabPhaseTheme(String phase) {
        if (phase == null) return "";
        if ("buildUp".equals(phase)) return BUILD_UP;
        if ("attack".equals(phase)) return ATTACK;
        if ("defend".equals(phase)) return DEFEND;
        if ("transAtt".equals(phase) || "transDef".equals(phase)) return TRANSITION;
        if ("setPiece".equals(phase)) return SET_PIECES;
        return "";
    }

    /** Theme for a Match Review problem hint (match_review_templates.json principleHint). */
    static String reviewHintTheme(String hint) {
        return canonical(hint);
    }
}
