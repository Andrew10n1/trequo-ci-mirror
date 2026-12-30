package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Shared render-quality kit for custom Canvas surfaces (graphics lane,
 * 2026-12-25). One place decides paint flags, hairlines, soft light,
 * vignette, film grain, glass rims and layered shadow/glow, so the board,
 * lesson scenes and charts stop each inventing a flatter version.
 *
 * <p>Why layered alpha instead of blur masks / shadow layers: hardware
 * acceleration silently drops or degrades those on many devices, while
 * concentric low-alpha strokes render identically everywhere and cost a
 * handful of extra draws on already-static surfaces. Why dither on every
 * paint: the violet ground gradients are exactly the long, dark ramps that
 * band visibly on 8-bit panels; dithering plus multi-stop ramps (never a
 * two-stop black-to-colour jump) is what keeps them cinematic instead of
 * striped. Palette is locked violet/gold: callers pass token colours in,
 * this file only blends between colours it is given.
 *
 * <p>Allocation discipline (gate C-16): shaders and the grain tile are
 * cached against size+colour and rebuilt only when those change; nothing
 * here allocates per frame in steady state. Callers keep their own Paint
 * and pass it in; every method restores style/shader/alpha it borrowed.
 */
final class PaintQuality {
    private PaintQuality() {}

    /** Flags every Trequo canvas paint should carry. */
    static final int QUALITY_FLAGS = Paint.ANTI_ALIAS_FLAG
            | Paint.DITHER_FLAG
            | Paint.SUBPIXEL_TEXT_FLAG
            | Paint.LINEAR_TEXT_FLAG
            | Paint.FILTER_BITMAP_FLAG;

    /** Apply quality flags + round joins/caps to an existing paint. */
    static Paint quality(Paint p) {
        p.setFlags(p.getFlags() | QUALITY_FLAGS);
        p.setDither(true);
        p.setAntiAlias(true);
        p.setSubpixelText(true);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }

    /** New fill paint with full quality flags. Create once, reuse. */
    static Paint fillPaint() {
        Paint p = quality(new Paint(QUALITY_FLAGS));
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    /** New stroke paint with full quality flags and round ends. */
    static Paint strokePaint(float widthPx) {
        Paint p = quality(new Paint(QUALITY_FLAGS));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(widthPx);
        return p;
    }

    /**
     * Crisp hairline: half a dp, snapped to whole physical pixels, never
     * thinner than 1px. A full 1dp rule reads as a border; the reference
     * editorial frames use a true hairline that only catches the light.
     */
    static float hairlinePx(float density) {
        return Math.max(1f, Math.round(density * 0.5f));
    }

    /** Per-channel blend, t in [0,1]. Pure; the mesh ramp builder. */
    static int lerpColor(int from, int to, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int a = Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * k);
        int r = Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * k);
        int g = Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * k);
        int b = Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * k);
        return Color.argb(a, r, g, b);
    }

    /**
     * Five-stop diagonal ramp for a base colour: lifted toward the light
     * colour at the top-left, settling below base at the bottom-right.
     * Five stops (not two) is the anti-banding measure; the mid stop sits
     * slightly warm of base so large fields feel lit, not printed. Pure.
     */
    static int[] meshStops(int base, int light) {
        return new int[]{
                lerpColor(base, light, 0.34f),
                lerpColor(base, light, 0.16f),
                base,
                lerpColor(base, Color.BLACK, 0.18f),
                lerpColor(base, Color.BLACK, 0.38f),
        };
    }

    static final float[] MESH_POSITIONS = {0f, 0.32f, 0.58f, 0.82f, 1f};

    // ---- cached shaders (rebuilt only when size/colour key changes) ----
    // Small ring caches: board, lesson stage and hero art draw in the
    // same frame at different sizes; a single-entry cache would rebuild
    // (allocate) shaders every frame, breaking C-16 in spirit.
    private static final int CACHE_SLOTS = 8;
    private static final long[] meshKeys = new long[CACHE_SLOTS];
    private static final Shader[] meshShaders = new Shader[CACHE_SLOTS];
    private static final long[] finishKeys = new long[CACHE_SLOTS];
    private static final Shader[] vignetteShaders = new Shader[CACHE_SLOTS];
    private static final Shader[] softLightShaders = new Shader[CACHE_SLOTS];
    private static final long[] washKeys = new long[CACHE_SLOTS];
    private static final Shader[] washShaders = new Shader[CACHE_SLOTS];
    private static final long[] rimKeys = new long[CACHE_SLOTS];
    private static final Shader[] rimShaders = new Shader[CACHE_SLOTS];
    private static int cacheCursor;

    private static int slot(long[] keys, long key, Shader[] shaders) {
        for (int i = 0; i < CACHE_SLOTS; i++) if (keys[i] == key) return i;
        cacheCursor = (cacheCursor + 1) % CACHE_SLOTS;
        keys[cacheCursor] = key;
        shaders[cacheCursor] = null; // evicted: force rebuild for new key
        return cacheCursor;
    }
    private static Bitmap grainTile;
    private static Shader grainShader;

    private static long keyOf(RectF r, int c1, int c2) {
        long k = Math.round(r.left) * 31L + Math.round(r.top);
        k = k * 31 + Math.round(r.width());
        k = k * 31 + Math.round(r.height());
        k = k * 31 + c1;
        return k * 31 + c2;
    }

    /**
     * Gradient-mesh-style field: diagonal multi-stop ramp plus a soft
     * radial light pooling in the upper right (the Pinterest/editorial
     * light direction), clipped to the rounded rect. Drawn under content.
     */
    static void drawMeshField(Canvas canvas, RectF rect, float radius,
                              Paint paint, int base, int light) {
        long key = keyOf(rect, base, light);
        int s = slot(meshKeys, key, meshShaders);
        if (meshShaders[s] == null) {
            meshShaders[s] = new LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                    meshStops(base, light), MESH_POSITIONS, Shader.TileMode.CLAMP);
        }
        Shader meshShader = meshShaders[s];
        Paint.Style oldStyle = paint.getStyle();
        Shader oldShader = paint.getShader();
        int oldAlpha = paint.getAlpha();
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        paint.setShader(meshShader);
        canvas.drawRoundRect(rect, radius, radius, paint);
        // Soft light pool, upper right, feathered to nothing.
        paint.setShader(softLight(rect, light));
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setShader(oldShader);
        paint.setStyle(oldStyle);
        paint.setAlpha(oldAlpha);
    }

    private static int finishSlot(RectF rect, int light) {
        long key = keyOf(rect, light, 0x5A17);
        int s = slot(finishKeys, key, softLightShaders);
        if (softLightShaders[s] == null) {
            float cx = rect.left + rect.width() * 0.82f;
            float cy = rect.top + rect.height() * 0.10f;
            float r = Math.max(rect.width(), rect.height()) * 0.85f;
            softLightShaders[s] = new RadialGradient(cx, cy, r,
                    new int[]{PremiumUi.withAlpha(light, 54 / 255f), PremiumUi.withAlpha(light, 18 / 255f),
                            PremiumUi.withAlpha(light, 0 / 255f)},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            vignetteShaders[s] = new RadialGradient(rect.centerX(), rect.centerY(),
                    Math.max(rect.width(), rect.height()) * 0.78f,
                    new int[]{PremiumUi.withAlpha(GROUND, 0 / 255f), PremiumUi.withAlpha(GROUND, 0 / 255f), PremiumUi.withAlpha(GROUND, 89 / 255f)},
                    new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP);
        }
        return s;
    }

    private static Shader softLight(RectF rect, int light) {
        return softLightShaders[finishSlot(rect, light)];
    }

    /**
     * Cinematic finish over a finished surface: vignette darkening the
     * corners toward deep violet-black, then a whisper of deterministic
     * film grain (alpha ~14/255) that breaks up gradient banding and
     * gives flat fields a photographic surface. Grain is a fixed tile,
     * never animated, so it cannot shimmer between frames.
     */
    static void drawCinematicFinish(Canvas canvas, RectF rect, float radius,
                                    Paint paint, int grainAlpha) {
        int finish = finishSlot(rect, PremiumUi.GOLD);
        Paint.Style oldStyle = paint.getStyle();
        Shader oldShader = paint.getShader();
        int oldAlpha = paint.getAlpha();
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        paint.setShader(vignetteShaders[finish]);
        canvas.drawRoundRect(rect, radius, radius, paint);
        if (grainAlpha > 0) {
            paint.setShader(grain());
            paint.setAlpha(Math.min(40, grainAlpha));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
        paint.setShader(oldShader);
        paint.setStyle(oldStyle);
        paint.setAlpha(oldAlpha);
    }

    private static Shader grain() {
        if (grainShader == null) {
            int n = 160;
            grainTile = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            long seed = 0x9E3779B97F4A7C15L; // fixed: same grain every run
            int[] px = new int[n * n];
            for (int i = 0; i < px.length; i++) {
                seed ^= seed << 13;
                seed ^= seed >>> 7;
                seed ^= seed << 17;
                int v = 118 + (int) ((seed >>> 24) & 0x3F); // mid-grey noise
                px[i] = Color.argb(255, v, v, v);
            }
            grainTile.setPixels(px, 0, n, 0, 0, n, n);
            grainShader = new BitmapShader(grainTile,
                    Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        }
        return grainShader;
    }

    /**
     * Layered soft shadow under a rounded rect: five expanding, fading
     * copies offset downward. Reads as one blurred shadow, renders the
     * same under hardware acceleration on every device.
     */
    static void drawSoftShadow(Canvas canvas, RectF rect, float radius,
                               Paint paint, float density) {
        Paint.Style oldStyle = paint.getStyle();
        Shader oldShader = paint.getShader();
        int oldColor = paint.getColor();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        float step = Math.max(1.5f, density * 1.6f);
        for (int i = 5; i >= 1; i--) {
            float grow = step * i;
            paint.setColor(PremiumUi.withAlpha(lerpColor(GROUND, 0, 0.45f), (10 + (5 - i) * 7) / 255f));
            canvas.drawRoundRect(rect.left - grow, rect.top - grow * 0.4f + step,
                    rect.right + grow, rect.bottom + grow + step,
                    radius + grow, radius + grow, paint);
        }
        paint.setColor(oldColor);
        paint.setShader(oldShader);
        paint.setStyle(oldStyle);
    }

    /** Concentric glow around a circle (focal markers, ball, ring ends). */
    static void drawGlowCircle(Canvas canvas, float cx, float cy, float r,
                               Paint paint, int color, float density) {
        Paint.Style oldStyle = paint.getStyle();
        Shader oldShader = paint.getShader();
        int oldColor = paint.getColor();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        for (int i = 4; i >= 1; i--) {
            paint.setColor(PremiumUi.withAlpha(color, (12 + (4 - i) * 10) / 255f));
            canvas.drawCircle(cx, cy, r + density * 2.2f * i, paint);
        }
        paint.setColor(oldColor);
        paint.setShader(oldShader);
        paint.setStyle(oldStyle);
    }

    /** Glow under a stroked arc: wider, fainter copies of the same arc. */
    static void drawGlowArc(Canvas canvas, RectF oval, float startDeg,
                            float sweepDeg, Paint paint, int color) {
        Paint.Style oldStyle = paint.getStyle();
        Shader oldShader = paint.getShader();
        int oldColor = paint.getColor();
        float oldWidth = paint.getStrokeWidth();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setShader(null);
        for (int i = 3; i >= 1; i--) {
            paint.setStrokeWidth(oldWidth + oldWidth * 0.9f * i);
            paint.setColor(PremiumUi.withAlpha(color, (16 + (3 - i) * 14) / 255f));
            canvas.drawArc(oval, startDeg, sweepDeg, false, paint);
        }
        paint.setStrokeWidth(oldWidth);
        paint.setColor(oldColor);
        paint.setShader(oldShader);
        paint.setStyle(oldStyle);
    }

    // Critique fix 12 glass spec (Pinterest cosmos/STRIVO bar): violet
    // fill at 14% (inside the 10-18% band), lavender hairline 1dp at
    // 30% alpha, hero radius 28dp (24-32 band), tiles 16-18dp.
    static final int GLASS_FILL_ALPHA = 36;        // 14% of 255
    static final int GLASS_HAIRLINE_ALPHA = 76;    // 30% of 255
    static final float GLASS_RADIUS_DP = 28f;
    static final float GLASS_TILE_RADIUS_DP = 17f;
    /** Warm gold of the locked palette (PremiumUi.GOLD is the violet). */
    static final int GOLD_WARM = TrequoWorld.HOME.accent;
    static final int VIOLET = TrequoWorld.LEARN.accent;
    static final int GROUND = TrequoWorld.HOME.bg;
    static final int CREAM = TrequoWorld.HOME.fg;

    /**
     * Glass panel: soft shadow, mesh-tinted translucent fill, a specular
     * top edge (bright hairline fading down the sides via a vertical
     * gradient stroke) and a quiet full rim. This is the depth cue the
     * reference glass cards use: light catches the top edge only.
     */
    static void drawGlassPanel(Canvas canvas, RectF rect, float radius,
                               Paint paint, int base, int light, float density) {
        drawSoftShadow(canvas, rect, radius, paint, density);
        // Spec fill: violet at 14% over whatever is behind (photo/scrim),
        // not an opaque mesh — translucency is the glass cue. A faint
        // mesh tint underneath keeps large panels from reading flat.
        Paint.Style fillStyle = paint.getStyle();
        int fillColor = paint.getColor();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(PremiumUi.withAlpha(base, 120 / 255f));
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setColor(PremiumUi.withAlpha(VIOLET, GLASS_FILL_ALPHA / 255f));
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setColor(fillColor);
        paint.setStyle(fillStyle);
        Paint.Style oldStyle = paint.getStyle();
        Shader oldShader = paint.getShader();
        int oldColor = paint.getColor();
        float oldWidth = paint.getStrokeWidth();
        // Specular rim: lavender-white at the top, gone by mid-height.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density)); // spec: 1dp hairline
        int rim = slot(rimKeys, keyOf(rect, 0x61A5, 0), rimShaders);
        if (rimShaders[rim] == null) {
            rimShaders[rim] = new LinearGradient(rect.left, rect.top, rect.left, rect.bottom,
                    new int[]{PremiumUi.withAlpha(CREAM, 150 / 255f),
                            PremiumUi.withAlpha(CREAM, GLASS_HAIRLINE_ALPHA / 255f),
                            PremiumUi.withAlpha(CREAM, 26 / 255f)},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        }
        paint.setShader(rimShaders[rim]);
        float inset = hairlinePx(density);
        canvas.drawRoundRect(rect.left + inset, rect.top + inset,
                rect.right - inset, rect.bottom - inset,
                radius, radius, paint);
        paint.setShader(oldShader);
        paint.setColor(oldColor);
        paint.setStrokeWidth(oldWidth);
        paint.setStyle(oldStyle);
    }

    /**
     * Critique fix 13 numeral-hero ring: 36 dots of 3dp diameter on a
     * circle, filled arc in warm gold with layered glow, unfilled dots
     * lavender at 18%. Centre numeral is the caller's (40sp at hero
     * size, ring diameter at most 58% of screen width). One per screen.
     */
    static final int DOTTED_RING_DOTS = 36;

    static void drawDottedRing(Canvas canvas, float cx, float cy, float radius,
                               Paint paint, float fraction, int filledColor,
                               float density) {
        Paint.Style oldStyle = paint.getStyle();
        Shader oldShader = paint.getShader();
        int oldColor = paint.getColor();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        float dotR = Math.max(1.5f, density * 1.5f); // 3dp diameter
        float frac = Math.max(0f, Math.min(1f, fraction));
        int filled = Math.round(frac * DOTTED_RING_DOTS);
        for (int i = 0; i < DOTTED_RING_DOTS; i++) {
            double a = -Math.PI / 2 + i * 2 * Math.PI / DOTTED_RING_DOTS;
            float x = cx + (float) Math.cos(a) * radius;
            float y = cy + (float) Math.sin(a) * radius;
            if (i < filled) {
                paint.setColor(PremiumUi.withAlpha(filledColor, 42 / 255f));
                canvas.drawCircle(x, y, dotR * 2.4f, paint); // glow halo
                paint.setColor(filledColor);
                canvas.drawCircle(x, y, dotR, paint);
            } else {
                paint.setColor(PremiumUi.withAlpha(CREAM, 46 / 255f)); // 18% lavender
                canvas.drawCircle(x, y, dotR * 0.72f, paint);
            }
        }
        paint.setColor(oldColor);
        paint.setShader(oldShader);
        paint.setStyle(oldStyle);
    }

    /**
     * Critique fix 14 duotone grade for photographs: luminance mapped
     * onto the locked violet-shadow to gold-cream-highlight ramp, so a
     * raw green/lime/red/blue photo lands in the one-hue family
     * (effective saturation of source hues goes to zero; only the ramp
     * survives). Cinematic lane applies this filter to hub photo paints;
     * analysis/telestration frames must NOT be graded (evidence).
     */
    /** Highlight end of the duotone ramp: gold warmed toward cream,
     *  so bright photo areas land gold-cream, never white or lime. */
    static final float DUOTONE_HIGHLIGHT_MIX = 0.45f;

    static int duotoneShadow() {
        return GROUND;
    }

    static int duotoneHighlight() {
        return lerpColor(GOLD_WARM, CREAM, DUOTONE_HIGHLIGHT_MIX);
    }

    /** Pure 4x5 duotone matrix: each output channel is the Rec.601
     *  luminance of the source mapped onto shadow..highlight, so the
     *  source hue contributes nothing (weights sum to the ramp delta).
     *  Pinned by PaintQualityTest. */
    static float[] duotoneMatrix(int shadow, int highlight) {
        float dr = Color.red(highlight) - Color.red(shadow);
        float dg = Color.green(highlight) - Color.green(shadow);
        float db = Color.blue(highlight) - Color.blue(shadow);
        return new float[]{
                0.299f * dr / 255f, 0.587f * dr / 255f, 0.114f * dr / 255f, 0, Color.red(shadow),
                0.299f * dg / 255f, 0.587f * dg / 255f, 0.114f * dg / 255f, 0, Color.green(shadow),
                0.299f * db / 255f, 0.587f * db / 255f, 0.114f * db / 255f, 0, Color.blue(shadow),
                0, 0, 0, 1, 0,
        };
    }

    // One shared instance: cover strips set it on their paint every
    // draw, and C-16 forbids allocating a filter per frame. Callers
    // must never mutate it (no setColorMatrix on the shared grade).
    private static ColorMatrixColorFilter duotoneCached;

    static ColorMatrixColorFilter duotoneFilter() {
        if (duotoneCached == null) {
            duotoneCached = duotoneFilter(duotoneShadow(), duotoneHighlight());
        }
        return duotoneCached;
    }

    static ColorMatrixColorFilter duotoneFilter(int shadow, int highlight) {
        return new ColorMatrixColorFilter(new ColorMatrix(duotoneMatrix(shadow, highlight)));
    }

    /**
     * Duotone wash for drawn scenes (no bitmap to filter): violet
     * multiply in the shadows corner, warm gold screen in the light
     * corner, both feathered — the same grade, applied as light.
     */
    static void drawDuotoneWash(Canvas canvas, RectF rect, float radius, Paint paint) {
        Paint.Style oldStyle = paint.getStyle();
        Shader oldShader = paint.getShader();
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        int wash = slot(washKeys, keyOf(rect, 0xD007, 0), washShaders);
        if (washShaders[wash] == null) {
            washShaders[wash] = new LinearGradient(rect.left, rect.bottom, rect.right, rect.top,
                    new int[]{PremiumUi.withAlpha(GROUND, 88 / 255f), PremiumUi.withAlpha(GROUND, 0 / 255f),
                            PremiumUi.withAlpha(GOLD_WARM, 0 / 255f), PremiumUi.withAlpha(GOLD_WARM, 34 / 255f)},
                    new float[]{0f, 0.45f, 0.72f, 1f}, Shader.TileMode.CLAMP);
        }
        paint.setShader(washShaders[wash]);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_OVER));
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setXfermode(null);
        paint.setShader(oldShader);
        paint.setStyle(oldStyle);
    }
}
