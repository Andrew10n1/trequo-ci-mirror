package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R4 premium rework: pure graphic/text-budget helpers never overflow or lie. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PremiumUiTest {

    @Test
    public void clampShareBoundsAndNaN() {
        assertEquals(0f, PremiumUi.clampShare(-0.5f), 0.001f);
        assertEquals(1f, PremiumUi.clampShare(1.5f), 0.001f);
        assertEquals(0.5f, PremiumUi.clampShare(Float.NaN), 0.001f);
        assertEquals(0.39f, PremiumUi.clampShare(0.39f), 0.001f);
    }

    @Test
    public void momentumShareIsCentredAndClamped() {
        assertEquals(0.5f, PremiumUi.momentumShare(0), 0.001f);
        assertTrue(PremiumUi.momentumShare(5) > PremiumUi.momentumShare(0));
        assertTrue(PremiumUi.momentumShare(-5) < PremiumUi.momentumShare(0));
        assertEquals(PremiumUi.momentumShare(5), PremiumUi.momentumShare(99), 0.001f);
        assertEquals(PremiumUi.momentumShare(-5), PremiumUi.momentumShare(-99), 0.001f);
    }

    @Test
    public void textBudgetCountsWords() {
        assertEquals(0, PremiumUi.wordCount(null));
        assertEquals(0, PremiumUi.wordCount("  "));
        assertEquals(3, PremiumUi.wordCount("Read the game."));
        assertTrue(PremiumUi.withinTextBudget("TRAINING MODEL — NOT A PREDICTION", 6));
        assertFalse(PremiumUi.withinTextBudget(
                "one two three four five six seven eight nine ten eleven", 6));
    }

    @Test
    public void dotsFilledClamps() {
        assertEquals(0, PremiumUi.dotsFilled(-1, 3));
        assertEquals(2, PremiumUi.dotsFilled(2, 3));
        assertEquals(3, PremiumUi.dotsFilled(9, 3));
        assertEquals(0, PremiumUi.dotsFilled(2, 0));
    }

    @Test
    public void tokensMatchDesignLaw() {
        assertEquals(0xFF201438, PremiumUi.GROUND);
        assertEquals(0xFFB896FF, PremiumUi.GOLD);
        assertTrue(PremiumUi.DISPLAY_SP >= 40f);
        assertTrue(PremiumUi.TOUCH_DP >= 48);
        assertTrue(PremiumUi.NAV_HEIGHT_DP >= 56);
    }
}
