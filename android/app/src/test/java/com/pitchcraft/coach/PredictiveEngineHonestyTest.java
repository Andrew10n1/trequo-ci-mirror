package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Predictive honesty: no valid-looking NaN forecast, invalid results refused. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PredictiveEngineHonestyTest {

    private static PredictiveEngine.Ratings ratings(double homeElo, double awayElo) {
        PredictiveEngine.Ratings r = new PredictiveEngine.Ratings();
        r.elo.put("Home", homeElo);
        r.elo.put("Away", awayElo);
        r.played.put("Home", 20);
        r.played.put("Away", 20);
        return r;
    }

    @Test public void extremeGapRefusedNotNaN() {
        PredictiveEngine.Forecast f = PredictiveEngine.forecast(ratings(2900, 900), "Home", "Away");
        assertFalse(f.valid);
        assertTrue(f.line(false).contains("outside the model's range"));
        assertTrue(f.line(true).contains("außerhalb des Modellbereichs"));
        assertFalse(f.line(false).matches("(?s).*NaN.*"));
    }

    @Test public void largeValidGapIntervalStaysFinite() {
        PredictiveEngine.Forecast f = PredictiveEngine.forecast(ratings(2400, 1300), "Home", "Away");
        assertTrue(f.valid);
        assertTrue(Double.isFinite(f.pHomeLow) && Double.isFinite(f.pHomeHigh));
        assertTrue(f.pHomeLow <= f.pHome && f.pHome <= f.pHomeHigh);
        assertFalse(f.line(false).contains("NaN"));
    }

    @Test public void invalidResultsNeverPoisonRatings() {
        List<PredictiveEngine.Result> history = new ArrayList<>();
        history.add(null);
        history.add(new PredictiveEngine.Result("A", "A", 3, 0, 100));       // self-match
        history.add(new PredictiveEngine.Result("A", "B", -1, 0, 101));      // negative goals
        history.add(new PredictiveEngine.Result("A", "B", 1, 0, Double.NaN)); // no date
        history.add(new PredictiveEngine.Result("", "B", 1, 0, 102));        // blank team
        PredictiveEngine.Ratings r = PredictiveEngine.rate(history);
        assertEquals(0, r.matches("A"));
        assertEquals(0, r.matches("B"));
        assertTrue(Double.isNaN(r.lastDay));
    }
}
