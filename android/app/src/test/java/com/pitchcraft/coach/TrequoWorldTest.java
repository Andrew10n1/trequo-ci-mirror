package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Colour worlds: every world has readable text on its ground and on its accent; page keys map as documented. */
public class TrequoWorldTest {
    private static double lum(int c) {
        double[] v = {(c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0};
        for (int i = 0; i < 3; i++) v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(int a, int b) {
        double x = lum(a), y = lum(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    @Test
    public void everyWorldIsReadable() {
        for (TrequoWorld w : TrequoWorld.values()) {
            assertTrue(w + " text on ground", contrast(w.fg, w.bg) >= 7.0);
            assertTrue(w + " on-accent text", contrast(w.onAccent, w.accent) >= 4.5);
            assertTrue(w + " accent on ground", contrast(w.accent, w.bg) >= 3.0);
        }
    }

    @Test
    public void noWorldIsLight() {
        // 20/20 one piece: Profile/Settings share the deep-violet ground;
        // no screen may break into a paper world again.
        for (TrequoWorld w : TrequoWorld.values()) assertFalse(w + " light", w.light);
    }

    @Test
    public void pagesMapToTheirWorld() {
        assertEquals(TrequoWorld.HOME, TrequoWorld.forPage("home"));
        assertEquals(TrequoWorld.HOME, TrequoWorld.forPage(null));
        assertEquals(TrequoWorld.LEARN, TrequoWorld.forPage("lesson"));
        assertEquals(TrequoWorld.ANALYSE, TrequoWorld.forPage("study"));
        assertEquals(TrequoWorld.BOARD, TrequoWorld.forPage("board"));
        assertEquals(TrequoWorld.PROFILE, TrequoWorld.forPage("settings"));
        assertEquals(TrequoWorld.COACH, TrequoWorld.forPage("coach"));
        assertEquals(TrequoWorld.DJUGEND, TrequoWorld.forPage("djugend"));
    }

    @Test
    public void reducedMotionIsIgnored() {
        assertFalse(UiUxSpec.REDUCED_MOTION_HONOURED);
        assertTrue(UiUxSpec.GRADIENTS_ALLOWED && UiUxSpec.GLOWS_ALLOWED);
    }
}
