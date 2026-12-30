package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * Analytical visual (spec 18 C): horizontal bars from a zero baseline, value printed on every bar, honest empty state.
 * Bar length is value / max, never a stretched or truncated axis. Built from TrequoTheme tokens. Instinct, 2026-11-26.
 * Implemented, not verified: not compiled, not drawn on a screen, and not yet used by any screen.
 */
final class BarChartView extends View {
    private final Paint paint = PaintQuality.fillPaint();
    private android.graphics.Shader barShader;
    private int barShaderWidth;
    private String[] labels = new String[0];
    private float[] values = new float[0];
    private String emptyText = "No data yet";
    private float maxOverride = -1f;

    BarChartView(Context context) {
        super(context);
    }

    /** max less than or equal to 0 means use the largest value. Values below 0 are clamped to 0 and shown as such. */
    void setData(String[] labels, float[] values, float max, String emptyText) {
        int n = Math.min(labels == null ? 0 : labels.length, values == null ? 0 : values.length);
        this.labels = new String[n];
        this.values = new float[n];
        for (int i = 0; i < n; i++) {
            this.labels[i] = labels[i];
            this.values[i] = values[i];
        }
        this.maxOverride = max;
        if (emptyText != null) this.emptyText = emptyText;
        setContentDescription(describe());
        requestLayout();
        invalidate();
    }

    /** Fractions in [0,1] for each bar. Pure, so it can be unit tested. */
    static float[] fractions(float[] values, float max) {
        float top = max;
        if (top <= 0f) for (float v : values) top = Math.max(top, v);
        float[] out = new float[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = top <= 0f ? 0f : Math.max(0f, Math.min(1f, values[i] / top));
        }
        return out;
    }

    private String describe() {
        if (values.length == 0) return emptyText;
        StringBuilder sb = new StringBuilder("Bar chart. ");
        for (int i = 0; i < values.length; i++) sb.append(labels[i]).append(" ").append(format(values[i])).append(". ");
        return sb.toString();
    }

    private static String format(float v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    /** Text scale: the system font scale, never below 1. Rows, text and the value column grow together. */
    static float scaleOf(Context c) {
        return Math.max(1f, c.getResources().getConfiguration().fontScale);
    }

    /** View height in px for n rows. The caller uses the same formula so the two never disagree. */
    static int heightPx(Context c, int n) {
        float d = c.getResources().getDisplayMetrics().density;
        return Math.round((Math.max(1, n) * 30 * scaleOf(c) + 8) * d);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        float d = getResources().getDisplayMetrics().density;
        int h = heightPx(getContext(), values.length);
        setMeasuredDimension(resolveSize(Math.round(200 * d), widthSpec), resolveSize(h, heightSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float d0 = getResources().getDisplayMetrics().density;
        float d = d0 * scaleOf(getContext());
        paint.setStyle(Paint.Style.FILL);
        if (values.length == 0) {
            paint.setColor(TrequoTheme.TEXT_MUTED);
            paint.setTextSize(TrequoTheme.TEXT_BODY * d0 * scaleOf(getContext()));
            canvas.drawText(emptyText, 4 * d0, getHeight() / 2f, paint);
            return;
        }
        float[] frac = fractions(values, maxOverride);
        float labelW = getWidth() * 0.34f;
        float barLeft = labelW + 6 * d0;
        float barW = getWidth() - barLeft - 40 * d;
        for (int i = 0; i < values.length; i++) {
            float top = 4 * d0 + i * 30 * d;
            paint.setColor(TrequoTheme.TEXT_SECONDARY);
            paint.setTextSize(TrequoTheme.TEXT_CAPTION * d);
            canvas.drawText(clip(labels[i], paint, labelW), 0, top + 17 * d, paint);
            paint.setShader(null);
            paint.setColor(TrequoTheme.SURFACE_RAISED);
            canvas.drawRoundRect(barLeft, top + 5 * d, barLeft + barW, top + 21 * d, 8 * d, 8 * d, paint);
            // Track hairline: the empty track still catches light.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PaintQuality.hairlinePx(d0));
            paint.setColor(PremiumUi.GLASS_BORDER);
            canvas.drawRoundRect(barLeft, top + 5 * d, barLeft + barW, top + 21 * d, 8 * d, 8 * d, paint);
            paint.setStyle(Paint.Style.FILL);
            if (frac[i] > 0f) {
                // Multi-stop violet-to-gold ramp along the bar (cached by
                // width); a flat accent fill read as a progress widget.
                if (barShader == null || barShaderWidth != getWidth()) {
                    barShaderWidth = getWidth();
                    int accent = TrequoTheme.accent();
                    barShader = new android.graphics.LinearGradient(barLeft, 0, barLeft + barW, 0,
                            new int[]{PaintQuality.lerpColor(accent, PremiumUi.GROUND, 0.25f),
                                    accent, PaintQuality.lerpColor(accent, PremiumUi.CREAM, 0.35f)},
                            new float[]{0f, 0.62f, 1f},
                            android.graphics.Shader.TileMode.CLAMP);
                }
                paint.setShader(barShader);
                canvas.drawRoundRect(barLeft, top + 5 * d, barLeft + barW * frac[i], top + 21 * d, 8 * d, 8 * d, paint);
                paint.setShader(null);
                PaintQuality.drawGlowCircle(canvas, barLeft + barW * frac[i], top + 13 * d,
                        3.5f * d, paint, TrequoTheme.accent(), d0);
                paint.setColor(PremiumUi.CREAM);
                canvas.drawCircle(barLeft + barW * frac[i], top + 13 * d, 2.2f * d, paint);
            }
            paint.setColor(TrequoTheme.TEXT);
            canvas.drawText(format(values[i]), barLeft + barW + 6 * d, top + 17 * d, paint);
        }
    }

    private static String clip(String s, Paint p, float width) {
        if (p.measureText(s) <= width) return s;
        int n = s.length();
        while (n > 1 && p.measureText(s.substring(0, n) + "...") > width) n--;
        return s.substring(0, n) + "...";
    }
}
