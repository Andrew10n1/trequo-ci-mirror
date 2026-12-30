package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * J8 follow-up (4 Dec deep bug scan): LearnHub.previousLessonId must not crash when the
 * previous element in a track's lessons array is not an object. A missing previous lesson
 * counts as no previous lesson, so the lesson is unlocked — the same rule the sibling
 * lessonUnlocked sites already apply (LearnHub addTrackLessonRow, CreateHub J8, K7).
 * JVM/Robolectric only. Written, not run: no Java toolchain on this VM, so no compile
 * or test run was possible here.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PreviousLessonIdTest {

    /** Swaps the booted activity's curriculum root for a small authored test curriculum. */
    private static void useCurriculum(MainActivity a, JSONObject root) throws Exception {
        java.lang.reflect.Field f = CurriculumRepository.class.getDeclaredField("root");
        f.setAccessible(true);
        f.set(a.curriculum, root);
    }

    private static JSONObject track(Object... lessons) throws Exception {
        JSONObject t = new JSONObject();
        JSONArray items = new JSONArray();
        for (Object lesson : lessons) items.put(lesson);
        t.put("lessons", items);
        return t;
    }

    private static JSONObject lesson(String id) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", id);
        return o;
    }

    private static JSONObject curriculumWith(JSONObject... tracks) throws Exception {
        JSONObject root = new JSONObject();
        JSONArray all = new JSONArray();
        for (JSONObject track : tracks) all.put(track);
        root.put("tracks", all);
        return root;
    }

    @Test
    public void nonObjectPreviousElementCountsAsNoPreviousLesson() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        useCurriculum(a, curriculumWith(track("not-an-object", lesson("l-second"))));

        assertEquals("a non-object previous element is no previous lesson",
                "", a.learn.previousLessonId("l-second"));
    }

    @Test
    public void objectPreviousElementStillReturnsItsId() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        useCurriculum(a, curriculumWith(track(lesson("l-first"), lesson("l-third"))));

        assertEquals("l-first", a.learn.previousLessonId("l-third"));
    }

    @Test
    public void lessonWithNonObjectPreviousIsUnlockedInGameLabHost() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        useCurriculum(a, curriculumWith(track("not-an-object", lesson("l-second"))));

        assertTrue("a lesson whose previous element is malformed must be unlocked",
                a.create.gameLabHost().lessonUnlocked("l-second"));
    }
}
