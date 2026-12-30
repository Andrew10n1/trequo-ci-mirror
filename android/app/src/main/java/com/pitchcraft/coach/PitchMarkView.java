package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Brand pitch mark (R9 closure E): extracted from MainActivity's inner class to a
 * top-level premium glyph — solid gold disc, deep pitch ring + pentagon.
 * Integrator swap: delete the inner class in MainActivity, change
 * {@code new PitchMarkView()} to {@code new PitchMarkView(this)}.
 */
final class PitchMarkView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    PitchMarkView(Context context) {
        super(context);
        // Brand glyph only; the wordmark beside it carries the name.
        TrequoA11y.decorative(this);
    }

    private final Path drawScratch_pentagon = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    private android.graphics.Shader markShader;

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float size = Math.min(w, h);
        markShader = new android.graphics.LinearGradient(0, 0, size, size, TrequoTheme.PREMIUM_GOLD, PremiumUi.GOLD_DEEP,
                android.graphics.Shader.TileMode.CLAMP);
    }
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight());
        float center = size / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(markShader);
        canvas.drawCircle(center, center, size * .48f, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(size * .045f);
        paint.setColor(TrequoTheme.SURFACE_DEEP);
        canvas.drawCircle(center, center, size * .3f, paint);
        Path pentagon = drawScratch_pentagon; pentagon.reset();
        for (int i = 0; i < 5; i++) {
            double angle = -Math.PI / 2 + i * Math.PI * 2 / 5;
            float x = center + (float) Math.cos(angle) * size * .16f;
            float y = center + (float) Math.sin(angle) * size * .16f;
            if (i == 0) pentagon.moveTo(x, y); else pentagon.lineTo(x, y);
        }
        pentagon.close();
        paint.setStrokeWidth(size * .035f);
        canvas.drawPath(pentagon, paint);
    }
}
