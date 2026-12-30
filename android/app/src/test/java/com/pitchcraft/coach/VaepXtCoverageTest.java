package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * VAEP/xT partial-coverage audit (29 Dec 2026): denominators, missing
 * reasons, comparability gate and sensitivity scale, hand-computed on a
 * synthetic gradient grid (zone value = column x 0.01, so a pass from
 * x=60 to x=105 is worth exactly +0.04). Synthetic test data only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class VaepXtCoverageTest {

    private static ExpectedThreat.Fit gradientFit() {
        double[] values = new double[ExpectedThreat.ZONES];
        for (int z = 0; z < values.length; z++) {
            values[z] = (z % ExpectedThreat.COLS) * 0.01;
        }
        return new ExpectedThreat.Fit(values, 5000, 200, true, "", 2);
    }

    private static StatsBombStore.Event event(String type, String team,
                                              String player) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.player = player;
        e.period = 1;
        e.minute = 10;
        return e;
    }

    /** Located completed pass 60 -> 105: worth +0.04 on the gradient. */
    private static StatsBombStore.Event valuedPass(String team, String player) {
        StatsBombStore.Event e = event("Pass", team, player);
        e.x = 60.0;
        e.y = 40.0;
        e.endX = 105.0;
        e.endY = 40.0;
        e.outcome = "";
        return e;
    }

    private static StatsBombStore.Event missingEndPass(String team) {
        StatsBombStore.Event e = valuedPass(team, "P");
        e.endX = null;
        e.endY = null;
        return e;
    }

    @Test
    public void partialCoverageCountsEveryMissingReason() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 7; i++) events.add(valuedPass("Home", "P"));
        StatsBombStore.Event noLoc = valuedPass("Home", "P");
        noLoc.x = null;
        noLoc.y = null;
        events.add(noLoc);
        events.add(missingEndPass("Home"));
        StatsBombStore.Event shotNoXg = event("Shot", "Home", "P");
        shotNoXg.x = 105.0;
        shotNoXg.y = 40.0;
        events.add(shotNoXg);
        StatsBombStore.Event duel = event("Duel", "Home", "P");
        duel.x = 60.0;
        duel.y = 40.0;
        events.add(duel); // not an xT-eligible action
        for (int i = 0; i < 4; i++) events.add(valuedPass("Away", "Q"));

        VaepXtCoverage.XtCoverage home = VaepXtCoverage.xtCoverage(
                gradientFit(), events, "Home");
        assertEquals(10, home.eligible);
        assertEquals(7, home.valued);
        assertEquals(1, home.noLocation);
        assertEquals(1, home.missingEnd);
        assertEquals(1, home.shotMissingXg);
        assertEquals(0.7, home.coverage(), 1e-9);
        assertEquals(0.28, home.total, 1e-9);
        assertEquals(0.04, home.meanAbsValued, 1e-9);
        // 3 missing x mean |valued| 0.04: sensitivity, not an interval.
        assertEquals(0.12, home.sensitivity(), 1e-9);
        assertFalse(VaepXtCoverage.comparable(home,
                VaepXtCoverage.xtCoverage(gradientFit(), events, "Away")));

        // VAEP conversion: 15 supplied, none excluded, only the
        // no-location pass skipped; the duel converts as defensive.
        VaepXtCoverage.VaepCoverage vaep = VaepXtCoverage.vaepCoverage(events);
        assertEquals(15, vaep.supplied);
        assertEquals(15, vaep.eligible);
        assertEquals(14, vaep.converted);
        assertEquals(1, vaep.skippedNoLocation);
        assertEquals(0, vaep.skippedUnknown);

        // Behaviour, not copy pins: denominators in the reading are the
        // measured fields, EN/DE are distinct renderings of the same
        // structure, and the comparability verdict follows comparable().
        String en = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", false);
        String de = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", true);
        String valuedFraction = home.valued + "/" + home.eligible;
        String conversionFraction = vaep.converted + "/" + vaep.eligible;
        assertTrue(en.indexOf(valuedFraction) >= 0);
        assertTrue(de.indexOf(valuedFraction) >= 0);
        assertTrue(en.indexOf(conversionFraction) >= 0);
        assertTrue(de.indexOf(conversionFraction) >= 0);
        assertFalse(en.equals(de));
        // Both renderings name both teams (measured: sentence counts
        // legitimately differ EN 7 vs DE 8, so no count equality).
        assertTrue(en.indexOf(home.team) >= 0 && de.indexOf(home.team) >= 0);
        assertFalse(VaepXtCoverage.comparable(home,
                VaepXtCoverage.xtCoverage(gradientFit(), events, "Away")));
    }

    @Test
    public void invalidShotXgIsMissingNotValuedAtClampedOne() {
        // xG 1.5 / NaN shots: counted shotMissingXg, never valued, and
        // the xT total carries only the valued pass (+0.04 gradient).
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(valuedPass("Home", "P"));
        for (double bad : new double[]{1.5, Double.NaN, -0.2}) {
            StatsBombStore.Event shot = event("Shot", "Home", "P");
            shot.x = 105.0;
            shot.y = 40.0;
            shot.xg = bad;
            events.add(shot);
            assertFalse(ExpectedThreat.isValued(gradientFit(), shot));
        }
        VaepXtCoverage.XtCoverage home = VaepXtCoverage.xtCoverage(
                gradientFit(), events, "Home");
        assertEquals(4, home.eligible);
        assertEquals(1, home.valued);
        assertEquals(3, home.shotMissingXg);
        assertEquals(0.04, home.total, 1e-9);
        String en = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", false);
        String de = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", true);
        assertTrue(en.contains("shots without usable provider xG"));
        assertTrue(de.contains("ohne verwertbares Anbieter-xG"));
    }

    @Test
    public void comparableOnlyAtNinetyPercentAndFiftyEligible() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 54; i++) events.add(valuedPass("Home", "P"));
        for (int i = 0; i < 6; i++) events.add(missingEndPass("Home"));
        for (int i = 0; i < 50; i++) events.add(valuedPass("Away", "Q"));
        VaepXtCoverage.XtCoverage home = VaepXtCoverage.xtCoverage(
                gradientFit(), events, "Home");
        VaepXtCoverage.XtCoverage away = VaepXtCoverage.xtCoverage(
                gradientFit(), events, "Away");
        assertEquals(0.9, home.coverage(), 1e-9);
        assertTrue(VaepXtCoverage.comparable(home, away));
        String en = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", false);
        String de = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", true);
        String homeFraction = home.valued + "/" + home.eligible;
        String awayFraction = away.valued + "/" + away.eligible;
        assertTrue(en.indexOf(homeFraction) >= 0);
        assertTrue(de.indexOf(homeFraction) >= 0);
        assertTrue(en.indexOf(awayFraction) >= 0);
        assertTrue(de.indexOf(awayFraction) >= 0);
        assertFalse(en.equals(de));

        // Same coverage, thin denominator: not comparable.
        List<StatsBombStore.Event> thin = new ArrayList<>();
        for (int i = 0; i < 9; i++) thin.add(valuedPass("Home", "P"));
        thin.add(missingEndPass("Home"));
        for (int i = 0; i < 10; i++) thin.add(valuedPass("Away", "Q"));
        assertFalse(VaepXtCoverage.comparable(
                VaepXtCoverage.xtCoverage(gradientFit(), thin, "Home"),
                VaepXtCoverage.xtCoverage(gradientFit(), thin, "Away")));
    }

    @Test
    public void comparableCoverageStillNotSeparableInsideSensitivity() {
        // Home 54/60 valued (90%, total 2.16, sensitivity 6x0.04=0.24),
        // Away 50/50 (total 2.00): coverage-comparable, but the 0.16
        // gap is inside the combined 0.24 missing-action scale.
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 54; i++) events.add(valuedPass("Home", "P"));
        for (int i = 0; i < 6; i++) events.add(missingEndPass("Home"));
        for (int i = 0; i < 50; i++) events.add(valuedPass("Away", "Q"));
        VaepXtCoverage.XtCoverage home = VaepXtCoverage.xtCoverage(
                gradientFit(), events, "Home");
        VaepXtCoverage.XtCoverage away = VaepXtCoverage.xtCoverage(
                gradientFit(), events, "Away");
        assertTrue(VaepXtCoverage.comparable(home, away));
        assertEquals(0.16, Math.abs(home.total - away.total), 1e-9);
        String en = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", false);
        assertTrue(en, en.contains("Gap check:"));
        assertTrue(en, en.contains("not honestly separable"));
        assertTrue(en, en.contains("90.0%"));
        String de = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", true);
        assertTrue(de, de.contains("Lückenprüfung:"));
        assertTrue(de, de.contains("nicht ehrlich"));
        assertTrue(de, de.contains("90,0 %"));
    }

    @Test
    public void unfittedBreakdownSumsAndThinVaepClaimsNoStrength() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        for (int i = 0; i < 9; i++) events.add(valuedPass("Home", "P"));
        events.add(missingEndPass("Home"));
        ExpectedThreat.Fit unfit = new ExpectedThreat.Fit(
                new double[ExpectedThreat.ZONES], 0, 0, false,
                "xT not fitted", 0);
        VaepXtCoverage.XtCoverage home =
                VaepXtCoverage.xtCoverage(unfit, events, "Home");
        assertEquals(10, home.eligible);
        assertEquals(0, home.valued);
        assertEquals(9, home.unvaluedNoFit);
        assertEquals(home.eligible - home.valued,
                home.noLocation + home.missingEnd + home.shotMissingXg
                        + home.unvaluedNoFit);
        // 10/10 VAEP conversion is 100% of a thin denominator: the
        // reading must not call that strong coverage.
        String en = VaepXtCoverage.reading(unfit, events,
                "Home", "Away", false);
        assertTrue(en, en.contains("complete but unvalued (no grid)"));
        assertTrue(en, en.contains("VAEP denominator is thin"));
        assertFalse(en, en.contains("VAEP coverage is strong"));
        String de = VaepXtCoverage.reading(unfit, events,
                "Home", "Away", true);
        assertTrue(de, de.contains("ohne Raster unbewertet"));
        assertTrue(de, de.contains("VAEP-Nenner ist dünn"));
        assertFalse(de, de.contains("VAEP-Abdeckung ist stark"));
    }

    @Test
    public void shotWithoutXgIsUnknownNotZeroAndPlayersSumToTeam() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(valuedPass("Home", "Named"));
        events.add(valuedPass("Home", ""));
        StatsBombStore.Event shotNoXg = event("Shot", "Home", "Named");
        shotNoXg.x = 105.0;
        shotNoXg.y = 40.0;
        events.add(shotNoXg);
        events.add(missingEndPass("Home"));

        ExpectedThreat.Fit fit = gradientFit();
        assertFalse(ExpectedThreat.isValued(fit, shotNoXg));
        // Previously 0 - V(zone) = -0.10: a fake penalty for missing xG.
        assertEquals(0.0, ExpectedThreat.valueOf(fit, shotNoXg), 0.0);
        assertEquals(0.08, ExpectedThreat.teamXt(fit, events, "Home"), 1e-9);
        List<ExpectedThreat.PlayerXt> players =
                ExpectedThreat.playerXt(fit, events, "Home");
        double sum = 0.0;
        int actions = 0;
        for (ExpectedThreat.PlayerXt p : players) {
            sum += p.xt;
            actions += p.actions;
        }
        assertEquals(0.08, sum, 1e-9);
        assertEquals(2, actions); // valued actions only
    }

    @Test
    public void unfittedGridWithholdsAndCannotScaleSensitivity() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(valuedPass("Home", "P"));
        events.add(valuedPass("Away", "Q"));
        ExpectedThreat.Fit unfit = new ExpectedThreat.Fit(
                new double[ExpectedThreat.ZONES], 0, 0, false,
                "xT not fitted", 0);
        VaepXtCoverage.XtCoverage home =
                VaepXtCoverage.xtCoverage(unfit, events, "Home");
        assertEquals(1, home.eligible);
        assertEquals(0, home.valued);
        assertTrue(Double.isNaN(home.sensitivity()));
        String en = VaepXtCoverage.reading(unfit, events, "Home", "Away", false);
        String de = VaepXtCoverage.reading(unfit, events, "Home", "Away", true);
        // Withheld state renders in both languages, distinct, and states
        // the measured valued fraction rather than a scaled sensitivity.
        assertFalse(en.equals(de));
        assertTrue(en.indexOf(home.valued + "/" + home.eligible) >= 0);
        assertTrue(de.indexOf(home.valued + "/" + home.eligible) >= 0);
    }

    @Test
    public void vaepPartialAndWithheldVerdictsAreStated() {
        // 7 converted + 3 unknown-type = 70% conversion: partial.
        List<StatsBombStore.Event> partial = new ArrayList<>();
        for (int i = 0; i < 7; i++) partial.add(valuedPass("Home", "P"));
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Event unknown = event("Ball Touch", "Home", "P");
            unknown.x = 60.0;
            unknown.y = 40.0;
            partial.add(unknown);
        }
        VaepXtCoverage.VaepCoverage v = VaepXtCoverage.vaepCoverage(partial);
        assertEquals(10, v.eligible);
        assertEquals(7, v.converted);
        assertEquals(3, v.skippedUnknown);
        String en = VaepXtCoverage.reading(gradientFit(), partial,
                "Home", "Away", false);
        String de = VaepXtCoverage.reading(gradientFit(), partial,
                "Home", "Away", true);
        assertTrue(en.indexOf(v.converted + "/" + v.eligible) >= 0);
        assertTrue(de.indexOf(v.converted + "/" + v.eligible) >= 0);
        assertFalse(en.equals(de));

        // 1 converted + 3 unknown = 25%: below the model floor.
        List<StatsBombStore.Event> thin = new ArrayList<>();
        thin.add(valuedPass("Home", "P"));
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Event unknown = event("Ball Touch", "Home", "P");
            unknown.x = 60.0;
            unknown.y = 40.0;
            thin.add(unknown);
        }
        VaepXtCoverage.VaepCoverage thinCoverage =
                VaepXtCoverage.vaepCoverage(thin);
        assertEquals(4, thinCoverage.eligible);
        assertEquals(1, thinCoverage.converted);
        String thinEn = VaepXtCoverage.reading(gradientFit(), thin,
                "Home", "Away", false);
        String thinDe = VaepXtCoverage.reading(gradientFit(), thin,
                "Home", "Away", true);
        String thinFraction = thinCoverage.converted + "/"
                + thinCoverage.eligible;
        assertTrue(thinEn.indexOf(thinFraction) >= 0);
        assertTrue(thinDe.indexOf(thinFraction) >= 0);
        assertFalse(thinEn.equals(thinDe));
    }

    @Test
    public void offPitchLocationsCountedInvalidNeverClamped() {
        List<StatsBombStore.Event> events = new ArrayList<>();
        events.add(valuedPass("Home", "P"));
        StatsBombStore.Event badStart = valuedPass("Home", "P");
        badStart.x = 200.0;
        badStart.y = -10.0;
        events.add(badStart);
        StatsBombStore.Event badEnd = valuedPass("Home", "P");
        badEnd.endX = 130.0;
        events.add(badEnd);
        StatsBombStore.Event badShot = event("Shot", "Home", "P");
        badShot.x = -5.0;
        badShot.y = 40.0;
        badShot.xg = 0.5;
        events.add(badShot);
        VaepXtCoverage.XtCoverage home = VaepXtCoverage.xtCoverage(
                gradientFit(), events, "Home");
        assertEquals(4, home.eligible);
        assertEquals(1, home.valued);
        assertEquals(3, home.invalidLocation);
        assertEquals(0, home.noLocation);
        assertEquals(0.04, home.total, 1e-9);
        VaepXtCoverage.VaepCoverage vaep =
                VaepXtCoverage.vaepCoverage(events);
        assertEquals(1, vaep.converted);
        assertEquals(3, vaep.skippedInvalidLocation);
        String en = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", false);
        String de = VaepXtCoverage.reading(gradientFit(), events,
                "Home", "Away", true);
        assertTrue(en.contains("3 invalidly located (never clamped)"));
        assertTrue(de.contains("3 ung\u00fcltig verortet (nie geklemmt)"));
    }

}
