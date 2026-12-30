package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.robolectric.shadows.ShadowLooper;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Smoke test for the Home hub: opens it, checks the touchline tools and shortcuts, taps each and checks where it lands. Authored, not run. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeHomeTest {
    /* Test updated to the redesign (19fec325 HomeHub.renderHome): the magazine Home no longer carries
     * the "Work on the game" touchline cards — addHomeTools() runs only in the curriculum-error state
     * (19fec325 HomeHub.java:77-81). The secondary tools are reached by the redesign's own routes:
     * the bottom nav (Studium = Match Lab, Entscheiden = Decision Trainer, Coach K; MainActivity.java
     * NAV_TABS :82-85), the Home footer (Profil / Session Builder / Einstellungen, HomeHub.java:486-488)
     * and, from the Session Builder's "← Create" link, the Create hub (Tactical Board, Game Model).
     * Each test still checks that every touchline tool opens its page and that Home is one tap back. */
    private static final String[][] ROUTES = {
            {"Study", "study"}, {"Create:Tactical board.", "boardpro"}, {"Footer:Plan", "create"},
            {"Coach K", "coach"}, {"Decide", "decide"}};

    private static void open(MainActivity a, String route) {
        if (route.startsWith("Footer:")) {
            HubSmokeSupport.tapNav(a, "Home");
            HubSmokeSupport.tap(HubSmokeSupport.nonNull(route, HubSmokeSupport.descExact(a.body, route.substring(7))));
        } else if (route.startsWith("Create:")) {
            HubSmokeSupport.tapNav(a, "Create");
            HubSmokeSupport.tap(HubSmokeSupport.nonNull(route, HubSmokeSupport.descStarting(a.body, route.substring(7))));
        } else {
            HubSmokeSupport.tapNav(a, route);
        }
        ShadowLooper.idleMainLooper();
    }

    @Test public void orbitLabelNeverCoversSubjectFocalArea() {
        // Full label at normal widths; narrowed at 320dp so the
        // orbit wrap (label + 8 gap + 48 target) starts at/right
        // of the 0.55W photo focal x, clear of the subject.
        assertEquals(120, MockHome.orbitLabelWidthDp(390));
        assertEquals(120, MockHome.orbitLabelWidthDp(411));
        assertEquals(88, MockHome.orbitLabelWidthDp(320));
        for (int w : new int[]{320, 360, 390, 411}) {
            int wrapLeft = w - (MockHome.orbitLabelWidthDp(w) + 8 + 48);
            assertTrue("wrap left " + wrapLeft + " at " + w + "dp",
                    wrapLeft >= Math.round(w * 0.55f) - 1);
        }
    }

    @Test public void opensOnHomeWithTouchlineSection() {
        MainActivity a = HubSmokeSupport.boot();
        assertEquals("home", a.page);
        assertTrue(a.body.getChildCount() > 0);
        assertTrue("the quiet footer carries the secondary entries",
                HubSmokeSupport.descStarting(a.body, "Plan") != null);
    }

    @Test public void touchlineToolsAreAllPresent() {
        for (String[] r : ROUTES) {
            MainActivity a = HubSmokeSupport.boot();
            open(a, r[0]);
            assertEquals("route " + r[0], r[1], a.page);
        }
    }

    @Test public void eachToolOpensItsPageAndHomeTabReturns() {
        MainActivity a = HubSmokeSupport.boot();
        for (String[] r : ROUTES) {
            open(a, r[0]);
            assertEquals(r[1], a.page);
            assertTrue("page rendered nothing: " + r[1], a.body.getChildCount() > 0);
            HubSmokeSupport.tapNav(a, "Home");
            assertEquals("home", a.page);
        }
    }

    @Test public void homeRendersReuseOneLessonsCopy() {
        MainActivity a = HubSmokeSupport.boot();
        int before = CurriculumRepository.copyCountForTest();
        for (int i = 0; i < 3; i++) HubSmokeSupport.tapNav(a, "Home");
        ShadowLooper.idleMainLooper();
        assertEquals("home", a.page);
        int copies = CurriculumRepository.copyCountForTest() - before;
        assertTrue("three Heute renders made " + copies + " full lessons copies; Heute must reuse "
                + "one cached tree (buildIssue/planToday used to deep-copy 12.4 MB per render)",
                copies <= 1);
    }

    @Test public void bottomNavReachesAllFiveHubs() {
        MainActivity a = HubSmokeSupport.boot();
        String[][] tabs = {{"Learn", "learn"}, {"Study", "study"}, {"Create", "create"}, {"Profile", "profile"}, {"Home", "home"}};
        for (String[] t : tabs) {
            HubSmokeSupport.tapNav(a, t[0]);
            assertEquals(t[1], a.page);
            assertTrue(a.body.getChildCount() > 0);
        }
    }
}
