package com.pitchcraft.coach.upgrade;

import com.pitchcraft.coach.upgrade.ConstraintDrillDesigner.DrillSpec;
import com.pitchcraft.coach.upgrade.ConstraintDrillDesigner.Rule;
import com.pitchcraft.coach.upgrade.PeriodisationWeekBuilder.DayCode;
import com.pitchcraft.coach.upgrade.SessionToMatchTransferCheck.Verdict;

/** Plain main() assertion runner - no test framework needed. */
public final class PlanUpgradeTest {
    private static int checks = 0;
    private static void ok(boolean cond, String name) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + name);
    }
    public static void main(String[] args) {
        // Periodisation: structure MD-4..MD+1, taper, cap, labels
        var week = PeriodisationWeekBuilder.build(1000, 8, false);
        ok(week.days().size() == 6, "six days MD-4..MD+1");
        ok(week.days().get(0).day() == DayCode.MD_MINUS_4
                && week.days().get(5).day() == DayCode.MD_PLUS_1, "day order");
        ok(week.totalLoad() == 1080, "total = +8% of 1000, got " + week.totalLoad());
        ok(week.days().get(4).loadUnits() == 0, "match not counted as training load");
        ok(week.days().get(3).loadUnits() < week.days().get(2).loadUnits(), "MD-1 taper below MD-2");
        ok(week.days().get(5).intensityCapPercent() <= 50, "MD+1 recovery cap");
        ok(week.days().stream().allMatch(d -> d.commitQuestion().startsWith("Commit")), "commit each day");
        var capped = PeriodisationWeekBuilder.build(1000, 25, false);
        ok(capped.totalLoad() == 1100, "rise capped at +10%");
        ok(capped.warnings().stream().anyMatch(w -> w.contains("capped")), "cap warned, not silent");
        var congested = PeriodisationWeekBuilder.build(1000, 0, true);
        ok(congested.days().get(3).loadUnits() >= week.days().get(3).loadUnits() - 20,
                "congested week still tapers");
        ok("UNREVIEWED".equals(week.evidenceStatus()) && week.modelLabel().contains("ASSUMED"),
                "honesty labels present");
        boolean threw = false;
        try { PeriodisationWeekBuilder.build(0, 5, false); } catch (IllegalArgumentException e) { threw = true; }
        ok(threw, "zero previous load rejected");

        // Constraint designer: levers move predictions in expected directions
        var tight = ConstraintDrillDesigner.predict(new DrillSpec(20, 15, 4, 4, 0, Rule.TWO_TOUCH, "scan before receiving"));
        var big = ConstraintDrillDesigner.predict(new DrillSpec(50, 40, 4, 4, 0, Rule.TWO_TOUCH, "scan before receiving"));
        ok(tight.decisionPressure0to100() > big.decisionPressure0to100(), "less space -> more pressure");
        ok(tight.areaPerPlayerM2() < big.areaPerPlayerM2(), "area per player computed");
        var overload = ConstraintDrillDesigner.predict(new DrillSpec(30, 20, 5, 3, 2, Rule.FREE_PLAY, "find free player"));
        var underload = ConstraintDrillDesigner.predict(new DrillSpec(30, 20, 3, 5, 0, Rule.FREE_PLAY, "find free player"));
        ok(overload.touchOpportunity0to100() > underload.touchOpportunity0to100(), "overload -> more touches");
        var switchRule = ConstraintDrillDesigner.predict(new DrillSpec(30, 20, 5, 5, 0, Rule.MUST_SWITCH_BEFORE_SCORE, "switch play"));
        var freeRule = ConstraintDrillDesigner.predict(new DrillSpec(30, 20, 5, 5, 0, Rule.FREE_PLAY, "switch play"));
        ok(switchRule.widthIncentive0to100() > freeRule.widthIncentive0to100(), "switch rule -> width incentive");
        ok(tight.predictedEffects().size() == 3, "one predicted effect per lever family");
        ok(tight.commitQuestion().contains("Commit"), "commit before running drill");
        ok(ConstraintDrillDesigner.compare(true, 12, 8).contains("held"), "compare: prediction held");
        ok(ConstraintDrillDesigner.compare(true, 5, 8).contains("missed"), "compare: prediction missed");
        ok(ConstraintDrillDesigner.compare(false, 8, 8).contains("No change"), "compare: no change");
        threw = false;
        try { ConstraintDrillDesigner.predict(new DrillSpec(20, 15, 4, 4, 0, Rule.FREE_PLAY, " ")); }
        catch (IllegalArgumentException e) { threw = true; }
        ok(threw, "blank target behaviour rejected (guided step first)");

        // Transfer check: n honesty, verdict bands, calibration
        var small = SessionToMatchTransferCheck.check("third-man runs", 0.5, 3, 3);
        ok(small.verdict() == Verdict.NOT_ENOUGH_EVIDENCE, "n=3 cannot prove transfer");
        ok(small.honestyLabel().contains("n=3") && small.honestyLabel().contains("not tracking"),
                "honesty label carries n");
        var seen = SessionToMatchTransferCheck.check("third-man runs", 0.5, 10, 7);
        ok(seen.verdict() == Verdict.TRANSFER_SEEN && Math.abs(seen.successRate() - 0.7) < 1e-9, "70% transfer seen");
        ok(Math.abs(seen.calibrationError() - 0.2) < 1e-9, "calibration error vs committed prediction");
        ok(SessionToMatchTransferCheck.check("press triggers", 0.8, 10, 2).verdict() == Verdict.NOT_SEEN_YET,
                "20% not seen yet");
        ok(SessionToMatchTransferCheck.check("press triggers", 0.5, 10, 5).verdict() == Verdict.PARTIAL,
                "50% partial");
        threw = false;
        try { SessionToMatchTransferCheck.check("x", 0.5, 4, 5); } catch (IllegalArgumentException e) { threw = true; }
        ok(threw, "successes > attempts rejected");

        System.out.println("PlanUpgradeTest: " + checks + "/" + checks + " checks passed");
    }
}
