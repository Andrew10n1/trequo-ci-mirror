package com.pitchcraft.coach.upgrade;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Test runner: plain main() assertions, no JUnit/Android deps. */
public final class AnalyseUpgradeTest {
    private static int checks;
    private static void ok(boolean c, String name) {
        checks++; if (!c) throw new AssertionError("FAIL: " + name);
    }
    private static void near(double a, double b, String name) { ok(Math.abs(a - b) < 1e-9, name + " " + a + " vs " + b); }
    private static void throws_(Runnable r, String name) {
        checks++; try { r.run(); } catch (RuntimeException e) { return; }
        throw new AssertionError("FAIL (no throw): " + name);
    }

    public static void main(String[] args) {
        // Possession value chain
        var chain = PossessionValueChain.analyse(List.of(
            new PossessionValueChain.Step("CB", "pass", 30, 34, 0.02),
            new PossessionValueChain.Step("8", "carry", 55, 34, 0.06),
            new PossessionValueChain.Step("10", "through ball", 80, 34, 0.22),
            new PossessionValueChain.Step("9", "shot", 94, 34, 0.30)), true);
        ok(chain.verdict() == PossessionValueChain.Verdict.VALUE_CREATED, "chain created");
        ok(chain.topContributor().equals("10"), "top contributor is the through ball");
        near(chain.netDelta(), 0.28, "net delta");
        ok(chain.basis() == PossessionValueChain.Basis.MEASURED, "measured basis");
        ok(chain.links().size() == 3, "3 links");
        var assumed = PossessionValueChain.analyse(List.of(
            new PossessionValueChain.Step("CB", "pass", 30, 34, null),
            new PossessionValueChain.Step("8", "carry", 60, 34, null),
            new PossessionValueChain.Step("9", "shot", 90, 34, null)), true);
        ok(assumed.basis() == PossessionValueChain.Basis.ASSUMED_PRIOR, "assumed labelled");
        ok(assumed.plainLine().contains("ASSUMED_PRIOR"), "label on surface line");
        ok(PossessionValueChain.assumedPrior(95, 34) > PossessionValueChain.assumedPrior(30, 34), "prior rises to goal");
        ok(PossessionValueChain.assumedPrior(80, 34) > PossessionValueChain.assumedPrior(80, 4), "prior peaks centrally");
        var short_ = PossessionValueChain.analyse(List.of(
            new PossessionValueChain.Step("CB", "pass", 30, 34, null)), false);
        ok(short_.verdict() == PossessionValueChain.Verdict.REFUSED_SMALL_N, "short chain refused");
        ok(PossessionValueChain.creationRate(List.of(chain)).refused(), "creation rate small n refused");
        throws_(() -> new PossessionValueChain.Step("X", "pass", 200, 34, null), "off pitch rejected");

        // Pressing traps / PPDA by third
        Map<PressingTraps.Third, PressingTraps.ZonePpda> ppda = PressingTraps.ppdaByThird(List.of(
            new PressingTraps.ZoneCount(PressingTraps.Third.FINAL, 60, 10),
            new PressingTraps.ZoneCount(PressingTraps.Third.MIDDLE, 80, 8),
            new PressingTraps.ZoneCount(PressingTraps.Third.DEFENSIVE, 5, 2)));
        near(ppda.get(PressingTraps.Third.FINAL).ppda(), 6.0, "final-third PPDA");
        ok(ppda.get(PressingTraps.Third.FINAL).band().contains("assumed"), "band labelled assumed");
        ok(ppda.get(PressingTraps.Third.DEFENSIVE).refused(), "small-n zone refused, no number");
        ok(Double.isNaN(ppda.get(PressingTraps.Third.DEFENSIVE).ppda()), "refused PPDA is NaN");
        ok(PressingTraps.pressHeight(ppda) == PressingTraps.Third.FINAL, "press set high");
        var windows = PressingTraps.regainWindows(List.of(
            new PressingTraps.CounterpressSeq(3, 80, 30), new PressingTraps.CounterpressSeq(4, 78, 40),
            new PressingTraps.CounterpressSeq(2, 85, 34), new PressingTraps.CounterpressSeq(9, 70, 20),
            new PressingTraps.CounterpressSeq(-1, 60, 34), new PressingTraps.CounterpressSeq(5, 82, 34)));
        ok(!windows.refused(), "windows readable");
        near(windows.within5(), 4.0 / 6, "within5 share");
        near(windows.notRegained(), 1.0 / 6, "escape share");
        ok(PressingTraps.regainWindows(List.of(new PressingTraps.CounterpressSeq(3, 80, 30))).refused(),
                "counterpress small n refused");
        ok(PressingTraps.trapLibrary().size() == 4, "4 trap cards");
        ok(PressingTraps.trapLibrary().stream().allMatch(t -> t.triggerX() >= 0 && t.triggerX() <= 105
                && !t.riskIfBeaten().isBlank()), "traps carry coords + risk");

        // Build-up patterns
        List<List<BuildUpPatterns.Touch>> poss = new ArrayList<>();
        for (int i = 0; i < 8; i++) poss.add(List.of(
            new BuildUpPatterns.Touch("CB", 25, 20, 0), new BuildUpPatterns.Touch("LB", 60, 8, 6)));
        for (int i = 0; i < 2; i++) poss.add(List.of(
            new BuildUpPatterns.Touch("CB", 25, 34, 0), new BuildUpPatterns.Touch("8", 60, 34, 6)));
        var mix = BuildUpPatterns.routeMix(poss);
        ok(!mix.refused() && mix.predictable(), "left-heavy build-up flagged predictable");
        near(mix.left(), 0.8, "left share");
        ok(BuildUpPatterns.routeMix(poss.subList(0, 4)).refused(), "route mix small n refused");
        ok(BuildUpPatterns.routeOf(poss.get(0)) == BuildUpPatterns.Route.LEFT, "route left");
        int thirdMan = BuildUpPatterns.thirdManCombos(List.of(
            new BuildUpPatterns.Touch("CB", 50, 34, 0),
            new BuildUpPatterns.Touch("9", 52, 34, 2),   // drops in, sets it back/sideways
            new BuildUpPatterns.Touch("8", 68, 34, 4)), 8); // third man beyond
        ok(thirdMan == 1, "third-man combo detected");
        ok(BuildUpPatterns.thirdManCombos(List.of(
            new BuildUpPatterns.Touch("CB", 40, 34, 0),
            new BuildUpPatterns.Touch("8", 55, 34, 2),
            new BuildUpPatterns.Touch("10", 70, 34, 4)), 8) == 0, "plain progression is not third-man");
        var sw = BuildUpPatterns.fastestSwitch(List.of(
            new BuildUpPatterns.Touch("LB", 50, 6, 0), new BuildUpPatterns.Touch("RB", 52, 62, 3)));
        ok(sw != null && sw.fast(), "fast switch beats the block");
        near(sw.metresPerSecond(), 56.0 / 3, "switch speed");
        ok(BuildUpPatterns.fastestSwitch(List.of(
            new BuildUpPatterns.Touch("LB", 50, 30, 0),
            new BuildUpPatterns.Touch("8", 55, 36, 2))) == null, "short pass is not a switch");

        // GK post-shot xG
        List<GoalkeeperPostShot.ShotFaced> faced = new ArrayList<>();
        for (int i = 0; i < 20; i++)
            faced.add(new GoalkeeperPostShot.ShotFaced(
                    GoalkeeperPostShot.Placement.LOW_CORNER, 0.5, i < 6));
        var keeper = GoalkeeperPostShot.analyse(faced);
        ok(!keeper.refused(), "keeper readable at n=20");
        near(keeper.psxgFaced(), 10.0, "PSxG faced");
        near(keeper.goalsPrevented(), 4.0, "goals prevented");
        ok(keeper.basis() == GoalkeeperPostShot.Basis.MEASURED_PSXG, "measured PSxG basis");
        ok(GoalkeeperPostShot.analyse(faced.subList(0, 5)).refused(), "keeper small n refused");
        ok(Double.isNaN(GoalkeeperPostShot.analyse(faced.subList(0, 5)).goalsPrevented()),
                "no prevented number when refused");
        List<GoalkeeperPostShot.ShotFaced> priorShots = new ArrayList<>();
        for (int i = 0; i < 20; i++)
            priorShots.add(new GoalkeeperPostShot.ShotFaced(
                    GoalkeeperPostShot.Placement.CENTRAL, null, i < 2));
        ok(GoalkeeperPostShot.analyse(priorShots).basis()
                == GoalkeeperPostShot.Basis.ASSUMED_PLACEMENT_PRIOR, "placement prior labelled assumed");
        ok(GoalkeeperPostShot.assumedPrior(GoalkeeperPostShot.Placement.TOP_BIN)
                > GoalkeeperPostShot.assumedPrior(GoalkeeperPostShot.Placement.CENTRAL), "prior ordering");
        throws_(() -> new GoalkeeperPostShot.ShotFaced(
                GoalkeeperPostShot.Placement.OFF_TARGET, null, true), "off-target goal rejected");

        // Chance quality vs finishing separation
        List<ChanceQualityFinishing.Shot> shots = new ArrayList<>();
        for (int i = 0; i < 40; i++) shots.add(new ChanceQualityFinishing.Shot(0.25, i < 4, i < 10));
        var split = ChanceQualityFinishing.analyse(shots, 8.0);
        ok(split.read() == ChanceQualityFinishing.Read.CREATING_NOT_CONVERTING, "creating, not converting");
        near(split.xgTotal(), 10.0, "xG total");
        near(split.finishingDelta(), -6.0, "raw finishing delta");
        ok(Math.abs(split.shrunkDelta()) < Math.abs(split.finishingDelta()), "shrinkage pulls to zero");
        ok(split.bigChances() == 10 && split.bigChancesScored() == 4, "big chances split");
        var smallSplit = ChanceQualityFinishing.analyse(shots.subList(0, 6), 8.0);
        ok(smallSplit.refused() && Double.isNaN(smallSplit.finishingDelta()), "finishing refused small n");
        ok(smallSplit.xgTotal() > 0, "chance quality still shown when finishing refused");

        // Hypothesis commit before reveal
        var q = new HypothesisCommit.Question(HypothesisCommit.Topic.PRESSING_TRAP,
                "Where is the press set?", List.of("Final third", "Own box"), 0,
                "Final-third PPDA 6.0 (n=60).");
        var s = new HypothesisCommit.Session(q);
        throws_(s::reveal, "reveal before commit blocked");
        s.commit(0, 0.9);
        throws_(() -> s.commit(1, 0.6), "second commit blocked (immutable)");
        var fb = s.reveal();
        ok(fb.correct(), "correct commit");
        near(fb.brier(), 0.01, "brier for confident correct");
        ok(fb.points() > 0.98, "calibration-aware points");
        throws_(s::reveal, "double reveal blocked");
        var s2 = new HypothesisCommit.Session(q);
        throws_(() -> s2.commit(0, 0.3), "confidence below 0.5 rejected");
        s2.commit(1, 0.9);
        ok(s2.reveal().verdict().contains("expensive"), "confident wrong named as expensive");
        ok(HypothesisCommit.calibration(List.of(fb), List.of(0.9)).refused(),
                "calibration small n refused");

        System.out.println("AnalyseUpgradeTest: " + checks + " checks passed");
    }
}
