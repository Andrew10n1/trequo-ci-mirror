package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Collision pins from the 411/320/XL/DE exact-head renders
 *  (1b17b2a9, 2026-12-26): XL Analyse figures/title stacked onto
 *  the kicker and chrome, 320dp poster broke "Understand"
 *  mid-word. Pure geometry; pixels re-shot in the lane report. */
public class UiRendersCollisionTest {

    @Test public void analyseFiguresYieldWhenTitleZoneEatsWorld() {
        // 603dp world at 411x891 (891 - dock clear - 208 reserve).
        assertTrue(AnalyseStudyWorld.figuresFitVertically(1.0f, 603));
        assertTrue(AnalyseStudyWorld.figuresFitVertically(1.3f, 603));
        assertFalse(AnalyseStudyWorld.figuresFitVertically(1.6f, 603));
        assertFalse(AnalyseStudyWorld.figuresFitVertically(2.0f, 603));
        // Horizontal guard unchanged: boxes still cannot meet.
        assertTrue(AnalyseStudyWorld.figuresFit(2.0f, 411));
    }

    @Test public void analyseTitleClearsStoryWithoutLeavingWorld() {
        assertEquals(120, AnalyseStudyWorld.titleBottomDp(1.0f));
        // XL: above the two-line story top (~262dp), below the old
        // 360dp that pushed the title box out of the world top.
        int xl = AnalyseStudyWorld.titleBottomDp(2.0f);
        assertTrue(xl > 262 && xl < 330);
        assertTrue(AnalyseStudyWorld.titleBottomDp(1.3f) > 120);
        assertTrue(xl > AnalyseStudyWorld.titleBottomDp(1.3f));
    }

    @Test public void narrowPosterGrowsForLongestWordOnly() {
        // 320dp share 96, "Understand" ~92dp widest: grows, capped.
        assertEquals(112, MockHome.posterWidthDp(96, 92, 1.0f));
        assertEquals(120, MockHome.posterWidthDp(96, 200, 1.0f));
        // 411dp settled geometry unmoved.
        assertEquals(113, MockHome.posterWidthDp(113, 92, 1.0f));
        // Large-text growth unchanged.
        assertEquals(180, MockHome.posterWidthDp(113, 160, 2.0f));
    }
}
