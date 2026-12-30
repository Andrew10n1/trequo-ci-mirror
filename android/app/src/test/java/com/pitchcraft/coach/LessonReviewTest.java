package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The lesson recall schedule: the adaptive intervals, the legacy no-evidence seed, due windows
 * and the order the revision card lists lessons in. Robolectric because the schedule reads the
 * confidence log and the adaptive state, both org.json (plain JUnit runs org.json against
 * android.jar stubs, which throw "Stub!").
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonReviewTest {

    private static final long NOW = 1764800000000L;

    @Test public void legacySeedTableIsUnchangedWithoutQuizEvidence() {
        assertEquals(1, LessonReview.intervalDays(-3));
        assertEquals(1, LessonReview.intervalDays(0));
        assertEquals(3, LessonReview.intervalDays(1));
        assertEquals(7, LessonReview.intervalDays(2));
        assertEquals(14, LessonReview.intervalDays(3));
        assertEquals(14, LessonReview.intervalDays(99));
    }

    @Test public void legacyDueTimeIsAssessedTimePlusTheSeedInterval() {
        assertEquals(NOW + 3 * LessonReview.DAY_MS, LessonReview.dueAt(1, NOW));
        assertEquals(NOW + 14 * LessonReview.DAY_MS, LessonReview.dueAt(3, NOW));
    }

    @Test public void scheduleWithoutAQuizScoreFallsBackToTheLegacySeed() {
        MapStore store = new MapStore();
        LessonReview.schedule(store, "l1-1", 2, NOW);
        assertEquals(NOW, LessonReview.last(store, "l1-1"));
        assertEquals(NOW + 7 * LessonReview.DAY_MS, LessonReview.due(store, "l1-1"));
        assertFalse(LessonReview.isDue(LessonReview.due(store, "l1-1"), NOW + 6 * LessonReview.DAY_MS));
        assertTrue(LessonReview.isDue(LessonReview.due(store, "l1-1"), NOW + 7 * LessonReview.DAY_MS));
    }

    @Test public void aBetterMasteryLevelSeedsFurtherOutWithoutAQuizScore() {
        MapStore store = new MapStore();
        LessonReview.schedule(store, "l1-1", 0, NOW);
        long shallow = LessonReview.due(store, "l1-1");
        LessonReview.schedule(store, "l1-1", 3, NOW);
        assertTrue(LessonReview.due(store, "l1-1") > shallow);
    }

    @Test public void aPerfectFreshQuizSchedulesTheFirstAdaptiveReviewInThreeDays() {
        MapStore store = new MapStore();
        store.put("quiz.l1-1", "4/4");
        LessonReview.schedule(store, "l1-1", 2, NOW);
        // Fresh perfect quiz: Good recall, first review, stability 2.5 days -> 3-day interval.
        assertEquals(NOW + 3 * LessonReview.DAY_MS, LessonReview.due(store, "l1-1"));
        AdaptiveReview.State state = AdaptiveReview.readState(store, "l1-1");
        assertTrue(state != null);
        assertEquals(2.5, state.stabilityDays, 0.001);
        assertEquals(1, state.reps);
    }

    @Test public void aFailedQuizComesBackTomorrow() {
        MapStore store = new MapStore();
        store.put("quiz.l1-1", "2/4");
        LessonReview.schedule(store, "l1-1", 2, NOW);
        // 2/4 is Again: initial stability 0.4 days, clamped to a 1-day interval.
        assertEquals(NOW + LessonReview.DAY_MS, LessonReview.due(store, "l1-1"));
    }

    @Test public void aPerfectDueRecallCheckPushesFurtherOutThanAFreshOne() {
        MapStore store = new MapStore();
        store.put("quiz.l1-1", "4/4");
        LessonReview.schedule(store, "l1-1", 2, NOW - 30 * LessonReview.DAY_MS);
        assertEquals(NOW - 27 * LessonReview.DAY_MS, LessonReview.due(store, "l1-1"));
        // Same perfect quiz, now as a due recall check 30 days on: Easy after
        // real fading (R~0.51), growth scaled by (1-R) hits the 3x cap:
        // stability 2.5 -> 7.5 days, an 8-day interval.
        LessonReview.schedule(store, "l1-1", 2, NOW);
        assertEquals(NOW + 8 * LessonReview.DAY_MS, LessonReview.due(store, "l1-1"));
    }

    @Test public void aFailedDueRecallCheckIsALapseAndComesBackTomorrow() {
        MapStore store = new MapStore();
        store.put("quiz.l1-1", "4/4");
        LessonReview.schedule(store, "l1-1", 2, NOW - 30 * LessonReview.DAY_MS);
        store.put("quiz.l1-1", "1/4");
        LessonReview.schedule(store, "l1-1", 2, NOW);
        // Lapse 30 days on: post-lapse stability from prior S/D/R, still a 1-day interval.
        assertEquals(NOW + LessonReview.DAY_MS, LessonReview.due(store, "l1-1"));
        AdaptiveReview.State state = AdaptiveReview.readState(store, "l1-1");
        assertTrue(state != null);
        assertEquals(1, state.lapses);
    }

    @Test public void anOverconfidentLearnerIsCheckedSooner() {
        MapStore store = new MapStore();
        // "Certain" right 3 of 12 times: accuracy 0.25, below the 0.70 threshold, on a sample
        // big enough for ConfidenceCalibration.MIN_CERTAIN_N (10) to read the aggregate.
        ConfidenceCalibration.record(store, "s1", "pressing", 3, false, true, 100L);
        ConfidenceCalibration.record(store, "s2", "pressing", 3, false, true, 200L);
        ConfidenceCalibration.record(store, "s3", "pressing", 3, false, true, 300L);
        ConfidenceCalibration.record(store, "s4", "pressing", 3, false, true, 400L);
        ConfidenceCalibration.record(store, "s5", "pressing", 3, false, true, 500L);
        ConfidenceCalibration.record(store, "s6", "pressing", 3, false, true, 600L);
        ConfidenceCalibration.record(store, "s7", "pressing", 3, false, true, 700L);
        ConfidenceCalibration.record(store, "s8", "pressing", 3, false, true, 800L);
        ConfidenceCalibration.record(store, "s9", "pressing", 3, false, true, 900L);
        ConfidenceCalibration.record(store, "s10", "pressing", 3, true, true, 1000L);
        ConfidenceCalibration.record(store, "s11", "pressing", 3, true, true, 1100L);
        ConfidenceCalibration.record(store, "s12", "pressing", 3, true, true, 1200L);
        store.put("quiz.l1-1", "4/4");
        LessonReview.schedule(store, "l1-1", 2, NOW);
        // Single-counted overconfidence (12 Dec 2026, audit Area 3, PR #60): the accuracy below
        // 0.70 tightens only the target retrievability, 0.90 -> 0.93, and leaves the grade at
        // Good. Also grading the Good down to Hard would count the same confidence signal twice
        // in one schedule, which is the double-counting the audit found; the learner is still
        // checked sooner than an unadapted Good (2 days here, 3 without the signal), but through
        // the target instead of a second penalty.
        double certainAccuracy = ConfidenceCalibration.certainAccuracy(store);
        int expectedDays = AdaptiveReview.intervalDays(
                AdaptiveReview.initialStabilityDays(AdaptiveReview.GOOD, 2), certainAccuracy);
        assertTrue("fixture must read as overconfident", certainAccuracy < AdaptiveReview.OVERCONFIDENT_THRESHOLD);
        int unadaptedDays = AdaptiveReview.intervalDays(
                AdaptiveReview.initialStabilityDays(AdaptiveReview.GOOD, 2),
                AdaptiveReview.TARGET_RETRIEVABILITY);
        assertEquals(unadaptedDays - 1, expectedDays);
        assertEquals(NOW + expectedDays * LessonReview.DAY_MS, LessonReview.due(store, "l1-1"));
    }

    @Test public void unscheduledAndBlankLessonsAreNotListedAsDue() {
        MapStore store = new MapStore();
        assertEquals(Collections.<String>emptyList(), LessonReview.dueLessons(Arrays.asList("l1-1", " ", null), store, NOW));
    }

    @Test public void dueLessonsAreOldestFirstThenNeverScheduled() {
        MapStore store = new MapStore();
        LessonReview.schedule(store, "late", 0, NOW - 2 * LessonReview.DAY_MS);
        LessonReview.schedule(store, "early", 0, NOW - 5 * LessonReview.DAY_MS);
        LessonReview.schedule(store, "future", 3, NOW);
        store.put("quiz.legacy", "2/4");
        store.put("quiz.current", "4/4");
        LessonReview.schedule(store, "current", 2, NOW);
        List<String> due = LessonReview.dueLessons(
                Arrays.asList("future", "late", "current", "legacy", "early", "never-seen"), store, NOW);
        assertEquals(Arrays.asList("early", "late", "legacy"), due);
    }

    @Test public void finishedQuizWithoutAScheduleCountsAsNeverReviewed() {
        MapStore store = new MapStore();
        assertFalse(LessonReview.hasFinishedQuiz(store, "l1-1"));
        store.put("quiz.l1-1", "3/5");
        assertTrue(LessonReview.hasFinishedQuiz(store, "l1-1"));
        assertEquals(Collections.singletonList("l1-1"), LessonReview.dueLessons(Collections.singletonList("l1-1"), store, NOW));
        store.put("quiz.l1-2", "not a score");
        assertFalse(LessonReview.hasFinishedQuiz(store, "l1-2"));
    }

    @Test public void malformedStoredDueDateIsTreatedAsUnscheduled() {
        MapStore store = new MapStore();
        store.put("review.due.l1-1", "yesterday");
        assertEquals(0L, LessonReview.due(store, "l1-1"));
        assertFalse(LessonReview.isDue(0L, NOW));
    }

    @Test public void resultTextStatesTheLegacyIntervalInDays() {
        assertTrue(LessonReview.nextReviewText(0).contains("in 1 day."));
        assertTrue(LessonReview.nextReviewText(2).contains("in 7 days."));
        assertTrue(LessonReview.nextReviewText(3).contains("in 14 days."));
    }

    @Test public void resultTextStatesTheStoredDueDateWhenThereIsOne() {
        MapStore store = new MapStore();
        store.put("quiz.l1-1", "4/4");
        LessonReview.schedule(store, "l1-1", 2, NOW);
        assertTrue(LessonReview.nextReviewText(store, "l1-1", 2, NOW).contains("in 3 days."));
        assertTrue(LessonReview.nextReviewText(store, "l1-1", 2, NOW + 4 * LessonReview.DAY_MS)
                .contains("due now"));
    }

    @Test public void dueLessonsAreOrderedByPredictedRetrievability() {
        MapStore store = new MapStore();
        // Both due; "faded" was reviewed longer ago at the same stability, so
        // its predicted R is lower and it is checked first even though
        // "recent" has the older due date.
        store.put("quiz.faded", "4/4");
        LessonReview.schedule(store, "faded", 2, NOW - 20 * LessonReview.DAY_MS);
        store.put("quiz.recent", "4/4");
        LessonReview.schedule(store, "recent", 2, NOW - 4 * LessonReview.DAY_MS);
        store.put("review.due.recent", String.valueOf(NOW - 10 * LessonReview.DAY_MS));
        List<String> due = LessonReview.dueLessons(Arrays.asList("recent", "faded"), store, NOW);
        assertEquals(Arrays.asList("faded", "recent"), due);
        String line = LessonReview.dueRecallLine(store, "faded", NOW);
        assertTrue(line.contains("model expects ~"));
        assertTrue(line.contains("estimate"));
    }

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();

        @Override public String get(String key, String fallback) {
            String value = values.get(key);
            return value == null ? fallback : value;
        }

        @Override public void put(String key, String value) {
            values.put(key, value);
        }
    }
}
