package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Season consequences chain: commit a decision bundle -> simulated block of
 *  matches -> feedback scored on PROCESS (rubric from the decision + state
 *  snapshot, computed before any result) with results reported separately.
 *  A good process can lose; the rubric must not pretend otherwise.
 *  Deterministic for a given seed. All priors ASSUMED. */
public final class SeasonConsequences {
    private SeasonConsequences() {}

    /** rotation 0..1 (share of minutes spread), youthMinutes per match,
     *  spendM this window, tactic repeated across the block, restDays between. */
    public record Decision(double rotation, int youthMinutes, double spendM,
                           OpponentAdaptation.Tactic tactic, int restDays) {
        public Decision {
            if (rotation < 0 || rotation > 1) throw new IllegalArgumentException("rotation");
            if (youthMinutes < 0 || youthMinutes > 120 || spendM < 0 || restDays < 0)
                throw new IllegalArgumentException("decision");
        }
    }

    /** Each 0..5. Computed pre-simulation: seed/result cannot move these. */
    public record Rubric(int loadManagement, int moraleHandling, int budgetDiscipline,
                         int adaptability, int developmentBalance, List<String> reasons) {
        public int total() {
            return loadManagement + moraleHandling + budgetDiscipline + adaptability + developmentBalance;
        }
    }

    public record Feedback(int wins, int draws, int losses, int injuries, Rubric rubric,
                           List<String> chain, String verdict, String honesty) {}

    public static Rubric rubric(Decision d, List<PlayerState> squad,
                                TransferBudget budget, OpponentAdaptation adaptation) {
        List<String> why = new ArrayList<>();
        double fatigue = SquadDynamics.avgFatigue(squad);
        // Load: tired squad needs rotation+rest; fresh squad rotating wastes cohesion.
        int load;
        if (fatigue >= 65) load = d.rotation() >= 0.4 && d.restDays() >= 2 ? 5 : d.rotation() >= 0.2 ? 3 : 1;
        else if (fatigue >= 40) load = d.rotation() >= 0.2 ? 5 : 3;
        else load = d.rotation() <= 0.5 ? 5 : 3;
        why.add("Load: squad fatigue " + Math.round(fatigue) + ", rotation " + d.rotation());
        // Morale: wide spread needs minutes spread; content squad, don't churn.
        double spread = SquadDynamics.moraleSpread(squad);
        int morale = spread >= 35 ? (d.rotation() >= 0.3 ? 5 : 2)
                : spread >= 20 ? (d.rotation() >= 0.15 ? 4 : 3) : 4;
        why.add("Morale: spread " + Math.round(spread));
        // Budget: spend vs what's actually there.
        double ratio = budget.budgetM() <= 0 ? (d.spendM() > 0 ? 99 : 0) : d.spendM() / budget.budgetM();
        int budgetScore = ratio <= 0.5 ? 5 : ratio <= 0.85 ? 4 : ratio <= 1.0 ? 3 : ratio <= 1.5 ? 2 : 1;
        if (budget.boardPressure() >= 60 && d.spendM() > 0) budgetScore = Math.max(1, budgetScore - 2);
        why.add("Budget: spending " + Math.round(ratio * 100) + "% of funds");
        // Adaptability: repeating a scouted tactic is the sin.
        int priorUses = adaptation.uses(d.tactic());
        int adapt = priorUses <= 1 ? 5 : priorUses == 2 ? 4 : priorUses == 3 ? 3 : priorUses == 4 ? 2 : 1;
        why.add("Adaptability: tactic already seen " + priorUses + " times");
        // Development: youth minutes in the sweet spot.
        int dev = d.youthMinutes() >= 30 && d.youthMinutes() <= 60 ? 5
                : d.youthMinutes() > 60 && d.youthMinutes() <= 75 ? 3
                : d.youthMinutes() > 75 ? 2 : d.youthMinutes() >= 15 ? 3 : 2;
        why.add("Development: youth " + d.youthMinutes() + " min/match");
        return new Rubric(load, morale, budgetScore, adapt, dev, List.copyOf(why));
    }

    /** Commit + simulate a block (default 6 matches). Mutates squad/budget/adaptation. */
    public static Feedback commit(Decision d, List<PlayerState> squad, TransferBudget budget,
                                  OpponentAdaptation adaptation, long seed, int matches) {
        Rubric rubric = rubric(d, squad, budget, adaptation); // process first, before results
        List<String> chain = new ArrayList<>();
        if (d.spendM() > 0) {
            var s = budget.sign(d.spendM(), d.spendM() * 4, 4); // wage prior: £4k/wk per £1m fee
            chain.add("Spent £" + d.spendM() + "m -> " + s.verdict().toLowerCase(java.util.Locale.ROOT));
        }
        Random rng = new Random(seed);
        int w = 0, dr = 0, l = 0, injuries = 0;
        for (int m = 0; m < matches; m++) {
            double eff = adaptation.effectiveness(d.tactic());
            double team = squad.stream().filter(PlayerState::available)
                    .mapToDouble(PlayerState::effectiveRating).average().orElse(60)
                    + (eff - 1.0) * 12
                    + YouthDevelopment.evaluate(d.youthMinutes(), 8).teamRatingDelta()
                    + (d.spendM() > 0 ? Math.min(3, d.spendM() * 0.05) : 0);
            double opp = 72 + rng.nextGaussian() * 3;
            double winP = 1.0 / (1.0 + Math.exp(-(team - opp) / 4.0));
            double roll = rng.nextDouble();
            boolean won = roll < winP * 0.85, drew = !won && roll < winP * 0.85 + 0.24;
            if (won) w++; else if (drew) dr++; else l++;
            adaptation.recordUse(d.tactic());
            for (PlayerState p : squad) {
                if (!p.available()) { SquadDynamics.rest(p, 7); continue; }
                int minutes = p.isYouth() ? d.youthMinutes()
                        : (int) Math.round(90 - d.rotation() * 45);
                SquadDynamics.applyMatch(p, minutes, 6.0 + rng.nextGaussian(), won);
                if (minutes > 0 && SquadDynamics.rollInjury(p, rng) > 0) {
                    injuries++;
                    chain.add(p.name() + " injured - fatigue was " + Math.round(p.fatigue()));
                }
                SquadDynamics.rest(p, d.restDays());
            }
        }
        chain.add(adaptation.scoutReport());
        chain.addAll(budget.consequences());
        String verdict = rubric.total() >= 20 ? "Strong process - trust it over one block of results"
                : rubric.total() >= 14 ? "Mixed process - fix the lowest rubric line first"
                : "Weak process - results are flattering or punishing you by luck";
        return new Feedback(w, dr, l, injuries, rubric, List.copyOf(chain), verdict, PlayerState.HONESTY);
    }
}
