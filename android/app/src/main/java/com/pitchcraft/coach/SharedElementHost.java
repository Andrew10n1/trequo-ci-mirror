package com.pitchcraft.coach;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.MotionEvent;
import android.view.View;

/**
 * Overlay that owns the single shared cover during a same-object
 * transition (Netflix cover -> reader opener, exact reverse on Back).
 * The tapped cover grows from its exact strip bounds and the same crop
 * becomes the reader surface; the focused cover is hidden in the strip
 * while this host draws it, so there is never a duplicate image.
 *
 * Photo covers are centre-cropped with the crop scale interpolated
 * geometrically (crop widens, subject does not centre-zoom — the
 * measured Netflix grammar). The bottom scrim and cover
 * title/subtitle/progress are drawn at cover geometry and occluded by a
 * moving feathered edge (MotionTokens.COPY_FEATHER_DP, DST_IN gradient
 * centred on the old hard clip) as the reader copy takes over
 * (Qatar/Reel soft occlusion, not an alpha fade of the image). A
 * typographic cover (flagged-photo
 * track, bitmap null) expands its raised surface with the giant track
 * number; no substitute photo is ever drawn.
 *
 * Coordinates are host space; callers convert screen bounds via
 * getLocationOnScreen. Touches are swallowed while visible so a rapid
 * second tap cannot queue a competing navigation; Back reverses from
 * the current fraction without a snap.
 */
final class SharedElementHost extends View {
    interface FractionListener { void onFraction(float fraction); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    // Unit scrim gradient, stretched per frame via its local matrix.
    private final LinearGradient scrimShader = new LinearGradient(0, 0, 0, 1,
            PremiumUi.TRANSPARENT, PremiumUi.BLACK_90, Shader.TileMode.CLAMP);
    private final android.graphics.Matrix scrimMatrix = new android.graphics.Matrix();
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Rect src = new Rect();
    private final Path clipPath = new Path();
    private final RectF roundRect = new RectF();
    private final RectF dst = new RectF();
    private final Paint maskPaint = new Paint();
    { maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN)); }

    private ReaderExpand.Snapshot snapshot;
    private Rect fromRect;
    private Rect toRect;
    private float fraction = 0f;
    private ValueAnimator animator;
    private FractionListener fractionListener;
    private Runnable doneListener;
    private boolean finished = true;
    /** Reverse journey: cover copy is occluded at the reader end and
     *  uncovered as the card lands (forward is the opposite). */
    private boolean copyRevealsOnLand = false;
    /** Gallery scatter amount (0 through expand + enter gap). */
    private float galleryScatter = 0f;
    /** This runTo is a forward gallery journey (related stills +
     *  hold), so the black backdrop and selected-still shrink
     *  apply; plain expands and Back reverse never get them. */
    private boolean galleryJourney = false;

    SharedElementHost(Context context) {
        super(context);
        // Decorative transition overlay: it blocks touches while a cover
        // flies (setClickable in begin) but must never be a TalkBack stop —
        // the destination surface speaks for itself once it lands.
        TrequoA11y.decorative(this);
        setVisibility(GONE);
    }

    void begin(ReaderExpand.Snapshot snap, Rect sourceBounds) {
        begin(snap, sourceBounds, false);
    }

    void begin(ReaderExpand.Snapshot snap, Rect sourceBounds,
               boolean reverseJourney) {
        cancelAnimator();
        snapshot = snap;
        copyRevealsOnLand = reverseJourney;
        fromRect = new Rect(sourceBounds);
        toRect = new Rect(sourceBounds);
        fraction = 0f;
        galleryScatter = 0f;
        galleryJourney = false;
        finished = false;
        setClickable(true);
        setVisibility(VISIBLE);
        invalidate();
    }

    void begin(Bitmap bitmap, Rect sourceBounds) {
        begin(new ReaderExpand.Snapshot(bitmap, 0, "", "", "", 0f), sourceBounds);
    }

    Rect currentBounds() {
        if (fromRect == null) return new Rect();
        // fraction is already the eased bounds fraction (the animator
        // carries the single ease); easing again here was double-easing.
        return ReaderExpand.interpolate(fromRect, toRect, fraction);
    }

    private int animatorGeneration;

    float fraction() { return fraction; }
    boolean active() { return !finished && getVisibility() == VISIBLE; }

    /**
     * Animate fraction 0 -> 1 over the token (system animator scale
     * honoured; 0 = stepped end state, same destination). The fraction
     * listener runs every frame so strip neighbours displace in sync
     * and the caller can swap pages at the swap fraction.
     */
    void animateTo(Rect targetBounds, int tokenMs,
                   FractionListener onFraction, Runnable onDone) {
        toRect = new Rect(targetBounds);
        fractionListener = onFraction;
        doneListener = onDone;
        runTo(1f, MotionTokens.scaledMs(getContext(), tokenMs));
    }

    void animateTo(Rect targetBounds, int tokenMs, Runnable onDone) {
        animateTo(targetBounds, tokenMs, null, onDone);
    }

    /**
     * Replace the destination mid-flight (predicted reader rect -> real
     * opener bounds after the page swap) without restarting the
     * animator: fraction and remaining duration are preserved, so the
     * settle has no hitch or re-ease.
     */
    void retarget(Rect targetBounds) {
        if (targetBounds != null) {
            toRect = new Rect(targetBounds);
            invalidate();
        }
    }

    /** Mid-expand rapid Back: reverse from the current fraction over a
     *  proportional duration, landing exactly on the origin bounds. */
    void reverse(int tokenMs, FractionListener onFraction, Runnable onDone) {
        fractionListener = onFraction;
        doneListener = onDone;
        long scaled = MotionTokens.scaledMs(getContext(), tokenMs);
        runTo(0f, ReaderExpand.reverseDurationMs(scaled, fraction));
    }

    void reverse(int tokenMs, Runnable onDone) {
        reverse(tokenMs, null, onDone);
    }

    private void runTo(float target, long durationMs) {
        cancelAnimator();
        final int gen = ++animatorGeneration;
        if (durationMs <= 0) {
            fraction = target;
            if (fractionListener != null) fractionListener.onFraction(fraction);
            invalidate();
            fireDone();
            return;
        }
        float from = fraction;
        // Netflix gallery hold on forward expand with related stills:
        // total = expand + 2.1s hold (final 450ms is the settle),
        // through ReaderExpand.galleryHoldFraction (plateau 0.80).
        // Hold/settle scale with the expand duration (animator scale:
        // durationMs is already scaled, hold/settle follow its ratio
        // to the token instead of running unscaled). No hold and no
        // scatter on the Back reverse journey (copyRevealsOnLand).
        boolean galleryHold = target == 1f && from == 0f && !copyRevealsOnLand
                && snapshot != null && snapshot.related != null && !snapshot.related.isEmpty();
        long holdMs = Math.round(MotionTokens.GALLERY_HOLD_MS * durationMs
                / (float) MotionTokens.READER_EXPAND_MS);
        long enterMs = Math.round(MotionTokens.GALLERY_ENTER_MS * durationMs
                / (float) MotionTokens.READER_EXPAND_MS);
        long settleMs = Math.round(ReaderExpand.GALLERY_SETTLE_MS * durationMs
                / (float) MotionTokens.READER_EXPAND_MS);
        long totalMs = galleryHold
                ? ReaderExpand.galleryTotalMs(durationMs, enterMs, holdMs)
                : durationMs;
        // Rapid Back mid-hold reverses through the gallery:
        // keep the backdrop/shrink and let them leave with the
        // fraction (below) instead of snapping to the reader
        // underlay in one frame. A reverse from the settled
        // reader (fraction 1, or a fresh begin) gets neither.
        boolean reverseThroughGallery = galleryJourney
                && target == 0f
                && from <= ReaderExpand.GALLERY_HOLD_FRACTION;
        // Ceiling: reversing out of the enter gap (scatter 0)
        // must not pop the stills in on the way back.
        final float reverseScatterCeiling =
                reverseThroughGallery ? galleryScatter : 0f;
        galleryScatter = reverseScatterCeiling;
        galleryJourney = galleryHold || reverseThroughGallery;
        animator = ValueAnimator.ofFloat(from, target);
        animator.setDuration(Math.max(1L,
                Math.round(totalMs * Math.abs(target - from))));
        // Single ease on the animator only. Forward: fast-attack
        // ease-out, bounds travel ~58% at 350ms of the 1000ms
        // token. Reverse (target < from, cycle 4): ease-in-out,
        // so Back starts soft off the reader instead of snapping
        // away under the forward curve's fast attack, and still
        // lands soft on the exact cover (no black return).
        animator.setInterpolator(target < from
                ? MotionTokens.EASE_IN_OUT
                : MotionTokens.EASE_OUT_QUAD);
        animator.addUpdateListener(a -> {
            if (gen != animatorGeneration) return; // cancelled/superseded
            fraction = galleryHold
                    ? ReaderExpand.galleryHoldFraction(a.getCurrentPlayTime(),
                            durationMs, enterMs, holdMs, settleMs)
                    : (Float) a.getAnimatedValue();
            galleryScatter = galleryHold
                    ? ReaderExpand.galleryScatterAmount(
                            a.getCurrentPlayTime(), durationMs, enterMs,
                            holdMs, settleMs)
                    : galleryJourney
                            ? Math.min(reverseScatterCeiling,
                                    ReaderExpand.galleryBackdropAmount(
                                            fraction, 1f, true))
                            : 0f;
            if (fractionListener != null) fractionListener.onFraction(fraction);
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                if (gen != animatorGeneration) return; // cancel fires end too
                animator = null;
                fireDone();
            }
            @Override public void onAnimationCancel(Animator a) {
                animator = null;
            }
        });
        animator.start();
    }

    private void fireDone() {
        Runnable done = doneListener;
        doneListener = null;
        if (done != null) done.run();
    }

    float cancel() {
        cancelAnimator();
        doneListener = null;
        fractionListener = null;
        return fraction;
    }

    private void cancelAnimator() {
        animatorGeneration++; // stale end/update callbacks become no-ops
        if (animator != null) {
            ValueAnimator a = animator;
            animator = null;
            a.removeAllUpdateListeners();
            a.removeAllListeners();
            a.cancel();
        }
    }

    /** Hide the overlay and hand the surface back to its destination.
     *  The bitmap is the strip cover's decode; it is not recycled here. */
    Bitmap finish() {
        cancelAnimator();
        doneListener = null;
        fractionListener = null;
        finished = true;
        galleryScatter = 0f;
        galleryJourney = false;
        Bitmap b = snapshot == null ? null : snapshot.bitmap;
        snapshot = null;
        setClickable(false);
        setVisibility(GONE);
        return b;
    }

    /** Accessibility click routes to any registered click listener, as stock View does;
     * this view's own touch model is handled in onTouchEvent below. */
    @Override public boolean performClick() { return super.performClick(); }

    // Touch-blocking overlay during the shared-element transition; there is
    // no click action to perform, touches are only swallowed while active.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        return active();
    }

    @Override protected void onDetachedFromWindow() {
        cancelAnimator();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (snapshot == null || fromRect == null || toRect == null) return;
        float e = fraction; // eased by the animator; do not ease again
        Rect r = ReaderExpand.interpolate(fromRect, toRect, e);
        if (r.width() <= 0 || r.height() <= 0) return;
        dst.set(r);
        float density = getResources().getDisplayMetrics().density;
        boolean photo = snapshot.photo();
        drawGalleryScatter(canvas, e, density);
        // The scatter pass reuses dst for its slots; restore the
        // selected surface bounds before drawing it. Without this
        // the selected cover was drawn into the last scatter slot
        // (centre 88%H) and clipped out by clipRect(r) entirely:
        // run-867 gallery t2500 showed the related stills and the
        // floating cover copy, but no selected image during the
        // hold. Same for the typographic surface below.
        // During the scatter hold the selected surface is one
        // still in the ring (shrunk left-of-centre), regrowing
        // to r as the scatter leaves; scatter 0 draws r exactly,
        // so expand, enter gap and the settled landing are
        // unchanged. Cover copy has occluded out by the plateau,
        // so it never draws at the shrunk geometry.
        float selScatter = galleryJourney ? galleryScatter : 0f;
        Rect draw = ReaderExpand.gallerySelectedRect(r, getWidth(),
                getHeight(), selScatter);
        dst.set(draw);
        // Gallery stills are posters on black: soft shadow, 12dp
        // corners and a hairline rim, all scaled by the scatter
        // amount so expand, enter gap and the settled landing
        // (radius 0, exact opener bounds) are unchanged. Glass
        // here is only that rim over imagery -- no fake
        // refraction, no chrome competing with the still.
        float corner = 12f * density * selScatter;
        if (selScatter > 0.01f) {
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.BLACK);
            paint.setAlpha(Math.round(150f * selScatter));
            roundRect.set(draw.left, draw.top + 10f * density,
                    draw.right, draw.bottom + 10f * density);
            canvas.drawRoundRect(roundRect, corner, corner, paint);
            paint.setAlpha(255);
        }
        canvas.save();
        if (corner > 0.5f) {
            clipPath.reset();
            roundRect.set(draw);
            clipPath.addRoundRect(roundRect, corner, corner,
                    Path.Direction.CW);
            canvas.clipPath(clipPath);
        } else {
            canvas.clipRect(draw);
        }
        if (photo) {
            Bitmap b = snapshot.bitmap;
            float scale = ReaderExpand.scaleAt(fromRect, toRect,
                    b.getWidth(), b.getHeight(), e);
            // Crop follows the DRAWN rect: during the gallery
            // aspect morph the crop narrows to poster aspect
            // instead of stretching the wide plateau crop.
            src.set(ReaderExpand.cropRect(draw, b.getWidth(),
                    b.getHeight(), scale));
            paint.setShader(null);
            paint.setAlpha(255);
            canvas.drawBitmap(b, src, dst, paint);
            // Bottom scrim exists for the cover copy; the copy
            // has occluded out by the gallery plateau, so the
            // scrim leaves with the scatter instead of leaving
            // the selected still's lower half near-black.
            scrimMatrix.setScale(1f, Math.max(1f, draw.height() * 0.55f));
            scrimMatrix.postTranslate(0f, draw.top + draw.height() * 0.45f);
            scrimShader.setLocalMatrix(scrimMatrix);
            paint.setShader(scrimShader);
            paint.setAlpha(Math.round(255f * (1f - selScatter)));
            canvas.drawRect(dst, paint);
            paint.setShader(null);
            paint.setAlpha(255);
        } else {
            paint.setShader(null);
            paint.setColor(TrequoTheme.SURFACE_RAISED);
            paint.setAlpha(255);
            canvas.drawRect(dst, paint);
            float exit = copyExit(e);
            if (exit < 1f) {
                int layer = beginFeatheredCopy(canvas, draw);
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextSize(64f * density);
                textPaint.setColor(TrequoTheme.TEXT_MUTED);
                textPaint.setAlpha(255);
                canvas.drawText(LearnCoverBinding.twoDigit(snapshot.num),
                        draw.left + 14f * density,
                        draw.top + 76f * density, textPaint);
                endFeatheredCopy(canvas, layer, draw, exit, density);
            }
        }
        drawCoverCopy(canvas, draw, e, density, photo);
        if (!copyRevealsOnLand && e >= 0.999f) {
            // Settled frame is never a blank rectangle: cover copy has
            // occluded out by fraction 1, so the opener title lands on
            // the photographic (or typographic) surface itself, as in
            // the Netflix detail settle. finish() then hands the same
            // surface to the reader page underneath.
            float pad = 14f * density;
            if (!photo) {
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextSize(64f * density);
                textPaint.setColor(TrequoTheme.TEXT_MUTED);
                textPaint.setAlpha(255);
                canvas.drawText(LearnCoverBinding.twoDigit(snapshot.num),
                        draw.left + pad, draw.top + 76f * density,
                        textPaint);
            }
            if (!snapshot.title.isEmpty()) {
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextSize(PremiumUi.TITLE_SP * density);
                textPaint.setColor(photo ? PremiumUi.WHITE : TrequoTheme.TEXT);
                textPaint.setAlpha(255);
                textPaint.setShadowLayer(6f * density, 0f, density, PremiumUi.BLACK_80);
                StaticLayout title = layout(snapshot.title,
                        Math.max(1f, draw.width() - pad * 2), 2);
                drawLayout(canvas, title, draw.left + pad,
                        draw.bottom - pad - title.getHeight());
                textPaint.clearShadowLayer();
            }
        }
        if (corner > 0.5f) {
            // Cycle 6 hierarchy: 2dp rim at alpha 150 against
            // the scatter hairline (1dp, alpha 22) and 0.28 dim
            // -- the selected still is the one bright edge, not
            // merely the largest of five near-equal rims.
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, 2f * density));
            paint.setColor(PremiumUi.WHITE);
            paint.setAlpha(Math.round(
                    ReaderExpand.SELECTED_RIM_ALPHA * selScatter));
            roundRect.set(draw.left + density,
                    draw.top + density,
                    draw.right - density,
                    draw.bottom - density);
            canvas.drawRoundRect(roundRect, corner, corner, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
        }
        canvas.restore();
        drawGalleryTitle(canvas, density);
    }

    /** Centred gallery title: during the scatter hold the track
     *  title sits centred in the ring on the black backdrop
     *  (reference gallery), arriving and leaving with the scatter
     *  amount so expand, enter gap and settle are unchanged. */
    private void drawGalleryTitle(Canvas canvas, float density) {
        float titleAlpha = galleryJourney
                ? ReaderExpand.galleryTitleAlpha(galleryScatter) : 0f;
        if (titleAlpha <= 0.01f || snapshot.title.isEmpty()) return;
        Rect zone = ReaderExpand.galleryTitleRect(getWidth(), getHeight());
        if (zone.width() <= 0) return;
        int a = Math.round(255f * titleAlpha);
        // Title anchor: a short gold tick on the
        // selected still's centre line (SELECTED_CX) above the
        // title zone, so the centred type reads as naming
        // that still. Decoration only, fades with the title.
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(PremiumUi.TIFO_GOLD);
        paint.setAlpha(a);
        float tickCx = ReaderExpand.SELECTED_CX * getWidth();
        canvas.drawRect(tickCx - 18f * density,
                zone.top - 14f * density,
                tickCx + 18f * density,
                zone.top - 11f * density, paint);
        paint.setAlpha(255);
        // Reverse affordance, honest form: the settled hold
        // showed no way back, but a drawn pill would fake a
        // button (this overlay blocks touches and has no tap
        // handler; wiring one is outside this lane). System
        // Back does reverse mid-hold (reverseThroughGallery),
        // so a plain kicker naming that gesture is true.
        // No pill/border, not a touch target, TalkBack
        // unchanged (host stays decorative); it fades with
        // the title, including the mid-hold reverse. Skipped
        // on short hosts where it would sit on
        // the selected still (its top is ~0.255H - 0.41W).
        if (!copyRevealsOnLand && getHeight() >= 680f * density) {
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextSize(PremiumUi.LABEL_SP * density);
            textPaint.setLetterSpacing(0.18f);
            textPaint.setTextAlign(Paint.Align.LEFT);
            textPaint.setColor(PremiumUi.WHITE);
            textPaint.setAlpha(Math.round(a * 0.75f));
            canvas.drawText("\u2039 BACK TO STRIP", 16f * density,
                    40f * density, textPaint);
            textPaint.setLetterSpacing(0f);
            textPaint.setAlpha(255);
        }
        // Serif display, the same EditorialUi face as the reader
        // headline this gallery hands over to (and the masthead):
        // the gallery is the one centred-title moment in the
        // journey, so it speaks in the editorial display voice,
        // not the cover card's sans. Subtitle stays sans below.
        textPaint.setTypeface(EditorialUi.display(getContext()));
        // 26sp/2 lines + subtitle fits the 0.10H title zone;
        // 30sp/3 lines overflowed it into the scatter slots.
        // No shadow: the title sits on the opaque near-black
        // gallery backdrop.
        textPaint.setTextSize(PremiumUi.HEADLINE_SP * density);
        textPaint.setColor(PremiumUi.WHITE);
        textPaint.setAlpha(a);
        StaticLayout title = StaticLayout.Builder.obtain(
                        snapshot.title, 0, snapshot.title.length(),
                        textPaint, zone.width())
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build();
        drawLayout(canvas, title, zone.left,
                zone.centerY() - title.getHeight() / 2f);
        textPaint.setAlpha(255);
        if (!snapshot.subtitle.isEmpty()) {
            textPaint.setTypeface(Typeface.DEFAULT);
            textPaint.setTextSize(PremiumUi.CAPTION_SP * density);
            textPaint.setColor(PremiumUi.COVER_PHOTO_SECONDARY);
            textPaint.setAlpha(a);
            StaticLayout sub = StaticLayout.Builder.obtain(
                            snapshot.subtitle, 0,
                            snapshot.subtitle.length(),
                            textPaint, zone.width())
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(2)
                    .setEllipsize(android.text.TextUtils.TruncateAt.END)
                    .build();
            drawLayout(canvas, sub, zone.left,
                    zone.centerY() + title.getHeight() / 2f
                            + 6f * density);
            textPaint.setAlpha(255);
        }
    }

    /**
     * Netflix gallery scatter: after the page swap, the real
     * neighbouring covers fan out staggered from behind the
     * selected still into varied-scale slots right and below it
     * (ReaderExpand scatter slots), poster corners/rim/shadow
     * and a one-line neighbour label inside each still's foot
     * (renders-978: unlabelled stills read as stock scatter;
     * the reference neighbours are labelled peeks, and the
     * strip already carries these short labels). The centred
     * title stays the only large type in the gallery.
     * Slightly dimmed so the selected still stays the brightest
     * element, then out before the settled reader frame so no
     * gallery layer is left over the reader copy. Back reverse
     * draws no scatter; at fraction 0 and 1 nothing draws.
     * Typographic neighbours scatter as their raised surface with
     * the track number, never a substitute photo.
     */
    private void drawGalleryScatter(Canvas canvas, float e, float density) {
        // Back reverse is the exact cover reverse only: scatter never
        // brightens through its plateau on the way back.
        if (copyRevealsOnLand) return;
        if (snapshot.related == null || snapshot.related.isEmpty()) return;
        // Scatter enters only after the gallery-enter gap; amount
        // (not bounds fraction) drives alpha and slot travel, so the
        // selected image holds alone through expand + 600ms.
        float alpha = galleryScatter;
        float g = galleryScatter;
        int count = Math.min(snapshot.related.size(),
                ReaderExpand.scatterSlotCount());
        // Gallery backdrop over the reader underlay. The old
        // 0.62 scrim, tied to the scatter amount, left the reader
        // headline and scenario copy half-readable under the
        // stills (run-888 t2500) and did nothing in the enter
        // gap; 0.94 still ghosted the serif headline, board and
        // scenario sentence through at ~14/255 (run-931 t2500).
        // The reference gallery is stills on clean near-black
        // with no underlay copy, so the backdrop is opaque
        // #111111 at full amount, ramps in from the page swap
        // (enter gap: selected image alone on near-black), and
        // leaves with the scatter at settle.
        float backdrop = ReaderExpand.galleryBackdropAmount(
                e, galleryScatter, galleryJourney);
        if (backdrop > 0.01f) {
            paint.setShader(null);
            paint.setColor(PremiumUi.GALLERY_BACKDROP);
            paint.setAlpha(Math.round(255f * backdrop
                    * ReaderExpand.GALLERY_BACKDROP_ALPHA));
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setAlpha(255);
        }
        if (alpha <= 0.01f) return;
        float corner = 10f * density;
        for (int i = 0; i < count; i++) {
            ReaderExpand.Related rel = snapshot.related.get(i);
            float local = ReaderExpand.scatterLocalAmount(i, g);
            int a = Math.round(255f * local * 0.96f);
            if (a <= 2) continue;
            Rect slot = ReaderExpand.scatterRect(i, getWidth(), getHeight(), g);
            canvas.save();
            canvas.rotate(ReaderExpand.scatterRotation(i, g),
                    slot.centerX(), slot.centerY());
            dst.set(slot);
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(PremiumUi.BLACK);
            paint.setAlpha(Math.round(56f * local));
            roundRect.set(slot.left, slot.top + 6f * density,
                    slot.right, slot.bottom + 6f * density);
            canvas.drawRoundRect(roundRect, corner, corner, paint);
            canvas.save();
            clipPath.reset();
            roundRect.set(slot);
            clipPath.addRoundRect(roundRect, corner, corner,
                    Path.Direction.CW);
            canvas.clipPath(clipPath);
            if (rel.photo()) {
                Bitmap b = rel.bitmap;
                float scale = Math.max((float) slot.width() / b.getWidth(),
                        (float) slot.height() / b.getHeight());
                src.set(ReaderExpand.cropRect(slot, b.getWidth(),
                        b.getHeight(), scale));
                paint.setAlpha(a);
                canvas.drawBitmap(b, src, dst, paint);
                // Stills sit a step behind the selected surface
                // (cycle 6 dim 0.28: 0.18 read flat once slot 0
                // grew; the label below stays full alpha).
                paint.setColor(PremiumUi.BLACK);
                paint.setAlpha(Math.round(a * ReaderExpand.SCATTER_DIM));
                canvas.drawRect(dst, paint);
            } else {
                paint.setColor(TrequoTheme.SURFACE_RAISED);
                paint.setAlpha(a);
                canvas.drawRect(dst, paint);
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextSize(PremiumUi.HEADLINE_SP * density);
                textPaint.setColor(TrequoTheme.TEXT_MUTED);
                textPaint.setAlpha(a);
                canvas.drawText(LearnCoverBinding.twoDigit(rel.num),
                        slot.left + 10f * density,
                        slot.top + 38f * density, textPaint);
            }
            // Neighbour label: short strip label on a near-black
            // foot band inside the still, so each scatter still
            // names its track like the strip peek it came from.
            // Whole label, never ellipsised (video check 22 Dec:
            // "04 - Player Develop..." on the narrow slot): the
            // label wraps to a second line and the band grows to
            // fit it, instead of truncating the track name.
            if (rel.label != null && !rel.label.isEmpty()) {
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextSize(PremiumUi.LABEL_SP * density);
                textPaint.setTextAlign(Paint.Align.LEFT);
                textPaint.setColor(PremiumUi.WHITE);
                textPaint.setAlpha(a);
                int labelW = Math.max(1, Math.round(
                        slot.width() - 16f * density));
                StaticLayout label = StaticLayout.Builder.obtain(
                                rel.label, 0, rel.label.length(),
                                textPaint, labelW)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setMaxLines(2)
                        .build();
                float bandH = label.getHeight() + 10f * density;
                paint.setShader(null);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(PremiumUi.GALLERY_BACKDROP);
                paint.setAlpha(Math.round(a * 0.72f));
                canvas.drawRect(slot.left, slot.bottom - bandH,
                        slot.right, slot.bottom, paint);
                drawLayout(canvas, label,
                        slot.left + 8f * density,
                        slot.bottom - bandH + 5f * density);
            }
            canvas.restore();
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, density));
            paint.setColor(PremiumUi.WHITE);
            paint.setAlpha(Math.round(
                    ReaderExpand.SCATTER_RIM_ALPHA * local));
            roundRect.set(slot.left + density / 2f,
                    slot.top + density / 2f,
                    slot.right - density / 2f,
                    slot.bottom - density / 2f);
            canvas.drawRoundRect(roundRect, corner, corner, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.restore();
        }
        paint.setAlpha(255);
        textPaint.setAlpha(255);
    }

    /**
     * Cover copy at cover geometry, occluded L->R by a moving clip edge
     * past the swap point: the track title hands over to the reader's
     * lesson title/kicker (different words — a literal title morph
     * would be false) and reader copy arrives by TypeCadence at settle.
     * In reverse the clip runs backwards, restoring the cover copy
     * exactly as the card lands.
     */
    private void drawCoverCopy(Canvas canvas, Rect r, float e,
                               float density, boolean photo) {
        float exit = copyExit(e);
        if (exit >= 1f) return;
        float pad = 14f * density;
        // Cover copy keeps cover measure while the surface widens: text
        // does not rewrap mid-expand (Netflix title holds, then hands
        // over), and the progress hairline keeps cover length.
        Rect cover = copyRevealsOnLand ? toRect : fromRect;
        float textWidth = cover.width() - pad * 2;
        if (textWidth <= 0) return;
        int layer = beginFeatheredCopy(canvas, r);
        float barY = r.bottom - pad;
        paint.setShader(null);
        paint.setColor(TrequoTheme.BORDER);
        paint.setAlpha(255);
        canvas.drawRect(r.left + pad, barY, r.left + pad + textWidth,
                barY + Math.max(1f, density), paint);
        paint.setColor(TrequoTheme.accent());
        canvas.drawRect(r.left + pad, barY,
                r.left + pad + textWidth * snapshot.progressFraction,
                barY + Math.max(1f, density), paint);
        float cursorY = barY - 8f * density;
        if (!snapshot.subtitle.isEmpty()) {
            textPaint.setTypeface(Typeface.DEFAULT);
            textPaint.setTextSize(PremiumUi.LABEL_SP * density);
            textPaint.setColor(photo ? PremiumUi.COVER_PHOTO_SECONDARY : TrequoTheme.TEXT_SECONDARY);
            textPaint.setAlpha(255);
            StaticLayout sub = layout(snapshot.subtitle, textWidth, 2);
            cursorY -= sub.getHeight();
            drawLayout(canvas, sub, r.left + pad, cursorY);
            cursorY -= 4f * density;
        }
        if (!snapshot.title.isEmpty()) {
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextSize(PremiumUi.TITLE_SP * density);
            textPaint.setColor(photo ? PremiumUi.WHITE : TrequoTheme.TEXT);
            textPaint.setAlpha(255);
            StaticLayout title = layout(snapshot.title, textWidth, 3);
            cursorY -= title.getHeight();
            drawLayout(canvas, title, r.left + pad, cursorY);
        }
        if (!snapshot.progressLabel.isEmpty()) {
            textPaint.setTypeface(Typeface.MONOSPACE);
            textPaint.setTextSize(PremiumUi.LABEL_SP * density);
            textPaint.setColor(photo ? PremiumUi.WHITE : TrequoTheme.TEXT);
            textPaint.setAlpha(255);
            float w = textPaint.measureText(snapshot.progressLabel);
            canvas.drawText(snapshot.progressLabel,
                    r.left + cover.width() - pad - w,
                    r.top + 22f * density, textPaint);
        }
        endFeatheredCopy(canvas, layer, r, exit, density);
    }

    /**
     * Soft occlusion front for cover copy: copy is drawn into a layer
     * bounded by the surface, then kept through a DST_IN gradient whose
     * feather band is centred on the edge the old hard clip used, so the
     * title dissolves under the moving front (Qatar foreground grammar)
     * instead of being guillotined mid-glyph. At exit 0 the band sits
     * past the right edge and the copy is fully kept.
     */
    private int beginFeatheredCopy(Canvas canvas, Rect r) {
        dst.set(r);
        return canvas.saveLayer(dst, null);
    }

    private void endFeatheredCopy(Canvas canvas, int layer, Rect r,
                                  float exit, float density) {
        float feather = MotionTokens.COPY_FEATHER_DP * density;
        float edge = r.left + r.width() * (1f - exit);
        maskPaint.setShader(new LinearGradient(edge - feather / 2f, 0,
                edge + feather / 2f, 0, PremiumUi.WHITE, PremiumUi.TRANSPARENT,
                Shader.TileMode.CLAMP));
        dst.set(r);
        canvas.drawRect(dst, maskPaint);
        maskPaint.setShader(null);
        canvas.restoreToCount(layer);
    }

    /** 0 = cover copy fully visible, 1 = fully occluded. Forward it
     *  occludes past the swap point; on the reverse journey it uncovers
     *  over the same travel so the copy lands with the card. A rapid
     *  Back mid-expand runs fraction backwards, which also uncovers. */
    private float copyExit(float e) {
        boolean galleryJourney = !copyRevealsOnLand && snapshot != null
                && snapshot.related != null && !snapshot.related.isEmpty();
        float forward = ReaderExpand.coverCopyExit(e, galleryJourney);
        return copyRevealsOnLand ? 1f - forward : forward;
    }

    private StaticLayout layout(String text, float width, int maxLines) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), textPaint,
                        Math.max(1, Math.round(width)))
                .setMaxLines(maxLines)
                .setEllipsize(android.text.TextUtils.TruncateAt.END)
                .build();
    }

    private void drawLayout(Canvas canvas, StaticLayout layout, float x, float y) {
        canvas.save();
        canvas.translate(x, y);
        layout.draw(canvas);
        canvas.restore();
    }
}
