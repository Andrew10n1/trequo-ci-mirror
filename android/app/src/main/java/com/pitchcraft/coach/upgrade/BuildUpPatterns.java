package com.pitchcraft.coach.upgrade;

import java.util.List;
import java.util.Objects;

/**
 * Build-up patterns: progression routes, third-man combinations, switch speed.
 * Visual-first: possessions are pitch-coord paths, not prose.
 * Honesty: route shares are MEASURED counts; "predictable" threshold is an
 * ASSUMED teaching cut. Refuses to label a pattern from small n.
 */
public final class BuildUpPatterns {
    private BuildUpPatterns() {}

    public record Touch(String player, double x, double y, double tSeconds) {
        public Touch {
            Objects.requireNonNull(player);
            if (x < 0 || x > 105 || y < 0 || y > 68) throw new IllegalArgumentException("off pitch");
        }
    }

    public enum Route { LEFT, CENTRAL, RIGHT }
    public enum Basis { MEASURED_COUNTS_ASSUMED_CUTS }

    /** Route = lane of the touch that first crosses halfway; else final touch lane. */
    public static Route routeOf(List<Touch> possession) {
        if (possession.isEmpty()) throw new IllegalArgumentException("empty possession");
        for (Touch t : possession) if (t.x() >= 52.5) return lane(t.y());
        return lane(possession.get(possession.size() - 1).y());
    }
    private static Route lane(double y) { return y < 68.0 / 3 ? Route.LEFT : y > 136.0 / 3 ? Route.RIGHT : Route.CENTRAL; }

    public record RouteMix(int n, boolean refused, double left, double central, double right,
                           boolean predictable, String plainLine) {}
    public static final int MIN_POSSESSIONS = 10;
    /** ASSUMED teaching cut: one route above this share reads as predictable. */
    public static final double PREDICTABLE_SHARE = 0.60;

    public static RouteMix routeMix(List<List<Touch>> possessions) {
        int n = possessions.size();
        if (n < MIN_POSSESSIONS)
            return new RouteMix(n, true, Double.NaN, Double.NaN, Double.NaN, false,
                    "Refused: n=" + n + " build-ups (need " + MIN_POSSESSIONS + "+).");
        long l = possessions.stream().filter(p -> routeOf(p) == Route.LEFT).count();
        long c = possessions.stream().filter(p -> routeOf(p) == Route.CENTRAL).count();
        long r = n - l - c;
        double max = Math.max(l, Math.max(c, r)) / (double) n;
        boolean pred = max > PREDICTABLE_SHARE;
        return new RouteMix(n, false, (double) l / n, (double) c / n, (double) r / n, pred,
                (pred ? "One route dominates - an opponent can set the trap there."
                      : "Routes are mixed - harder to trap.")
                + " [measured counts, assumed cut, n=" + n + "]");
    }

    /**
     * Third-man combination: A -> B (set/bounce) -> C running beyond,
     * where C gains at least minGain metres over B's position.
     * Returns count of A-B-C triples in the touch sequence.
     */
    public static int thirdManCombos(List<Touch> touches, double minGainMetres) {
        int count = 0;
        for (int i = 0; i + 2 < touches.size(); i++) {
            Touch a = touches.get(i), b = touches.get(i + 1), c = touches.get(i + 2);
            boolean distinct = !a.player().equals(b.player()) && !b.player().equals(c.player())
                    && !a.player().equals(c.player());
            boolean bounce = b.x() <= a.x() + 4;              // B sets it back/sideways
            boolean beyond = c.x() >= b.x() + minGainMetres;  // C runs beyond the line
            if (distinct && bounce && beyond) count++;
        }
        return count;
    }

    public record Switch(double fromY, double toY, double seconds, double metresPerSecond,
                         boolean fast) {}
    /** ASSUMED teaching cut for a switch that beats a shifting block. */
    public static final double FAST_SWITCH_MPS = 14.0;

    /** A switch: lateral travel >= 30m between consecutive touches. Null if none. */
    public static Switch fastestSwitch(List<Touch> touches) {
        Switch best = null;
        for (int i = 1; i < touches.size(); i++) {
            Touch a = touches.get(i - 1), b = touches.get(i);
            double lateral = Math.abs(b.y() - a.y());
            double dt = b.tSeconds() - a.tSeconds();
            if (lateral >= 30 && dt > 0) {
                double mps = lateral / dt;
                if (best == null || mps > best.metresPerSecond())
                    best = new Switch(a.y(), b.y(), dt, mps, mps >= FAST_SWITCH_MPS);
            }
        }
        return best;
    }

    /** Progression speed: metres gained toward goal per second of possession. */
    public static double progressionSpeed(List<Touch> touches) {
        if (touches.size() < 2) return Double.NaN;
        Touch first = touches.get(0), last = touches.get(touches.size() - 1);
        double dt = last.tSeconds() - first.tSeconds();
        if (dt <= 0) return Double.NaN;
        return (last.x() - first.x()) / dt;
    }
}
