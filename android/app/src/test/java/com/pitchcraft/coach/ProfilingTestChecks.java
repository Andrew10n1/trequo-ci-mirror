package com.pitchcraft.coach;

import java.util.Arrays;
import java.util.List;

/** Plain-main checks (JDK17 lane harness); merger ports to JUnit/Robolectric. */
public final class ProfilingTestChecks {
    @org.junit.Test public void laneChecksPass() { main(new String[0]); }
    static int passed;
    static void ok(boolean c, String n) { if (!c) throw new AssertionError(n); passed++; }
    static void throws_(Runnable r, String n) {
        try { r.run(); } catch (RuntimeException e) { passed++; return; }
        throw new AssertionError("expected throw: " + n);
    }
    static boolean near(double a, double b) { return Math.abs(a - b) < 1e-9; }

    public static void main(String[] a) {
        MultiMatchProfile p = new MultiMatchProfile("Team A", "StatsBomb open data", false,
            Arrays.asList(
                new MultiMatchProfile.MatchLine(90, 1.8, 12, 30, 9.0),
                new MultiMatchProfile.MatchLine(90, 0.9, 8, 20, 11.0),
                new MultiMatchProfile.MatchLine(45, 0.45, 4, 10, 10.0)));
        ok(p.matches() == 3 && p.thin(), "thin under 5 matches");
        ok(near(p.minutes(), 225), "minutes sum");
        ok(near(p.xgPer90(), 3.15 / 225 * 90), "xg per90");
        ok(near(p.ppda(), (9*90 + 11*90 + 10*45) / 225.0), "ppda weighted");
        ok(p.badge().contains("StatsBomb") && p.badge().contains("thin"), "badge source+thin");
        throws_(() -> new MultiMatchProfile("X", " ", false,
            Arrays.asList(new MultiMatchProfile.MatchLine(90,1,1,1,1))), "source required");
        MultiMatchProfile noMin = new MultiMatchProfile("Y", "Wyscout CC BY", true,
            Arrays.asList(new MultiMatchProfile.MatchLine(0,0,0,0,0)));
        ok(Double.isNaN(noMin.xgPer90()), "no minutes NaN");
        ok(MultiMatchProfile.display(Double.NaN).equals("—"), "absent dash");
        ok(noMin.badge().contains("cached"), "cached labelled");

        List<Double> cohort = Arrays.asList(0.5,0.8,1.0,1.2,1.4,1.6,1.8,2.0);
        ok(near(MultiMatchProfile.percentile(2.0, cohort, true), 93.75), "top percentile");
        ok(near(MultiMatchProfile.percentile(0.5, cohort, true), 6.25), "bottom percentile");
        ok(near(MultiMatchProfile.percentile(0.5, cohort, false), 93.75), "ppda inverted");
        ok(Double.isNaN(MultiMatchProfile.percentile(1.0,
            Arrays.asList(1.0,2.0,3.0), true)), "small cohort NaN");
        ok(Double.isNaN(MultiMatchProfile.percentile(Double.NaN, cohort, true)), "absent NaN");

        PercentileRadar r = new PercentileRadar(Arrays.asList(
            new PercentileRadar.Axis("Press", 88),
            new PercentileRadar.Axis("Chance", 62),
            new PercentileRadar.Axis("Entry", Double.NaN),
            new PercentileRadar.Axis("Shot", 40)));
        ok(r.drawable() && r.presentCount() == 3, "drawable with gap");
        ok("Press".equals(r.strongest()), "strongest axis");
        ok(near(r.vertex(0)[1], -0.88) && near(r.vertex(0)[0], 0), "first axis up");
        ok(Double.isNaN(r.vertex(2)[0]), "absent vertex gap not zero");
        throws_(() -> new PercentileRadar.Axis("waytoolonglabel", 50), "label budget");
        throws_(() -> new PercentileRadar(Arrays.asList(
            new PercentileRadar.Axis("A", 1), new PercentileRadar.Axis("B", 2))), "min axes");
        ok(!new PercentileRadar(Arrays.asList(
            new PercentileRadar.Axis("A", Double.NaN),
            new PercentileRadar.Axis("B", Double.NaN),
            new PercentileRadar.Axis("C", 50))).drawable(), "not drawable thin");

        ThinTrackPlan plan = new ThinTrackPlan()
            .add(new ThinTrackPlan.Track("l8", 3, 10, true))
            .add(new ThinTrackPlan.Track("l1", 4, 10, true))
            .add(new ThinTrackPlan.Track("l5", 7, 12, false));
        ok(plan.totalGap() == 13, "gap build tracks only");
        ok(plan.tracks().get(0).badge().contains("unreviewed"), "no invented sign-off");
        ok(plan.tracks().get(2).action == ThinTrackPlan.Action.DEMOTE, "unevidenced demoted");
        throws_(() -> plan.add(new ThinTrackPlan.Seed("l5", "cue here", "DFB library")),
            "no seeds demoted");
        throws_(() -> new ThinTrackPlan.Seed("l8",
            "one two three four five six seven eight nine", "DFB"), "cue budget");
        throws_(() -> new ThinTrackPlan.Seed("l8", "short cue", " "), "seed source");
        plan.add(new ThinTrackPlan.Seed("l8", "Reflect before next session", "UEFA library"));
        ok(plan.seedCount("l8") == 1 && !plan.covered("l8"), "coverage honest");

        System.out.println("ProfilingTest " + passed + "/" + passed + " passed");
    }
}
