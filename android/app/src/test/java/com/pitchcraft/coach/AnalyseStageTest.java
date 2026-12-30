package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R9-B kit pure helpers: whole-word labels, caption/drawer budgets. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AnalyseStageTest {
    @Test public void shortLabelKeepsWholeWordsOnly() {
        assertEquals("Lime us red opponent",
                AnalyseStage.shortLabel("Lime us red opponent ringed goal", 4));
        assertEquals("", AnalyseStage.shortLabel(null, 4));
        assertEquals("", AnalyseStage.shortLabel("   ", 4));
        assertEquals("one", AnalyseStage.shortLabel("  one  ", 4));
    }

    @Test public void captionAndDrawerBudgets() {
        String longCopy = "one two three four five six seven eight nine ten eleven twelve thirteen";
        assertTrue(PremiumUi.withinTextBudget(AnalyseStage.caption(longCopy), 12));
        assertTrue(PremiumUi.withinTextBudget(AnalyseStage.drawerLabel(longCopy), 6));
    }

    @Test public void shareLabelDetection() {
        assertTrue(AnalyseStage.isShareLabel("Share board image"));
        assertFalse(AnalyseStage.isShareLabel("Save scenario"));
        assertFalse(AnalyseStage.isShareLabel(null));
    }

    /**
     * A pitch-diagram caption shrinks to its own column instead of running into the next one:
     * at 320dp with a 2.0x font scale "DEFENSIVE" and "MIDDLE" drew over each other.
     */
    @Test public void pitchCaptionsShrinkToTheirColumn() {
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setLetterSpacing(0.1f);
        float column = 101f;
        float start = 18f * 2f;   // 9sp label at a 2.0x font scale
        for (String name : new String[]{"DEFENSIVE", "MIDDLE", "ATTACKING"}) {
            float size = AnalyseStage.fitText(p, name, column, start, 7f);
            p.setTextSize(size);
            assertTrue(name + " still overflows its third at " + size + "px",
                    p.measureText(name) <= column);
        }
        // A short label keeps its size; the floor stops the shrink.
        assertEquals(start, AnalyseStage.fitText(p, "MID", column, start, 7f), 0.01f);
        assertTrue(AnalyseStage.fitText(p, "A VERY LONG CAPTION HERE", 40f, start, 7f) >= 7f);
    }
}
