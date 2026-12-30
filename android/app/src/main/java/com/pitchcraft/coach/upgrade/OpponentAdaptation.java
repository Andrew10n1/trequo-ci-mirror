package com.pitchcraft.coach.upgrade;

import java.util.EnumMap;
import java.util.Map;

/** Opponents adapt over a season: repeat a tactic and they counter it.
 *  Effectiveness decays with repetition; switching buys surprise back.
 *  Decay rates are ASSUMED priors, labelled as such in the UI. */
public final class OpponentAdaptation {
    public enum Tactic {
        HIGH_PRESS("go long over your press"),
        LOW_BLOCK("shoot from distance, overload the box"),
        POSSESSION("press your pivot, trap the touchline"),
        DIRECT("drop off, win second balls"),
        WING_OVERLOAD("double up wide, leave the far side");
        final String counter;
        Tactic(String c) { counter = c; }
        public String counter() { return counter; }
    }

    private final Map<Tactic, Integer> uses = new EnumMap<>(Tactic.class);
    private Tactic last;

    /** 1.0 = full effect. Each repeat costs 6pts, floored at -35pts;
     *  a switch to a rarely-used tactic earns up to +8pts surprise. */
    public double effectiveness(Tactic t) {
        int n = uses.getOrDefault(t, 0);
        double eff = 1.0 - Math.min(0.35, n * 0.06);
        if (last != null && last != t && n <= 1) eff += 0.08;
        return eff;
    }

    /** How prepared opponents are for this tactic, 0..1. */
    public double counterStrength(Tactic t) {
        return Math.min(1.0, uses.getOrDefault(t, 0) * 0.15);
    }

    public void recordUse(Tactic t) {
        uses.merge(t, 1, Integer::sum);
        last = t;
    }

    public int uses(Tactic t) { return uses.getOrDefault(t, 0); }
    public Tactic last() { return last; }

    public Tactic mostUsed() {
        Tactic best = null; int bestN = 0;
        for (var e : uses.entrySet()) if (e.getValue() > bestN) { bestN = e.getValue(); best = e.getKey(); }
        return best;
    }

    /** Scout line for the Analyse/My team surface - short, visual-first. */
    public String scoutReport() {
        Tactic m = mostUsed();
        if (m == null || uses(m) < 3) return "No pattern yet - opponents still guessing";
        return "They've seen your " + m.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')
                + " " + uses(m) + " times: expect them to " + m.counter();
    }
}
