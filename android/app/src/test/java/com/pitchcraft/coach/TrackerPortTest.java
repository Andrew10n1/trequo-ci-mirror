package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;

/** JVM tests for the tracker port (Hungarian, Kalman boxes, tiling). Plain JUnit, no Robolectric. */
public class TrackerPortTest {

    private static double bruteForce(double[][] cost) {
        int n = cost.length, m = cost[0].length;
        if (n > m) {
            double[][] t = new double[m][n];
            for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) t[j][i] = cost[i][j];
            return bruteForce(t);
        }
        return best(cost, 0, new boolean[m], 0.0, n, m);
    }

    private static double best(double[][] c, int row, boolean[] used, double sum, int n, int m) {
        if (row == n) return sum;
        double b = Double.POSITIVE_INFINITY;
        for (int j = 0; j < m; j++) {
            if (used[j]) continue;
            used[j] = true;
            b = Math.min(b, best(c, row + 1, used, sum + c[row][j], n, m));
            used[j] = false;
        }
        return b;
    }

    @Test public void hungarianMatchesBruteForce() {
        Random rng = new Random(7);
        int[][] shapes = {{1, 1}, {2, 2}, {3, 3}, {4, 4}, {3, 5}, {5, 3}, {4, 6}};
        for (int[] s : shapes) {
            for (int trial = 0; trial < 20; trial++) {
                double[][] cost = new double[s[0]][s[1]];
                for (double[] row : cost) for (int j = 0; j < row.length; j++) row[j] = rng.nextDouble();
                int[] assign = TrackerHungarian.assign(cost);
                double total = 0;
                java.util.Set<Integer> cols = new java.util.HashSet<>();
                for (int i = 0; i < assign.length; i++) {
                    if (assign[i] >= 0) { total += cost[i][assign[i]]; assertTrue(cols.add(assign[i])); }
                }
                assertEquals(Math.min(s[0], s[1]), cols.size());
                assertEquals(bruteForce(cost), total, 1e-9);
            }
        }
    }

    @Test public void hungarianEmptyMatrix() {
        assertEquals(0, TrackerHungarian.assign(new double[0][0]).length);
    }

    @Test public void tileOriginsCoverFrameAndTouchEdges() {
        List<int[]> o = DetectorTiling.origins(3840, 1906, 2048, 1088);
        assertEquals(4, o.size());
        int maxX = 0, maxY = 0;
        for (int[] p : o) { maxX = Math.max(maxX, p[0]); maxY = Math.max(maxY, p[1]); }
        assertEquals(1792, maxX);
        assertEquals(818, maxY);
        assertEquals(1, DetectorTiling.origins(640, 480, 2048, 1088).size());
    }

    @Test public void nmsKeepsHighestScoreOfOverlappingPair() {
        List<DetectorTiling.Det> dets = new ArrayList<>();
        dets.add(new DetectorTiling.Det(new double[]{0, 0, 10, 10}, 0.4));
        dets.add(new DetectorTiling.Det(new double[]{1, 1, 11, 11}, 0.9));
        dets.add(new DetectorTiling.Det(new double[]{50, 50, 60, 60}, 0.5));
        List<DetectorTiling.Det> kept = DetectorTiling.nms(dets, 0.5);
        assertEquals(2, kept.size());
        assertEquals(0.9, kept.get(0).score, 1e-12);
    }

    @Test public void shiftMovesBoxesToFrameCoordinates() {
        List<DetectorTiling.Det> in = new ArrayList<>();
        in.add(new DetectorTiling.Det(new double[]{10, 20, 30, 40}, 0.8));
        DetectorTiling.Det out = DetectorTiling.shift(in, 1792, 818).get(0);
        assertArrayEquals(new double[]{1802, 838, 1822, 858}, out.box, 1e-12);
    }

    @Test public void constantVelocityKeepsOneId() {
        List<TrackerBoxKalman.Track> tracks = new ArrayList<>();
        int[] next = {1};
        int ids = 0;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int t = 0; t < 30; t++) {
            double x = 100 + 3 * t;
            List<double[]> boxes = new ArrayList<>();
            boxes.add(new double[]{x, 100, x + 10, 130});
            for (Object[] v : TrackerBoxKalman.step(tracks, boxes, 0.3, 30, next)) seen.add((Integer) v[0]);
        }
        assertEquals(1, seen.size());
        assertEquals(1, (int) seen.iterator().next());
    }

    @Test public void shortGapKeepsTrack() {
        List<TrackerBoxKalman.Track> tracks = new ArrayList<>();
        int[] next = {1};
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int t = 0; t < 20; t++) {
            List<double[]> boxes = new ArrayList<>();
            if (t != 8 && t != 9) boxes.add(new double[]{100 + 2 * t, 100, 110 + 2 * t, 130});
            for (Object[] v : TrackerBoxKalman.step(tracks, boxes, 0.3, 30, next)) seen.add((Integer) v[0]);
        }
        assertEquals(1, seen.size());
    }

    @Test public void twoPlayersGetTwoIds() {
        List<TrackerBoxKalman.Track> tracks = new ArrayList<>();
        int[] next = {1};
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int t = 0; t < 20; t++) {
            List<double[]> boxes = new ArrayList<>();
            boxes.add(new double[]{50 + t, 50, 60 + t, 80});
            boxes.add(new double[]{400 - t, 200, 410 - t, 230});
            for (Object[] v : TrackerBoxKalman.step(tracks, boxes, 0.3, 30, next)) seen.add((Integer) v[0]);
        }
        assertEquals(2, seen.size());
    }

    @Test public void cornerMaskUsesAppCalibrationRules() {
        // Same four corners as the prototype's venue-B test, normalised, order TL, TR, BR, BL.
        double[] corners = {370 / 1280.0, 130 / 635.0, 950 / 1280.0, 100 / 635.0,
                1225 / 1280.0, 325 / 635.0, 40 / 1280.0, 355 / 635.0};
        PitchCornerCalibration cal = PitchCornerCalibration.fromCorners(corners);
        assertNotNull(cal);
        assertTrue(cal.containsFramePoint(0.5, 0.5));       // centre of the pitch
        assertFalse(cal.containsFramePoint(0.5, 0.02));     // above the far touchline
        assertNull(PitchCornerCalibration.fromCorners(new double[]{0.1, 0.1, 1.2, 0.1, 0.9, 0.9, 0.1, 0.9}));
    }
}
