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

    /* Contrast matrix (proof lane 2026-12-30 train66): the approved
     * pairs above cover 6 foreground/background cells, all on GROUND
     * or PITCH. Text actually renders on seven surface tokens
     * (GROUND, SURFACE, RAISED, DEEP, FIELD_FILL, NAV_ACTIVE_FILL,
     * CALLOUT_FILL) in twelve text/semantic tokens: 12 x 7 = 84
     * cells, was 6. Every cell must clear the 4.5:1 text floor
     * (CraftGate.CONTRAST_TEXT_MIN); the tightest cell at base is
     * ERROR on RAISED at ~4.98:1. A failure names the token pair:
     * fix the token, never lower the floor or drop the cell.
     * Non-text: CONTROL_RIM (tappable ghost-control boundary) must
     * clear 3:1 (CONTRAST_LARGE_MIN) on all seven surfaces -- at
     * base it cleared only GROUND (3.21:1) and failed SURFACE
     * (2.99:1) / RAISED (2.88:1); the token was lightened in the
     * same patch. HAIRLINE/FIELD_BORDER stay decorative-only and
     * are deliberately not asserted here. */
    @Test
    public void textTokensClearTextFloorOnEverySurface() {
        String[] fgNames = {"TEXT", "TEXT_SECONDARY", "TEXT_MUTED",
                "GOLD", "DOCK_MUTED", "SUCCESS", "WARNING", "ERROR",
                "INFO", "ERROR_TEXT", "SEVERITY_HIGH", "SEVERITY_MED"};
        int[] foregrounds = {PremiumUi.TEXT, PremiumUi.TEXT_SECONDARY,
                PremiumUi.TEXT_MUTED, PremiumUi.GOLD,
                CraftGate.DOCK_MUTED, PremiumUi.SUCCESS,
                PremiumUi.WARNING, PremiumUi.ERROR, PremiumUi.INFO,
                PremiumUi.ERROR_TEXT, PremiumUi.SEVERITY_HIGH,
                PremiumUi.SEVERITY_MED};
        String[] bgNames = {"GROUND", "SURFACE", "RAISED", "DEEP",
                "FIELD_FILL", "NAV_ACTIVE_FILL", "CALLOUT_FILL"};
        int[] backgrounds = {PremiumUi.GROUND, PremiumUi.SURFACE,
                PremiumUi.RAISED, PremiumUi.DEEP, PremiumUi.FIELD_FILL,
                PremiumUi.NAV_ACTIVE_FILL, PremiumUi.CALLOUT_FILL};
        int cells = 0;
        for (int f = 0; f < foregrounds.length; f++) {
            for (int b = 0; b < backgrounds.length; b++) {
                double ratio = CraftGate.contrastRatio(
                        foregrounds[f], backgrounds[b]);
                assertTrue(fgNames[f] + " on " + bgNames[b]
                        + " ratio=" + ratio + " < 4.5 text floor",
                        ratio >= CraftGate.CONTRAST_TEXT_MIN);
                cells++;
            }
        }
        assertEquals(84, cells);
        System.out.println("CONTRAST-AUDIT text-cells=" + cells
                + "/84 floor=4.5");
    }

    @Test
    public void controlRimClearsNonTextFloorOnEverySurface() {
        String[] bgNames = {"GROUND", "SURFACE", "RAISED", "DEEP",
                "FIELD_FILL", "NAV_ACTIVE_FILL", "CALLOUT_FILL"};
        int[] backgrounds = {PremiumUi.GROUND, PremiumUi.SURFACE,
                PremiumUi.RAISED, PremiumUi.DEEP, PremiumUi.FIELD_FILL,
                PremiumUi.NAV_ACTIVE_FILL, PremiumUi.CALLOUT_FILL};
        for (int b = 0; b < backgrounds.length; b++) {
            double ratio = CraftGate.contrastRatio(
                    PremiumUi.CONTROL_RIM, backgrounds[b]);
            assertTrue("CONTROL_RIM on " + bgNames[b]
                    + " ratio=" + ratio + " < 3.0 non-text floor",
                    ratio >= CraftGate.CONTRAST_LARGE_MIN);
        }
        System.out.println("CONTRAST-AUDIT rim-cells=7/7 floor=3.0");
    }
}
