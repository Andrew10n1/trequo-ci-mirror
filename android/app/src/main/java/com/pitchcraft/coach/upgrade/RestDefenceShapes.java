package com.pitchcraft.coach.upgrade;

import java.util.List;

import com.pitchcraft.coach.upgrade.PitchCanvas.Point;

/**
 * Rest-defence shapes: who stays behind the ball while the team attacks.
 * Visual-first (coords), scored against the counter threat left upfield.
 * Honesty: scoring weights are ASSUMED teaching priors, labelled; the
 * counts and distances are measured from the supplied coords.
 * Plain home: My team (decisions inside) / Plan training for the drill.
 */
public final class RestDefenceShapes {
    private RestDefenceShapes() {}

    public enum Shape { TWO_THREE, THREE_TWO, TWO_TWO, THREE_ONE, ALL_IN }
    public enum Basis { MEASURED_GEOMETRY_ASSUMED_WEIGHTS }

    /** Canonical rest-defence coords per shape (attacking L->R, ball in final third). */
    public static List<Point> canonical(Shape s) {
        return switch (s) {
            case TWO_THREE -> List.of(p(58, 24), p(58, 44),                 // 2 CBs
                    p(66, 14), p(64, 34), p(66, 54));                       // 3 in front
            case THREE_TWO -> List.of(p(56, 16), p(54, 34), p(56, 52),      // 3 CBs
                    p(64, 26), p(64, 42));                                  // double pivot
            case TWO_TWO -> List.of(p(58, 24), p(58, 44), p(66, 26), p(66, 42));
            case THREE_ONE -> List.of(p(56, 16), p(54, 34), p(56, 52), p(64, 34));
            case ALL_IN -> List.of(p(70, 30), p(72, 40));                   // nobody truly rests
        };
    }
    private static Point p(double x, double y) { return new Point(x, y); }

    public record Assessment(Shape shape, int restCount, int threatCount, int spareMan,
                             double widthMetres, double meanDepthX, double score,
                             boolean exposed, String plainLine, Basis basis) {}

    /**
     * Score 0..1: spare man vs the counter threat, width to cover switches,
     * and depth (not so high one ball beats everyone).
     * ASSUMED weights: spare 0.5, width 0.3, depth 0.2.
     */
    public static Assessment assess(Shape shape, List<Point> rest, List<Point> counterThreat) {
        if (rest.isEmpty()) throw new IllegalArgumentException("rest-defence cannot be empty");
        int spare = rest.size() - counterThreat.size();
        double minY = rest.stream().mapToDouble(Point::y).min().orElse(0);
        double maxY = rest.stream().mapToDouble(Point::y).max().orElse(0);
        double width = maxY - minY;
        double depth = rest.stream().mapToDouble(Point::x).average().orElse(0);
        double spareScore = spare >= 2 ? 1.0 : spare == 1 ? 0.75 : spare == 0 ? 0.4 : 0.0;
        double widthScore = Math.min(1.0, width / 40.0);
        double depthScore = depth <= 62 ? 1.0 : depth <= 70 ? 0.6 : 0.25;
        double score = 0.5 * spareScore + 0.3 * widthScore + 0.2 * depthScore;
        boolean exposed = spare < 1 || score < 0.45;
        String line = exposed
                ? "Exposed: " + rest.size() + " rest vs " + counterThreat.size()
                  + " left up - one turnover is a footrace you may lose."
                : "Covered: spare man held, width to meet the switch, depth to defend the space.";
        return new Assessment(shape, rest.size(), counterThreat.size(), spare, width,
                depth, score, exposed, line + " [measured geometry, assumed weights]",
                Basis.MEASURED_GEOMETRY_ASSUMED_WEIGHTS);
    }

    public static Assessment assessCanonical(Shape shape, int threatsLeftUp) {
        // Threats parked near halfway, spread across the width.
        List<Point> threats = new java.util.ArrayList<>();
        for (int i = 0; i < threatsLeftUp; i++)
            threats.add(p(52, threatsLeftUp == 1 ? 34 : 18 + 32.0 * i / (threatsLeftUp - 1)));
        return assess(shape, canonical(shape), threats);
    }

    /** Safest canonical shape against a given counter threat (ties: fewer players). */
    public static Shape recommend(int threatsLeftUp, boolean chasingGame) {
        Shape best = null; double bestScore = -1;
        for (Shape s : Shape.values()) {
            if (chasingGame && s == Shape.THREE_TWO) continue; // too many held back when chasing
            double sc = assessCanonical(s, threatsLeftUp).score()
                    - 0.01 * canonical(s).size(); // small cost per player withheld
            if (sc > bestScore) { bestScore = sc; best = s; }
        }
        return best;
    }
}
