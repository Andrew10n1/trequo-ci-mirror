package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Layout elevation pins (25 Dec 2026, Pinterest/video bar): dock
 * reserve, labelled peek, radius/type ladder and first-viewport
 * word budget. Pure arithmetic — render tier still owes the pixels.
 */
public class LayoutElevationTest {

    @Test
    public void dockReserveIsPillPlusInsetPlusSixteenAir() {
        assertEquals(96, TrequoTokens.DOCK_RESERVE_DP);
        // Reserved dock band (2026-12-27): heroes clear only the
        // 16dp air; the band itself sits below the scroll viewport.
        assertEquals(16, HeroState.dockClearDp());
        assertEquals(16, ShellInsets.FLOAT_CLEAR_GAP_DP);
        assertTrue("peek in 84..100 band",
                TrequoTokens.PEEK_DP >= 84 && TrequoTokens.PEEK_DP <= 100);
    }

    @Test
    public void radiusAndTypeLadderIsPinned() {
        assertEquals(24, TrequoTokens.R_CARD_DP);
        assertEquals(28, TrequoTokens.R_HERO_DP);
        assertEquals(99, TrequoTokens.R_PILL_DP);
        assertEquals(24, TrequoTokens.CARD_PAD_DP);
        assertEquals(40f, TrequoTokens.EDITORIAL_TITLE_SP, 0f);
        assertEquals(24f, TrequoTokens.EDITORIAL_HEADING_SP, 0f);
        assertEquals(8, TrequoTokens.SPACE_TIGHT_DP);
        assertEquals(16, TrequoTokens.SPACE_ROW_DP);
        assertEquals(24, TrequoTokens.SPACE_BLOCK_DP);
        assertEquals(40, TrequoTokens.SPACE_SECTION_DP);
    }

    @Test
    public void createFirstViewportEndsWholeAboveDock() {
        // 411x891 reference frame, actual layout reserve (proof
        // matrix 2026-12-29): peek ends whole above the dock
        // band and the thumb row starts below it, never sliced.
        int hero = CreateBentoView.heroHeightDp(891, 0);
        int total = CreateBentoView.firstViewportTotalDp(891, 0, 1f);
        assertTrue("create first viewport " + total + " > 891", total <= 891);
        assertTrue("thumb row sliced by dock: starts " + total,
                total >= 891 - TrequoTokens.NAV_PILL_DP);
        assertTrue("hero is the subject, not a strip", hero >= 320);
        // Short viewport: hero floors, page scrolls, copy never crushed.
        // Iteration 15 honest reserve: short viewport floors at
        // 220 and scrolls; plaque 01 is whole on scroll, never
        // sliced at the 411 reference frame (unit-512 R4).
        assertEquals(220, CreateBentoView.heroHeightDp(640, 24));
    }

    @Test
    public void createFirstViewportWordBudget() {
        // Visible copy above the fold after the restructure.
        String[] visible = {"Workshop", "Create.", "Pro tool",
                "Tactical board", "Map a game situation",
                "Start a session", "Workshop", "6 tools"};
        int words = 0;
        for (String s : visible) words += TrequoTokens.wordCount(s);
        assertTrue("visible words " + words,
                words <= TrequoTokens.WORD_BUDGET_VISIBLE);
        int mustRead = TrequoTokens.wordCount("Create.")
                + TrequoTokens.wordCount("Tactical board")
                + TrequoTokens.wordCount("Start a session");
        assertTrue("must-read words " + mustRead,
                mustRead <= TrequoTokens.WORD_BUDGET_MUST_READ);
        assertEquals(12, TrequoTokens.WORD_BUDGET_MUST_READ);
        assertEquals(45, TrequoTokens.WORD_BUDGET_VISIBLE);
        assertEquals(0, TrequoTokens.wordCount(null));
        assertEquals(0, TrequoTokens.wordCount("  "));
    }

    @Test
    public void searchIsTopChromeNotDockCell() {
        // Dock composition (26 Dec 2026): five dock cells exactly;
        // search/profile are top-chrome discs with selected state.
        assertTrue(MainActivity.searchFabVisible(false, "home"));
        assertTrue(MainActivity.searchFabVisible(false, "search"));
        assertFalse(MainActivity.searchFabVisible(true, "home"));
    }
}
