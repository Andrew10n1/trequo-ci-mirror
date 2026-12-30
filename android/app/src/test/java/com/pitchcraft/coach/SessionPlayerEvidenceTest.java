package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** SessionPlayerEvidence (lane L4, P3). Robolectric, because the store writes org.json. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionPlayerEvidenceTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    /** A second store over the same saved values, standing in for an app restart. */
    private static MapStore reopen(MapStore saved) {
        MapStore reopened = new MapStore();
        reopened.map.putAll(saved.map);
        return reopened;
    }

    @Test
    public void recordSurvivesReload() {
        MapStore store = new MapStore();
        assertTrue(SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.COMMIT, "2026-12-16"));

        List<SessionPlayerEvidence.Record> loaded = SessionPlayerEvidence.load(reopen(store), "l1-1");
        assertEquals(1, loaded.size());
        assertEquals("l1-1", loaded.get(0).lessonId);
        assertEquals(SessionSteps.Part.COMMIT, loaded.get(0).part);
        assertEquals("2026-12-16", loaded.get(0).date);
        assertEquals(SessionPlayerEvidence.Source.LESSON, loaded.get(0).source);
    }

    @Test
    public void sameLessonPartAndDateIsNotDuplicated() {
        MapStore store = new MapStore();
        assertTrue(SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.COMMIT, "2026-12-16"));
        assertFalse(SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.COMMIT, "2026-12-16"));
        assertEquals(1, SessionPlayerEvidence.load(store, "l1-1").size());
    }

    @Test
    public void samePartOnAnotherDateAndAnotherPartOnSameDateAreKept() {
        MapStore store = new MapStore();
        SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.COMMIT, "2026-12-16");
        assertTrue(SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.COMMIT, "2026-12-17"));
        assertTrue(SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.FEEDBACK, "2026-12-16"));
        assertEquals(3, SessionPlayerEvidence.load(store, "l1-1").size());
    }

    @Test
    public void transferIsPracticeAndLessonPartsAreLesson() {
        MapStore store = new MapStore();
        SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.TRANSFER, "2026-12-16");
        SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.VISUAL, "2026-12-16");
        List<SessionPlayerEvidence.Record> loaded = SessionPlayerEvidence.load(store, "l1-1");
        assertEquals(SessionPlayerEvidence.Source.PRACTICE, loaded.get(0).source);
        assertEquals(SessionPlayerEvidence.Source.LESSON, loaded.get(1).source);
    }

    @Test
    public void lessonsAreStoredUnderTheirOwnPrefixedKeys() {
        MapStore store = new MapStore();
        SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.VISUAL, "2026-12-16");
        SessionPlayerEvidence.record(store, "l1-2", SessionSteps.Part.GUIDED, "2026-12-16");
        assertTrue(store.map.containsKey("session.evidence.v1.l1-1"));
        assertTrue(store.map.containsKey("session.evidence.v1.l1-2"));
        assertEquals(1, SessionPlayerEvidence.load(store, "l1-1").size());
        assertEquals(SessionSteps.Part.GUIDED, SessionPlayerEvidence.load(store, "l1-2").get(0).part);
    }

    @Test
    public void invalidInputsAreRejectedWithoutWriting() {
        MapStore store = new MapStore();
        assertFalse(SessionPlayerEvidence.record(store, "", SessionSteps.Part.VISUAL, "2026-12-16"));
        assertFalse(SessionPlayerEvidence.record(store, "  ", SessionSteps.Part.VISUAL, "2026-12-16"));
        assertFalse(SessionPlayerEvidence.record(store, "l1-1", null, "2026-12-16"));
        assertFalse(SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.VISUAL, "2026-13-40"));
        assertFalse(SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.VISUAL, "16.12.2026"));
        assertFalse(SessionPlayerEvidence.record(store, "l1-1", SessionSteps.Part.VISUAL, null));
        assertFalse(SessionPlayerEvidence.record(null, "l1-1", SessionSteps.Part.VISUAL, "2026-12-16"));
        assertTrue(store.map.isEmpty());
    }

    @Test
    public void corruptPayloadReadsEmpty() {
        MapStore store = new MapStore();
        store.put("session.evidence.v1.l1-1", "{not json");
        assertEquals(0, SessionPlayerEvidence.load(store, "l1-1").size());
    }

    @Test
    public void malformedEntriesAreSkippedAndValidOnesKept() {
        MapStore store = new MapStore();
        store.put("session.evidence.v1.l1-1",
                "[{\"part\":\"NOPE\",\"date\":\"2026-12-16\"},"
                        + "{\"part\":\"VISUAL\",\"date\":\"bad\"},"
                        + "{\"part\":\"GUIDED\",\"date\":\"2026-12-16\"}]");
        List<SessionPlayerEvidence.Record> loaded = SessionPlayerEvidence.load(store, "l1-1");
        assertEquals(1, loaded.size());
        assertEquals(SessionSteps.Part.GUIDED, loaded.get(0).part);
    }
}
