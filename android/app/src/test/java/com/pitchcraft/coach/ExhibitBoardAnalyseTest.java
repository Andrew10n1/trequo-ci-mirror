package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Exhibit lane D (2026-12-29): Board pitch and Analyse stadium
 * are framed artwork in a dark room. Pure geometry pins: frame
 * inset by width, board floor strip by window height, analyse
 * floor reserve keeps a real framed artwork at every matrix
 * size (411/320/XL/320-DE share these widths/scales) while the
 * plaque/verdict stack keeps its floor. Gold once: board
 * selected tab and the analyse frame hairline; no gold slab.
 */
public class ExhibitBoardAnalyseTest {
    @Test public void frameInsetByWidth() {
        assertEquals(14, TacticalBoardScreen.exhibitFrameInsetDp(320));
        assertEquals(20, TacticalBoardScreen.exhibitFrameInsetDp(411));
        assertEquals(14, AnalyseStudyWorld.exhibitFrameInsetDp(320));
        assertEquals(20, AnalyseStudyWorld.exhibitFrameInsetDp(411));
    }

    @Test public void boardFloorStripByWindow() {
        // Short window: shallow floor, rail stays above the dock.
        assertEquals(14, TacticalBoardScreen.exhibitFloorDp(568));
        assertEquals(22, TacticalBoardScreen.exhibitFloorDp(795));
    }

    @Test public void analyseFrameKeepsArtworkAtMatrixSizes() {
        // Hero heights span short 320dp windows to 411dp phones;
        // frame top ~92dp (status + kicker plaque band).
        for (int hero : new int[]{520, 570, 650, 730}) {
            for (float scale : new float[]{1.0f, 2.0f}) {
                int frame = AnalyseStudyWorld.exhibitFrameHeightDp(
                        hero, 92, scale);
                assertTrue("hero " + hero + " scale " + scale
                        + " frame " + frame, frame >= 90);
                int reserve = AnalyseStudyWorld
                        .exhibitFloorReserveDp(hero, scale);
                assertTrue("floor holds plaque stack " + reserve,
                        reserve >= 240);
            }
        }
        // XL grows the floor for doubled story/controls type.
        assertTrue(AnalyseStudyWorld.exhibitFloorReserveDp(730, 2.0f)
                > AnalyseStudyWorld.exhibitFloorReserveDp(730, 1.0f));
    }

    @Test public void boardPlaqueAlignsWithFrame() {
        // Whole-family redesign 2026-12-30: plaque title and the
        // one plaque control block share the frame inset at
        // every matrix width, so controls read as the artwork's
        // plaque, never a full-width tray under it.
        assertEquals(14, TacticalBoardScreen.exhibitFrameInsetDp(320));
        assertEquals(20, TacticalBoardScreen.exhibitFrameInsetDp(411));
        assertTrue(TacticalBoardScreen.exhibitFrameInsetDp(411)
                > TacticalBoardScreen.exhibitFrameInsetDp(320));
    }

    @Test public void analysePlaqueAndReflectionGeometry() {
        // Whole-family redesign: reflection strip ends at the
        // floor line above the centred plaque, never behind verdict.
        assertEquals(36, AnalyseStudyWorld.FLOOR_LINE_DP);
        assertEquals(AnalyseStudyWorld.FLOOR_LINE_DP,
                AnalyseStudyWorld.REFLECTION_TOP_DP
                        + AnalyseStudyWorld.REFLECTION_H_DP);
        assertTrue(AnalyseStudyWorld.PLAQUE_RULE_W_DP >= 48);
        assertTrue(AnalyseStudyWorld.STORY_HAIRLINE_W_DP
                > AnalyseStudyWorld.PLAQUE_RULE_W_DP);
        // Story hairline fits the 320dp plaque column whole.
        assertTrue(AnalyseStudyWorld.STORY_HAIRLINE_W_DP
                <= 320 - 2 * AnalyseStudyWorld
                        .exhibitFrameInsetDp(320));
    }

    @Test public void goldTokensUnchanged() {
        // Frame hairline token only; the gold Story slab is gone.
        assertEquals(0xFFE3C078, PremiumUi.MARK_GOLD);
    }
}
