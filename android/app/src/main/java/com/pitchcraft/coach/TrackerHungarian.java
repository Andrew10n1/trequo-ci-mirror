package com.pitchcraft.coach;

/**
 * Minimum-cost assignment (Hungarian / Kuhn-Munkres, shortest augmenting path form). Pure logic, no Android.
 * Port of the prototype's trackproto/refine.py hungarian(). Handles rectangular matrices.
 */
final class TrackerHungarian {
    private TrackerHungarian() { }

    /** Returns rowToCol: for each row, the assigned column, or -1 when the row is unassigned. */
    static int[] assign(double[][] cost) {
        int rows = cost.length;
        if (rows == 0) return new int[0];
        int cols = cost[0].length;
        boolean transposed = rows > cols;
        int n = transposed ? cols : rows;
        int m = transposed ? rows : cols;
        double[][] c = new double[n][m];
        for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) c[i][j] = transposed ? cost[j][i] : cost[i][j];

        double inf = Double.POSITIVE_INFINITY;
        double[] u = new double[n + 1];
        double[] v = new double[m + 1];
        int[] p = new int[m + 1];
        int[] way = new int[m + 1];
        for (int i = 1; i <= n; i++) {
            p[0] = i;
            int j0 = 0;
            double[] minv = new double[m + 1];
            java.util.Arrays.fill(minv, inf);
            boolean[] used = new boolean[m + 1];
            do {
                used[j0] = true;
                int i0 = p[j0];
                double delta = inf;
                int j1 = 0;
                for (int j = 1; j <= m; j++) {
                    if (!used[j]) {
                        double cur = c[i0 - 1][j - 1] - u[i0] - v[j];
                        if (cur < minv[j]) { minv[j] = cur; way[j] = j0; }
                        if (minv[j] < delta) { delta = minv[j]; j1 = j; }
                    }
                }
                for (int j = 0; j <= m; j++) {
                    if (used[j]) { u[p[j]] += delta; v[j] -= delta; }
                    else minv[j] -= delta;
                }
                j0 = j1;
            } while (p[j0] != 0);
            do {
                int j1 = way[j0];
                p[j0] = p[j1];
                j0 = j1;
            } while (j0 != 0);
        }
        int[] result = new int[rows];
        java.util.Arrays.fill(result, -1);
        for (int j = 1; j <= m; j++) {
            if (p[j] != 0) {
                int i = p[j] - 1, col = j - 1;
                if (transposed) result[col] = i; else result[i] = col;
            }
        }
        return result;
    }
}
