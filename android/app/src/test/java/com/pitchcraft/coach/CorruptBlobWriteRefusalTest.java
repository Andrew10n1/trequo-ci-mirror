package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/**
 * K13–K15 (Job D deep bug scan, 4 Dec 2026): the J11 corrupt-blob wipe class, 6th/7th/8th
 * instances. A corrupt stored blob used to read as empty, so the next write overwrote it
 * with only the new entry — wiping the retrieval log (K13), all other drills' notes (K14,
 * while reporting success), or the lesson's other reading notes (K15). Each writer now
 * validates before overwriting and refuses the write when the stored value is non-blank
 * but unparseable, leaving the blob untouched.
 *
 * NOT run here: this VM has no Java/Android toolchain, so no test, compile, CI or device
 * run backs this file. Run ./gradlew :app:testDebugUnitTest before relying on it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class CorruptBlobWriteRefusalTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    // ---- K13: LearnRetrieval.log() must not overwrite a corrupt retrieval log ----

    @Test public void parseLogStrictAcceptsBlankAndValidArrays() {
        assertNotNull(LearnRetrieval.parseLogStrict(null));
        assertNotNull(LearnRetrieval.parseLogStrict(""));
        assertNotNull(LearnRetrieval.parseLogStrict("   "));
        assertEquals(0, LearnRetrieval.parseLogStrict("[]").length());
        assertEquals(1, LearnRetrieval.parseLogStrict("[{\"lessonId\":\"l1\"}]").length());
    }

    @Test public void parseLogStrictRejectsCorruptAndWrongShapeBlobs() {
        assertNull(LearnRetrieval.parseLogStrict("not json"));
        assertNull("a JSON object is not a log array", LearnRetrieval.parseLogStrict("{}"));
        assertNull(LearnRetrieval.parseLogStrict("{\"lessonId\":\"l1\"}"));
    }

    @Test public void retrievalLogCorruptBlobIsNotWipedByLog() {
        MapStore store = new MapStore();
        store.put(LearnRetrieval.LOG_KEY, "not json");
        LearnRetrieval.log(store, "l1-2", 0, true, 123L);
        assertEquals("the corrupt blob is left untouched, not overwritten with one entry",
                "not json", store.get(LearnRetrieval.LOG_KEY, ""));
    }

    @Test public void retrievalLogAppendPreservesOlderEntries() throws Exception {
        MapStore store = new MapStore();
        JSONArray old = new JSONArray();
        old.put(new JSONObject().put("lessonId", "old-1"));
        store.put(LearnRetrieval.LOG_KEY, old.toString());
        LearnRetrieval.log(store, "l1-2", 0, true, 123L);
        JSONArray kept = new JSONArray(store.get(LearnRetrieval.LOG_KEY, ""));
        assertEquals(2, kept.length());
        assertEquals("old-1", kept.optJSONObject(0).optString("lessonId"));
        assertEquals("l1-2", kept.optJSONObject(1).optString("lessonId"));
    }

    // ---- K14: DrillCoachNotes.save() must refuse (and report failure) on a corrupt blob ----

    @Test public void drillNotesCorruptBlobRefusesSaveAndReportsFailure() {
        Context c = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = c.getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
        prefs.edit().putString(DrillCoachNotes.KEY, "not json").commit();
        try {
            DrillCoachNotes notes = new DrillCoachNotes(c);
            assertFalse("a corrupt blob must report failure, not 'Notes saved.'",
                    notes.save("k14-drill", new String[]{"area", "", "", ""}));
            assertEquals("the corrupt blob is left untouched",
                    "not json", prefs.getString(DrillCoachNotes.KEY, null));
        } finally {
            prefs.edit().remove(DrillCoachNotes.KEY).commit();
        }
    }

    @Test public void drillNotesSavePreservesOtherDrills() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        SharedPreferences prefs = c.getSharedPreferences(SessionDesignStore.PREFS, Context.MODE_PRIVATE);
        JSONObject blob = new JSONObject();
        JSONObject other = new JSONObject();
        other.put("organization", "other drill's notes");
        blob.put("k14-other-drill", other);
        prefs.edit().putString(DrillCoachNotes.KEY, blob.toString()).commit();
        try {
            DrillCoachNotes notes = new DrillCoachNotes(c);
            assertTrue(notes.save("k14-drill", new String[]{"area", "", "", ""}));
            assertEquals("the other drill's notes survive this drill's save",
                    "other drill's notes", notes.get("k14-other-drill", "organization"));
            assertEquals("area", notes.get("k14-drill", "organization"));
        } finally {
            prefs.edit().remove(DrillCoachNotes.KEY).commit();
        }
    }

    // ---- K15: EditorialReaderActivity.saveNote() must not overwrite a corrupt notes blob ----

    @Test public void parseNotesStrictAcceptsBlankAndValidObjects() throws Exception {
        assertNotNull(EditorialReaderActivity.parseNotesStrict(null));
        assertNotNull(EditorialReaderActivity.parseNotesStrict(""));
        assertEquals(0, EditorialReaderActivity.parseNotesStrict("{}").length());
        assertEquals(1, EditorialReaderActivity.parseNotesStrict("{\"0\":\"a note\"}").length());
    }

    @Test public void parseNotesStrictRejectsCorruptAndWrongShapeBlobs() {
        assertNull(EditorialReaderActivity.parseNotesStrict("not json"));
        assertNull("a JSON array is not a notes object", EditorialReaderActivity.parseNotesStrict("[]"));
    }

    @Test public void readerNoteCorruptBlobIsNotWipedBySave() {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        JSONObject track = a.curriculum.tracks().optJSONObject(0);
        String id = track.optJSONArray("lessons").optJSONObject(0).optString("id");
        assertFalse("the first lesson needs an id to open the reader", id.isEmpty());
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), EditorialReaderActivity.class)
                .putExtra(EditorialReaderActivity.EXTRA_LESSON, id);
        EditorialReaderActivity reader = Robolectric.buildActivity(EditorialReaderActivity.class, intent)
                .setup().get();
        PitchCraftStore store = new PitchCraftStore(RuntimeEnvironment.getApplication());
        String key = "reader.notes." + id;
        String previous = store.get(key, null);
        try {
            store.put(key, "not json");
            assertFalse("a corrupt blob must refuse the write",
                    reader.saveNote(0, "a brand-new note"));
            assertEquals("the corrupt blob is left untouched, not overwritten with one note",
                    "not json", store.get(key, ""));
        } finally {
            if (previous == null) {
                RuntimeEnvironment.getApplication()
                        .getSharedPreferences("pitchcraft", Context.MODE_PRIVATE)
                        .edit().remove(key).commit();
            } else {
                store.put(key, previous);
            }
        }
    }

    @Test public void readerNoteSavePreservesOtherNotes() throws Exception {
        MainActivity a = ActivityLoadHelper.setupLoadedActivity();
        JSONObject track = a.curriculum.tracks().optJSONObject(0);
        String id = track.optJSONArray("lessons").optJSONObject(0).optString("id");
        assertFalse("the first lesson needs an id to open the reader", id.isEmpty());
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), EditorialReaderActivity.class)
                .putExtra(EditorialReaderActivity.EXTRA_LESSON, id);
        EditorialReaderActivity reader = Robolectric.buildActivity(EditorialReaderActivity.class, intent)
                .setup().get();
        PitchCraftStore store = new PitchCraftStore(RuntimeEnvironment.getApplication());
        String key = "reader.notes." + id;
        String previous = store.get(key, null);
        try {
            store.put(key, new JSONObject().put("3", "note on paragraph 3").toString());
            assertTrue(reader.saveNote(0, "note on paragraph 0"));
            JSONObject saved = new JSONObject(store.get(key, ""));
            assertEquals("the other paragraph's note survives this save",
                    "note on paragraph 3", saved.optString("3"));
            assertEquals("note on paragraph 0", saved.optString("0"));
        } finally {
            if (previous == null) {
                RuntimeEnvironment.getApplication()
                        .getSharedPreferences("pitchcraft", Context.MODE_PRIVATE)
                        .edit().remove(key).commit();
            } else {
                store.put(key, previous);
            }
        }
    }
}
