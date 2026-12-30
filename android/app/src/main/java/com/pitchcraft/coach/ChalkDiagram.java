package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

/**
 * Chalkboard-diagram geometry and tokens for the Planning language (5 Dec 2026).
 *
 * <p>The coach's own board — GameLab and the tactical board — is drawn as a
 * chalkboard: flat green, chalk lines, magnets, handwriting. This class is that
 * language, in code: pure geometry and numbers drawn by {@link TacticalPitch},
 * {@link GameLabView} and {@link PitchBoardView} on the Canvas, never a copied
 * image, never a bitmap texture. Pure Java, no Android classes, covered by a
 * plain JUnit test ({@code ChalkDiagramTest}) — the same pattern as
 * {@link TifoDiagram} for the Explaining language.
 *
 * <p>Chalk is a treatment of lines, not a texture asset (spec §1.5): alpha and
 * width only. No wobble or jitter — geometry stays exact and testable, so a
 * chalk arrow drawn twice is the same arrow. No chalk on numbers: counts and
 * shirt numbers are always flat, crisp type.
 *
 * <p>Values are the spec's (SPEC-2026-12-05.md §1, §4). The colour literals
 * below duplicate the live tokens and must match them — see
 * {@code ChalkTokenParityTest}, which pins the equality against the instrument
 * tokens in {@link PremiumUi} and the live pitch in {@link TrequoTheme}.
 */
final class ChalkDiagram {
    // -- shared colours (§1.1). Must match the live tokens (see class Javadoc).
    /** Chalk cream — chalk lines, chalk rings, chalk labels. */
    static final int CHALK = PremiumUi.INSTRUMENT_CHALK;
    /** Secondary chalk — quiet strokes on the dark board (9.20:1) and on the green (5.59:1). */
    static final int CHALK_MUTED = PremiumUi.INSTRUMENT_CHALK_MUTED;
    /** The one mark gold: the instrument's own light gold (5.31:1 on the green). */
    static final int DIAGRAM_GOLD = PremiumUi.DIAGRAM_GOLD;
    /** Flat plate behind any diagram that is not itself a green pitch: the dark instrument board. */
    static final int DIAGRAM_BOARD = PremiumUi.INSTRUMENT_BOARD;
    /** The one green pitch surface (flat chalkboard fill). */
    static final int PITCH_GREEN = PremiumUi.PITCH_A;
    /** Pitch surround / chalkboard surround. */
    static final int PITCH_SURROUND = PremiumUi.PITCH_SURROUND;

    // -- chalk alpha (§1.5): cream strokes at alpha 180-220; routes at 200.
    static final int CHALK_ALPHA_MIN = 180;
    static final int CHALK_ALPHA_MAX = 220;
    /** Alpha of chalk pitch lines and user-drawn routes. */
    static final int CHALK_ALPHA = 200;
    /** Zone fill alpha (out of 255) in the principle's tactical colour (§4.2). */
    static final int ZONE_FILL_ALPHA = 40;

    // -- chalk widths in dp (§1.2, §1.3, §4.2, §4.5).
    /** Pitch lines: 1.5-2 dp. */
    static final float PITCH_LINE_WIDTH_MIN_DP = 1.5f;
    static final float PITCH_LINE_WIDTH_MAX_DP = 2f;
    /** Pitch lines as drawn: the middle of the 1.5-2 dp range. */
    static final float PITCH_LINE_WIDTH_DP = 1.75f;
    /** User-drawn routes and principle arrows: 2-3 dp. */
    static final float ROUTE_WIDTH_MIN_DP = 2f;
    static final float ROUTE_WIDTH_MAX_DP = 3f;
    /** Routes as drawn: the middle of the 2-3 dp range. */
    static final float ROUTE_WIDTH_DP = 2.5f;
    /** Movement traces (magnet home to effective position): 1.5 dp. */
    static final float TRACE_WIDTH_DP = 1.5f;
    /** Principle-zone outline: 1.5 dp. */
    static final float ZONE_OUTLINE_WIDTH_DP = 1.5f;
    /** Centre spot: 1.5 dp (§1.2). */
    static final float CENTRE_SPOT_DP = 1.5f;

    // -- magnets (§1.4, §4.3) and touch (§1.6).
    /** Minimum on-screen magnet radius: 10 dp (touch + legibility). */
    static final float MAGNET_MIN_RADIUS_DP = 10f;
    /** Selected magnet ring: radius x 1.25, 2.5 dp cream stroke. */
    static final float MAGNET_SELECTED_RING_SCALE = 1.25f;
    static final float MAGNET_SELECTED_RING_WIDTH_DP = 2.5f;
    /** Minimum hit area is 48 dp across, so a 24 dp hit radius. */
    static final float HIT_RADIUS_DP = 24f;

    // -- handwriting (§4.4) and the legibility floor (§1.6, §4.5).
    /** Handwriting: 14 sp for labels, 12 sp for annotations, never below 12 sp. */
    static final float HANDWRITING_LABEL_SP = 14f;
    static final float HANDWRITING_NOTE_SP = 12f;
    /** No diagram text below 11 sp. */
    static final float MIN_TEXT_SP = 11f;

    // R9 premium frame tokens (additive; pinned geometry above unchanged):
    /** Broadcast frame radius around a diagram plate. */
    static final float FRAME_RADIUS_DP = 18f;
    /** Gold lower-third tick on the frame. */
    static final float FRAME_TICK_W_DP = 28f;
    static final float FRAME_TICK_H_DP = 3f;
    /** Diagram headline size when a title sits over the board. */
    static final float HEADLINE_SP = 32f;

    private ChalkDiagram() {
    }

    /**
     * Filled triangular arrowhead for a drawn line from (x1, y1) to (x2, y2):
     * {@code {tipX, tipY, base1X, base1Y, base2X, base2Y}}. A drawn arrow reads
     * as drawn, distinct from the open barbs of shown direction (§1.7 rule 3).
     *
     * <p>Length is {@code max(6 dp, 2.5 x strokeWidth)} and the half-base is
     * {@code 0.45 x length}, in the same units as the inputs (dp or px — the
     * caller converts once, with one density). Same colour and alpha as the
     * line. A zero-length line has no direction; the triangle collapses onto
     * the tip. A non-positive stroke width still gets the 6 dp minimum head.
     */
    static double[] filledArrowhead(double x1, double y1, double x2, double y2,
                                    double strokeWidth) {
        return filledArrowhead(x1, y1, x2, y2, strokeWidth, 6.0);
    }

    /**
     * Same as {@link #filledArrowhead(double, double, double, double, double)},
     * but the minimum head length is given in the caller's units — so a view
     * drawing in px passes {@code dp(6)} instead of the bare 6 dp.
     */
    static double[] filledArrowhead(double x1, double y1, double x2, double y2,
                                    double strokeWidth, double minLength) {
        double len = arrowheadLength(strokeWidth, minLength);
        double dx = x2 - x1, dy = y2 - y1;
        double seg = Math.hypot(dx, dy);
        if (seg == 0) return new double[]{x2, y2, x2, y2, x2, y2};
        double ux = dx / seg, uy = dy / seg;
        double halfBase = arrowheadHalfBase(len);
        double cx = x2 - len * ux, cy = y2 - len * uy;
        double nx = -uy, ny = ux;
        return new double[]{x2, y2,
                cx + halfBase * nx, cy + halfBase * ny,
                cx - halfBase * nx, cy - halfBase * ny};
    }

    /**
     * Arrowhead length for a line of the given stroke width:
     * {@code max(6 dp, 2.5 x strokeWidth)} (§1.3).
     */
    static double arrowheadLength(double strokeWidth) {
        return arrowheadLength(strokeWidth, 6.0);
    }

    /** Arrowhead length with an explicit minimum, in the caller's units. */
    static double arrowheadLength(double strokeWidth, double minLength) {
        return Math.max(minLength, 2.5 * strokeWidth);
    }

    /** Arrowhead half-base for a head of the given length: {@code 0.45 x length} (§1.3). */
    static double arrowheadHalfBase(double length) {
        return 0.45 * length;
    }

    /**
     * Magnet radius on screen: the drawn radius, floored at 10 dp (§4.3).
     * A radius below the floor is a legibility failure, not a smaller magnet.
     */
    static float magnetRadiusDp(float drawnRadiusDp) {
        return Math.max(MAGNET_MIN_RADIUS_DP, drawnRadiusDp);
    }

    /**
     * Hit-test radius for a magnet of the given drawn radius: at least 24 dp,
     * so the hit area is at least 48 dp across (§1.6). The drawn radius stays
     * what it is; only the hit area grows.
     */
    static float hitRadiusDp(float drawnRadiusDp) {
        return Math.max(HIT_RADIUS_DP, drawnRadiusDp);
    }

    /** Chalk alpha clamped to the 180-220 range (§1.5). */
    static int clampChalkAlpha(int alpha) {
        return Math.max(CHALK_ALPHA_MIN, Math.min(CHALK_ALPHA_MAX, alpha));
    }

    /**
     * Zone fill alpha for a draw alpha {@code a} (0-255): the flat 40/255 fill
     * (§4.2), scaled by the draw alpha so a draft zone stays fainter.
     */
    static int zoneFillAlpha(int a) {
        return Math.round(ZONE_FILL_ALPHA * Math.max(0, Math.min(255, a)) / 255f);
    }

    /**
     * WCAG contrast ratio between two ARGB colours (alpha ignored — the colours
     * are used opaque on the pitch). Standard relative-luminance formula, the
     * same formula the spec's §1.6 table was computed with.
     */
    static double contrastRatio(int fg, int bg) {
        double l1 = relativeLuminance(fg);
        double l2 = relativeLuminance(bg);
        double hi = Math.max(l1, l2), lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    /** True when the pair meets WCAG AA for normal text (4.5:1). */
    static boolean passesAaText(int fg, int bg) {
        return contrastRatio(fg, bg) >= 4.5;
    }

    private static double relativeLuminance(int color) {
        double r = linearise((color >> 16) & 0xFF);
        double g = linearise((color >> 8) & 0xFF);
        double b = linearise(color & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearise(int channel) {
        double c = channel / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    // -- Piece A (PR #25, merged to main) geometry vocabulary, kept alongside the
    // chalkboard skin's names above: same values, the names Piece A's tests pin.
    /** Pitch lines on the chalkboard: cream, 1.5–2 dp, alpha 180–220 (spec §4.1). */
    static final float PITCH_LINE_DP_MIN = 1.5f;
    static final float PITCH_LINE_DP_MAX = 2f;
    /** Routes the user draws: cream, 2–3 dp, alpha 200 (spec §4.2). */
    static final float ROUTE_DP_MIN = 2f;
    static final float ROUTE_DP_MAX = 3f;
    static final int ROUTE_ALPHA = 200;
    /** Second, fainter dust pass of the same stroke: alpha 60–90, same path, no offset. */
    static final int CHALK_DUST_ALPHA_MIN = 60;
    static final int CHALK_DUST_ALPHA_MAX = 90;
    /** Principle-zone outline and movement traces (spec §4.2). */
    static final float ZONE_OUTLINE_DP = 1.5f;
    static final float TRACE_DP = 1.5f;
    static final int TRACE_ALPHA = 200;
    /** Selected magnet ring: r × 1.25, 2.5 dp cream stroke (spec §1.4). */
    static final float MAGNET_SELECTED_RING_FACTOR = 1.25f;
    static final float MAGNET_SELECTED_RING_DP = 2.5f;
    /** Filled-triangle arrowhead: length = max(6 dp, 2.5 × strokeWidth), half-base = 0.45 × length. */
    static final float ARROW_MIN_LENGTH_DP = 6f;
    static final float ARROW_LENGTH_FACTOR = 2.5f;
    static final float ARROW_HALF_BASE_FACTOR = 0.45f;

    /** Arrowhead length in dp for a stroke of {@code strokeWidthDp} — the head's scale. */
    static double arrowLengthDp(double strokeWidthDp) {
        return arrowheadLength(strokeWidthDp);
    }

    /** Selected-magnet ring radius in dp for a magnet of {@code radiusDp} — r × 1.25. */
    static float selectedRingRadiusDp(float radiusDp) {
        return radiusDp * MAGNET_SELECTED_RING_FACTOR;
    }
}
