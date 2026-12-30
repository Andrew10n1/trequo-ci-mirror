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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Opposition workflow (P3-6): plan persistence, corrupt-blob refusal, and the
 * post-match audit against the StatsBomb event stream. Robolectric because the
 * state is org.json (plain JUnit runs org.json against android.jar stubs, which
 * throw "Stub!").
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class OppositionWorkflowTest {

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

    /** A full-ish match: 40+ events so the audit judges instead of calling the log thin. */
    private static StatsBombStore.Match match(String home, String away) {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = home;
        m.awayTeam = away;
        // Opponent (away) presses a lot, counters often, scores from a corner.
        for (int i = 0; i < 160; i++) m.events.add(event("Pressure", away, "Regular Play", null, null));
        for (int i = 0; i < 10; i++) m.events.add(event("Pass", away, "From Counter", null, null));
        for (int i = 0; i < 20; i++) m.events.add(event("Pass", home, "Regular Play", null, null));
        for (int i = 0; i < 60; i++) m.events.add(event("Pass", away, "Regular Play", null, null));
        m.events.add(event("Shot", away, "From Corner", 0.12, "Goal"));
        m.events.add(event("Shot", away, "From Corner", 0.08, "Saved"));
        m.events.add(event("Shot", home, "Regular Play", 0.30, "Saved"));
        return m;
    }

    private static OppositionWorkflow.Plan plan(String opponent, String... expectations) {
        OppositionWorkflow.Plan p = new OppositionWorkflow.Plan();
        p.opponent = opponent;
        p.shape = "4-4-2 low block";
        p.focus = "Stop the left winger cutting inside.";
        p.createdAt = 1000L;
        for (String e : expectations) p.expectations.add(e);
        return p;
    }

    @Test public void saveAndLoadRoundTripKeepsThePlan() {
        MapStore store = new MapStore();
        OppositionWorkflow wf = new OppositionWorkflow(store);
        OppositionWorkflow.Plan saved = wf.save(plan("Rovers", OppositionWorkflow.EXP_PRESSURE_HIGH));
        assertNotNull(saved);
        assertEquals(1, wf.all().size());
        assertEquals("Rovers", wf.byId(saved.id).opponent);
        assertEquals("4-4-2 low block", wf.byId(saved.id).shape);
        assertEquals(1, wf.byId(saved.id).expectations.size());
    }

    @Test public void emptyOpponentSavesNothing() {
        OppositionWorkflow wf = new OppositionWorkflow(new MapStore());
        assertNull(wf.save(plan("  ")));
        assertTrue(wf.all().isEmpty());
    }

    @Test public void corruptBlobRefusesTheSaveAndKeepsTheBlob() {
        MapStore store = new MapStore();
        store.put(OppositionWorkflow.KEY, "not json");
        OppositionWorkflow wf = new OppositionWorkflow(store);
        assertNull(wf.save(plan("Rovers")));
        assertEquals("not json", store.get(OppositionWorkflow.KEY, ""));
        assertTrue(wf.all().isEmpty());
    }

    @Test public void jsonNullFieldsReadAsEmptyNeverAsNullString() throws Exception {
        MapStore store = new MapStore();
        store.put(OppositionWorkflow.KEY,
                new JSONObject("{\"v\":1,\"plans\":[{\"id\":\"1\",\"opponent\":null,\"shape\":null,"
                        + "\"focus\":null,\"expectations\":[],\"matchId\":0,\"createdAt\":1000}]}").toString());
        // A plan with a JSON-null opponent is skipped, never stored as the literal "null".
        assertTrue(new OppositionWorkflow(store).all().isEmpty());
    }

    @Test public void auditConfirmsWhatTheEventsShow() {
        OppositionWorkflow.Audit audit = OppositionWorkflow.audit(
                plan("Rovers", OppositionWorkflow.EXP_PRESSURE_HIGH, OppositionWorkflow.EXP_COUNTER_THREAT,
                        OppositionWorkflow.EXP_SET_PIECE_THREAT),
                match("Us", "Rovers"));
        assertNotNull(audit);
        assertEquals(3, audit.lines.size());
        assertEquals(OppositionWorkflow.Verdict.CONFIRMED, audit.lines.get(0).verdict);
        assertEquals(OppositionWorkflow.Verdict.CONFIRMED, audit.lines.get(1).verdict);
        assertEquals(OppositionWorkflow.Verdict.CONFIRMED, audit.lines.get(2).verdict);
        assertEquals(160, audit.actuals.pressures);
        assertEquals(10, audit.actuals.counterSequences);
        assertEquals(1, audit.actuals.setPieceGoals);
    }

    @Test public void auditContradictsWhatTheEventsDoNotShow() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "Us";
        m.awayTeam = "Rovers";
        for (int i = 0; i < 10; i++) m.events.add(event("Pressure", "Rovers", "Regular Play", null, null));
        for (int i = 0; i < 100; i++) m.events.add(event("Pass", "Us", "Regular Play", null, null));
        for (int i = 0; i < 5; i++) m.events.add(event("Pass", "Rovers", "Regular Play", null, null));
        OppositionWorkflow.Audit audit = OppositionWorkflow.audit(
                plan("Rovers", OppositionWorkflow.EXP_PRESSURE_HIGH, OppositionWorkflow.EXP_POSSESSION_DOMINANT), m);
        assertNotNull(audit);
        assertEquals(OppositionWorkflow.Verdict.CONTRADICTED, audit.lines.get(0).verdict);
        assertEquals(OppositionWorkflow.Verdict.CONTRADICTED, audit.lines.get(1).verdict);
    }

    @Test public void thinLogNeverConfirmsOrContradicts() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.homeTeam = "Us";
        m.awayTeam = "Rovers";
        m.events.add(event("Pressure", "Rovers", "Regular Play", null, null));
        OppositionWorkflow.Audit audit = OppositionWorkflow.audit(
                plan("Rovers", OppositionWorkflow.EXP_PRESSURE_HIGH), m);
        assertNotNull(audit);
        assertEquals(OppositionWorkflow.Verdict.NO_EVIDENCE, audit.lines.get(0).verdict);
    }

    @Test public void auditRefusesWhenTheOpponentIsNotInTheMatch() {
        assertNull(OppositionWorkflow.audit(plan("Rovers", OppositionWorkflow.EXP_PRESSURE_HIGH),
                match("Us", "City")));
        assertNull(OppositionWorkflow.audit(null, match("Us", "Rovers")));
        assertNull(OppositionWorkflow.audit(plan("Rovers"), null));
    }

    @Test public void deleteRemovesOnlyThatPlan() {
        MapStore store = new MapStore();
        OppositionWorkflow wf = new OppositionWorkflow(store);
        OppositionWorkflow.Plan a = wf.save(plan("Rovers"));
        OppositionWorkflow.Plan b = wf.save(plan("City"));
        wf.delete(a.id);
        assertEquals(1, wf.all().size());
        assertEquals("City", wf.all().get(0).opponent);
        assertEquals(b.id, wf.all().get(0).id);
    }

    @Test public void expectationLabelsAreKnownForAllFive() {
        List<String> labels = new ArrayList<>();
        for (String e : OppositionWorkflow.EXPECTATIONS) labels.add(OppositionWorkflow.expectationLabel(e));
        assertEquals(5, labels.size());
        for (String label : labels) assertTrue(!label.isEmpty());
        assertEquals("", OppositionWorkflow.expectationLabel("NOPE"));
    }
}
