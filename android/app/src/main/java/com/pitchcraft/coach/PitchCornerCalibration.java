package com.pitchcraft.coach;

/**
 * Pitch-corner calibration for the tracker (R17, R18). The coach marks the four corners of the playing area
 * as they appear in a video frame. This class solves the homography from frame coordinates to pitch metres,
 * maps points both ways, and rejects corner sets that cannot describe a pitch. Pure logic.
 *
 * <p>Frame points are normalised: x and y run from 0 to 1 across the frame. Corners are given in this order:
 * top-left, top-right, bottom-right, bottom-left, as seen on screen.
 */
final class PitchCornerCalibration {

    /** Standard pitch used as the target space, in metres. */
    static final double PITCH_LENGTH_M = 105.0;
    static final double PITCH_WIDTH_M = 68.0;

    /** Smallest quadrilateral area, in normalised frame units, that counts as a visible pitch. */
    static final double MIN_AREA = 0.02;

    private final double[] h; // row-major 3x3, frame -> pitch
    private final double[] inv; // row-major 3x3, pitch -> frame
    final double[] corners; // 8 values: x0,y0,x1,y1,x2,y2,x3,y3 (normalised)

    private PitchCornerCalibration(double[] corners, double[] h, double[] inv) {
        this.corners = corners;
        this.h = h;
        this.inv = inv;
    }

    /** Builds a calibration from 8 normalised corner values, or returns null when the corners are not usable. */
    static PitchCornerCalibration fromCorners(double[] c) {
        if (c == null || c.length != 8) return null;
        for (double v : c) {
            if (Double.isNaN(v) || Double.isInfinite(v) || v < 0.0 || v > 1.0) return null;
        }
        if (!isConvexQuad(c) || quadArea(c) < MIN_AREA) return null;

        // Target: the pitch corners in the same order.
        double[] target = {0, 0, PITCH_LENGTH_M, 0, PITCH_LENGTH_M, PITCH_WIDTH_M, 0, PITCH_WIDTH_M};
        double[] h = solveHomography(c, target);
        if (h == null) return null;
        double[] inv = invert3(h);
        if (inv == null) return null;
        return new PitchCornerCalibration(c.clone(), h, inv);
    }

    /** Maps a normalised frame point to pitch metres. Returns null if the point maps to infinity. */
    double[] frameToPitch(double x, double y) {
        return apply(h, x, y);
    }

    /** Maps a pitch point in metres back to normalised frame coordinates. */
    double[] pitchToFrame(double px, double py) {
        return apply(inv, px, py);
    }

    /** True when a normalised frame point lies inside the calibrated pitch. */
    boolean containsFramePoint(double x, double y) {
        double[] p = frameToPitch(x, y);
        if (p == null) return false;
        return p[0] >= 0 && p[0] <= PITCH_LENGTH_M && p[1] >= 0 && p[1] <= PITCH_WIDTH_M;
    }

    // ---- geometry ----

    private static double[] apply(double[] m, double x, double y) {
        double w = m[6] * x + m[7] * y + m[8];
        if (Math.abs(w) < 1e-12) return null;
        return new double[]{(m[0] * x + m[1] * y + m[2]) / w, (m[3] * x + m[4] * y + m[5]) / w};
    }

    /** Shoelace area of the quadrilateral. */
    static double quadArea(double[] c) {
        double sum = 0;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            sum += c[2 * i] * c[2 * j + 1] - c[2 * j] * c[2 * i + 1];
        }
        return Math.abs(sum) / 2.0;
    }

    /** Convex and non-degenerate: every turn has the same sign and none is zero. */
    static boolean isConvexQuad(double[] c) {
        int sign = 0;
        for (int i = 0; i < 4; i++) {
            int a = i, b = (i + 1) % 4, d = (i + 2) % 4;
            double cross = (c[2 * b] - c[2 * a]) * (c[2 * d + 1] - c[2 * b + 1])
                    - (c[2 * b + 1] - c[2 * a + 1]) * (c[2 * d] - c[2 * b]);
            if (Math.abs(cross) < 1e-9) return false;
            int s = cross > 0 ? 1 : -1;
            if (sign == 0) sign = s;
            else if (sign != s) return false;
        }
        return true;
    }

    /**
     * Direct linear transform with h33 fixed to 1: solves the 8 equations for the four point pairs with
     * Gaussian elimination and partial pivoting. Returns row-major 3x3, or null when the system is singular.
     */
    static double[] solveHomography(double[] src, double[] dst) {
        double[][] a = new double[8][9];
        for (int i = 0; i < 4; i++) {
            double x = src[2 * i], y = src[2 * i + 1];
            double u = dst[2 * i], v = dst[2 * i + 1];
            a[2 * i] = new double[]{x, y, 1, 0, 0, 0, -u * x, -u * y, u};
            a[2 * i + 1] = new double[]{0, 0, 0, x, y, 1, -v * x, -v * y, v};
        }
        for (int col = 0; col < 8; col++) {
            int pivot = col;
            for (int r = col + 1; r < 8; r++) {
                if (Math.abs(a[r][col]) > Math.abs(a[pivot][col])) pivot = r;
            }
            if (Math.abs(a[pivot][col]) < 1e-12) return null;
            double[] tmp = a[col];
            a[col] = a[pivot];
            a[pivot] = tmp;
            for (int r = 0; r < 8; r++) {
                if (r == col) continue;
                double f = a[r][col] / a[col][col];
                for (int k = col; k < 9; k++) a[r][k] -= f * a[col][k];
            }
        }
        double[] h = new double[9];
        for (int i = 0; i < 8; i++) h[i] = a[i][8] / a[i][i];
        h[8] = 1.0;
        return h;
    }

    static double[] invert3(double[] m) {
        double det = m[0] * (m[4] * m[8] - m[5] * m[7])
                - m[1] * (m[3] * m[8] - m[5] * m[6])
                + m[2] * (m[3] * m[7] - m[4] * m[6]);
        if (Math.abs(det) < 1e-12) return null;
        double[] r = new double[9];
        r[0] = (m[4] * m[8] - m[5] * m[7]) / det;
        r[1] = (m[2] * m[7] - m[1] * m[8]) / det;
        r[2] = (m[1] * m[5] - m[2] * m[4]) / det;
        r[3] = (m[5] * m[6] - m[3] * m[8]) / det;
        r[4] = (m[0] * m[8] - m[2] * m[6]) / det;
        r[5] = (m[2] * m[3] - m[0] * m[5]) / det;
        r[6] = (m[3] * m[7] - m[4] * m[6]) / det;
        r[7] = (m[1] * m[6] - m[0] * m[7]) / det;
        r[8] = (m[0] * m[4] - m[1] * m[3]) / det;
        return r;
    }
}
