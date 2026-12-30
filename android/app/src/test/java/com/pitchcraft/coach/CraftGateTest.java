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

    /* Intended-pair contrast matrix (proof lane 2026-12-30 train67):
     * train66 asserted 12 text tokens x 7 surfaces (84 cells) + the
     * CONTROL_RIM row, but the palette also declares intended pairs
     * that matrix never touches: on-accent ink on each accent fill,
     * semantic text on its tint surface, feature colours on the
     * featured surfaces, chalk/instrument/tag text on its board,
     * the magnetic-disc label rule (DISC_INK on the cream disc,
     * WHITE on red/blue -- ChalkInstrumentKit.magneticDisc), and
     * ink on the gold button gradient / Tifo gold. 46 text cells
     * at the 4.5:1 floor. At base 4 cells failed: CHALK_FAINT on
     * CHALK_BOARD 4.31:1 and CHALK_BOARD_DEEP 4.45:1, WHITE on
     * DISC_RED 3.91:1 and DISC_BLUE 3.20:1; the three tokens moved
     * in the same patch (CHALK_FAINT lightened, discs darkened).
     * Non-text: board marks (teams, ball, pass/defence/space,
     * discs, chalk) on every board band = 11 x 4 = 44 cells at
     * 3:1; darkening the discs for their labels must not drop the
     * disc itself under 3:1 (tightest DISC_BLUE on PITCH_B
     * 3.11:1). MARKER_LOCKED stays excluded by name: a deliberately
     * dim locked state, not a mark that must be found. A failure
     * names the pair: fix the token, never lower a floor. */
    @Test
    public void intendedTextPairsClearTextFloor() {
        String[][] names = {
                {"ON_ACCENT_ACID_LIME", "ACCENT_ACID_LIME"},
                {"ON_ACCENT_PITCH_GREEN", "ACCENT_PITCH_GREEN"},
                {"ON_ACCENT_ICE_BLUE", "ACCENT_ICE_BLUE"},
                {"ON_ACCENT_AMBER", "ACCENT_AMBER"},
                {"ON_ACCENT_VIOLET", "ACCENT_VIOLET"},
                {"ON_ACCENT_TEAL", "ACCENT_TEAL"},
                {"ON_ACCENT_ROSE", "ACCENT_ROSE"},
                {"SUCCESS", "SUCCESS_TINT"},
                {"ERROR_TEXT", "ERROR_TINT"},
                {"TEXT", "SUCCESS_TINT"},
                {"TEXT", "ERROR_TINT"},
                {"FEATURE_LIME", "FEATURED_A"},
                {"FEATURE_LIME", "FEATURED_B"},
                {"FEATURE_LIME", "FEATURED_C"},
                {"FEATURE_LAVENDER", "FEATURED_A"},
                {"FEATURE_LAVENDER", "FEATURED_B"},
                {"FEATURE_LAVENDER", "FEATURED_C"},
                {"FEATURE_TEAL", "FEATURED_A"},
                {"FEATURE_TEAL", "FEATURED_B"},
                {"FEATURE_TEAL", "FEATURED_C"},
                {"FEATURE_ROSE", "FEATURED_A"},
                {"FEATURE_ROSE", "FEATURED_B"},
                {"FEATURE_ROSE", "FEATURED_C"},
                {"FEATURE_BLUE", "FEATURED_A"},
                {"FEATURE_BLUE", "FEATURED_B"},
                {"FEATURE_BLUE", "FEATURED_C"},
                {"FEATURE_SKY", "FEATURED_A"},
                {"FEATURE_SKY", "FEATURED_B"},
                {"FEATURE_SKY", "FEATURED_C"},
                {"CHALK", "CHALK_BOARD"},
                {"CHALK", "CHALK_BOARD_DEEP"},
                {"CHALK_DIM", "CHALK_BOARD"},
                {"CHALK_DIM", "CHALK_BOARD_DEEP"},
                {"CHALK_FAINT", "CHALK_BOARD"},
                {"CHALK_FAINT", "CHALK_BOARD_DEEP"},
                {"INSTRUMENT_CHALK", "INSTRUMENT_BOARD"},
                {"INSTRUMENT_CHALK_MUTED", "INSTRUMENT_BOARD"},
                {"CHALK_UI_DIM", "CHALK_UI_BOARD"},
                {"CHALK_UI_DIM", "CHALK_UI_BOARD_DEEP"},
                {"TAG_CHALK", "TAG_BOARD"},
                {"DISC_INK", "CHALK"},
                {"WHITE", "DISC_RED"},
                {"WHITE", "DISC_BLUE"},
                {"ON_GOLD_DARK", "BUTTON_GOLD_TOP"},
                {"ON_GOLD_DARK", "BUTTON_GOLD_FOOT"},
                {"TIFO_INK", "TIFO_GOLD"}};
        int[][] pairs = {
                {PremiumUi.ON_ACCENT_ACID_LIME, PremiumUi.ACCENT_ACID_LIME},
                {PremiumUi.ON_ACCENT_PITCH_GREEN, PremiumUi.ACCENT_PITCH_GREEN},
                {PremiumUi.ON_ACCENT_ICE_BLUE, PremiumUi.ACCENT_ICE_BLUE},
                {PremiumUi.ON_ACCENT_AMBER, PremiumUi.ACCENT_AMBER},
                {PremiumUi.ON_ACCENT_VIOLET, PremiumUi.ACCENT_VIOLET},
                {PremiumUi.ON_ACCENT_TEAL, PremiumUi.ACCENT_TEAL},
                {PremiumUi.ON_ACCENT_ROSE, PremiumUi.ACCENT_ROSE},
                {PremiumUi.SUCCESS, PremiumUi.SUCCESS_TINT},
                {PremiumUi.ERROR_TEXT, PremiumUi.ERROR_TINT},
                {PremiumUi.TEXT, PremiumUi.SUCCESS_TINT},
                {PremiumUi.TEXT, PremiumUi.ERROR_TINT},
                {PremiumUi.FEATURE_LIME, PremiumUi.FEATURED_A},
                {PremiumUi.FEATURE_LIME, PremiumUi.FEATURED_B},
                {PremiumUi.FEATURE_LIME, PremiumUi.FEATURED_C},
                {PremiumUi.FEATURE_LAVENDER, PremiumUi.FEATURED_A},
                {PremiumUi.FEATURE_LAVENDER, PremiumUi.FEATURED_B},
                {PremiumUi.FEATURE_LAVENDER, PremiumUi.FEATURED_C},
                {PremiumUi.FEATURE_TEAL, PremiumUi.FEATURED_A},
                {PremiumUi.FEATURE_TEAL, PremiumUi.FEATURED_B},
                {PremiumUi.FEATURE_TEAL, PremiumUi.FEATURED_C},
                {PremiumUi.FEATURE_ROSE, PremiumUi.FEATURED_A},
                {PremiumUi.FEATURE_ROSE, PremiumUi.FEATURED_B},
                {PremiumUi.FEATURE_ROSE, PremiumUi.FEATURED_C},
                {PremiumUi.FEATURE_BLUE, PremiumUi.FEATURED_A},
                {PremiumUi.FEATURE_BLUE, PremiumUi.FEATURED_B},
                {PremiumUi.FEATURE_BLUE, PremiumUi.FEATURED_C},
                {PremiumUi.FEATURE_SKY, PremiumUi.FEATURED_A},
                {PremiumUi.FEATURE_SKY, PremiumUi.FEATURED_B},
                {PremiumUi.FEATURE_SKY, PremiumUi.FEATURED_C},
                {PremiumUi.CHALK, PremiumUi.CHALK_BOARD},
                {PremiumUi.CHALK, PremiumUi.CHALK_BOARD_DEEP},
                {PremiumUi.CHALK_DIM, PremiumUi.CHALK_BOARD},
                {PremiumUi.CHALK_DIM, PremiumUi.CHALK_BOARD_DEEP},
                {PremiumUi.CHALK_FAINT, PremiumUi.CHALK_BOARD},
                {PremiumUi.CHALK_FAINT, PremiumUi.CHALK_BOARD_DEEP},
                {PremiumUi.INSTRUMENT_CHALK, PremiumUi.INSTRUMENT_BOARD},
                {PremiumUi.INSTRUMENT_CHALK_MUTED, PremiumUi.INSTRUMENT_BOARD},
                {PremiumUi.CHALK_UI_DIM, PremiumUi.CHALK_UI_BOARD},
                {PremiumUi.CHALK_UI_DIM, PremiumUi.CHALK_UI_BOARD_DEEP},
                {PremiumUi.TAG_CHALK, PremiumUi.TAG_BOARD},
                {PremiumUi.DISC_INK, PremiumUi.CHALK},
                {PremiumUi.WHITE, PremiumUi.DISC_RED},
                {PremiumUi.WHITE, PremiumUi.DISC_BLUE},
                {PremiumUi.ON_GOLD_DARK, PremiumUi.BUTTON_GOLD_TOP},
                {PremiumUi.ON_GOLD_DARK, PremiumUi.BUTTON_GOLD_FOOT},
                {PremiumUi.TIFO_INK, PremiumUi.TIFO_GOLD}};
        assertEquals(46, pairs.length);
        assertEquals(names.length, pairs.length);
        for (int i = 0; i < pairs.length; i++) {
            double ratio = CraftGate.contrastRatio(pairs[i][0], pairs[i][1]);
            assertTrue(names[i][0] + " on " + names[i][1]
                    + " ratio=" + ratio + " < 4.5 text floor",
                    ratio >= CraftGate.CONTRAST_TEXT_MIN);
        }
        System.out.println("CONTRAST-AUDIT intended-text-cells=46/46 floor=4.5");
    }

    @Test
    public void boardMarksClearNonTextFloorOnEveryBand() {
        String[] markNames = {"TEAM_HOME", "TEAM_OPPONENT",
                "TEAM_NEUTRAL", "TEAM_THIRD", "BALL", "PASS",
                "DEFENCE", "TACTICAL_SPACE", "DISC_RED",
                "DISC_BLUE", "CHALK"};
        int[] marks = {PremiumUi.TEAM_HOME, PremiumUi.TEAM_OPPONENT,
                PremiumUi.TEAM_NEUTRAL, PremiumUi.TEAM_THIRD,
                PremiumUi.BALL, PremiumUi.PASS, PremiumUi.DEFENCE,
                PremiumUi.TACTICAL_SPACE, PremiumUi.DISC_RED,
                PremiumUi.DISC_BLUE, PremiumUi.CHALK};
        String[] bandNames = {"DIAGRAM_BOARD", "PITCH_A",
                "PITCH_B", "PITCH_C"};
        int[] bands = {PremiumUi.DIAGRAM_BOARD, PremiumUi.PITCH_A,
                PremiumUi.PITCH_B, PremiumUi.PITCH_C};
        int cells = 0;
        for (int m = 0; m < marks.length; m++) {
            for (int b = 0; b < bands.length; b++) {
                double ratio = CraftGate.contrastRatio(
                        marks[m], bands[b]);
                assertTrue(markNames[m] + " on " + bandNames[b]
                        + " ratio=" + ratio + " < 3.0 non-text floor",
                        ratio >= CraftGate.CONTRAST_LARGE_MIN);
                cells++;
            }
        }
        assertEquals(44, cells);
        System.out.println("CONTRAST-AUDIT board-mark-cells=" + cells
                + "/44 floor=3.0");
    }

    /* Touch-target matrix (proof lane 2026-12-31 train68): the 48dp
     * floor was asserted in exactly one cell (TOUCH_MIN_DP == 48
     * above) while layout_gate.py counts rendered clickables below
     * 48dp and the token layers each restate the floor. This asserts
     * the floor is one number across CraftGate / AnalysisA11yCheck /
     * PremiumUi / TrequoTokens / TrequoTheme, that every interactive
     * size token clears it (11 cells, incl. the shrunk-dock floors
     * 52/56dp), and that the five dock cells clear it at every
     * phone/tablet width 320-800dp via navSideInsetDp geometry
     * (6 cells; tightest 320dp -> 57.6dp cells). Excluded by name:
     * NAV_GLYPH_DP 24 and DISC_DP 34 are visuals inside larger
     * targets, radii/spacing are not targets. A failure names the
     * token/width: fix the token, never lower the floor. Rendered
     * clickables stay layout_gate.py + frames/device TalkBack. */
    @Test
    public void touchFloorIsOneNumberAcrossTokenLayers() {
        assertEquals(48, CraftGate.TOUCH_MIN_DP);
        assertEquals(48.0,
                com.pitchcraft.coach.hub.AnalysisA11yCheck
                        .MIN_TOUCH_TARGET_DP, 0.001);
        assertTrue(PremiumUi.TOUCH_DP >= CraftGate.TOUCH_MIN_DP);
        assertEquals(PremiumUi.TOUCH_DP, TrequoTokens.TOUCH_MIN_DP);
        assertEquals(PremiumUi.TOUCH_DP,
                TrequoTokens.PRIMARY_MIN_HEIGHT_DP);
        assertEquals(PremiumUi.TOUCH_DP, TrequoTheme.PREMIUM_TOUCH_DP);
        // The hub checker judges the same boundary it declares:
        // 47.9dp is a problem, 48.0dp is not.
        assertEquals(1, com.pitchcraft.coach.hub.AnalysisA11yCheck
                .problems(0x000000, 0xFFFFFF, false, 47.9, 12.0).size());
        assertTrue(com.pitchcraft.coach.hub.AnalysisA11yCheck
                .problems(0x000000, 0xFFFFFF, false, 48.0, 12.0)
                .isEmpty());
    }

    @Test
    public void interactiveSizeTokensClearTouchFloor() {
        String[] names = {"PremiumUi.TOUCH_DP",
                "PremiumUi.NAV_HEIGHT_DP", "TrequoTokens.TOUCH_MIN_DP",
                "TrequoTokens.PRIMARY_MIN_HEIGHT_DP",
                "TrequoTokens.NAV_PILL_DP", "TrequoTokens.K_ORB_DP",
                "TrequoTheme.PREMIUM_TOUCH_DP",
                "TrequoTheme.PREMIUM_NAV_HEIGHT_DP",
                "DockShrink.DOCK_ITEM_MIN_DP",
                "DockShrink.DOCK_ITEM_SHRUNK_MIN_DP",
                "DockShrink.DOCK_BAR_SHRUNK_MIN_DP"};
        int[] sizes = {PremiumUi.TOUCH_DP, PremiumUi.NAV_HEIGHT_DP,
                TrequoTokens.TOUCH_MIN_DP,
                TrequoTokens.PRIMARY_MIN_HEIGHT_DP,
                TrequoTokens.NAV_PILL_DP, TrequoTokens.K_ORB_DP,
                TrequoTheme.PREMIUM_TOUCH_DP,
                TrequoTheme.PREMIUM_NAV_HEIGHT_DP,
                DockShrink.DOCK_ITEM_MIN_DP,
                DockShrink.DOCK_ITEM_SHRUNK_MIN_DP,
                DockShrink.DOCK_BAR_SHRUNK_MIN_DP};
        assertEquals(11, sizes.length);
        assertEquals(names.length, sizes.length);
        for (int i = 0; i < sizes.length; i++) {
            assertTrue(names[i] + "=" + sizes[i] + "dp < 48dp floor",
                    sizes[i] >= CraftGate.TOUCH_MIN_DP);
        }
        System.out.println("TOUCH-AUDIT token-cells=11/11 floor=48dp");
    }

    @Test
    public void dockCellsClearTouchFloorAtEveryWidth() {
        int[] widths = {320, 360, 411, 480, 600, 800};
        int prevPill = 0;
        for (int width : widths) {
            int pill = width - 2 * TrequoTokens.navSideInsetDp(width);
            double cell = (pill - 8) / 5.0;
            assertTrue("width=" + width + "dp pill=" + pill
                    + "dp cell=" + cell + "dp < 48dp floor",
                    cell >= CraftGate.TOUCH_MIN_DP);
            assertTrue("pill shrank at width=" + width,
                    pill >= prevPill);
            prevPill = pill;
        }
        assertEquals(6, widths.length);
        System.out.println("TOUCH-AUDIT dock-width-cells=6/6 floor=48dp");
    }
}
