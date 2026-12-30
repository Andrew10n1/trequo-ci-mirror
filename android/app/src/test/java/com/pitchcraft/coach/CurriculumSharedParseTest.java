package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Lane 5 deepening 3: the process-wide shared parse (2026-12-03). The first attempt
 * at a static parse cache was rejected for aliasing — a shared mutable JSONObject
 * lets any caller corrupt every holder. This version shares the parse but never hands
 * out the shared tree: every accessor returns a defensive copy, so a mutation is
 * visible only to the mutator. Plain JVM/Robolectric, no device.
 * Written, not run: no Java/Android toolchain on this VM.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CurriculumSharedParseTest {

    private static String firstLessonId(CurriculumRepository repo) {
        JSONObject track = repo.tracks().optJSONObject(0);
        assertNotNull(track);
        return track.optJSONArray("lessons").optJSONObject(0).optString("id");
    }

    @Test
    public void secondRepositorySkipsTheParse() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        int before = CurriculumRepository.parseCountForTest();
        CurriculumRepository first = new CurriculumRepository(c);
        int afterFirst = CurriculumRepository.parseCountForTest();
        CurriculumRepository second = new CurriculumRepository(c);
        assertTrue(first.lessonCount() > 0);
        assertEquals(first.lessonCount(), second.lessonCount());
        assertEquals(first.lessonIds().size(), first.lessonCount());
        /* At most one parse for the two constructions: the second reuses the first's
           parse (or both reused an earlier one in this JVM). A failure here means the
           cache did not hit. No timing is asserted — timing would flake. */
        assertTrue("the two constructions must parse at most once between them",
                afterFirst - before <= 1);
        assertEquals("the second repository must not parse again",
                afterFirst, CurriculumRepository.parseCountForTest());
    }

    @Test
    public void tracksCopiesAreIndependent() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        CurriculumRepository first = new CurriculumRepository(c);
        CurriculumRepository second = new CurriculumRepository(c);
        JSONObject t1 = first.tracks().optJSONObject(0);
        int num = t1.optInt("num");
        t1.put("num", 999);
        t1.put("name", "MUTATED");
        assertEquals("mutating one holder's tracks must not corrupt the other",
                num, second.tracks().optJSONObject(0).optInt("num"));
        assertFalse(second.tracks().optJSONObject(0).optString("name").contains("MUTATED"));
        assertNotSame(first.tracks(), second.tracks());
    }

    @Test
    public void lessonCopiesAreIndependent() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        CurriculumRepository repo = new CurriculumRepository(c);
        String id = firstLessonId(repo);
        assertFalse(id.isEmpty());
        JSONObject l1 = repo.lesson(id);
        String title = l1.optString("title");
        l1.put("title", "MUTATED");
        assertEquals("mutating a returned lesson must not corrupt the next lookup",
                title, repo.lesson(id).optString("title"));
        assertNotSame("two lookups are equal content, never the same object",
                l1, repo.lesson(id));
        assertNull(repo.lesson("no-such-lesson"));
        assertNull(repo.lesson(null));
    }

    @Test
    public void wholeLessonsCopyIsIndependent() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        CurriculumRepository repo = new CurriculumRepository(c);
        String id = repo.lessonIds().get(0);
        JSONObject all = repo.lessons();
        all.optJSONObject(id).put("title", "MUTATED");
        assertFalse("mutating the whole-lessons copy must not corrupt single lookups",
                repo.lesson(id).optString("title").contains("MUTATED"));
    }

    @Test
    public void boardTemplatesCopyIsIndependent() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        CurriculumRepository repo = new CurriculumRepository(c);
        JSONObject t1 = repo.boardTemplates();
        t1.put("MUTATED", true);
        assertFalse(repo.boardTemplates().has("MUTATED"));
    }
}
