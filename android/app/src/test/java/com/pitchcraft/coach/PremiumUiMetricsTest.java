package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.graphics.Color;
import android.util.DisplayMetrics;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Canonical metric/alpha helpers (refactor slice 7, 13 Dec 2026). Pins the
 * exact semantics of the private copies they replace: dp rounds half up
 * via Math.round, dpFloat/spFloat do not round, withAlpha clamps to [0,1].
 * Robolectric runner + sdk 34 per AGENTS.md Android-test traps.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PremiumUiMetricsTest {

    private Context contextWithDensity(float density, float scaledDensity) {
        Context c = RuntimeEnvironment.getApplication();
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        dm.density = density;
        dm.scaledDensity = scaledDensity;
        return c;
    }

    @Test
    public void dpRoundsLikeThePrivateCopies() {
        Context c = contextWithDensity(2.625f, 2.625f);
        assertEquals(42, PremiumUi.dp(c, 16));
        assertEquals(3, PremiumUi.dp(c, 1));
        assertEquals(0, PremiumUi.dp(c, 0));
        // Math.round semantics for negatives: -2.625 rounds to -3, unlike
        // the truncating SessionDesignActivity copy this must not absorb.
        assertEquals(-3, PremiumUi.dp(c, -1));
    }

    @Test
    public void dpFloatInputAndTruncatingKeepTheirCopiesSemantics() {
        Context c = contextWithDensity(2.625f, 2.625f);
        // int dp(float) copies: Math.round on the float product.
        assertEquals(11, PremiumUi.dp(c, 4f));
        assertEquals(3, PremiumUi.dp(c, 1f));
        assertEquals(-3, PremiumUi.dp(c, -1f));
        // SessionDesignActivity copy: (int) (v * density + 0.5f) truncates
        // toward zero, so negatives differ from dp by design (C-14).
        assertEquals(11, PremiumUi.dpTruncating(c, 4));
        assertEquals(-2, PremiumUi.dpTruncating(c, -1));
        assertEquals(0, PremiumUi.dpTruncating(c, 0));
    }

    @Test
    public void dpFloatAndSpFloatDoNotRound() {
        Context c = contextWithDensity(2.625f, 3.5f);
        assertEquals(3.9375f, PremiumUi.dpFloat(c, 1.5f), 0.0001f);
        assertEquals(5.25f, PremiumUi.spFloat(c, 1.5f), 0.0001f);
    }

    @Test
    public void withAlphaClampsAndPreservesRgb() {
        int color = 0xFFE3C078;
        assertEquals(0x00E3C078, PremiumUi.withAlpha(color, 0f));
        assertEquals(0xFFE3C078, PremiumUi.withAlpha(color, 1f));
        assertEquals(0x80E3C078, PremiumUi.withAlpha(color, 0.5f));
        assertEquals(0xFFE3C078, PremiumUi.withAlpha(color, 1.5f));
        assertEquals(0x00E3C078, PremiumUi.withAlpha(color, -0.5f));
        assertEquals(Color.red(color), Color.red(PremiumUi.withAlpha(color, 0.25f)));
    }
}
