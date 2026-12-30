package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Color;
import android.graphics.Paint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Graphics lane 2026-12-25: render-quality helpers + critique fixes 12-14 targets. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PaintQualityTest {
    @Test public void qualityFlagsCarryAaDitherSubpixel() {
        Paint p = PaintQuality.fillPaint();
        assertTrue(p.isAntiAlias());
        assertTrue(p.isDither());
        assertTrue(p.isSubpixelText());
        assertEquals(Paint.Cap.ROUND, p.getStrokeCap());
        assertEquals(Paint.Join.ROUND, p.getStrokeJoin());
    }

    @Test public void hairlineIsHalfDpSnappedNeverBelowOnePx() {
        assertEquals(1f, PaintQuality.hairlinePx(1f), 0f);
        assertEquals(2f, PaintQuality.hairlinePx(3f), 0f);
        assertEquals(2f, PaintQuality.hairlinePx(4f), 0f);
    }

    @Test public void lerpAndAlphaClamp() {
        assertEquals(PaintQuality.GROUND, PaintQuality.lerpColor(PaintQuality.GROUND, PaintQuality.CREAM, 0f));
        assertEquals(PaintQuality.CREAM, PaintQuality.lerpColor(PaintQuality.GROUND, PaintQuality.CREAM, 2f));
        assertEquals(36, Color.alpha(PremiumUi.withAlpha(PaintQuality.VIOLET, 36 / 255f)));
        assertEquals(255, Color.alpha(PremiumUi.withAlpha(PaintQuality.VIOLET, 999 / 255f)));
    }

    @Test public void meshRampIsFiveStopsLitToSettled() {
        int[] stops = PaintQuality.meshStops(PaintQuality.GROUND, PaintQuality.VIOLET);
        assertEquals(5, stops.length);
        assertEquals(PaintQuality.GROUND, stops[2]);
        assertTrue(Color.red(stops[0]) > Color.red(stops[4]));
    }

    @Test public void glassAndRingTargetsMatchCritique() {
        // Fix 12: fill 10-18%, hairline 30%, hero radius 24-32dp.
        assertTrue(PaintQuality.GLASS_FILL_ALPHA >= 26 && PaintQuality.GLASS_FILL_ALPHA <= 46);
        assertEquals(76, PaintQuality.GLASS_HAIRLINE_ALPHA);
        assertTrue(PaintQuality.GLASS_RADIUS_DP >= 24f && PaintQuality.GLASS_RADIUS_DP <= 32f);
        // Fix 13: 36 dots.
        assertEquals(36, PaintQuality.DOTTED_RING_DOTS);
        // Fix 14: duotone filter exists for photo paints.
        assertTrue(PaintQuality.duotoneFilter() != null);
    }

    @Test public void duotoneMapsLuminanceOntoVioletGoldRamp() {
        // Shadow is the deep violet ground token, highlight gold
        // warmed toward cream: no lime/mint endpoint anywhere.
        assertEquals(PaintQuality.GROUND, PaintQuality.duotoneShadow());
        assertEquals(PaintQuality.lerpColor(PaintQuality.GOLD_WARM,
                PaintQuality.CREAM, PaintQuality.DUOTONE_HIGHLIGHT_MIX),
                PaintQuality.duotoneHighlight());
        assertEquals(0.45f, PaintQuality.DUOTONE_HIGHLIGHT_MIX, 0f);
        float[] m = PaintQuality.duotoneMatrix(
                PaintQuality.duotoneShadow(), PaintQuality.duotoneHighlight());
        assertEquals(20, m.length);
        // Each channel row is Rec.601 luminance scaled by the ramp
        // delta: weights sum to delta/255, offset is the shadow, so
        // source hue contributes nothing beyond luminance.
        int shadow = PaintQuality.duotoneShadow();
        int highlight = PaintQuality.duotoneHighlight();
        assertEquals((Color.red(highlight) - Color.red(shadow)) / 255f,
                m[0] + m[1] + m[2], 0.001f);
        assertEquals((Color.green(highlight) - Color.green(shadow)) / 255f,
                m[5] + m[6] + m[7], 0.001f);
        assertEquals((Color.blue(highlight) - Color.blue(shadow)) / 255f,
                m[10] + m[11] + m[12], 0.001f);
        assertEquals(Color.red(shadow), m[4], 0f);
        assertEquals(Color.green(shadow), m[9], 0f);
        assertEquals(Color.blue(shadow), m[14], 0f);
        assertEquals(1f, m[18], 0f);
        // Shared cached instance: cover-strip draws allocate nothing.
        assertTrue(PaintQuality.duotoneFilter() == PaintQuality.duotoneFilter());
    }
}
