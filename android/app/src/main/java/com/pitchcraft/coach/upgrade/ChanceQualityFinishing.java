package com.pitchcraft.coach.upgrade;

import java.util.List;

/**
 * Chance quality vs finishing, kept apart on purpose:
 * creating good chances (xG) is a team/process signal; converting them
 * (goals - xG) is noisy and regresses. The UI must never merge the two
 * into one "attacking" number.
 * Honesty: xG supplied = measured model input. Finishing delta is shrunk
 * toward zero with an ASSUMED prior strength, labelled. Small n refused.
 */
public final class ChanceQualityFinishing {
    private ChanceQualityFinishing() {}

    public record Shot(double xg, boolean goal, boolean bigChance) {
        public Shot { if (xg < 0 || xg > 1) throw new IllegalArgumentException("xg 0..1"); }
    }

    public enum Read { REFUSED_SMALL_N, CREATING_AND_CONVERTING, CREATING_NOT_CONVERTING,
                       CONVERTING_WITHOUT_CREATING, NEITHER }

    public record Split(int n, double xgTotal, int goals, double finishingDelta,
                        double shrunkDelta, int bigChances, int bigChancesScored,
                        boolean refused, Read read, String plainLine) {}

    public static final int MIN_SHOTS_FOR_FINISHING = 25;
    /** ASSUMED shrinkage: pseudo-shots of prior pulling finishing delta to 0. */
    public static final double PRIOR_PSEUDO_SHOTS = 40.0;

    public static Split analyse(List<Shot> shots, double xgPerMatchContext) {
        int n = shots.size();
        double xg = shots.stream().mapToDouble(Shot::xg).sum();
        int goals = (int) shots.stream().filter(Shot::goal).count();
        int big = (int) shots.stream().filter(Shot::bigChance).count();
        int bigScored = (int) shots.stream().filter(s -> s.bigChance() && s.goal()).count();
        if (n < MIN_SHOTS_FOR_FINISHING) {
            return new Split(n, xg, goals, Double.NaN, Double.NaN, big, bigScored, true,
                    Read.REFUSED_SMALL_N,
                    "Chance quality shown (xG=" + round(xg) + ", n=" + n + "); finishing verdict refused"
                    + " (need " + MIN_SHOTS_FOR_FINISHING + "+ shots) - conversion is noise here.");
        }
        double delta = goals - xg;
        double shrunk = delta * n / (n + PRIOR_PSEUDO_SHOTS);
        boolean creating = xg >= xgPerMatchContext; // caller supplies the context line
        boolean converting = shrunk > 0.5;
        Read read = creating && converting ? Read.CREATING_AND_CONVERTING
                  : creating ? Read.CREATING_NOT_CONVERTING
                  : converting ? Read.CONVERTING_WITHOUT_CREATING : Read.NEITHER;
        String line = switch (read) {
            case CREATING_AND_CONVERTING -> "Process and finishing both working - still expect finishing to cool.";
            case CREATING_NOT_CONVERTING -> "Creating enough; finishing is the gap. Do not rebuild the attack for a conversion dip.";
            case CONVERTING_WITHOUT_CREATING -> "Scoring above the chances: hot finishing masking thin creation. Fix creation first.";
            case NEITHER -> "Neither creating nor converting: the problem starts before the shot.";
            case REFUSED_SMALL_N -> "Refused.";
        };
        return new Split(n, xg, goals, delta, shrunk, big, bigScored, false, read,
                line + " [measured xG input, assumed shrinkage, n=" + n + "]");
    }

    private static String round(double v) { return String.format(java.util.Locale.ROOT, "%.2f", v); }
}
