package com.pitchcraft.coach;

import org.junit.Test;
import static org.junit.Assert.*;

/** Settings whole-family exhibit redesign 2026-12-30: index is
 *  one room with the numbered plaque index below it, every
 *  section page opens in the same room, artwork duotone so the
 *  green stadium stops being the loudest element. Pure
 *  geometry/tokens; frames judged same train it lands. */
public class SettingsExhibitRedesignTest {

    @Test public void indexRoomFillsFirstViewport() {
        // Back row (~64dp) + room: plaque index starts below the
        // fold at 411x891 and 320dp-class heights alike.
        assertEquals(560, SettingsExhibit.roomHeightDp(1f));
        assertTrue(SettingsExhibit.ROOM_DP + 64 >= 560);
        // XL letterboxes instead of crossing plate/title.
        assertEquals(440, SettingsExhibit.roomHeightDp(2f));
        assertEquals(160, SettingsExhibit.frameHeightDp(2f));
        assertEquals(240, SettingsExhibit.frameHeightDp(1f));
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
}
