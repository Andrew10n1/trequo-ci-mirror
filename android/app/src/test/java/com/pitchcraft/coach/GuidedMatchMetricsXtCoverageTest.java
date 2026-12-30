package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * Guided xT coverage denominator (data lane, 29 Dec 2026): the guided
 * final-third/feedback xT line must state how many eligible actions per
 * team could actually be valued, why the rest could not, and whether the
 * two totals may be compared at all — EN and DE, fit available or
 * refused. Definitions mirror ExpectedThreat.isValued /
 * VaepXtCoverage; missing actions are counted, never imputed.
 */
public class GuidedMatchMetricsXtCoverageTest {

    // Behaviour assertions on rendered lines: the numbers and verdict
    // polarity must be present, exact prose is not pinned.
    private static java.util.List<Integer> ints(String line) {
        java.util.List<Integer> out = new ArrayList<>();
        java.util.regex.Matcher m =
                java.util.regex.Pattern.compile("\\d+").matcher(line);
        while (m.find()) out.add(Integer.parseInt(m.group()));
        return out;
    }

    private static boolean hasPair(java.util.List<Integer> ns, int a, int b) {
        for (int i = 0; i + 1 < ns.size(); i++) {
            if (ns.get(i) == a && ns.get(i + 1) == b) return true;
        }
        return false;
    }


    private static StatsBombStore.Event event(String type, String team) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.player = "P";
        e.period = 1;
        e.minute = 10;
        return e;
    }

    private static StatsBombStore.Event valuedPass(String team) {
        StatsBombStore.Event e = event("Pass", team);
        e.x = 60.0;
        e.y = 40.0;
        e.endX = 105.0;
        e.endY = 40.0;
        e.outcome = "";
        return e;
    }

    private static List<StatsBombStore.Event> partialMatch() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 7; i++) events.add(valuedPass("Home"));
        StatsBombStore.Event noLoc = valuedPass("Home");
        noLoc.x = null;
        noLoc.y = null;
        events.add(noLoc);
        StatsBombStore.Event noEnd = valuedPass("Home");
        noEnd.endX = null;
        noEnd.endY = null;
        events.add(noEnd);
        StatsBombStore.Event shotNoXg = event("Shot", "Home");
        shotNoXg.x = 105.0;
        shotNoXg.y = 40.0;
        events.add(shotNoXg);
        StatsBombStore.Event duel = event("Duel", "Home");
        duel.x = 60.0;
        duel.y = 40.0;
        events.add(duel); // not xT-eligible
        for (int i = 0; i < 4; i++) events.add(valuedPass("Away"));
        return events;
    }

    @Test
    public void denominatorCountsEveryMissingReason() {
        List<StatsBombStore.Event> events = partialMatch();
        GuidedMatchMetrics.XtCoverage home =
                GuidedMatchMetrics.xtCoverage(events, "Home");
        assertEquals(10, home.eligible);
        assertEquals(7, home.complete);
        assertEquals(1, home.noLocation);
        assertEquals(1, home.missingEnd);
        assertEquals(1, home.shotMissingXg);
        assertEquals(0.7, home.share(), 1e-9);
        assertFalse(GuidedMatchMetrics.xtComparable(home,
                GuidedMatchMetrics.xtCoverage(events, "Away")));
    }

    @Test
    public void incompletePassIsCompleteFromStartZoneAlone() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        StatsBombStore.Event incomplete = valuedPass("Home");
        incomplete.outcome = "Incomplete";
        incomplete.endX = null;
        incomplete.endY = null;
        events.add(incomplete);
        StatsBombStore.Event carryNoEnd = event("Carry", "Home");
        carryNoEnd.x = 60.0;
        carryNoEnd.y = 40.0;
        events.add(carryNoEnd);
        StatsBombStore.Event shotZeroXg = event("Shot", "Home");
        shotZeroXg.x = 105.0;
        shotZeroXg.y = 40.0;
        shotZeroXg.xg = 0.0; // provider 0 is unknown, not a valued shot
        events.add(shotZeroXg);
        GuidedMatchMetrics.XtCoverage home =
                GuidedMatchMetrics.xtCoverage(events, "Home");
        assertEquals(3, home.eligible);
        assertEquals(1, home.complete);
        assertEquals(1, home.missingEnd);
        assertEquals(1, home.shotMissingXg);
    }

    @Test
    public void comparableOnlyAtNinetyPercentAndFiftyEligible() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 54; i++) events.add(valuedPass("Home"));
        for (int i = 0; i < 6; i++) {
            StatsBombStore.Event noEnd = valuedPass("Home");
            noEnd.endX = null;
            noEnd.endY = null;
            events.add(noEnd);
        }
        for (int i = 0; i < 50; i++) events.add(valuedPass("Away"));
        // 54/60 = 90% and 50/50 on >=50 eligible each: comparable.
        assertTrue(GuidedMatchMetrics.xtComparable(
                GuidedMatchMetrics.xtCoverage(events, "Home"),
                GuidedMatchMetrics.xtCoverage(events, "Away")));
        String en = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", false, true);
        assertTrue(hasPair(ints(en), 54, 60));
        assertTrue(ints(en).contains(90));
        assertTrue(en.length() > 40);
        String de = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", true, true);
        assertTrue(hasPair(ints(de), 54, 60));
        assertTrue(ints(de).contains(90));
        assertFalse(de.equals(en));
        // Same 90% share on a thin denominator is not comparable.
        List<StatsBombStore.Event> thin = new ArrayList<>();
        for (int i = 0; i < 9; i++) thin.add(valuedPass("Home"));
        StatsBombStore.Event noEnd = valuedPass("Home");
        noEnd.endX = null;
        noEnd.endY = null;
        thin.add(noEnd);
        for (int i = 0; i < 50; i++) thin.add(valuedPass("Away"));
        assertFalse(GuidedMatchMetrics.xtComparable(
                GuidedMatchMetrics.xtCoverage(thin, "Home"),
                GuidedMatchMetrics.xtCoverage(thin, "Away")));
    }

    @Test
    public void partialLineStatesDenominatorVerdictAndNextCheckEnDe() {
        List<StatsBombStore.Event> events = partialMatch();
        String en = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", false, true);
        assertTrue(hasPair(ints(en), 7, 10));
        assertTrue(hasPair(ints(en), 4, 4));
        assertTrue(ints(en).contains(70));
        assertTrue(ints(en).contains(100));
        assertTrue(en.split("[.]").length >= 4);
        String de = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", true, true);
        assertTrue(hasPair(ints(de), 7, 10));
        assertTrue(ints(de).contains(70));
        assertTrue(de.split("[.]").length >= 4);
        assertFalse(de.equals(en));
    }

    @Test
    public void refusedFitWithholdsValuedCountEnDe() {
        StatsBombStore.Match data = new StatsBombStore.Match();
        data.id = 7;
        data.homeTeam = "Home";
        data.awayTeam = "Away";
        data.events.addAll(partialMatch());
        // One small match cannot fit the pooled grid: refusal + denominator,
        // data-complete labelled as such, nothing dressed up as valued.
        String en = GuidedMatchMetrics.xtLine(
                data, "Home", "Away", null, false);
        assertTrue(hasPair(ints(en), 7, 10));
        assertTrue(ints(en).contains(70));
        assertTrue(ints(en).contains(0));
        String de = GuidedMatchMetrics.xtLine(
                data, "Home", "Away", null, true);
        assertTrue(hasPair(ints(de), 7, 10));
        assertTrue(ints(de).contains(70));
        assertTrue(ints(de).contains(0));
        assertFalse(de.equals(en));
    }

    private static StatsBombStore.Event valuedShot(String team, double xg) {
        StatsBombStore.Event e = event("Shot", team);
        e.x = 105.0;
        e.y = 40.0;
        e.xg = xg;
        return e;
    }

    private static ExpectedThreat.Fit zeroGridFit() {
        // Synthetic arithmetic only: zero grid, so a shot values at its
        // provider xG and totals/scales below are exact by construction.
        return new ExpectedThreat.Fit(new double[ExpectedThreat.ZONES],
                2000, 100, true, "", 2);
    }

    private static List<StatsBombStore.Event> gapMatch(double awayShotXg) {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 54; i++) events.add(valuedShot("Home", 0.04));
        for (int i = 0; i < 6; i++) {
            StatsBombStore.Event noEnd = valuedPass("Home");
            noEnd.endX = null;
            noEnd.endY = null;
            events.add(noEnd);
        }
        for (int i = 0; i < 50; i++) events.add(valuedShot("Away", awayShotXg));
        return events;
    }

    @Test
    public void comparableGapInsideSensitivityScaleIsNotSeparableEnDe() {
        // Home 54/60 valued, total 2.16, sensitivity 6 x 0.04 = 0.24;
        // Away 50/50, total 2.00; gap 0.16 inside the combined 0.24.
        ExpectedThreat.Fit fit = zeroGridFit();
        List<StatsBombStore.Event> events = gapMatch(0.04);
        GuidedMatchMetrics.XtCoverage home =
                GuidedMatchMetrics.xtCoverage(fit, events, "Home");
        assertEquals(2.16, home.total, 1e-9);
        assertEquals(0.04, home.meanAbsValued, 1e-9);
        assertEquals(0.24, home.sensitivity(), 1e-9);
        assertTrue(GuidedMatchMetrics.xtComparable(home,
                GuidedMatchMetrics.xtCoverage(fit, events, "Away")));
        String en = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", false, fit);
        assertTrue(en, en.contains("90.0%"));
        assertTrue(en, en.contains("not honestly separable"));
        assertTrue(en, en.contains("not a confidence interval"));
        String de = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", true, fit);
        assertTrue(de, de.contains("90,0 %"));
        assertTrue(de, de.contains("nicht ehrlich trennbar"));
        assertFalse(de.equals(en));
    }

    @Test
    public void gapOutsideSensitivityScaleIsStillNotProofEnDe() {
        // Away total 0.50, gap 1.66 outside the 0.24 scale.
        ExpectedThreat.Fit fit = zeroGridFit();
        List<StatsBombStore.Event> events = gapMatch(0.01);
        String en = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", false, fit);
        assertTrue(en, en.contains("outside that scale"));
        assertTrue(en, en.contains("still not proof"));
        String de = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", true, fit);
        assertTrue(de, de.contains("außerhalb dieser Skala"));
        assertTrue(de, de.contains("kein Beweis"));
    }

    @Test
    public void unscalableGapAndOneDecimalPercentAreStatedEnDe() {
        // Legacy boolean surface has no valued magnitudes: the gap must
        // be labelled unscalable, never silently separable.
        List<StatsBombStore.Event> events = gapMatch(0.04);
        String en = GuidedMatchMetrics.xtCoverageLine(
                events, "Home", "Away", false, true);
        assertTrue(en, en.contains("cannot be scaled"));
        assertTrue(en, en.contains("not separable"));
        // 112/125 = 89.6% must not integer-round to 90% beside the
        // NOT-comparable verdict.
        List<StatsBombStore.Event> near = new ArrayList<>();
        for (int i = 0; i < 112; i++) near.add(valuedPass("Home"));
        for (int i = 0; i < 13; i++) {
            StatsBombStore.Event noEnd = valuedPass("Home");
            noEnd.endX = null;
            noEnd.endY = null;
            near.add(noEnd);
        }
        for (int i = 0; i < 50; i++) near.add(valuedPass("Away"));
        String nearEn = GuidedMatchMetrics.xtCoverageLine(
                near, "Home", "Away", false, true);
        assertTrue(nearEn, nearEn.contains("89.6%"));
        assertTrue(nearEn, nearEn.contains("NOT comparable"));
        String nearDe = GuidedMatchMetrics.xtCoverageLine(
                near, "Home", "Away", true, true);
        assertTrue(nearDe, nearDe.contains("89,6 %"));
    }
}
