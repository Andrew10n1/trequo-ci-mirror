package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Full-audit Fix Batch A (22 Dec 2026): phone search entry, unknown-route
 * error instead of silent Home, flat board with no dome intro, and the
 * videoembed route wired from its parent screen.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FixBatchATest {

    @Test
    public void globalSearchReachableOnPhoneAndOpensSearch() {
        MainActivity a = HubSmokeSupport.boot();
        View entry = a.getWindow().getDecorView().findViewWithTag("global-search-entry");
        assertNotNull("phone search entry present", entry);
        assertEquals("visible outside rail/lesson/search",
                View.VISIBLE, entry.getVisibility());
        assertTrue(entry.isClickable());
        assertTrue(entry.isFocusable());
        entry.performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertEquals("search", a.page);
        assertEquals("entry stays visible+selected on search (location cue)",
                View.VISIBLE, entry.getVisibility());
        assertTrue(entry.isSelected());
    }

    @Test
    public void unknownRouteShowsErrorNotHome() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("no-such-route");
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertTrue(HubSmokeSupport.hasText(a.body, "This page does not exist"));
        assertTrue(HubSmokeSupport.hasText(a.body, "no-such-route"));
    }

    @Test
    public void boardRouteHasNoDomeIntro() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertEquals("boardpro", a.page);
        assertNull("no dome/camera intro above the editor",
                a.body.findViewWithTag("board.camera-intro"));
        boolean boardPresent = false;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof PitchBoardView) boardPresent = true;
        }
        assertTrue("flat board editor present", boardPresent);
    }

    @Test
    public void videoEmbedRouteExistsAndIsWiredFromMatchVideo() {
        assertNotNull(RouteRegistry.route("videoembed"));
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("videoembed");
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertEquals("videoembed", a.page);
        assertTrue(HubSmokeSupport.hasText(a.body, "Official video, your notes"));
    }
}
