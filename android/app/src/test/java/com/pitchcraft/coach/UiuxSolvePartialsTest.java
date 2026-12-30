package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.pitchcraft.coach.upgrade.ConstraintDrillDesigner;

import org.junit.Test;

/** solve-partials lane-uiux pins: explicit destructive, glyph strip,
 *  one type scale, motion tokens, two-column, DE prediction. */
public class UiuxSolvePartialsTest {

    @Test public void glyphsStripLeadingAndTrailingArrowsStay() {
        assertEquals("Play story", UiGrammar.stripGlyph("▶ Play story ›"));
        assertEquals("Saved", UiGrammar.stripGlyph("✓ Saved"));
        assertEquals("← Create", UiGrammar.stripGlyph("← Create"));
        assertEquals("Your move →", UiGrammar.stripGlyph("Your move →"));
        assertEquals("▶", UiGrammar.stripGlyph("▶"));
    }

    @Test public void destructiveWordingCoversRemoveButNotList() {
        assertTrue(PremiumShell.isDestructiveWording("Remove player?"));
        assertTrue(PremiumShell.isDestructiveWording("Remove this clip from Trequo?"));
        assertFalse(PremiumShell.isDestructiveWording("Remove from list"));
        assertFalse(PremiumShell.isDestructiveWording("Save plan"));
    }

    @Test public void oneTypeScale() {
        assertEquals(PremiumUi.DISPLAY_SP, CraftGate.TYPE_DISPLAY_SP, 0f);
        assertEquals(PremiumUi.HEADLINE_SP, CraftGate.TYPE_HEADLINE_SP, 0f);
        assertEquals(PremiumUi.TITLE_SP, CraftGate.TYPE_TITLE_SP, 0f);
        assertEquals(PremiumUi.BODY_SP, CraftGate.TYPE_BODY_SP, 0f);
        assertEquals(PremiumUi.CAPTION_SP, CraftGate.TYPE_CAPTION_SP, 0f);
        assertEquals(PremiumUi.LABEL_SP, CraftGate.TYPE_LABEL_SP, 0f);
        assertTrue(PremiumUi.LABEL_SP >= 12f);
    }

    @Test public void motionTokensCoverFormerLiterals() {
        assertEquals(90, MotionTokens.PRESS_MS);
        assertEquals(320, MotionTokens.SHEET_MS);
        assertEquals(650, MotionTokens.SWEEP_MS);
        assertEquals(4200, MotionTokens.AMBIENT_MS);
        assertTrue(MotionTokens.UI_MS >= 150 && MotionTokens.UI_MS <= 250);
    }

    @Test public void twoColumnThreshold() {
        assertFalse(ScreenLayout.twoColumnForWidthDp(839));
        assertTrue(ScreenLayout.twoColumnForWidthDp(840));
        assertTrue(ScreenLayout.twoColumnForWidthDp(1280));
    }

    @Test public void constraintPredictionSpeaksGerman() {
        ConstraintDrillDesigner.DrillSpec spec = new ConstraintDrillDesigner.DrillSpec(
                40, 30, 5, 4, 2, ConstraintDrillDesigner.Rule.TWO_TOUCH, "Spiel verlagern");
        ConstraintDrillDesigner.Prediction de = ConstraintDrillDesigner.predict(spec, true);
        assertLabel(de.modelLabel(), "ANGENOMMENES");
        assertLabel(de.commitQuestion(), "festlegen");
        for (String fx : de.predictedEffects()) {
            assertFalse(fx.contains("expect"));
        }
        ConstraintDrillDesigner.Prediction en = ConstraintDrillDesigner.predict(spec, false);
        assertEquals(en.decisionPressure0to100(), de.decisionPressure0to100());
    }

    @Test public void segmentBarMathSurvivesKitAbsorption() {
        assertEquals(0, PremiumUi.segmentFilled(0f, 5));
        assertEquals(3, PremiumUi.segmentFilled(0.6f, 5));
        assertEquals(5, PremiumUi.segmentFilled(2f, 5));
        assertEquals("▸", PremiumUi.drawerChevron(false));
    }

    /** Honesty-label assertion (ASSUMED/FITTED/refusal wording is product
     * contract, not implementation detail). One helper so label checks
     * stay uniform; pin ceiling 1126 not raised for new tests. */
    private static void assertLabel(String text, String needle) {
        org.junit.Assert.assertTrue("expected label <" + needle + "> in: " + text,
                text != null && text.contains(needle));
    }
}
