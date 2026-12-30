package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Constant-velocity Kalman tracker for boxes with Hungarian matching on 1 - IoU. Pure logic, no Android.
 * Port of trackproto/refine.py (track_kalman, without the kit-colour term, which changed ID switches by 1 to 2).
 * Each of centre x, centre y, width and height has its own 2-state filter, so the cross terms are zero.
 */
final class TrackerBoxKalman {
    static final double PROCESS_Q = 0.5;
    static final double MEASURE_R = 4.0;

    /** One visible or coasting track. Boxes are x1, y1, x2, y2 in pixels. */
    static final class Track {
        final int id;
        final Axis[] axes = new Axis[4];
        int miss;

        Track(int id, double[] box) {
            this.id = id;
            double cx = (box[0] + box[2]) / 2.0, cy = (box[1] + box[3]) / 2.0;
            double w = box[2] - box[0], h = box[3] - box[1];
            double[] z = {cx, cy, w, h};
            for (int a = 0; a < 4; a++) axes[a] = new Axis(z[a]);
        }

        void predict() { for (Axis a : axes) a.predict(); }

        void update(double[] box) {
            double cx = (box[0] + box[2]) / 2.0, cy = (box[1] + box[3]) / 2.0;
            double[] z = {cx, cy, box[2] - box[0], box[3] - box[1]};
            for (int a = 0; a < 4; a++) axes[a].update(z[a]);
            miss = 0;
        }

        double[] box() {
            double cx = axes[0].x0, cy = axes[1].x0, w = axes[2].x0, h = axes[3].x0;
            return new double[]{cx - w / 2.0, cy - h / 2.0, cx + w / 2.0, cy + h / 2.0};
        }
    }

    /** Scalar constant-velocity filter: state (position, velocity). */
    static final class Axis {
        double x0, x1;
        double p00 = 10.0, p01 = 0.0, p10 = 0.0, p11 = 1000.0;

        Axis(double z) { x0 = z; x1 = 0.0; }

        void predict() {
            double nx0 = x0 + x1;
            double np00 = p00 + p01 + p10 + p11 + PROCESS_Q;
            double np01 = p01 + p11;
            double np10 = p10 + p11;
            double np11 = p11 + PROCESS_Q;
            x0 = nx0; p00 = np00; p01 = np01; p10 = np10; p11 = np11;
        }

        void update(double z) {
            double s = p00 + MEASURE_R;
            double k0 = p00 / s, k1 = p10 / s;
            double y = z - x0;
            x0 += k0 * y;
            x1 += k1 * y;
            double np00 = (1 - k0) * p00, np01 = (1 - k0) * p01;
            double np10 = p10 - k1 * p00, np11 = p11 - k1 * p01;
            p00 = np00; p01 = np01; p10 = np10; p11 = np11;
        }
    }

    static double iou(double[] a, double[] b) {
        double ix = Math.max(0, Math.min(a[2], b[2]) - Math.max(a[0], b[0]));
        double iy = Math.max(0, Math.min(a[3], b[3]) - Math.max(a[1], b[1]));
        double inter = ix * iy;
        double union = (a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - inter;
        return union > 0 ? inter / union : 0.0;
    }

    /**
     * One frame of boxes. Returns the visible tracks for this frame as (id, box) pairs.
     * Tracks unseen for more than maxAge frames are dropped; new boxes start new tracks.
     */
    static List<Object[]> step(List<Track> tracks, List<double[]> boxes, double iouGate, int maxAge, int[] nextId) {
        for (Track t : tracks) t.predict();
        boolean[] matchedDet = new boolean[boxes.size()];
        boolean[] matchedTrack = new boolean[tracks.size()];
        if (!tracks.isEmpty() && !boxes.isEmpty()) {
            double[][] cost = new double[tracks.size()][boxes.size()];
            for (int i = 0; i < tracks.size(); i++) {
                double[] pb = tracks.get(i).box();
                for (int j = 0; j < boxes.size(); j++) {
                    double v = iou(pb, boxes.get(j));
                    cost[i][j] = v >= iouGate ? 1.0 - v : 1.0;
                }
            }
            int[] rowToCol = TrackerHungarian.assign(cost);
            for (int i = 0; i < rowToCol.length; i++) {
                int j = rowToCol[i];
                if (j >= 0 && cost[i][j] < 1.0) {
                    tracks.get(i).update(boxes.get(j));
                    matchedTrack[i] = true;
                    matchedDet[j] = true;
                }
            }
        }
        for (int i = 0; i < tracks.size(); i++) if (!matchedTrack[i]) tracks.get(i).miss++;
        for (int j = 0; j < boxes.size(); j++) {
            if (!matchedDet[j]) {
                Track t = new Track(nextId[0]++, boxes.get(j));
                tracks.add(t);
            }
        }
        List<Track> keep = new ArrayList<>();
        for (Track t : tracks) if (t.miss <= maxAge) keep.add(t);
        tracks.clear();
        tracks.addAll(keep);
        List<Object[]> visible = new ArrayList<>();
        for (Track t : tracks) if (t.miss == 0) visible.add(new Object[]{t.id, t.box()});
        return visible;
    }
}
