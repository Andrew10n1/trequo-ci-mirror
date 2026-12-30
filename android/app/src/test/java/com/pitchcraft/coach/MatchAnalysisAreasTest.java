package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Match analysis areas and observation identity (2026-11-26, Instinct). Written, not run: testing is paused. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchAnalysisAreasTest {
    private static final class MapStore implements KeyValueStore {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String f) { return m.containsKey(k) ? m.get(k) : f; }
        public void put(String k, String v) { m.put(k, v); }
    }

    private static JSONObject ev(String type, String team, int minute, String zone, long time, String player) throws Exception {
        return new JSONObject().put("type", type).put("team", team).put("period", 1).put("zone", zone)
                .put("minute", minute).put("player", player).put("time", time);
    }

    @Test public void seventeenAreasAlwaysExistAndNeverInventData() throws Exception {
        List<MatchAnalysisAreas.Area> empty = MatchAnalysisAreas.build(new JSONArray());
        assertEquals(17, empty.size());
        for (MatchAnalysisAreas.Area a : empty) assertNotEquals(a.label, MatchAnalysisAreas.LOGGED, a.state);
        assertEquals(MatchAnalysisAreas.NOT_RECORDED, find(empty, "structures").state);
        assertEquals(MatchAnalysisAreas.NOT_RECORDED, find(empty, "setpieces").state);
        assertEquals(MatchAnalysisAreas.JUDGEMENT, find(empty, "weaknesses").state);
    }

    @Test public void structuresSetPiecesAndOutOfPossessionStayNotRecordedWithEvents() throws Exception {
        JSONArray log = new JSONArray().put(ev("Shot", "us", 10, "Attacking third", 1000, "9"));
        List<MatchAnalysisAreas.Area> areas = MatchAnalysisAreas.build(log);
        assertEquals(MatchAnalysisAreas.NOT_RECORDED, find(areas, "structures").state);
        assertEquals(MatchAnalysisAreas.NOT_RECORDED, find(areas, "outofpossession").state);
        assertEquals(MatchAnalysisAreas.NOT_RECORDED, find(areas, "setpieces").state);
        assertEquals(MatchAnalysisAreas.LOGGED, find(areas, "chances").state);
    }

    @Test public void turnoverFollowedByOpponentChanceUsesSameOrNextMinuteOnly() throws Exception {
        JSONArray log = new JSONArray()
                .put(ev("Turnover", "us", 20, "Middle third", 1000, ""))
                .put(ev("Chance", "them", 21, "Defensive third", 2000, ""))
                .put(ev("Turnover", "us", 40, "Middle third", 3000, ""))
                .put(ev("Chance", "them", 43, "Defensive third", 4000, ""));
        assertEquals("1 of 2 of our turnovers were followed by an opponent shot, chance or goal in the same or next minute.",
                find(MatchAnalysisAreas.build(log), "transitions").lines.get(1));
    }

    @Test public void individualCountsPlayerNumbersOnly() throws Exception {
        JSONArray log = new JSONArray()
                .put(ev("Shot", "us", 5, "Attacking third", 1000, "9"))
                .put(ev("Tackle", "us", 6, "Middle third", 2000, "9"))
                .put(ev("Shot", "us", 7, "Attacking third", 3000, ""));
        MatchAnalysisAreas.Area a = find(MatchAnalysisAreas.build(log), "individual");
        assertEquals("#9: 2 logged events by us", a.lines.get(0));
        assertEquals(1, a.lines.size());
    }

    @Test public void observationsFollowTheLogByEventIdentityAndNotByCount() throws Exception {
        MapStore store = new MapStore();
        JSONArray matchA = new JSONArray().put(ev("Shot", "us", 5, "Attacking third", 1000, "")).put(ev("Turnover", "us", 8, "Middle third", 2000, ""));
        Set<String> idsA = MatchAnalysisNotes.idsOf(matchA);
        assertTrue(MatchAnalysisNotes.put(store, idsA, "patterns", "Lost it on the left", 5));
        // the same log, grown: the note is still there
        JSONArray grown = new JSONArray(matchA.toString()).put(ev("Goal", "us", 30, "Attacking third", 9000, ""));
        assertEquals("Lost it on the left", MatchAnalysisNotes.get(store, MatchAnalysisNotes.idsOf(grown), "patterns"));
        // a different match with identical counts: no note
        JSONArray matchB = new JSONArray().put(ev("Shot", "us", 5, "Attacking third", 5000, "")).put(ev("Turnover", "us", 8, "Middle third", 6000, ""));
        assertEquals("", MatchAnalysisNotes.get(store, MatchAnalysisNotes.idsOf(matchB), "patterns"));
        // clearing a note removes it
        MatchAnalysisNotes.put(store, idsA, "patterns", "  ", 6);
        assertEquals("", MatchAnalysisNotes.get(store, idsA, "patterns"));
    }

    @Test public void eventsWithoutTimeCannotHoldNotes() throws Exception {
        MapStore store = new MapStore();
        JSONObject noTime = new JSONObject().put("type", "Shot").put("team", "us").put("minute", 3);
        Set<String> ids = MatchAnalysisNotes.idsOf(new JSONArray().put(noTime));
        assertTrue(ids.isEmpty());
        assertFalse(MatchAnalysisNotes.put(store, ids, "context", "x", 1));
        assertNull(store.m.get(MatchAnalysisNotes.KEY));
    }

    @Test public void fiveQuestionsFollowTheSpecOrderAndOnlyTheFirstUsesTheLog() throws Exception {
        JSONArray log = new JSONArray().put(ev("Shot", "us", 10, "Attacking third", 1000, ""));
        List<MatchAnalysisAreas.Area> q = MatchAnalysisAreas.questions(log, MatchAnalysisAreas.build(log));
        assertEquals(5, q.size());
        assertEquals("What happened", q.get(0).label);
        assertEquals("Why it happened", q.get(1).label);
        assertEquals("What pattern exists", q.get(2).label);
        assertEquals("What it means tactically", q.get(3).label);
        assertEquals("What to investigate next", q.get(4).label);
        assertEquals(MatchAnalysisAreas.LOGGED, q.get(0).state);
        for (int i = 1; i < 5; i++) assertEquals(MatchAnalysisAreas.JUDGEMENT, q.get(i).state);
        assertTrue(q.get(4).lines.get(0).contains("Team structures"));
        List<MatchAnalysisAreas.Area> none = MatchAnalysisAreas.questions(new JSONArray(), MatchAnalysisAreas.build(new JSONArray()));
        assertEquals(MatchAnalysisAreas.NOT_RECORDED, none.get(0).state);
    }

    private static MatchAnalysisAreas.Area find(List<MatchAnalysisAreas.Area> areas, String id) {
        for (MatchAnalysisAreas.Area a : areas) if (a.id.equals(id)) return a;
        fail("area " + id);
        return null;
    }
}
