package com.pitchcraft.coach;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.PixelFormat;

/**
 * Shell ground (R9 closure E): cinematic premium purple — raised-to-deep diagonal,
 * a soft gold floodlight glow top-right, one faint pitch arc low on the ground,
 * and a vignette so photography and plates sit in depth, not on flat colour.
 * Alpha and colour filter behave exactly as before.
 */
final class StadiumBackgroundDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int alpha = 255;

    /** Board keeps this gradient ground; other pages take their
     *  world colour. Solid ground + flat surround + flat pitch
     *  read as a blank plate (rp-hero-board dominant 0.9226). */
    static void applyGround(android.view.View root, String page, int bg) {
        if (root == null) return;
        if ("board".equals(page) || "boardpro".equals(page)) {
            root.setBackground(new StadiumBackgroundDrawable());
        } else {
            root.setBackgroundColor(bg);
        }
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float width = bounds.width();
        float height = bounds.height();
        if (width <= 0 || height <= 0) return;
        int save = canvas.save();
        canvas.translate(bounds.left, bounds.top);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, width, height,
                new int[]{withAlpha(TrequoTheme.SURFACE_RAISED), withAlpha(TrequoTheme.BG),
                        withAlpha(TrequoTheme.SURFACE_DEEP)},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);

        // Floodlight glow: gold, restrained, top-right.
        paint.setShader(new RadialGradient(width * 0.88f, height * 0.06f,
                Math.max(width, height) * 0.75f,
                new int[]{withAlpha(PremiumUi.STADIUM_GOLD_GLOW), withAlpha(PremiumUi.STADIUM_GOLD_FADE)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);

        // One faint pitch arc low on the ground — the stadium, remembered.
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, width * 0.003f));
        paint.setColor(withAlpha(PremiumUi.STADIUM_PITCH_LINE_FAINT));
        float r = width * 0.62f;
        canvas.drawArc(new RectF(width / 2f - r, height * 0.78f - r,
                width / 2f + r, height * 0.78f + r), 180f, 180f, false, paint);
        canvas.drawLine(0, height * 0.78f, width, height * 0.78f, paint);

        // Vignette: edges fall to deep so content carries the light.
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(width / 2f, height * 0.42f,
                Math.max(width, height) * 0.85f,
                new int[]{withAlpha(PremiumUi.TRANSPARENT), withAlpha(PremiumUi.STADIUM_SHADE)},
                new float[]{0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(null);

        canvas.restoreToCount(save);
    }

    private int withAlpha(int color) {
        return Color.argb(Color.alpha(color) * alpha / 255,
                Color.red(color), Color.green(color), Color.blue(color));
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = Math.max(0, Math.min(255, alpha));
        invalidateSelf();
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return alpha == 255 ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT;
    }
}
