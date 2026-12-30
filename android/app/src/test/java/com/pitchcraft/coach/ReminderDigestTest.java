package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * Digest/briefing decision rules (12 Dec 2026): batching, cue fading, the
 * one-per-day cap, briefing-replaces-digest, quiet hours, snooze target and
 * deep-link extras. ReminderDigest is pure, so plain JUnit — no Robolectric.
 * Notification posting and WorkManager delivery still need a device run.
 */
public class ReminderDigestTest {

    private static ReminderDigest.DueLesson due(String id, String title, long dueAt, int reps) {
        return new ReminderDigest.DueLesson(id, title, dueAt, reps);
    }

    private static long at(int day, int hour) {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.DECEMBER, day, hour, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    @Test public void eightDueLessonsBecomeOneDigestCueingTheOldest() {
        List<ReminderDigest.DueLesson> due = Arrays.asList(
                due("l8", "Eighth", 8000, 0), due("l1", "Counter-pressing triggers", 1000, 0),
                due("l2", "Two", 2000, 0), due("l3", "Three", 3000, 0),
                due("l4", "Four", 4000, 0), due("l5", "Five", 5000, 0),
                due("l6", "Six", 6000, 0), due("l7", "Seven", 7000, 0));
        ReminderDigest.Decision d = ReminderDigest.digest(
                due, "2026-12-12", ReminderDigest.DayState.empty(), false);
        assertTrue(d.send);
        assertEquals(8, d.dueCount);
        assertEquals("l1", d.openLessonId);
        assertTrue(d.body.contains("Counter-pressing triggers"));
        assertTrue(d.body.contains("8 recall checks are due today"));
        assertEquals("l1", d.intentExtras().get("openLesson"));
    }

    @Test public void nothingDueSendsNothingAndDuplicatesCollapse() {
        assertFalse(ReminderDigest.digest(Collections.emptyList(), "2026-12-12",
                ReminderDigest.DayState.empty(), false).send);
        ReminderDigest.Decision d = ReminderDigest.digest(Arrays.asList(
                due("l1", "One", 1000, 0), due("l1", "One", 1000, 0), due("", "Blank", 1, 0)),
                "2026-12-12", ReminderDigest.DayState.empty(), false);
        assertEquals(1, d.dueCount);
        assertTrue(d.body.contains("One recall check is due today"));
    }

    @Test public void cueFadesAsRecallEvidenceGrowsAndNeverAnswers() {
        assertEquals(0, ReminderDigest.cueLevel(0));
        assertEquals(0, ReminderDigest.cueLevel(1));
        assertEquals(1, ReminderDigest.cueLevel(2));
        assertEquals(1, ReminderDigest.cueLevel(3));
        assertEquals(2, ReminderDigest.cueLevel(4));
        String guided = ReminderDigest.recallCue(due("l1", "Rest defence", 1, 0), 0);
        String bare = ReminderDigest.recallCue(due("l1", "Rest defence", 1, 9), 2);
        assertTrue(guided.contains("key points"));
        assertTrue(bare.length() < guided.length());
        assertTrue(bare.contains("Rest defence"));
    }

    @Test public void untitledLessonIsNamedByIdNotInvented() {
        ReminderDigest.Decision d = ReminderDigest.digest(
                Collections.singletonList(due("f-14", "", 1000, 0)),
                "2026-12-12", ReminderDigest.DayState.empty(), false);
        assertTrue(d.body.contains("f-14"));
    }

    @Test public void dailyCapDoneForTodayAndBriefingReplacement() {
        List<ReminderDigest.DueLesson> due =
                Collections.singletonList(due("l1", "One", 1000, 0));
        ReminderDigest.DayState sent = new ReminderDigest.DayState(
                "2026-12-12", "", -1, "");
        assertEquals("daily-cap", ReminderDigest.digest(
                due, "2026-12-12", sent, false).reason);
        // A learner-tapped snooze is the one cap exception.
        assertTrue(ReminderDigest.digest(due, "2026-12-12", sent, true).send);
        // Yesterday's send does not block today.
        assertTrue(ReminderDigest.digest(due, "2026-12-13", sent, false).send);

        ReminderDigest.DayState done = new ReminderDigest.DayState(
                "", "", -1, "2026-12-12");
        assertEquals("done-for-today", ReminderDigest.digest(
                due, "2026-12-12", done, true).reason);

        // Briefing that carried due lessons replaces the digest that day;
        // a briefing with none due does not block a later digest.
        ReminderDigest.DayState briefedWithDue = new ReminderDigest.DayState(
                "", "2026-12-12", 3, "");
        assertEquals("briefing-already-carried-due", ReminderDigest.digest(
                due, "2026-12-12", briefedWithDue, false).reason);
        ReminderDigest.DayState briefedNoDue = new ReminderDigest.DayState(
                "", "2026-12-12", 0, "");
        assertTrue(ReminderDigest.digest(due, "2026-12-12", briefedNoDue, false).send);
    }

    @Test public void briefingComposesStoredStateAndSkipsWhenNothingWaits() {
        ReminderDigest.BriefingInput empty = new ReminderDigest.BriefingInput(
                "", false, Collections.emptyList(), "", "");
        assertEquals("nothing-due", ReminderDigest.briefing(
                empty, "2026-12-12", ReminderDigest.DayState.empty()).reason);

        ReminderDigest.BriefingInput input = new ReminderDigest.BriefingInput(
                "Pressing, 15 minutes", false,
                Arrays.asList(due("l2", "Two", 2000, 5), due("l1", "One", 1000, 0)),
                "Scan before receiving", "");
        ReminderDigest.Decision d = ReminderDigest.briefing(
                input, "2026-12-12", ReminderDigest.DayState.empty());
        assertTrue(d.send);
        assertEquals(2, d.dueCount);
        assertEquals("l1", d.openLessonId);
        assertTrue(d.body.contains("Today: Pressing, 15 minutes"));
        assertTrue(d.body.contains("2 recall checks are due today"));
        assertTrue(d.body.contains("Mission: Scan before receiving"));
        assertEquals("session", ReminderDigest.briefingIntentExtras().get("openPage"));

        // Completed session + nothing else = silence, and one briefing per day.
        ReminderDigest.BriefingInput done = new ReminderDigest.BriefingInput(
                "Pressing", true, Collections.emptyList(), "", "");
        assertFalse(ReminderDigest.briefing(
                done, "2026-12-12", ReminderDigest.DayState.empty()).send);
        ReminderDigest.DayState sent = new ReminderDigest.DayState(
                "", "2026-12-12", 0, "");
        assertEquals("daily-cap", ReminderDigest.briefing(
                input, "2026-12-12", sent).reason);
    }

    @Test public void quietHoursWrapMidnightAndPushFireTimeOut() {
        assertTrue(ReminderDigest.inQuietHours(23, 22, 7));
        assertTrue(ReminderDigest.inQuietHours(3, 22, 7));
        assertFalse(ReminderDigest.inQuietHours(7, 22, 7));
        assertFalse(ReminderDigest.inQuietHours(18, 22, 7));
        assertFalse(ReminderDigest.inQuietHours(12, 7, 7));

        // Picked 23:00 inside quiet 22-7 fires at 07:00 next morning.
        assertEquals(at(13, 7), ReminderDigest.nextFireMs(at(12, 10), 23, 22, 7));
        // Picked 18:00 still ahead today fires today; already past, tomorrow.
        assertEquals(at(12, 18), ReminderDigest.nextFireMs(at(12, 10), 18, 22, 7));
        assertEquals(at(13, 18), ReminderDigest.nextFireMs(at(12, 19), 18, 22, 7));
    }

    @Test public void snoozeGoesToEveningOrNextReminder() {
        assertEquals(at(12, 19), ReminderDigest.snoozeTargetMs(at(12, 10), 18, 22, 7));
        // Too close to / past evening: next regular reminder fire.
        assertEquals(at(13, 18), ReminderDigest.snoozeTargetMs(at(12, 20), 18, 22, 7));
    }
}
