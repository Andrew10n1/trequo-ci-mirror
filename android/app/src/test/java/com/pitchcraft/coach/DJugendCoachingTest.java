package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** D-Jugend coaching engine: individual feedback, team indicators, next actions and pin/skip controls. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DJugendCoachingTest {

    private static final String TODAY = "2026-12-16";

    private static JSONObject player(String alias, String band, String... checkinDates) throws Exception {
        JSONObject p = new JSONObject();
        p.put("alias", alias);
        p.put("ageBand", band);
        p.put("goals", new JSONArray());
        JSONArray cs = new JSONArray();
        for (String d : checkinDates) {
            JSONObject c = new JSONObject();
            c.put("at", d);
            c.put("enjoyment", 3);
            c.put("nextStep", "Practise first touch");
            cs.put(c);
        }
        p.put("checkins", cs);
        return p;
    }

    @Test public void youthFilterKeepsU12U13AndLegacyU14() throws Exception {
        // Content is U12/U13; stored bands have no u13 yet, so U13 children are
        // stored as u14 and must not be dropped (legacy compatibility).
        JSONObject data = new JSONObject();
        JSONArray arr = new JSONArray()
                .put(player("A", "u12")).put(player("B", "u13")).put(player("C", "u14"))
                .put(player("D", "u10")).put(player("E", "u16")).put(player("F", "u18"));
        data.put("players", arr);
        List<JSONObject> youth = DJugendCoaching.youthPlayers(data);
        assertEquals(3, youth.size());
        assertEquals("A", youth.get(0).optString("alias"));
        assertEquals("B", youth.get(1).optString("alias"));
        assertEquals("C", youth.get(2).optString("alias"));
    }

    @Test public void playerWithNoCheckInsIsReportedAsNoneNotWeak() throws Exception {
        DJugendCoaching.PlayerFeedback f = DJugendCoaching.forPlayer(player("A", "u12"), TODAY);
        assertEquals(-1, f.daysSince);
        assertTrue(f.overdue());
        assertTrue(f.lines.contains("Noch keine Check-ins."));
    }

    @Test public void recentCheckInIsNotOverdue() throws Exception {
        DJugendCoaching.PlayerFeedback f = DJugendCoaching.forPlayer(player("A", "u12", "2026-12-13"), TODAY);
        assertEquals(3, f.daysSince);
        assertFalse(f.overdue());
        assertTrue(f.lines.contains("Letzter Check-in vor 3 Tagen."));
        assertTrue(f.lines.contains("Nächster Schritt aus dem letzten Check-in: Practise first touch"));
    }

    @Test public void oldCheckInIsOverdue() throws Exception {
        DJugendCoaching.PlayerFeedback f = DJugendCoaching.forPlayer(player("A", "u12", "2026-11-01"), TODAY);
        assertTrue(f.overdue());
    }

    @Test public void enjoymentTrendRisesAgainstTheEarlierThree() throws Exception {
        JSONObject p = new JSONObject();
        p.put("alias", "A");
        p.put("goals", new JSONArray());
        JSONArray cs = new JSONArray();
        int[] scores = {2, 2, 2, 4, 4, 4};
        for (int i = 0; i < scores.length; i++) {
            JSONObject c = new JSONObject();
            c.put("at", "2026-12-0" + (i + 1));
            c.put("enjoyment", scores[i]);
            cs.put(c);
        }
        p.put("checkins", cs);
        assertEquals("4.0 von 5, steigend", DJugendCoaching.trend(DJugendCoaching.checkins(p)));
    }

    @Test public void singleCheckInHasNoTrendClaim() throws Exception {
        assertEquals("noch nicht genug Check-ins", DJugendCoaching.trend(
                DJugendCoaching.checkins(player("A", "u12", "2026-12-15"))));
    }

    @Test public void teamIndicatorsAreCountsWithDenominators() throws Exception {
        List<JSONObject> players = new ArrayList<>();
        players.add(player("A", "u12", "2026-12-15"));
        players.add(player("B", "u14"));
        List<String> lines = DJugendCoaching.teamIndicators(players, TODAY);
        assertEquals("1 von 2 Kindern haben innerhalb von 14 Tagen eingecheckt.", lines.get(0));
    }

    @Test public void nextActionsListNeverCheckedBeforeOverdue() throws Exception {
        List<JSONObject> players = new ArrayList<>();
        players.add(player("Old", "u12", "2026-10-01"));
        players.add(player("New", "u12"));
        List<String> actions = DJugendCoaching.nextActions(players, TODAY);
        assertEquals("Erster Check-in mit New.", actions.get(0));
        assertTrue(actions.get(1).startsWith("Check-in mit Old"));
    }

    @Test public void controlsPinAndSkipForTodayOnly() throws Exception {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        DJugendCoaching.setControl(s, TODAY, "Erster Check-in mit A.", DJugendCoaching.SKIP);
        assertEquals(DJugendCoaching.SKIP, DJugendCoaching.controls(s, TODAY).get("Erster Check-in mit A."));
        assertTrue(DJugendCoaching.controls(s, "2026-12-17").isEmpty());
        DJugendCoaching.setControl(s, TODAY, "Erster Check-in mit A.", "");
        assertTrue(DJugendCoaching.controls(s, TODAY).isEmpty());
    }

    @Test public void applyControlsSkipsAndPinsWithoutLosingOrder() {
        List<String> actions = Arrays.asList("x", "y", "z");
        java.util.Map<String, String> c = new java.util.HashMap<>();
        c.put("z", DJugendCoaching.PIN);
        c.put("y", DJugendCoaching.SKIP);
        assertEquals(Arrays.asList("z", "x"), DJugendCoaching.applyControls(actions, c));
    }
}
