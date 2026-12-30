package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Coach K premium restraint (26 Dec 2026): below the hero, labels are
 * quiet sentence case in muted lavender and gold is the one accent.
 * Pure colour arithmetic — rendered pixels still owed (NOT-RENDERED).
 * Mirrors CreatePremiumTest.
 */
public class CoachKPremiumTest {

    private static double lum(int c) {
        double[] v = {(c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0};
        for (int i = 0; i < 3; i++) {
            v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(int a, int b) {
        double x = lum(a), y = lum(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    @Test
    public void quietLabelInkReadsOnEveryCoachSurface() {
        int ink = CoachKScreen.labelInk();
        assertEquals(PremiumUi.LABEL_MUTED_LAVENDER, ink);
        // Figure label on the Coach ground; viva/thread/memory labels
        // on editorial cards (raised-to-deep gradient).
        assertTrue("label on ground", contrast(ink, TrequoWorld.COACH.bg) >= 4.5);
        assertTrue("label on surface", contrast(ink, PremiumUi.SURFACE) >= 4.5);
        assertTrue("label on raised", contrast(ink, PremiumUi.RAISED) >= 4.5);
        assertTrue("label on deep", contrast(ink, PremiumUi.DEEP) >= 4.5);
    }

    @Test
    public void heroDensityIsOneHugeQuestionAiryRows() {
        // Owner 2026-12-27 density redesign pins.
        assertTrue("question huge", MockCoach.QUESTION_SP >= 34);
        assertTrue("option rows airy + touch floor",
                MockCoach.OPTION_MIN_DP >= 60);
        assertTrue("option label readable", MockCoach.OPTION_LABEL_SP >= 16);
    }

    @Test
    public void goldIsTheOneAccentNotViolet() {
        int accent = CoachKScreen.accentInk();
        assertEquals(0xFFE3C078, accent);
        assertEquals(TrequoWorld.COACH.accent, accent);
        // PremiumUi.GOLD is violet #B896FF despite the name: it must
        // not return as a second label accent on this screen.
        assertNotEquals(PremiumUi.GOLD, accent);
        assertNotEquals(PremiumUi.ACCENT_VIOLET, accent);
        assertNotEquals("labels are not the accent", accent, CoachKScreen.labelInk());
        assertTrue("gold on ground", contrast(accent, TrequoWorld.COACH.bg) >= 4.5);
    }
}
