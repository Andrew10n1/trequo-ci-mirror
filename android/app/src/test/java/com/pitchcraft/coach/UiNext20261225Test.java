package com.pitchcraft.coach;

import org.junit.Test;
import static org.junit.Assert.*;

/** UI next lane 2026-12-25: Create XL CTA, board 320 rail, Profile dock, density. Pure geometry/tokens. */
public class UiNext20261225Test {

    @Test public void createNormalGeometryUnchanged() {
        assertEquals(343, CreateBentoView.heroHeightDp(891, 0)); // iteration 15 honest reserve: plaque 01 ends flush at dock top, never sliced (unit-512 R4)
        assertEquals(CreateBentoView.heroHeightDp(891, 0),
                CreateBentoView.heroHeightDp(891, 0, 1f));
        assertEquals(220, CreateBentoView.heroHeightDp(640, 24)); // short window: hero floors, page scrolls
        assertTrue(CreateBentoView.firstViewportTotalDp(891, 0, 1f) <= 891);
    }

    @Test public void createXlCtaAndPeekStayInFirstViewport() {
        // rd-xl-create: CTA/peek were below the fold at 1.3x.
        assertTrue(CreateBentoView.firstViewportTotalDp(891, 0, 1.3f) <= 891);
        assertTrue(CreateBentoView.firstViewportTotalDp(800, 24, 1.3f) <= 800);
        assertTrue("hero shrinks, CTA does not leave",
                CreateBentoView.heroHeightDp(891, 0, 1.3f)
                        < CreateBentoView.heroHeightDp(891, 0, 1f));
        assertTrue(CreateBentoView.heroHeightDp(891, 0, 1.3f) >= 260);
    }

    @Test public void residualDockGeometry20261229() {
        // Home redesign 2026-12-30: first viewport is ONE
        // exhibit room (hero fills it); session index is the
        // next room below the fold at every size.
        assertEquals(572, MockHome.homeHeroDp(572));
        assertEquals(823, MockHome.homeHeroDp(823));
        assertEquals(0, MockHome.homeHeroDp(0));
        // Profile XL: hero gives back only 16dp of the below-hero
        // type growth (52dp starved the hero: plate in photo, rope
        // through headline, re-judge 4df93328; rows below scroll).
        assertEquals(440, MockProfile.heroHeightDp(823, 1f));
        assertEquals(424, MockProfile.heroHeightDp(818, 2f));
        // Board DE: tool labels + stored-default name localise,
        // typed names verbatim.
        assertEquals("Wir", TacticalBoardTools.toolLabel("player", true));
        assertEquals("Us", TacticalBoardTools.toolLabel("player", false));
        assertEquals("Ohne Titel",
                TacticalBoardTools.displayScenarioName("Untitled", true));
        assertEquals("Untitled",
                TacticalBoardTools.displayScenarioName("Untitled", false));
        assertEquals("Pressing plan",
                TacticalBoardTools.displayScenarioName("Pressing plan", true));
    }

    @Test public void homeRouteHeadingNeverPeeksAboveDock() {
        // Proof-judge 2026-12-29: at 411x891 (823dp viewport)
        // the route heading glyph tops slivered above the dock
        // hairline (bounds y2439 vs navTop 2469px). The rows
        // bottom margin is now a viewport-sized dock reserve:
        // section top = hero + rows block + reserve >= viewport
        // (heading whole below the dock), 40dp where it already
        // starts below (320, XL).
        assertEquals(40, MockHome.routeDockReserveDp(823, 1f));
        assertEquals(40, MockHome.routeDockReserveDp(572, 1f));
        assertEquals(40, MockHome.routeDockReserveDp(823, 2f));
        assertEquals(40, MockHome.routeDockReserveDp(0, 1f));
        for (int v = 480; v <= 1100; v += 7) {
            int sectionTop = MockHome.homeHeroDp(v)
                    + MockHome.HOME_ROWS_BLOCK_DP
                    + MockHome.routeDockReserveDp(v, 1f);
            assertTrue("route section straddles dock at viewport " + v,
                    sectionTop >= v);
        }
    }

    @Test public void boardRailWidensOnlyWhenNarrowOrXl() {
        assertEquals(60, TacticalBoardScreen.railWidthDp(1f, 411));
        assertEquals(68, TacticalBoardScreen.railWidthDp(1f, 320));
        assertEquals(74, TacticalBoardScreen.railWidthDp(1.3f, 320));
        assertEquals(80, TacticalBoardScreen.railWidthDp(2f, 411));
        assertEquals(60, TacticalBoardScreen.railWidthDp(1f));
    }

    @Test public void profileDockDarkOnlyOnProfilePage() {
        assertTrue(PremiumShell.darkDockForPage("profile"));
        assertFalse(PremiumShell.darkDockForPage("settings"));
        assertFalse(PremiumShell.darkDockForPage("notebook"));
        assertFalse(PremiumShell.darkDockForPage("home"));
        assertFalse(PremiumShell.darkDockForPage(null));
        assertEquals(0xFF201438, PremiumShell.PROFILE_DOCK_BG);
        assertEquals(0xFFE3C078, PremiumShell.PROFILE_DOCK_ACCENT);
    }

    @Test public void belowHeroGridIsDenserButTouchSafe() {
        int[] t = CreateBentoView.TILE_NOMINAL_DP;
        assertEquals(168, t[1]); assertEquals(168, t[2]); assertEquals(124, t[3]);
        assertTrue(t[1] + t[2] + t[3] < 190 + 190 + 140);
        for (int h : t) assertTrue(h >= 96);
    }
}
