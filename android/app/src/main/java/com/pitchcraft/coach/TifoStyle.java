package com.pitchcraft.coach;

/**
 * Public geometry contract for the Tifo-style pitch drawing, for every pitch view in the app
 * (Study, lessons, tactical board). Pure Java, no Android classes, so any package can call it.
 *
 * <p>Rules: all lengths are dp on the pitch canvas. Arrowheads are two barbs at 30 degrees, drawn
 * in the line's own colour and alpha. Dot and ring sizes follow the functions below. Colours are
 * not part of this contract: they come from the theme tokens, so accent palettes can change them.
 *
 * <p>Original geometry only. This never copies another publisher's frame, image or logo.
 * Behaviour is pinned by {@code TifoStyleTest}; the drawn result is checked on a device.
 */
public final class TifoStyle {
    private TifoStyle() {
    }

    /** Arrowhead barb length in dp. */
    public static final float ARROW_BARB_DP = TifoDiagram.ARROW_BARB_DP;
    /** Arrowhead half-angle in degrees. */
    public static final double ARROW_HALF_ANGLE_DEG = TifoDiagram.ARROW_HALF_ANGLE_DEG;

    /**
     * End points of the two arrowhead barbs for a line from (x1, y1) to (x2, y2), returned as
     * {bx1, by1, bx2, by2}. A zero-length line returns both barbs at the tip.
     */
    public static double[] arrowBarbs(double x1, double y1, double x2, double y2) {
        return TifoDiagram.arrowBarbs(x1, y1, x2, y2, ARROW_BARB_DP, ARROW_HALF_ANGLE_DEG);
    }

    /** Node radius in dp: 3 dp for the fewest passes, up to 8 dp for the most. */
    public static float nodeRadiusDp(int passes, int maxPasses) {
        return TifoDiagram.nodeRadiusDp(passes, maxPasses);
    }

    /** Edge width in dp: 1 to 3 dp, relative to the heaviest edge. */
    public static float edgeWidthDp(int count, int maxEdge) {
        return TifoDiagram.edgeWidthDp(count, maxEdge);
    }

    /** Ring radius in dp around a dot: the dot radius plus the standard gap. */
    public static float ringRadiusDp(float dotRadiusDp) {
        return TifoDiagram.ringRadiusDp(dotRadiusDp);
    }

    /** Control point for a bowed route arrow; see {@code TifoDiagram.curveControl}. */
    public static double[] curveControl(double x1, double y1, double x2, double y2, double bow) {
        return TifoDiagram.curveControl(x1, y1, x2, y2, bow);
    }

    /** Segment trimmed to stop at node rings; see {@code TifoDiagram.trimEnds}. */
    public static double[] trimEnds(double x1, double y1, double x2, double y2,
                                    double startTrim, double endTrim) {
        return TifoDiagram.trimEnds(x1, y1, x2, y2, startTrim, endTrim);
    }
}
