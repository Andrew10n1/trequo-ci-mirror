package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pinterest restraint slice (2026-12-26): Home hero carries one
 * material layer -- near-true photo colour under one steep scrim,
 * clear over the subject, protective where type sits.
 */
public class HomeHeroRestraintTest {
    @Test public void subjectWindowIsClear() {
        // Focal area ~25%H: old stack combined ~0.46 alpha there;
        // the single scrim must stay at or under 0.22.
        assertTrue(MockHome.homeScrimAlphaAt(0.25f) <= 0.22f);
        assertTrue(MockHome.homeScrimAlphaAt(0.28f) <= 0.12f);
    }

    @Test public void framedArtworkStaysClear() {
        // Exhibit room 2026-12-29: headline/CTA sit on the room
        // floor (flat #201438, 14.55:1 for #F3EDF8), not on the
        // photo, so the framed artwork carries only a light seat
        // scrim. No stop may bury the exhibit again.
        for (float at : new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}) {
            float alpha = MockHome.homeScrimAlphaAt(at);
            assertTrue("alpha at " + at + " = " + alpha, alpha <= 0.40f);
        }
        assertTrue(MockHome.homeScrimAlphaAt(0.5f) <= 0.06f);
    }

    @Test public void photoColourStaysNearTrue() {
        assertTrue(MockHome.HERO_DESAT <= 0.15f);
        assertTrue(MockHome.HERO_LIFT >= 1f && MockHome.HERO_LIFT <= 1.10f);
    }

    @Test public void homeIsOneExhibitRoomPerViewport() {
        // Redesign 2026-12-30 (owner: redesign phase, no
        // tweaks): hero fills the viewport at phone sizes, the
        // session index lives below the fold, and the next step
        // is a >=48dp plaque row, not a slab.
        for (int v : new int[]{480, 572, 823, 891, 1100}) {
            assertEquals(v, MockHome.homeHeroDp(v));
        }
        assertTrue(MockHome.HOME_PLAQUE_ROW_DP >= 48);
    }

    @Test public void scrimStopsAreOrderedAndPaired() {
        assertEquals(MockHome.HOME_SCRIM_POS.length,
                MockHome.HOME_SCRIM_ALPHA.length);
        assertEquals(MockHome.HOME_SCRIM_POS.length,
                MockHome.homeScrimColors().length);
        for (int i = 1; i < MockHome.HOME_SCRIM_POS.length; i++) {
            assertTrue(MockHome.HOME_SCRIM_POS[i]
                    > MockHome.HOME_SCRIM_POS[i - 1]);
        }
        // Ground token only: every stop is deep violet #201438.
        for (int color : MockHome.homeScrimColors()) {
            assertEquals(0x201438, color & 0x00FFFFFF);
        }
    }
}
