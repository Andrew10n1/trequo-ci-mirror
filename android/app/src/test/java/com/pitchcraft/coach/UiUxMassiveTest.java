package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Pins for the 22 Dec 2026 massive UI/UX pass (shared tokens + easing). */
public class UiUxMassiveTest {

    @Test
    public void radiusLadderIsOneSystem() {
        assertEquals(18, CraftGate.RADIUS_DP);
        assertEquals(10, CraftGate.RADIUS_SMALL_DP);
        assertTrue(CraftGate.isOnRadiusScale(18));
        assertTrue(CraftGate.isOnRadiusScale(10));
    }

    @Test
    public void mutedTextClearsAaOnEverySurface() {
        assertTrue(CraftGate.contrastRatio(CraftGate.MUTED, CraftGate.GROUND) >= 4.5);
        assertTrue(CraftGate.contrastRatio(CraftGate.MUTED, PremiumUi.SURFACE) >= 4.5);
        assertTrue(CraftGate.contrastRatio(CraftGate.MUTED, PremiumUi.RAISED) >= 4.5);
    }

    @Test
    public void typeAndSpacingFloors() {
        assertTrue(PremiumUi.LABEL_SP >= 12f);
        assertTrue(PremiumUi.BODY_SP >= 16f);
        assertEquals(0, PremiumUi.SECTION_GAP_DP % 4);
        assertEquals(32, PremiumUi.SECTION_GAP_DP);
        assertTrue(PremiumUi.TOUCH_DP >= 48);
    }

    @Test
    public void easeIsTheDocumentedStrongCurve() {
        assertEquals(0f, SessionMotion.ease(0f), 0.001f);
        assertEquals(1f, SessionMotion.ease(1f), 0.001f);
        assertTrue(SessionMotion.ease(0.25f) > 0.70f);
        assertTrue(SessionMotion.ease(0.5f) > 0.93f);
    }

    @Test
    public void uiMotionVocabularyIsTheSpec() {
        assertEquals(220, TrequoTheme.MOTION_MOVE_PAGE_MS);
        assertEquals(220, TrequoTheme.MOTION_MOVE_ENTER_MS);
        assertEquals(380, TrequoTheme.MOTION_SHEET_MS);
        assertEquals(40, TrequoTheme.MOTION_STAGGER_MS);
    }
}
