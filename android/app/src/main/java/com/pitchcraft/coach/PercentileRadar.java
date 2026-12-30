package com.pitchcraft.coach;

import java.util.ArrayList;
import java.util.List;

/**
 * Percentile radar geometry: normalised axes, hairline rings, one gold
 * polygon. PremiumUi draws; labels are single short words (text budget).
 * Absent axis = gap (NaN vertex), never plotted as 0.
 */
public final class PercentileRadar {
    public static final class Axis {
        public final String label;      // <= 12 chars, one word ideally
        public final double percentile; // 0..100 or NaN absent
        public Axis(String label, double percentile) {
            if (label == null || label.trim().isEmpty() || label.trim().length() > 12)
                throw new IllegalArgumentException("short axis label");
            if (!Double.isNaN(percentile) && (percentile < 0 || percentile > 100))
                throw new IllegalArgumentException("percentile 0..100");
            this.label = label.trim(); this.percentile = percentile;
        }
        public boolean present() { return !Double.isNaN(percentile); }
    }

    private final List<Axis> axes;
    public PercentileRadar(List<Axis> axes) {
        if (axes == null || axes.size() < 3 || axes.size() > 8)
            throw new IllegalArgumentException("3..8 axes");
        this.axes = new ArrayList<>(axes);
    }
    public List<Axis> axes() { return java.util.Collections.unmodifiableList(axes); }
    public int presentCount() { int n = 0; for (Axis a : axes) if (a.present()) n++; return n; }
    /** Radar only honest with >=3 present axes; else surface shows numbers. */
    public boolean drawable() { return presentCount() >= 3; }

    /** Vertex in unit space, first axis up, clockwise; NaN pair if absent. */
    public double[] vertex(int i) {
        Axis a = axes.get(i);
        if (!a.present()) return new double[]{Double.NaN, Double.NaN};
        double ang = -Math.PI / 2 + 2 * Math.PI * i / axes.size();
        double r = a.percentile / 100.0;
        return new double[]{Math.cos(ang) * r, Math.sin(ang) * r};
    }
    /** Strongest present axis label, or null — the one-word headline cue. */
    public String strongest() {
        Axis best = null;
        for (Axis a : axes) if (a.present() && (best == null || a.percentile > best.percentile)) best = a;
        return best == null ? null : best.label;
    }
}
