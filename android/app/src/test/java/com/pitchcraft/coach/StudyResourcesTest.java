package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The study-resources learner log: steps append and read back, and a corrupt stored log
 * is never overwritten by the next step (J11, the F6 wipe class).
 * Not run here: no Android SDK in this environment, so these are written, not executed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyResourcesTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    @Test
    public void logStepAppendsAndReadLogRoundTrips() {
        MapStore kv = new MapStore();
        StudyResources.logStep(kv, "res-1", 0, "read it", 1_000L);
        StudyResources.logStep(kv, "res-1", 1, "", 2_000L);
        List<StudyResources.LogEntry> log = StudyResources.readLog(kv);
        assertEquals(2, log.size());
        assertEquals("res-1", log.get(0).resourceId);
        assertEquals(0, log.get(0).step);
        assertEquals("read it", log.get(0).text);
        assertEquals(1_000L, log.get(0).at);
        assertEquals(1, log.get(1).step);
        assertTrue(StudyResources.isDone(log, "res-1", 0));
        assertTrue(StudyResources.isDone(log, "res-1", 1));
        assertFalse(StudyResources.isDone(log, "res-1", 2));
        assertFalse(StudyResources.isDone(log, "res-2", 0));
    }

    @Test
    public void resourcesWordsCappedDeWholeHeroSp() {
        // Lesson20: visible caps whole, DE compound hero step-down,
        // 64dp floor.
        assertEquals("one two three\u2026",
                StudyResourcesPanel.visibleWords("one two three four", 3));
        assertEquals("short", StudyResourcesPanel.visibleWords(" short ", 8));
        assertEquals(24f, StudyResourcesPanel.heroSpFor("Kurzer Begriff", 1f), 0.01f);
        assertEquals(20f, StudyResourcesPanel.heroSpFor(
                "Pressingausloeser erkennen", 1f), 0.01f);
        assertEquals(18f, StudyResourcesPanel.heroSpFor(
                "Verteidigungsverbundverschiebung erkennen", 1f), 0.01f);
        assertTrue(StudyResourcesPanel.heroSpFor("Begriff", 1.85f) < 24f);
        assertEquals(64, StudyResourcesPanel.MIN_TARGET_DP);
    }

    @Test
    public void logStepClipsLongNotes() {
        MapStore kv = new MapStore();
        StringBuilder longNote = new StringBuilder();
        for (int i = 0; i < StudyResources.NOTE_LIMIT + 100; i++) longNote.append("x");
        StudyResources.logStep(kv, "res-1", 0, longNote.toString(), 1_000L);
        List<StudyResources.LogEntry> log = StudyResources.readLog(kv);
        assertEquals(1, log.size());
        assertEquals(StudyResources.NOTE_LIMIT, log.get(0).text.length());
    }

    @Test
    public void logStepRefusesToOverwriteACorruptLog() {
        // J11: logStep used to catch a corrupt value to an empty array, then append
        // and write — so the next "Mark step done" wiped the whole resource log.
        // Now the save is refused and the blob is left untouched.
        MapStore kv = new MapStore();
        StudyResources.logStep(kv, "res-1", 0, "first", 1_000L);
        assertEquals(1, StudyResources.readLog(kv).size());
        String corrupt = "{not json at all";
        kv.put(StudyResources.LOG_KEY, corrupt);
        assertEquals(0, StudyResources.readLog(kv).size()); // reads still fail soft
        StudyResources.logStep(kv, "res-1", 1, "second", 2_000L);
        assertEquals(corrupt, kv.map.get(StudyResources.LOG_KEY)); // nothing dropped
        assertEquals(0, StudyResources.readLog(kv).size());
    }

    @Test
    public void corruptLogReadsAsEmpty() {
        MapStore kv = new MapStore();
        kv.put(StudyResources.LOG_KEY, "{not json at all");
        assertEquals(0, StudyResources.readLog(kv).size());
        kv.put(StudyResources.LOG_KEY, "{\"v\":1}");
        assertEquals(0, StudyResources.readLog(kv).size());
    }

    // ---- stored-key split (4 Dec 2026): LOG_KEY vs StudyLogStore.KEY ----

    @Test
    public void resourceLogWritesToItsOwnKeyAndLeavesTheStudyLogAlone() {
        // The collision: both logs wrote "study.log.v1", so whichever saved last
        // made the other's J11 refuse fire. The resource log now has its own key.
        assertNotEquals(StudyLogStore.KEY, StudyResources.LOG_KEY);
        MapStore kv = new MapStore();
        String studyLog = "{\"v\":1,\"entries\":[{\"id\":\"e1\",\"match\":\"m\",\"videoMs\":60000,\"minute\":1,\"created\":1}]}";
        kv.put(StudyLogStore.KEY, studyLog);
        StudyResources.logStep(kv, "res-1", 0, "read it", 1_000L);
        assertEquals(1, StudyResources.readLog(kv).size());
        assertEquals(studyLog, kv.map.get(StudyLogStore.KEY)); // study log untouched
        assertTrue(kv.map.containsKey(StudyResources.LOG_KEY));
        assertEquals(1, new StudyLogStore(kv).count()); // study log still reads
    }

    @Test
    public void legacyResourceLogMigratesToTheNewKeyByShape() {
        MapStore kv = new MapStore();
        kv.put(StudyResources.LEGACY_LOG_KEY,
                "[{\"resourceId\":\"res-1\",\"step\":0,\"at\":1000,\"text\":\"read it\"},"
                        + "{\"resourceId\":\"res-1\",\"step\":1,\"at\":2000,\"text\":\"\"}]");
        List<StudyResources.LogEntry> log = StudyResources.readLog(kv);
        assertEquals(2, log.size());
        assertEquals("res-1", log.get(0).resourceId);
        assertEquals("read it", log.get(0).text);
        assertEquals("", kv.map.get(StudyResources.LEGACY_LOG_KEY)); // old key freed
        assertFalse(kv.map.get(StudyResources.LOG_KEY).isEmpty());
        // Idempotent: a second read returns the same entries from the new key.
        assertEquals(2, StudyResources.readLog(kv).size());
        assertEquals("", kv.map.get(StudyResources.LEGACY_LOG_KEY));
    }

    @Test
    public void logStepAppendsToAMigratedLegacyLog() {
        MapStore kv = new MapStore();
        kv.put(StudyResources.LEGACY_LOG_KEY,
                "[{\"resourceId\":\"res-1\",\"step\":0,\"at\":1000,\"text\":\"first\"}]");
        StudyResources.logStep(kv, "res-1", 1, "second", 2_000L);
        List<StudyResources.LogEntry> log = StudyResources.readLog(kv);
        assertEquals(2, log.size());
        assertEquals("first", log.get(0).text);
        assertEquals("second", log.get(1).text);
        assertEquals("", kv.map.get(StudyResources.LEGACY_LOG_KEY));
    }

    @Test
    public void migrationMergesLegacyEntriesAheadOfExistingNewKeyEntries() {
        MapStore kv = new MapStore();
        kv.put(StudyResources.LEGACY_LOG_KEY,
                "[{\"resourceId\":\"res-1\",\"step\":0,\"at\":1000,\"text\":\"old\"}]");
        kv.put(StudyResources.LOG_KEY,
                "[{\"resourceId\":\"res-2\",\"step\":0,\"at\":3000,\"text\":\"new\"}]");
        List<StudyResources.LogEntry> log = StudyResources.readLog(kv);
        assertEquals(2, log.size());
        assertEquals("old", log.get(0).text);
        assertEquals("new", log.get(1).text);
        assertEquals("", kv.map.get(StudyResources.LEGACY_LOG_KEY));
    }

    @Test
    public void legacyStudyLogShapeIsLeftUntouchedByMigration() {
        MapStore kv = new MapStore();
        String studyLog = "{\"v\":1,\"entries\":[{\"id\":\"e1\",\"match\":\"m\",\"videoMs\":60000,\"minute\":1,\"created\":1}]}";
        kv.put(StudyResources.LEGACY_LOG_KEY, studyLog);
        assertEquals(0, StudyResources.readLog(kv).size());
        assertEquals(studyLog, kv.map.get(StudyResources.LEGACY_LOG_KEY));
        StudyResources.logStep(kv, "res-1", 0, "note", 1_000L);
        assertEquals(studyLog, kv.map.get(StudyResources.LEGACY_LOG_KEY));
        assertEquals(1, StudyResources.readLog(kv).size());
        assertEquals(1, new StudyLogStore(kv).count());
    }

    @Test
    public void legacyArrayThatIsNotAResourceLogIsLeftUntouched() {
        MapStore kv = new MapStore();
        String notOurs = "[{\"id\":\"e1\",\"match\":\"m\"}]";
        kv.put(StudyResources.LEGACY_LOG_KEY, notOurs);
        assertEquals(0, StudyResources.readLog(kv).size());
        assertEquals(notOurs, kv.map.get(StudyResources.LEGACY_LOG_KEY));
        assertNull(kv.map.get(StudyResources.LOG_KEY)); // nothing written to the new key
    }

    @Test
    public void migrationRefusesWhenTheNewKeyIsCorrupt() {
        // J11: a corrupt blob is never overwritten — not even by a valid migration.
        MapStore kv = new MapStore();
        String legacy = "[{\"resourceId\":\"res-1\",\"step\":0,\"at\":1000,\"text\":\"first\"}]";
        String corrupt = "{not json at all";
        kv.put(StudyResources.LEGACY_LOG_KEY, legacy);
        kv.put(StudyResources.LOG_KEY, corrupt);
        assertEquals(0, StudyResources.readLog(kv).size()); // corrupt reads as empty
        assertEquals(legacy, kv.map.get(StudyResources.LEGACY_LOG_KEY));
        assertEquals(corrupt, kv.map.get(StudyResources.LOG_KEY));
        StudyResources.logStep(kv, "res-1", 1, "second", 2_000L);
        assertEquals(legacy, kv.map.get(StudyResources.LEGACY_LOG_KEY));
        assertEquals(corrupt, kv.map.get(StudyResources.LOG_KEY));
    }
}

