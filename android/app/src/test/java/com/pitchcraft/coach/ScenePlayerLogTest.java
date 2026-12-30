package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Scene-log logic: the magnets on the scene rail (Lane C, Dec 2026). JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScenePlayerLogTest {

    @Test public void keyIsNamespacedByLesson() {
        assertEquals("lesson.scenelog.f-26", ScenePlayerLog.key("f-26"));
    }

    @Test public void addAppendsAndDedupesIdenticalNote() {
        JSONArray log = new JSONArray();
        log = ScenePlayerLog.add(log, 2, "SEHEN", "Gap in midfield");
        log = ScenePlayerLog.add(log, 2, "SEHEN", "Gap in midfield");
        assertEquals(1, log.length());
        log = ScenePlayerLog.add(log, 2, "SEHEN", "Rest defence missing");
        assertEquals(2, log.length());
    }

    @Test public void addTruncatesLongNote() {
        StringBuilder longNote = new StringBuilder();
        for (int i = 0; i < 200; i++) longNote.append("x");
        JSONArray log = ScenePlayerLog.add(new JSONArray(), 0, "SEHEN", longNote.toString());
        assertEquals(ScenePlayerLog.MAX_NOTE, log.optJSONObject(0).optString("note").length());
    }

    @Test public void addCapsAt100EntriesDroppingOldest() {
        JSONArray log = new JSONArray();
        for (int i = 0; i < 101; i++) log = ScenePlayerLog.add(log, i % 8, "SEHEN", "note " + i);
        assertEquals(ScenePlayerLog.MAX_ENTRIES, log.length());
        assertEquals("note 1", log.optJSONObject(0).optString("note"));
    }

    @Test public void entriesForSceneAndLoggedScenes() {
        JSONArray log = new JSONArray();
        log = ScenePlayerLog.add(log, 0, "SEHEN", "first");
        log = ScenePlayerLog.add(log, 2, "SEHEN", "second");
        log = ScenePlayerLog.add(log, 2, "ENTSCHEIDEN", "third");
        assertEquals(2, ScenePlayerLog.entriesForScene(log, 2).length());
        assertEquals(0, ScenePlayerLog.entriesForScene(log, 1).length());
        assertTrue(ScenePlayerLog.loggedScenes(log).contains(0));
        assertTrue(ScenePlayerLog.loggedScenes(log).contains(2));
        assertEquals(2, ScenePlayerLog.loggedScenes(log).size());
    }

    @Test public void blankNoteStillLogsTheMoment() {
        JSONArray log = ScenePlayerLog.add(new JSONArray(), 3, "SEHEN", "   ");
        assertEquals(1, log.length());
        assertEquals("", log.optJSONObject(0).optString("note"));
        assertTrue(ScenePlayerLog.loggedScenes(log).contains(3));
    }
}
