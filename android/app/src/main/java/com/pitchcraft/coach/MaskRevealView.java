package com.pitchcraft.coach;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.widget.FrameLayout;

/**
 * Foreground shape that actually occludes and uncovers content (Qatar hero
 * swaps, Reel chapter reveals) via an animated mask -- never a whole-view
 * opacity fade. The incoming image is uncovered through the moving mask
 * edge while rails and controls outside this view stay anchored and
 * legible. The edge is feathered (MotionTokens.MASK_FEATHER_DP, centred on
 * the hard-edge position) like the reference cloud/architecture
 * foreground: children are drawn into a layer and kept through a DST_IN
 * alpha gradient, so the boundary is a soft occlusion front, not a
 * guillotine clip. Fraction-driven so scrub, cancel and exact reverse all
 * work from the current position; settled fractions draw directly with
 * no layer.
 */
final class MaskRevealView extends FrameLayout {
    enum Direction { LEFT_TO_RIGHT, RIGHT_TO_LEFT, BOTTOM_TO_TOP, DIAGONAL_UP }

    private Direction direction = Direction.LEFT_TO_RIGHT;
    private int featherDpOverride = -1; // -1 = token feather, 0 = hard occlusion edge
    private float fraction = 1f; // 1 = fully revealed (settled)
    private ValueAnimator animator;
    private int animatorGeneration;
    private Runnable pendingDone;
    private final RectF rect = new RectF();
    private final Paint maskPaint = new Paint();
    { maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN)); }

    MaskRevealView(Context context) {
        super(context);
        setWillNotDraw(false);
        // The mask itself is decoration; IMPORTANT_NO (not NO_HIDE_DESCENDANTS)
        // skips only this container, children keep their own semantics.
        TrequoA11y.decorative(this);
    }

    void setDirection(Direction d) { direction = d; invalidate(); }
    float fraction() { return fraction; }

    void setFraction(float f) {
        fraction = MotionTokens.clamp01(f);
        invalidate();
    }

    void reveal(int tokenMs, Runnable onDone) {
        animateTo(1f, tokenMs, onDone);
    }

    /** Reveal after a start delay (TypeCadence stagger); feather width in dp. */
    void revealDelayed(int tokenMs, long delayMs, int featherDp, Runnable onDone) {
        featherDpOverride = featherDp;
        animateTo(1f, tokenMs, delayMs, onDone);
    }

    void conceal(int tokenMs, Runnable onDone) {
        animateTo(0f, tokenMs, onDone);
    }

    void animateTo(float target, int tokenMs, Runnable onDone) {
        animateTo(target, tokenMs, 0L, onDone);
    }

    void animateTo(float target, int tokenMs, long delayMs, Runnable onDone) {
        cancel();
        final int gen = ++animatorGeneration;
        pendingDone = onDone;
        long duration = MotionTokens.scaledMs(getContext(), tokenMs);
        if (duration <= 0) { // system animations off: stepped end state
            setFraction(target);
            if (onDone != null) onDone.run();
            return;
        }
        float from = fraction;
        animator = ValueAnimator.ofFloat(from, target);
        animator.setDuration(Math.max(1L, Math.round(duration * Math.abs(target - from))));
        animator.setStartDelay(delayMs);
        animator.setInterpolator(MotionTokens.EASE_IN_OUT);
        animator.addUpdateListener(a -> {
            if (gen == animatorGeneration) setFraction((Float) a.getAnimatedValue());
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (gen != animatorGeneration) return; // cancel fires end too
                animator = null;
                Runnable done = pendingDone;
                pendingDone = null;
                if (done != null) done.run();
            }
        });
        animator.start();
    }

    void cancel() {
        animatorGeneration++;
        pendingDone = null;
        if (animator != null) {
            ValueAnimator a = animator;
            animator = null;
            a.removeAllUpdateListeners();
            a.removeAllListeners();
            a.cancel();
        }
    }

    @Override protected void onDetachedFromWindow() {
        cancel(); // never fire onDone after detach
        super.onDetachedFromWindow();
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || fraction >= 1f) { super.dispatchDraw(canvas); return; }
        if (fraction <= 0f) return; // fully occluded
        float feather = (featherDpOverride >= 0 ? featherDpOverride : MotionTokens.MASK_FEATHER_DP)
                * getResources().getDisplayMetrics().density;
        if (feather <= 0f) {
            // Hard occlusion (Awwwards type/data): the silhouette edge
            // uncovers with no feather band and no alpha ramp.
            int save = canvas.save();
            switch (direction) {
                case RIGHT_TO_LEFT:
                    canvas.clipRect(w * (1f - fraction), 0, w, h); break;
                case BOTTOM_TO_TOP:
                    canvas.clipRect(0, h * (1f - fraction), w, h); break;
                case DIAGONAL_UP: {
                    android.graphics.Path p = new android.graphics.Path();
                    float edge = w * fraction;
                    p.moveTo(0, h); p.lineTo(edge, h);
                    p.lineTo(edge + w * 0.25f, 0); p.lineTo(0, 0); p.close();
                    canvas.clipPath(p); break;
                }
                case LEFT_TO_RIGHT:
                default:
                    canvas.clipRect(0, 0, w * fraction, h); break;
            }
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
            return;
        }
        // Gradient axis: opaque at the revealed side of the feather band,
        // transparent at the occluded side, band centred on the edge the
        // old hard clip used (mean revealed area unchanged).
        float x0, y0, x1, y1;
        switch (direction) {
            case RIGHT_TO_LEFT: {
                float edge = w * (1f - fraction);
                x0 = edge + feather / 2f; y0 = 0; x1 = edge - feather / 2f; y1 = 0;
                break;
            }
            case BOTTOM_TO_TOP: {
                float edge = h * (1f - fraction);
                x0 = 0; y0 = edge + feather / 2f; x1 = 0; y1 = edge - feather / 2f;
                break;
            }
            case DIAGONAL_UP: {
                // Gradient axis is normal to the slanted edge (bottom
                // edge -> top edge offset by 0.25w), centred on its
                // midpoint, so alpha varies across the edge, not along it.
                float edge = w * fraction;
                float mx = edge + w * 0.125f, my = h / 2f;
                float nx = h, ny = w * 0.25f;
                float len = (float) Math.hypot(nx, ny);
                nx = nx / len * feather / 2f; ny = ny / len * feather / 2f;
                x0 = mx - nx; y0 = my - ny; x1 = mx + nx; y1 = my + ny;
                break;
            }
            case LEFT_TO_RIGHT:
            default: {
                float edge = w * fraction;
                x0 = edge - feather / 2f; y0 = 0; x1 = edge + feather / 2f; y1 = 0;
                break;
            }
        }
        rect.set(0, 0, w, h);
        int layer = canvas.saveLayer(rect, null);
        super.dispatchDraw(canvas);
        maskPaint.setShader(new LinearGradient(x0, y0, x1, y1,
                PremiumUi.WHITE, PremiumUi.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, maskPaint);
        maskPaint.setShader(null);
        canvas.restoreToCount(layer);
    }
}
