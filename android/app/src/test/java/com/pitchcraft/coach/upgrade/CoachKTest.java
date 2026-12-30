package com.pitchcraft.coach.upgrade;

import java.util.List;

/** Test runner: main() assertions, no JUnit/Android. */
public final class CoachKTest {
    static int n = 0;
    static void ok(boolean c, String msg) { n++; if (!c) throw new AssertionError(msg); }

    public static void main(String[] args) {
        // Catalogue + variants
        ok(InGameScenario.catalogue().size() == 4, "four scenario types");
        var v1 = InGameScenario.variant(InGameScenario.Type.TEN_MAN, 5L);
        var v2 = InGameScenario.variant(InGameScenario.Type.TEN_MAN, 5L);
        ok(v1.equals(v2), "seeded variant deterministic");
        ok(v1.players() == 10, "ten-man variant keeps ten men");

        // Ten men: compact + fresh legs beats heroic high press
        var ten = InGameScenario.base(InGameScenario.Type.TEN_MAN);
        var sensible = new Levers.Bundle(Levers.Shape.EXTRA_MIDFIELDER, Levers.Tempo.SLOW,
                Levers.Pressing.MID_BLOCK, Levers.Sub.FRESH_LEGS, Levers.Risk.LOW, 2);
        var heroic = new Levers.Bundle(Levers.Shape.BACK_THREE_ATTACK, Levers.Tempo.RAISE,
                Levers.Pressing.HIGH, Levers.Sub.ATTACKER, Levers.Risk.HIGH, 2);
        ok(InGameRubric.evaluate(ten, sensible).total() > InGameRubric.evaluate(ten, heroic).total() + 8,
                "ten-man rubric separates sense from heroics");
        ok(InGameRubric.evaluate(ten, heroic).notes().stream().anyMatch(s -> s.contains("press high")),
                "feedback names the error");

        // Protect lead: timing of risk matters (early low-risk punished)
        var late = InGameScenario.base(InGameScenario.Type.PROTECT_LEAD); // 75'
        var early = new InGameScenario.Scenario(InGameScenario.Type.PROTECT_LEAD, 55, 1, 0, 50, 11, "early");
        var parkBus = new Levers.Bundle(Levers.Shape.BACK_FIVE, Levers.Tempo.SLOW,
                Levers.Pressing.DROP, Levers.Sub.DEFENDER, Levers.Risk.LOW, 2);
        ok(InGameRubric.evaluate(late, parkBus).riskCalibration() == 5, "late low risk correct");
        ok(InGameRubric.evaluate(early, parkBus).riskCalibration() < 5, "early bus-parking punished");
        ok(InGameRubric.evaluate(early, parkBus).notes().stream().anyMatch(s -> s.contains("siege")),
                "siege warning given");

        // Chasing: late gamble rewarded, slow tempo punished, delay punished
        var chase = InGameScenario.base(InGameScenario.Type.CHASING_GAME); // 70', 20 left
        var lateChase = new InGameScenario.Scenario(InGameScenario.Type.CHASING_GAME, 82, -1, 0, 60, 11, "late");
        var gamble = new Levers.Bundle(Levers.Shape.BACK_THREE_ATTACK, Levers.Tempo.RAISE,
                Levers.Pressing.HIGH, Levers.Sub.ATTACKER, Levers.Risk.HIGH, 1);
        var timid = new Levers.Bundle(Levers.Shape.BACK_FIVE, Levers.Tempo.SLOW,
                Levers.Pressing.DROP, Levers.Sub.NONE, Levers.Risk.LOW, 15);
        ok(InGameRubric.evaluate(lateChase, gamble).riskCalibration() == 5, "late gamble correct");
        ok(InGameRubric.evaluate(chase, gamble).total() > InGameRubric.evaluate(chase, timid).total() + 8,
                "chasing rubric separates gamble from timid");
        var slowGamble = new Levers.Bundle(Levers.Shape.BACK_THREE_ATTACK, Levers.Tempo.RAISE,
                Levers.Pressing.HIGH, Levers.Sub.ATTACKER, Levers.Risk.HIGH, 14);
        ok(InGameRubric.evaluate(lateChase, slowGamble).timing() <= 2, "late delay capped");

        // Momentum: kill it, don't feed it
        var mom = InGameScenario.base(InGameScenario.Type.MOMENTUM_SWING);
        var kill = new Levers.Bundle(Levers.Shape.EXTRA_MIDFIELDER, Levers.Tempo.SLOW,
                Levers.Pressing.MID_BLOCK, Levers.Sub.FRESH_LEGS, Levers.Risk.BALANCED, 3);
        var feed = new Levers.Bundle(Levers.Shape.KEEP, Levers.Tempo.RAISE,
                Levers.Pressing.HIGH, Levers.Sub.NONE, Levers.Risk.HIGH, 3);
        ok(InGameRubric.evaluate(mom, kill).total() > InGameRubric.evaluate(mom, feed).total(),
                "momentum: control beats feeding it");

        // Coherence contradictions
        var incoherent = new Levers.Bundle(Levers.Shape.BACK_FIVE, Levers.Tempo.SLOW,
                Levers.Pressing.HIGH, Levers.Sub.DEFENDER, Levers.Risk.HIGH, 2);
        ok(Levers.contradictions(incoherent).size() >= 3, "contradictions detected");
        ok(InGameRubric.evaluate(ten, incoherent).leverCoherence() == 1, "incoherence floored");

        // Fatigue + high press interaction
        var cooked = new InGameScenario.Scenario(InGameScenario.Type.MOMENTUM_SWING, 80, 0, -0.5, 90, 11, "cooked");
        ok(InGameRubric.evaluate(cooked, feed).notes().stream().anyMatch(s -> s.contains("Cooked")),
                "fatigue/press clash named");

        // Process independence: seed/outcome cannot move rubric
        var c1 = InGameRubric.commit(ten, sensible, 1L);
        var c2 = InGameRubric.commit(ten, sensible, 12345L);
        ok(c1.rubric().total() == c2.rubric().total(), "rubric independent of simulated outcome");
        ok(c1.honesty().contains("ASSUMED"), "honesty label on feedback");
        ok(c1.nextFocus().startsWith("Next focus:"), "next focus named");
        ok(InGameRubric.commit(ten, heroic, 1L).rubric().weakest() != null, "weakest dimension named");

        // Coach K: ≤8 words everywhere
        for (var t : CoachKChallenge.Theme.values())
            ok(CoachKChallenge.words(t.challenge) <= 8, "≤8 words: " + t.challenge);

        // Weakest theme picked, scaffold fades with mastery
        var weak = List.of(
                new CoachKChallenge.WeakTheme(CoachKChallenge.Theme.WIDTH, 0.3, 10, 0.8),
                new CoachKChallenge.WeakTheme(CoachKChallenge.Theme.REST_DEFENCE, 0.9, 2, 0.3));
        var ch = CoachKChallenge.generate(weak, null, 3L);
        ok(ch.theme() == CoachKChallenge.Theme.REST_DEFENCE, "weakest theme chosen");
        ok(ch.scaffold() == CoachKChallenge.Scaffold.FULL, "struggling = full scaffold");
        ok(ch.support().contains("·"), "full scaffold = hint + example");
        ok(ch.honesty().contains("tracked"), "personalisation labelled honestly");
        ok(CoachKChallenge.scaffoldFor(new CoachKChallenge.WeakTheme(
                CoachKChallenge.Theme.WIDTH, 0.5, 8, 0.55)) == CoachKChallenge.Scaffold.PARTIAL,
                "mid mastery = partial scaffold");
        ok(CoachKChallenge.scaffoldFor(new CoachKChallenge.WeakTheme(
                CoachKChallenge.Theme.WIDTH, 0.2, 12, 0.85)) == CoachKChallenge.Scaffold.NONE,
                "mastered = scaffold faded");
        var faded = CoachKChallenge.generate(List.of(new CoachKChallenge.WeakTheme(
                CoachKChallenge.Theme.WIDTH, 0.9, 12, 0.85)), null, 1L);
        ok(faded.support().isEmpty(), "faded scaffold shows bare challenge");

        // No repeat of last theme when alternative near as weak
        var two = List.of(
                new CoachKChallenge.WeakTheme(CoachKChallenge.Theme.WIDTH, 0.90, 5, 0.5),
                new CoachKChallenge.WeakTheme(CoachKChallenge.Theme.COMPACTNESS, 0.85, 5, 0.5));
        ok(CoachKChallenge.generate(two, CoachKChallenge.Theme.WIDTH, 2L).theme()
                == CoachKChallenge.Theme.COMPACTNESS, "avoids repeating last theme");

        // Empty data = honest starter, still ≤8 words, deterministic
        var starter = CoachKChallenge.generate(List.of(), null, 9L);
        ok(starter.honesty().contains("Starter"), "no fake personalisation");
        ok(starter.wordCount() <= 8, "starter ≤8 words");
        ok(CoachKChallenge.generate(List.of(), null, 9L).theme() == starter.theme(),
                "starter deterministic by seed");

        System.out.println("CoachKTest: " + n + " assertions passed");
    }
}
