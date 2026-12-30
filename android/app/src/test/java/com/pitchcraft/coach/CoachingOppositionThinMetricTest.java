package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/**
 * Per-metric evidence gate (2026-12-25): an opposition-plan metric readable
 * in only 1-2 of the profile's matches must be withheld, not fire a
 * tactical instruction on the profile's larger n. Behaviour assertions
 * (line counts and plan equality), no exact-string pins.
 */
public class CoachingOppositionThinMetricTest {

    private static CoachingEngine.OpponentProfile profile() {
        CoachingEngine.OpponentProfile o = new CoachingEngine.OpponentProfile();
        o.name = "Rivals";
        o.matches = 8;
        return o;
    }

    @Test
    public void thinPpdaIsWithheldNotPlannedOn() {
        CoachingEngine.OpponentProfile thin = profile();
        thin.ppda = 7.0;          // would cross the press-hard threshold
        thin.ppdaMatches = 1;     // but readable in one match only
        CoachingEngine.OpponentProfile readable = profile();
        readable.ppda = 7.0;
        readable.ppdaMatches = 6;
        List<String> thinPlan = CoachingEngine.oppositionPlan(thin, false);
        List<String> readablePlan = CoachingEngine.oppositionPlan(readable, false);
        // Withheld line + honesty line; never the readable plan's first line,
        // and never the "no threshold crossed" fallback (that would be 2 lines
        // too, but identical in shape to a genuinely quiet profile).
        assertEquals(2, thinPlan.size());
        assertNotEquals(readablePlan.get(0), thinPlan.get(0));
        CoachingEngine.OpponentProfile quiet = profile();
        quiet.ppda = 11.0;
        quiet.ppdaMatches = 6;
        assertNotEquals(CoachingEngine.oppositionPlan(quiet, false).get(0),
                thinPlan.get(0));
    }

    @Test
    public void thinMetricsWithheldInGermanToo() {
        CoachingEngine.OpponentProfile o = profile();
        o.fieldTilt = 0.70;
        o.fieldTiltMatches = 2;
        o.setPieceXgShare = 0.45;
        o.setPieceMatches = 1;
        o.xgPerShot = 0.20;
        o.xgPerShotMatches = 2;
        // Three withheld lines + honesty line, no tactical line.
        assertEquals(4, CoachingEngine.oppositionPlan(o, true).size());
        assertEquals(4, CoachingEngine.oppositionPlan(o, false).size());
    }

    @Test
    public void metricAtMinimumPlansLikeHandBuiltProfile() {
        CoachingEngine.OpponentProfile atMin = profile();
        atMin.ppda = 7.0;
        atMin.ppdaMatches = CoachingEngine.MIN_METRIC_MATCHES;
        CoachingEngine.OpponentProfile handBuilt = profile();
        handBuilt.ppda = 7.0; // ppdaMatches 0 = not stated, profile gate
        List<String> atMinPlan = CoachingEngine.oppositionPlan(atMin, false);
        assertEquals(2, atMinPlan.size());
        assertEquals(CoachingEngine.oppositionPlan(handBuilt, false).get(0)
                        .replace("n=8", "n=3"),
                atMinPlan.get(0));
    }

    @Test
    public void mixedEvidencePlansOnlyOnReadableMetrics() {
        CoachingEngine.OpponentProfile o = profile();
        o.ppda = 7.0;
        o.ppdaMatches = 6;
        o.setPieceXgShare = 0.45;
        o.setPieceMatches = 1;
        List<String> plan = CoachingEngine.oppositionPlan(o, false);
        // Press line + withheld line + honesty line.
        assertEquals(3, plan.size());
        CoachingEngine.OpponentProfile bothReadable = profile();
        bothReadable.ppda = 7.0;
        bothReadable.ppdaMatches = 6;
        bothReadable.setPieceXgShare = 0.45;
        bothReadable.setPieceMatches = 6;
        assertEquals(3, CoachingEngine.oppositionPlan(bothReadable, false).size());
        assertNotEquals(CoachingEngine.oppositionPlan(bothReadable, false).get(1),
                plan.get(1));
        assertTrue(plan.get(0).length() > 0);
    }

    @Test
    public void measuredZeroIsReadableNotMissingAndAddsNoThresholdLine() {
        // A genuinely quiet readable profile: the no-threshold fallback.
        CoachingEngine.OpponentProfile quiet = profile();
        quiet.ppda = 11.0;
        quiet.ppdaMatches = 6;
        // No metric readable at all: the missing-coverage read.
        CoachingEngine.OpponentProfile missing = profile();
        for (int metric = 0; metric < 3; metric++) {
            CoachingEngine.OpponentProfile zero = profile();
            if (metric == 0) { zero.fieldTilt = 0.0; zero.fieldTiltMatches = 6; }
            if (metric == 1) { zero.setPieceXgShare = 0.0; zero.setPieceMatches = 6; }
            if (metric == 2) { zero.xgPerShot = 0.0; zero.xgPerShotMatches = 6; }
            // Exactly 0 under full coverage reads like the quiet profile
            // (fallback + honesty line, no threshold line), never like
            // missing coverage, in both languages.
            assertEquals(CoachingEngine.oppositionPlan(quiet, false),
                    CoachingEngine.oppositionPlan(zero, false));
            assertEquals(CoachingEngine.oppositionPlan(quiet, true),
                    CoachingEngine.oppositionPlan(zero, true));
            assertNotEquals(CoachingEngine.oppositionPlan(missing, false).get(0),
                    CoachingEngine.oppositionPlan(zero, false).get(0));
            assertNotEquals(CoachingEngine.oppositionPlan(missing, true).get(0),
                    CoachingEngine.oppositionPlan(zero, true).get(0));
        }
        CoachingEngine.OpponentProfile allZero = profile();
        allZero.fieldTilt = 0.0; allZero.fieldTiltMatches = 6;
        allZero.setPieceXgShare = 0.0; allZero.setPieceMatches = 6;
        allZero.xgPerShot = 0.0; allZero.xgPerShotMatches = 6;
        assertEquals(CoachingEngine.oppositionPlan(quiet, false),
                CoachingEngine.oppositionPlan(allZero, false));
    }

    @Test
    public void thinMeasuredZeroIsWithheldLikeAnyThinMetric() {
        CoachingEngine.OpponentProfile o = profile();
        o.fieldTilt = 0.0; o.fieldTiltMatches = 2;
        o.setPieceXgShare = 0.0; o.setPieceMatches = 1;
        o.xgPerShot = 0.0; o.xgPerShotMatches = 2;
        // Three withheld lines + honesty line: a thin zero must not
        // borrow the profile n through the no-threshold fallback.
        assertEquals(4, CoachingEngine.oppositionPlan(o, false).size());
        assertEquals(4, CoachingEngine.oppositionPlan(o, true).size());
    }
}
