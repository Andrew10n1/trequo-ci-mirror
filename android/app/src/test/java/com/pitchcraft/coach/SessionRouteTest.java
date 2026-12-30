package com.pitchcraft.coach;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionRouteTest {
    @Test
    public void sessionPlayerPageRendersAndHomeAndLearnShowTheNewCards() {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("home");
        assertNotNull("home cover", a.body.findViewWithTag("home-session-cover"));
        assertNotNull(a.body.findViewWithTag("home-session-start"));
        assertNotNull("Cruyff photo hero with credit", a.body.findViewWithTag("home-session-photo"));
        a.showPage("learn");
        assertNotNull("learn scene", a.body.findViewWithTag("learn-scene-card"));
        assertNotNull("chapter covers", a.body.findViewWithTag("learn-chapters"));
        a.showPage("sessionplayer");
        assertNotNull("player", a.body.findViewWithTag("session-flow"));
        assertEquals("home", MainNavigation.parentPage("sessionplayer"));
    }

    @Test
    public void wengerPhotoIsBundledAndVerifiedWithItsCredit() {
        org.junit.Assert.assertTrue(PhotoLicence.shippable("coach-wenger"));
        org.junit.Assert.assertEquals("CC BY 2.0", PhotoLicence.entry("coach-wenger").licence);
    }
}
