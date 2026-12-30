package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;

/** Reader teach-back: scaffolding fade, deterministic rubric, evidence + retry. JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TeachBackTest {

    private static final class MapStore implements KeyValueStore {
        final HashMap<String, String> map = new HashMap<>();
        @Override public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }
        @Override public void put(String key, String value) { map.put(key, value); }
    }

    private static JSONObject lesson() throws Exception {
        return new JSONObject()
                .put("title", "Pressing triggers")
                .put("teachingPoints", new JSONArray()
                        .put("Press on a loose touch toward the touchline")
                        .put("Cover the passing lane into midfield")
                        .put("Rest defence stays compact behind the press"))
                .put("failureModes", new JSONArray()
                        .put("Chasing the ball individually opens the passing lane into midfield"));
    }

    @Test public void scaffoldingFadesWithCommittedCount() {
        assertEquals(TeachBack.GUIDED, TeachBack.scaffoldFor(0));
        assertEquals(TeachBack.GUIDED, TeachBack.scaffoldFor(1));
        assertEquals(TeachBack.STARTERS, TeachBack.scaffoldFor(2));
        assertEquals(TeachBack.STARTERS, TeachBack.scaffoldFor(4));
        assertEquals(TeachBack.UNAIDED, TeachBack.scaffoldFor(5));
    }

    @Test public void workedExampleKeepsWadeWordingExactAndHypotheticalLabel() {
        String example = TeachBack.workedExample();
        assertTrue(example.contains("Depth in attack"));
        assertTrue(example.contains("Control and restraint"));
        assertTrue(example.contains("hypothetical"));
    }

    @Test public void strongTeachBackCoversPointsWithCitations() throws Exception {
        String text = "We press on a loose touch toward the touchline because the receiver "
                + "cannot turn. The nearest midfielder must cover the passing lane into "
                + "midfield. Behind it the rest defence stays compact behind the press. "
                + "For example, in a match the winger trapped the full-back against the line. "
                + "In training I would set a rondo with a touchline trap.";
        TeachBack.Result r = TeachBack.grade(lesson(), "l1", text, TeachBack.UNAIDED);
        assertEquals(3, r.covered.size());
        assertEquals(0, r.missed.size());
        assertTrue(r.exampleGiven);
        assertTrue(r.applicationStated);
        assertFalse(r.weak);
        assertTrue(r.feedback().contains("Deterministic rubric"));
        assertTrue(r.feedback().contains("Your words:"));
    }

    @Test public void weakTeachBackNamesGapsAndSchedulesRetry() throws Exception {
        MapStore store = new MapStore();
        TeachBack.Result r = TeachBack.grade(lesson(), "l1",
                "Pressing is good and we should do it a lot.", TeachBack.GUIDED);
        assertTrue(r.weak);
        assertEquals(3, r.missed.size());
        assertTrue(r.feedback().contains("Not yet in your words:"));
        long now = 1_000_000L;
        long due = TeachBack.record(store, "Pressing is good.", r, now);
        assertEquals(now + RetrievalRetry.RETRY_DELAY_MS, due);
        assertEquals(1, TeachBack.count(store));
        assertEquals(due, RetrievalRetry.dueAt(store, "l1#teachback"));
    }

    @Test public void strongTeachBackRecordsEvidenceWithoutRetry() throws Exception {
        MapStore store = new MapStore();
        String text = "Press on a loose touch toward the touchline, cover the passing lane "
                + "into midfield, rest defence stays compact behind the press. For example, "
                + "in a match it trapped them. In training I would drill it.";
        TeachBack.Result r = TeachBack.grade(lesson(), "l1", text, TeachBack.STARTERS);
        assertEquals(0L, TeachBack.record(store, text, r, 5_000L));
        assertEquals(1, TeachBack.countForLesson(store, "l1"));
        assertEquals(0L, RetrievalRetry.dueAt(store, "l1#teachback"));
    }

    @Test public void absoluteAndFailureModeFlagsAreLabelledDeterministic() throws Exception {
        String text = "We always chase the ball individually and that opens the passing lane "
                + "into midfield for them.";
        TeachBack.Result r = TeachBack.grade(lesson(), "l1", text, TeachBack.UNAIDED);
        assertFalse(r.misconceptionFlags.isEmpty());
        assertTrue(r.feedback().contains("deterministic word match"));
    }

    @Test public void jsonNullTeachingPointIsSkippedNotReadAsNull() throws Exception {
        JSONObject lesson = new JSONObject()
                .put("teachingPoints", new JSONArray()
                        .put(JSONObject.NULL)
                        .put("Cover the passing lane into midfield"));
        assertEquals(1, TeachBack.keyPoints(lesson).size());
        assertEquals("Cover the passing lane into midfield", TeachBack.keyPoints(lesson).get(0));
    }

    @Test public void coachKPromptIsLabelledAiAndSeparate() throws Exception {
        TeachBack.Result r = TeachBack.grade(lesson(), "l1", "Pressing traps them.",
                TeachBack.GUIDED);
        String prompt = TeachBack.coachKPrompt(lesson(), "Pressing traps them.", r);
        assertTrue(prompt.contains("AI judgement"));
        assertTrue(prompt.contains("separate from the deterministic rubric"));
        assertTrue(prompt.contains("Pressing triggers"));
    }

    @Test public void corruptEvidenceBlobIsKeptUntouched() throws Exception {
        MapStore store = new MapStore();
        store.put(TeachBack.KEY, "not json");
        TeachBack.Result r = TeachBack.grade(lesson(), "l1", "Pressing traps them.",
                TeachBack.GUIDED);
        assertEquals(-1L, TeachBack.record(store, "x", r, 1L));
        assertEquals("not json", store.get(TeachBack.KEY, ""));
    }
}
