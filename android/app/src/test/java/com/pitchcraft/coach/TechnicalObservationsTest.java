package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Technical observations: validation, storage, youth filtering, mean level, and the Technical attribute. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TechnicalObservationsTest {

    private static final String TODAY = "2026-12-16";

    @Test public void rejectsUnknownFocusLevelDateOrBlankPlayer() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        assertFalse(TechnicalObservations.add(s, "p1", "Juggling", 2, TODAY));
        assertFalse(TechnicalObservations.add(s, "p1", "Passing", 4, TODAY));
        assertFalse(TechnicalObservations.add(s, "p1", "Passing", 0, TODAY));
        assertFalse(TechnicalObservations.add(s, "p1", "Passing", 2, "not-a-date"));
        assertFalse(TechnicalObservations.add(s, " ", "Passing", 2, TODAY));
        assertTrue(TechnicalObservations.add(s, "p1", "Passing", 2, TODAY));
        assertEquals(1, TechnicalObservations.load(s).length());
    }

    @Test public void meanLevelCountsOnlyYouthPlayers() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        TechnicalObservations.add(s, "p1", "Passing", 3, TODAY);
        TechnicalObservations.add(s, "p1", "Finishing", 2, TODAY);
        TechnicalObservations.add(s, "other", "Passing", 1, TODAY);
        HashSet<String> youth = new HashSet<>(Arrays.asList("p1"));
        assertEquals(2.5, TechnicalObservations.meanLevel(TechnicalObservations.load(s), youth), 0.0001);
        assertEquals(2, TechnicalObservations.forPlayers(TechnicalObservations.load(s), youth).size());
    }

    @Test public void noObservationsIsNegativeNotZero() {
        assertEquals(-1.0, TechnicalObservations.meanLevel(new JSONArray(), new HashSet<String>()), 0.0);
    }

    @Test public void technicalAttributeRatesFromObservations() throws Exception {
        JSONObject p = new JSONObject().put("id", "p1").put("alias", "A").put("ageBand", "u12")
                .put("goals", new JSONArray()).put("checkins", new JSONArray());
        JSONObject data = new JSONObject().put("players", new JSONArray().put(p));
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        TechnicalObservations.add(s, "p1", "Ball control", 3, TODAY);
        List<FmAttributes.Attribute> all = FmAttributes.build(new JSONArray(), new JSONArray(), data, TODAY,
                TechnicalObservations.load(s));
        FmAttributes.Attribute technical = null;
        for (FmAttributes.Attribute a : all) if (a.name.equals(FmAttributes.TECHNICAL)) technical = a;
        assertTrue(technical.rated());
        assertEquals(20, technical.rating);
        assertEquals(1, technical.n);
    }
}
