package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Owner 2026-12-28: exactly 2 boards — violet tactical + Tifo
 *  gold-on-violet lesson scene. Greens/cream/chalk killed at tokens. */
public class Boards2HybridTest {
    private static boolean violetFamily(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return b > g && r >= g; // blue/red dominate green: never a green pitch
    }

    @Test public void boardTokensAreVioletNotGreen() {
        int[] board = {PremiumUi.PITCH_A, PremiumUi.PITCH_B, PremiumUi.PITCH_C,
                PremiumUi.PITCH_SURROUND, PremiumUi.PITCH_MID, PremiumUi.PITCH_DEEP_2,
                PremiumUi.PITCH_DARK_2, PremiumUi.PITCH_DARK_3, PremiumUi.TAG_BOARD,
                PremiumUi.SIM_PITCH, PremiumUi.STUDY_PITCH_TOP, PremiumUi.STUDY_PITCH_EDGE,
                PremiumUi.LESSON_SURFACE_PITCH, PremiumUi.LESSON_SURROUND,
                SceneTokens.SCENE_PITCH_FLAT, EditorialSceneDiagram.IVORY};
        for (int c : board) assertTrue(Integer.toHexString(c), violetFamily(c));
        assertEquals(0xFF201438, SceneTokens.SCENE_PITCH_FLAT);
        assertEquals(0xFF201438, EditorialSceneDiagram.IVORY);
        assertEquals(0xFFF3EDF8, EditorialSceneDiagram.INK);
    }

    @Test public void distanceIsTrueMetresOn105x68() {
        assertEquals(105f, TacticalPitch.distanceMetres(0, 30, 100, 30), 0.01f);
        assertEquals(68f, TacticalPitch.distanceMetres(50, 0, 50, 60), 0.01f);
        assertEquals(0f, TacticalPitch.distanceMetres(50, 30, 50, 30), 0.01f);
        // 10 board units across = 10.5 m (a typical pass)
        assertEquals(10.5f, TacticalPitch.distanceMetres(40, 30, 50, 30), 0.01f);
    }
}
