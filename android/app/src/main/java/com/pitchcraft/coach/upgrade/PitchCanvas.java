package com.pitchcraft.coach.upgrade;

import java.util.List;
import java.util.Objects;

/**
 * Visual-first pitch data structures for advanced techniques.
 * Everything is coordinates on a 105x68 pitch (attacking left-to-right)
 * so the UI draws it; prose is the caption, never the lesson.
 * No licence labels on surfaces; own-words content only.
 */
public final class PitchCanvas {
    private PitchCanvas() {}

    public record Point(double x, double y) {
        public Point {
            if (x < 0 || x > 105 || y < 0 || y > 68) throw new IllegalArgumentException("off pitch: " + x + "," + y);
        }
        public double distanceTo(Point o) { return Math.hypot(x - o.x, y - o.y); }
        public boolean inFinalThird() { return x >= 70; }
        public boolean inBox() { return x >= 88.5 && y >= 13.84 && y <= 54.16; }
        public boolean inSixYardBox() { return x >= 99.5 && y >= 24.84 && y <= 43.16; }
    }

    public enum MoveKind { RUN, PASS, DRIBBLE, BLOCK_SCREEN, HOLD }

    /** One drawn arrow: who moves, from where, to where, when (seconds from trigger). */
    public record Arrow(String role, MoveKind kind, Point from, Point to,
                        double startSecond, String cue) {
        public Arrow {
            Objects.requireNonNull(role); Objects.requireNonNull(kind);
            Objects.requireNonNull(from); Objects.requireNonNull(to); Objects.requireNonNull(cue);
            if (startSecond < 0) throw new IllegalArgumentException("startSecond >= 0");
        }
        public double length() { return from.distanceTo(to); }
    }

    public record Zone(String name, Point centre, double radiusMetres) {
        public Zone {
            Objects.requireNonNull(name); Objects.requireNonNull(centre);
            if (radiusMetres <= 0) throw new IllegalArgumentException("radius > 0");
        }
        public boolean contains(Point p) { return centre.distanceTo(p) <= radiusMetres; }
    }

    /** A drawable scene: arrows in time order + the zones that matter. */
    public record Scene(String title, List<Arrow> arrows, List<Zone> zones) {
        public Scene {
            Objects.requireNonNull(title);
            arrows = List.copyOf(arrows); zones = List.copyOf(zones);
            for (int i = 1; i < arrows.size(); i++)
                if (arrows.get(i).startSecond() < arrows.get(i - 1).startSecond())
                    throw new IllegalArgumentException("arrows must be in time order");
        }
        public double durationSeconds() {
            return arrows.isEmpty() ? 0 : arrows.get(arrows.size() - 1).startSecond();
        }
    }

    /** Count points inside a zone - the visual overload primitive. */
    public static int countIn(List<Point> points, Zone zone) {
        return (int) points.stream().filter(zone::contains).count();
    }
}
