package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.List;

/**
 * R5 pitch tools over caller-supplied measured/detected points: player/ball
 * trails and a heatmap grid. Coordinates are normalised pitch units
 * (x 0..1 along length, y 0..1 across width). Points outside the pitch or
 * non-finite are dropped and counted, never clamped into invented positions.
 * An empty input yields an empty tool, so UI must not list it as available
 * until it has run on a bundled match (R5 acceptance).
 */
public final class PitchTrailsHeatmap {

    public record Point(double x, double y, double seconds) {}

    public record Heatmap(int cols, int rows, int[][] counts, int placed, int dropped, int max) {
        /** 0..1 intensity for a cell; 0 when nothing was placed. */
        public double intensity(int col, int row) {
            if (max <= 0 || col < 0 || row < 0 || col >= cols || row >= rows) return 0.0;
            return counts[row][col] / (double) max;
        }
        public boolean available() { return placed > 0; }
    }

    private PitchTrailsHeatmap() {}

    private static boolean onPitch(Point p) {
        return p != null && Double.isFinite(p.x()) && Double.isFinite(p.y())
                && p.x() >= 0.0 && p.x() <= 1.0 && p.y() >= 0.0 && p.y() <= 1.0;
    }

    /** Last {@code maxPoints} on-pitch points at or before {@code atSeconds}, oldest first. */
    public static List<Point> trail(List<Point> points, double atSeconds, int maxPoints) {
        if (points == null || maxPoints <= 0) return List.of();
        List<Point> kept = new ArrayList<>();
        for (Point p : points) {
            if (onPitch(p) && Double.isFinite(p.seconds()) && p.seconds() <= atSeconds) kept.add(p);
        }
        kept.sort((a, b) -> Double.compare(a.seconds(), b.seconds()));
        int from = Math.max(0, kept.size() - maxPoints);
        return List.copyOf(kept.subList(from, kept.size()));
    }

    /** Grid counts, row 0 at y=0. x=1.0/y=1.0 land in the last cell, not outside. */
    public static Heatmap heatmap(List<Point> points, int cols, int rows) {
        if (cols <= 0 || rows <= 0) throw new IllegalArgumentException("grid must be positive");
        int[][] counts = new int[rows][cols];
        int placed = 0, dropped = 0, max = 0;
        if (points != null) {
            for (Point p : points) {
                if (!onPitch(p)) { dropped++; continue; }
                int col = Math.min(cols - 1, (int) (p.x() * cols));
                int row = Math.min(rows - 1, (int) (p.y() * rows));
                max = Math.max(max, ++counts[row][col]);
                placed++;
            }
        }
        return new Heatmap(cols, rows, counts, placed, dropped, max);
    }
}
