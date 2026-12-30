package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Premium restraint slice (2026-12-26), genre gate 2026-12-30:
 * Analyse gold once = frame hairline only (no gold slab/number/
 * action), near-true pitch colour
 * under the bottom scrim only, and anchored figures that cannot
 * collide or clip at 320dp / XL / longer DE labels. Mirrors
 * HomeHeroRestraintTest.
 */
public class AnalyseRestraintTest {
    @Test public void oneGoldAccent() {
        // Locked palette gold survives only as the frame
        // hairline token; AnalyseStudyWorld paints no gold
        // slab, number or action (render guard pins the
        // lavender-white Story label).
        assertEquals(0xFFE3C078, PremiumUi.MARK_GOLD);
        assertFalse(PremiumUi.MARK_GOLD == TrequoWorld.ANALYSE.accent);
        assertFalse(PremiumUi.MARK_GOLD == TrequoWorld.ANALYSE.fg);
    }

    @Test public void pitchColourStaysNearTrue() {
        // Lane B redo: green photo killed on purpose — near-mono
        // violet-grey film, gold number carries the colour. Pin the
        // intentional grade so it cannot drift back to green wash
        // or to a fully dead grey.
        assertTrue(AnalyseStudyWorld.HERO_DESAT >= 0.80f
                && AnalyseStudyWorld.HERO_DESAT <= 0.92f);
        assertTrue(AnalyseStudyWorld.HERO_LIFT >= 0.90f
                && AnalyseStudyWorld.HERO_LIFT <= 1.0f);
    }

    @Test public void figuresCannotCollideAt320OrXl() {
        for (int window : new int[]{320, 360, 411}) {
            for (float scale : new float[]{1.0f, 1.3f, 1.6f, 2.0f}) {
                int share = AnalyseStudyWorld.figureWidthDp(
                        AnalyseStudyWorld.FIGURE_W_DP, scale, window);
                int passes = AnalyseStudyWorld.figureWidthDp(
                        AnalyseStudyWorld.PASSES_FIGURE_W_DP, scale, window);
                assertTrue("window " + window + " scale " + scale
                                + ": " + share + "+" + passes,
                        share + passes + AnalyseStudyWorld.FIGURE_GUTTER_DP
                                <= window);
                assertTrue(AnalyseStudyWorld.figuresFit(scale, window));
            }
        }
        // Below the supported width / above XL the guard withholds
        // figures rather than letting them strike each other.
        assertFalse(AnalyseStudyWorld.figuresFit(1.0f, 300));
        assertFalse(AnalyseStudyWorld.figuresFit(2.1f, 411));
    }

    @Test public void uiLaneBGeometry() {
        // Whole-screen redesign: journey + guided row + debrief peek.
        assertEquals(0, AnalyseStudyWorld.BELOW_WORLD_RESERVE_DP);
        // Share figure quieter than the one plaque number
        // and slotted in the calm band under the kicker.
        assertTrue(AnalyseStudyWorld.SHARE_VALUE_SP
                < TrequoTokens.EDITORIAL_TITLE_SP);
        // One huge plaque number on the hero: share is a
        // quiet mono line under it, never a second stat figure.
        assertTrue(AnalyseStudyWorld.SHARE_VALUE_SP <= 12);
        assertTrue(AnalyseStudyWorld.PASSES_VALUE_SP >= 56);
        assertTrue(AnalyseStudyWorld.PASSES_VALUE_SP
                > AnalyseStudyWorld.SHARE_VALUE_SP);
        assertEquals(20, AnalyseStudyWorld.SHARE_SLOT_X_DP);
        assertTrue(AnalyseStudyWorld.SHARE_SLOT_Y_DP >= 84);
    }

    @Test public void figureValuesKeepShrinkFloor() {
        // Autosize floor: a counted token shrinks to here, never
        // wraps mid-number and never clips its last digit.
        assertTrue(AnalyseStudyWorld.FIGURE_VALUE_FLOOR_SP >= 20);
        assertTrue(AnalyseStudyWorld.FIGURE_VALUE_FLOOR_SP
                < TrequoTokens.EDITORIAL_TITLE_SP);
        // At 1.0x on a regular phone nothing shrinks or moves.
        assertEquals(AnalyseStudyWorld.FIGURE_W_DP,
                AnalyseStudyWorld.figureWidthDp(
                        AnalyseStudyWorld.FIGURE_W_DP, 1.0f, 411));
        assertEquals(AnalyseStudyWorld.PASSES_FIGURE_W_DP,
                AnalyseStudyWorld.figureWidthDp(
                        AnalyseStudyWorld.PASSES_FIGURE_W_DP, 1.0f, 411));
    }
}
