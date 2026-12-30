package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Hero-state tokens (premium self-critique, 20 Dec 2026): full-bleed
 * height, hero-only display size, guaranteed scrim floors, drift range
 * and parallax offsets. Pure token/math tier; render/device unverified.
 */
public class HeroStateTest {

    @Test public void fullBleedHeightAndHeroOnlyDisplay() {
        // 0.80 x 844 = 675; remaining 169dp = dock 80dp + 89dp peek
        // (~11%H rail peek above the dock, Qatar measured).
        assertEquals(675, HeroState.heightDp(844));
        assertEquals(0.80f, HeroState.FULL_BLEED_FRACTION, 0.001f);
        assertEquals(0.11f, HeroState.RAIL_PEEK_FRACTION, 0.001f);
        int peekDp = 844 - HeroState.heightDp(844)
                - (TrequoTokens.NAV_PILL_DP + TrequoTokens.NAV_INSET_DP);
        assertEquals(89, peekDp);
        assertTrue(Math.abs(peekDp / 844f - 0.11f) < 0.01f);
        // Render check 21 Dec: 46sp cap measured ~4.5%H, half the
        // Qatar share. 52sp cap ~36dp; FitDisplay shrinks long
        // titles toward the 44sp floor instead of overflowing.
        assertEquals(52f, HeroState.DISPLAY_SP, 0.001f);
        assertEquals(44f, HeroState.DISPLAY_FLOOR_SP, 0.001f);
        assertEquals(44f, PremiumUi.DISPLAY_SP, 0.001f); // non-hero unchanged
        // Pill 79%W Qatar: 10.5% side insets (390dp -> 41dp each).
        assertEquals(41, TrequoTokens.navSideInsetDp(390));
        assertTrue(390 - 2 * TrequoTokens.navSideInsetDp(390) <= 390 * 0.80f);
        assertEquals(12, TrequoTokens.navSideInsetDp(320)); // pill stays wide: 5 cells ~57dp
    }

    @Test public void scrimZonesGuaranteed() {
        // Zoned scrim (render check 21 Dec): contrast guaranteed in
        // the type zones, scene window left bright. Top kicker zone
        // and bottom small-text zone keep the 4.5:1 worst case;
        // the scene window (~30%) must stay a window, not a blanket.
        assertTrue(PhotoScrimProof.passesAt(HeroState.scrimAlphaAt(0f)));
        assertTrue(PhotoScrimProof.passesAt(HeroState.scrimAlphaAt(0.90f)));
        for (int i = 82; i <= 100; i++) {
            assertTrue("bottom type zone at " + i,
                    HeroState.scrimAlphaAt(i / 100f)
                            >= PhotoScrimProof.MIN_BOTTOM_ALPHA);
        }
        assertTrue("scene window bright", HeroState.scrimAlphaAt(0.30f) <= 0.30f);
        // Headline zone: cream display type passes 4.5:1 worst case
        // (pure-white photo) from alpha 0.60 up.
        double headline = PhotoScrimProof.contrastRatio(PhotoScrimProof.CREAM,
                PhotoScrimProof.worstCaseGround(HeroState.scrimAlphaAt(0.62f)));
        assertTrue("headline cream " + headline, headline >= 4.5);
        assertEquals(HeroState.SCRIM_ALPHA.length, HeroState.SCRIM_POS.length);
        int[] colors = HeroState.scrimColors(0xFF10071A, true);
        assertEquals(0xFF, colors[colors.length - 1] >>> 24);
    }

    @Test public void firstViewportClearsDock() {
        // Learn: hero + 12dp gap + 56dp CTA ends at or above the
        // dock top minus air, at tall and short viewports alike.
        for (int viewport : new int[]{844, 800, 760, 700, 640}) {
            int hero = HeroState.firstViewportHeightDp(viewport, 56 + 12);
            int contentBottom = hero + 12 + 56;
            int dockTop = viewport; // reserved band below viewport
            assertTrue("learn CTA clears dock at " + viewport,
                    contentBottom <= dockTop - HeroState.DOCK_CLEAR_GAP_DP);
            assertTrue("hero never grows past 0.80 at " + viewport,
                    hero <= HeroState.heightDp(viewport));
        }
        // Tall viewport: no shrink needed, 0.80 stands.
        assertEquals(675, HeroState.firstViewportHeightDp(844, 56 + 12));
        // Analyse: 96dp tile peek reserved above the dock.
        int hero = HeroState.firstViewportHeightDp(844, 96);
        assertEquals(675, hero); // 0.80 stands; peek + air fit under it
        // No below-hero content: plain 0.80 hero.
        assertEquals(675, HeroState.firstViewportHeightDp(844, 0));
    }

    @Test public void driftAndParallaxMath() {
        assertEquals(1.00f, HeroState.DRIFT_FROM, 0.001f);
        // Critique fix 17 (25 Dec 2026): one-way ambient push
        // 1.00 -> 1.04 over 6s, held; never ping-pong.
        assertEquals(1.04f, HeroState.DRIFT_TO, 0.001f);
        assertEquals(6000, HeroState.DRIFT_MS);
        float d = 2f; // density; cap = 40dp = 80px
        assertEquals(0f, HeroState.parallaxOffsetPx(MotionTokens.PARALLAX_MID, 400f, d), 0.001f);
        // 0.22 rate: separation still travelling at 400px scroll
        // (full rate saturated both layers by ~160px at this density).
        assertEquals(44f, HeroState.parallaxOffsetPx(MotionTokens.PARALLAX_BG, 400f, d), 0.001f);
        assertEquals(-52.8f, HeroState.parallaxOffsetPx(MotionTokens.PARALLAX_FG, 400f, d), 0.001f);
        assertEquals(4.4f, HeroState.parallaxOffsetPx(MotionTokens.PARALLAX_BG, 40f, d), 0.001f);
        assertEquals(-5.28f, HeroState.parallaxOffsetPx(MotionTokens.PARALLAX_FG, 40f, d), 0.001f);
        // Cap reached only deep into the scroll beat (~303dp fg).
        assertEquals(-80f, HeroState.parallaxOffsetPx(MotionTokens.PARALLAX_FG, 700f, d), 0.001f);
        assertTrue(HeroState.parallaxOffsetPx(MotionTokens.PARALLAX_BG, 700f, d) < 80f);
        assertEquals(0f, HeroState.parallaxOffsetPx(MotionTokens.PARALLAX_FG, -10f, d), 0.001f);
    }
}
