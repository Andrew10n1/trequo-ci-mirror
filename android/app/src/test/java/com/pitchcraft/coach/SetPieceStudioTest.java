package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Set-piece studio (P3-7): design persistence, keep/change/drop log, and
 * verified conversion from stored StatsBomb event data. Robolectric because
 * the state is org.json (plain JUnit runs org.json against android.jar stubs,
 * which throw "Stub!").
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SetPieceStudioTest {

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();

        @Override public String get(String key, String fallback) {
            String value = values.get(key);
            return value == null ? fallback : value;
        }

        @Override public void put(String key, String value) {
            values.put(key, value);
        }
    }

    private static StatsBombStore.Event event(String type, String team, String pattern, Double xg, String outcome) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.type = type;
        e.team = team;
        e.playPattern = pattern;
        e.xg = xg;
        e.outcome = outcome == null ? "" : outcome;
        return e;
    }

    private static SetPieceStudio.Design design(String name, long againstMatchId) {
        SetPieceStudio.Design d = new SetPieceStudio.Design();
        d.name = name;
        d.routine = SetPieceStudio.ROUTINE_CORNER;
        d.delivery = "Inswinging to the back post";
        d.targetZone = "Back post";
        d.againstMatchId = againstMatchId;
        d.createdAt = 1000L;
        return d;
    }

    @Test public void saveAndLoadRoundTripKeepsTheDesign() {
        MapStore store = new MapStore();
        SetPieceStudio studio = new SetPieceStudio(store);
        SetPieceStudio.Design saved = studio.save(design("Near-post flick", 8658L));
        assertNotNull(saved);
        assertEquals(1, studio.all().size());
        assertEquals("Near-post flick", studio.byId(saved.id).name);
        assertEquals(8658L, studio.byId(saved.id).againstMatchId);
        assertEquals(SetPieceStudio.ROUTINE_CORNER, studio.byId(saved.id).routine);
    }

    @Test public void emptyNameSavesNothing() {
        SetPieceStudio studio = new SetPieceStudio(new MapStore());
        assertNull(studio.save(design("  ", 0)));
        assertTrue(studio.all().isEmpty());
    }

    @Test public void corruptBlobRefusesTheSaveAndKeepsTheBlob() {
        MapStore store = new MapStore();
        store.put(SetPieceStudio.KEY, "not json");
        SetPieceStudio studio = new SetPieceStudio(store);
        assertNull(studio.save(design("Near-post flick", 8658L)));
        assertEquals("not json", store.get(SetPieceStudio.KEY, ""));
    }

    @Test public void jsonNullFieldsReadAsEmptyNeverAsNullString() throws Exception {
        MapStore store = new MapStore();
        store.put(SetPieceStudio.KEY,
                new JSONObject("{\"v\":1,\"designs\":[{\"id\":\"1\",\"name\":null,\"routine\":null,"
                        + "\"delivery\":null,\"targetZone\":null,\"againstMatchId\":0,\"decision\":\"\","
                        + "\"log\":[],\"createdAt\":1000,\"updatedAt\":1000}]}").toString());
        assertTrue(new SetPieceStudio(store).all().isEmpty());
    }

    @Test public void decideAppendsToTheLogWithReasonAndOrder() {
        MapStore store = new MapStore();
        SetPieceStudio studio = new SetPieceStudio(store);
        SetPieceStudio.Design saved = studio.save(design("Near-post flick", 8658L));
        SetPieceStudio.Design changed = studio.decide(saved.id, SetPieceStudio.DECISION_CHANGE,
                "Keeper reads the near post now", 2000L);
        assertNotNull(changed);
        assertEquals(SetPieceStudio.DECISION_CHANGE, changed.decision);
        assertEquals(1, changed.log.size());
        assertEquals("Keeper reads the near post now", changed.log.get(0).reason);
        assertEquals(2000L, changed.log.get(0).at);
        SetPieceStudio.Design kept = studio.decide(saved.id, SetPieceStudio.DECISION_KEEP,
                "New delivery works", 3000L);
        assertEquals(2, kept.log.size());
        assertEquals(SetPieceStudio.DECISION_KEEP, kept.decision);
        assertEquals(SetPieceStudio.DECISION_CHANGE, kept.log.get(0).decision);
    }

    @Test public void unknownDecisionOrDesignDecidesNothing() {
        MapStore store = new MapStore();
        SetPieceStudio studio = new SetPieceStudio(store);
        SetPieceStudio.Design saved = studio.save(design("Near-post flick", 8658L));
        assertNull(studio.decide(saved.id, "MAYBE", "why", 2000L));
        assertNull(studio.decide("missing", SetPieceStudio.DECISION_KEEP, "why", 2000L));
        assertEquals("", studio.byId(saved.id).decision);
        assertTrue(studio.byId(saved.id).log.isEmpty());
    }

    @Test public void conversionsComeFromStoredEventsOnly() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "France";
        m.awayTeam = "Croatia";
        m.events.add(event("Shot", "France", "From Corner", 0.12, "Goal"));
        m.events.add(event("Shot", "France", "From Corner", 0.08, "Saved"));
        m.events.add(event("Pass", "France", "From Corner", null, null));
        m.events.add(event("Shot", "France", "Regular Play", 0.30, "Saved"));
        List<SetPieceStudio.Conversion> conversions = SetPieceStudio.conversionsFor(m, "France");
        assertEquals(1, conversions.size());
        assertEquals("From Corner", conversions.get(0).pattern);
        assertEquals(3, conversions.get(0).events);
        assertEquals(2, conversions.get(0).shots);
        assertEquals(1, conversions.get(0).goals);
        assertEquals(0.20, conversions.get(0).xg, 0.001);
        assertEquals("1 of 2 shots", conversions.get(0).rate());
    }

    @Test public void noStoredEventsMeansNoConversionNeverAZero() {
        StatsBombStore.Match empty = new StatsBombStore.Match();
        empty.homeTeam = "France";
        empty.awayTeam = "Croatia";
        assertTrue(SetPieceStudio.conversionsFor(empty, "France").isEmpty());
        assertTrue(SetPieceStudio.conversionsFor(null, "France").isEmpty());
        assertTrue(SetPieceStudio.conversionsFor(empty, null).isEmpty());
    }

    @Test public void noShotsMeansNoRateToReport() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "France";
        m.awayTeam = "Croatia";
        m.events.add(event("Pass", "France", "From Corner", null, null));
        List<SetPieceStudio.Conversion> conversions = SetPieceStudio.conversionsFor(m, "France");
        assertEquals(1, conversions.size());
        assertEquals(0, conversions.get(0).shots);
        assertEquals("—", conversions.get(0).rate());
    }

    @Test public void routineAndDecisionLabelsAreKnown() {
        for (String r : SetPieceStudio.ROUTINES) assertTrue(!SetPieceStudio.routineLabel(r).isEmpty());
        assertEquals("", SetPieceStudio.routineLabel("NOPE"));
        assertEquals("Keep", SetPieceStudio.decisionLabel(SetPieceStudio.DECISION_KEEP));
        assertEquals("Change", SetPieceStudio.decisionLabel(SetPieceStudio.DECISION_CHANGE));
        assertEquals("Drop", SetPieceStudio.decisionLabel(SetPieceStudio.DECISION_DROP));
        assertEquals("", SetPieceStudio.decisionLabel("NOPE"));
    }
}
