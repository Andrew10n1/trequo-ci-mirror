package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Taste/motion lane (Emil Kowalski rules): pure easing + stagger helpers. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SessionMotionTasteTest {

    @Test
    public void easeOutIsStrongAndMonotonic() {
        assertEquals(0f, SessionMotion.ease(0f), 0.0001f);
        assertEquals(1f, SessionMotion.ease(1f), 0.0001f);
        // Strong ease-out cubic-bezier(0.23, 1, 0.32, 1) is now the one shared
        // curve (docs/ui-rules.md sections 4 and 13, 22 Dec 2026 UI/UX pass;
        // SessionMotion.ease). This supersedes the 14 Dec 2026 reconciliation
        // that kept the weaker ease-out cubic (0.875 at t=0.5): the documented
        // curve gives ~0.775 at t=0.25 and ~0.966 at t=0.5.
        assertTrue(SessionMotion.ease(0.25f) > 0.75f);
        assertEquals(0.775f, SessionMotion.ease(0.25f), 0.001f);
        assertEquals(0.966f, SessionMotion.ease(0.5f), 0.001f);
        float prev = 0f;
        for (float t = 0f; t <= 1f; t += 0.05f) {
            float v = SessionMotion.ease(t);
            assertTrue(v >= prev);
            prev = v;
        }
    }

    @Test
    public void drawerAndInOutCurvesHitEndpoints() {
        assertEquals(0f, SessionMotion.easeDrawer(0f), 0.0001f);
        assertEquals(1f, SessionMotion.easeDrawer(1f), 0.0001f);
        assertTrue(SessionMotion.easeInOut(0.5f) > 0.5f && SessionMotion.easeInOut(0.5f) < 0.65f);
    }

    @Test
    public void staggerIsNonUniformAndCapped() {
        assertEquals(0L, SessionMotion.staggerDelayMs(0));
        assertEquals(45L, SessionMotion.staggerDelayMs(1));
        assertEquals(85L, SessionMotion.staggerDelayMs(2));
        // Item 20 arrives with item 6 — never a 900 ms metronome queue.
        assertEquals(SessionMotion.staggerDelayMs(6), SessionMotion.staggerDelayMs(20));
        assertTrue(SessionMotion.staggerDelayMs(6) <= 300L);
    }

    @Test
    public void pressAndBannerTimingIsAsymmetric() {
        assertTrue(TrequoTheme.MOTION_PRESS_DOWN_MS < TrequoTheme.MOTION_PRESS_UP_MS);
        assertTrue(TrequoTheme.MOTION_BANNER_EXIT_MS < TrequoTheme.MOTION_BANNER_ENTER_MS);
        assertTrue(TrequoTheme.MOTION_PRESS_DOWN_MS >= 100 && TrequoTheme.MOTION_PRESS_UP_MS <= 160);
    }
}
