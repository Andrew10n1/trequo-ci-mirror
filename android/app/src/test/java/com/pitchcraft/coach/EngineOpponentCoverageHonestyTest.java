package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/**
 * Opponent-profile coverage residual (2026-12-26): trimmed-sample
 * matches were averaged into every opponent metric, and the xG
 * metrics averaged matches with only partial provider-xG coverage.
 * Behaviour assertions only (counts, values, line shapes), no
 * exact-string pins.
 */
public class EngineOpponentCoverageHonestyTest {

    private static StatsBombStore.Event event(String type, String team) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.period = 1;
        e.type = type;
        e.team = team;
        e.player = team + " One";
        e.minute = 10;
        return e;
    }

    /** Full-size file: neutral filler past the full-match event floor. */
    private static StatsBombStore.Match fullMatch() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "Alpha";
        m.awayTeam = "Beta";
        for (int i = 0; i < MatchEngine.MIN_EVENTS_FULL; i++) {
            StatsBombStore.Event filler = event("Ball Receipt*", "Alpha");
            filler.x = 10.0;
            m.events.add(filler);
        }
        return m;
    }

    private static void shot(StatsBombStore.Match m, Double xg, int minute, int second) {
        StatsBombStore.Event e = event("Shot", "Beta");
        e.xg = xg;
        e.minute = minute;
        e.second = second;
        m.events.add(e);
    }

    private static CoachingEngine.OpponentProfile profileOf(
            List<StatsBombStore.Match> matches) {
        EngineSurfaceModel.Inputs in = new EngineSurfaceModel.Inputs();
        in.matches.addAll(matches);
        return EngineSurfaceModel.opponentProfile(in, matches.get(0));
    }

    @Test
    public void trimmedSamplesContributeToNoMetricAndAreNamed() {
        java.util.List<StatsBombStore.Match> matches = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Match full = fullMatch();
            shot(full, 0.50, 10, 0);
            shot(full, 0.10, 20, 0);
            matches.add(full);
        }
        StatsBombStore.Match sample = fullMatch();
        sample.sample = true;
        for (int i = 0; i < 5; i++) shot(sample, 0.90, 10 + i, 0);
        matches.add(sample);
        StatsBombStore.Match truncated = fullMatch();
        truncated.truncated = true;
        for (int i = 0; i < 5; i++) shot(truncated, 0.90, 10 + i, 0);
        matches.add(truncated);
        StatsBombStore.Match tiny = new StatsBombStore.Match();
        tiny.homeTeam = "Alpha";
        tiny.awayTeam = "Beta";
        for (int i = 0; i < 5; i++) shot(tiny, 0.90, 10 + i, 0);
        matches.add(tiny);

        CoachingEngine.OpponentProfile o = profileOf(matches);
        // Only the three full matches are evidence; the extreme trimmed
        // shots move no average.
        assertEquals(3, o.matches);
        assertEquals(3, o.trimmedExcluded);
        assertEquals(3, o.bigChancesMatches);
        assertEquals(1.0, o.bigChancesPerMatch, 1e-9);
        assertEquals(3, o.xgPerShotMatches);
        assertEquals(0.30, o.xgPerShot, 1e-9);
        // Plan point + excluded-trimmed line + honesty line, both
        // languages; without the exclusion the plan is one line shorter.
        assertEquals(3, CoachingEngine.oppositionPlan(o, false).size());
        assertEquals(3, CoachingEngine.oppositionPlan(o, true).size());
        o.trimmedExcluded = 0;
        assertEquals(2, CoachingEngine.oppositionPlan(o, false).size());
    }

    @Test
    public void partialXgCoverageExcludesEveryXgMetric() {
        java.util.List<StatsBombStore.Match> matches = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Match m = fullMatch();
            StatsBombStore.Event delivery = event("Pass", "Beta");
            delivery.passType = "Corner";
            delivery.x = 70.0;
            delivery.minute = 5;
            m.events.add(delivery);
            shot(m, 0.40, 5, 5);
            shot(m, null, 20, 0); // unknown xG: coverage is partial
            matches.add(m);
        }
        CoachingEngine.OpponentProfile o = profileOf(matches);
        assertEquals(3, o.matches);
        assertEquals(0, o.setPieceMatches);
        assertEquals(0, o.xgPerShotMatches);
        assertEquals(0, o.bigChancesMatches);
        assertTrue(Double.isNaN(o.setPieceXgShare));
        assertTrue(Double.isNaN(o.xgPerShot));
        assertTrue(Double.isNaN(o.bigChancesPerMatch));
        // No readable metric is its own read (missing coverage + next
        // step), never the quiet-profile fallback.
        CoachingEngine.OpponentProfile quiet = new CoachingEngine.OpponentProfile();
        quiet.name = "Beta";
        quiet.matches = 3;
        quiet.xgPerShot = 0.10;
        quiet.xgPerShotMatches = 3;
        assertEquals(2, CoachingEngine.oppositionPlan(o, false).size());
        assertEquals(2, CoachingEngine.oppositionPlan(o, true).size());
        assertNotEquals(CoachingEngine.oppositionPlan(quiet, false).get(0),
                CoachingEngine.oppositionPlan(o, false).get(0));
        assertNotEquals(CoachingEngine.oppositionPlan(quiet, true).get(0),
                CoachingEngine.oppositionPlan(o, true).get(0));
    }

    @Test
    public void setPieceShareNeedsRecordedDeliveries() {
        java.util.List<StatsBombStore.Match> noDeliveries = new java.util.ArrayList<>();
        java.util.List<StatsBombStore.Match> withDeliveries = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Match bare = fullMatch();
            shot(bare, 0.40, 5, 5);
            shot(bare, 0.10, 20, 0);
            noDeliveries.add(bare);
            StatsBombStore.Match recorded = fullMatch();
            StatsBombStore.Event delivery = event("Pass", "Beta");
            delivery.passType = "Corner";
            delivery.x = 70.0;
            delivery.minute = 5;
            recorded.events.add(delivery);
            shot(recorded, 0.40, 5, 5);
            shot(recorded, 0.10, 20, 0);
            withDeliveries.add(recorded);
        }
        CoachingEngine.OpponentProfile bare = profileOf(noDeliveries);
        // A share of 0 here would be indistinguishable from a file that
        // never recorded delivery pass types, so it stays unreadable
        // while xG/shot (full coverage) still reads.
        assertTrue(Double.isNaN(bare.setPieceXgShare));
        assertEquals(0, bare.setPieceMatches);
        assertEquals(3, bare.xgPerShotMatches);
        CoachingEngine.OpponentProfile recorded = profileOf(withDeliveries);
        assertEquals(3, recorded.setPieceMatches);
        assertEquals(0.80, recorded.setPieceXgShare, 1e-9);
    }

    @Test
    public void tiltAndPpdaNeedTheirDenominatorFloors() {
        java.util.List<StatsBombStore.Match> thin = new java.util.ArrayList<>();
        java.util.List<StatsBombStore.Match> readable = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Match t = fullMatch();
            shot(t, 0.10, 10, 0);
            for (int j = 0; j < 9; j++) {
                StatsBombStore.Event pass = event("Pass", "Beta");
                pass.x = 85.0;
                t.events.add(pass);
            }
            StatsBombStore.Event alphaPass = event("Pass", "Alpha");
            alphaPass.x = 85.0;
            t.events.add(alphaPass);
            for (int j = 0; j < 14; j++) {
                StatsBombStore.Event duel = event("Duel", "Beta");
                duel.x = 60.0;
                t.events.add(duel);
            }
            for (int j = 0; j < 90; j++) {
                StatsBombStore.Event pass = event("Pass", "Alpha");
                pass.x = 50.0;
                t.events.add(pass);
            }
            thin.add(t);

            StatsBombStore.Match r = fullMatch();
            shot(r, 0.10, 10, 0);
            for (int j = 0; j < 15; j++) {
                StatsBombStore.Event pass = event("Pass", "Beta");
                pass.x = 85.0;
                r.events.add(pass);
            }
            for (int j = 0; j < 5; j++) {
                StatsBombStore.Event pass = event("Pass", "Alpha");
                pass.x = 85.0;
                r.events.add(pass);
            }
            for (int j = 0; j < 15; j++) {
                StatsBombStore.Event duel = event("Duel", "Beta");
                duel.x = 60.0;
                r.events.add(duel);
            }
            for (int j = 0; j < 90; j++) {
                StatsBombStore.Event pass = event("Pass", "Alpha");
                pass.x = 50.0;
                r.events.add(pass);
            }
            readable.add(r);
        }
        CoachingEngine.OpponentProfile thinProfile = profileOf(thin);
        assertTrue(Double.isNaN(thinProfile.fieldTilt));
        assertEquals(0, thinProfile.fieldTiltMatches);
        assertTrue(Double.isNaN(thinProfile.ppda));
        assertEquals(0, thinProfile.ppdaMatches);
        CoachingEngine.OpponentProfile readableProfile = profileOf(readable);
        assertEquals(3, readableProfile.fieldTiltMatches);
        assertEquals(0.75, readableProfile.fieldTilt, 1e-9);
        assertEquals(3, readableProfile.ppdaMatches);
        assertEquals(6.0, readableProfile.ppda, 1e-9);
    }

    @Test
    public void refusalNamesExcludedTrimmedSamples() {
        CoachingEngine.OpponentProfile o = new CoachingEngine.OpponentProfile();
        o.name = "Beta";
        o.matches = 1;
        o.trimmedExcluded = 4;
        assertEquals(2, CoachingEngine.oppositionPlan(o, false).size());
        assertEquals(2, CoachingEngine.oppositionPlan(o, true).size());
        o.trimmedExcluded = 0;
        assertEquals(1, CoachingEngine.oppositionPlan(o, false).size());
    }

    @Test
    public void exactZerosUnderFullCoverageAreMeasuredNotMissing() {
        java.util.List<StatsBombStore.Match> matches = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Match m = fullMatch();
            // Alpha alone reaches the final third: tilt denominator floor
            // met with none of it Beta's, so Beta tilt is a measured 0.
            for (int j = 0; j < 20; j++) {
                StatsBombStore.Event pass = event("Pass", "Alpha");
                pass.x = 85.0;
                m.events.add(pass);
            }
            // Deliveries recorded, Beta's only shot is regular play with
            // provider xG: set-piece share is a measured 0 of a positive
            // total, xG/shot reads normally.
            StatsBombStore.Event delivery = event("Pass", "Beta");
            delivery.passType = "Corner";
            delivery.x = 70.0;
            delivery.minute = 5;
            m.events.add(delivery);
            shot(m, 0.40, 10, 0);
            matches.add(m);
        }
        CoachingEngine.OpponentProfile o = profileOf(matches);
        assertEquals(3, o.fieldTiltMatches);
        assertEquals(0.0, o.fieldTilt, 1e-9);
        assertEquals(3, o.setPieceMatches);
        assertEquals(0.0, o.setPieceXgShare, 1e-9);
        assertEquals(3, o.xgPerShotMatches);
        assertEquals(0.40, o.xgPerShot, 1e-9);

        // Every shot carries provider xG 0: xG/shot is a measured 0,
        // while set-piece share (0 of a 0 total) stays unreadable.
        java.util.List<StatsBombStore.Match> zeroXg = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            StatsBombStore.Match m = fullMatch();
            StatsBombStore.Event delivery = event("Pass", "Beta");
            delivery.passType = "Corner";
            delivery.x = 70.0;
            delivery.minute = 5;
            m.events.add(delivery);
            shot(m, 0.0, 10, 0);
            shot(m, 0.0, 20, 0);
            zeroXg.add(m);
        }
        CoachingEngine.OpponentProfile z = profileOf(zeroXg);
        assertEquals(3, z.xgPerShotMatches);
        assertEquals(0.0, z.xgPerShot, 1e-9);
        assertEquals(3, z.bigChancesMatches);
        assertEquals(0.0, z.bigChancesPerMatch, 1e-9);
        assertEquals(0, z.setPieceMatches);
        assertTrue(Double.isNaN(z.setPieceXgShare));
    }
}
