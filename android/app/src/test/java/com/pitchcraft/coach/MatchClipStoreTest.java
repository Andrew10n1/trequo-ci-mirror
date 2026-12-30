package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The clip library (3 Dec 2026): rename, re-tag, search, band filter, sort, nearby events,
 * and the "added" timestamp staying compatible with clips saved before it existed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchClipStoreTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private MatchClipStore.Clip add(MatchClipStore store, String label, int minute) {
        Set<String> ids = new HashSet<>();
        ids.add("e1");
        return store.add(label, "content://video/" + label.hashCode() + minute, minute, ids);
    }

    private JSONArray events(int... minutes) throws Exception {
        JSONArray arr = new JSONArray();
        for (int m : minutes) {
            JSONObject o = new JSONObject();
            o.put("type", "press");
            o.put("team", "us");
            o.put("zone", "middle");
            o.put("minute", m);
            arr.put(o);
        }
        return arr;
    }

    @Test
    public void addStampsAndRoundTripsTheSavedTime() {
        MapStore map = new MapStore();
        MatchClipStore store = new MatchClipStore(map);
        MatchClipStore.Clip saved = add(store, "Their second goal", 63);
        assertTrue(saved.createdAt > 0);
        MatchClipStore reloaded = new MatchClipStore(map);
        assertEquals(saved.createdAt, reloaded.all().get(0).createdAt);
    }

    @Test
    public void clipsSavedBeforeTheTimestampReadBackWithZero() {
        List<MatchClipStore.Clip> parsed = MatchClipStore.parse(
                "{\"clips\":[{\"id\":\"a\",\"uri\":\"content://v\",\"label\":\"Old clip\",\"minute\":63}]}");
        assertEquals(1, parsed.size());
        assertEquals(0, parsed.get(0).createdAt);
        assertEquals("Old clip \u00b7 63:00", MatchClipStore.line(parsed.get(0)));
    }

    @Test
    public void renamePersistsAndRejectsUnknownIds() {
        MapStore map = new MapStore();
        MatchClipStore store = new MatchClipStore(map);
        MatchClipStore.Clip saved = add(store, "Their second goal", 63);
        assertTrue(store.rename(saved.id, "Their equaliser"));
        assertEquals("Their equaliser", new MatchClipStore(map).all().get(0).label);
        assertFalse(store.rename("no-such-id", "Nothing"));
        assertTrue(store.rename(saved.id, ""));
        assertEquals("", new MatchClipStore(map).all().get(0).label);
        assertEquals("Untitled clip \u00b7 63:00", MatchClipStore.line(new MatchClipStore(map).all().get(0)));
    }

    @Test
    public void renameTruncatesToTheLabelLimit() {
        MatchClipStore store = new MatchClipStore(new MapStore());
        MatchClipStore.Clip saved = add(store, "Short", 10);
        StringBuilder longLabel = new StringBuilder();
        for (int i = 0; i < 100; i++) longLabel.append('x');
        assertTrue(store.rename(saved.id, longLabel.toString()));
        assertEquals(MatchClipStore.MAX_LABEL, store.all().get(0).label.length());
    }

    @Test
    public void retimeMovesTheClipAndClampsBelowZero() {
        MatchClipStore store = new MatchClipStore(new MapStore());
        MatchClipStore.Clip saved = add(store, "Counter", 63);
        assertTrue(store.retime(saved.id, 71));
        assertEquals(71, store.all().get(0).minute);
        assertTrue(store.retime(saved.id, -5));
        assertEquals(0, store.all().get(0).minute);
        assertFalse(store.retime("no-such-id", 10));
    }

    @Test
    public void searchIsCaseInsensitiveAndBlankMeansAll() {
        MatchClipStore store = new MatchClipStore(new MapStore());
        add(store, "Their second goal", 63);
        add(store, "Our press", 12);
        add(store, "their equaliser", 71);
        List<MatchClipStore.Clip> all = store.all();
        assertEquals(2, MatchClipStore.search(all, "THEIR").size());
        assertEquals(1, MatchClipStore.search(all, "press").size());
        assertEquals(0, MatchClipStore.search(all, "corner").size());
        assertEquals(3, MatchClipStore.search(all, "").size());
        assertEquals(3, MatchClipStore.search(all, null).size());
    }

    @Test
    public void bandFilterUsesFifteenMinuteBands() {
        MatchClipStore store = new MatchClipStore(new MapStore());
        add(store, "a", 1);
        add(store, "b", 16);
        add(store, "c", 63);
        add(store, "d", 90);
        add(store, "e", 120);
        add(store, "f", 0);
        List<MatchClipStore.Clip> all = store.all();
        assertEquals(1, MatchClipStore.inBand(all, 0).size());
        assertEquals(1, MatchClipStore.inBand(all, 1).size());
        assertEquals(1, MatchClipStore.inBand(all, 4).size());
        assertEquals(2, MatchClipStore.inBand(all, 5).size());
        assertEquals(1, MatchClipStore.inBand(all, -1).size());
        assertEquals("f", MatchClipStore.inBand(all, -1).get(0).label);
    }

    @Test
    public void sortsByMinuteAndByNewest() {
        List<MatchClipStore.Clip> clips = new ArrayList<>();
        clips.add(clip("late", 80, 1000));
        clips.add(clip("early", 5, 2000));
        clips.add(clip("untagged", 0, 3000));
        clips.add(clip("old", 44, 0));
        List<MatchClipStore.Clip> byMinute = MatchClipStore.sortedByMinute(clips);
        assertEquals("untagged", byMinute.get(0).label);
        assertEquals("early", byMinute.get(1).label);
        assertEquals("old", byMinute.get(2).label);
        assertEquals("late", byMinute.get(3).label);
        List<MatchClipStore.Clip> newest = MatchClipStore.sortedNewest(clips);
        assertEquals("untagged", newest.get(0).label);
        assertEquals("early", newest.get(1).label);
        assertEquals("late", newest.get(2).label);
        assertEquals("old", newest.get(3).label);
    }

    private MatchClipStore.Clip clip(String label, int minute, long createdAt) {
        MatchClipStore.Clip c = new MatchClipStore.Clip();
        c.id = label;
        c.label = label;
        c.uri = "content://video/" + label;
        c.minute = minute;
        c.createdAt = createdAt;
        return c;
    }

    @Test
    public void nearbyEventsAreNearestFirstWithinFiveMinutes() throws Exception {
        JSONArray log = events(60, 61, 63, 70, 0);
        List<MatchDataReport.Event> near = MatchClipStore.nearby(log, 63);
        assertEquals(3, near.size());
        assertEquals(63, near.get(0).minute);
        assertEquals(61, near.get(1).minute);
        assertEquals(60, near.get(2).minute);
        assertTrue(MatchClipStore.nearby(log, 0).isEmpty());
        assertTrue(MatchClipStore.nearby(null, 63).isEmpty());
    }

    @Test
    public void storeCapsAtThreeHundredClips() {
        MatchClipStore store = new MatchClipStore(new MapStore());
        Set<String> ids = new HashSet<>();
        ids.add("e1");
        for (int i = 0; i < MatchClipStore.MAX_CLIPS; i++) {
            assertNotNull(store.add("clip " + i, "content://video/" + i, i % 90, ids));
        }
        assertNull(store.add("one too many", "content://video/overflow", 10, ids));
        assertEquals(MatchClipStore.MAX_CLIPS, store.count());
    }

    // ---- Tags, self-marks and set-piece routines (audit-fixes-practice) ----

    private MatchClipStore.Clip savedClip(MatchClipStore store) {
        MatchClipStore.Clip c = store.add("Test clip", "content://clip/1", 18, new HashSet<String>(Arrays.asList("ev-1")));
        assertNotNull(c);
        return c;
    }

    @Test
    public void tagsRoundTrip() {
        MapStore kv = new MapStore();
        MatchClipStore store = new MatchClipStore(kv);
        MatchClipStore.Clip c = savedClip(store);
        assertTrue(store.updateTags(c.id, "set-piece", "statsbomb:8658:677", 12_000, 48_000));
        MatchClipStore.Clip back = store.all().get(0);
        assertEquals("set-piece", back.phase);
        assertEquals("statsbomb:8658:677", back.eventId);
        assertEquals(12_000, back.startMs);
        assertEquals(48_000, back.endMs);
    }

    @Test
    public void unknownPhaseIsUntaggedAndABackwardsWindowClears() {
        MapStore kv = new MapStore();
        MatchClipStore store = new MatchClipStore(kv);
        MatchClipStore.Clip c = savedClip(store);
        assertTrue(store.updateTags(c.id, "not-a-phase", "ev-9", 48_000, 12_000));
        MatchClipStore.Clip back = store.all().get(0);
        assertEquals("", back.phase);
        assertEquals("ev-9", back.eventId);
        assertEquals(48_000, back.startMs);
        assertEquals(0, back.endMs);
        assertFalse(store.updateTags("no-such-id", "set-piece", "", 0, 0));
    }

    @Test
    public void selfMarkRoundTripsAndClamps() {
        MapStore kv = new MapStore();
        MatchClipStore store = new MatchClipStore(kv);
        MatchClipStore.Clip c = savedClip(store);
        assertTrue(store.saveSelfMark(c.id, "They pressed the trigger.", 3));
        MatchClipStore.Clip back = store.all().get(0);
        assertEquals("They pressed the trigger.", back.guidedAnswer);
        assertEquals(3, back.selfMark);
        assertTrue(store.saveSelfMark(c.id, "x", 9));
        assertEquals(4, store.all().get(0).selfMark);
        assertTrue(store.saveSelfMark(c.id, "x", -5));
        assertEquals(-1, store.all().get(0).selfMark);
    }

    @Test
    public void routineRoundTripsAndRejectsUnknownValues() {
        MapStore kv = new MapStore();
        MatchClipStore store = new MatchClipStore(kv);
        MatchClipStore.Clip c = savedClip(store);
        assertTrue(store.updateRoutine(c.id, "near-post", "Mandzukic", "The near-post run beats the zonal line.",
                "keep", "It worked — France 1-0."));
        MatchClipStore.Clip back = store.all().get(0);
        assertEquals("near-post", back.routineDelivery);
        assertEquals("Mandzukic", back.routineTarget);
        assertEquals("keep", back.routineVerdict);
        assertEquals("It worked — France 1-0.", back.routineReason);
        assertTrue(store.updateRoutine(c.id, "long", "x", "y", "maybe", "z"));
        MatchClipStore.Clip back2 = store.all().get(0);
        assertEquals("", back2.routineDelivery);
        assertEquals("", back2.routineVerdict);
    }

    @Test
    public void inPhaseCollectsAcrossMatchesAndUntaggedIsItsOwnCollection() {
        MatchClipStore.Clip a = new MatchClipStore.Clip(); a.phase = "set-piece";
        MatchClipStore.Clip b = new MatchClipStore.Clip(); b.phase = "in-possession";
        MatchClipStore.Clip c = new MatchClipStore.Clip(); c.phase = "";
        List<MatchClipStore.Clip> all = Arrays.asList(a, b, c);
        assertEquals(1, MatchClipStore.inPhase(all, "set-piece").size());
        assertEquals(1, MatchClipStore.inPhase(all, "").size());
        assertFalse(MatchClipStore.inPhase(all, "not-a-phase").isEmpty()); // unknown reads as untagged
        assertEquals(0, MatchClipStore.inPhase(all, "attacking-transition").size());
    }

    @Test
    public void openSeekPrefersTheInPointOverTheMinute() {
        MatchClipStore.Clip c = new MatchClipStore.Clip();
        c.minute = 18; c.startMs = 12_000;
        assertEquals(12_000, MatchClipStore.openSeekMs(c));
        c.startMs = 0;
        assertEquals(18 * 60_000L, MatchClipStore.openSeekMs(c));
        c.minute = 0;
        assertEquals(0, MatchClipStore.openSeekMs(c));
        assertEquals(0, MatchClipStore.openSeekMs(null));
    }

    @Test
    public void clipsWrittenBeforeTagsStillParse() {
        MapStore kv = new MapStore();
        kv.put(MatchClipStore.KEY, "{\"v\":1,\"clips\":[{\"id\":\"old-1\",\"label\":\"Old\",\"uri\":\"content://old\",\"minute\":63,\"added\":0,\"match\":[]}]}");
        MatchClipStore.Clip back = new MatchClipStore(kv).all().get(0);
        assertEquals("", back.phase);
        assertEquals("", back.eventId);
        assertEquals(0, back.startMs);
        assertEquals("", back.guidedAnswer);
        assertEquals(-1, back.selfMark);
        assertEquals("", back.routineDelivery);
        assertEquals("", back.routineVerdict);
    }

    @Test
    public void tagAndRoutineWritesRefuseACorruptBlob() {
        MapStore kv = new MapStore();
        kv.put(MatchClipStore.KEY, "{not json");
        MatchClipStore store = new MatchClipStore(kv);
        assertFalse(store.updateTags("x", "set-piece", "", 0, 0));
        assertFalse(store.saveSelfMark("x", "answer", 2));
        assertFalse(store.updateRoutine("x", "near-post", "t", "l", "", ""));
        assertNull(store.add("x", "content://x", 0, new HashSet<String>()));
        assertEquals("{not json", kv.get(MatchClipStore.KEY, ""));
    }
}
