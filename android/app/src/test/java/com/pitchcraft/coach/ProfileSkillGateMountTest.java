package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The profile radar caption must describe a gesture that exists, and the SkillGate ladder must be
 * mounted rather than left as an uncalled method. JVM/Robolectric, not a device check.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ProfileSkillGateMountTest {
    private static MainActivity profile() {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Profile");
        assertEquals("profile", a.page);
        return a;
    }

    @Test public void radarCaptionDoesNotPromiseATapThatDoesNothing() {
        MainActivity a = profile();
        assertTrue("the ring legend is still stated",
                HubSmokeSupport.hasText(a.body, "ring = coverage"));
        assertFalse("no gesture is advertised before one is wired",
                HubSmokeSupport.hasText(a.body, "Tap an axis"));
    }

    @Test public void skillGateLadderIsMountedOnTheProfile() {
        MainActivity a = profile();
        assertTrue("the ladder section renders",
                HubSmokeSupport.hasText(a.body, "SkillGate ladder"));
    }
}
