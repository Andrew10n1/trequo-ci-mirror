package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Tiling for large frames: crop origins that cover the frame, box shifting, and class-agnostic NMS.
 * Pure logic, no Android. Port of trackproto/refine.py. The detector itself is not in this class.
 */
final class DetectorTiling {
    private DetectorTiling() { }

    /** A detection: box x1, y1, x2, y2 in frame pixels, and a score. */
    static final class Det {
        final double[] box;
        final double score;
        Det(double[] box, double score) { this.box = box; this.score = score; }
    }

    /** Top-left corners of tileW x tileH crops covering a width x height frame; the last crop touches the edge. */
    static List<int[]> origins(int width, int height, int tileW, int tileH) {
        int[] xs = width <= tileW ? new int[]{0} : new int[]{0, width - tileW};
        int[] ys = height <= tileH ? new int[]{0} : new int[]{0, height - tileH};
        List<int[]> out = new ArrayList<>();
        for (int y : ys) for (int x : xs) out.add(new int[]{x, y});
        return out;
    }

    static double iou(double[] a, double[] b) { return TrackerBoxKalman.iou(a, b); }

    /** Greedy NMS: highest score first, keep a box only if it overlaps no kept box above thr. */
    static List<Det> nms(List<Det> dets, double thr) {
        List<Det> sorted = new ArrayList<>(dets);
        Collections.sort(sorted, new Comparator<Det>() {
            @Override public int compare(Det a, Det b) { return Double.compare(b.score, a.score); }
        });
        List<Det> keep = new ArrayList<>();
        for (Det d : sorted) {
            boolean ok = true;
            for (Det k : keep) if (iou(d.box, k.box) >= thr) { ok = false; break; }
            if (ok) keep.add(d);
        }
        return keep;
    }

    /** Shifts one tile's boxes from crop to frame coordinates. */
    static List<Det> shift(List<Det> tileDets, int x0, int y0) {
        List<Det> out = new ArrayList<>();
        for (Det d : tileDets) {
            out.add(new Det(new double[]{d.box[0] + x0, d.box[1] + y0, d.box[2] + x0, d.box[3] + y0}, d.score));
        }
        return out;
    }
}
