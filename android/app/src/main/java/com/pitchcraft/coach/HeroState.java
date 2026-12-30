package com.pitchcraft.coach;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;
import android.view.ViewTreeObserver;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/**
 * Full-bleed hero state (measured vs the 4 reference videos, inner
 * viewport, 20 Dec 2026): Qatar hero world with an ~11%H rail peek and
 * a pixel-fixed pill, display cap 6.8-8.0%W width-normalised, holds
 * position-static (0px drift), fg:mid:bg parallax 1.6:1.0:0.5.
 * This class is the one token set + layer controller; screens opt in
 * via EditorialUi.heroState / MockHome / PhotoHero, reader/story
 * heroes keep their existing heights so shared-element bounds do not
 * move.
 */
final class HeroState {
    private HeroState() {}

    /**
     * Hero-state height as a fraction of the full display height. The
     * nav pill floats over the page bottom (68dp + 12dp inset = 80dp,
     * ~9.5% of an 844dp phone), so 0.80 leaves 20% below the hero:
     * ~11%H of visible rail peek above the dock (Qatar measured 11%H)
     * plus the dock itself. 0.92 left only 8% total, i.e. no peek once
     * the dock was counted. heightDp(844) = 675.
     */
    static final float FULL_BLEED_FRACTION = 0.80f;
    /** Visible rail peek above the dock, fraction of viewport height. */
    static final float RAIL_PEEK_FRACTION = 0.11f;
    /** Display type on the hero state only. PremiumUi.DISPLAY_SP stays
     *  44 for every non-hero screen. Reference cap-height is 9.4% of
     *  inner-VP height = 6.8% of VP width (Qatar), 6.8-8.0%W
     *  (Awwwards); type transfers portrait in %W (a %H transfer would
     *  demand a 79dp cap / ~113sp and overflow the width). 46sp cap
     *  ~32dp = 8.3%W, top of the Awwwards band; the old 76sp cap
     *  ~53dp = 13.6%W was 1.7-2.0x the reference width-normalised. */
    // Render check 21 Dec: cap measured ~4.5%H, half the Qatar share,
    // headline lost in the lower third. 52sp cap ~36dp raises the
    // display share without overflowing the fixed Home copy at 390dp
    // (FitDisplay still shrinks long Learn titles toward the floor).
    static final float DISPLAY_SP = 52f;

    /** Headline size at a window width: DISPLAY_SP at/above the
     *  411dp design width, scaled proportionally below it so a
     *  narrow window's three-line wrap clears the top chrome and
     *  orbit stack (renderfix 2026-12-25, rp-320-home). Pure. */
    static float headlineSp(int widthDp) {
        return widthDp <= 0 || widthDp >= 411 ? DISPLAY_SP
                : Math.max(34f, DISPLAY_SP * widthDp / 411f);
    }
    /** FitDisplay floor on hero states: German compounds shrink to
     *  this and no further (wrap/ellipsize past it, never microtype). */
    static final float DISPLAY_FLOOR_SP = 44f;

    // Zoned scrim (render check 21 Dec): the old 0.72-0.96 blanket
    // left only 4-28% of the photo visible; Home's top half measured
    // luminance 18-30, a near-black dead field, not a legible scene.
    // Contrast is now guaranteed where type actually sits, and the
    // scene window between the type zones is left bright:
    //  - top kicker zone (0-14%): 0.84 -> 0.66, small kickers keep
    //    the PhotoScrimProof 4.5:1 worst case at the very top;
    //  - scene window (~30%): 0.26, ~74% of the existing photo
    //    visible (was 28% at the old mid floor); no small text is
    //    placed here on any hero-state surface;
    //  - headline zone (46-62%): 0.50 -> 0.74, cream display type
    //    passes 4.5:1 worst case from alpha 0.60 up, large-text
    //    3:1 from 0.46 up, plus the headline shadow layer;
    //  - bottom small-text zone (82%+): 0.90+ (PhotoScrimProof
    //    MIN_BOTTOM_ALPHA), subtitle/controls keep 4.5:1.
    static final float[] SCRIM_POS = {0f, 0.14f, 0.30f, 0.46f, 0.62f, 0.82f, 1f};
    static final float[] SCRIM_ALPHA = {0.84f, 0.66f, 0.26f, 0.50f, 0.74f, 0.90f, 0.96f};

    /** Air kept between first-viewport content and the floating dock. */
    static final int DOCK_CLEAR_GAP_DP = 16; // layout fix 1: dock + 16 air

    /** Air between first-viewport content and the reserved dock
     *  band. The dock no longer floats over the viewport (owner
     *  2026-12-27), so heroes reserve only this gap, not pill+inset:
     *  the scroll viewport already ends above the band. Pure. */
    static int dockClearDp() {
        return DOCK_CLEAR_GAP_DP;
    }

    /**
     * Hero height when {@code belowHeroDp} of first-viewport content
     * (Learn's CTA, Analyse's tile peek) must sit fully above the
     * floating dock: the 0.80 hero, shrunk only as far as the dock
     * reserve demands. Sizing the hero to 0.80 of the full display
     * regardless put Learn's CTA and Analyse's tile captions under
     * the dock on shorter viewports (render check 21 Dec). Pure.
     */
    static int firstViewportHeightDp(int viewportDp, int belowHeroDp) {
        int docked = viewportDp - dockClearDp() - Math.max(0, belowHeroDp);
        return Math.max(0, Math.min(heightDp(viewportDp), docked));
    }

    /**
     * Hero height against the window the world actually gets, not
     * only the display: a shorter window (multi-window, resized
     * harness canvas) sized from display metrics alone pushes the
     * reserved peek under the floating dock (renders-931
     * analysehome: tile rail trapped behind the pill). A window
     * taller than the display never grows the hero past the
     * display-sized reserve; {@code windowDp <= 0} (not laid out
     * yet) falls back to the display. Pure.
     */
    static int heroHeightForWindowDp(int viewportDp, int windowDp,
                                     int belowHeroDp) {
        int effective = windowDp > 0
                ? Math.min(viewportDp, windowDp) : viewportDp;
        return firstViewportHeightDp(effective, belowHeroDp);
    }

    /**
     * Hold drift (critique fix 17, 25 Dec 2026, superseding the
     * static hold): one-way slow push 1.00 -> 1.04 over 6s, then
     * held at the closer framing -- frame-diff > 0 at settle like
     * Qatar/Planets/Awwwards holds, but never the old ping-pong
     * (which reversed ~10dp per leg and read as breathing, not
     * camera). Scale-up only, so no photo edge is ever exposed.
     */
    static final float DRIFT_FROM = 1.00f;
    static final float DRIFT_TO = MotionTokens.AMBIENT_DRIFT_TO;
    static final int DRIFT_MS = MotionTokens.AMBIENT_DRIFT_MS;

    /** Parallax travel cap: layers separate by at most this many dp, so a
     *  photo with bleed never exposes an edge. */
    static final int PARALLAX_MAX_DP = 40;

    // -- Awwwards two-push camera (12.05s clip, measured beats) --
    // hold 0-1.1s, push 1 1.1-2.9s, data 2.9-4.0s, hold 4.0-5.5s,
    // push 2 5.5-8.8s, settle static 8.8s+. Subject grows 42%W -> 52%W
    // across both pushes (x1.238); push 1 takes roughly the first
    // 42% of that growth (to x1.10) so the data phase reads at an
    // already-approached framing. The reference camera is
    // CONTINUOUS: it never freezes between pushes, so the holds
    // and the data phase creep slowly forward (linear, same
    // direction) instead of sitting position-static for 1.1s +
    // 2.6s. Beats, data-start framing and settle framing are
    // unchanged; only the frozen plateaus become slow travel.
    // Settle never ping-pongs back: the reference ends on the
    // close framing, held.
    static final int PUSH_HOLD_1_MS = 1100;
    static final int PUSH_DATA_MS = 1100;
    static final int PUSH_HOLD_2_MS = 1500;
    static final float PUSH_FROM = 1.00f;
    /** Scale when push 1 starts: the opening hold has crept here. */
    static final float PUSH_CREEP_1 = 1.015f;
    static final float PUSH_MID = 1.10f;
    /** Scale when push 2 starts: data phase + hold creep here. */
    static final float PUSH_CREEP_2 = 1.13f;
    static final float PUSH_TO = 52f / 42f;
    static final int PUSH_DATA_START_MS = PUSH_HOLD_1_MS + MotionTokens.CAMERA_PUSH_1_MS;
    static final int PUSH_TOTAL_MS = PUSH_DATA_START_MS + PUSH_DATA_MS
            + PUSH_HOLD_2_MS + MotionTokens.CAMERA_PUSH_2_MS; // 8800

    /** Camera scale at elapsed ms on the two-push timeline. Pure. */
    static float pushScaleAt(long elapsedMs) {
        long t = Math.max(0L, elapsedMs);
        if (t < PUSH_HOLD_1_MS) {
            // Continuous camera: opening hold creeps, never frozen.
            return PUSH_FROM + (PUSH_CREEP_1 - PUSH_FROM)
                    * (t / (float) PUSH_HOLD_1_MS);
        }
        t -= PUSH_HOLD_1_MS;
        if (t < MotionTokens.CAMERA_PUSH_1_MS) {
            float f = MotionTokens.easeInOutCubic(
                    t / (float) MotionTokens.CAMERA_PUSH_1_MS);
            return PUSH_CREEP_1 + (PUSH_MID - PUSH_CREEP_1) * f;
        }
        t -= MotionTokens.CAMERA_PUSH_1_MS;
        if (t < PUSH_DATA_MS + PUSH_HOLD_2_MS) {
            // Data figures stagger over a still-travelling camera.
            return PUSH_MID + (PUSH_CREEP_2 - PUSH_MID)
                    * (t / (float) (PUSH_DATA_MS + PUSH_HOLD_2_MS));
        }
        t -= PUSH_DATA_MS + PUSH_HOLD_2_MS;
        if (t < MotionTokens.CAMERA_PUSH_2_MS) {
            float f = MotionTokens.easeInOutCubic(
                    t / (float) MotionTokens.CAMERA_PUSH_2_MS);
            return PUSH_CREEP_2 + (PUSH_TO - PUSH_CREEP_2) * f;
        }
        return PUSH_TO; // settle: static close framing
    }

    private static final WeakHashMap<View, ValueAnimator> PUSHING = new WeakHashMap<>();

    /** Cancel a running two-push camera (capture stepping, detach). */
    static void cancelCameraPush(View photo) {
        ValueAnimator a = PUSHING.remove(photo);
        if (a != null) a.cancel();
    }

    /**
     * Run the two-push camera on a photo/world layer. {@code onDataPhase}
     * fires once when push 1 lands (data figures stagger in from there,
     * anchored to the subject); {@code onScale} receives every scale so
     * anchored overlays (tracks, figures) travel with the world instead
     * of floating over it. Pivot is the subject focus (0..1 of size).
     * Reduced motion / animator scale 0: settled close framing and the
     * data phase immediately, same content and order.
     */
    static void startCameraPush(View photo, float pivotX, float pivotY,
                                Runnable onDataPhase, Consumer<Float> onScale) {
        if (photo == null) return;
        cancelCameraPush(photo);
        photo.post(() -> {
            if (photo.getWidth() > 0) photo.setPivotX(photo.getWidth() * pivotX);
            if (photo.getHeight() > 0) photo.setPivotY(photo.getHeight() * pivotY);
        });
        if (!driftEnabled(photo.getContext())) {
            photo.setScaleX(PUSH_TO);
            photo.setScaleY(PUSH_TO);
            if (onScale != null) onScale.accept(PUSH_TO);
            if (onDataPhase != null) onDataPhase.run();
            return;
        }
        long ms = MotionTokens.scaledMs(photo.getContext(), PUSH_TOTAL_MS);
        if (ms <= 0) {
            photo.setScaleX(PUSH_TO);
            photo.setScaleY(PUSH_TO);
            if (onScale != null) onScale.accept(PUSH_TO);
            if (onDataPhase != null) onDataPhase.run();
            return;
        }
        photo.setScaleX(PUSH_FROM);
        photo.setScaleY(PUSH_FROM);
        if (onScale != null) onScale.accept(PUSH_FROM);
        final boolean[] dataFired = {false};
        final boolean[] cancelled = {false};
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(ms);
        a.setInterpolator(new android.view.animation.LinearInterpolator());
        a.addUpdateListener(an -> {
            long elapsed = Math.round((Float) an.getAnimatedValue() * PUSH_TOTAL_MS);
            float s = pushScaleAt(elapsed);
            photo.setScaleX(s);
            photo.setScaleY(s);
            if (onScale != null) onScale.accept(s);
            if (!dataFired[0] && elapsed >= PUSH_DATA_START_MS) {
                dataFired[0] = true;
                if (onDataPhase != null) onDataPhase.run();
            }
        });
        final View.OnAttachStateChangeListener[] detach = new View.OnAttachStateChangeListener[1];
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationCancel(android.animation.Animator an) {
                cancelled[0] = true; // end fires after cancel: must not snap/fire
                PUSHING.remove(photo);
                if (detach[0] != null) photo.removeOnAttachStateChangeListener(detach[0]);
            }
            @Override public void onAnimationEnd(android.animation.Animator an) {
                if (cancelled[0]) return;
                PUSHING.remove(photo);
                if (detach[0] != null) photo.removeOnAttachStateChangeListener(detach[0]);
                photo.setScaleX(PUSH_TO);
                photo.setScaleY(PUSH_TO);
                if (onScale != null) onScale.accept(PUSH_TO);
                if (!dataFired[0]) {
                    dataFired[0] = true;
                    if (onDataPhase != null) onDataPhase.run();
                }
            }
        });
        PUSHING.put(photo, a);
        detach[0] = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                cancelCameraPush(v);
                v.removeOnAttachStateChangeListener(this);
            }
        };
        photo.addOnAttachStateChangeListener(detach[0]);
        photo.post(() -> { if (PUSHING.get(photo) == a) a.start(); });
    }

    static int heightDp(int viewportDp) {
        return Math.max(0, Math.round(viewportDp * FULL_BLEED_FRACTION));
    }

    static int viewportDp(Context c) {
        return Math.round(c.getResources().getDisplayMetrics().heightPixels
                / c.getResources().getDisplayMetrics().density);
    }

    /**
     * Width (dp) a full-bleed world actually gets: the laid-out window,
     * never wider than the display. Display metrics alone overstate it
     * in multi-window / resized windows (and in any harness that lays
     * the window out narrower than the display), which pushed the
     * Analyse passes figure past the right edge. Before first layout
     * the display width is the only estimate; the worlds also clamp
     * figures inside the frame at layout time, so a stale estimate
     * cannot leave text off-screen.
     */
    static int windowWidthDp(Activity a) {
        if (a instanceof MainActivity) return windowWidthDp((MainActivity) a);
        float density = a.getResources().getDisplayMetrics().density;
        return Math.round(a.getResources().getDisplayMetrics().widthPixels / density);
    }

    static int windowWidthDp(MainActivity a) {
        float density = a.getResources().getDisplayMetrics().density;
        int displayDp = Math.round(
                a.getResources().getDisplayMetrics().widthPixels / density);
        // The body spans the window content width, and the world is
        // full-bleed across it (negative side-padding margins), so a
        // laid-out body is the frame width the figures must fit.
        if (a.body == null || a.body.getWidth() <= 0) return displayDp;
        return Math.min(displayDp, Math.round(a.body.getWidth() / density));
    }

    /**
     * Height (dp) of the laid-out window the hero actually fills:
     * the page scroll viewport, never taller than the display.
     * Display metrics alone overstate it where system bars or a
     * harness crop shrink the window, which pushed Home's rail
     * peek behind the floating dock (renders-931). Before first
     * layout the display height is the only estimate. Mirrors
     * {@link #windowWidthDp}.
     */
    static int windowHeightDp(Activity a) {
        if (a instanceof MainActivity) return windowHeightDp((MainActivity) a);
        return viewportDp(a);
    }

    static int windowHeightDp(MainActivity a) {
        float density = a.getResources().getDisplayMetrics().density;
        int displayDp = viewportDp(a);
        if (a.pageScroll == null || a.pageScroll.getHeight() <= 0) {
            return displayDp;
        }
        return Math.min(displayDp,
                Math.round(a.pageScroll.getHeight() / density));
    }

    /** Scrim alpha at a normalised hero height (0 top, 1 bottom). Pure. */
    static float scrimAlphaAt(float pos) {
        float p = Math.max(0f, Math.min(1f, pos));
        for (int i = 1; i < SCRIM_POS.length; i++) {
            if (p <= SCRIM_POS[i]) {
                float t = (p - SCRIM_POS[i - 1]) / (SCRIM_POS[i] - SCRIM_POS[i - 1]);
                return SCRIM_ALPHA[i - 1] + t * (SCRIM_ALPHA[i] - SCRIM_ALPHA[i - 1]);
            }
        }
        return SCRIM_ALPHA[SCRIM_ALPHA.length - 1];
    }

    /** Gradient colours for the token over a dark ground RGB. Pure. */
    static int[] scrimColors(int groundRgb, boolean opaqueBottom) {
        int[] colors = new int[SCRIM_ALPHA.length];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = (Math.round(255f * SCRIM_ALPHA[i]) << 24) | (groundRgb & PremiumUi.RGB_MASK);
        }
        if (opaqueBottom) colors[colors.length - 1] = PremiumUi.ALPHA_100 | (groundRgb & PremiumUi.RGB_MASK);
        return colors;
    }

    /** Token scrim as a view (LinearGradient; GradientDrawable stops need API 29, minSdk 26). */
    static View scrimView(Context c, int groundRgb, boolean opaqueBottom) {
        return new ScrimView(c, groundRgb, opaqueBottom);
    }

    private static final class ScrimView extends View {
        private final Paint paint = new Paint();
        private final int ground;
        private final boolean opaqueBottom;

        ScrimView(Context c, int ground, boolean opaqueBottom) {
            super(c);
            this.ground = ground;
            this.opaqueBottom = opaqueBottom;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            if (h > 0) paint.setShader(new LinearGradient(0, 0, 0, h,
                    scrimColors(ground, opaqueBottom), SCRIM_POS, Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(Canvas canvas) {
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        }
    }

    /**
     * Relative translation for a parallax layer after the page has
     * scrolled {@code scrollPx}: fg (1.6) leads, mid (1.0) is the
     * page, bg (0.5) lags, separation proportional to (factor - 1).
     * The 0.22 rate spreads the PARALLAX_MAX_DP cap over the Qatar
     * scroll beat (fg cap at ~303dp scroll, bg at ~364dp); at full
     * rate both saturated by ~80dp and the 1.6:1:0.5 separation was
     * frozen for the remaining hero scroll. Pure.
     */
    static float parallaxOffsetPx(float factor, float scrollPx, float density) {
        float cap = PARALLAX_MAX_DP * density;
        float raw = -(factor - 1f) * Math.max(0f, scrollPx) * 0.22f;
        return Math.max(-cap, Math.min(cap, raw));
    }

    static boolean driftEnabled(Context c) {
        return MotionTokens.animationsEnabled(c) && !TrequoTheme.reduceMotion(c);
    }

    /** Slow hold drift on the photo layer; cancels itself on detach. */
    static void startDrift(View photo) {
        if (photo == null) return;
        photo.setScaleX(DRIFT_FROM);
        photo.setScaleY(DRIFT_FROM);
        if (DRIFT_TO == DRIFT_FROM) return; // static hold, no animator
        if (!driftEnabled(photo.getContext())) return;
        long ms = MotionTokens.scaledMs(photo.getContext(), DRIFT_MS);
        if (ms <= 0) return;
        ValueAnimator a = ValueAnimator.ofFloat(DRIFT_FROM, DRIFT_TO);
        a.setDuration(ms);
        // One-way push, then held: no repeat, no ping-pong, no
        // infinite motion behind text (critique fix 17).
        a.setRepeatCount(0);
        a.setInterpolator(MotionTokens.EMPHASIZED);
        a.addUpdateListener(an -> {
            float s = (Float) an.getAnimatedValue();
            photo.setScaleX(s);
            photo.setScaleY(s);
        });
        photo.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                a.cancel();
                v.removeOnAttachStateChangeListener(this);
            }
        });
        photo.post(a::start);
    }

    /**
     * Three-layer parallax driven by page scroll: bg photo lags (0.5),
     * mid kickers/chrome ride the page (1.0), fg headline/content
     * lead (1.6). Callers must pass headline/content as fg, never mid. Scroll is read
     * from the hero's own screen position, so no shell hook is needed;
     * the listener removes itself on detach. Reduced motion / animator
     * scale 0: layers stay at their settled offsets (all zero).
     */
    static void bindParallax(View hero, View bg, View mid, View fg) {
        if (hero == null || !driftEnabled(hero.getContext())) return;
        final int[] loc = new int[2];
        final int[] originTop = {Integer.MIN_VALUE};
        ViewTreeObserver.OnScrollChangedListener listener = () -> {
            hero.getLocationOnScreen(loc);
            // Below-fold heroes (home second cover) must not arrive
            // pre-saturated: origin clamps to the viewport bottom, so
            // travel starts when the hero enters, not at render.
            if (originTop[0] == Integer.MIN_VALUE) originTop[0] = Math.min(loc[1],
                    hero.getResources().getDisplayMetrics().heightPixels);
            float scroll = Math.max(0, originTop[0] - loc[1]);
            float density = hero.getResources().getDisplayMetrics().density;
            if (bg != null) bg.setTranslationY(
                    parallaxOffsetPx(MotionTokens.PARALLAX_BG, scroll, density));
            if (mid != null) mid.setTranslationY(
                    parallaxOffsetPx(MotionTokens.PARALLAX_MID, scroll, density));
            if (fg != null) fg.setTranslationY(
                    parallaxOffsetPx(MotionTokens.PARALLAX_FG, scroll, density));
        };
        hero.post(() -> {
            if (originTop[0] == Integer.MIN_VALUE) {
                hero.getLocationOnScreen(loc);
                originTop[0] = Math.min(loc[1],
                        hero.getResources().getDisplayMetrics().heightPixels);
            }
        });
        hero.getViewTreeObserver().addOnScrollChangedListener(listener);
        hero.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) {
                if (v.getViewTreeObserver().isAlive()) {
                    v.getViewTreeObserver().removeOnScrollChangedListener(listener);
                }
                v.removeOnAttachStateChangeListener(this);
            }
        });
    }
}
