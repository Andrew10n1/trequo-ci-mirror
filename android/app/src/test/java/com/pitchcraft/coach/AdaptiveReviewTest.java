package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.HashMap;
import java.util.Map;

/**
 * The FSRS-like engine: grade mapping, stability growth and lapses, interval clamps, and the
 * confidence and difficulty signals that feed it. Robolectric because the state is org.json
 * (plain JUnit runs org.json against android.jar stubs, which throw "Stub!").
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AdaptiveReviewTest {

    private static final long NOW = 1764800000000L;

    @Test public void gradesComeFromTheQuizRatioAndWhetherTheCheckWasDue() {
        assertEquals(AdaptiveReview.GOOD, AdaptiveReview.gradeFor(1.0, false, -1));
        assertEquals(AdaptiveReview.EASY, AdaptiveReview.gradeFor(1.0, true, -1));
        assertEquals(AdaptiveReview.GOOD, AdaptiveReview.gradeFor(0.95, false, -1));
        assertEquals(AdaptiveReview.GOOD, AdaptiveReview.gradeFor(0.9, false, -1));
        assertEquals(AdaptiveReview.HARD, AdaptiveReview.gradeFor(0.75, false, -1));
        assertEquals(AdaptiveReview.HARD, AdaptiveReview.gradeFor(0.6, false, -1));
        assertEquals(AdaptiveReview.AGAIN, AdaptiveReview.gradeFor(0.59, false, -1));
        assertEquals(AdaptiveReview.AGAIN, AdaptiveReview.gradeFor(0.0, true, -1));
        assertEquals(-1, AdaptiveReview.gradeFor(-1, false, -1));
        assertEquals(-1, AdaptiveReview.gradeFor(1.5, false, -1));
    }

    @Test public void overconfidenceDoesNotChangeTheGrade() {
        // Audit Area 3 (12 Dec 2026): one channel only. The grade is recall evidence;
        // overconfidence tightens the target retrievability (next test), it no longer also
        // downgrades the grade — that counted the same signal twice in one schedule.
        assertEquals(AdaptiveReview.GOOD, AdaptiveReview.gradeFor(1.0, false, 0.5));
        assertEquals(AdaptiveReview.GOOD, AdaptiveReview.gradeFor(1.0, false, 0.69));
        assertEquals(AdaptiveReview.GOOD, AdaptiveReview.gradeFor(1.0, false, 0.70));
        assertEquals(AdaptiveReview.GOOD, AdaptiveReview.gradeFor(1.0, false, 1.0));
        assertEquals(AdaptiveReview.GOOD, AdaptiveReview.gradeFor(1.0, false, -1));
        assertEquals(AdaptiveReview.EASY, AdaptiveReview.gradeFor(1.0, true, 0.0));
        assertEquals(AdaptiveReview.AGAIN, AdaptiveReview.gradeFor(0.25, false, 0.0));
    }

    @Test public void targetRetrievabilityTightensOnlyWhileOverconfident() {
        assertEquals(0.90, AdaptiveReview.targetRetrievability(-1), 0.0001);
        assertEquals(0.93, AdaptiveReview.targetRetrievability(0.69), 0.0001);
        assertEquals(0.90, AdaptiveReview.targetRetrievability(0.70), 0.0001);
        assertEquals(0.90, AdaptiveReview.targetRetrievability(1.0), 0.0001);
    }

    @Test public void initialStabilityUsesTheDifficultyLadderAsASmallPrior() {
        assertEquals(2.5, AdaptiveReview.initialStabilityDays(AdaptiveReview.GOOD, 2), 0.0001);
        assertEquals(5.0, AdaptiveReview.initialStabilityDays(AdaptiveReview.EASY, 2), 0.0001);
        assertEquals(1.0, AdaptiveReview.initialStabilityDays(AdaptiveReview.HARD, 2), 0.0001);
        assertEquals(0.4, AdaptiveReview.initialStabilityDays(AdaptiveReview.AGAIN, 2), 0.0001);
        // Level 5: prior 1 + 0.1 * 3 = 1.3, clamped to 1.2. Level 1: 0.9.
        assertEquals(3.0, AdaptiveReview.initialStabilityDays(AdaptiveReview.GOOD, 5), 0.0001);
        assertEquals(2.25, AdaptiveReview.initialStabilityDays(AdaptiveReview.GOOD, 1), 0.0001);
        // Out-of-range levels clamp to the ladder ends: 99 clamps to 5, so the same 1.2 prior.
        assertEquals(3.0, AdaptiveReview.initialStabilityDays(AdaptiveReview.GOOD, 99), 0.0001);
    }

    @Test public void intervalsAreWholeDaysClampedToOneAnd180() {
        assertEquals(3, AdaptiveReview.intervalDays(2.5, -1));
        assertEquals(1, AdaptiveReview.intervalDays(0.4, -1));
        assertEquals(10, AdaptiveReview.intervalDays(10.0, -1));
        assertEquals(180, AdaptiveReview.intervalDays(500.0, -1));
        // Overconfident target 0.93 shortens the same stability: 2.5 -> ~1.7 -> 2 days.
        assertEquals(2, AdaptiveReview.intervalDays(2.5, 0.5));
    }

    @Test public void firstReviewWritesStateAndSchedulesFromInitialStability() {
        MapStore store = new MapStore();
        long due = AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.GOOD, -1, 2, NOW);
        assertEquals(NOW + 3 * AdaptiveReview.DAY_MS, due);
        AdaptiveReview.State state = AdaptiveReview.readState(store, "l1-1");
        assertTrue(state != null);
        assertEquals(2.5, state.stabilityDays, 0.001);
        assertEquals(5.0, state.difficulty, 0.001);
        assertEquals(1, state.reps);
        assertEquals(0, state.lapses);
        assertEquals(NOW, state.lastReviewedAt);
    }

    @Test public void repeatedGoodReviewsGrowStabilityAndDifficultyFalls() {
        MapStore store = new MapStore();
        AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.GOOD, -1, 2, NOW);
        long due = AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.GOOD, -1, 2,
                NOW + 3 * AdaptiveReview.DAY_MS);
        AdaptiveReview.State state = AdaptiveReview.readState(store, "l1-1");
        assertTrue(state != null);
        assertTrue("stability grows", state.stabilityDays > 2.5);
        assertTrue("difficulty falls on good recall", state.difficulty < 5.0);
        assertEquals(2, state.reps);
        assertTrue("second interval is longer than the first", due > NOW + 3 * AdaptiveReview.DAY_MS);
    }

    @Test public void aLapseSetsPostLapseStabilityFromPriorStateAndR() {
        MapStore store = new MapStore();
        AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.GOOD, -1, 2, NOW);
        long due = AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.AGAIN, -1, 2,
                NOW + 3 * AdaptiveReview.DAY_MS);
        AdaptiveReview.State state = AdaptiveReview.readState(store, "l1-1");
        assertTrue(state != null);
        // FSRS-shaped post-lapse: w11 x D^-w12 x ((S+1)^w13 - 1) x e^{w14(1-R)}
        // with S=2.5, D=5, R(3,2.5)=0.884 -> ~0.95 days, not a flat quarter (0.625).
        assertEquals(0.95, state.stabilityDays, 0.02);
        assertEquals(1, state.lapses);
        assertEquals(NOW + 3 * AdaptiveReview.DAY_MS + AdaptiveReview.DAY_MS, due);
    }

    @Test public void retrievabilityIsThePublishedFsrsCurve() {
        assertEquals(1.0, AdaptiveReview.retrievability(0, 2.5), 0.0001);
        // R = 0.90 exactly when elapsed equals stability, for any stability.
        assertEquals(0.90, AdaptiveReview.retrievability(2.5, 2.5), 0.0001);
        assertEquals(0.90, AdaptiveReview.retrievability(30, 30), 0.0001);
        assertTrue(AdaptiveReview.retrievability(10, 2.5) < AdaptiveReview.retrievability(3, 2.5));
        assertEquals(-1, AdaptiveReview.retrievability(3, 0), 0.0001);
    }

    @Test public void lateRecallGrowsStabilityMoreThanEarlyRecall() {
        // Same lesson, same grade: checked the same day (R~1) vs after real
        // fading. Growth is scaled by (1-R), so the late check must win by a lot.
        MapStore early = new MapStore();
        AdaptiveReview.scheduleNext(early, "l1-1", AdaptiveReview.GOOD, -1, 2, NOW);
        AdaptiveReview.scheduleNext(early, "l1-1", AdaptiveReview.GOOD, -1, 2, NOW);
        MapStore late = new MapStore();
        AdaptiveReview.scheduleNext(late, "l1-1", AdaptiveReview.GOOD, -1, 2, NOW);
        AdaptiveReview.scheduleNext(late, "l1-1", AdaptiveReview.GOOD, -1, 2,
                NOW + 10 * AdaptiveReview.DAY_MS);
        double earlyS = AdaptiveReview.readState(early, "l1-1").stabilityDays;
        double lateS = AdaptiveReview.readState(late, "l1-1").stabilityDays;
        assertEquals("same-day recheck grows almost nothing", 2.5, earlyS, 0.01);
        assertTrue("late recall grows stability", lateS > earlyS + 1.0);
    }

    @Test public void aLateLapseRetainsMoreStabilityThanAnEarlyLapse() {
        double early = AdaptiveReview.stabilityAfterLapse(10, 5, 0.99);
        double late = AdaptiveReview.stabilityAfterLapse(10, 5, 0.5);
        assertTrue(late > early);
        assertTrue("post-lapse never exceeds prior stability", late <= 10);
        assertTrue(AdaptiveReview.stabilityAfterLapse(10, 9, 0.5)
                < AdaptiveReview.stabilityAfterLapse(10, 2, 0.5));
    }

    @Test public void gradedReviewsWithPriorStateAreLoggedWithPredictedR() {
        MapStore store = new MapStore();
        AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.GOOD, -1, 2, 1.0, NOW);
        assertEquals("first review has no prediction to log", 0, ReviewLog.entries(store).length());
        AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.HARD, 0.8, 2, 0.75,
                NOW + 3 * AdaptiveReview.DAY_MS);
        assertEquals(1, ReviewLog.entries(store).length());
        org.json.JSONObject entry = ReviewLog.entries(store).optJSONObject(0);
        assertEquals("l1-1", entry.optString("lessonId"));
        assertEquals(3.0, entry.optDouble("elapsedDays"), 0.001);
        assertEquals(AdaptiveReview.retrievability(3, 2.5), entry.optDouble("predictedR"), 0.001);
        assertEquals(AdaptiveReview.HARD, entry.optInt("grade"));
        assertEquals(0.75, entry.optDouble("ratio"), 0.001);
        assertEquals(0.8, entry.optDouble("certainAccuracy"), 0.001);
    }

    @Test public void malformedStateReadsAsNoHistoryAndNoGradeWritesNothing() {
        MapStore store = new MapStore();
        assertNull(AdaptiveReview.readState(store, "l1-1"));
        store.put(AdaptiveReview.stateKey("l1-1"), "not json");
        assertNull(AdaptiveReview.readState(store, "l1-1"));
        long due = AdaptiveReview.scheduleNext(store, "l1-1", AdaptiveReview.GOOD, -1, 2, NOW);
        assertEquals(NOW + 3 * AdaptiveReview.DAY_MS, due);
        assertEquals(0L, AdaptiveReview.scheduleNext(store, "l1-2", -1, -1, 2, NOW));
        assertNull(AdaptiveReview.readState(store, "l1-2"));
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
