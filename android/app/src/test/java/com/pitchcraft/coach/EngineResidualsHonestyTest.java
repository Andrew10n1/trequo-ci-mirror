package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;

/**
 * 23:12 residuals (2026-12-25): bigChancesPerMatch was declared but
 * never populated or read, and drill selection scored objective /
 * numbers / minutes with no age-band input despite the class doc
 * claiming age. Behaviour assertions only, no exact-string pins.
 */
public class EngineResidualsHonestyTest {

    private static CoachingEngine.OpponentProfile profile() {
        CoachingEngine.OpponentProfile o = new CoachingEngine.OpponentProfile();
        o.name = "Rivals";
        o.matches = 8;
        return o;
    }

    @Test
    public void bigChancesPlanOnlyWhenReadableAndAboveThreshold() {
        CoachingEngine.OpponentProfile readable = profile();
        readable.bigChancesPerMatch = 2.5;
        readable.bigChancesMatches = 6;
        CoachingEngine.OpponentProfile thin = profile();
        thin.bigChancesPerMatch = 2.5;
        thin.bigChancesMatches = 2;
        CoachingEngine.OpponentProfile quiet = profile();
        quiet.bigChancesPerMatch = 1.0;
        quiet.bigChancesMatches = 6;
        List<String> readablePlan = CoachingEngine.oppositionPlan(readable, false);
        List<String> thinPlan = CoachingEngine.oppositionPlan(thin, false);
        List<String> quietPlan = CoachingEngine.oppositionPlan(quiet, false);
        // Plan point + honesty line; withheld line + honesty line;
        // fallback + honesty line. All two lines, all different reads.
        assertEquals(2, readablePlan.size());
        assertEquals(2, thinPlan.size());
        assertEquals(2, quietPlan.size());
        assertNotEquals(readablePlan.get(0), thinPlan.get(0));
        assertNotEquals(quietPlan.get(0), thinPlan.get(0));
        assertNotEquals(readablePlan.get(0), quietPlan.get(0));
        assertEquals(2, CoachingEngine.oppositionPlan(readable, true).size());
        assertEquals(2, CoachingEngine.oppositionPlan(thin, true).size());
        // Out-of-range values are ignored, never printed as a plan point.
        CoachingEngine.OpponentProfile nonsense = profile();
        nonsense.bigChancesPerMatch = 99.0;
        nonsense.bigChancesMatches = 6;
        assertEquals(quietPlan.get(0),
                CoachingEngine.oppositionPlan(nonsense, false).get(0));
    }

    private static StatsBombStore.Match match(Double... betaShotXg) {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "Alpha";
        m.awayTeam = "Beta";
        // Full-size file: opponent aggregation excludes trimmed
        // samples, so pad past the full-match event floor with
        // neutral filler (assertions below unchanged).
        for (int i = 0; i < MatchEngine.MIN_EVENTS_FULL; i++) {
            StatsBombStore.Event filler = new StatsBombStore.Event();
            filler.period = 1;
            filler.type = "Ball Receipt*";
            filler.team = "Alpha";
            filler.x = 10.0;
            m.events.add(filler);
        }
        int minute = 10;
        for (Double xg : betaShotXg) {
            StatsBombStore.Event e = new StatsBombStore.Event();
            e.period = 1;
            e.type = "Shot";
            e.team = "Beta";
            e.player = "B One";
            e.xg = xg;
            e.minute = minute;
            minute += 10;
            m.events.add(e);
        }
        return m;
    }

    @Test
    public void bigChancesAggregatedOnlyOverFullXgCoverage() {
        EngineSurfaceModel.Inputs in = new EngineSurfaceModel.Inputs();
        in.matches.add(match(0.50, 0.40, 0.10)); // 2 big chances, full coverage
        in.matches.add(match(0.50, 0.10));       // 1 big chance, full coverage
        in.matches.add(match(0.50, null));       // partial coverage: excluded
        in.matches.add(match((Double) null));    // no provider xG: excluded
        CoachingEngine.OpponentProfile o =
                EngineSurfaceModel.opponentProfile(in, in.matches.get(0));
        assertEquals(4, o.matches);
        assertEquals(2, o.bigChancesMatches);
        assertEquals(1.5, o.bigChancesPerMatch, 1e-9);
    }

    private static Set<String> pickIds(List<TrainingEngine.DrillPick> picks) {
        Set<String> ids = new HashSet<>();
        for (TrainingEngine.DrillPick p : picks) ids.add(p.drill.id);
        return ids;
    }

    @Test
    public void drillSelectionExcludesOlderAgeTagsWhenBandSet() {
        List<TrainingEngine.DrillPick> young =
                TrainingEngine.selectDrills(null, 14, 20, 50, "u9");
        List<TrainingEngine.DrillPick> adult =
                TrainingEngine.selectDrills(null, 14, 20, 50, "adult");
        assertTrue(!young.isEmpty());
        assertTrue(young.size() < adult.size());
        int youngIndex = DrillLinkData.AGE_BANDS.indexOf("u9");
        for (TrainingEngine.DrillPick p : young) {
            DrillLinkData.DrillLink link = DrillLinkData.entry(p.drill.id);
            assertTrue(link != null
                    && DrillLinkData.AGE_BANDS.indexOf(link.ageFrom) <= youngIndex);
            assertEquals(p.reasonsEn.size(), p.reasonsDe.size());
        }
        // Every adult pick is also reachable at the oldest band, and a
        // mid band sits between the two in reach.
        List<TrainingEngine.DrillPick> mid =
                TrainingEngine.selectDrills(null, 14, 20, 50, "u12");
        assertTrue(young.size() <= mid.size() && mid.size() <= adult.size());
        assertTrue(pickIds(adult).containsAll(pickIds(young)));
    }

    @Test
    public void unsetOrUnknownAgeBandClaimsNoAgeFit() {
        List<TrainingEngine.DrillPick> unset =
                TrainingEngine.selectDrills(null, 14, 20, 50);
        List<TrainingEngine.DrillPick> unknown =
                TrainingEngine.selectDrills(null, 14, 20, 50, "u99");
        assertEquals(pickIds(unset), pickIds(unknown));
        // Same reach as the oldest band, but the reason differs: no
        // age fit is claimed when no band was set.
        List<TrainingEngine.DrillPick> adult =
                TrainingEngine.selectDrills(null, 14, 20, 50, "adult");
        assertEquals(pickIds(adult), pickIds(unset));
        assertNotEquals(adult.get(0).line(false), unset.get(0).line(false));
        assertNotEquals(adult.get(0).line(true), unset.get(0).line(true));
    }

    @Test
    public void trainingSectionDefaultsToPlannerBandAndNamesItWhenEmpty() {
        assertEquals(SignatureLoop.DEFAULT_BAND,
                new EngineSurfaceModel.Inputs().drillAgeBand);
        List<String> emptyLines = new ArrayList<>();
        for (String band : new String[]{"u9", "adult"}) {
            EngineSurfaceModel.Inputs in = new EngineSurfaceModel.Inputs();
            in.playersAvailable = 2; // below every drill's numbers
            in.drillAgeBand = band;
            EngineSurfaceModel.Section training =
                    EngineSurfaceModel.build(in).get(4); // synthesis first, training fifth
            assertTrue(!training.lines(false).isEmpty());
            assertTrue(!training.lines(true).isEmpty());
            emptyLines.add(String.join("\n", training.lines(false)));
        }
        // The no-drill line names the band, so it changes with the band:
        // a next step, not a dead end.
        assertNotEquals(emptyLines.get(0), emptyLines.get(1));
    }
}
