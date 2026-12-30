package com.pitchcraft.coach;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Recurring weak spots across debriefs (MistakePatterns) and the store read that feeds it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MistakePatternsTest {

    private static final String TODAY = "2026-12-16";

    private static MistakePatterns.Day day(String date, String lesson) {
        return new MistakePatterns.Day(date, lesson);
    }

    @Test public void oneDayIsNotAPattern() {
        List<MistakePatterns.Pattern> p = MistakePatterns.detect(
                Arrays.asList(day("2026-12-15", "L1")), TODAY, 7);
        assertTrue(p.isEmpty());
        assertEquals("", MistakePatterns.summaryLine(p, "x"));
    }

    @Test public void twoDaysIsAPatternAndRecentFlagged() {
        List<MistakePatterns.Pattern> p = MistakePatterns.detect(Arrays.asList(
                day("2026-12-15", "L1"), day("2026-12-16", "L1")), TODAY, 7);
        assertEquals(1, p.size());
        assertEquals(2, p.get(0).days);
        assertTrue(p.get(0).recent);
    }

    @Test public void daysOutsideWindowAndEmptyFocusIgnored() {
        List<MistakePatterns.Pattern> p = MistakePatterns.detect(Arrays.asList(
                day("2026-12-01", "L1"), day("2026-12-02", "L1"),
                day("2026-12-15", ""), day("2026-12-14", "")), TODAY, 7);
        assertTrue(p.isEmpty());
    }

    @Test public void sortedMostRecurringFirstAndFadingNotRecent() {
        List<MistakePatterns.Pattern> p = MistakePatterns.detect(Arrays.asList(
                day("2026-12-10", "A"), day("2026-12-11", "A"), day("2026-12-12", "A"),
                day("2026-12-15", "B"), day("2026-12-16", "B")), TODAY, 7);
        assertEquals("A", p.get(0).lessonId);
        assertEquals(3, p.get(0).days);
        assertFalse(p.get(0).recent);
        assertEquals("B", p.get(1).lessonId);
        assertTrue(p.get(1).recent);
    }

    @Test public void storeReadsRecentDebriefFocusNewestFirst() {
        DailySessionTest.SimStore s = new DailySessionTest.SimStore();
        DailySessionStore store = new DailySessionStore(s);
        DebriefPlan.Debrief d = new DebriefPlan.Debrief();
        d.tomorrowFocusId = "L1";
        d.tomorrowFocus = "Lesson one";
        store.recordDebrief("2026-12-14", d, 1L);
        store.recordDebrief("2026-12-15", d, 2L);
        List<MistakePatterns.Day> days = store.recentDebriefDays(TODAY, 7);
        assertEquals(2, days.size());
        assertEquals("2026-12-15", days.get(0).date);
        assertEquals("L1", days.get(0).focusLessonId);
        List<MistakePatterns.Pattern> p = MistakePatterns.detect(days, TODAY, 7);
        assertEquals(1, p.size());
        assertEquals(2, p.get(0).days);
    }
}
