package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/**
 * Settled-frame foreground occluder (Qatar architecture/cloud,
 * Awwwards subject silhouette): a page-ground foreground shape drawn
 * OVER the settled display type, so the headline sits behind the
 * world in the held frame -- not only transiently inside the swap
 * mask. The mound overlaps the lower {@link #DEPTH_FRACTION} of
 * the cap height across a plateau around {@code peakX}; the valley
 * melts into the page ground at the hero foot, where the scrim
 * already lands opaque.
 *
 * The plateau is the measured fix (VIDEO-REMEASURE 2026-12-21): the
 * old single-point peak was above headline-bottom height for only
 * ~7.9% of the width (curve maths on the 230dp Home occluder), and
 * feathered into the same ground colour the scrim lands on, so in
 * settled pixels it read as scrim foot, not as a foreground mass
 * occluding type. The plateau holds peak depth across
 * {@code 2 * PLATEAU_HALF_FRACTION} of the width and a faint rim
 * lightened from the ground colour traces its top edge, so the
 * silhouette reads against photo and type alike. Depth is
 * unchanged: legibility keeps the upper two thirds of the cap.
 * The rim is full-strength only across the plateau and fades to
 * zero through the shoulders into the valley (run-888 Learn
 * settle: the unfaded rim measured luminance ~86-89 across the
 * full width, valley edges at x 3%/97% included, over ground at
 * ~15 -- a light contour line spanning the frame, so the valley
 * never melted and the foreground read as a drawn hill outline,
 * not a Qatar architecture/cloud mass).
 *
 * Qatar surfaces pass the cloud feather (MASK_FEATHER_DP); Awwwards
 * passes 0 (hard silhouette edge, TYPE_FEATHER_DP). Decorative and
 * pointer-transparent: chrome/CTA layers are added above it and stay
 * anchored and legible; TalkBack never stops here (the type beneath
 * keeps its own semantics).
 */
final class SettledOccluderView extends View {
    /** Peak overlap into the cap height: lower third of the glyphs. */
    static final float DEPTH_FRACTION = 0.30f;
    /** Valley height as a fraction of the occluder view height. */
    static final float VALLEY_FRACTION = 0.45f;
    /** Half-width of the peak-depth plateau, as a width fraction. */
    static final float PLATEAU_HALF_FRACTION = 0.14f;
    /** Headroom above the plateau as a height fraction. The plateau
     *  used to sit on the view's top edge: a dead-flat horizontal
     *  slice (feather clipped by the view bounds) that cut headline
     *  descenders like a glyph clip instead of reading as a
     *  foreground mass (renders-931, "game" g). Headroom lets the
     *  plateau bow and the cloud feather fall off above it. */
    static final float HEADROOM_FRACTION = 0.095f;
    /** Plateau bow as a height fraction: the foreground edge rises
     *  toward the peak centre, so occlusion depth varies across the
     *  headline like architecture/cloud, never a straight cut. */
    // Cycle 3 (renders-943): 0.045 bow rose only ~6dp across the
    // plateau, so with the 24dp cloud feather the edge still read
    // as a flat horizontal slice through "game". 0.105 rose ~14dp
    // at the centre. Cycle 4 (renders-950): that peak sliced the
    // headline at ~60% dim; 0.09 (~11.5dp rise on the 256dp home
    // occluder) still varies occlusion depth across glyphs like a
    // foreground mass without eating the cap, and the bow peak +
    // feather stay inside the headroom, never view-clipped.
    static final float BOW_FRACTION = 0.09f;
    /** Rim stroke width; run-859 settled frames read rimless at 1.5dp. */
    static final float RIM_STROKE_DP = 2.5f;
    /** Rim alpha; 110 over the scrim foot was not discernible. */
    static final int RIM_ALPHA = 175;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float peakX;
    private final int featherDp;
    private final int rimRgb;

    /** Tools/preview entry point: empty-data state, same as a freshly built view with no content yet. */
    SettledOccluderView(Context c) { this(c, 0, 0f, 0); }

    SettledOccluderView(Context context, int groundColor, float peakX,
                        int featherDp) {
        super(context);
        this.peakX = Math.max(0.05f, Math.min(0.95f, peakX));
        this.featherDp = Math.max(0, featherDp);
        float density = getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(groundColor);
        // Rim: ground colour lightened toward white, translucent, so
        // the foreground edge separates from the scrim foot it melts
        // into below. Derived from the caller's ground, no new hue.
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(Math.max(1f, RIM_STROKE_DP * density));
        rimPaint.setStrokeCap(Paint.Cap.ROUND);
        rimRgb = rimColor(groundColor) & PremiumUi.RGB_MASK;
        rimPaint.setColor(rimColor(groundColor));
        if (this.featherDp > 0) {
            // Feathered cloud edge needs software rendering on device.
            setLayerType(LAYER_TYPE_SOFTWARE, null);
            BlurMaskFilter feather = new BlurMaskFilter(
                    this.featherDp * density / 2f, BlurMaskFilter.Blur.NORMAL);
            paint.setMaskFilter(feather);
            // Rim blur is capped, not proportional: at the Qatar
            // cloud feather (24dp) even feather/4 = 6dp of blur on
            // a 2.5dp stroke dissolved the edge line into the mass,
            // so the settled Home occluder read as a rim-faint blob
            // (run-867) while the feather-0 Analyse rim at the same
            // alpha/stroke read clearly. Alpha was never the gap;
            // blur was. The fill keeps the full cloud feather.
            float rimBlur = rimBlurDp(this.featherDp);
            if (rimBlur > 0f) {
                rimPaint.setMaskFilter(new BlurMaskFilter(
                        rimBlur * density, BlurMaskFilter.Blur.NORMAL));
            }
        }
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setContentDescription(null);
    }

    private static int lighten(int channel) {
        return channel + Math.round((255 - channel) * 0.62f);
    }

    /** Rim colour for a ground colour: lightened, translucent.
     *  Pure bit arithmetic, no android.graphics.Color calls, so
     *  the plain-JVM unit test can pin it. */
    static int rimColor(int groundColor) {
        return (RIM_ALPHA << 24)
                | (lighten((groundColor >> 16) & 0xFF) << 16)
                | (lighten((groundColor >> 8) & 0xFF) << 8)
                | lighten(groundColor & 0xFF);
    }

    /** Rim blur radius in dp for a fill feather in dp: a trace of
     *  the feather, capped below the stroke width so the rim line
     *  survives at cloud feather. Pure. */
    static float rimBlurDp(int featherDp) {
        if (featherDp <= 0) return 0f;
        return Math.min(2f, featherDp / 8f);
    }

    /** Whether the rim traces sloping shoulders. Feathered Qatar
     *  cloud needs full trace; hard Awwwards edge (feather 0) rim
     *  slopes struck through story type (run-888 analyse), so there
     *  rim marks only plateau cut. Pure. */
    static boolean rimTracesSlopes(int featherDp) {
        return featherDp > 0;
    }

    /** Plateau edge height from the view top, height fraction. Pure. */
    static float plateauYFraction() {
        return HEADROOM_FRACTION;
    }

    /** Bow rise at the peak centre for an occluder height in dp:
     *  half the quadratic control offset. Pure. */
    static float bowRiseDp(float heightDp) {
        return heightDp * BOW_FRACTION / 2f;
    }

    /** Effective plateau depth above the view foot in dp (height
     *  minus headroom, plus bow at the centre). Pure. */
    static float plateauDepthDp(float heightDp) {
        return heightDp * (1f - HEADROOM_FRACTION)
                + bowRiseDp(heightDp);
    }

    /** Occlusion depth in dp for a cap height in dp. Pure. */
    static float depthDp(float capDp) {
        return capDp * DEPTH_FRACTION;
    }

    /** Peak x in px for a view width. Pure. */
    float peakXPx(float widthPx) {
        return widthPx * peakX;
    }

    /** Left edge of the peak-depth plateau, width fraction. Pure. */
    static float plateauLeft(float peakX) {
        return Math.max(0.02f, peakX - PLATEAU_HALF_FRACTION);
    }

    /** Right edge of the peak-depth plateau, width fraction. Pure. */
    static float plateauRight(float peakX) {
        return Math.min(0.98f, peakX + PLATEAU_HALF_FRACTION);
    }

    /** Plateau width as a width fraction. Pure. */
    static float plateauWidth(float peakX) {
        return plateauRight(peakX) - plateauLeft(peakX);
    }

    /** Rim strength (0..1 of RIM_ALPHA) at a width fraction: full
     *  across the plateau, fading linearly through each shoulder
     *  to zero at the frame edges, where the edge curve reaches
     *  valley height for every peak -- so the silhouette line
     *  exists only where the foreground mass actually rises, and
     *  an off-centre peak (EditorialUi 0.72, plateau 0.58..0.86)
     *  fades over its long left shoulder and short right one
     *  alike. Pure. */
    static float rimAlphaAt(float xFraction, float peakX) {
        float x = Math.max(0f, Math.min(1f, xFraction));
        float left = plateauLeft(peakX);
        float right = plateauRight(peakX);
        if (x < left) return x / left;
        if (x > right) return (1f - x) / (1f - right);
        return 1f;
    }

    private final Path drawScratch_edge = new Path();
    private final Path drawScratch_p = new Path();
    private final Path drawScratch_cut = new Path();  // C-16: hoisted out of onDraw (solve-partials 2026-12-22)
    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0) return;
        // Rim gradient along the edge: alpha follows rimAlphaAt, so
        // the line dies into the valley instead of contouring the
        // full frame width. Stops are the fade/plateau boundaries,
        // kept strictly increasing for the shader.
        float left = w * plateauLeft(peakX);
        float right = w * plateauRight(peakX);
        float[] candidates = {0f, left, right, 1f};
        java.util.ArrayList<Float> stops = new java.util.ArrayList<>();
        for (float c : candidates) {
            if (stops.isEmpty() || c > stops.get(stops.size() - 1) + 0.001f) {
                stops.add(c);
            }
        }
        if (stops.get(stops.size() - 1) < 1f) {
            stops.set(stops.size() - 1, 1f);
        }
        int[] rimColors = new int[stops.size()];
        float[] rimStops = new float[stops.size()];
        for (int i = 0; i < stops.size(); i++) {
            rimStops[i] = stops.get(i);
            int alpha = Math.round(RIM_ALPHA * rimAlphaAt(rimStops[i], peakX));
            rimColors[i] = (alpha << 24) | rimRgb;
        }
        rimPaint.setShader(new LinearGradient(0f, 0f, w, 0f,
                rimColors, rimStops, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float left = w * plateauLeft(peakX);
        float right = w * plateauRight(peakX);
        float valleyY = h * (1f - VALLEY_FRACTION);
        float plateauY = h * HEADROOM_FRACTION;
        // Foreground silhouette: rises from the valley at both edges
        // to a bowed peak-depth plateau (architecture shoulder /
        // subject mass), then falls back; everything below the curve
        // is page ground. The plateau bows up toward the peak centre
        // inside the headroom, so the edge crosses type at varying
        // depth -- a foreground in front of the headline, not a
        // flat glyph clip -- and the feather is never clipped by
        // the view top.
        Path edge = drawScratch_edge; edge.reset();
        edge.moveTo(0f, valleyY);
        edge.cubicTo(w * 0.18f, valleyY, left - w * 0.16f,
                plateauY + h * 0.28f, left, plateauY);
        edge.quadTo(w * peakX, plateauY - 2f * bowRiseDp(h),
                right, plateauY);
        edge.cubicTo(right + w * 0.10f, plateauY + h * 0.30f,
                w * 0.86f, valleyY, w, valleyY);
        Path p = drawScratch_p; p.set(edge);
        p.lineTo(w, h);
        p.lineTo(0f, h);
        p.close();
        canvas.drawPath(p, paint);
        // Rim gradient shader is built in onSizeChanged: peak/colour are
        // final and only the width varies.
        if (rimTracesSlopes(featherDp)) {
            canvas.drawPath(edge, rimPaint);
        } else {
            // Hard edge: rim marks only the bowed plateau cut.
            Path cut = drawScratch_cut; cut.reset();
            cut.moveTo(left, h * HEADROOM_FRACTION);
            cut.quadTo(w * peakX,
                    plateauY - 2f * bowRiseDp(h),
                    right, h * HEADROOM_FRACTION);
            canvas.drawPath(cut, rimPaint);
        }
    }
}
