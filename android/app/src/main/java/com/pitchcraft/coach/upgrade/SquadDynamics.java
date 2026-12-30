package com.pitchcraft.coach.upgrade;

import java.util.Random;

/** Morale / form / fatigue / injury-risk dynamics. Guided->commit->feedback:
 *  the learner commits minutes & rest, this returns the consequence chain.
 *  All coefficients ASSUMED priors for teaching tradeoffs, not fitted data. */
public final class SquadDynamics {
    private SquadDynamics() {}

    public record MatchEffect(double fatigueDelta, double moraleDelta, double formAfter,
                              double injuryRiskAfter, boolean loadSpike) {}

    /** Apply one match. minutes=0 means benched (morale cost, fatigue recovery). */
    public static MatchEffect applyMatch(PlayerState p, int minutes, double performance, boolean teamWon) {
        if (minutes < 0 || minutes > 120) throw new IllegalArgumentException("minutes");
        double beforeFatigue = p.fatigue(), beforeMorale = p.morale();
        boolean spike = p.lastMinutes() > 0 && minutes - p.lastMinutes() >= 45;
        if (minutes == 0) {
            p.setFatigue(p.fatigue() - 18);
            p.setMorale(p.morale() - (p.rating() >= 75 ? 6 : 3)); // stars hate benching more
        } else {
            double ageLoad = p.age() > 30 ? 1.25 : (p.isYouth() ? 1.1 : 1.0);
            p.setFatigue(p.fatigue() + minutes / 90.0 * 28 * ageLoad + (spike ? 8 : 0));
            p.setForm(0.7 * p.form() + 0.3 * (performance - 6.5));
            double morale = (teamWon ? 4 : -3) + (minutes >= 60 ? 2 : 0)
                    + (performance >= 7.5 ? 3 : performance < 5.5 ? -3 : 0);
            p.setMorale(p.morale() + morale);
        }
        p.addMinutes(minutes);
        return new MatchEffect(p.fatigue() - beforeFatigue, p.morale() - beforeMorale,
                p.form(), injuryRisk(p), spike);
    }

    public static void rest(PlayerState p, int days) {
        if (days < 0) throw new IllegalArgumentException("days");
        boolean wasCooked = p.fatigue() >= 70;
        p.setFatigue(p.fatigue() - days * 12.0);
        if (wasCooked && days >= 2) p.setMorale(p.morale() + 2); // felt looked-after
        if (p.injuredWeeks() > 0 && days >= 7) p.setInjuredWeeks(p.injuredWeeks() - 1);
    }

    /** Per-match injury probability prior: fatigue dominates, age & load add. */
    public static double injuryRisk(PlayerState p) {
        double r = 0.02 + p.fatigue() / 100.0 * 0.18
                + Math.max(0, p.age() - 30) * 0.01
                + (p.form() < -2 ? 0.02 : 0)
                + (p.morale() < 30 ? 0.01 : 0);
        return PlayerState.clamp(r, 0.005, 0.45);
    }

    /** Deterministic given the caller's seeded Random. Returns weeks out (0 = fit). */
    public static int rollInjury(PlayerState p, Random rng) {
        if (rng.nextDouble() >= injuryRisk(p)) return 0;
        int weeks = 1 + rng.nextInt(6);
        p.setInjuredWeeks(weeks);
        p.setMorale(p.morale() - 8);
        return weeks;
    }

    public static double avgFatigue(java.util.List<PlayerState> squad) {
        return squad.stream().mapToDouble(PlayerState::fatigue).average().orElse(0);
    }
    public static double avgMorale(java.util.List<PlayerState> squad) {
        return squad.stream().mapToDouble(PlayerState::morale).average().orElse(0);
    }
    /** Morale spread: a happy XI + miserable bench is a dressing-room risk. */
    public static double moraleSpread(java.util.List<PlayerState> squad) {
        double max = squad.stream().mapToDouble(PlayerState::morale).max().orElse(0);
        double min = squad.stream().mapToDouble(PlayerState::morale).min().orElse(0);
        return max - min;
    }
}
