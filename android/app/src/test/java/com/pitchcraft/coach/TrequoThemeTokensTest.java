package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Token convergence: TrequoTheme, TrequoTokens, EditorialUi and AccentPalette alias the single
 * authority in PremiumUi/CraftGate. Re-pinned to the dark-violet theme (15 Dec 2026, owner
 * direction, supersedes the same-day paper theme). Values are read from the aliases, so a
 * future palette move fails here until every alias moves with it — see the repo's test pattern.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrequoThemeTokensTest {

    @Test public void darkVioletSurfaces() {
        assertEquals(0xFF201438, TrequoTheme.BG);
        assertEquals(0xFF281A3E, TrequoTheme.SURFACE);
        assertEquals(0xFF2C1C44, TrequoTheme.SURFACE_RAISED);
        assertEquals(0xFF150A20, TrequoTheme.SURFACE_DEEP);
        assertEquals(0xFF4A2E68, TrequoTheme.BORDER);
        assertEquals(0xFF241536, TrequoTheme.FIELD_FILL);
        assertEquals(0xFF4A2E68, TrequoTheme.FIELD_BORDER);
    }

    @Test public void darkVioletText() {
        assertEquals(0xFFF3EDF8, TrequoTheme.TEXT);
        assertEquals(0xFFD9CDEA, TrequoTheme.TEXT_SECONDARY);
        assertEquals(0xFFA89BC0, TrequoTheme.TEXT_MUTED);
    }

    @Test public void semanticColours() {
        assertEquals(0xFF2FE37A, TrequoTheme.SUCCESS);
        assertEquals(0xFFFFB03D, TrequoTheme.WARNING);
        assertEquals(0xFFFF5470, TrequoTheme.ERROR);
        assertEquals(0xFF7FB8FF, TrequoTheme.INFO);
    }

    @Test public void navAndCalloutFills() {
        assertEquals(0xFF2E1A45, TrequoTheme.NAV_ACTIVE_FILL);
        assertEquals(0xFF241436, TrequoTheme.CALLOUT_FILL);
        assertEquals(0xFF4A2E68, TrequoTheme.CALLOUT_BORDER); // unslop: quiet hairline
    }

    @Test public void pitchIsVioletBoard() {
        assertEquals(0xFF2A1848 /* violet board, owner 2026-12-28: greens killed */, TrequoTheme.PITCH_A);
        assertEquals(0xFF341E5C, TrequoTheme.PITCH_B);
        assertEquals(0xFF201438, TrequoTheme.PITCH_C);
        assertEquals(0xFF201438, TrequoTheme.PITCH_SURROUND);
        assertEquals(0xBEF3EDF8, TrequoTheme.PITCH_LINE);
        assertEquals(0xFFE3C078, TrequoTheme.PITCH_SPOT);
        assertEquals(0x96F8FCFF, TrequoTheme.PITCH_GOAL);
    }

    @Test public void pitchTypeIsLightOnDark() {
        assertEquals(0xFFF3EDF8, TrequoTheme.PITCH_TEXT);
        assertEquals(0xFFE3C078, TrequoTheme.PITCH_MARK);
    }

    @Test public void tacticalColoursUnchanged() {
        assertEquals(0xFFE3C078, TrequoTheme.TEAM_HOME); // DESIGN-GATE gold-on-violet, no lime
        assertEquals(0xFFFF647A, TrequoTheme.TEAM_OPPONENT);
        assertEquals(0xFFFFC83D, TrequoTheme.TEAM_NEUTRAL);
        assertEquals(0xFFB388FF, TrequoTheme.TEAM_THIRD);
        assertEquals(0xFFF8FCFF, TrequoTheme.BALL);
        assertEquals(0xFF6BDDFF, TrequoTheme.PASS);
        assertEquals(0xFFE3C078, TrequoTheme.RUN);
    }

    @Test public void violetIsTheDefaultPalette() {
        // The id "royal_gold" is kept for preference compatibility; the rendered default is violet.
        assertEquals("royal_gold", AccentPalette.DEFAULT_ID);
        assertEquals("royal_gold", AccentPalette.ALL[0].id);
        assertEquals("Royal Violet", AccentPalette.ALL[0].name);
        assertEquals(0xFFB896FF, AccentPalette.ALL[0].accent);
        assertEquals(0xFF150A20, AccentPalette.ALL[0].onAccent);
        assertEquals(0xFFB896FF, AccentPalette.byId(AccentPalette.DEFAULT_ID).accent);
    }

    @Test public void otherPalettesKeptWithTheirValues() {
        assertEquals(8, AccentPalette.ALL.length);
        assertEquals(0xFFD4F74A, AccentPalette.byId("acid_lime").accent);
        assertEquals(0xFF150A20, AccentPalette.byId("acid_lime").onAccent);
        assertEquals(0xFF2FE37A, AccentPalette.byId("pitch_green").accent);
        assertEquals(0xFF5CC8FF, AccentPalette.byId("ice_blue").accent);
        assertEquals(0xFFF2C14E, AccentPalette.byId("amber").accent);
        assertEquals(0xFFB896FF, AccentPalette.byId("violet").accent);
        assertEquals(0xFF2DD4C8, AccentPalette.byId("teal").accent);
        assertEquals(0xFFF783B8, AccentPalette.byId("rose").accent);
    }

    @Test public void byIdFallsBackToTheDefault() {
        assertEquals(AccentPalette.ALL[0], AccentPalette.byId("not_a_palette"));
        assertEquals(AccentPalette.ALL[0], AccentPalette.byId(null));
    }

    @Test public void accentDimIsVioletAtEighteenPercentOverViolet() {
        assertEquals(AccentPalette.blend(TrequoTheme.BG, 0xFFB896FF, 0.18f),
                AccentPalette.byId("royal_gold").dim(TrequoTheme.BG));
    }

    @Test public void blendEndpoints() {
        assertEquals(0xFF201438, AccentPalette.blend(0xFF201438, 0xFFB896FF, 0f));
        assertEquals(0xFFB896FF, AccentPalette.blend(0xFF201438, 0xFFB896FF, 1f));
        assertEquals(0xFF201438, AccentPalette.blend(0xFF201438, 0xFF201438, 0.5f));
    }

    @Test public void violetOnVioletContrast() {
        assertTrue(AccentPalette.contrast(0xFFB896FF, TrequoTheme.BG) >= 4.5);
        assertTrue(AccentPalette.contrast(0xFF150A20, 0xFFB896FF) >= 4.5);
    }

    @Test public void textContrastOnVioletPage() {
        assertTrue(AccentPalette.contrast(TrequoTheme.TEXT, TrequoTheme.BG) >= 7.0);
        assertTrue(AccentPalette.contrast(TrequoTheme.TEXT_SECONDARY, TrequoTheme.BG) >= 7.0);
        assertTrue(AccentPalette.contrast(TrequoTheme.TEXT_MUTED, TrequoTheme.BG) >= 4.5);
        assertTrue(AccentPalette.contrast(TrequoTheme.TEXT_MUTED, TrequoTheme.SURFACE) >= 4.5);
        assertTrue(AccentPalette.contrast(TrequoTheme.TEXT_MUTED, TrequoTheme.SURFACE_RAISED) >= 4.5);
        assertTrue(AccentPalette.contrast(TrequoTheme.PITCH_TEXT, TrequoTheme.PITCH_A) >= 4.5);
        assertTrue(AccentPalette.contrast(TrequoTheme.PITCH_MARK, TrequoTheme.PITCH_A) >= 3.0);
        assertTrue(AccentPalette.contrast(PremiumUi.INK_ON_GOLD, PremiumUi.GOLD) >= 3.0);
    }

    @Test public void accentThemeResourceMapping() {
        assertEquals(R.style.AppTheme, TrequoTheme.accentThemeResource("royal_gold"));
        assertEquals(R.style.AppTheme_AcidLime, TrequoTheme.accentThemeResource("acid_lime"));
        assertEquals(R.style.AppTheme_PitchGreen, TrequoTheme.accentThemeResource("pitch_green"));
        assertEquals(R.style.AppTheme_IceBlue, TrequoTheme.accentThemeResource("ice_blue"));
        assertEquals(R.style.AppTheme_Amber, TrequoTheme.accentThemeResource("amber"));
        assertEquals(R.style.AppTheme_Violet, TrequoTheme.accentThemeResource("violet"));
        assertEquals(R.style.AppTheme_Teal, TrequoTheme.accentThemeResource("teal"));
        assertEquals(R.style.AppTheme_Rose, TrequoTheme.accentThemeResource("rose"));
        assertEquals(R.style.AppTheme, TrequoTheme.accentThemeResource("not_a_palette"));
    }

    @Test public void magazineTokensFollowDarkViolet() {
        assertEquals(TrequoTheme.BG, TrequoTokens.INK);
        assertEquals(0xFFF3EDF8, TrequoTokens.CREAM);
        assertEquals(0xFFA89BC0, TrequoTokens.CREAM_MUTED);
        assertEquals(0xFFB896FF, TrequoTokens.GOLD);
        assertEquals(0xCC2C1C44, TrequoTokens.GLASS);
        assertEquals(0x33F3EDF8, TrequoTokens.GLASS_BORDER);
        assertEquals(0xF2201438, TrequoTokens.HERO_SCRIM_STRONG);
        assertEquals(0x66201438, TrequoTokens.HERO_SCRIM_SOFT);
        assertEquals(TrequoTheme.BG, TrequoTokens.BG);
        assertEquals(TrequoTheme.TEXT, TrequoTokens.TEXT);
        assertEquals(TrequoTheme.TEXT_SECONDARY, TrequoTokens.TEXT_SECONDARY);
        assertEquals(TrequoTheme.TEXT_MUTED, TrequoTokens.TEXT_MUTED);
        assertEquals(TrequoTheme.INFO, TrequoTokens.INFO);
    }

    @Test public void editorialUiFollowsDarkViolet() {
        assertEquals(0xFF201438, EditorialUi.INK);
        assertEquals(0xFFF3EDF8, EditorialUi.CREAM);
        assertEquals(0xFFA89BC0, EditorialUi.CREAM_MUTED);
        assertEquals(0xFFB896FF, EditorialUi.GOLD);
        assertEquals(0xCC2C1C44, EditorialUi.GLASS);
        assertEquals(0x33F3EDF8, EditorialUi.GLASS_BORDER);
    }
}
