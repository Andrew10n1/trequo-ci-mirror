package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The 1–20 rubric (SkillRating): anchor points, band width, words and the unrated start. */
public class SkillRatingTest {

    @Test public void judgedLevelsMapToAnchorPoints() {
        assertEquals(1, SkillRating.rating(1.0));
        assertEquals(11, SkillRating.rating(2.0));
        assertEquals(20, SkillRating.rating(3.0));
    }

    @Test public void levelsOutsideTheJudgedScaleAreClamped() {
        assertEquals(1, SkillRating.rating(0.2));
        assertEquals(20, SkillRating.rating(4.0));
    }

    @Test public void noLevelIsUnratedNotZero() {
        assertEquals(-1, SkillRating.rating(-1));
        assertEquals("Unrated", SkillRating.word(-1));
        assertEquals("Unrated", SkillRating.describe(-1, 0, 0));
    }

    @Test public void bandNarrowsWithRecordsAndWidensWithSpread() {
        assertEquals(7, SkillRating.band(1, 0));
        assertEquals(4, SkillRating.band(2, 0));
        assertTrue(SkillRating.band(2, 1) > SkillRating.band(2, 0));
        assertTrue(SkillRating.band(10, 0) < SkillRating.band(2, 0));
        assertEquals(SkillRating.MAX_BAND, SkillRating.band(1, 5));
    }

    @Test public void wordsFollowTheRubricBands() {
        assertEquals("Developing", SkillRating.word(1));
        assertEquals("Developing", SkillRating.word(6));
        assertEquals("Competent", SkillRating.word(7));
        assertEquals("Competent", SkillRating.word(13));
        assertEquals("Strong", SkillRating.word(14));
        assertEquals("Strong", SkillRating.word(20));
    }

    @Test public void describeShowsRatingBandAndEvidenceCount() {
        assertEquals("Competent 11/20 ± 4 · n=2", SkillRating.describe(2.0, 2, 0));
    }

    @Test public void bandDisplayClampsToScaleAsRange() {
        // Before: "Strong 20/20 ± 7" / "Developing 1/20 ± 7" (impossible).
        assertEquals("Strong 20/20 \u00b7 range 13\u201320 \u00b7 provisional \u00b7 n=1",
                SkillRating.describe(3.0, 1, 0));
        assertEquals("Developing 1/20 \u00b7 range 1\u20138 \u00b7 provisional \u00b7 n=1",
                SkillRating.describe(1.0, 1, 0));
        // Mid-scale display unchanged.
        assertEquals("Competent 11/20 \u00b1 4 \u00b7 n=2", SkillRating.describe(2.0, 2, 0));
    }

    @Test public void singleSourceRepeatsCannotDisplayStrong() {
        // Five level-3 repeats of one scenario: effectiveN capped at 2,
        // displayed rating capped at 13, labelled single source.
        String text = SkillRating.describe(3.0, 5, 0, 2, 1);
        assertEquals("Competent 13/20 \u00b1 4 \u00b7 single source \u00b7 n=5", text);
        // Same evidence across two sources displays normally.
        assertTrue(SkillRating.describe(3.0, 5, 0, 4, 2).startsWith("Strong 20/20"));
    }

    @Test public void singleRecordIsProvisional() {
        String text = SkillRating.describe(1.0, 1, 0);
        assertTrue(text, text.contains("provisional"));
        assertTrue(text, text.endsWith("n=1"));
        assertFalse(SkillRating.describe(2.0, 2, 0).contains("provisional"));
    }
}
