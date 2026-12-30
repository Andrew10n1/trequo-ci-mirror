package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * UI continue 2026-12-25: pixel critique of the 4b6dd475 shots
 * (rp-320-home, rp-320xl-home, rp-320-learn, rd-xl-analyse,
 * rd-new-profile) -- narrow/XL geometry must not strike type
 * through type. Pure geometry only; render proof is the
 * integrator's next shots run, not claimed here.
 */
public class UiContinue20261225Test {

    @Test
    public void homeHeadlineScalesDownAt320AndXlOnly() {
        assertEquals(HeroState.DISPLAY_SP, MockHome.headlineSp(411, 1.0f), 0.01f);
        assertEquals(HeroState.DISPLAY_SP, MockHome.headlineSp(390, 1.0f), 0.01f);
        assertTrue(MockHome.headlineSp(320, 1.0f) < 44f);
        assertTrue(MockHome.headlineSp(320, 1.3f) < MockHome.headlineSp(320, 1.0f));
        assertTrue(MockHome.headlineSp(411, 1.3f) < HeroState.DISPLAY_SP);
        assertTrue(MockHome.headlineSp(320, 2.0f) >= 30f);
    }

    @Test
    public void homePillTakesContentWidthWhenNarrowOrXl() {
        assertEquals(MockHome.pillWidthDp(411), MockHome.pillWidthDp(411, 1.0f));
        assertTrue(MockHome.pillWidthDp(320, 1.0f) >= 280);
        assertTrue(MockHome.pillWidthDp(411, 1.3f) >= 370);
    }

    @Test
    public void orbitLabelHiddenWhereItStruckHeadline() {
        assertTrue(MockHome.orbitLabelVisible(411, 1.0f));
        assertFalse(MockHome.orbitLabelVisible(320, 1.0f));
        assertFalse(MockHome.orbitLabelVisible(411, 1.3f));
    }

    @Test
    public void analyseXlStackReservesWholeStoryAndControls() {
        assertEquals(120, AnalyseStudyWorld.titleBottomDp(1.0f));
        assertEquals(84, AnalyseStudyWorld.storyBottomDp(1.0f));
        // Story (2 lines at XL) sits above controls, title above story.
        assertTrue(AnalyseStudyWorld.titleBottomDp(1.3f)
                > AnalyseStudyWorld.storyBottomDp(1.3f) + 56);
        assertTrue(AnalyseStudyWorld.storyBottomDp(1.3f) > 100);
        assertTrue(AnalyseStudyWorld.figureHeightDp(1.3f)
                > AnalyseStudyWorld.figureHeightDp(1.0f));
        assertTrue(AnalyseStudyWorld.titleZoneDp(1.3f)
                > AnalyseStudyWorld.titleZoneDp(1.0f));
    }

    @Test
    public void learnHeadingFloorFits320() {
        assertTrue(EditorialUi.heroHeadingFloorSp(320) < 40f);
        assertEquals(HeroState.DISPLAY_FLOOR_SP,
                EditorialUi.heroHeadingFloorSp(411), 0.01f);
        assertTrue(EditorialUi.heroHeadingMaxSp(320, 1.0f)
                < HeroState.DISPLAY_SP);
        assertEquals(HeroState.DISPLAY_SP,
                EditorialUi.heroHeadingMaxSp(411, 1.0f), 0.01f);
    }
}
