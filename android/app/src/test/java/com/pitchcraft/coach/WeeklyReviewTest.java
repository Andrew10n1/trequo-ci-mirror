package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Weekly verdict on the planner (WeeklyReview) and the store read/write behind it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class WeeklyReviewTest {

    private static final long DAY = 24L * 60 * 60 * 1000;

    @Test public void onlyKnownVerdictsAreAccepted() {
        assertTrue(WeeklyReview.isVerdict("agree"));
        assertTrue(WeeklyReview.isVerdict("disagree"));
        assertTrue(WeeklyReview.isVerdict("modify"));
        assertFalse(WeeklyReview.isVerdict("maybe"));
        assertNull(WeeklyReview.Verdict.of("maybe", 1L));
    }

    @Test public void reviewIsDueUntilAWeekAfterTheVerdict() {
        assertTrue(WeeklyReview.isDue(null, 10L * DAY));
        WeeklyReview.Verdict v = WeeklyReview.Verdict.of("agree", 0L);
        assertFalse(WeeklyReview.isDue(v, 6L * DAY));
        assertTrue(WeeklyReview.isDue(v, 7L * DAY));
    }

    @Test public void summaryIsHonestAboutZeroDays() {
        assertEquals("No completed sessions in the last 7 days.", WeeklyReview.summaryLine(0, 7, 0));
        assertEquals("Completed 3 of the last 7 days, about 75 minutes of work.",
                WeeklyReview.summaryLine(3, 7, 75));
    }

    @Test public void storeRecordsVerdictAndWeekStats() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        DailySessionStore store = new DailySessionStore(s);
        DebriefPlan.Debrief d = new DebriefPlan.Debrief();
        d.tomorrowFocusId = "L1";
        store.recordDebrief("2026-12-15", d, 1L);
        int[] week = store.weekStats("2026-12-16", 7);
        assertEquals(1, week[0]);
        assertNull(store.weeklyVerdict());
        assertTrue(store.recordWeeklyVerdict("disagree", 5L));
        WeeklyReview.Verdict v = store.weeklyVerdict();
        assertEquals("disagree", v.verdict);
        assertEquals(5L, v.at);
        assertFalse(store.recordWeeklyVerdict("nope", 6L));
    }
}
