package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/**
 * Smoke test for the Create hub after the photo-led redesign: photographic opening with one primary action,
 * photo tiles for Session Designer, Tactical Board and Game Lab, and the Reference list below. The session
 * plan preview and all seven destinations stay reachable; only their presentation changed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeCreateTest {
    private static MainActivity create() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Create");
        assertEquals("create", a.page);
        return a;
    }

    @Test public void showsCoreToolsAndExtras() {
        MainActivity a = create();
        // The bento carries the plan state and its one primary action
        // (copy updated to the bento redesign; the old hero line is gone).
        assertTrue(HubSmokeSupport.hasText(a.body, "Session builder"));
        // Iteration 14/16: rooms stand numbered in the itinerary
        // (01 tools, 02 plan/problem, 03 reference/week); the
        // retired "Work on the game" head is gone.
        assertTrue(HubSmokeSupport.hasText(a.body, "02 \u00b7 Plan and problem"));
        assertTrue(HubSmokeSupport.hasText(a.body, "03 \u00b7 Reference and week"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Reference"));
        // Test updated to the redesign: the Session Designer tile left the Create hub (owner decision
        // 3 Dec 2026, 19fec325 CreateHub.renderCreate comment "Session Designer no longer lives here: it
        // is a secondary entry at the foot of the session screen (SessionBuilderEntry.HOME = SESSION)").
        // Its tile copy is gone with it; the entry is checked on the session screen below.
        assertNull("one door to the Designer: no tile on the Create hub", HubSmokeSupport.descStarting(a.body, "Session Designer"));
        for (String t : new String[]{"Tactical board.", "Session Builder", "Drill Library", "Notebook"}) {
            if ("Session Builder".equals(t)) continue; // opened by the hero button, no longer a named tile
            HubSmokeSupport.nonNull(t, HubSmokeSupport.descStarting(a.body, t));
        }
        assertTrue(HubSmokeSupport.nonNull("hero action", HubSmokeSupport.buttonStarting(a.body, "Start a session")).isClickable());
    }

    @Test public void emptyStateSubtitlesShowOnFreshStore() {
        MainActivity a = create();
        assertTrue(HubSmokeSupport.hasText(a.body, "Map a game situation"));
        // Drill count comes from DrillLibraryData; pin the shape, not a
        // stale count that breaks whenever the library grows.
        assertTrue(HubSmokeSupport.hasText(a.body, "drills with diagrams"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Session builder"));
    }

    @Test public void sessionHeroCarriesCinematicGrade() {
        MainActivity a = create();
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("hero action",
                HubSmokeSupport.buttonStarting(a.body, "Start a session"))));
        assertEquals("session", a.page);
        // Cinematic opt-in (2026-12-25): full-bleed grade layer over
        // the duotoned aerial photo, decorative and unspoken, with
        // the hero type above it (Learn pattern).
        View cinematic = null;
        boolean duotone = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("session-hero-cinematic-bleed".equals(v.getTag())) cinematic = v;
            if ("photo-duotone".equals(v.getTag())) duotone = true;
        }
        assertNotNull("session hero cinematic layer present", cinematic);
        assertTrue("session hero photo duotone graded", duotone);
        assertTrue(!cinematic.isClickable());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                cinematic.getImportantForAccessibility());
    }

    @Test public void pageCardsNavigate() {
        MainActivity a = create();
        // Game Model and Model map moved off Create (16 Dec 2026): Decide and Profile link them now.
        String[][] routes = {{"Tactical board.", "boardpro"}, {"Notebook", "notebook"}};
        for (String[] r : routes) {
            assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull(r[0], HubSmokeSupport.descStarting(a.body, r[0]))));
            assertEquals(r[1], a.page);
            assertTrue(a.body.getChildCount() > 0);
            HubSmokeSupport.tapNav(a, "Create");
            assertEquals("create", a.page);
        }
        // Session Builder is the hero's single primary action on this layout.
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("hero action", HubSmokeSupport.buttonStarting(a.body, "Start a session"))));
        assertEquals("session", a.page);
        assertTrue(a.body.getChildCount() > 0);
    }

    @Test public void drillLibraryAndSessionDesignerLaunchTheirActivities() {
        MainActivity a = create();
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Drill Library", HubSmokeSupport.descStarting(a.body, "Drill Library"))));
        Intent first = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(first);
        assertEquals(DrillLibraryActivity.class.getName(), first.getComponent().getClassName());
        HubSmokeSupport.tapNav(a, "Create");
        // Updated to the redesign (19fec325, see showsCoreToolsAndExtras): the Designer's one door is
        // the secondary entry at the foot of the session screen.
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("hero action", HubSmokeSupport.buttonStarting(a.body, "Start a session"))));
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Session Designer", HubSmokeSupport.descStarting(a.body, "Session Designer"))));
        Intent second = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(second);
        assertEquals(SessionDesignActivity.class.getName(), second.getComponent().getClassName());
    }

    /**
     * The teaching week and its set-piece shelf belong to the page the nav calls Plan, so they must be
     * mounted by renderCreate, not only by the session screen. The band must also add real height to
     * that page, and the page must carry the "Teaching week" head once: the lane-1 merge left a
     * second copy of the route graphic and that head behind the problem door.
     */
    @Test public void planBandIsMountedOnThePlanPageAndAddsHeight() {
        MainActivity a = create();
        assertTrue("teaching week missing from Plan", HubSmokeSupport.hasText(a.body, "Teaching week"));
        assertTrue("set-piece shelf missing from Plan", HubSmokeSupport.hasText(a.body, "Set-piece shelf"));
        assertEquals("the week head repeats", 1, heads(a.body, "Teaching week"));

        int width = a.getResources().getDisplayMetrics().widthPixels;
        int withBand = measuredHeight(a.body, width);
        View band = planBand(a.body);
        assertNotNull("the teaching week is not a band of the page body", band);
        a.body.removeView(band);
        int withoutBand = measuredHeight(a.body, width);
        assertTrue("the plan band added no height: " + withBand + " -> " + withoutBand,
                withBand - withoutBand > PremiumUi.dp(a, 120));
    }

    @Test public void primaryUsesCanonicalAnatomy() {
        MainActivity a = create();
        View primary = a.body.findViewWithTag("create-bento-primary");
        assertNotNull("create primary pill", primary);
        // TrequoButtons PRIMARY: 56dp floor + trailing arrow disc.
        assertTrue(primary.getMinimumHeight() >= PremiumUi.dp(a, 56));
        assertNotNull("trailing disc",
                ((TextView) primary).getCompoundDrawables()[2]);
    }

    private static int heads(View root, String text) {
        int n = 0;
        for (View v : HubSmokeSupport.all(root)) {
            if (v instanceof TextView && ((TextView) v).getText().toString().contains(text)) n++;
        }
        return n;
    }

    private static int measuredHeight(View body, int width) {
        body.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return body.getMeasuredHeight();
    }

    /** The page band holding the teaching week: the direct child of the page body above that head. */
    private static View planBand(View body) {
        View anchor = HubSmokeSupport.textContaining(body, "Teaching week");
        View cur = anchor;
        while (cur != null && cur.getParent() != body) cur = (View) cur.getParent();
        return cur;
    }
}
