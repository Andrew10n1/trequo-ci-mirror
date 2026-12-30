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
 * Study-log persistence: entries stay with their own study match, read back in video-time
 * order for the overlay, and a corrupt store reads as empty rather than crashing.
 * Not run here: no Android SDK in this environment, so these are written, not executed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyLogStoreTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static CustomEventTypeStore.EventType type(String name, int colour, String symbol) {
        CustomEventTypeStore.EventType t = new CustomEventTypeStore.EventType();
        t.id = "t-" + name;
        t.name = name;
        t.colour = colour;
        t.symbol = symbol;
        return t;
    }

    private static final CustomEventTypeStore.EventType PRESSING =
            type("pressing trigger", 0xFFFFB03D, "P");

    @Test
    public void entriesStayWithTheirOwnMatch() {
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        store.add("match-a", "vid-a", PRESSING, 0.7f, 0.3f, 3_780_000L, 63, "");
        store.add("match-b", "vid-b", PRESSING, 0.2f, 0.8f, 1_200_000L, 20, "");
        List<StudyLogStore.Entry> a = store.forMatch("match-a");
        assertEquals(1, a.size());
        assertEquals("match-a", a.get(0).matchId);
        assertEquals(0, store.forMatch("unknown-match").size());
        assertEquals(0, store.forMatch("").size());
    }

    @Test
    public void entriesReadBackInVideoTimeOrderWithUnknownTimeLast() {
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        store.add("m", "v", PRESSING, 0.5f, 0.5f, -1, 0, "no clock");
        store.add("m", "v", PRESSING, 0.5f, 0.5f, 3_780_000L, 63, "");
        store.add("m", "v", PRESSING, 0.5f, 0.5f, 1_200_000L, 20, "");
        List<StudyLogStore.Entry> entries = store.forMatch("m");
        assertEquals(3, entries.size());
        assertEquals(1_200_000L, entries.get(0).videoMs);
        assertEquals(3_780_000L, entries.get(1).videoMs);
        assertEquals(-1, entries.get(2).videoMs);
        assertEquals(-1, StudyLogStore.seekMs(entries.get(2)));
        assertEquals(1_200_000L, StudyLogStore.seekMs(entries.get(0)));
    }

    @Test
    public void entryCarriesPitchPositionTimeAndTypeSnapshot() {
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        StudyLogStore.Entry saved = store.add("m", "vid-1", PRESSING, 0.72f, 0.31f, 3_780_000L, 63, "cutback");
        assertNotNull(saved);
        assertEquals(0.72f, saved.x, 0.001f);
        assertEquals(0.31f, saved.y, 0.001f);
        assertEquals(3_780_000L, saved.videoMs);
        assertEquals(63, saved.matchMinute);
        assertEquals("pressing trigger", saved.typeName);
        assertEquals("vid-1", saved.youtubeVideoId);
        assertTrue(StudyLogStore.line(saved).contains("63'"));
        assertTrue(StudyLogStore.line(saved).contains("pressing trigger"));
        assertTrue(StudyLogStore.line(saved).contains("63:00"));
    }

    @Test
    public void outOfRangePositionsAndLabelsAreClampedNotRejected() {
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        StudyLogStore.Entry saved = store.add("m", "v", PRESSING, 1.5f, -0.4f, 60_000L, 1,
                "this label is far too long to keep in full and must be cut");
        assertNotNull(saved);
        assertEquals(1f, saved.x, 0.001f);
        assertEquals(0f, saved.y, 0.001f);
        assertEquals(StudyLogStore.MAX_LABEL, saved.label.length());
    }

    @Test
    public void addRefusesAnEntryWithNoMatchOrNoType() {
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        assertNull(store.add("", "v", PRESSING, 0.5f, 0.5f, 0, 1, ""));
        assertNull(store.add("m", "v", null, 0.5f, 0.5f, 0, 1, ""));
        assertEquals(0, store.count());
    }

    @Test
    public void removeDeletesOnlyThatEntry() {
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        StudyLogStore.Entry first = store.add("m", "v", PRESSING, 0.5f, 0.5f, 60_000L, 1, "");
        store.add("m", "v", PRESSING, 0.6f, 0.6f, 120_000L, 2, "");
        store.remove(first.id);
        assertEquals(1, store.count());
        assertEquals(120_000L, store.forMatch("m").get(0).videoMs);
        store.remove("no-such-id");
        assertEquals(1, store.count());
    }

    @Test
    public void corruptStoreReadsAsAnEmptyLog() {
        MapStore kv = new MapStore();
        kv.put(StudyLogStore.KEY, "{not json at all");
        StudyLogStore store = new StudyLogStore(kv);
        assertEquals(0, store.count());
        assertEquals(0, store.forMatch("m").size());
    }

    @Test
    public void addAndRemoveRefuseToOverwriteACorruptLog() {
        // J11: parse() used to read a corrupt log as empty, so the next add wrote back
        // only the new entry and dropped the whole log. Now the write is refused and
        // the blob is left untouched.
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        store.add("m", "v", PRESSING, 0.5f, 0.5f, 60_000L, 1, "first");
        assertEquals(1, store.count());
        String corrupt = "{not json at all";
        kv.put(StudyLogStore.KEY, corrupt);
        assertEquals(0, store.count()); // reads still fail soft, as before
        assertNull(store.add("m", "v", PRESSING, 0.6f, 0.6f, 120_000L, 2, "second"));
        assertEquals(corrupt, kv.map.get(StudyLogStore.KEY)); // nothing dropped
        store.remove("no-such-id");
        assertEquals(corrupt, kv.map.get(StudyLogStore.KEY)); // remove refuses too
        // A valid object with no "entries" key, or a non-array "entries", is corrupt
        // the same way; a well-formed empty list is not corruption.
        kv.put(StudyLogStore.KEY, "{\"v\":1,\"sessions\":[]}");
        assertNull(store.add("m", "v", PRESSING, 0.6f, 0.6f, 120_000L, 2, "second"));
        assertEquals("{\"v\":1,\"sessions\":[]}", kv.map.get(StudyLogStore.KEY));
        kv.put(StudyLogStore.KEY, "{\"v\":1,\"entries\":[]}");
        assertNotNull(store.add("m", "v", PRESSING, 0.6f, 0.6f, 120_000L, 2, "second"));
        assertEquals(1, store.count());
    }

    @Test
    public void nonNumericCoordinatesParseAsZeroInsteadOfNaN() {
        // J13: optDouble returns NaN for a present-but-non-numeric value and the [0,1]
        // clamp does not remove it — a NaN marker is drawn nowhere, can never be
        // tapped, yet still counts in the totals.
        MapStore kv = new MapStore();
        kv.put(StudyLogStore.KEY, "{\"v\":1,\"entries\":["
                + "{\"id\":\"e1\",\"match\":\"m\",\"x\":\"abc\",\"y\":\"def\","
                + "\"videoMs\":60000,\"minute\":1,\"created\":1}]}");
        List<StudyLogStore.Entry> entries = new StudyLogStore(kv).forMatch("m");
        assertEquals(1, entries.size());
        assertEquals(0f, entries.get(0).x, 0f);
        assertEquals(0f, entries.get(0).y, 0f);
        assertTrue(Float.isFinite(entries.get(0).x));
        assertTrue(Float.isFinite(entries.get(0).y));
    }

    @Test
    public void nonFiniteTapCoordinatesAreStoredAsZero() {
        // J13, symmetry with parse(): add() clamps the same way, so a NaN tap never
        // reaches the store.
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        StudyLogStore.Entry saved = store.add("m", "v", PRESSING, Float.NaN, Float.POSITIVE_INFINITY,
                60_000L, 1, "");
        assertNotNull(saved);
        assertEquals(0f, saved.x, 0f);
        assertEquals(0f, saved.y, 0f);
        StudyLogStore.Entry back = store.forMatch("m").get(0);
        assertEquals(0f, back.x, 0f);
        assertEquals(0f, back.y, 0f);
    }

    @Test
    public void currentStudyMatchRoundTripsAndClears() {
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        assertNull(store.current());
        StudyLogStore.StudyMatch match = new StudyLogStore.StudyMatch("sb-1", "Arsenal v City", "dQw4w9WgXcQ", 45_000L);
        store.setCurrent(match);
        StudyLogStore.StudyMatch back = store.current();
        assertNotNull(back);
        assertEquals("sb-1", back.id);
        assertEquals("Arsenal v City", back.title);
        assertEquals("dQw4w9WgXcQ", back.youtubeVideoId);
        assertEquals(45_000L, back.kickoffOffsetMs);
        store.clearCurrent();
        assertNull(store.current());
    }

    @Test
    public void corruptCurrentMatchReadsAsNone() {
        MapStore kv = new MapStore();
        kv.put(StudyLogStore.CURRENT_KEY, "{broken");
        assertNull(new StudyLogStore(kv).current());
    }

    // ---- stored-key split (4 Dec 2026): StudyLogStore.KEY vs StudyResources.LOG_KEY ----

    @Test
    public void bothLogsSaveIndependently() {
        // The collision: both logs wrote "study.log.v1", so whichever saved last
        // made the other's J11 refuse fire and the other log could not save at all.
        // Now each log has its own key and neither read sees the other's data.
        assertNotEquals(StudyLogStore.KEY, StudyResources.LOG_KEY);
        MapStore kv = new MapStore();
        StudyLogStore store = new StudyLogStore(kv);
        assertNotNull(store.add("m", "v", PRESSING, 0.5f, 0.5f, 60_000L, 1, "first"));
        StudyResources.logStep(kv, "res-1", 0, "read it", 1_000L);
        assertEquals(1, store.count());
        assertEquals(1, StudyResources.readLog(kv).size());
        assertEquals("m", store.forMatch("m").get(0).matchId);
        assertEquals("res-1", StudyResources.readLog(kv).get(0).resourceId);
        assertTrue(kv.map.get(StudyLogStore.KEY).contains("\"entries\""));
        assertTrue(kv.map.get(StudyResources.LOG_KEY).contains("resourceId"));
    }

    @Test
    public void studyLogAddMigratesAStrandedResourceLogInsteadOfRefusing() {
        // Before the split, a resource log under the shared key made add() refuse
        // (J11: the array is not a {"entries":...} object). Now the stranded
        // resource entries move to their own key and the add goes through.
        MapStore kv = new MapStore();
        kv.put(StudyLogStore.KEY,
                "[{\"resourceId\":\"res-1\",\"step\":0,\"at\":1000,\"text\":\"read it\"}]");
        StudyLogStore store = new StudyLogStore(kv);
        assertNotNull(store.add("m", "v", PRESSING, 0.5f, 0.5f, 60_000L, 1, "first"));
        assertEquals(1, store.count());
        List<StudyResources.LogEntry> moved = StudyResources.readLog(kv);
        assertEquals(1, moved.size());
        assertEquals("res-1", moved.get(0).resourceId);
        assertEquals("read it", moved.get(0).text);
    }

    @Test
    public void studyLogReadMigratesAStrandedResourceLog() {
        MapStore kv = new MapStore();
        kv.put(StudyLogStore.KEY,
                "[{\"resourceId\":\"res-1\",\"step\":0,\"at\":1000,\"text\":\"read it\"}]");
        StudyLogStore store = new StudyLogStore(kv);
        assertEquals(0, store.count()); // no study entries in the stranded value
        assertEquals(1, StudyResources.readLog(kv).size()); // resource entries survive
        assertEquals("", kv.map.get(StudyLogStore.KEY)); // shared key freed by the read
    }

    @Test
    public void emptyLegacyArrayNoLongerBlocksTheStudyLog() {
        // "[]" under the shared key is a resource-shaped (empty) log; before the
        // split it made parseStrict return null and every add refuse.
        MapStore kv = new MapStore();
        kv.put(StudyLogStore.KEY, "[]");
        StudyLogStore store = new StudyLogStore(kv);
        assertNotNull(store.add("m", "v", PRESSING, 0.5f, 0.5f, 60_000L, 1, "first"));
        assertEquals(1, store.count());
    }

    @Test
    public void studyLogRemoveDoesNotWipeAStrandedResourceLog() {
        MapStore kv = new MapStore();
        kv.put(StudyLogStore.KEY,
                "[{\"resourceId\":\"res-1\",\"step\":0,\"at\":1000,\"text\":\"read it\"}]");
        StudyLogStore store = new StudyLogStore(kv);
        store.remove("no-such-id"); // must migrate first, not refuse on the array
        assertEquals(1, StudyResources.readLog(kv).size());
        assertEquals("read it", StudyResources.readLog(kv).get(0).text);
    }
}

