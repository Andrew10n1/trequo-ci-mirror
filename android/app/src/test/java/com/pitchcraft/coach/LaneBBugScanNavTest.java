package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane B deep bug scan (24 Dec 2026): navigation/routes/UI-function
 * regressions. Each test pins one fixed defect; see laneB REPORT.md.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LaneBBugScanNavTest {

    /** Internal card routes open; the external allowlist stays narrow. */
    @Test public void internalRoutesKnownExternalAllowlistUnchanged() {
        for (String route : new String[]{"matchlab", "masterclasses", "guidedmatch",
                "model", "gamelab", "boardpro", "search", "settings"}) {
            assertTrue(route + " is a known internal page", RouteRegistry.isKnownPage(route));
            assertFalse(route + " must not become externally openable",
                    RouteRegistry.isOpenable(route));
        }
        assertFalse(RouteRegistry.isKnownPage(null));
        assertFalse(RouteRegistry.isKnownPage(""));
        assertFalse(RouteRegistry.isKnownPage("no-such-page"));
        assertTrue(RouteRegistry.isOpenable("session"));
    }

    /** Saved history: A-B-A kept, unknown dropped, alias dupes collapsed. */
    @Test public void sanitizeHistoryKeepsRealBackPath() {
        List<String> saved = Arrays.asList(
                "learn", "create", "learn", "no-such-page", null, "home");
        assertEquals(Arrays.asList("learn", "create", "learn", "home"),
                new ArrayList<>(RouteRegistry.sanitizeHistory(saved, "search")));
        // Current page and its alias twin at the head collapse away.
        assertEquals(Arrays.asList("learn"),
                new ArrayList<>(RouteRegistry.sanitizeHistory(
                        Arrays.asList("decision", "decide", "learn"), "decide")));
        assertTrue(RouteRegistry.sanitizeHistory(null, "home").isEmpty());
        // Cap keeps the 24 most recent (head-first input).
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 40; i++) many.add(i % 2 == 0 ? "learn" : "create");
        assertEquals(24, RouteRegistry.sanitizeHistory(many, "search").size());
    }

    /** Null/blank routes stay put instead of crashing/poisoning state. */
    @Test public void blankRouteIsIgnoredNotACrash() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("create");
        a.showPage(null);
        assertEquals("create", a.page);
        a.showPage("   ");
        assertEquals("create", a.page);
        a.showPage(" learn ");
        assertEquals("learn", a.page);
    }

    /** Search Back returns to the page search was opened from. */
    @Test public void searchBackFollowsTheVisit() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("create");
        a.showPage("search");
        TextView back = HubSmokeSupport.textContaining(a.body, "← Back");
        assertTrue("search back row present", back != null);
        back.performClick();
        assertEquals("create", a.page);
    }

    /** A stale invisible/unclickable search disc self-heals on navigate. */
    @Test public void searchFabStateReassertedOnNavigate() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("profile");
        assertEquals(View.VISIBLE, a.searchEntryFab.getVisibility());
        a.searchEntryFab.setAlpha(0f);
        a.searchEntryFab.setClickable(false);
        a.showPage("settings");
        assertEquals(View.VISIBLE, a.searchEntryFab.getVisibility());
        assertEquals(1f, a.searchEntryFab.getAlpha(), 0f);
        assertTrue(a.searchEntryFab.isClickable());
        a.showPage("search");
        assertEquals(View.VISIBLE, a.searchEntryFab.getVisibility());
        assertTrue(a.searchEntryFab.isClickable());
        assertTrue(a.searchEntryFab.isSelected());
    }

    /** Re-tapping the current dock destination keeps the back path. */
    @Test public void sameTabTapKeepsHistory() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("profile");
        a.showPage("learn");
        int historyBefore = a.historyForTest().size();
        LinearLayout learnItem = (LinearLayout) a.navigation.getChildAt(1);
        learnItem.performClick();
        assertEquals("learn", a.page);
        assertEquals(historyBefore, a.historyForTest().size());
        a.onBackPressed();
        assertEquals("profile", a.page);
    }
}
