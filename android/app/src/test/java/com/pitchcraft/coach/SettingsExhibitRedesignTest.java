package com.pitchcraft.coach;

import org.junit.Test;
import static org.junit.Assert.*;

/** Settings22 whole-family redesign: every page one exhibit
 *  room (painting grown, void shrunk), numbered plaque index,
 *  wall-label body type, gold once per page, and deterministic
 *  longest-word type fit so German compounds never split
 *  mid-word at 320-DE/XL (train74: Erscheinung/sbild,
 *  Benachrichti/gungen, Einstellun/gen). Pure geometry/tokens;
 *  frames judged same train it lands (411/320/XL/320-DE). */
public class SettingsExhibitRedesignTest {

    @Test public void indexRoomIsPaintingNotVoid() {
        assertEquals(500, SettingsExhibit.roomHeightDp(1f));
        assertEquals(288, SettingsExhibit.frameHeightDp(1f));
        // XL letterboxes instead of crossing plate/title.
        assertEquals(420, SettingsExhibit.roomHeightDp(2f));
        assertEquals(224, SettingsExhibit.frameHeightDp(2f));
        // Painting is more than half the room at every scale.
        assertTrue(SettingsExhibit.frameHeightDp(1f) * 2
                > SettingsExhibit.roomHeightDp(1f));
        assertTrue(SettingsExhibit.frameHeightDp(2f) * 2
                > SettingsExhibit.roomHeightDp(2f));
    }

    @Test public void sectionRoomFillsFirstViewport() {
        assertEquals(460, SettingsExhibit.sectionRoomHeightDp(1f));
        assertEquals(232, SettingsExhibit.sectionFrameHeightDp(1f));
        assertEquals(400, SettingsExhibit.sectionRoomHeightDp(2f));
        assertEquals(184, SettingsExhibit.sectionFrameHeightDp(2f));
        assertTrue(SettingsExhibit.sectionFrameHeightDp(1f) * 2
                >= SettingsExhibit.sectionRoomHeightDp(1f));
    }

    @Test public void germanCompoundsFitWholeNeverSplit() {
        // Index headline Einstellungen (13): 51 / 38 / 29.
        assertEquals(51, SettingsExhibit.headlineSp("Einstellungen", 411, 1f, 56));
        assertEquals(38, SettingsExhibit.headlineSp("Einstellungen", 320, 1f, 56));
        assertEquals(29, SettingsExhibit.headlineSp("Einstellungen", 320, 1.3f, 56));
        // Section headlines: Benachrichtigungen (18), Erscheinungsbild (16).
        assertEquals(37, SettingsExhibit.headlineSp("Benachrichtigungen", 411, 1f, 44));
        assertEquals(27, SettingsExhibit.headlineSp("Benachrichtigungen", 320, 1f, 44));
        assertEquals(21, SettingsExhibit.headlineSp("Benachrichtigungen", 320, 1.3f, 44));
        assertEquals(42, SettingsExhibit.headlineSp("Erscheinungsbild", 411, 1f, 44));
        assertEquals(24, SettingsExhibit.headlineSp("Erscheinungsbild", 320, 1.3f, 44));
        // EN keeps the huge serif: caps bind, fit does not shrink.
        assertEquals(56, SettingsExhibit.headlineSp("Settings", 411, 1f, 56));
        assertEquals(44, SettingsExhibit.headlineSp("Appearance", 411, 1f, 44));
        // Fit invariant: estimated word width never exceeds the
        // title box at any width/scale in the matrix.
        String[] titles = {"Einstellungen", "Benachrichtigungen",
                "Erscheinungsbild", "Info und Datenschutz"};
        int[] widths = {411, 320};
        float[] scales = {1f, 1.3f, 2f};
        for (String title : titles) {
            for (int width : widths) {
                for (float scale : scales) {
                    int sp = SettingsExhibit.headlineSp(title, width, scale, 56);
                    double wordDp = sp * Math.min(2f, scale)
                            * SettingsExhibit.longestWord(title) * 0.54;
                    assertTrue(title + " @" + width + "x" + scale,
                            wordDp <= width - 48 + 0.001);
                    assertTrue(sp >= 18);
                }
            }
        }
    }

    @Test public void plaqueNamesAndActionsFitWhole() {
        assertEquals(21, SettingsExhibit.plaqueNameSp("Erscheinungsbild", 411, 1f));
        assertEquals(19, SettingsExhibit.plaqueNameSp("Erscheinungsbild", 320, 1.3f));
        assertEquals(17, SettingsExhibit.plaqueNameSp("Benachrichtigungen", 320, 1.3f));
        assertEquals(21, SettingsExhibit.plaqueNameSp("About and privacy", 320, 1.3f));
        assertEquals(16, SettingsExhibit.actionSp("Erinnerungen einschalten", 320, 1.3f));
        assertTrue(SettingsExhibit.actionSp(
                "Wiederherstellungs-Test (wendet nichts an)", 320, 1.3f) >= 14);
        // Hyphenated compounds count by longest part, may break
        // at the hyphen only.
        assertEquals(20, SettingsExhibit.longestWord("Wiederherstellungs-Test"));
        assertEquals(0, SettingsExhibit.longestWord(null));
    }

    @Test public void plaqueAndActionRowsTouchSafe() {
        assertTrue(SettingsExhibit.PLAQUE_ROW_DP >= 48);
        assertTrue(SettingsExhibit.ACTION_DP >= 48);
        assertTrue(SettingsExhibit.SECTION_ROOM_DP > SettingsExhibit.SECTION_FRAME_DP);
    }

    @Test public void artworkDuotoneNotGreen() {
        assertTrue(SettingsExhibit.ART_DESAT >= 0.8f);
        assertTrue(SettingsExhibit.ART_DESAT <= 1f);
    }

    @Test public void aboveFoldWordsWithinBudget() {
        assertEquals(25, SettingsExhibit.ABOVE_FOLD_WORD_BUDGET);
        assertTrue(SettingsExhibit.INDEX_WORDS_ABOVE_FOLD_DE
                <= SettingsExhibit.ABOVE_FOLD_WORD_BUDGET);
        assertTrue(SettingsExhibit.SECTION_WORDS_ABOVE_FOLD_DE
                <= SettingsExhibit.ABOVE_FOLD_WORD_BUDGET);
    }
}
