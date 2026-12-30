package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Journey maths for the magazine's section index (Lane B, ui-ux-transformation, 3 Dec 2026).
 * Pure logic: no Activity, no store, no Robolectric views — the runner only matches the repo's
 * test pattern (see StudyMatchesTest).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LearnJourneyModelTest {

    @Test public void lockedBeatsMastery() {
        assertEquals(LearnJourneyModel.StopState.LOCKED,
                LearnJourneyModel.stateOf(false, 3, false, false));
        assertEquals(LearnJourneyModel.StopState.LOCKED,
                LearnJourneyModel.stateOf(false, 0, false, true));
    }

    @Test public void proficientIsDoneUnlessReviewDue() {
        assertEquals(LearnJourneyModel.StopState.DONE,
                LearnJourneyModel.stateOf(true, 2, false, false));
        assertEquals(LearnJourneyModel.StopState.DONE,
                LearnJourneyModel.stateOf(true, 3, false, false));
        assertEquals(LearnJourneyModel.StopState.REVIEW_DUE,
                LearnJourneyModel.stateOf(true, 2, true, false));
        assertEquals(LearnJourneyModel.StopState.REVIEW_DUE,
                LearnJourneyModel.stateOf(true, 3, true, false));
    }

    @Test public void firstUnfinishedIsCurrentTheRestAreOpen() {
        assertEquals(LearnJourneyModel.StopState.CURRENT,
                LearnJourneyModel.stateOf(true, 0, false, true));
        assertEquals(LearnJourneyModel.StopState.CURRENT,
                LearnJourneyModel.stateOf(true, 1, false, true));
        assertEquals(LearnJourneyModel.StopState.OPEN,
                LearnJourneyModel.stateOf(true, 0, false, false));
        assertEquals(LearnJourneyModel.StopState.OPEN,
                LearnJourneyModel.stateOf(true, 1, false, false));
    }

    @Test public void reviewDueIsStillProficient() {
        assertTrue(LearnJourneyModel.isProficient(LearnJourneyModel.StopState.DONE));
        assertTrue(LearnJourneyModel.isProficient(LearnJourneyModel.StopState.REVIEW_DUE));
        assertFalse(LearnJourneyModel.isProficient(LearnJourneyModel.StopState.CURRENT));
        assertFalse(LearnJourneyModel.isProficient(LearnJourneyModel.StopState.OPEN));
        assertFalse(LearnJourneyModel.isProficient(LearnJourneyModel.StopState.LOCKED));
    }

    @Test public void firstOpenIndexFindsTheNextFeature() {
        assertEquals(2, LearnJourneyModel.firstOpenIndex(new int[]{2, 3, 0, 1}));
        assertEquals(0, LearnJourneyModel.firstOpenIndex(new int[]{0, 2, 2}));
        assertEquals(-1, LearnJourneyModel.firstOpenIndex(new int[]{2, 2, 3}));
        assertEquals(-1, LearnJourneyModel.firstOpenIndex(new int[]{}));
        assertEquals(-1, LearnJourneyModel.firstOpenIndex(null));
    }

    @Test public void proficientCountCountsMasteryTwoAndAbove() {
        assertEquals(2, LearnJourneyModel.proficientCount(new int[]{0, 2, 3, 1}));
        assertEquals(0, LearnJourneyModel.proficientCount(new int[]{0, 1, 1}));
        assertEquals(0, LearnJourneyModel.proficientCount(null));
    }

    @Test public void stateWordsAreDistinctAndNonEmpty() {
        java.util.Set<String> words = new java.util.HashSet<>();
        for (LearnJourneyModel.StopState state : LearnJourneyModel.StopState.values()) {
            String word = LearnJourneyModel.stateWord(state);
            assertFalse(state.name(), word.isEmpty());
            assertTrue(state.name(), words.add(word));
        }
        assertEquals("Next", LearnJourneyModel.stateWord(LearnJourneyModel.StopState.CURRENT));
        assertEquals("Locked", LearnJourneyModel.stateWord(LearnJourneyModel.StopState.LOCKED));
    }

    @Test public void stopCarriesItsOwnData() {
        LearnJourneyModel.Stop stop = new LearnJourneyModel.Stop(4, "l4", "Gegenpressing",
                LearnJourneyModel.StopState.CURRENT, "3/4", "", false);
        assertEquals(4, stop.number);
        assertEquals("l4", stop.id);
        assertEquals("Gegenpressing", stop.title);
        assertEquals(LearnJourneyModel.StopState.CURRENT, stop.state);
        assertEquals("3/4", stop.score);
        assertEquals("", stop.hint);
        assertFalse(stop.reviewDue);
        // A stop is not the session lesson unless LearnHub says so.
        assertFalse(stop.session);
        stop.session = true;
        assertTrue(stop.session);
    }

    @Test public void stateGlyphsAreIconsNotWords() {
        // Done and review-due share the check; the next stop is the play arrow; open and
        // locked stops show their number instead (empty glyph).
        assertEquals("\u2713", LearnJourneyModel.stateGlyph(LearnJourneyModel.StopState.DONE));
        assertEquals("\u2713", LearnJourneyModel.stateGlyph(LearnJourneyModel.StopState.REVIEW_DUE));
        assertEquals("\u25B6", LearnJourneyModel.stateGlyph(LearnJourneyModel.StopState.CURRENT));
        assertEquals("", LearnJourneyModel.stateGlyph(LearnJourneyModel.StopState.OPEN));
        assertEquals("", LearnJourneyModel.stateGlyph(LearnJourneyModel.StopState.LOCKED));
        assertTrue(LearnJourneyModel.showsNumber(LearnJourneyModel.StopState.OPEN));
        assertTrue(LearnJourneyModel.showsNumber(LearnJourneyModel.StopState.LOCKED));
        assertFalse(LearnJourneyModel.showsNumber(LearnJourneyModel.StopState.DONE));
        assertFalse(LearnJourneyModel.showsNumber(LearnJourneyModel.StopState.REVIEW_DUE));
        assertFalse(LearnJourneyModel.showsNumber(LearnJourneyModel.StopState.CURRENT));
    }

    // ---- T3 (4 Dec 2026): the training-schedule table row ----

    @Test public void trackSummaryFindsNextLessonAndProgress() {
        LearnJourneyModel.TrackSummary s = LearnJourneyModel.summarise(new int[]{2, 3, 0, 1});
        assertEquals(4, s.total);
        assertEquals(2, s.proficient);
        assertEquals(2, s.nextIndex);
        assertEquals(0.5f, s.progress(), 0.001f);
        assertFalse(s.complete());
    }

    @Test public void trackSummaryCompleteWhenNothingIsOpen() {
        LearnJourneyModel.TrackSummary s = LearnJourneyModel.summarise(new int[]{2, 2, 3});
        assertEquals(3, s.total);
        assertEquals(3, s.proficient);
        assertEquals(-1, s.nextIndex);
        assertEquals(1.0f, s.progress(), 0.001f);
        assertTrue(s.complete());
    }

    @Test public void trackSummaryEmptyAndNullAreNotComplete() {
        LearnJourneyModel.TrackSummary empty = LearnJourneyModel.summarise(new int[]{});
        assertEquals(0, empty.total);
        assertEquals(0, empty.proficient);
        assertEquals(-1, empty.nextIndex);
        assertEquals(0f, empty.progress(), 0.001f);
        assertFalse(empty.complete());
        LearnJourneyModel.TrackSummary missing = LearnJourneyModel.summarise(null);
        assertEquals(0, missing.total);
        assertEquals(0, missing.proficient);
        assertEquals(-1, missing.nextIndex);
        assertFalse(missing.complete());
    }

    @Test public void trackSummaryFirstLessonOpen() {
        LearnJourneyModel.TrackSummary s = LearnJourneyModel.summarise(new int[]{0, 2, 2});
        assertEquals(0, s.nextIndex);
        assertEquals(2, s.proficient);
        assertEquals(2f / 3f, s.progress(), 0.001f);
        assertFalse(s.complete());
    }
}
