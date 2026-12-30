package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Craft-gate assertions (Taste T8 / UUPM U1/U2/U6): contrast pairs and
 * scales. Pure Java — no Android, no org.json — so plain JUnit, no
 * Robolectric runner needed.
 */
public class CraftGateTest {

    @Test
    public void goldOnGroundPassesTextContrast() {
        assertTrue(CraftGate.contrastRatio(CraftGate.GOLD, CraftGate.GROUND) >= 4.5);
    }

    @Test
    public void inkOnGoldPassesAndCreamOnGoldFails() {
        assertTrue(CraftGate.contrastRatio(CraftGate.INK_ON_GOLD, CraftGate.GOLD) >= 4.5);
        // The banned pair this gate exists to catch: ink on the accent, 3.16:1.
        assertFalse(CraftGate.meetsTextContrast(CraftGate.CREAM, CraftGate.GOLD));
    }

    @Test
    public void mutedOnGroundAndVioletPitchPass() {
        assertTrue(CraftGate.contrastRatio(CraftGate.MUTED, CraftGate.GROUND) >= 4.5);
        // Violet board (2026-12-28) is darker than the killed green pitch:
        // muted now passes on it too — stricter surface, same gate.
        assertTrue(CraftGate.meetsTextContrast(CraftGate.MUTED, CraftGate.PITCH));
        // The pitch did not re-theme with the paper page: on-pitch type is the light pair.
        assertTrue(CraftGate.meetsTextContrast(CraftGate.PITCH_TEXT, CraftGate.PITCH));
        assertTrue(CraftGate.meetsTextContrast(CraftGate.PITCH_MARK, CraftGate.PITCH));
        // Dark violet: cream IS the light pitch-text pair, so it passes on the dark pitch.
        assertTrue(CraftGate.meetsTextContrast(CraftGate.CREAM, CraftGate.PITCH));
        // Violet accent #B896FF on violet board passes text contrast now.
        assertTrue(CraftGate.meetsTextContrast(CraftGate.GOLD, CraftGate.PITCH));
    }

    @Test
    public void everyApprovedPairPassesTextContrast() {
        for (int[] pair : CraftGate.TEXT_PAIRS) {
            assertTrue(CraftGate.meetsTextContrast(pair[0], pair[1]));
        }
    }

    @Test
    public void contrastRatioIsSymmetricAndBounded() {
        double ab = CraftGate.contrastRatio(CraftGate.CREAM, CraftGate.GROUND);
        double ba = CraftGate.contrastRatio(CraftGate.GROUND, CraftGate.CREAM);
        assertEquals(ab, ba, 0.001);
        assertEquals(1.0, CraftGate.contrastRatio(CraftGate.GOLD, CraftGate.GOLD), 0.001);
        assertTrue(ab > 14.0 && ab < 15.5);
    }

    @Test
    public void paletteDelegationValuesArePinned() {
        // Equality with PremiumUi/TrequoTheme; moving the palette must move these.
        assertEquals(0xFF201438, CraftGate.GROUND);
        assertEquals(0xFFB896FF, CraftGate.GOLD);
        assertEquals(0xFFF3EDF8, CraftGate.CREAM);
        assertEquals(0xFFA89BC0, CraftGate.MUTED);
        assertEquals(0xFF150A20, CraftGate.INK_ON_GOLD);
    }

    @Test
    public void layoutScalesAreTheGateValues() {
        assertEquals(20, CraftGate.PAGE_PAD_DP);
        assertEquals(32, CraftGate.PAGE_PAD_TABLET_DP);
        assertEquals(48, CraftGate.TOUCH_MIN_DP);
        assertEquals(13f, CraftGate.TYPE_FLOOR_SP, 0.001f);
        for (int step : CraftGate.SPACING_DP) {
            assertEquals(0, step % 4);
            assertTrue(CraftGate.isOnSpacingScale(step));
        }
        assertFalse(CraftGate.isOnSpacingScale(10));
        assertFalse(CraftGate.isOnSpacingScale(14));
        assertTrue(CraftGate.isOnRadiusScale(10));
        assertTrue(CraftGate.isOnRadiusScale(18));
        assertTrue(CraftGate.isOnRadiusScale(999));
        assertFalse(CraftGate.isOnRadiusScale(24));
        assertFalse(CraftGate.isOnRadiusScale(28));
    }
}
