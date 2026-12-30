package com.pitchcraft.coach.lessonvisual;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Shared pitch component — pure model (lane F). No Android imports: geometry,
 * markers, arrows and zones in normalised pitch coordinates, so the same
 * model drives the Android {@code PitchView}, tests, and SVG mocks.
 *
 * Coordinates: x 0..1 left goal -> right goal, y 0..1 top touchline -> bottom.
 * Real pitch 105 x 68 m; line geometry derived from Laws of the Game sizes.
 * All visuals original, drawn in code — no images.
 */
public final class PitchModel {
    private PitchModel() {}

    public static final double LENGTH_M = 105.0, WIDTH_M = 68.0;
    public static final double ASPECT = LENGTH_M / WIDTH_M; // ~1.544

    public record Pt(double x, double y) {
        public Pt {
            if (x < 0 || x > 1 || y < 0 || y > 1)
                throw new IllegalArgumentException("pitch point out of bounds: " + x + "," + y);
        }
        public Pt lerp(Pt other, double t) {
            double c = Math.max(0, Math.min(1, t));
            return new Pt(x + (other.x - x) * c, y + (other.y - y) * c);
        }
        /** Distance in metres (anisotropic: x and y scale differently). */
        public double distanceM(Pt o) {
            double dx = (x - o.x) * LENGTH_M, dy = (y - o.y) * WIDTH_M;
            return Math.hypot(dx, dy);
        }
    }

    public enum Team { HOME, AWAY, NEUTRAL }

    /** A player/disc on the pitch. label is short ("9", "LB", "GK"), max 3 chars. */
    public record Marker(String id, Team team, Pt at, String label, boolean highlighted) {
        public Marker {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("marker id required");
            if (label == null || label.length() > 3) throw new IllegalArgumentException("label <=3 chars");
        }
        public Marker movedTo(Pt p) { return new Marker(id, team, p, label, highlighted); }
    }

    public enum ArrowKind { PASS, RUN, PRESS, SHOT, DRIBBLE }

    public record Arrow(Pt from, Pt to, ArrowKind kind, String label) {
        public Arrow {
            if (from.equals(to)) throw new IllegalArgumentException("zero-length arrow");
        }
        /** Dashed for runs/pressing, solid for ball movement — shape, not colour alone. */
        public boolean dashed() { return kind == ArrowKind.RUN || kind == ArrowKind.PRESS; }
    }

    /** Highlighted region (half-space, channel, pressing trap...). */
    public record Zone(double x0, double y0, double x1, double y1, String label) {
        public Zone {
            if (!(0 <= x0 && x0 < x1 && x1 <= 1 && 0 <= y0 && y0 < y1 && y1 <= 1))
                throw new IllegalArgumentException("zone bounds invalid");
        }
        public boolean contains(Pt p) { return p.x() >= x0 && p.x() <= x1 && p.y() >= y0 && p.y() <= y1; }
    }

    /** One still picture on the pitch: markers + arrows + zones + caption. */
    public record Frame(List<Marker> markers, List<Arrow> arrows, List<Zone> zones, String caption) {
        public Frame {
            markers = List.copyOf(markers); arrows = List.copyOf(arrows); zones = List.copyOf(zones);
            Set<String> ids = new HashSet<>();
            for (Marker m : markers)
                if (!ids.add(m.id())) throw new IllegalArgumentException("duplicate marker id " + m.id());
            if (caption != null && caption.length() > UiUxSpec.CUE_MAX_CHARS)
                throw new IllegalArgumentException("caption over cue budget");
        }
        public Marker marker(String id) {
            for (Marker m : markers) if (m.id().equals(id)) return m;
            return null;
        }
        /** Screen-reader summary: caption first, then counts — never colour-only meaning. */
        public String accessibilitySummary() {
            long home = markers.stream().filter(m -> m.team() == Team.HOME).count();
            long away = markers.stream().filter(m -> m.team() == Team.AWAY).count();
            StringBuilder sb = new StringBuilder();
            if (caption != null && !caption.isBlank()) sb.append(caption).append(". ");
            sb.append("Pitch diagram: ").append(home).append(" home, ").append(away).append(" away");
            if (!arrows.isEmpty()) sb.append(", ").append(arrows.size()).append(" movement arrows");
            if (!zones.isEmpty()) {
                sb.append(". Zones: ");
                for (int i = 0; i < zones.size(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(zones.get(i).label());
                }
            }
            return sb.append('.').toString();
        }
    }

    // ---- Pitch line geometry (normalised) --------------------------------
    /** Penalty box: 40.32 m wide, 16.5 m deep. Six-yard: 18.32 m, 5.5 m. */
    public static Zone penaltyBox(boolean left) {
        double depth = 16.5 / LENGTH_M, halfW = (40.32 / 2) / WIDTH_M;
        return left ? new Zone(0, 0.5 - halfW, depth, 0.5 + halfW, "penalty box")
                    : new Zone(1 - depth, 0.5 - halfW, 1, 0.5 + halfW, "penalty box");
    }
    public static Zone sixYardBox(boolean left) {
        double depth = 5.5 / LENGTH_M, halfW = (18.32 / 2) / WIDTH_M;
        return left ? new Zone(0, 0.5 - halfW, depth, 0.5 + halfW, "six-yard box")
                    : new Zone(1 - depth, 0.5 - halfW, 1, 0.5 + halfW, "six-yard box");
    }
    public static Pt penaltySpot(boolean left) { return new Pt(left ? 11.0 / LENGTH_M : 1 - 11.0 / LENGTH_M, 0.5); }
    /** Centre circle radius in x-normalised units (draw as ellipse in px space). */
    public static double centreCircleRx() { return 9.15 / LENGTH_M; }
    public static double centreCircleRy() { return 9.15 / WIDTH_M; }

    /** Vertical thirds / horizontal channels, for zone teaching. */
    public static Zone third(int index) { // 0 defensive, 1 middle, 2 final (attacking left->right)
        if (index < 0 || index > 2) throw new IllegalArgumentException("third 0..2");
        String[] names = {"defensive third", "middle third", "final third"};
        return new Zone(index / 3.0, 0, (index + 1) / 3.0, 1, names[index]);
    }
    public static Zone halfSpace(boolean top) { // between centre and wing channel
        return top ? new Zone(0, 0.2, 1, 0.4, "left half-space")
                   : new Zone(0, 0.6, 1, 0.8, "right half-space");
    }

    // ---- Pixel mapping (letterboxed, aspect preserved) -------------------
    public record Viewport(double widthPx, double heightPx, double padPx) {
        public double pitchW() { return Math.min(widthPx - 2 * padPx, (heightPx - 2 * padPx) * ASPECT); }
        public double pitchH() { return pitchW() / ASPECT; }
        public double originX() { return (widthPx - pitchW()) / 2; }
        public double originY() { return (heightPx - pitchH()) / 2; }
        public double[] toPx(Pt p) {
            return new double[]{originX() + p.x() * pitchW(), originY() + p.y() * pitchH()};
        }
        /** Inverse, clamped to the pitch — for tap-to-place. */
        public Pt fromPx(double px, double py) {
            double x = (px - originX()) / pitchW(), y = (py - originY()) / pitchH();
            return new Pt(Math.max(0, Math.min(1, x)), Math.max(0, Math.min(1, y)));
        }
    }

    /** A 4-3-3 home shape + 4-4-2 away block, for mocks/default lesson board. */
    public static Frame sampleFrame() {
        List<Marker> m = new ArrayList<>();
        double[][] home = {{.06,.5},{.20,.18},{.16,.40},{.16,.60},{.20,.82},
                           {.38,.32},{.34,.50},{.38,.68},{.58,.20},{.62,.50},{.58,.80}};
        String[] hl = {"GK","LB","CB","CB","RB","CM","DM","CM","LW","ST","RW"};
        for (int i = 0; i < home.length; i++)
            m.add(new Marker("h" + i, Team.HOME, new Pt(home[i][0], home[i][1]), hl[i], i == 9));
        double[][] away = {{.94,.5},{.82,.22},{.85,.42},{.85,.58},{.82,.78},
                           {.68,.25},{.70,.45},{.70,.55},{.68,.75},{.55,.42},{.55,.58}};
        String[] al = {"GK","RB","CB","CB","LB","RM","CM","CM","LM","ST","ST"};
        for (int i = 0; i < away.length; i++)
            m.add(new Marker("a" + i, Team.AWAY, new Pt(away[i][0], away[i][1]), al[i], false));
        return new Frame(m,
            List.of(new Arrow(new Pt(.34,.50), new Pt(.58,.20), ArrowKind.PASS, "switch"),
                    new Arrow(new Pt(.62,.50), new Pt(.74,.38), ArrowKind.RUN, "spin in behind")),
            List.of(halfSpace(true)),
            "Switch to the far winger before the block shifts");
    }
}
