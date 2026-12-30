package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

/**
 * Whiteboard-diagram geometry for the Study pitch (Tifo style, 4 Dec 2026).
 *
 * <p>The owner loves Tifo Football's visual language — flat vector illustration, simple
 * shapes, a minimal palette, chalkboard/whiteboard pitch diagrams with arrows and dots,
 * clean typography — and asked for it in the app. This class is that style, in code:
 * original geometry drawn by {@link StudyPitchView} on the Canvas, never a copied
 * frame, never an image, never Tifo's logo or branding. The StatsBomb data underneath
 * is unchanged; only how the diagrams are drawn changes. Pure Java, no Android
 * classes, covered by a plain JUnit test ({@code TifoDiagramTest}).
 */
final class TifoDiagram {
    /** Arrowhead spread: each barb leaves the tip 30 degrees off the line. */
    static final double ARROW_HALF_ANGLE_DEG = 30.0;
    /** Arrowhead size on the pitch canvas, in dp. */
    static final float ARROW_BARB_DP = 5f;
    /** Ring around a dot (network node, finished chance), in dp beyond the dot. */
    static final float RING_GAP_DP = 2f;

    // R9 premium tokens (additive; pinned geometry above unchanged):
    /** Broadcast gold for the one highlighted route/node. */
    static final int HIGHLIGHT = PremiumUi.GOLD;
    /** Deep plate behind the whiteboard diagram. */
    static final int PLATE = PremiumUi.DEEP;
    /** Halo ring gap around the highlighted node, in dp. */
    static final float HALO_GAP_DP = 4f;

    private TifoDiagram() {
    }

    /**
     * Arrowhead barbs for a line from (x1, y1) to (x2, y2): {@code {ax1, ay1, ax2, ay2}},
     * the two barb endpoints. Each barb is {@code barbLen} long, leaves the tip at
     * {@code halfAngleDeg} from the line, and points back towards the start — so the
     * arrow reads as direction, the way a whiteboard arrow does. A zero-length line
     * has no direction; both barbs collapse onto the tip. A non-positive barb length
     * draws nothing, so it collapses the same way.
     */
    static double[] arrowBarbs(double x1, double y1, double x2, double y2,
                               double barbLen, double halfAngleDeg) {
        double dx = x2 - x1, dy = y2 - y1;
        double len = Math.hypot(dx, dy);
        if (len == 0 || barbLen <= 0) return new double[]{x2, y2, x2, y2};
        double ux = dx / len, uy = dy / len;
        double a = Math.toRadians(halfAngleDeg);
        double cos = Math.cos(a), sin = Math.sin(a);
        // The barb direction is the travel direction rotated by +a / -a, stepped back from the tip.
        double bx1 = x2 - barbLen * (ux * cos - uy * sin);
        double by1 = y2 - barbLen * (ux * sin + uy * cos);
        double bx2 = x2 - barbLen * (ux * cos + uy * sin);
        double by2 = y2 - barbLen * (-ux * sin + uy * cos);
        return new double[]{bx1, by1, bx2, by2};
    }

    /**
     * Pass-network node radius in dp: 3 dp for a one-pass player, growing to 8 dp for
     * the most-used passer, so the hub of the network is the biggest dot on the board.
     */
    static float nodeRadiusDp(int passes, int maxPasses) {
        if (maxPasses <= 0) return 3f;
        // Area, not radius, grows with volume (sqrt): a hub reads bigger without
        // swallowing its neighbours, and a mid-volume node stays legible.
        double f = Math.min(1.0, Math.max(0, passes) / (double) maxPasses);
        return (float) (3.0 + 5.0 * Math.sqrt(f));
    }

    /**
     * Pass-network edge width in dp: 1 dp for a once-used link, growing to 3 dp for
     * the most-used link, so the thickest line is the team's favourite route.
     */
    static float edgeWidthDp(int count, int maxEdge) {
        if (maxEdge <= 0) return 1f;
        double f = Math.min(1.0, Math.max(0, count) / (double) maxEdge);
        return (float) (1.0 + 2.0 * Math.sqrt(f));
    }

    /**
     * Quadratic control point for a board route arrow: the midpoint pushed
     * perpendicular by {@code bow} of the chord length (clamped 0..0.35), so a
     * delivery/run reads as a flight path, not a ruler line. Sign of bow picks
     * the side. Zero-length chord returns the tip.
     */
    static double[] curveControl(double x1, double y1, double x2, double y2, double bow) {
        double dx = x2 - x1, dy = y2 - y1;
        double len = Math.hypot(dx, dy);
        if (len == 0) return new double[]{x2, y2};
        double b = Math.max(-0.35, Math.min(0.35, bow));
        return new double[]{(x1 + x2) / 2.0 - dy * b, (y1 + y2) / 2.0 + dx * b};
    }

    /** Arrowhead barbs along the curve tangent at the tip (control -> tip). */
    static double[] curveBarbs(double cx, double cy, double x2, double y2,
                               double barbLen, double halfAngleDeg) {
        return arrowBarbs(cx, cy, x2, y2, barbLen, halfAngleDeg);
    }

    /**
     * Segment trimmed by {@code startTrim}/{@code endTrim} along its length, so a
     * network edge stops at the node ring instead of crossing the disc. Trims are
     * capped at 45% of the length each; a degenerate segment returns itself.
     * Returns {x1, y1, x2, y2}.
     */
    static double[] trimEnds(double x1, double y1, double x2, double y2,
                             double startTrim, double endTrim) {
        double dx = x2 - x1, dy = y2 - y1;
        double len = Math.hypot(dx, dy);
        if (len == 0) return new double[]{x1, y1, x2, y2};
        double ux = dx / len, uy = dy / len;
        double a = Math.max(0, Math.min(0.45 * len, startTrim));
        double b = Math.max(0, Math.min(0.45 * len, endTrim));
        return new double[]{x1 + ux * a, y1 + uy * a, x2 - ux * b, y2 - uy * b};
    }

    /** Label centre x clamped so centred text of {@code textWidth} stays in [left, right]. */
    static double clampLabelCentre(double cx, double textWidth, double left, double right) {
        double half = Math.max(0, textWidth) / 2.0;
        if (right - left <= textWidth) return (left + right) / 2.0;
        return Math.max(left + half, Math.min(right - half, cx));
    }

    /** Ring radius in dp around a dot of {@code dotRadiusDp} — the ring clears the dot. */
    static float ringRadiusDp(float dotRadiusDp) {
        return dotRadiusDp + RING_GAP_DP;
    }
}
