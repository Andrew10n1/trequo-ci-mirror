package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Redesign slice 1: token values stay within +/-10% of REFERENCE-MAP beats. */
public class MotionTokensTest {
    private static void within10(int token, int reference) {
        assertTrue(token + " vs " + reference,
                Math.abs(token - reference) <= Math.round(reference * 0.10f));
    }

    @Test public void tokensMatchReferenceMap() {
        // Inner-viewport re-measure: Qatar swap 0.8-0.9s, Planets
        // morph 1.1s, Netflix expand/focus, Awwwards stagger/push.
        within10(MotionTokens.HERO_SWAP_MS, 850);
        within10(MotionTokens.APPROACH_MS, 1100);
        within10(MotionTokens.COVER_EXPAND_MS, 1000);
        within10(MotionTokens.READER_EXPAND_MS, 1000);
        within10(MotionTokens.COVER_FOCUS_MS, 600);
        within10(MotionTokens.CAMERA_TO_BOARD_MS, 1100);
        within10(MotionTokens.CAMERA_PUSH_1_MS, 1800);
        within10(MotionTokens.CAMERA_PUSH_2_MS, 3300);
        within10(MotionTokens.CAMERA_CONTINUOUS_MS, 3300);
        within10(MotionTokens.DATA_STAGGER_MS, 250);
        within10(MotionTokens.TYPE_STAGGER_MS, 250);
        within10(MotionTokens.REVEAL_MS, 900);
        assertEquals(850, MotionTokens.HERO_SWAP_MS);
        assertEquals(1000, MotionTokens.READER_EXPAND_MS);
        assertEquals(1800, MotionTokens.CAMERA_PUSH_1_MS);
        assertEquals(3300, MotionTokens.CAMERA_PUSH_2_MS);
        assertEquals(250, MotionTokens.DATA_STAGGER_MS);
        assertEquals(250, MotionTokens.TYPE_STAGGER_MS);
        // Hard occlusion type: no feather band. Cover-copy keeps
        // the narrower Qatar feather (18dp = 4.6%W, in band).
        assertEquals(0, MotionTokens.TYPE_FEATHER_DP);
        assertEquals(18, MotionTokens.COPY_FEATHER_DP);
        // Planets dome timeline deleted (P1-05); carousel beat remains.
        assertEquals(1000, MotionTokens.PLANETS_CAROUSEL_MS);
        // Fast-attack expand: ~58% bounds travel at 350ms.
        float at350 = MotionTokens.easeOutQuad(350f / MotionTokens.READER_EXPAND_MS);
        assertTrue("travel at 350ms " + at350, at350 > 0.50f && at350 < 0.65f);
    }

    @Test public void parallaxRatios() {
        assertEquals(1.6f, MotionTokens.PARALLAX_FG, 0.001f);
        assertEquals(1.0f, MotionTokens.PARALLAX_MID, 0.001f);
        assertEquals(0.5f, MotionTokens.PARALLAX_BG, 0.001f);
    }

    @Test public void easingsEndpointsAndMonotonic() {
        for (float[] curve : new float[][]{{0f}, {1f}}) {
            assertEquals(curve[0], MotionTokens.easeInOutCubic(curve[0]), 0.001f);
            assertEquals(curve[0], MotionTokens.easeOutQuint(curve[0]), 0.001f);
        }
        float prev = -1f;
        for (int i = 0; i <= 20; i++) {
            float v = MotionTokens.easeInOutCubic(i / 20f);
            assertTrue(v >= prev);
            prev = v;
        }
        assertEquals(0f, MotionTokens.easeInOutCubic(-1f), 0.001f);
        assertEquals(1f, MotionTokens.easeOutQuint(2f), 0.001f);
    }
}
