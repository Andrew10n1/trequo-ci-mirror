package com.pitchcraft.coach;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class PremiumVisuals {
    private PremiumVisuals() {}

    /** System font scale, never below 1. Chart labels grow with it and views get taller by the same factor. */
    static float fs(Context c) {
        return Math.max(1f, c.getResources().getConfiguration().fontScale);
    }

    /** Sets the size to want, shrinking only as far as needed to fit maxW and never below min. Returns false if it still overflows. */
    static boolean fit(Paint p, String text, float want, float maxW, float min) {
        p.setTextSize(want);
        while (p.getTextSize() > min && p.measureText(text) > maxW) p.setTextSize(Math.max(min, p.getTextSize() - 0.5f));
        return p.measureText(text) <= maxW;
    }

    /** One text size for a row of labels: as near want as possible, shrinking until the clamped labels no longer touch, never below min. */
    static float fitRow(Paint p, String[] labels, float[] xs, float width, float pad, float gap, float want, float min) {
        for (float size = want; ; size -= 0.5f) {
            size = Math.max(size, min);
            p.setTextSize(size);
            float prevRight = -1e9f;
            boolean ok = true;
            for (int i = 0; i < labels.length; i++) {
                float tw = p.measureText(labels[i]);
                float l = Math.max(pad, Math.min(width - pad - tw, xs[i] - tw / 2f));
                if (l < prevRight + gap) ok = false;
                prevRight = l + tw;
            }
            if (ok || size <= min) return size;
        }
    }

    /** Draws centred at x, clamped inside [pad, width - pad] so edge labels are never cut off. */
    static void drawClamped(Canvas c, Paint p, String t, float x, float y, float width, float pad) {
        float tw = p.measureText(t);
        float l = Math.max(pad, Math.min(width - pad - tw, x - tw / 2f));
        Paint.Align old = p.getTextAlign();
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText(t, l, y, p);
        p.setTextAlign(old);
    }

    static int stepRailHeight(Context c) { return PremiumUi.dp(c, 25 + 9 * fs(c)); }
    static int masteryHeight(Context c) { return PremiumUi.dp(c, 157 + 23 * (fs(c) - 1)); }
    static int sessionHeight(Context c) { return PremiumUi.dp(c, 76 + 9 * (fs(c) - 1)); }
    static int cycleHeight(Context c) { return PremiumUi.dp(c, 54 + 9 * (fs(c) - 1)); }

    static final class HeroPitchArt extends View {
        private final Paint paint = PaintQuality.fillPaint();
        // C-16: reused across frames; gradients rebuilt only on resize.
        private final Path fieldPath = new Path();
        private final Path passPath = new Path();
        private final RectF ovalA = new RectF();
        private final RectF ovalB = new RectF();
        private final RectF heroRect = new RectF();
        // Gradients rebuilt only on resize: every colour below is a
        // compile-time constant, so size is the only input that varies.
        private android.graphics.Shader bgShader;
        private android.graphics.Shader glowShader;
        private android.graphics.Shader fieldShader;
        private android.graphics.Shader shadeShader;
        private float playProgress;
        private ValueAnimator animator;

        HeroPitchArt(Context context) {
            super(context);
            setContentDescription(getContext().getString(R.string.cd_illustrated_pitch));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            bgShader = new LinearGradient(0, 0, w, h,
                    new int[]{TrequoTheme.SURFACE_RAISED, TrequoTheme.BG, TrequoTheme.SURFACE_DEEP},
                    null, Shader.TileMode.CLAMP);
            glowShader = new android.graphics.RadialGradient(w * .86f, h * .32f,
                    Math.max(w, h) * .68f,
                    new int[]{PremiumUi.VIOLET_25, Color.TRANSPARENT}, null, Shader.TileMode.CLAMP);
            fieldShader = new LinearGradient(w * .35f, 0, w, h,
                    new int[]{PremiumUi.VIOLET_15, PremiumUi.VISUAL_GLOW_DEEP},
                    null, Shader.TileMode.CLAMP);
            shadeShader = new LinearGradient(0, 0, w * .64f, 0,
                    new int[]{PremiumUi.GROUND_93, PremiumUi.GROUND_67, Color.TRANSPARENT},
                    null, Shader.TileMode.CLAMP);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth();
            float height = getHeight();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(bgShader);
            canvas.drawRect(0, 0, width, height, paint);
            paint.setShader(glowShader);
            canvas.drawRect(0, 0, width, height, paint);
            paint.setShader(null);

            Path field = fieldPath;
            field.reset();
            field.moveTo(width * .36f, height * .12f);
            field.lineTo(width * 1.08f, height * .04f);
            field.lineTo(width * 1.08f, height * .98f);
            field.lineTo(width * .48f, height * .91f);
            field.close();
            paint.setShader(fieldShader);
            canvas.drawPath(field, paint);
            paint.setShader(null);

            canvas.save();
            canvas.clipPath(field);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
            paint.setColor(PremiumUi.VISUAL_CREAM_WASH);
            canvas.drawPath(field, paint);
            canvas.drawLine(width * .72f, height * .08f, width * .75f, height * .95f, paint);
            ovalA.set(width * .58f, height * .38f, width * .91f, height * .64f);
            canvas.drawOval(ovalA, paint);
            canvas.drawRect(width * .88f, height * .27f, width * 1.06f, height * .74f, paint);
            ovalB.set(width * .82f, height * .36f, width * 1.02f, height * .64f);
            canvas.drawOval(ovalB, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
            paint.setColor(TrequoTheme.PREMIUM_GOLD);
            Path pass = passPath;
            pass.reset();
            pass.moveTo(width * .62f, height * .65f);
            pass.cubicTo(width * .68f, height * .48f, width * .82f, height * .48f, width * .92f, height * .34f);
            canvas.drawPath(pass, paint);
            float endX = width * .92f;
            float endY = height * .34f;
            canvas.drawLine(endX, endY, endX - PremiumUi.dpFloat(getContext(), 7), endY + PremiumUi.dpFloat(getContext(), 1), paint);
            canvas.drawLine(endX, endY, endX - PremiumUi.dpFloat(getContext(), 2), endY + PremiumUi.dpFloat(getContext(), 7), paint);
            drawPlayer(canvas, width * .62f, height * .65f, PaintQuality.GOLD_WARM, PremiumUi.dpFloat(getContext(), 6));
            drawPlayer(canvas, width * .77f, height * .52f, PaintQuality.VIOLET, PremiumUi.dpFloat(getContext(), 5));
            drawPlayer(canvas, width * .92f, height * .34f, PaintQuality.CREAM, PremiumUi.dpFloat(getContext(), 6));
            float t = playProgress;
            float inverse = 1 - t;
            float ballX = inverse * inverse * inverse * width * .62f
                    + 3 * inverse * inverse * t * width * .68f
                    + 3 * inverse * t * t * width * .82f
                    + t * t * t * width * .92f;
            float ballY = inverse * inverse * inverse * height * .65f
                    + 3 * inverse * inverse * t * height * .48f
                    + 3 * inverse * t * t * height * .48f
                    + t * t * t * height * .34f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.VISUAL_GLOW_WHITE);
            canvas.drawCircle(ballX, ballY, PremiumUi.dpFloat(getContext(), 8), paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(ballX, ballY, PremiumUi.dpFloat(getContext(), 3), paint);
            canvas.restore();

            paint.setShader(shadeShader);
            canvas.drawRect(0, 0, width, height, paint);
            paint.setShader(null);
            heroRect.set(0, 0, width, height);
            PaintQuality.drawDuotoneWash(canvas, heroRect, 0, paint);
            PaintQuality.drawCinematicFinish(canvas, heroRect, 0, paint, 12);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (TrequoTheme.reduceMotion(getContext())) {
                playProgress = 0.5f; // static frame when the system asks for reduced motion
                invalidate();
                return;
            }
            animator = ValueAnimator.ofFloat(0, 1);
            animator.setDuration(MotionTokens.AMBIENT_MS);
            // Capped decorative loop (P2-06): three cycles, then rest.
            animator.setRepeatCount(2);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(value -> {
                playProgress = (float) value.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
            super.onDetachedFromWindow();
        }

        private void drawPlayer(Canvas canvas, float x, float y, int color, float radius) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(45, Color.red(color), Color.green(color), Color.blue(color)));
            canvas.drawCircle(x, y, radius * 2f, paint);
            paint.setColor(color);
            canvas.drawCircle(x, y, radius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
            paint.setColor(PremiumUi.VISUAL_PALE_92);
            canvas.drawCircle(x, y, radius, paint);
        }
    }

    static final class ProgressRing extends View {
        private final Paint paint = PaintQuality.fillPaint();
        private final int value;
        private final int max;
        private final int color;
        private final String label;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        ProgressRing(Context c) { this(c, 0, 1, 0, ""); }

        ProgressRing(Context context, int value, int max, int color, String label) {
            super(context);
            this.value = Math.max(0, value);
            this.max = Math.max(1, max);
            this.color = color;
            this.label = label;
            setContentDescription(label + " progress: " + this.value + " of " + this.max);
        }

        private final RectF drawScratch_arc = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float side = Math.min(getWidth(), getHeight());
            // Dotted-ring numeral (critique fix 13): 36 dots, 3dp, gold
            // filled arc with glow; centre label is the hero numeral.
            float density = getResources().getDisplayMetrics().density;
            float ringR = side / 2f - Math.max(6f, density * 4f);
            PaintQuality.drawDottedRing(canvas, side / 2f, side / 2f, ringR, paint,
                    (float) Math.min(value, max) / max,
                    color != 0 ? color : PaintQuality.GOLD_WARM, density);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TrequoTheme.TEXT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(side * .24f);
            canvas.drawText(label, side / 2f, side / 2f - (paint.ascent() + paint.descent()) / 2f, paint);
        }
    }

    static final class FeatureIcon extends View {
        private final Paint paint = PaintQuality.fillPaint();
        private final String kind;
        private final int accent;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        FeatureIcon(Context c) { this(c, "", 0); }

        FeatureIcon(Context context, String kind, int accent) {
            super(context);
            this.kind = kind;
            this.accent = accent;
            setContentDescription(kind + " graphic");
        }

        private final Path drawScratch_hexagon = new Path();
        private final RectF drawScratch_arc = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float side = Math.min(getWidth(), getHeight());
            float inset = PremiumUi.dpFloat(getContext(), 2);
            // Glass tile (fix 12 spec, tile radius 17dp) + hairline
            // glyph (fix 15): 1.5dp stroke, glyph centred and clear of
            // any corner disc the caller overlays.
            float density = getResources().getDisplayMetrics().density;
            drawScratch_arc.set(inset, inset, side - inset, side - inset);
            PaintQuality.drawGlassPanel(canvas, drawScratch_arc,
                    PaintQuality.GLASS_TILE_RADIUS_DP * density, paint,
                    TrequoTheme.SURFACE_DEEP, PaintQuality.VIOLET, density);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, density * 1.5f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(accent);
            float c = side / 2f;
            if ("analyse".equals(kind)) {
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 9), c - PremiumUi.dpFloat(getContext(), 4), c + PremiumUi.dpFloat(getContext(), 2), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 4), c + PremiumUi.dpFloat(getContext(), 2), c + PremiumUi.dpFloat(getContext(), 1), c + PremiumUi.dpFloat(getContext(), 5), paint);
                canvas.drawLine(c + PremiumUi.dpFloat(getContext(), 1), c + PremiumUi.dpFloat(getContext(), 5), c + PremiumUi.dpFloat(getContext(), 10), c - PremiumUi.dpFloat(getContext(), 8), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 11), c + PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 11), paint);
            } else if ("board".equals(kind)) {
                canvas.drawRoundRect(c - PremiumUi.dpFloat(getContext(), 11), c - PremiumUi.dpFloat(getContext(), 9), c + PremiumUi.dpFloat(getContext(), 11), c + PremiumUi.dpFloat(getContext(), 9), PremiumUi.dpFloat(getContext(), 2), PremiumUi.dpFloat(getContext(), 2), paint);
                canvas.drawLine(c, c - PremiumUi.dpFloat(getContext(), 9), c, c + PremiumUi.dpFloat(getContext(), 9), paint);
                canvas.drawCircle(c, c, PremiumUi.dpFloat(getContext(), 3), paint);
            } else if ("session".equals(kind)) {
                canvas.drawCircle(c, c, PremiumUi.dpFloat(getContext(), 10), paint);
                canvas.drawLine(c, c, c, c - PremiumUi.dpFloat(getContext(), 6), paint);
                canvas.drawLine(c, c, c + PremiumUi.dpFloat(getContext(), 6), c + PremiumUi.dpFloat(getContext(), 3), paint);
            } else if ("model".equals(kind)) {
                Path hexagon = drawScratch_hexagon; hexagon.reset();
                for (int i = 0; i < 6; i++) {
                    double angle = -Math.PI / 2 + i * Math.PI / 3;
                    float x = c + (float) Math.cos(angle) * PremiumUi.dpFloat(getContext(), 10);
                    float y = c + (float) Math.sin(angle) * PremiumUi.dpFloat(getContext(), 10);
                    if (i == 0) hexagon.moveTo(x, y); else hexagon.lineTo(x, y);
                }
                hexagon.close();
                canvas.drawPath(hexagon, paint);
                canvas.drawCircle(c, c, PremiumUi.dpFloat(getContext(), 2), paint);
            } else if ("tutor".equals(kind)) {
                canvas.drawRoundRect(c - PremiumUi.dpFloat(getContext(), 10), c - PremiumUi.dpFloat(getContext(), 8), c + PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 7), PremiumUi.dpFloat(getContext(), 5), PremiumUi.dpFloat(getContext(), 5), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 4), c + PremiumUi.dpFloat(getContext(), 7), c - PremiumUi.dpFloat(getContext(), 8), c + PremiumUi.dpFloat(getContext(), 11), paint);
                for (int i = -1; i <= 1; i++) canvas.drawCircle(c + PremiumUi.dpFloat(getContext(), i * 5), c, PremiumUi.dpFloat(getContext(), 1), paint);
            } else if ("feed".equals(kind)) {
                canvas.drawRoundRect(c - PremiumUi.dpFloat(getContext(), 9), c - PremiumUi.dpFloat(getContext(), 11), c + PremiumUi.dpFloat(getContext(), 9), c + PremiumUi.dpFloat(getContext(), 11), PremiumUi.dpFloat(getContext(), 3), PremiumUi.dpFloat(getContext(), 3), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 5), c - PremiumUi.dpFloat(getContext(), 5), c + PremiumUi.dpFloat(getContext(), 5), c - PremiumUi.dpFloat(getContext(), 5), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 5), c, c + PremiumUi.dpFloat(getContext(), 5), c, paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 5), c + PremiumUi.dpFloat(getContext(), 5), c + PremiumUi.dpFloat(getContext(), 2), c + PremiumUi.dpFloat(getContext(), 5), paint);
            } else if ("growth".equals(kind)) {
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 10), c - PremiumUi.dpFloat(getContext(), 10), c - PremiumUi.dpFloat(getContext(), 10), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 10), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 7), c + PremiumUi.dpFloat(getContext(), 5), c - PremiumUi.dpFloat(getContext(), 2), c, paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 2), c, c + PremiumUi.dpFloat(getContext(), 2), c + PremiumUi.dpFloat(getContext(), 3), paint);
                canvas.drawLine(c + PremiumUi.dpFloat(getContext(), 2), c + PremiumUi.dpFloat(getContext(), 3), c + PremiumUi.dpFloat(getContext(), 9), c - PremiumUi.dpFloat(getContext(), 7), paint);
            } else if ("cloud".equals(kind)) {
                canvas.drawCircle(c - PremiumUi.dpFloat(getContext(), 4), c + PremiumUi.dpFloat(getContext(), 1), PremiumUi.dpFloat(getContext(), 6), paint);
                canvas.drawCircle(c + PremiumUi.dpFloat(getContext(), 3), c - PremiumUi.dpFloat(getContext(), 3), PremiumUi.dpFloat(getContext(), 8), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 9), c + PremiumUi.dpFloat(getContext(), 7), c + PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 7), paint);
            } else if ("lesson".equals(kind)) {
                canvas.drawRoundRect(c - PremiumUi.dpFloat(getContext(), 10), c - PremiumUi.dpFloat(getContext(), 11), c + PremiumUi.dpFloat(getContext(), 10), c + PremiumUi.dpFloat(getContext(), 11), PremiumUi.dpFloat(getContext(), 3), PremiumUi.dpFloat(getContext(), 3), paint);
                canvas.drawLine(c, c - PremiumUi.dpFloat(getContext(), 9), c, c + PremiumUi.dpFloat(getContext(), 9), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 7), c - PremiumUi.dpFloat(getContext(), 5), c - PremiumUi.dpFloat(getContext(), 2), c - PremiumUi.dpFloat(getContext(), 5), paint);
                canvas.drawLine(c + PremiumUi.dpFloat(getContext(), 2), c - PremiumUi.dpFloat(getContext(), 5), c + PremiumUi.dpFloat(getContext(), 7), c - PremiumUi.dpFloat(getContext(), 5), paint);
            } else {
                canvas.drawCircle(c, c, PremiumUi.dpFloat(getContext(), 10), paint);
                canvas.drawCircle(c, c, PremiumUi.dpFloat(getContext(), 3), paint);
                canvas.drawLine(c - PremiumUi.dpFloat(getContext(), 13), c, c + PremiumUi.dpFloat(getContext(), 13), c, paint);
            }
        }
    }

    static final class LessonStepRail extends View {
        private final Paint paint = PaintQuality.fillPaint();
        private final int activeStep;
        private final String[] labels = {"SEE", "DECIDE", "APPLY", "CHECK", "TRANSFER"};
        private final float[] drawScratch_xs = new float[labels.length];

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        LessonStepRail(Context c) { this(c, 0); }

        LessonStepRail(Context context, int activeStep) {
            super(context);
            this.activeStep = Math.max(0, Math.min(activeStep, labels.length - 1));
            setContentDescription("Lesson journey. Current step: " + labels[this.activeStep].toLowerCase(java.util.Locale.ROOT));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth();
            float centerY = PremiumUi.dpFloat(getContext(), 12);
            float left = PremiumUi.dpFloat(getContext(), 18);
            float right = width - PremiumUi.dpFloat(getContext(), 18);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
            paint.setColor(TrequoTheme.BORDER);
            canvas.drawLine(left, centerY, right, centerY, paint);
            float spacing = (right - left) / (labels.length - 1);
            float[] xs = drawScratch_xs;
            for (int i = 0; i < xs.length; i++) xs[i] = left + spacing * i;
            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            float rowSize = fitRow(paint, labels, xs, width, PremiumUi.dpFloat(getContext(), 2), PremiumUi.dpFloat(getContext(), 6), PremiumUi.dpFloat(getContext(), 9) * fs(getContext()), PremiumUi.dpFloat(getContext(), 8));
            for (int i = 0; i < labels.length; i++) {
                float x = left + spacing * i;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setColor(i <= activeStep ? TrequoTheme.PREMIUM_GOLD : TrequoTheme.BORDER);
                canvas.drawCircle(x, centerY, PremiumUi.dpFloat(getContext(), 5), paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(i == activeStep ? TrequoTheme.PREMIUM_GOLD : TrequoTheme.SURFACE_DEEP);
                canvas.drawCircle(x, centerY, PremiumUi.dpFloat(getContext(), 3), paint);
                paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                        i == activeStep ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
                paint.setColor(i <= activeStep ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED);
                paint.setTextSize(rowSize);
                drawClamped(canvas, paint, labels[i], x, getHeight() - PremiumUi.dpFloat(getContext(), 3), width, PremiumUi.dpFloat(getContext(), 2));
            }
        }
    }

    static final class SceneDots extends View {
        private final Paint paint = PaintQuality.fillPaint();
        private final int count;
        private final int current;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        SceneDots(Context c) { this(c, 0, 0); }

        SceneDots(Context context, int count, int current) {
            super(context);
            this.count = Math.max(1, count);
            this.current = Math.max(0, Math.min(current, this.count - 1));
            setContentDescription("Scene " + (this.current + 1) + " of " + this.count);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float gap = PremiumUi.dpFloat(getContext(), 10);
            float dot = PremiumUi.dpFloat(getContext(), 5);
            float activeWidth = PremiumUi.dpFloat(getContext(), 18);
            float totalWidth = (count - 1) * gap + activeWidth + (count - 1) * dot;
            float x = (getWidth() - totalWidth) / 2f;
            float y = getHeight() / 2f;
            for (int i = 0; i < count; i++) {
                float width = i == current ? activeWidth : dot;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(i == current ? TrequoTheme.PREMIUM_GOLD : TrequoTheme.BORDER);
                canvas.drawRoundRect(x, y - dot / 2, x + width, y + dot / 2, dot, dot, paint);
                x += width + gap;
            }
        }
    }

    static final class MasteryChart extends View {
        private final Paint paint = PaintQuality.fillPaint();
        private final int[] levels;
        private final String[] labels = {"NEW", "LEARNING", "PROFICIENT", "MASTERED"};
        private final int[] colors = {
                TrequoTheme.INFO, TrequoTheme.WARNING,
                TrequoTheme.SUCCESS, TrequoTheme.PREMIUM_GOLD
        };
        private final float[] drawScratch_cx = new float[labels.length];
        private final LinearGradient[] barShaders = new LinearGradient[colors.length];
        private final android.graphics.Matrix barMatrix = new android.graphics.Matrix();

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        MasteryChart(Context c) { this(c, new int[]{0, 0, 0, 0}); }

        MasteryChart(Context context, int[] levels) {
            super(context);
            this.levels = levels.clone();
            for (int i = 0; i < colors.length; i++) {
                barShaders[i] = new LinearGradient(0, 0, 0, 1,
                        Color.argb(175, Color.red(colors[i]), Color.green(colors[i]), Color.blue(colors[i])),
                        Color.argb(55, Color.red(colors[i]), Color.green(colors[i]), Color.blue(colors[i])),
                        Shader.TileMode.CLAMP);
            }
            setContentDescription("Mastery progress chart: " + levels[0] + " not started, " + levels[1]
                    + " developing, " + levels[2] + " proficient, " + levels[3] + " mastered.");
        }

        private final RectF drawScratch_bar = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth();
            float height = getHeight();
            float left = PremiumUi.dpFloat(getContext(), 12);
            float right = width - PremiumUi.dpFloat(getContext(), 12);
            float f = fs(getContext());
            float baseline = height - PremiumUi.dpFloat(getContext(), 28) - PremiumUi.dpFloat(getContext(), 9) * (f - 1);
            float chartTop = PremiumUi.dpFloat(getContext(), 21) + PremiumUi.dpFloat(getContext(), 14) * (f - 1);
            int highest = 1;
            for (int level : levels) highest = Math.max(highest, level);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
            for (int line = 0; line < 3; line++) {
                float y = chartTop + (baseline - chartTop) * line / 2f;
                paint.setColor(TrequoTheme.BORDER);
                canvas.drawLine(left, y, right, y, paint);
            }
            float cell = (right - left) / labels.length;
            float[] cx = drawScratch_cx;
            for (int i = 0; i < cx.length; i++) cx[i] = left + cell * i + cell / 2;
            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            float labelSize = fitRow(paint, labels, cx, width, PremiumUi.dpFloat(getContext(), 2), PremiumUi.dpFloat(getContext(), 6), PremiumUi.dpFloat(getContext(), 9) * f, PremiumUi.dpFloat(getContext(), 8));
            float barWidth = cell * .42f;
            for (int i = 0; i < labels.length; i++) {
                float barHeight = Math.max(PremiumUi.dpFloat(getContext(), 4), (baseline - chartTop) * levels[i] / highest);
                float x = left + cell * i + (cell - barWidth) / 2;
                RectF bar = drawScratch_bar; bar.set(x, baseline - barHeight, x + barWidth, baseline);
                paint.setStyle(Paint.Style.FILL);
                barMatrix.setScale(1f, Math.max(1f, baseline - bar.top));
                barMatrix.postTranslate(0f, bar.top);
                barShaders[i].setLocalMatrix(barMatrix);
                paint.setShader(barShaders[i]);
                canvas.drawRoundRect(bar, PremiumUi.dpFloat(getContext(), 7), PremiumUi.dpFloat(getContext(), 7), paint);
                paint.setShader(null);
                paint.setColor(colors[i]);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(PremiumUi.dpFloat(getContext(), 14) * f);
                paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
                canvas.drawText(Integer.toString(levels[i]), x + barWidth / 2,
                        baseline - barHeight - PremiumUi.dpFloat(getContext(), 5), paint);
                paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
                paint.setColor(TrequoTheme.TEXT_MUTED);
                paint.setTextSize(labelSize);
                drawClamped(canvas, paint, labels[i], left + cell * i + cell / 2, height - PremiumUi.dpFloat(getContext(), 8), width, PremiumUi.dpFloat(getContext(), 2));
            }
        }
    }

    static final class MatchMap extends View {
        private final Paint paint = PaintQuality.fillPaint();
        private final List<float[]> events = new ArrayList<>();
        private final DashPathEffect emptyDash;
        private android.graphics.Shader pitchShader;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        MatchMap(Context c) { this(c, new org.json.JSONArray()); }

        MatchMap(Context context, JSONArray source) {
            super(context);
            emptyDash = new DashPathEffect(
                    new float[]{PremiumUi.dpFloat(context, 6), PremiumUi.dpFloat(context, 6)}, 0);
            if (source != null) {
                for (int i = Math.max(0, source.length() - 48); i < source.length(); i++) {
                    JSONObject event = source.optJSONObject(i);
                    if (event == null) continue;
                    String zone = event.optString("zone").toLowerCase(java.util.Locale.ROOT);
                    float x = zone.contains("defensive") ? .18f : zone.contains("attacking") ? .82f : .5f;
                    boolean us = "us".equals(event.optString("team"));
                    if (!us) x = 1 - x;
                    float y = .2f + ((i * 37) % 61) / 100f;
                    events.add(new float[]{x, y, us ? 1 : 0});
                }
            }
            setContentDescription("Match event map with " + events.size() + " plotted events");
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            pitchShader = new LinearGradient(0, 0, w, h,
                    TrequoTheme.PITCH_B, TrequoTheme.PITCH_C, Shader.TileMode.CLAMP);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth();
            float height = getHeight();
            float margin = PremiumUi.dpFloat(getContext(), 5);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(pitchShader);
            canvas.drawRoundRect(0, 0, width, height, PremiumUi.dpFloat(getContext(), 15), PremiumUi.dpFloat(getContext(), 15), paint);
            paint.setShader(null);
            for (int stripe = 0; stripe < 8; stripe += 2) {
                paint.setColor(PremiumUi.VISUAL_MINT_WASH);
                canvas.drawRect(width * stripe / 8f, 0, width * (stripe + 1) / 8f, height, paint);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
            paint.setColor(PremiumUi.VISUAL_MINT_LINE);
            canvas.drawRoundRect(margin, margin, width - margin, height - margin, PremiumUi.dpFloat(getContext(), 12), PremiumUi.dpFloat(getContext(), 12), paint);
            canvas.drawLine(width / 2, margin, width / 2, height - margin, paint);
            canvas.drawCircle(width / 2, height / 2, height * .25f, paint);
            canvas.drawRect(margin, height * .28f, width * .13f, height * .72f, paint);
            canvas.drawRect(width * .87f, height * .28f, width - margin, height * .72f, paint);
            paint.setStyle(Paint.Style.FILL);
            for (float[] event : events) {
                float x = width * event[0];
                float y = height * event[1];
                int color = event[2] == 1 ? TrequoTheme.TEAM_HOME : TrequoTheme.TEAM_OPPONENT;
                paint.setColor(Color.argb(48, Color.red(color), Color.green(color), Color.blue(color)));
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 12), paint);
                paint.setColor(color);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 5), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
                paint.setColor(Color.WHITE);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 5), paint);
                paint.setStyle(Paint.Style.FILL);
            }
            if (events.isEmpty()) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
                paint.setPathEffect(emptyDash);
                paint.setColor(PremiumUi.GOLD_51);
                canvas.drawLine(width * .25f, height * .67f, width * .72f, height * .34f, paint);
                paint.setPathEffect(null);
            }
        }
    }

    static final class SessionTimeline extends View {
        private final Paint paint = PaintQuality.fillPaint();
        // Same descending-lightness ramp SmartSessionMap's kind colours use since the T5 purple
        // redesign (4 Dec 2026): cream, gold, then the two muted text tokens. The old DIM_CREAM /
        // FAINT_CREAM constants were removed with the redesign; block order is not a status.
        private final int[] colors = {
                EditorialUi.CREAM, EditorialUi.GOLD,
                TrequoTheme.TEXT_SECONDARY, TrequoTheme.TEXT_MUTED
        };
        private final List<Integer> minutes = new ArrayList<>();
        private final DashPathEffect emptyDash;

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        SessionTimeline(Context c) { this(c, new org.json.JSONArray()); }

        SessionTimeline(Context context, JSONArray blocks) {
            super(context);
            emptyDash = new DashPathEffect(
                    new float[]{PremiumUi.dpFloat(context, 5), PremiumUi.dpFloat(context, 5)}, 0);
            if (blocks != null) {
                for (int i = 0; i < blocks.length(); i++) {
                    JSONObject block = blocks.optJSONObject(i);
                    if (block != null) minutes.add(Math.max(0, block.optInt("minutes")));
                }
            }
            setContentDescription(minutes.isEmpty() ? "Empty session timeline" : "Session timeline with " + minutes.size() + " blocks");
        }

        private final RectF drawScratch_rect = new RectF();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float width = getWidth();
            float height = getHeight();
            float left = PremiumUi.dpFloat(getContext(), 8);
            float right = width - PremiumUi.dpFloat(getContext(), 8);
            float barTop = PremiumUi.dpFloat(getContext(), 15);
            float f = fs(getContext());
            float barBottom = height - PremiumUi.dpFloat(getContext(), 8) - PremiumUi.dpFloat(getContext(), 9) * f;
            paint.setColor(TrequoTheme.BORDER);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(left, barTop, right, barBottom, PremiumUi.dpFloat(getContext(), 10), PremiumUi.dpFloat(getContext(), 10), paint);
            if (minutes.isEmpty()) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1));
                paint.setPathEffect(emptyDash);
                paint.setColor(TrequoTheme.BORDER);
                canvas.drawRoundRect(left, barTop, right, barBottom, PremiumUi.dpFloat(getContext(), 10), PremiumUi.dpFloat(getContext(), 10), paint);
                paint.setPathEffect(null);
                paint.setStyle(Paint.Style.FILL);
                paint.setTextAlign(Paint.Align.CENTER);
                fit(paint, "ADD YOUR FIRST SESSION BLOCK", PremiumUi.dpFloat(getContext(), 9) * f, right - left - PremiumUi.dpFloat(getContext(), 8), PremiumUi.dpFloat(getContext(), 8));
                paint.setColor(TrequoTheme.TEXT_MUTED);
                canvas.drawText("ADD YOUR FIRST SESSION BLOCK", width / 2, (barTop + barBottom) / 2f + paint.getTextSize() * 0.35f, paint);
                return;
            }
            int total = 0;
            for (int value : minutes) total += value;
            float gap = PremiumUi.dpFloat(getContext(), 3);
            float usable = right - left - gap * (minutes.size() - 1);
            float x = left;
            float lastUnderEnd = -1f;
            for (int i = 0; i < minutes.size(); i++) {
                float segment = usable * minutes.get(i) / Math.max(1f, total);
                RectF rect = drawScratch_rect; rect.set(x, barTop, x + segment, barBottom);
                paint.setColor(colors[i % colors.length]);
                canvas.drawRoundRect(rect, PremiumUi.dpFloat(getContext(), 8), PremiumUi.dpFloat(getContext(), 8), paint);
                String seg = minutes.get(i) + "\u2032";
                paint.setTextSize(PremiumUi.dpFloat(getContext(), 10) * f);
                if (segment > Math.max(PremiumUi.dpFloat(getContext(), 28), paint.measureText(seg) + PremiumUi.dpFloat(getContext(), 10))) {
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
                    paint.setColor(TrequoTheme.SURFACE_DEEP);
                    canvas.drawText(seg, x + segment / 2, (barTop + barBottom) / 2f + paint.getTextSize() * 0.35f, paint);
                } else if (minutes.get(i) > 0) {
                    // Too narrow for a label inside: put the minutes under the segment so no block goes unlabelled.
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTypeface(android.graphics.Typeface.DEFAULT);
                    paint.setColor(colors[i % colors.length]);
                    float half = paint.measureText(seg) / 2f;
                    float cx = Math.min(Math.max(x + segment / 2, left + half), right - half);
                    if (cx - half > lastUnderEnd) {
                        canvas.drawText(seg, cx, height - PremiumUi.dpFloat(getContext(), 3), paint);
                        lastUnderEnd = cx + half + PremiumUi.dpFloat(getContext(), 4);
                    }
                }
                x += segment + gap;
            }
            // The total is shown large above the strip; the space under it is for short-block labels.
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
        }
    }

    static final class CycleProgress extends View {
        private final Paint paint = PaintQuality.fillPaint();
        private final boolean[] complete;
        private final String[] labels = {"MATCH", "BOARD", "SESSION", "MODEL"};
        private final float[] drawScratch_xs = new float[labels.length];

        /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
        CycleProgress(Context c) { this(c, new boolean[0]); }

        CycleProgress(Context context, boolean[] complete) {
            super(context);
            this.complete = complete.clone();
            setContentDescription("Coaching cycle progress: " + completeCount() + " of " + labels.length + " stages saved");
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float left = PremiumUi.dpFloat(getContext(), 20);
            float right = getWidth() - PremiumUi.dpFloat(getContext(), 20);
            float y = PremiumUi.dpFloat(getContext(), 14);
            float step = (right - left) / (labels.length - 1);
            float[] xs = drawScratch_xs;
            for (int i = 0; i < xs.length; i++) xs[i] = left + step * i;
            paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            float rowSize = fitRow(paint, labels, xs, getWidth(), PremiumUi.dpFloat(getContext(), 2), PremiumUi.dpFloat(getContext(), 6), PremiumUi.dpFloat(getContext(), 9) * fs(getContext()), PremiumUi.dpFloat(getContext(), 8));
            paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 2));
            paint.setColor(TrequoTheme.BORDER);
            canvas.drawLine(left, y, right, y, paint);
            for (int i = 0; i < labels.length; i++) {
                float x = left + step * i;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(complete[i] ? TrequoTheme.PREMIUM_GOLD : TrequoTheme.SURFACE_DEEP);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 7), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(PremiumUi.dpFloat(getContext(), 1.5f));
                paint.setColor(complete[i] ? TrequoTheme.PREMIUM_GOLD : TrequoTheme.BORDER);
                canvas.drawCircle(x, y, PremiumUi.dpFloat(getContext(), 7), paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
                paint.setColor(complete[i] ? TrequoTheme.TEXT : TrequoTheme.TEXT_MUTED);
                paint.setTextSize(rowSize);
                drawClamped(canvas, paint, labels[i], x, PremiumUi.dpFloat(getContext(), 34) + PremiumUi.dpFloat(getContext(), 8) * (fs(getContext()) - 1), getWidth(), PremiumUi.dpFloat(getContext(), 2));
            }
        }

        private int completeCount() {
            int count = 0;
            for (boolean value : complete) if (value) count++;
            return count;
        }
    }
}
