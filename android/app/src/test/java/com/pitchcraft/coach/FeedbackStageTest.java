package com.pitchcraft.coach;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R9 closure cluster A: pure helpers behind the premium stage. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FeedbackStageTest {

    @Test
    public void formationLinesParsesShape() {
        assertArrayEquals(new int[]{4, 3, 3}, FeedbackStage.formationLines("4-3-3"));
        assertArrayEquals(new int[]{3, 5, 2}, FeedbackStage.formationLines(" 3-5-2 "));
    }

    @Test
    public void formationLinesRejectsInvalid() {
        assertEquals(0, FeedbackStage.formationLines(null).length);
        assertEquals(0, FeedbackStage.formationLines("").length);
        assertEquals(0, FeedbackStage.formationLines("4-x-3").length);
        assertEquals(0, FeedbackStage.formationLines("9-9-9").length);
    }

    @Test
    public void clipWordsNeverCutsMidWord() {
        assertEquals("one two…", FeedbackStage.clipWords("one two three four", 2));
        assertEquals("one two", FeedbackStage.clipWords("one two", 5));
        assertEquals("", FeedbackStage.clipWords(null, 3));
        assertTrue(PremiumUi.withinTextBudget(
                FeedbackStage.clipWords("a b c d e f g h", 6).replace("…", ""), 6));
    }

    @Test
    public void accentPalettePresentationMetadata() {
        assertTrue(AccentPalette.byId(AccentPalette.DEFAULT_ID).isDefault());
        assertEquals("ROYAL VIOLET", AccentPalette.byId("royal_gold").kicker());
    }
}
