package com.pitchcraft.coach;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ClipPlaylistTest {

    private static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();

        @Override public String get(String key, String fallback) {
            return map.containsKey(key) ? map.get(key) : fallback;
        }

        @Override public void put(String key, String value) {
            map.put(key, value);
        }
    }

    private static StatsBombStore.Event event(int index, int minute, int second, String type,
                                              String team, String outcome, String pattern) {
        StatsBombStore.Event e = new StatsBombStore.Event();
        e.id = "e" + index;
        e.index = index;
        e.minute = minute;
        e.second = second;
        e.type = type;
        e.team = team;
        e.outcome = outcome == null ? "" : outcome;
        e.playPattern = pattern == null ? "" : pattern;
        return e;
    }

    private static StatsBombStore.Match match() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.id = 8658L;
        m.events.add(event(1, 1, 0, "Pass", "France", "Complete", "Regular Play"));
        m.events.add(event(2, 18, 0, "Shot", "France", "Goal", "Regular Play"));
        m.events.add(event(3, 27, 0, "Shot", "Croatia", "Goal", "Regular Play"));
        m.events.add(event(4, 33, 0, "Pressure", "Croatia", "", "Regular Play"));
        m.events.add(event(5, 40, 0, "Ball Recovery", "France", "", "Regular Play"));
        m.events.add(event(6, 40, 10, "Shot", "France", "Saved", "Regular Play"));
        m.events.add(event(7, 60, 0, "Shot", "Croatia", "Saved", "From Corner"));
        return m;
    }

    @Test public void seedKeepsMatchOrderAndOnlyTypesTheDataContains() {
        List<ClipPlaylist.Clip> clips = ClipPlaylist.seed(match(), 10);
        assertEquals(5, clips.size());
        assertEquals(ClipPlaylist.KIND_GOAL, clips.get(0).kind);
        assertEquals(ClipPlaylist.KIND_PRESS, clips.get(1).kind);
        assertEquals(ClipPlaylist.KIND_TRANSITION, clips.get(2).kind);
        assertEquals(ClipPlaylist.KIND_CHANCE, clips.get(3).kind);
        assertEquals(ClipPlaylist.KIND_SET_PIECE, clips.get(4).kind);
        assertTrue(clips.get(0).startMs >= 0);
        assertEquals(18 * 60_000L + 6_000L, clips.get(0).endMs);
        assertTrue(clips.get(0).purpose.contains("finish"));
    }

    @Test public void aTypeMissingFromTheDataSeedsNothing() {
        StatsBombStore.Match m = new StatsBombStore.Match();
        m.id = 1L;
        m.events.add(event(1, 5, 0, "Pass", "A", "Complete", "Regular Play"));
        assertTrue(ClipPlaylist.seed(m, 10).isEmpty());
        assertTrue(ClipPlaylist.seed(null, 10).isEmpty());
        assertTrue(ClipPlaylist.seed(match(), 0).isEmpty());
    }

    @Test public void theLimitKeepsTheFirstMomentsAndNeverExceedsTheCap() {
        assertEquals(2, ClipPlaylist.seed(match(), 2).size());
        assertTrue(ClipPlaylist.seed(match(), 999).size() <= ClipPlaylist.MAX_CLIPS);
    }

    @Test public void jsonRoundTripKeepsEveryClipAndDropsBlankOnes() throws Exception {
        List<ClipPlaylist.Clip> seeded = ClipPlaylist.seed(match(), 3);
        JSONObject json = ClipPlaylist.toJson("First clips", "In match order.", seeded);
        List<ClipPlaylist.Clip> back = ClipPlaylist.parseClips(json);
        assertEquals(3, back.size());
        assertEquals(seeded.get(0).label, back.get(0).label);
        assertEquals(seeded.get(0).startMs, back.get(0).startMs);
        assertEquals("First clips", json.optString("name"));

        JSONObject bad = new JSONObject().put("clips", new org.json.JSONArray().put(new JSONObject()));
        assertTrue(ClipPlaylist.parseClips(bad).isEmpty());
    }

    @Test public void seedIfEmptyStoresOnceAndNeverOverwritesTheLearner() {
        MapStore store = new MapStore();
        List<ClipPlaylist.Clip> first = ClipPlaylist.seedIfEmpty(store, match(), 10);
        assertEquals(5, first.size());
        assertNotNull(store.map.get(ClipPlaylist.storeKey(8658L)));
        assertEquals(5, ClipPlaylist.load(store, 8658L).size());

        List<ClipPlaylist.Clip> edited = ClipPlaylist.load(store, 8658L);
        edited.remove(0);
        assertTrue(ClipPlaylist.save(store, 8658L, "My sequence", "Start with the press.", edited));
        assertEquals(4, ClipPlaylist.load(store, 8658L).size());
        assertEquals(4, ClipPlaylist.seedIfEmpty(store, match(), 10).size());
        assertEquals("My sequence", ClipPlaylist.loadName(store, 8658L));
    }

    @Test public void corruptStorageReadsAsEmptyAndBadWritesAreRefused() {
        MapStore store = new MapStore();
        store.put(ClipPlaylist.storeKey(8658L), "not json");
        assertTrue(ClipPlaylist.load(store, 8658L).isEmpty());
        assertEquals("Clips", ClipPlaylist.loadName(store, 8658L));
        assertFalse(ClipPlaylist.save(null, 8658L, "x", "y", null));
        assertFalse(ClipPlaylist.save(store, 0L, "x", "y", null));
    }

    @Test public void chipsReadLikeAMatchSheetAndSpeakTheClip() {
        List<ClipPlaylist.Clip> clips = ClipPlaylist.seedIfEmpty(new MapStore(), match(), 10);
        ClipPlaylist.Clip first = clips.get(0);
        assertEquals(first.minute + "\u2032 " + Character.toUpperCase(first.kind.charAt(0)) + first.kind.substring(1),
                ClipPlaylist.chipLabel(first));
        assertTrue(ClipPlaylist.spokenLabel(first).startsWith("Clip: " + first.kind + " in minute " + first.minute));
        assertTrue("a blank label adds no dangling comma", !ClipPlaylist.spokenLabel(first).endsWith(","));

        ClipPlaylist.Clip blank = new ClipPlaylist.Clip();
        blank.minute = 7;
        assertEquals("7\u2032 Clip", ClipPlaylist.chipLabel(blank));
        assertEquals("7", ClipPlaylist.spokenLabel(blank).replaceAll("^\\D*(\\d+).*$", "$1"));
        assertEquals("", ClipPlaylist.chipLabel(null));
    }
}
