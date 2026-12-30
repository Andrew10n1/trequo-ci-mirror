package com.pitchcraft.coach;

import java.util.EnumMap;
import java.util.Map;

/**
 * Set-piece model from open event data: expected goals per routine
 * (corner in/out, wide free kick, central free kick, throw-in final
 * third, penalty). Measured rates carry n; unseen routines fall back to
 * a labelled assumed prior, never silently to a measured-looking number.
 * Thin samples flagged. Pure Java; UI shows number + badge only.
 */
public final class SetPieceModel {
    public enum Routine {
        CORNER_INSWING, CORNER_OUTSWING, CORNER_SHORT,
        FK_WIDE, FK_CENTRAL, THROW_FINAL_THIRD, PENALTY
    }

    // Assumed priors (xG per routine) — labelled assumed until measured.
    private static final Map<Routine, Double> PRIOR =
            new EnumMap<>(Routine.class);
    static {
        PRIOR.put(Routine.CORNER_INSWING, 0.045);
        PRIOR.put(Routine.CORNER_OUTSWING, 0.038);
        PRIOR.put(Routine.CORNER_SHORT, 0.030);
        PRIOR.put(Routine.FK_WIDE, 0.035);
        PRIOR.put(Routine.FK_CENTRAL, 0.060);
        PRIOR.put(Routine.THROW_FINAL_THIRD, 0.012);
        PRIOR.put(Routine.PENALTY, 0.76);
    }

    private final Map<Routine, double[]> sums = new EnumMap<>(Routine.class);
    private final Map<Routine, Integer> counts = new EnumMap<>(Routine.class);
    public final String sourceLabel;

    public SetPieceModel(String sourceLabel) {
        if (sourceLabel == null || sourceLabel.trim().isEmpty())
            throw new IllegalArgumentException("source label required");
        this.sourceLabel = sourceLabel.trim();
    }

    /** Record one routine and the xG of the shot it produced (0 = none). */
    public void record(Routine r, double shotXg) {
        if (r == null || shotXg < 0 || shotXg > 1)
            throw new IllegalArgumentException("routine + xG 0..1");
        sums.computeIfAbsent(r, k -> new double[1])[0] += shotXg;
        counts.merge(r, 1, Integer::sum);
    }

    public int count(Routine r) { return counts.getOrDefault(r, 0); }
    public boolean measured(Routine r) { return count(r) > 0; }
    public boolean thin(Routine r) { return count(r) < 100; }

    /** xG per routine: measured mean if recorded, else assumed prior. */
    public double expectedGoals(Routine r) {
        if (!measured(r)) return PRIOR.get(r);
        return sums.get(r)[0] / count(r);
    }

    /** "0.05 xG · n=412 · StatsBomb" / "0.05 xG · assumed". */
    public String badge(Routine r) {
        double v = expectedGoals(r);
        if (!measured(r))
            return String.format(java.util.Locale.US, "%.2f xG · assumed", v);
        return String.format(java.util.Locale.US, "%.2f xG · n=%d%s · %s",
                v, count(r), thin(r) ? " · thin" : "", sourceLabel);
    }

    /** Best routine by expected goals; ties keep enum order. */
    public Routine best() {
        Routine best = null; double bestV = -1;
        for (Routine r : Routine.values()) {
            double v = expectedGoals(r);
            if (v > bestV) { bestV = v; best = r; }
        }
        return best;
    }
}
