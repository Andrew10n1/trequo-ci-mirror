package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Saved study matches: round-trip, replace-by-id, remove, and a corrupt store that reads
 * as empty but is never overwritten by the next save (J11, the F6 wipe class).
 * Not run here: no Android SDK in this environment, so these are written, not executed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudySessionStoreTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static StudySession session(String id, String home, String away) {
        StudySession s = new StudySession();
        s.id = id;
        s.homeTeam = home;
        s.awayTeam = away;
        s.videoId = "vid-" + id;
        return s;
    }

    @Test
    public void saveRoundTripsAndReplacesTheSameId() {
        MapStore kv = new MapStore();
        StudySessionStore store = new StudySessionStore(kv);
        assertTrue(store.save(session("s1", "France", "Croatia")));
        assertTrue(store.save(session("s2", "Arsenal", "City")));
        assertEquals(2, store.count());
        assertEquals("France v Croatia", store.load("s1").title());
        // Saving the same id again replaces it instead of duplicating it.
        StudySession updated = session("s1", "France", "Croatia");
        updated.focusTeam = "Croatia";
        assertTrue(store.save(updated));
        assertEquals(2, store.count());
        assertEquals("Croatia", store.load("s1").focusTeam);
        assertNull(store.load("no-such-id"));
    }

    @Test
    public void saveRefusesBadInput() {
        MapStore kv = new MapStore();
        StudySessionStore store = new StudySessionStore(kv);
        assertFalse(store.save(null));
        StudySession noId = new StudySession();
        assertFalse(store.save(noId));
        assertEquals(0, store.count());
    }

    @Test
    public void removeDeletesOnlyThatSession() {
        MapStore kv = new MapStore();
        StudySessionStore store = new StudySessionStore(kv);
        store.save(session("s1", "France", "Croatia"));
        store.save(session("s2", "Arsenal", "City"));
        store.remove("s1");
        assertEquals(1, store.count());
        assertEquals("s2", store.load("s2").id);
        store.remove("no-such-id");
        assertEquals(1, store.count());
    }

    @Test
    public void corruptStoreReadsAsEmpty() {
        MapStore kv = new MapStore();
        kv.put(StudySessionStore.KEY, "{not json at all");
        StudySessionStore store = new StudySessionStore(kv);
        assertEquals(0, store.count());
        assertNull(store.load("s1"));
    }

    @Test
    public void saveAndRemoveRefuseToOverwriteACorruptBlob() {
        // J11: parse() used to read a corrupt value as an empty list, so the next save
        // wrote back only the new session and dropped every saved study match. Now the
        // save is refused and the blob is left untouched.
        MapStore kv = new MapStore();
        StudySessionStore store = new StudySessionStore(kv);
        assertTrue(store.save(session("s1", "France", "Croatia")));
        assertTrue(store.save(session("s2", "Arsenal", "City")));
        assertEquals(2, store.count());
        String corrupt = "{not json at all";
        kv.put(StudySessionStore.KEY, corrupt);
        assertEquals(0, store.count()); // reads still fail soft, as before
        assertFalse(store.save(session("s3", "Spain", "Italy")));
        assertEquals(corrupt, kv.map.get(StudySessionStore.KEY)); // nothing dropped
        store.remove("s1");
        assertEquals(corrupt, kv.map.get(StudySessionStore.KEY)); // remove refuses too
        // A valid object with no "sessions" key, or a non-array "sessions", is corrupt
        // the same way; a well-formed empty list is not corruption.
        kv.put(StudySessionStore.KEY, "{\"v\":1,\"entries\":[]}");
        assertFalse(store.save(session("s3", "Spain", "Italy")));
        assertEquals("{\"v\":1,\"entries\":[]}", kv.map.get(StudySessionStore.KEY));
        kv.put(StudySessionStore.KEY, "{\"v\":1,\"sessions\":\"nope\"}");
        assertFalse(store.save(session("s3", "Spain", "Italy")));
        assertEquals("{\"v\":1,\"sessions\":\"nope\"}", kv.map.get(StudySessionStore.KEY));
        kv.put(StudySessionStore.KEY, "{\"v\":1,\"sessions\":[]}");
        assertTrue(store.save(session("s3", "Spain", "Italy")));
        assertEquals(1, store.count());
    }
}
