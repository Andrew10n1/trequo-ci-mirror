package com.pitchcraft.coach.lessonvisual;

/**
 * Trequo lesson visual contract — 16 Dec 2026 (lane G, first file in this lane).
 * Pure Java, self-contained, NOT wired into the app. Merger wires later.
 *
 * SUPERSEDES (dated correction, old record kept in
 * ~/workspace/trequo-uiux-2026-12-15/src/UiUxSpec.java and
 * ~/workspace/trequo-visual-overhaul-2026-12-15/src/UiUxSpecV2.java):
 *  1. "No gradients/glows" ban REMOVED. Gradients and glow are allowed
 *     decoration (see {@link #decorativeAllowed} guardrails below).
 *  2. "Reduced motion = fade only" REMOVED. Reduced motion now means:
 *     decorative motion is dropped entirely, and instructional change is
 *     shown as an instant cut / step-through to the changed state — the
 *     change itself is never hidden, faded away, or skipped.
 *  3. Palette per owner brief 16 Dec 2026: dark violet ground, near-white
 *     violet type, violet accent, dark-green pitch. (V1/V2 gold-on-#150A20
 *     is not carried into this lane.)
 *
 * Platform rules (owner brief): Java programmatic Views only — no Compose,
 * no XML layouts, no Fragments, no WebView. Photos only when licence-verified;
 * unverified photos stay hidden. All other visuals original (drawn in code).
 */
public final class UiUxSpec {
    private UiUxSpec() {}

    // ---- Palette (ARGB) -------------------------------------------------
    public static final int GROUND = 0xFF201438;        // dark violet
    public static final int GROUND_RAISED = 0xFF2A1B4A; // raised violet surface
    public static final int TYPE = 0xFFF3EDF8;          // primary text
    public static final int ACCENT = 0xFFB896FF;        // violet accent
    public static final int PITCH = 0xFF123B28;         // dark green pitch
    public static final int PITCH_DEEP = 0xFF0E3524;    // pitch gradient end
    public static final int ON_ACCENT = 0xFF201438;     // text on accent fill

    // ---- Shape ----------------------------------------------------------
    public static final int RADIUS_CARD_DP = 6;
    public static final int RADIUS_CHIP_DP = 4;

    // ---- Text budget: headline + cue + labels. Paragraphs behind tap. ---
    public static final int HEADLINE_MAX_CHARS = 42, CUE_MAX_CHARS = 64, LABEL_MAX_CHARS = 24;
    public static final int KICKER_MAX_PER_SCREEN = 1, ACCENT_PRIMARIES_PER_SCREEN = 1;
    public static final double HERO_MAX_VIEWPORT = 0.32;
    public static final double PITCH_MIN_VIEWPORT = 0.38;

    public static boolean textOk(String headline, String cue) {
        return headline != null && headline.length() <= HEADLINE_MAX_CHARS
            && cue != null && cue.length() <= CUE_MAX_CHARS && !cue.contains("\n\n");
    }
    public static boolean heroOk(double frac) { return frac > 0 && frac <= HERO_MAX_VIEWPORT; }

    // ---- Gradients & glow: ALLOWED (ban removed 16 Dec 2026) ------------
    public enum Decor { GRADIENT, GLOW, SHADOW, HAIRLINE }

    /**
     * Decoration is allowed, with two guardrails that replace the old ban:
     * (a) text over a gradient must keep WCAG AA contrast at EVERY stop the
     *     text can sit on; (b) glow/gradient must never be the ONLY signal
     *     for state (selected, correct, live) — pair it with label/shape.
     */
    public static boolean decorativeAllowed(Decor decor, int textArgb, int[] gradientStops,
                                            boolean soleStateSignal) {
        if (decor == null || soleStateSignal) return false;
        if (gradientStops == null || gradientStops.length == 0) return true;
        for (int stop : gradientStops) {
            if (contrastRatio(textArgb, stop) < MIN_TEXT_CONTRAST) return false;
        }
        return true;
    }
    /** A gradient needs at least two stops; a glow is a soft accent halo, not a state. */
    public static boolean gradientOk(int[] stops) { return stops != null && stops.length >= 2; }

    // ---- Motion ----------------------------------------------------------
    // Normal motion: ease-out enter, <300ms UI, press scale .97, never scale(0).
    public static final int PRESS_MS = 140, ENTER_MS = 220, EXIT_MS = 180, SHEET_MS = 380, STAGGER_MS = 40;
    public static final double PRESS_SCALE = 0.97, ENTER_FROM_SCALE = 0.95;
    public static boolean motionOk(int ms, boolean sheet) { return ms > 0 && ms <= (sheet ? 500 : 300); }

    /** What a motion is FOR — this decides reduced-motion behaviour. */
    public enum MotionKind {
        /** Pure decoration (parallax, ambient glow pulse, staggered flourish). */
        DECORATIVE,
        /** The change IS the lesson (players move, shape shifts, arrow appears). */
        INSTRUCTIONAL,
        /** Feedback the user must perceive (correct/wrong, saved, error). */
        ESSENTIAL_FEEDBACK
    }

    /** How a change is presented. Note: there is deliberately no FADE_ONLY. */
    public enum Presentation { ANIMATED, INSTANT_CUT, STEP_THROUGH, DROPPED }

    /**
     * Reduced-motion rule (replaces "fade only", 16 Dec 2026):
     *  - DECORATIVE          -> DROPPED (no motion, no fade substitute)
     *  - INSTRUCTIONAL       -> STEP_THROUGH (instant cuts between key states;
     *                           every instructional change still shown)
     *  - ESSENTIAL_FEEDBACK  -> INSTANT_CUT (final state shown immediately)
     * Without reduced motion everything is ANIMATED as specified.
     */
    public static Presentation presentation(boolean reducedMotion, MotionKind kind) {
        if (!reducedMotion) return Presentation.ANIMATED;
        return switch (kind) {
            case DECORATIVE -> Presentation.DROPPED;
            case INSTRUCTIONAL -> Presentation.STEP_THROUGH;
            case ESSENTIAL_FEEDBACK -> Presentation.INSTANT_CUT;
        };
    }

    /** Duration under the rule above: reduced motion = 0ms, never a capped fade. */
    public static int durationMs(boolean reducedMotion, MotionKind kind, int normalMs) {
        return reducedMotion ? 0 : normalMs;
    }

    /** True when the end state must be visible even with reduced motion. */
    public static boolean changeStillShown(boolean reducedMotion, MotionKind kind) {
        return presentation(reducedMotion, kind) != Presentation.DROPPED;
    }

    // ---- Accessibility ----------------------------------------------------
    public static final int MIN_TOUCH_DP = 48;
    public static final int MIN_META_SP = 14, CUE_PITCHSIDE_MIN_SP = 20;
    public static final double MIN_TEXT_CONTRAST = 4.5;   // WCAG AA, normal text
    public static final double MIN_LARGE_CONTRAST = 3.0;  // WCAG AA, large text / UI
    /** Layouts must survive system font scaling up to this factor (sp text, wrap-content heights). */
    public static final double MAX_FONT_SCALE_SUPPORTED = 2.0;
    public static final int[] WEIGHTS = {400, 500};
    public static final int DISPLAY_SP = 34, HEADLINE_SP = 24, BODY_SP = 16, LABEL_SP = 14, NUMERAL_SP = 40;

    public static boolean touchOk(int widthDp, int heightDp) {
        return widthDp >= MIN_TOUCH_DP && heightDp >= MIN_TOUCH_DP;
    }
    /** Text containers: sp sizes only, never fixed-height (clips at large font scale). */
    public static boolean textContainerOk(boolean usesSp, boolean fixedHeight) {
        return usesSp && !fixedHeight;
    }

    /** WCAG 2.x contrast ratio between two ARGB colours (alpha ignored). */
    public static double contrastRatio(int argbA, int argbB) {
        double la = relativeLuminance(argbA), lb = relativeLuminance(argbB);
        double hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }
    static double relativeLuminance(int argb) {
        double r = channel((argb >> 16) & 0xFF), g = channel((argb >> 8) & 0xFF), b = channel(argb & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }
    private static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
    public static boolean textContrastOk(int fg, int bg) { return contrastRatio(fg, bg) >= MIN_TEXT_CONTRAST; }
    public static boolean largeContrastOk(int fg, int bg) { return contrastRatio(fg, bg) >= MIN_LARGE_CONTRAST; }

    // ---- Photos: licensed only, unverified hidden (unchanged) ------------
    public record PhotoSlot(String meaning, String person, boolean licenceVerified) {
        public boolean show() { return licenceVerified; }
    }
    public static final PhotoSlot[] SLOTS = {
        new PhotoSlot("Build the game.", "Guardiola", false),
        new PhotoSlot("Press with conviction.", "Klopp", false),
        new PhotoSlot("See it first.", "Cruyff", false),
        new PhotoSlot("Study everything.", "Bielsa", false),
        new PhotoSlot("Build the week.", "Arsenal", false)};

    // ---- Navigation: plain labels, one home each (unchanged) -------------
    public static final String[] NAV = {"Heute", "Analyse", "My team", "Plan", "Coach K"};
    public static boolean navOk(String[] n) {
        if (n == null || n.length != NAV.length) return false;
        for (int i = 0; i < NAV.length; i++) if (!NAV[i].equals(n[i])) return false;
        return true;
    }
}
