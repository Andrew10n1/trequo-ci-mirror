package com.pitchcraft.coach.tracking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Coach drawings on a tracking replay, pinned to a frame range.
 *
 * <p>Pure Java with no Android or JSON dependency, so the rules run on the JVM.
 * Coordinates are canonical pitch metres (x along the length, y across the width),
 * matching {@link TrackingViewer}. A stroke is shown only while the playhead is
 * inside its frame range, so a drawing scrubs with the footage instead of floating
 * over every moment. Undo removes the last added stroke; clear removes all.
 */
public final class ReplayAnnotations {

    public static final int MAX_STROKES = 200;
    public static final int MAX_POINTS = 64;
    public static final int MAX_LABEL = 40;

    public enum Kind { ARROW, LINE, CIRCLE }

    /** One coach stroke. Immutable once created. */
    public static final class Stroke {
        public final Kind kind;
        public final int frameStart;
        public final int frameEnd;
        public final List<double[]> points;
        public final String label;

        private Stroke(Kind kind, int frameStart, int frameEnd, List<double[]> points, String label) {
            this.kind = kind;
            this.frameStart = frameStart;
            this.frameEnd = frameEnd;
            this.points = points;
            this.label = label;
        }

        public boolean activeAt(int frame) {
            return frame >= frameStart && frame <= frameEnd;
        }
    }

    private final List<Stroke> strokes = new ArrayList<>();
    private final int frameCount;

    public ReplayAnnotations(int frameCount) {
        if (frameCount < 1) throw new IllegalArgumentException("frameCount must be at least 1");
        this.frameCount = frameCount;
    }

    /**
     * Adds a stroke. Throws IllegalArgumentException for anything the replay cannot
     * honestly show: a range outside the clip, fewer than the points the kind needs,
     * non-finite or off-pitch coordinates, an over-long label, or a full budget.
     */
    public Stroke add(Kind kind, int frameStart, int frameEnd, double[][] pts, String label) {
        if (kind == null) throw new IllegalArgumentException("kind required");
        if (frameStart < 0 || frameEnd >= frameCount || frameStart > frameEnd) {
            throw new IllegalArgumentException("frame range " + frameStart + ".." + frameEnd
                    + " outside clip of " + frameCount + " frames");
        }
        if (pts == null) throw new IllegalArgumentException("points required");
        if (pts.length < 2 || pts.length > MAX_POINTS) {
            throw new IllegalArgumentException(kind + " needs 2.." + MAX_POINTS + " points");
        }
        if (kind == Kind.CIRCLE && pts.length != 2) {
            throw new IllegalArgumentException("circle takes exactly a centre and an edge point");
        }
        List<double[]> copy = new ArrayList<>(pts.length);
        for (double[] p : pts) {
            if (p == null || p.length != 2 || !Double.isFinite(p[0]) || !Double.isFinite(p[1])) {
                throw new IllegalArgumentException("point must be two finite numbers");
            }
            copy.add(new double[] {p[0], p[1]});
        }
        String safeLabel = label == null ? "" : label.trim();
        if (safeLabel.length() > MAX_LABEL) throw new IllegalArgumentException("label over " + MAX_LABEL + " characters");
        if (strokes.size() >= MAX_STROKES) throw new IllegalArgumentException("stroke budget of " + MAX_STROKES + " reached");
        Stroke stroke = new Stroke(kind, frameStart, frameEnd, Collections.unmodifiableList(copy), safeLabel);
        strokes.add(stroke);
        return stroke;
    }

    /** Removes the most recent stroke. Returns false when there is nothing to undo. */
    public boolean undo() {
        if (strokes.isEmpty()) return false;
        strokes.remove(strokes.size() - 1);
        return true;
    }

    public void clear() {
        strokes.clear();
    }

    public int size() {
        return strokes.size();
    }

    /** Strokes that should be drawn at this playhead frame, in the order added. */
    public List<Stroke> visibleAt(int frame) {
        List<Stroke> out = new ArrayList<>();
        for (Stroke s : strokes) if (s.activeAt(frame)) out.add(s);
        return out;
    }

    /** One line per stroke for screen readers and the notes export. */
    public String describeAt(int frame) {
        StringBuilder sb = new StringBuilder();
        for (Stroke s : visibleAt(frame)) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(s.kind.name().toLowerCase(Locale.ROOT).replace('_', ' '));
            if (!s.label.isEmpty()) sb.append(" ").append(s.label);
        }
        return sb.length() == 0 ? "no drawings at this frame" : sb.toString();
    }
}
