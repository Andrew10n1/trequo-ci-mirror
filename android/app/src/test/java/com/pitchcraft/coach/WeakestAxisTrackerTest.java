package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane 6 deepening 4: the weakest-axis tracker (2026-12-04). Runs under Robolectric (org.json is the Android-framework copy here).
 * Written, not run: no compile / test / device / CI is possible in this environment.
 */
/**
 * Runs under Robolectric: the code under test stores state as org.json, and the
 * project has no org.json:json dependency, so on plain JUnit every org.json call
 * throws RuntimeException("Stub!") against android.jar (same root cause as
 * PR #6 and PR #10).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class WeakestAxisTrackerTest {

    private static final class MemoryStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();

        @Override
        public String get(String key, String fallback) {
            String v = map.get(key);
            return v == null ? fallback : v;
        }

        @Override
        public void put(String key, String value) {
            map.put(key, value);
        }
    }

    @Test
    public void emptyStoreHasNothingToSteerAt() {
        WeakestAxisTracker.Summary s = WeakestAxisTracker.read(new MemoryStore());
        assertEquals("", s.lastAxis);
        assertEquals(0, s.streak);
        assertEquals("", s.weakestAxis);
        assertEquals(0, s.runs);
        assertEquals("", s.steersAt());
        assertEquals("No scored runs yet — nothing to steer at.", s.summaryLine());
        assertEquals("", WeakestAxisTracker.read(null).lastAxis);
    }

    @Test
    public void oneWeakRunIsNoiseNotASteer() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.record(kv, "falsification");
        WeakestAxisTracker.Summary s = WeakestAxisTracker.read(kv);
        assertEquals("falsification", s.lastAxis);
        assertEquals(1, s.streak);
        assertEquals("falsification", s.weakestAxis);
        assertEquals(1, s.weakestCount);
        assertEquals(1, s.runs);
        assertEquals("", s.steersAt());
        assertEquals("falsification has been the weakest axis in 1 of the last 1 scored run.",
                s.summaryLine());
    }

    @Test
    public void twoInARowSteersAtThatAxis() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.record(kv, "falsification");
        WeakestAxisTracker.record(kv, "falsification");
        WeakestAxisTracker.Summary s = WeakestAxisTracker.read(kv);
        assertEquals(2, s.streak);
        assertEquals("falsification", s.steersAt());
        assertEquals("falsification has been the weakest axis in 2 of the last 2 scored runs, 2 in a row.",
                s.summaryLine());
    }

    @Test
    public void streakResetsWhenAnotherAxisIsWeakest() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.record(kv, "falsification");
        WeakestAxisTracker.record(kv, "falsification");
        WeakestAxisTracker.record(kv, "observation");
        WeakestAxisTracker.Summary s = WeakestAxisTracker.read(kv);
        assertEquals("observation", s.lastAxis);
        assertEquals(1, s.streak);
        assertEquals("", s.steersAt());
        // Most frequent overall is still falsification (2 of 3).
        assertEquals("falsification", s.weakestAxis);
        assertEquals(2, s.weakestCount);
        assertEquals(3, s.runs);
    }

    @Test
    public void mostFrequentBreaksTiesTowardsFixedAxisOrder() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.record(kv, "interpretation");
        WeakestAxisTracker.record(kv, "observation");
        WeakestAxisTracker.Summary s = WeakestAxisTracker.read(kv);
        assertEquals("observation", s.weakestAxis);
    }

    @Test
    public void historyIsCappedAtTenRuns() {
        MemoryStore kv = new MemoryStore();
        for (int i = 0; i < 12; i++) {
            WeakestAxisTracker.record(kv, i % 2 == 0 ? "falsification" : "observation");
        }
        WeakestAxisTracker.Summary s = WeakestAxisTracker.read(kv);
        assertEquals(10, s.runs);
        // Last 10 of fals, obs, fals, obs... starting with fals: 5 each, last is obs.
        assertEquals("observation", s.lastAxis);
        assertEquals(1, s.streak);
        assertEquals("observation", s.weakestAxis);
    }

    @Test
    public void unknownAxesAndNullStoreAreIgnored() {
        MemoryStore kv = new MemoryStore();
        WeakestAxisTracker.record(kv, null);
        WeakestAxisTracker.record(kv, "");
        WeakestAxisTracker.record(kv, "not-an-axis");
        WeakestAxisTracker.record(null, "falsification");
        assertEquals(0, WeakestAxisTracker.read(kv).runs);
    }

    @Test
    public void weakestAxisOfTakesTheFirstOnATie() {
        assertEquals("falsification", WeakestAxisTracker.weakestAxisOf(8, 4, 0, 4));
        assertEquals("interpretation", WeakestAxisTracker.weakestAxisOf(8, 4, 9, 4));
        assertEquals("observation", WeakestAxisTracker.weakestAxisOf(0, 0, 0, 0));
    }

    @Test
    public void rubricRecordFeedsTheTracker() {
        MemoryStore kv = new MemoryStore();
        FeedbackRubric rubric = new FeedbackRubric(kv);
        assertEquals(0, rubric.weakestAxisSummary().runs);
        FeedbackRubric.RubricResult lowFalsification =
                new FeedbackRubric.RubricResult(8, 4, 0, 4, "", "", "", "");
        rubric.record(lowFalsification, "ex-1", "decision");
        WeakestAxisTracker.Summary afterOne = rubric.weakestAxisSummary();
        assertEquals(1, afterOne.runs);
        assertEquals("falsification", afterOne.lastAxis);
        assertEquals("", afterOne.steersAt());
        rubric.record(lowFalsification, "ex-1", "decision");
        WeakestAxisTracker.Summary afterTwo = rubric.weakestAxisSummary();
        assertEquals(2, afterTwo.runs);
        assertEquals(2, afterTwo.streak);
        assertEquals("falsification", afterTwo.steersAt());
    }

    @Test
    public void unrecordedRunsNeverCount() {
        MemoryStore kv = new MemoryStore();
        FeedbackRubric rubric = new FeedbackRubric(kv);
        rubric.record(null, "ex-1", "decision");
        rubric.record(new FeedbackRubric.RubricResult(8, 4, 0, 4, "", "", "", ""), "", "decision");
        assertEquals(0, rubric.weakestAxisSummary().runs);
    }
}
