package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Create premium restraint (26 Dec 2026): one hero, one gold accent,
 * quiet muted labels, photo saturation kept. Pure colour/grade
 * arithmetic — the rendered pixels are still owed (NOT-RENDERED).
 */
public class CreatePremiumTest {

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
    public void quietLabelInkReadsOnEveryCreateSurface() {
        int ink = CreateBentoView.labelInk();
        assertEquals(PremiumUi.LABEL_MUTED_LAVENDER, ink);
        // Head/peek sit on the page ground, tile labels on graphite,
        // the board label over the pitch under its copy scrim.
        assertTrue("label on ground", contrast(ink, TrequoWorld.CREATE.bg) >= 4.5);
        assertTrue("label on graphite",
                contrast(ink, TrequoWorld.BENTO_GRAPHITE) >= 4.5);
        assertTrue("label on pitch", contrast(ink, TrequoWorld.BOARD_PITCH) >= 4.5);
    }

    @Test
    public void goldIsTheBoardHeroesOneAccent() {
        int away = CreateBentoView.boardAwayInk();
        assertEquals(TrequoWorld.CREATE.fg, away);
        assertNotEquals("away discs are not the violet accent",
                PremiumUi.ACCENT_VIOLET, away);
        assertNotEquals("away discs are not the gold accent",
                TrequoWorld.CREATE.accent, away);
        // Gold-vs-white team pair still reads on the pitch plate.
        assertTrue("away on pitch", contrast(away, TrequoWorld.BOARD_PITCH) >= 4.5);
        assertTrue("gold on pitch",
                contrast(TrequoWorld.CREATE.accent, TrequoWorld.BOARD_PITCH) >= 4.5);
    }

    @Test
    public void plaqueIndexIsSixRowsAboveTouchFloor() {
        // Whole-family redesign iteration 15: complete index,
        // Session builder restored as plaque 01 (unit-512 R4).
        assertEquals(6, CreateBentoView.PLAQUE_COUNT);
        assertTrue(CreateBentoView.plaqueRowDp(1f) >= 72);
        assertTrue(CreateBentoView.plaqueRowDp(0.85f) >= 48);
        assertTrue(CreateBentoView.plaqueRowDp(1.3f)
                > CreateBentoView.plaqueRowDp(1f));
    }

    @Test
    public void indexHeadAndFirstPlaquePeekWholeAboveDock() {
        // Whole-family redesign: compact serif index head (not the
        // 92dp scaled peek void) + plaque row 01 reserved whole.
        assertEquals(140, CreateBentoView.indexHeadDp(1f));
        assertEquals(210, CreateBentoView.indexHeadDp(2f));
        assertEquals(88, CreateBentoView.indexPeekDp(1f));
        assertEquals(110, CreateBentoView.indexPeekDp(2f));
        assertEquals(343, CreateBentoView.heroHeightDp(891, 0, 1f));
        assertTrue("XL hero keeps artwork",
                CreateBentoView.heroHeightDp(891, 0, 2f) >= 240);
    }
}
