package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Refactor slice 2 wave 1 (13 Dec 2026): PremiumUi/CraftGate are the single
 * token authority; TrequoTheme/EditorialUi/TrequoTokens alias them at exact
 * pre-refactor values. These assertions pin the values so a later wave that
 * moves a colour or a type role fails here first, deliberately.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TokenConvergenceTest {

    @Test
    public void finishPaletteAliasesCraftGate() {
        assertEquals(CraftGate.GOLD, PremiumUi.GOLD);
        assertEquals(CraftGate.GROUND, PremiumUi.GROUND);
        assertEquals(CraftGate.CREAM, PremiumUi.CREAM);
        assertEquals(CraftGate.MUTED, PremiumUi.MUTED);
        assertEquals(CraftGate.INK_ON_GOLD, PremiumUi.INK_ON_GOLD);
        assertEquals(CraftGate.PITCH, PremiumUi.PITCH_A);
        assertEquals(CraftGate.PAGE_PAD_DP, PremiumUi.PAGE_PAD_DP);
        assertEquals(CraftGate.RADIUS_DP, PremiumUi.RADIUS_DP);
        assertEquals(CraftGate.RADIUS_SMALL_DP, PremiumUi.RADIUS_SMALL_DP);
        assertEquals(CraftGate.RADIUS_PILL_DP, PremiumUi.RADIUS_PILL_DP);
    }

    @Test
    public void legacyKitsAliasPremiumUiAtExactValues() {
        assertEquals(0xFF201438, TrequoTheme.BG);
        assertEquals(0xFF281A3E, TrequoTheme.SURFACE);
        assertEquals(0xFF2C1C44, TrequoTheme.SURFACE_RAISED);
        assertEquals(0xFF4A2E68, TrequoTheme.BORDER);
        assertEquals(0xFFF3EDF8, TrequoTheme.TEXT);
        // Muted moved #9C8BB5 -> #A89BC0 in the 22 Dec 2026 UI/UX pass
        // (docs/ui-rules.md section 13: muted text AA on surface in every
        // world). Chain: TrequoTheme.TEXT_MUTED = PremiumUi.TEXT_MUTED =
        // PremiumUi.MUTED = CraftGate.MUTED = 0xFFA89BC0.
        assertEquals(0xFFA89BC0, TrequoTheme.TEXT_MUTED);
        assertEquals(PremiumUi.GOLD, TrequoTheme.PREMIUM_GOLD);
        assertEquals(PremiumUi.DISPLAY_SP, TrequoTheme.PREMIUM_DISPLAY_SP, 0f);
        assertEquals(PremiumUi.GROUND, EditorialUi.INK);
        assertEquals(PremiumUi.CREAM, EditorialUi.CREAM);
        assertEquals(PremiumUi.GLASS, EditorialUi.GLASS);
        assertEquals(PremiumUi.RADIUS_DP, EditorialUi.RADIUS_CARD);
        assertEquals(PremiumUi.GROUND, TrequoTokens.INK);
        assertEquals(PremiumUi.INSTRUMENT_BOARD, TrequoTokens.INSTRUMENT_BOARD);
        assertEquals(PremiumUi.RADIUS_PILL_DP, TrequoTokens.CORNER_PILL_DP);
        assertEquals(PremiumUi.HERO_TALL_DP, TrequoTokens.FEATURE_HERO_DP);
    }

    @Test
    public void diagramPaletteDeclaredOnceAtExactValues() {
        assertEquals(0xFF22103D, PremiumUi.DIAGRAM_BOARD);
        assertEquals(0xFF2A1848 /* violet board, owner 2026-12-28: greens killed */, PremiumUi.PITCH_A);
        assertEquals(0xFF201438, PremiumUi.PITCH_SURROUND);
        assertEquals(0xFF2A1848, PremiumUi.CHALK_BOARD);
        assertEquals(0xFFF2EFE3, PremiumUi.CHALK);
        assertEquals(0xFFD34247, PremiumUi.DISC_RED); // train67 proof: white disc label >=4.5:1, disc vs board >=3:1
        assertEquals(PremiumUi.TEAM_HOME, PremiumUi.RUN);
        assertEquals(PremiumUi.SUCCESS, PremiumUi.ZONE);
        assertEquals(PremiumUi.DIAGRAM_BOARD, TrequoTheme.DIAGRAM_BOARD);
        assertEquals(PremiumUi.CHALK_BOARD, ChalkInstrumentKit.BOARD);
        assertEquals(PremiumUi.INSTRUMENT_CHALK, ChalkDiagram.CHALK);
        assertEquals(PremiumUi.GOLD, TifoDiagram.HIGHLIGHT);
    }

    @Test
    public void alphaVariantsTokenisedAtExactValues() {
        assertEquals(0x00000000, PremiumUi.TRANSPARENT);
        assertEquals(0x00FFFFFF, PremiumUi.RGB_MASK);
        assertEquals(0x66000000, PremiumUi.SHADOW_40);
        assertEquals(0xCC2C1C44, PremiumUi.GLASS);
        assertEquals(0xF2201438, PremiumUi.HERO_SCRIM_STRONG);
        assertEquals(0x66201438, PremiumUi.HERO_SCRIM_SOFT);
    }

    @Test
    public void typeRoleScaleIsTheProgrammeScale() {
        assertEquals(44f, CraftGate.TYPE_DISPLAY_SP, 0f);
        assertEquals(32f, CraftGate.TYPE_HEADLINE_SP, 0f);
        assertEquals(22f, CraftGate.TYPE_TITLE_SP, 0f);
        assertEquals(16f, CraftGate.TYPE_BODY_SP, 0f);
        assertEquals(13f, CraftGate.TYPE_CAPTION_SP, 0f);
        assertEquals(12f, CraftGate.TYPE_LABEL_SP, 0f);
        assertEquals(CraftGate.TYPE_BODY_SP, PremiumUi.TYPE_BODY_SP, 0f);
        assertTrue(CraftGate.TYPE_CAPTION_SP >= CraftGate.TYPE_FLOOR_SP);
        // Legacy sizes unchanged until wave 2 migrates callers.
        assertEquals(14f, TrequoTheme.TEXT_BODY, 0f);
        assertEquals(44f, PremiumUi.DISPLAY_SP, 0f);
    }

    @Test
    public void accentPalettesKeepExactValues() {
        assertEquals(PremiumUi.GOLD, AccentPalette.ALL[0].accent);
        assertEquals(PremiumUi.INK_ON_GOLD, AccentPalette.ALL[0].onAccent);
        assertEquals(0xFFD4F74A, AccentPalette.byId("acid_lime").accent);
        assertEquals(0xFFF783B8, AccentPalette.byId("rose").accent);
    }

    @Test
    public void contrastPairsStillPassAfterAliasing() {
        for (int[] pair : CraftGate.TEXT_PAIRS) {
            assertTrue(CraftGate.meetsTextContrast(pair[0], pair[1]));
        }
        assertTrue(CraftGate.meetsTextContrast(PremiumUi.CREAM, PremiumUi.GROUND));
        assertTrue(CraftGate.meetsTextContrast(PremiumUi.INK_ON_GOLD, PremiumUi.GOLD));
    }
}
