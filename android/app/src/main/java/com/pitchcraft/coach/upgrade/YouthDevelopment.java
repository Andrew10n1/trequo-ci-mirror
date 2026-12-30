package com.pitchcraft.coach.upgrade;

/** Youth minutes tradeoff: minutes grow the player, cost the team today,
 *  and too many too soon burns them out. ASSUMED priors. */
public final class YouthDevelopment {
    private YouthDevelopment() {}

    public record Tradeoff(double growthPoints, double teamRatingDelta,
                           double burnoutRisk, String verdict) {}

    /** minutesPerMatch over a block; ratingGap = starter rating − youth rating. */
    public static Tradeoff evaluate(int minutesPerMatch, double ratingGap) {
        if (minutesPerMatch < 0 || minutesPerMatch > 120) throw new IllegalArgumentException("minutes");
        // Growth: sweet spot 30-60, diminishing then negative (burnout) beyond 75.
        double growth;
        if (minutesPerMatch < 15) growth = minutesPerMatch * 0.02;            // stagnation
        else if (minutesPerMatch <= 60) growth = 0.3 + (minutesPerMatch - 15) * 0.03;
        else if (minutesPerMatch <= 75) growth = 1.65 + (minutesPerMatch - 60) * 0.01;
        else growth = 1.8 - (minutesPerMatch - 75) * 0.04;                   // overload
        double teamDelta = -Math.max(0, ratingGap) * minutesPerMatch / 90.0 * 0.35;
        double burnout = minutesPerMatch <= 60 ? 0.03
                : Math.min(0.5, 0.03 + (minutesPerMatch - 60) * 0.012);
        String verdict = minutesPerMatch < 15 ? "Bench-warming: loan or play him"
                : minutesPerMatch <= 60 ? "Sweet spot: growing without costing much"
                : minutesPerMatch <= 75 ? "Heavy load: watch fatigue weekly"
                : "Burnout risk: growth now, breakdown later";
        return new Tradeoff(growth, teamDelta, burnout, verdict);
    }

    /** Apply a block of development to the player (rating + morale). */
    public static Tradeoff applyBlock(PlayerState youth, int minutesPerMatch, double starterRating) {
        if (!youth.isYouth()) throw new IllegalArgumentException("not youth");
        Tradeoff t = evaluate(minutesPerMatch, starterRating - youth.rating());
        youth.setRating(youth.rating() + t.growthPoints());
        youth.setMorale(youth.morale() + (minutesPerMatch >= 30 ? 5 : -4));
        return t;
    }
}
