package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The daily issue (top-5 item 5, 5 Dec 2026): the composed front page as a
    pure model — parts from the plan, ticks from stored evidence, resume
    state, the dated closing title — plus the store extensions behind the
    ticks (markPartDone / completedParts / issueNumber). Uses org.json, so it
    runs under the Robolectric runner like the other store tests. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DailyIssueTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    private static DailySession.Item item(String kind, String lessonId, String scenarioId,
                                          String title, double minutes) {
        DailySession.Item item = new DailySession.Item();
        item.kind = kind;
        item.lessonId = lessonId;
        item.scenarioId = scenarioId;
        item.title = title;
        item.estMinutes = minutes;
        return item;
    }

    /** Three parts, in plan order: review, lesson, decision. */
    private static List<DailySession.Item> plan() {
        List<DailySession.Item> plan = new ArrayList<>();
        plan.add(item(DailySession.KIND_DUE, "l2-3", "", "Wiederholung: Pressing", 2));
        plan.add(item(DailySession.KIND_LESSON, "l2-14", "", "Pressing triggers", 7));
        plan.add(item(DailySession.KIND_DECISION, "", "s1", "Gegenpressing oder fallen?", 6));
        return plan;
    }

    private static Set<String> done(String... ids) {
        return new HashSet<>(Arrays.asList(ids));
    }

    // ---- part ids ----

    @Test
    public void partIdsMapKindsToStoredIds() {
        assertEquals("review:l2-3", DailyIssue.partId(item(DailySession.KIND_DUE, "l2-3", "", "x", 2)));
        assertEquals("review:l2-3", DailyIssue.partId(item(DailySession.KIND_RETRIEVAL, "l2-3", "", "x", 1)));
        assertEquals("lesson:l2-14", DailyIssue.partId(item(DailySession.KIND_LESSON, "l2-14", "", "x", 7)));
        assertEquals("decision:s1", DailyIssue.partId(item(DailySession.KIND_DECISION, "", "s1", "x", 6)));
        assertEquals("", DailyIssue.partId(null));
    }

    @Test
    public void partIdsForLessonCoverLessonAndReview() {
        assertEquals(Arrays.asList("lesson:l2-14", "review:l2-14"),
                DailyIssue.partIdsForLesson("l2-14"));
        assertTrue(DailyIssue.partIdsForLesson("").isEmpty());
        assertTrue(DailyIssue.partIdsForLesson(null).isEmpty());
    }

    // ---- compose / journey state ----

    @Test
    public void freshIssueBeginsAtPartOne() {
        DailyIssue issue = DailyIssue.compose("2026-12-05", 47, plan(),
                done(), "Pressing triggers");
        assertEquals(47, issue.issueNumber);
        assertEquals("Today: Pressing triggers", issue.purposeHeadline);
        assertEquals("~15 min · 1 lesson · 1 recall check · 1 decision", issue.summaryLine);
        assertEquals("Pressing triggers", issue.yesterdayFocus);
        assertEquals(3, issue.totalCount());
        assertEquals(0, issue.doneCount());
        assertFalse(issue.isComplete());
        assertEquals(0, issue.resumeIndex());
        assertEquals("review:l2-3", issue.nextPart().id);
        assertEquals("", issue.resumeLine());
        assertEquals("Begin today's issue", issue.primaryActionLabel());
        assertEquals(15.0, issue.totalMinutes(), 0.001);
    }

    @Test
    public void halfFinishedIssueResumesExactlyWhereItStopped() {
        DailyIssue issue = DailyIssue.compose("2026-12-05", 47, plan(),
                done("review:l2-3"), "");
        assertEquals(1, issue.doneCount());
        assertFalse(issue.isComplete());
        assertEquals(1, issue.resumeIndex());
        assertEquals("lesson:l2-14", issue.nextPart().id);
        // The spec's resume line, verbatim: "Continuing — pressing triggers, part 2 of 3".
        assertEquals("Continuing — Pressing triggers, part 2 of 3", issue.resumeLine());
        assertEquals("Continue today's issue", issue.primaryActionLabel());
        assertTrue(issue.parts.get(0).done);
        assertFalse(issue.parts.get(1).done);
    }

    @Test
    public void completeIssueClosesOnTheDebriefNeverOnABareFinish() {
        DailyIssue issue = DailyIssue.compose("2026-12-05", 47, plan(),
                done("review:l2-3", "lesson:l2-14", "decision:s1"), "");
        assertTrue(issue.isComplete());
        assertEquals(-1, issue.resumeIndex());
        assertNull(issue.nextPart());
        assertEquals("", issue.resumeLine());
        assertEquals("Close today's issue — debrief", issue.primaryActionLabel());
    }

    @Test
    public void emptyPlanBuildsAnEmptyIssueForTheFallbackCard() {
        DailyIssue issue = DailyIssue.compose("2026-12-05", 1, null, done(), "");
        assertEquals(0, issue.totalCount());
        assertFalse(issue.isComplete());
        assertEquals(-1, issue.resumeIndex());
        assertNull(issue.nextPart());
        assertEquals("Begin today's issue", issue.primaryActionLabel());
        assertEquals("", DailyIssue.purposeHeadline(null));
    }

    @Test
    public void unknownKindsNeverBecomeParts() {
        List<DailySession.Item> plan = new ArrayList<>();
        plan.add(item("mystery", "l1", "", "?", 5));
        DailyIssue issue = DailyIssue.compose("2026-12-05", 1, plan, done(), "");
        assertEquals(0, issue.totalCount());
    }

    // ---- closing title ----

    @Test
    public void closingTitleIsDatedAndFallsBackToPlainToday() {
        assertEquals("Today — Pressing triggers", DailyIssue.closingTitle("Pressing triggers"));
        assertEquals("Today", DailyIssue.closingTitle(""));
        assertEquals("Today", DailyIssue.closingTitle(null));
        assertEquals("Today", DailyIssue.closingTitle("   "));
    }

    // ---- store extensions ----

    @Test
    public void markPartDoneIsIdempotentAndSurvivesReRecordingThePlan() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.markPartDone("2026-12-05", "lesson:l2-14"));
        assertTrue(store.markPartDone("2026-12-05", "lesson:l2-14")); // twice: stored once
        assertEquals(Arrays.asList("lesson:l2-14"), store.completedParts("2026-12-05"));
        assertTrue(store.markPartDone("2026-12-05", "review:l2-3"));
        assertEquals(Arrays.asList("lesson:l2-14", "review:l2-3"),
                store.completedParts("2026-12-05"));
        // Re-recording the day's plan (every home render does this) keeps the ticks.
        assertTrue(store.recordPlan("2026-12-05", plan(), 15));
        assertEquals(Arrays.asList("lesson:l2-14", "review:l2-3"),
                store.completedParts("2026-12-05"));
    }

    @Test
    public void markPartDoneRejectsBadInputAndCreatesABareEntry() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertFalse(store.markPartDone("not-a-date", "lesson:l2-14"));
        assertFalse(store.markPartDone("2026-12-05", ""));
        assertFalse(store.markPartDone("2026-12-05", null));
        assertFalse(store.markPartDone("2026-12-05", "   "));
        assertTrue(store.completedParts("2026-12-05").isEmpty());
        assertTrue(store.completedParts("not-a-date").isEmpty());
        assertTrue(store.markPartDone("2026-12-05", "decision:s1"));
        assertEquals(1, store.entryDates().size()); // bare entry, no plan yet
        assertFalse(store.entryFor("2026-12-05").optBoolean("completed", false));
    }

    @Test
    public void issueNumberCountsStoredDaysNotAStreak() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertEquals(1, store.issueNumber("2026-12-05")); // first day ever
        assertTrue(store.recordPlan("2026-12-03", plan(), 15));
        assertTrue(store.recordPlan("2026-12-04", plan(), 15));
        assertEquals(3, store.issueNumber("2026-12-05"));
        assertEquals(2, store.issueNumber("2026-12-04"));
        assertEquals(1, store.issueNumber("2026-12-03"));
        // A gap day still takes the next number; a missed day costs nothing.
        assertEquals(3, store.issueNumber("2026-12-07"));
        assertEquals(1, store.issueNumber("not-a-date"));
    }

    @Test
    public void feedForwardYesterdayFocusReachesTomorrowFront() {
        DailySessionStore store = new DailySessionStore(new MapStore());
        assertTrue(store.recordPlan("2026-12-04", plan(), 15));
        DebriefPlan.Debrief d = new DebriefPlan.Debrief();
        d.tomorrowFocus = "Pressing triggers";
        d.tomorrowFocusId = "l2-14";
        assertTrue(store.recordDebrief("2026-12-04", d, 0));
        DailySessionStore.Focus focus = store.yesterdayFocus("2026-12-05");
        assertTrue(focus.present());
        assertEquals("Pressing triggers", focus.text);
        assertEquals("l2-14", focus.lessonId);
        // The focus moves to the front of tomorrow's plan (the prioritise hook).
        List<DailySession.Item> ordered = DailySessionStore.prioritizeFocus(plan(), focus);
        assertEquals("l2-14", ordered.get(0).lessonId);
        // And the issue prints it.
        DailyIssue issue = DailyIssue.compose("2026-12-05", 2, ordered, done(), focus.text);
        assertEquals("Pressing triggers", issue.yesterdayFocus);
        assertEquals("Today: Pressing triggers", issue.purposeHeadline);
    }
}
