package com.pitchcraft.coach;

/**
 * Craft gate — the single token authority for the finish rules (Taste T1/T3/
 * T7/T8, UUPM U1/U2/U6/U7, craft-floor), 12 Dec 2026.
 *
 * <p>Colour values delegate to the existing palette by equality: GROUND/GOLD
 * equal {@code PremiumUi.GROUND/GOLD}, CREAM/MUTED equal
 * {@code TrequoTheme.TEXT/TEXT_MUTED}, INK_ON_GOLD equals
 * {@code TrequoTheme.DIAGRAM_ON_GOLD}, PITCH equals {@code TrequoTheme.PITCH_A}.
 * They are literals here, not references, so this class stays pure Java and
 * its contrast/scale assertions run in a plain JVM test with no Android
 * runtime. If the palette moves, CraftGateTest fails until this file moves
 * with it — that is the gate.
 *
 * <p>Dark-violet re-token (15 Dec 2026, owner direction, supersedes the same-day
 * paper direction): deep-violet ground #201438, lavender-white text #F3EDF8,
 * violet accent #B896FF. The pitch and chalk instrument keep their dark
 * surfaces, so text on them stays light via PITCH_TEXT/PITCH_MARK; the accent
 * (GOLD, kept for its call sites) is light on the violet page.
 *
 * <p>Rules encoded: page pad 20dp phone / 32dp tablet (hero bleed equals the
 * pad exactly, T3); spacing on the 4/8 scale (U6); one radius system
 * 4/6/pill (T1); type floor 13sp for anything read (T7); touch targets
 * at least 48dp (U2); text contrast at least 4.5:1, large/non-text 3:1 (U1).
 * Ink on the accent is 3.17:1 and muted on pitch is 1.62:1 — both banned
 * pairs; accent fills take INK_ON_GOLD, pitch labels take PITCH_TEXT or
 * PITCH_MARK.
 */
final class CraftGate {

    private CraftGate() {
    }

    // ---- Layout (dp) ----
    static final int PAGE_PAD_DP = 20;
    static final int PAGE_PAD_TABLET_DP = 32;
    static final int TOUCH_MIN_DP = 48;

    /** The 4/8 spacing scale (U6). Off-scale dp literals are findings. */
    static final int[] SPACING_DP = {4, 8, 12, 16, 24, 32, 48};

    // ---- Shape (dp) — one radius system (T1) ----
    static final int RADIUS_SMALL_DP = 10;
    static final int RADIUS_DP = 18;
    static final int RADIUS_PILL_DP = 999;

    // ---- Type (sp) ----
    static final float TYPE_FLOOR_SP = 13f;

    /**
     * The one type role scale (refactor slice 2, 13 Dec 2026). Display is
     * cover-only (one masthead per screen); Label is tracked uppercase.
     * Legacy 44/32/34/22/15/11 premium sizes and the TEXT_* 26/22/16/14/15/12/11
     * scale migrate onto these roles in slice-2 wave 2, which deletes both;
     * until then PremiumUi.TYPE_* aliases these values and no caller changes.
     */
    static final float TYPE_DISPLAY_SP = 44f;  // = PremiumUi.DISPLAY_SP, one scale (P2-01)
    static final float TYPE_HEADLINE_SP = 32f; // = PremiumUi.HEADLINE_SP
    static final float TYPE_TITLE_SP = 22f;    // = PremiumUi.TITLE_SP
    static final float TYPE_BODY_SP = 16f;
    static final float TYPE_CAPTION_SP = 13f;  // = PremiumUi.CAPTION_SP
    static final float TYPE_LABEL_SP = 12f;    // sentence-case, untracked
    static final float TYPE_LABEL_TRACKING = 0f; // 20/20 untracked sentence-case labels

    // ---- Palette (delegates to PremiumUi/TrequoTheme by equality) ----
    static final int GROUND = 0xFF201438;
    static final int GOLD = 0xFFB896FF;
    static final int CREAM = 0xFFF3EDF8;
    static final int MUTED = 0xFFA89BC0;
    static final int INK_ON_GOLD = 0xFF150A20;
    static final int PITCH = 0xFF2A1848; // violet tactical board (owner 2026-12-28: 2 boards, greens killed)
    /** Light text on the dark pitch/chalk surfaces (they do not re-theme with the paper page). */
    static final int PITCH_TEXT = 0xFFF3EDF8;
    /** Light gold marks on the dark pitch (the pitch-side twin of the paper accent). */
    static final int PITCH_MARK = 0xFFE3C078;
    /** Muted lavender on the dark Profile dock. */
    static final int DOCK_MUTED = 0xFFB9A8D9;

    // ---- Contrast floors (U1) ----
    static final double CONTRAST_TEXT_MIN = 4.5;
    static final double CONTRAST_LARGE_MIN = 3.0;

    /** Approved text-on-ground pairs {foreground, background}; all pass 4.5:1. */
    static final int[][] TEXT_PAIRS = {
            {CREAM, GROUND},
            {MUTED, GROUND},
            {GOLD, GROUND},
            {INK_ON_GOLD, GOLD},
            {PITCH_TEXT, PITCH},
            {PITCH_MARK, PITCH},
    };

    /** WCAG 2.x contrast ratio between two ARGB colours (alpha ignored). */
    static double contrastRatio(int foreground, int background) {
        double a = relativeLuminance(foreground);
        double b = relativeLuminance(background);
        double lighter = Math.max(a, b);
        double darker = Math.min(a, b);
        return (lighter + 0.05) / (darker + 0.05);
    }

    static double relativeLuminance(int argb) {
        return 0.2126 * linear((argb >> 16) & 0xFF)
                + 0.7152 * linear((argb >> 8) & 0xFF)
                + 0.0722 * linear(argb & 0xFF);
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    static boolean meetsTextContrast(int foreground, int background) {
        return contrastRatio(foreground, background) >= CONTRAST_TEXT_MIN;
    }

    static boolean isOnSpacingScale(int dp) {
        for (int step : SPACING_DP) {
            if (step == dp) return true;
        }
        return false;
    }

    static boolean isOnRadiusScale(int dp) {
        return dp == RADIUS_SMALL_DP || dp == RADIUS_DP || dp == RADIUS_PILL_DP; // 10/18/999 UI ladder
    }
}
