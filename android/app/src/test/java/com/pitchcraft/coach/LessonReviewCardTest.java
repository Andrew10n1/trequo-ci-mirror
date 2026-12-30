package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Revision due on the Learn page and the schedule a finished quiz writes. Needs the real curriculum assets. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonReviewCardTest {

    private static final long DAY = LessonReview.DAY_MS;

    private static MainActivity learn() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        assertEquals("learn", a.page);
        return a;
    }

    @Test public void aFinishedLessonWithNoScheduleIsListedForRevision() {
        MainActivity a = HubSmokeSupport.boot();
        a.store.put("quiz.f-01", "2/4");
        HubSmokeSupport.tapNav(a, "Learn");
        assertEquals(1, HubSmokeSupport.visibleCount(a.body, "learn.revision-due"));
        // Test updated to the redesign: 19fec325 made the card icon-first; its words moved to the content
        // description (LearnHub.java:883-888, "Revision due, N lessons, oldest first").
        assertNotNull(HubSmokeSupport.descStarting(a.body, "Revision due, 1 lessons"));
    }

    @Test public void aScheduledReviewInTheFutureStaysOffTheRevisionCard() {
        MainActivity a = HubSmokeSupport.boot();
        a.store.put("quiz.f-01", "2/4");
        LessonReview.schedule(new StoreKeyValue(a.store), "f-01", 3, System.currentTimeMillis());
        HubSmokeSupport.tapNav(a, "Learn");
        assertEquals(0, HubSmokeSupport.visibleCount(a.body, "learn.revision-due"));
    }

    @Test public void anOverdueLessonReturnsToTheRevisionCard() {
        MainActivity a = HubSmokeSupport.boot();
        a.store.put("quiz.f-01", "4/4");
        LessonReview.schedule(new StoreKeyValue(a.store), "f-01", 2, System.currentTimeMillis() - 30 * DAY);
        HubSmokeSupport.tapNav(a, "Learn");
        assertEquals(1, HubSmokeSupport.visibleCount(a.body, "learn.revision-due"));
    }

    @Test public void finishingAQuizSchedulesTheNextReviewFromTheStoredMastery() {
        MainActivity a = HubSmokeSupport.boot();
        a.lessonId = "f-01";
        a.quizRight = 4;
        long before = System.currentTimeMillis();
        a.learn.finishQuiz(4);
        long due = LessonReview.due(new StoreKeyValue(a.store), "f-01");
        assertTrue("a review must be scheduled", due > before);
        // Fresh perfect quiz (4/4, not a due recall check): Good recall, first adaptive
        // review, stability 2.5 days -> 3-day interval. The fixed mastery table no longer
        // sets the interval; it only seeds schedules with no quiz evidence.
        assertEquals(before + 3 * DAY, due, 5_000L);
        assertTrue(HubSmokeSupport.hasText(a.body, "Next recall check"));
    }
}
