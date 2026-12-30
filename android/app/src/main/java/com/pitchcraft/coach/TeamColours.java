package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Kit-colour team assignment for detected players. Each person's torso colour is the mean RGB of a band across
 * the middle of the box. Two colours are found by k-means (k = 2, deterministic start), and a colour far from
 * both clusters is marked as an outlier (referee or goalkeeper). Pure Java.
 */
final class TeamColours {
    static final int TEAM_A = 0;
    static final int TEAM_B = 1;
    static final int OUTLIER = 2;
    static final int NONE = -1;

    /** Fewer valid colours than this and no two-team split is attempted. */
    static final int MIN_SAMPLES = 4;
    private static final int ITERATIONS = 20;
    /** A colour is an outlier when it is further than this from its centre, and than twice the cluster median. */
    private static final double OUTLIER_MIN_DIST = 40.0;
    private static final double OUTLIER_MEDIAN_FACTOR = 2.0;

    private TeamColours() { }

    /**
     * Mean RGB (0-255) of the torso band of a box (x1, y1, x2, y2 in frame pixels) in an interleaved RGB frame of
     * width w and height h: x within centre +- 0.2 width, y from 25% to 55% of the box height. Null if empty.
     */
    static double[] torsoMean(int[] rgb, int w, int h, double[] box) {
        double cx = (box[0] + box[2]) / 2.0;
        double bw = box[2] - box[0];
        double bh = box[3] - box[1];
        int xa = (int) Math.max(0, Math.floor(cx - 0.2 * bw));
        int xb = (int) Math.min(w, Math.ceil(cx + 0.2 * bw));
        int ya = (int) Math.max(0, Math.floor(box[1] + 0.25 * bh));
        int yb = (int) Math.min(h, Math.ceil(box[1] + 0.55 * bh));
        if (xb <= xa || yb <= ya) return null;
        double r = 0, g = 0, b = 0;
        long n = 0;
        for (int y = ya; y < yb; y++) {
            for (int x = xa; x < xb; x++) {
                int i = (y * w + x) * 3;
                r += rgb[i];
                g += rgb[i + 1];
                b += rgb[i + 2];
                n++;
            }
        }
        return new double[] {r / n, g / n, b / n};
    }

    /**
     * Labels each colour TEAM_A, TEAM_B, OUTLIER, or NONE (no colour, or too few colours to split).
     * Deterministic for the same input.
     */
    static int[] assign(List<double[]> colours) {
        int n = colours.size();
        int[] labels = new int[n];
        Arrays.fill(labels, NONE);
        List<Integer> valid = new ArrayList<>();
        for (int i = 0; i < n; i++) if (colours.get(i) != null) valid.add(i);
        if (valid.size() < MIN_SAMPLES) return labels;

        double[] mean = new double[3];
        for (int i : valid) for (int c = 0; c < 3; c++) mean[c] += colours.get(i)[c] / valid.size();
        double[] c0 = farthest(colours, valid, mean);
        double[] c1 = farthest(colours, valid, c0);
        double[][] centres = {c0, c1};
        int[] member = new int[n];
        for (int it = 0; it < ITERATIONS; it++) {
            for (int i : valid) member[i] = dist(colours.get(i), centres[0]) <= dist(colours.get(i), centres[1]) ? 0 : 1;
            for (int k = 0; k < 2; k++) {
                double[] m = new double[3];
                int cnt = 0;
                for (int i : valid) {
                    if (member[i] != k) continue;
                    cnt++;
                    for (int c = 0; c < 3; c++) m[c] += colours.get(i)[c];
                }
                if (cnt > 0) {
                    for (int c = 0; c < 3; c++) m[c] /= cnt;
                    centres[k] = m;
                }
            }
        }
        for (int k = 0; k < 2; k++) {
            List<Double> d = new ArrayList<>();
            for (int i : valid) if (member[i] == k) d.add(dist(colours.get(i), centres[k]));
            double median = median(d);
            double limit = Math.max(OUTLIER_MIN_DIST, OUTLIER_MEDIAN_FACTOR * median);
            for (int i : valid) {
                if (member[i] != k) continue;
                double di = dist(colours.get(i), centres[k]);
                labels[i] = di > limit ? OUTLIER : (k == 0 ? TEAM_A : TEAM_B);
            }
        }
        return labels;
    }

    /** Distance between the two team centres after {@link #assign}, or 0 when there are not two teams. */
    static double centreGap(List<double[]> colours, int[] labels) {
        double[][] sum = new double[2][3];
        int[] cnt = new int[2];
        for (int i = 0; i < labels.length; i++) {
            int k = labels[i] == TEAM_A ? 0 : labels[i] == TEAM_B ? 1 : -1;
            if (k < 0) continue;
            cnt[k]++;
            for (int c = 0; c < 3; c++) sum[k][c] += colours.get(i)[c];
        }
        if (cnt[0] == 0 || cnt[1] == 0) return 0;
        double[] a = new double[3];
        double[] b = new double[3];
        for (int c = 0; c < 3; c++) {
            a[c] = sum[0][c] / cnt[0];
            b[c] = sum[1][c] / cnt[1];
        }
        return dist(a, b);
    }

    private static double[] farthest(List<double[]> colours, List<Integer> valid, double[] from) {
        double best = -1;
        double[] pick = colours.get(valid.get(0));
        for (int i : valid) {
            double d = dist(colours.get(i), from);
            if (d > best) {
                best = d;
                pick = colours.get(i);
            }
        }
        return pick.clone();
    }

    private static double dist(double[] a, double[] b) {
        double s = 0;
        for (int c = 0; c < 3; c++) s += (a[c] - b[c]) * (a[c] - b[c]);
        return Math.sqrt(s);
    }

    private static double median(List<Double> v) {
        if (v.isEmpty()) return 0;
        List<Double> s = new ArrayList<>(v);
        java.util.Collections.sort(s);
        int m = s.size() / 2;
        return s.size() % 2 == 1 ? s.get(m) : (s.get(m - 1) + s.get(m)) / 2.0;
    }
}
