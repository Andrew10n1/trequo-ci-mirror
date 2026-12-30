package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Test runner: main() assertions, no JUnit/Android. Prints count, exits non-zero on failure. */
public final class MyTeamTest {
    static int n = 0;
    static void ok(boolean c, String msg) { n++; if (!c) throw new AssertionError(msg); }
    static void near(double a, double b, double eps, String msg) { ok(Math.abs(a - b) <= eps, msg + " " + a + " vs " + b); }

    static List<PlayerState> squad(double fatigue) {
        List<PlayerState> s = new ArrayList<>();
        for (int i = 0; i < 10; i++) s.add(new PlayerState("P" + i, 24 + i % 8, 74, 60, fatigue));
        s.add(new PlayerState("Youth", 18, 66, 55, fatigue));
        return s;
    }

    public static void main(String[] args) {
        // Dynamics
        PlayerState p = new PlayerState("A", 28, 78, 60, 20);
        var e = SquadDynamics.applyMatch(p, 90, 8.0, true);
        ok(e.fatigueDelta() > 25, "90min loads fatigue");
        ok(p.form() > 0, "good performance lifts form");
        ok(p.morale() > 60, "win+minutes+performance lifts morale");
        PlayerState star = new PlayerState("Star", 27, 85, 60, 50);
        SquadDynamics.applyMatch(star, 0, 0, false);
        ok(star.morale() == 54, "benched star morale -6");
        ok(star.fatigue() == 32, "bench recovers fatigue");
        PlayerState old = new PlayerState("Old", 34, 75, 60, 20);
        PlayerState young = new PlayerState("Yng", 24, 75, 60, 20);
        SquadDynamics.applyMatch(old, 90, 6.5, true);
        SquadDynamics.applyMatch(young, 90, 6.5, true);
        ok(old.fatigue() > young.fatigue(), "older player loads faster");
        PlayerState cooked = new PlayerState("C", 28, 75, 60, 95);
        PlayerState fresh = new PlayerState("F", 28, 75, 60, 10);
        ok(SquadDynamics.injuryRisk(cooked) > SquadDynamics.injuryRisk(fresh) * 3, "fatigue drives injury risk");
        ok(SquadDynamics.injuryRisk(cooked) <= 0.45, "injury risk capped");
        SquadDynamics.rest(cooked, 3);
        ok(cooked.fatigue() == 59, "rest recovers 12/day");
        ok(cooked.morale() == 62, "resting cooked player lifts morale");
        // Load spike
        PlayerState sp = new PlayerState("S", 25, 72, 60, 10);
        SquadDynamics.applyMatch(sp, 10, 6.5, true);
        var spike = SquadDynamics.applyMatch(sp, 90, 6.5, true);
        ok(spike.loadSpike(), "10->90min is a load spike");
        // Deterministic injury roll
        PlayerState i1 = new PlayerState("I", 30, 75, 40, 100);
        PlayerState i2 = new PlayerState("I", 30, 75, 40, 100);
        ok(SquadDynamics.rollInjury(i1, new Random(7)) == SquadDynamics.rollInjury(i2, new Random(7)),
                "seeded injury deterministic");
        ok(fresh.effectiveRating() > cooked.effectiveRating(), "fatigue drags effective rating");

        // Budget
        TransferBudget b = new TransferBudget(50, 1000, 800);
        var s1 = b.sign(20, 100, 4);
        near(s1.totalCommitmentM(), 20 + 100 * 52 * 4 / 1000.0, 0.001, "wages in total commitment");
        ok(s1.budgetAfterM() == 30, "fee leaves budget");
        ok(s1.wageHeadroomK() == 100, "wage headroom tracked");
        TransferBudget broke = new TransferBudget(10, 500, 490);
        var s2 = broke.sign(40, 200, 5);
        ok(s2.pressureAfter() >= 50, "overspend raises board pressure");
        ok(broke.consequences().stream().anyMatch(c -> c.contains("Overdrawn")), "debt consequence named");
        ok(broke.consequences().stream().anyMatch(c -> c.contains("ASSUMED")), "honesty label present");
        broke.sell(30, 150);
        ok(broke.budgetM() == 0, "sale restores budget");
        ok(new TransferBudget(50, 1000, 500).consequences().get(0).contains("Healthy"), "healthy budget verdict");

        // Opponent adaptation
        OpponentAdaptation ad = new OpponentAdaptation();
        near(ad.effectiveness(OpponentAdaptation.Tactic.HIGH_PRESS), 1.0, 1e-9, "fresh tactic full effect");
        for (int i = 0; i < 5; i++) ad.recordUse(OpponentAdaptation.Tactic.HIGH_PRESS);
        ok(ad.effectiveness(OpponentAdaptation.Tactic.HIGH_PRESS) < 0.75, "repetition decays effectiveness");
        ok(ad.counterStrength(OpponentAdaptation.Tactic.HIGH_PRESS) == 0.75, "counter strength grows");
        ok(ad.effectiveness(OpponentAdaptation.Tactic.DIRECT) > 1.0, "switch earns surprise");
        ok(ad.scoutReport().contains("go long"), "scout report names the counter");
        OpponentAdaptation ad2 = new OpponentAdaptation();
        for (int i = 0; i < 10; i++) ad2.recordUse(OpponentAdaptation.Tactic.LOW_BLOCK);
        near(ad2.effectiveness(OpponentAdaptation.Tactic.LOW_BLOCK), 0.65, 1e-9, "decay floored at -35pts");

        // Youth
        ok(YouthDevelopment.evaluate(45, 8).growthPoints() > YouthDevelopment.evaluate(5, 8).growthPoints(),
                "minutes grow youth");
        ok(YouthDevelopment.evaluate(90, 8).burnoutRisk() > YouthDevelopment.evaluate(45, 8).burnoutRisk(),
                "overplay burns out");
        ok(YouthDevelopment.evaluate(90, 8).growthPoints() < YouthDevelopment.evaluate(70, 8).growthPoints(),
                "overload reverses growth");
        ok(YouthDevelopment.evaluate(45, 12).teamRatingDelta() < YouthDevelopment.evaluate(45, 2).teamRatingDelta(),
                "bigger gap costs team more today");
        PlayerState youth = new PlayerState("Kid", 18, 64, 55, 20);
        YouthDevelopment.applyBlock(youth, 45, 76);
        ok(youth.rating() > 64 && youth.morale() > 55, "sweet-spot block grows rating+morale");

        // Season chain + process rubric independence from result/seed
        var decision = new SeasonConsequences.Decision(0.5, 45, 10,
                OpponentAdaptation.Tactic.POSSESSION, 2);
        var f1 = SeasonConsequences.commit(decision, squad(70), new TransferBudget(50, 1000, 700),
                new OpponentAdaptation(), 42L, 6);
        var f2 = SeasonConsequences.commit(decision, squad(70), new TransferBudget(50, 1000, 700),
                new OpponentAdaptation(), 999L, 6);
        ok(f1.rubric().total() == f2.rubric().total(), "rubric is process: seed cannot move it");
        ok(f1.wins() + f1.draws() + f1.losses() == 6, "block of 6 accounted");
        var f1again = SeasonConsequences.commit(decision, squad(70), new TransferBudget(50, 1000, 700),
                new OpponentAdaptation(), 42L, 6);
        ok(f1.wins() == f1again.wins() && f1.injuries() == f1again.injuries(), "same seed same season");
        ok(f1.honesty().contains("ASSUMED"), "feedback carries honesty label");
        ok(!f1.chain().isEmpty(), "consequence chain reported");
        // Bad process scores worse than good process on identical state
        OpponentAdaptation scouted = new OpponentAdaptation();
        for (int i = 0; i < 6; i++) scouted.recordUse(OpponentAdaptation.Tactic.HIGH_PRESS);
        var good = SeasonConsequences.rubric(new SeasonConsequences.Decision(0.5, 45, 5,
                OpponentAdaptation.Tactic.DIRECT, 2), squad(70), new TransferBudget(50, 1000, 700), scouted);
        var bad = SeasonConsequences.rubric(new SeasonConsequences.Decision(0.0, 95, 80,
                OpponentAdaptation.Tactic.HIGH_PRESS, 0), squad(70), new TransferBudget(50, 1000, 700), scouted);
        ok(good.total() > bad.total() + 8, "rubric separates good/bad process: " + good.total() + " vs " + bad.total());
        ok(bad.adaptability() == 1 && bad.budgetDiscipline() == 1, "scouted tactic + overspend floored");
        ok(good.loadManagement() == 5 && good.developmentBalance() == 5, "rotation+youth sweet spot rewarded");

        System.out.println("MyTeamTest: " + n + " assertions passed");
    }
}
