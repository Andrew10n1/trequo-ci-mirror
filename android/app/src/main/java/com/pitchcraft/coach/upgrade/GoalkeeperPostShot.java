package com.pitchcraft.coach.upgrade;

import java.util.List;

/**
 * Goalkeeper post-shot xG depth: what the shot became AFTER it was struck.
 * Separates shot-stopping from the defence in front of the keeper.
 * Honesty: PSxG values are supplied (measured model input) or an ASSUMED
 * placement prior is used and labelled. Refuses verdicts on small n -
 * a keeper is never judged on a handful of shots on target.
 */
public final class GoalkeeperPostShot {
    private GoalkeeperPostShot() {}

    public enum Placement { CENTRAL, LOW_CORNER, HIGH_CORNER, TOP_BIN, OFF_TARGET }
    public enum Basis { MEASURED_PSXG, ASSUMED_PLACEMENT_PRIOR }

    /** psxg may be null -> assumed placement prior. Off-target shots carry no PSxG. */
    public record ShotFaced(Placement placement, Double psxg, boolean goal) {
        public ShotFaced {
            if (psxg != null && (psxg < 0 || psxg > 1)) throw new IllegalArgumentException("psxg 0..1");
            if (placement == Placement.OFF_TARGET && goal) throw new IllegalArgumentException("off target cannot be a goal");
        }
        public boolean onTarget() { return placement != Placement.OFF_TARGET; }
        public double value() { return psxg != null ? psxg : assumedPrior(placement); }
        public Basis basis() { return psxg != null ? Basis.MEASURED_PSXG : Basis.ASSUMED_PLACEMENT_PRIOR; }
    }

    /** ASSUMED priors by placement only - not a fitted PSxG model. */
    public static double assumedPrior(Placement p) {
        return switch (p) {
            case CENTRAL -> 0.18;
            case LOW_CORNER -> 0.55;
            case HIGH_CORNER -> 0.62;
            case TOP_BIN -> 0.85;
            case OFF_TARGET -> 0.0;
        };
    }

    public record KeeperLine(int shotsOnTarget, int goalsConceded, double psxgFaced,
                             double goalsPrevented, double preventedPerShot,
                             Basis basis, boolean refused, String plainLine) {}

    public static final int MIN_SHOTS_ON_TARGET = 15;

    public static KeeperLine analyse(List<ShotFaced> shots) {
        List<ShotFaced> on = shots.stream().filter(ShotFaced::onTarget).collect(java.util.stream.Collectors.toList());
        int n = on.size();
        int goals = (int) on.stream().filter(ShotFaced::goal).count();
        double psxg = on.stream().mapToDouble(ShotFaced::value).sum();
        Basis basis = on.stream().anyMatch(s -> s.basis() == Basis.ASSUMED_PLACEMENT_PRIOR)
                ? Basis.ASSUMED_PLACEMENT_PRIOR : Basis.MEASURED_PSXG;
        if (n < MIN_SHOTS_ON_TARGET) {
            return new KeeperLine(n, goals, psxg, Double.NaN, Double.NaN, basis, true,
                    "Refused: n=" + n + " shots on target (need " + MIN_SHOTS_ON_TARGET
                    + "+) - shot-stopping is noise at this size.");
        }
        double prevented = psxg - goals;
        String line = prevented >= 1.0 ? "Stopping more than the shots deserve: real value added."
                    : prevented <= -1.0 ? "Conceding more than the shots deserve: check positioning, not just hands."
                    : "About par for the shots faced - judge the defence, not the keeper.";
        return new KeeperLine(n, goals, psxg, prevented, prevented / n, basis, false,
                line + " [" + basis + ", n=" + n + "]");
    }

    /** Difficulty faced: mean PSxG per on-target shot (context before any verdict). */
    public static double meanDifficulty(List<ShotFaced> shots) {
        List<ShotFaced> on = shots.stream().filter(ShotFaced::onTarget).collect(java.util.stream.Collectors.toList());
        if (on.isEmpty()) return Double.NaN;
        return on.stream().mapToDouble(ShotFaced::value).average().orElse(Double.NaN);
    }
}
