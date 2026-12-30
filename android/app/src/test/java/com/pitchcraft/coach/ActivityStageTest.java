package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R9 cluster C kit pure rules: progress, index, one-line, budget, steps. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ActivityStageTest {

    @Test
    public void progressShareClampsAndNeverNaNs() {
        assertEquals(0f, ActivityStage.progressShare(0, 0), 0.001f);
        assertEquals(0f, ActivityStage.progressShare(3, 0), 0.001f);
        assertEquals(0.5f, ActivityStage.progressShare(1, 2), 0.001f);
        assertEquals(1f, ActivityStage.progressShare(9, 4), 0.001f);
        assertEquals(0f, ActivityStage.progressShare(-2, 4), 0.001f);
    }

    @Test
    public void indexIsTwoDigitThenPlain() {
        assertEquals("00", ActivityStage.index(0));
        assertEquals("01", ActivityStage.index(1));
        assertEquals("09", ActivityStage.index(9));
        assertEquals("10", ActivityStage.index(10));
        assertEquals("123", ActivityStage.index(123));
    }

    @Test
    public void oneLineCollapsesAndCutsAtWordBoundary() {
        assertEquals("", ActivityStage.oneLine(null, 10));
        assertEquals("a b c", ActivityStage.oneLine("  a\n b   c ", 20));
        assertEquals("the quick…", ActivityStage.oneLine("the quick brown fox", 10));
        assertTrue(ActivityStage.oneLine("supercalifragilistic", 6).length() <= 7);
    }

    @Test
    public void budgetAndStepsDelegateToPremiumRules() {
        assertTrue(ActivityStage.withinBudget("Watch the pros", 6));
        assertFalse(ActivityStage.withinBudget(
                "one two three four five six seven", 6));
        assertEquals(0, ActivityStage.stepFilled(0, 3));
        assertEquals(2, ActivityStage.stepFilled(2, 3));
        assertEquals(3, ActivityStage.stepFilled(9, 3));
        assertEquals(0, ActivityStage.stepFilled(1, 0));
    }
}
