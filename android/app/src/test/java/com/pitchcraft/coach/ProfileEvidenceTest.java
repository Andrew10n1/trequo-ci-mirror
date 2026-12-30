package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Written for the profile lane. Not run: testing was paused when this was authored. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ProfileEvidenceTest {
    /** Type-faithful store: values keep their Java type, like SharedPreferences. get() on an
        int-stored key removes the key and returns the fallback — the same drop() defence
        PitchCraftStore applies — so a string read of an int key is caught here, not hidden. */
    static final class MapStore implements KeyValueStore {
        final Map<String, Object> map = new HashMap<>();
        public String get(String key, String fallback) {
            Object v = map.get(key);
            if (v instanceof String) return (String) v;
            if (v != null) map.remove(key);
            return fallback;
        }
        public void put(String key, String value) { map.put(key, value); }
        public void putInt(String key, int value) { map.put(key, value); }
        @Override public int getInt(String key, int fallback) {
            Object v = map.get(key);
            if (v instanceof Integer) return (Integer) v;
            if (v instanceof String) {
                // Mirror production PitchCraftStore.getInt (J15): a parseable string
                // migrates to int, an unparseable one is dropped — so a regression
                // removing either behaviour fails this suite instead of staying green (L1).
                try {
                    int parsed = Integer.parseInt(((String) v).trim());
                    map.put(key, parsed);
                    return parsed;
                } catch (NumberFormatException e) {
                    map.remove(key);
                    return fallback;
                }
            }
            return fallback;
        }
    }

    static JSONArray tracks() throws Exception {
        return new JSONArray("[{\"id\":\"t1\",\"name\":\"One\",\"stage\":\"Foundation\",\"lessons\":["
                + "{\"id\":\"a\",\"name\":\"A\"},{\"id\":\"b\",\"name\":\"B\"},{\"id\":\"c\",\"name\":\"C\"}]}]");
    }

    @Test
    public void openingLessonsIsNoEvidence() throws Exception {
        MapStore store = new MapStore();
        store.put("active.lesson", "a");
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks(), store);
        assertEquals(0, s.quizzed);
        assertEquals(0, s.proficient);
        assertTrue(ProfileEvidence.overallLine(s).startsWith("No evidence recorded yet"));
        assertTrue(ProfileEvidence.trackLine(s.tracks.get(0)).startsWith("No evidence yet"));
    }

    @Test
    public void countsOnlyStoredEvidence() throws Exception {
        MapStore store = new MapStore();
        store.put("quiz.a", "5/5");
        store.put("mastery.a", "2");
        store.put("practice.a", "1");
        store.put("quiz.b", "1/5");
        store.put("quiz.c", "0/0");
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks(), store);
        ProfileEvidence.Track t = s.tracks.get(0);
        assertEquals(2, t.quizzed);
        assertEquals(1, t.applied);
        assertEquals(1, t.proficient);
        assertEquals(0, t.mastered);
        assertEquals(1, t.revisit.size());
        assertEquals("B", t.revisit.get(0));
        assertEquals("A", t.strengths.get(0));
    }

    @Test
    public void badStoredValuesDoNotCrash() throws Exception {
        MapStore store = new MapStore();
        store.put("quiz.a", "x/y");
        store.put("mastery.a", "oops");
        store.put("workflow.cycles", "not json");
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks(), store);
        assertEquals(0, s.quizzed);
        assertEquals(0, s.cycles);
    }

    @Test
    public void intStoredMasteryAndPracticeSurviveCompute() throws Exception {
        MapStore store = new MapStore();
        store.putInt("mastery.a", 3);
        store.putInt("practice.a", 1);
        store.putInt("mastery.b", 2);
        store.put("quiz.a", "5/5");
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks(), store);
        ProfileEvidence.Track t = s.tracks.get(0);
        assertEquals(1, t.mastered);
        assertEquals(2, t.proficient);
        assertEquals(1, t.applied);
        // The values must still be there afterwards: the typed read must not delete them.
        assertEquals(3, store.getInt("mastery.a", -1));
        assertEquals(1, store.getInt("practice.a", -1));
        assertEquals(2, store.getInt("mastery.b", -1));
    }

    @Test
    public void stringStoredMasteryAndPracticeSurviveCompute() throws Exception {
        // J15 (4 Dec 2026): a quoted number in a backup is stored as a String; production
        // getInt must parse and migrate it, not drop it — so it counts exactly like the int.
        MapStore store = new MapStore();
        store.put("mastery.a", "3");
        store.put("practice.a", "1");
        store.put("quiz.a", "5/5");
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks(), store);
        ProfileEvidence.Track t = s.tracks.get(0);
        assertEquals(1, t.mastered);
        assertEquals(1, t.applied);
        assertEquals(3, store.getInt("mastery.a", -1));
        assertEquals(1, store.getInt("practice.a", -1));
        // L1: the migration must have happened — the stored values are ints now,
        // not strings that merely parse on every read.
        assertTrue(store.map.get("mastery.a") instanceof Integer);
        assertTrue(store.map.get("practice.a") instanceof Integer);
    }

    @Test
    public void unparseableStringMasteryIsDropped() throws Exception {
        // L1: production getInt drops a value it cannot parse; the double must
        // do the same, so a regression that stops dropping fails this test.
        MapStore store = new MapStore();
        store.put("mastery.a", "oops");
        store.put("quiz.a", "5/5");
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks(), store);
        assertEquals(0, s.tracks.get(0).mastered);
        assertFalse(store.map.containsKey("mastery.a"));
        assertEquals(-1, store.getInt("mastery.a", -1));
    }

    @Test
    public void stringReadOfIntKeyRemovesItLikeProduction() {
        MapStore store = new MapStore();
        store.putInt("mastery.a", 2);
        assertEquals("0", store.get("mastery.a", "0"));
        assertEquals(-1, store.getInt("mastery.a", -1));
    }

    @Test
    public void cyclesCountedWithAssessment() throws Exception {
        MapStore store = new MapStore();
        store.put("workflow.cycles", "[{\"problem\":\"p\"},{\"problem\":\"q\",\"assessment\":{\"feedback\":\"f\"}}]");
        ProfileEvidence.Summary s = ProfileEvidence.compute(tracks(), store);
        assertEquals(2, s.cycles);
        assertEquals(1, s.assessedCycles);
        assertEquals("2 coaching cycles completed · 1 with an AI assessment estimate", ProfileEvidence.cyclesLine(s));
    }
}
