package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * Hand-worked answers for SessionSteps (lane L4, P1). Plan used throughout:
 * item 0 = lesson A, item 1 = due recall (skipped), item 2 = lesson B.
 * Steps: 0 A-VISUAL, 1 A-GUIDED, 2 A-COMMIT, 3 A-FEEDBACK, 4 A-TRANSFER,
 *        5 B-VISUAL, 6 B-GUIDED, 7 B-COMMIT, 8 B-FEEDBACK, 9 B-TRANSFER.
 */
public class SessionStepsTest {

    private static DailySession.Item item(String kind, String lessonId) {
        DailySession.Item item = new DailySession.Item();
        item.kind = kind;
        item.lessonId = lessonId;
        item.title = lessonId;
        item.estMinutes = 5;
        return item;
    }

    private static SessionSteps plan() {
        List<DailySession.Item> items = new ArrayList<>();
        items.add(item(DailySession.KIND_LESSON, "A"));
        items.add(item(DailySession.KIND_DUE, "C"));
        items.add(item(DailySession.KIND_LESSON, "B"));
        return SessionSteps.fromItems(items);
    }

    @Test
    public void eachLessonBecomesFiveStepsInStandardOrder() {
        SessionSteps steps = plan();
        assertEquals(10, steps.size());
        SessionSteps.Part[] expected = {
                SessionSteps.Part.VISUAL, SessionSteps.Part.GUIDED, SessionSteps.Part.COMMIT,
                SessionSteps.Part.FEEDBACK, SessionSteps.Part.TRANSFER};
        for (int i = 0; i < 5; i++) {
            assertEquals(expected[i], steps.get(i).part);
            assertEquals("A", steps.get(i).lessonId);
            assertEquals(0, steps.get(i).itemIndex);
            assertEquals(i, steps.get(i).index);
            assertEquals(5 + i, steps.get(5 + i).index);
            assertEquals(expected[i], steps.get(5 + i).part);
            assertEquals("B", steps.get(5 + i).lessonId);
            assertEquals(2, steps.get(5 + i).itemIndex);
        }
    }

    @Test
    public void commitComesBeforeFeedbackForEachItem() {
        SessionSteps steps = plan();
        assertEquals(SessionSteps.Part.COMMIT, steps.get(2).part);
        assertEquals(SessionSteps.Part.FEEDBACK, steps.get(3).part);
        assertEquals(SessionSteps.Part.COMMIT, steps.get(7).part);
        assertEquals(SessionSteps.Part.FEEDBACK, steps.get(8).part);
    }

    @Test
    public void nonLessonItemsAreSkippedAndCounted() {
        SessionSteps steps = plan();
        assertEquals(1, steps.skippedItems());
    }

    @Test
    public void nullAndBlankInputsGiveNoSteps() {
        assertEquals(0, SessionSteps.fromItems(null).size());
        List<DailySession.Item> blank = new ArrayList<>();
        blank.add(null);
        blank.add(item(DailySession.KIND_LESSON, "  "));
        SessionSteps steps = SessionSteps.fromItems(blank);
        assertEquals(0, steps.size());
        assertEquals(2, steps.skippedItems());
        assertNull(steps.current());
        assertFalse(steps.next());
        assertFalse(steps.back());
        assertFalse(steps.isComplete());
    }

    @Test
    public void allStepsStartNotStarted() {
        SessionSteps steps = plan();
        assertEquals(0, steps.doneCount());
        assertEquals(SessionSteps.State.NOT_STARTED, steps.get(0).state());
        assertEquals(0, steps.currentIndex());
    }

    @Test
    public void feedbackIsLockedUntilItsCommitIsDone() {
        SessionSteps steps = plan();
        assertFalse(steps.isLocked(2));
        assertTrue(steps.isLocked(3));
        assertFalse(steps.isLocked(4));
        assertFalse(steps.markDone(3));
        assertEquals(SessionSteps.State.NOT_STARTED, steps.get(3).state());
    }

    @Test
    public void nextStopsAtLockedFeedback() {
        SessionSteps steps = plan();
        assertTrue(steps.next());
        assertTrue(steps.next());
        assertEquals(2, steps.currentIndex());
        assertFalse(steps.next());
        assertEquals(2, steps.currentIndex());
    }

    @Test
    public void doneCommitUnlocksFeedback() {
        SessionSteps steps = plan();
        steps.next();
        steps.next();
        assertTrue(steps.markDone(2));
        assertFalse(steps.isLocked(3));
        assertTrue(steps.next());
        assertEquals(3, steps.currentIndex());
        assertTrue(steps.markDone(3));
    }

    @Test
    public void backMovesCursorAndNeverChangesDoneStates() {
        SessionSteps steps = plan();
        steps.next();
        steps.next();
        steps.markDone(2);
        steps.next();
        steps.markDone(3);
        assertTrue(steps.back());
        assertEquals(2, steps.currentIndex());
        assertTrue(steps.isDone(2));
        assertTrue(steps.isDone(3));
        assertEquals(2, steps.doneCount());
    }

    @Test
    public void backAtFirstStepReturnsFalse() {
        SessionSteps steps = plan();
        assertFalse(steps.back());
        assertEquals(0, steps.currentIndex());
    }

    @Test
    public void markDoneRecordsOnlyTheFirstChange() {
        SessionSteps steps = plan();
        assertTrue(steps.markDone(0));
        assertFalse(steps.markDone(0));
        assertEquals(1, steps.doneCount());
    }

    @Test
    public void outOfRangeIndexesAreRejected() {
        SessionSteps steps = plan();
        assertFalse(steps.markDone(-1));
        assertFalse(steps.markDone(10));
        assertFalse(steps.isLocked(99));
        assertNull(steps.get(10));
        assertFalse(steps.isDone(10));
    }

    @Test
    public void transferIsNeverLocked() {
        SessionSteps steps = plan();
        assertFalse(steps.isLocked(4));
    }

    @Test
    public void lastStepStopsNextAndSessionCompletesWhenAllDone() {
        List<DailySession.Item> items = new ArrayList<>();
        items.add(item(DailySession.KIND_LESSON, "A"));
        SessionSteps steps = SessionSteps.fromItems(items);
        assertFalse(steps.isComplete());
        for (int i = 0; i < 5; i++) {
            assertTrue(steps.markDone(i));
            if (i < 4) assertTrue(steps.next());
        }
        assertEquals(4, steps.currentIndex());
        assertFalse(steps.next());
        assertTrue(steps.isComplete());
        assertEquals(5, steps.doneCount());
    }
}
