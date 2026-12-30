package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Smoke test for the Study tools that replaced the removed Analyse hub: the title, the tool rows,
 * and where each one goes. The old "analyse" page now resolves to Study.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HubSmokeAnalyseTest {
    private static MainActivity study() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Study");
        assertEquals("study", a.page);
        return a;
    }

    @Test public void showsStudyToolsOnStudy() {
        MainActivity a = study();
        assertTrue(HubSmokeSupport.hasText(a.body, "Study tools"));
        for (String t : new String[]{"Match events", "Tactical Board", "Match analysis", "Match Review", "Analysis notebook"}) {
            HubSmokeSupport.nonNull(t, HubSmokeSupport.descButton(a.body, t));
        }
    }

    @Test public void analyseRouteStillResolvesToStudy() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analyse");
        assertEquals("study", a.page);
    }

    @Test public void toolsNavigateAndStudyTabReturns() {
        MainActivity a = study();
        String[][] routes = {{"Tactical Board", "boardpro"}, {"Match Review", "review"}, {"Analysis notebook", "notebook"}};
        for (String[] r : routes) {
            assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull(r[0], HubSmokeSupport.descButton(a.body, r[0]))));
            assertEquals(r[1], a.page);
            assertTrue(a.body.getChildCount() > 0);
            HubSmokeSupport.tapNav(a, "Study");
            assertEquals("study", a.page);
        }
    }

    @Test public void sampleStoryCoverCarriesEditorialFullBleed() {
        MainActivity a = study();
        View world = HubSmokeSupport.nonNull("study world",
                a.body.findViewWithTag("analyse-study-world"));
        assertTrue(HubSmokeSupport.tap(world));
        // Editorial full-bleed cover (2026-12-25): duotoned approved
        // photo under the cinematic grade, decorative and unspoken,
        // bleeding past the body padding instead of an inset card.
        View cover = a.body.findViewWithTag("matchlab-cover");
        assertNotNull("sample story cover present", cover);
        View cinematic = a.body.findViewWithTag("matchlab-cover-cinematic-bleed");
        assertNotNull("cover cinematic layer present", cinematic);
        boolean duotone = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if ("photo-duotone".equals(v.getTag())) duotone = true;
        }
        assertTrue("cover photo duotone graded", duotone);
        assertFalse(cinematic.isClickable());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO,
                cinematic.getImportantForAccessibility());
        assertFalse("body clips cover to padding", a.body.getClipToPadding());
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cover.getLayoutParams();
        assertEquals(-a.body.getPaddingLeft(), lp.leftMargin);
        assertEquals(-a.body.getPaddingRight(), lp.rightMargin);
        // Height scales with the frame, bounded at both ends: the
        // 320dp phone keeps near the old 190dp, wide windows cap.
        assertEquals(192, MatchLabScreen.coverHeightDp(320));
        assertEquals(216, MatchLabScreen.coverHeightDp(360));
        assertEquals(288, MatchLabScreen.coverHeightDp(840));
        assertEquals(216, MatchLabScreen.coverHeightDp(0));
    }

    @Test public void matchEventsAndMatchAnalysisRenderInPlaceWithoutCrash() {
        MainActivity a = study();
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Match events", HubSmokeSupport.descButton(a.body, "Match events"))));
        assertTrue("Match events rendered nothing", a.body.getChildCount() > 0);
        HubSmokeSupport.tapNav(a, "Study");
        assertTrue(HubSmokeSupport.tap(HubSmokeSupport.nonNull("Match analysis", HubSmokeSupport.descButton(a.body, "Match analysis"))));
        assertTrue("Match analysis rendered nothing", a.body.getChildCount() > 0);
    }
}
