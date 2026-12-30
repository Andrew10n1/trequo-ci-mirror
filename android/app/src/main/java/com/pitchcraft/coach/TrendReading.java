package com.pitchcraft.coach;

import java.util.List;
import java.util.Locale;

/**
 * Cross-match trends, small-n rule (transform lane 7b, P3-14, 11 Dec 2026).
 *
 * The store already keeps one dot per match ({@link MatchHistoryStore#trend});
 * this class is the reading rule, so the UI can never draw a line through too
 * few points. One match is a single dot. Two matches are two dots, never a
 * line. Three or more are still dots only — the change from first to last is
 * arithmetic, not a forecast, and is shown as a signed number, never a slope.
 * The view maps {@link #kind} to its string resources; nothing here holds UI copy.
 */
final class TrendReading {
    static final int EMPTY = 0;
    static final int ONE = 1;
    static final int TWO = 2;
    static final int MANY = 3;

    private TrendReading() {
    }

    /** Which reading applies to this many trend points. */
    static int kind(List<MatchHistoryStore.TrendPoint> points) {
        if (points == null || points.isEmpty()) return EMPTY;
        if (points.size() == 1) return ONE;
        if (points.size() == 2) return TWO;
        return MANY;
    }

    /** Last value minus first value; NaN when fewer than two points. */
    static double change(List<MatchHistoryStore.TrendPoint> points) {
        if (points == null || points.size() < 2) return Double.NaN;
        return points.get(points.size() - 1).value - points.get(0).value;
    }

    /** Signed change: "+0.40", "-1.00", "±0.00". NaN reads as "—". */
    static String formatChange(double change) {
        if (Double.isNaN(change)) return "—";
        if (change == 0) return "±0.00";
        return String.format(Locale.ROOT, "%+.2f", change);
    }

    /** One metric value as it appears in the dot table: whole when whole, else two decimals. */
    static String formatValue(double value) {
        if (value == Math.floor(value) && !Double.isInfinite(value)) {
            return String.format(Locale.ROOT, "%d", (long) value);
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
