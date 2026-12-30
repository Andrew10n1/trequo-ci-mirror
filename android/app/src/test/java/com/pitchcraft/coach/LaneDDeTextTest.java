package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lane D (video-ui 2026-12-22): screen-level de-texting is progressive
 * disclosure, never deletion. Each fold starts GONE behind one 48dp toggle
 * and opens in place with its content still in the hierarchy.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LaneDDeTextTest {
    private static void foldOpens(MainActivity a, String toggleTag, String groupTag) {
        View toggle = a.body.findViewWithTag(toggleTag);
        View group = a.body.findViewWithTag(groupTag);
        assertNotNull(toggleTag, toggle);
        assertNotNull(groupTag, group);
        assertTrue(toggleTag + " clickable", toggle.isClickable());
        assertTrue(toggleTag + " focusable", toggle.isFocusable());
        assertEquals(groupTag + " starts folded", View.GONE, group.getVisibility());
        toggle.performClick();
        assertEquals(groupTag + " opens in place", View.VISIBLE, group.getVisibility());
        toggle.performClick();
        assertEquals(groupTag + " folds again", View.GONE, group.getVisibility());
    }

    @Test public void analyseCatalogueOptionsFold() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysehome");
        foldOpens(a, "analyse-catalogue-toggle", "analyse-catalogue-options");
        // The folded actions and honesty copy are still present, not deleted.
        assertTrue(HubSmokeSupport.hasText(a.body, "Refresh catalogues now"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Add StatsBomb event matches"));
        assertTrue(HubSmokeSupport.hasText(a.body, "Import a clip"));
    }

    @Test public void learnSecondaryClusterFolds() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Learn");
        foldOpens(a, "learn.more-toggle", "learn.more-group");
        assertNotNull("train group kept", a.body.findViewWithTag("learn.train-group"));
    }

    @Test public void profileSectionsFold() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Profile");
        foldOpens(a, "profile.licence-studios-toggle", "profile.licence-studios-group");
        foldOpens(a, "profile.evidence-tail-toggle", "profile.evidence-tail-group");
        assertTrue(HubSmokeSupport.hasText(a.body, "Skills"));
    }

    @Test public void createDoorDistinctionFolds() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Create");
        View why = a.body.findViewWithTag("create-problem-door-why");
        View distinction = a.body.findViewWithTag("create-problem-door-distinction");
        assertNotNull("door why toggle", why);
        assertNotNull("door distinction kept", distinction);
        assertEquals(View.GONE, distinction.getVisibility());
        why.performClick();
        assertEquals(View.VISIBLE, distinction.getVisibility());
    }

    @Test public void dJugendHeadIsOneLine() {
        MainActivity a = HubSmokeSupport.boot();
        DJugendScreen.tab = "planer"; // static tab: isolate from other classes in the fork
        a.showPage("djugend");
        assertTrue(HubSmokeSupport.hasText(a.body, "D-Jugend"));
        // Rail is DE-only now; the bilingual subtitle survives as description.
        assertTrue(HubSmokeSupport.hasDescWith(a.body, "Week, session and running order"));
    }
}
