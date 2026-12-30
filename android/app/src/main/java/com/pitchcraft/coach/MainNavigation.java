package com.pitchcraft.coach;

/**
 * Page navigation mapping for the app shell. The tables themselves live in
 * {@link RouteRegistry} (one row per page key: canonical, parent, dock tab,
 * section, restorable); this class keeps the historical entry points so
 * MainActivity and tests call them unchanged.
 *
 * <p>Contract (unchanged): back navigation climbs {@link #parentPage}
 * (history first, parent as fallback; "home" has no parent and leaves the
 * app; legacy alias keys keep their parents so old links keep working),
 * and the bottom navigation highlights {@link #navTabForPage} -- ALWAYS
 * the tab of the page actually on screen, derived from the page key alone,
 * "" when the page has no dock destination. No page ever borrows another
 * destination's highlight (the 3 Dec 2026 Session-Builder-highlighted-Coach
 * defect stays impossible by construction).
 *
 * <p>Programmatic Views are a deliberate choice and are unchanged.
 */
final class MainNavigation {

    private MainNavigation() {}

    /** In-app parent of a page, mirroring the back links each screen renders. */
    static String parentPage(String page) {
        return RouteRegistry.parentPage(page);
    }

    /** Dock tab to highlight for a page key; "" highlights nothing. */
    static String navTabForPage(String page) {
        return RouteRegistry.navTabForPage(page);
    }

    /**
     * Kept for existing callers and tests: the highlight derives from the
     * page key alone, so {@code boardTab} is ignored (it still drives the
     * Board's back link via MainActivity.boardOrigin(), never the highlight).
     */
    static String navTabForPage(String page, String boardTab) {
        return RouteRegistry.navTabForPage(page);
    }
}
