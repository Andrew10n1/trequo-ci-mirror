package com.pitchcraft.coach;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Narrow-window / XL layout helpers: 320dp and large text must not
 *  overlap discs, ellipsise chip wording, or break tile headings. */
public class UiNarrowLayoutTest {

    @Test
    public void routeDiscFitsItsStopAt320AndKeepsDesignSizeAt411() {
        assertEquals(56, CreateJourneyMap.routeDiscDp(411));
        assertEquals(56, CreateJourneyMap.routeDiscDp(0));
        int disc320 = CreateJourneyMap.routeDiscDp(320);
        assertTrue("disc " + disc320 + " must fit the ~42dp stop", disc320 <= 42);
        assertTrue(disc320 >= 36);
        assertTrue(CreateJourneyMap.routeDiscDp(360) < 56);
    }

    @Test
    public void glossaryAndLanguageChipsDropColumnsWhenNarrowOrXl() {
        assertEquals(3, LessonGlossaryPanel.chipColumns(411, 1.0f));
        assertEquals(2, LessonGlossaryPanel.chipColumns(320, 1.0f));
        assertEquals(2, LessonGlossaryPanel.chipColumns(411, 1.6f));
        assertEquals(1, LessonGlossaryPanel.chipColumns(411, 2.0f));
        assertEquals(1, LessonGlossaryPanel.chipColumns(320, 2.0f));
        assertEquals(LessonGlossaryPanel.chipColumns(320, 1.0f),
                LessonLanguageControl.chipColumns(320, 1.0f));
    }

    @Test
    public void shellGridsStackAt320AsWellAsLargeText() {
        assertEquals(2, ShellWidgets.actionGridColumns(411, 1.0f));
        assertEquals(1, ShellWidgets.actionGridColumns(320, 1.0f));
        assertEquals(1, ShellWidgets.actionGridColumns(411, 1.6f));
        assertFalse(ShellWidgets.shortcutPairStacked(411, 1.0f));
        assertTrue(ShellWidgets.shortcutPairStacked(320, 1.0f));
        assertTrue(ShellWidgets.shortcutPairStacked(411, 1.3f));
    }

    @Test
    public void settingsSwatchesDropToTwoColumnsWhenNarrowOrLargeText() {
        assertEquals(3, SettingsScreen.swatchColumns(411, 1.0f));
        assertEquals(2, SettingsScreen.swatchColumns(320, 1.0f));
        assertEquals(2, SettingsScreen.swatchColumns(411, 1.6f));
    }
}
