package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Learn cover binding: real track/lesson ids, existing-photo map only
 * (flagged tracks typographic), unlock gate never bypassed, restore by id.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnCoverBindingTest {

    private static JSONArray tracks() throws Exception {
        return new JSONArray("["
                + "{\"id\":\"t5\",\"num\":5,\"name\":\"Coaching craft\",\"stage\":\"Application\","
                + "\"purpose\":\"Teach\",\"lessons\":["
                + "{\"id\":\"l5-1\",\"name\":\"First\",\"prerequisites\":[]},"
                + "{\"id\":\"l5-2\",\"name\":\"Second\",\"prerequisites\":[\"l5-1\"]}]},"
                + "{\"id\":\"t1\",\"num\":1,\"name\":\"Foundations\",\"stage\":\"Foundation\","
                + "\"purpose\":\"Start\",\"lessons\":["
                + "{\"id\":\"l1-1\",\"name\":\"Locked start\",\"prerequisites\":[\"elsewhere\"]}]},"
                + "{\"id\":\"t9\",\"num\":9,\"name\":\"Foundation UEFA C\",\"stage\":\"Foundation\","
                + "\"purpose\":\"Licence\",\"lessons\":["
                + "{\"id\":\"f-01\",\"name\":\"Done\",\"prerequisites\":[]}]}"
                + "]");
    }

    @Test public void entriesUseRealIdsPhotosAndGate() throws Exception {
        Map<String, Integer> mastery = new HashMap<>();
        mastery.put("l5-1", 2);
        mastery.put("f-01", 3);
        List<LearnCoverBinding.Entry> entries =
                LearnCoverBinding.entries(tracks(), id -> mastery.getOrDefault(id, 0));
        assertEquals(3, entries.size());
        // Stage order: Foundation (t1, t9) before Application (t5).
        LearnCoverBinding.Entry t1 = entries.get(0);
        assertEquals("t1", t1.trackId);
        assertEquals("Flagged track photo stays typographic", 0, t1.photoRes);
        assertEquals("l1-1", t1.nextLessonId);
        assertFalse(t1.nextUnlocked);
        assertEquals("elsewhere", t1.blockerId);
        assertNull("locked lesson is never a tap target", t1.openableLessonId());

        LearnCoverBinding.Entry t9 = entries.get(1);
        assertEquals(R.drawable.photo_track_t9, t9.photoRes);
        assertNull("finished track has no next lesson", t9.nextLessonId);
        assertNull(t9.openableLessonId());
        assertEquals("1/1", t9.progressLabel());

        LearnCoverBinding.Entry t5 = entries.get(2);
        assertEquals(R.drawable.photo_track_t5, t5.photoRes);
        assertEquals("l5-2", t5.openableLessonId());
        assertEquals("Next · Second", t5.subtitle());
        assertEquals(1, t5.proficient);
        assertEquals(2, t5.totalLessons);
    }

    @Test public void initialIndexRestoresByTrackIdNotPosition() throws Exception {
        List<LearnCoverBinding.Entry> entries =
                LearnCoverBinding.entries(tracks(), id -> 0);
        assertEquals(2, LearnCoverBinding.initialIndex(entries, "t5", "t1", "t9"));
        assertEquals(0, LearnCoverBinding.initialIndex(entries, "gone", "t1", "t9"));
        assertEquals(1, LearnCoverBinding.initialIndex(entries, null, null, "t9"));
        assertEquals(0, LearnCoverBinding.initialIndex(entries, null, null, null));
    }

    @Test public void backCouplesOnlyForCoverOpenedLesson() {
        PilotWiring pilot = new PilotWiring();
        assertFalse(pilot.consumeBackToLearn("lesson", "l5-2"));
        pilot.recordOrigin("l5-2", "t5", new android.graphics.Rect(10, 20, 110, 220));
        assertFalse("other lesson keeps history Back",
                pilot.consumeBackToLearn("lesson", "other"));
        assertFalse(pilot.consumeBackToLearn("learn", "l5-2"));
        assertTrue(pilot.consumeBackToLearn("lesson", "l5-2"));
        assertEquals("t5", pilot.restoredTrackId());
        assertFalse("origin consumed once", pilot.consumeBackToLearn("lesson", "l5-2"));
    }

    @Test public void sampleSizeKeepsCoverResolution() {
        assertEquals(1, AssetPhoto.sampleSize(1080, 700));
        assertEquals(2, AssetPhoto.sampleSize(1080, 540));
        assertEquals(4, AssetPhoto.sampleSize(1080, 270));
        assertEquals(1, AssetPhoto.sampleSize(0, 540));
        assertEquals(1, AssetPhoto.sampleSize(1080, 0));
    }
}
