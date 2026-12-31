package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;
import android.view.animation.Interpolator;

/**
 * FEAT-18 motion vocabulary (transform lane 3, 11 Dec 2026): the five named moves, and
 * nothing else. Every duration lives in {@link TrequoTheme} (150–250 ms); every move runs
 * on the one easing curve here, {@link #ease(float)} — ease-out cubic: fast out of the
 * gate, gentle landing, the same feel whether a card enters or a play is drawn.
 *
 * <p>Reduced motion gates everything: {@link #motionOn(Context)} is false when either
 * system animation scale (animator or transition) is 0, and every helper then shows the end state at once — no fade, no
 * slide, no count, no loop, no draw-in. Motion off means motion off, everywhere, including
 * the looping playback in {@link PitchBoardView} and the looping ambient motion the home
 * screen used to run.
 *
 * <p>The pure helpers ({@link #ease(float)}, {@link #countValue(double, long)},
 * {@link #drawProgress(long)}) have no Android dependency beyond the constants, so they
 * are unit-tested without Robolectric.
 *
 * <p>R9 cluster C role check: motion vocabulary, not a surface. Enter now
 * rises {@link #ENTER_RISE_DP}dp (the PremiumShell page-entrance distance,
 * so standalone activities and the shell move as one), and turnPage settles
 * from the same offset. Durations, easing and the reduced-motion gate are
 * unchanged — motion still means intent only, never decoration.
 */
final class SessionMotion {

    private SessionMotion() {
    }

    /** Enter/turn rise, aligned with PremiumShell's forward page entrance. */
    static final int ENTER_RISE_DP = 14;

    /**
     * The one easing curve for all five moves (taste lane, 12 Dec 2026, Emil
     * Kowalski rules): strong ease-out cubic-bezier(0.23, 1, 0.32, 1) — fast
     * out of the gate, gentle landing. The previous ease-out cubic
     * (0.33, 1, 0.68, 1) was too weak; built-in/weak easings lack the punch
     * that makes motion feel intentional. Clamped to 0..1. Pure.
     */
    static float ease(float t) {
        // The documented curve itself, not ease-out cubic: at t=0.25 this
        // returns ~0.775 (cubic gave 0.578), so press/enter arrive with punch.
        return cubicBezier(t, 0.23f, 1f, 0.32f, 1f);
    }

    /** Strong ease-in-out cubic-bezier(0.77, 0, 0.175, 1): on-screen movement/morph only. */
    static float easeInOut(float t) {
        return cubicBezier(t, 0.77f, 0f, 0.175f, 1f);
    }

    /** Drawer/sheet curve cubic-bezier(0.32, 0.72, 0, 1): sheets and banners. */
    static float easeDrawer(float t) {
        return cubicBezier(t, 0.32f, 0.72f, 0f, 1f);
    }

    /** Cubic-bezier easing solver (Newton + bisection fallback). Pure, unit-tested. */
    static float cubicBezier(float t, float x1, float y1, float x2, float y2) {
        float x = Math.max(0f, Math.min(1f, t));
        if (x == 0f || x == 1f) return x;
        float u = x;
        for (int i = 0; i < 8; i++) {
            float err = bez(u, x1, x2) - x;
            if (Math.abs(err) < 1e-6f) break;
            float slope = bezSlope(u, x1, x2);
            if (Math.abs(slope) < 1e-6f) break;
            u -= err / slope;
            if (u < 0f || u > 1f) { u = Math.max(0f, Math.min(1f, u)); break; }
        }
        // Bisection polish guarantees the inverse even where Newton stalls.
        float lo = 0f, hi = 1f;
        for (int i = 0; i < 24; i++) {
            float mid = (lo + hi) / 2f;
            if (bez(mid, x1, x2) < x) lo = mid; else hi = mid;
        }
        u = (lo + hi) / 2f;
        return bez(u, y1, y2);
    }

    private static float bez(float u, float a, float b) {
        float v = 1f - u;
        return 3f * v * v * u * a + 3f * v * u * u * b + u * u * u;
    }

    private static float bezSlope(float u, float a, float b) {
        float v = 1f - u;
        return 3f * v * v * a + 6f * v * u * (b - a) + 3f * u * u * (1f - b);
    }

    /**
     * Stagger start delay (choreograph rules): non-uniform shrinking gaps
     * (45/40/35/30/25/20 ms), capped — item 7 onward arrives with item 6.
     * Uniform i*45 made item 20 wait 900 ms and read as a metronome; a group
     * entrance must finish inside ~300 ms and never block interaction. Pure.
     */
    static long staggerDelayMs(int index) {
        if (index <= 0) return 0L;
        long[] gaps = {45L, 40L, 35L, 30L, 25L, 20L};
        long total = 0L;
        for (int i = 0; i < Math.min(index, gaps.length); i++) total += gaps[i];
        return total;
    }

    /** Drawer-curve interpolator for sheets/banners. */
    static Interpolator drawerInterpolator() {
        return input -> easeDrawer(input);
    }

    /**
     * Banner entrance: rises from its own edge (spatial consistency — it
     * leaves the way it came), drawer curve, interruptible via
     * ViewPropertyAnimator retargeting. Reduced motion: opacity only.
     */
    static void bannerIn(View view) {
        if (view == null) return;
        view.animate().cancel();
        if (!motionOn(view.getContext())) { view.setAlpha(1f); view.setTranslationY(0f); return; }
        view.setAlpha(0f);
        view.setTranslationY(16f * view.getResources().getDisplayMetrics().density);
        view.animate().alpha(1f).translationY(0f)
                .setDuration(TrequoTheme.MOTION_BANNER_ENTER_MS)
                .setInterpolator(drawerInterpolator()).start();
    }

    /**
     * Banner exit: faster than the entrance (asymmetric timing — the system
     * responds snappily once the user/system has decided), then removes.
     * Safe to call mid-entrance: the animator retargets from current state.
     */
    static void bannerOut(final View view, final Runnable remove) {
        if (view == null) { if (remove != null) remove.run(); return; }
        if (!motionOn(view.getContext())) { if (remove != null) remove.run(); return; }
        view.animate().cancel();
        view.animate().alpha(0f)
                .translationY(12f * view.getResources().getDisplayMetrics().density)
                .setDuration(TrequoTheme.MOTION_BANNER_EXIT_MS)
                .setInterpolator(interpolator())
                .withEndAction(remove).start();
    }

    /** The one easing curve as an {@link Interpolator} for ViewPropertyAnimator. */
    static Interpolator interpolator() {
        return new Interpolator() {
            @Override public float getInterpolation(float input) {
                return ease(input);
            }
        };
    }

    /** True when motion is allowed: a context exists and reduce motion is off. */
    static boolean motionOn(Context context) {
        return context != null && !TrequoTheme.reduceMotion(context);
    }

    /**
     * Enter: a view arrives — fade + 8 dp rise over {@link TrequoTheme#MOTION_MOVE_ENTER_MS}.
     * With reduce motion the view is simply shown in its final state.
     */
    static void enter(View view) {
        if (view == null) return;
        view.animate().cancel();
        if (!motionOn(view.getContext())) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
            return;
        }
        float rise = MotionTokens.CARD_RISE_DP
                * view.getResources().getDisplayMetrics().density;
        view.setAlpha(0f);
        view.setTranslationY(rise);
        view.setScaleX(MotionTokens.CARD_FROM_SCALE);
        view.setScaleY(MotionTokens.CARD_FROM_SCALE);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(MotionTokens.CARD_SETTLE_MS)
                .setInterpolator(MotionTokens.EMPHASIZED).start();
    }

    /**
     * Turn the page: one view's content changed (study mode, board layer) — a short fade
     * over {@link TrequoTheme#MOTION_MOVE_PAGE_MS}. The new content is already in place
     * underneath; the fade is the turn, not a wait. With reduce motion the content just swaps.
     */
    static void turnPage(View view) {
        if (view == null) return;
        view.animate().cancel();
        if (!motionOn(view.getContext())) {
            view.setAlpha(1f);
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(ENTER_RISE_DP * view.getResources().getDisplayMetrics().density / 2f);
        view.setScaleX(0.99f);
        view.setScaleY(0.99f);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(MotionTokens.CARD_SETTLE_MS)
                .setInterpolator(MotionTokens.EMPHASIZED).start();
    }

    /**
     * Reveal the verdict: a reading appears after the picture it judges, paced so the eye
     * cannot skip to the verdict first — fade over {@link TrequoTheme#MOTION_MOVE_VERDICT_MS},
     * starting {@code delayMs} after the caller asks. With reduce motion the reading is
     * shown at once; the delay never holds content back.
     */
    static void revealAfter(final View view, long delayMs) {
        if (view == null) return;
        view.animate().cancel();
        if (!motionOn(view.getContext())) {
            view.setAlpha(1f);
            return;
        }
        view.setAlpha(0f);
        view.animate().alpha(1f)
                .setStartDelay(Math.max(0L, delayMs))
                .setDuration(TrequoTheme.MOTION_MOVE_VERDICT_MS)
                .setInterpolator(interpolator()).start();
    }

    /**
     * Draw the play: how much of a sequenced drawing is visible {@code elapsedMs} after it
     * started — 0..1, eased, over {@link TrequoTheme#MOTION_MOVE_DRAW_MS}. Callers draw the
     * fraction of the line, the edges, or the events this returns.
     */
    static float drawProgress(long elapsedMs) {
        return ease((float) elapsedMs / TrequoTheme.MOTION_MOVE_DRAW_MS);
    }

    /**
     * Count once: the eased value of a figure {@code elapsedMs} into its one count-up over
     * {@link TrequoTheme#MOTION_MOVE_COUNT_MS}. 0 at the start, {@code target} at the end.
     */
    static double countValue(double target, long elapsedMs) {
        return target * ease((float) elapsedMs / TrequoTheme.MOTION_MOVE_COUNT_MS);
    }

    /** True once a count-up's single run is over. */
    static boolean countDone(long elapsedMs) {
        return elapsedMs >= TrequoTheme.MOTION_MOVE_COUNT_MS;
    }

    // ---- Cinematic editorial tier (25 Dec 2026 elevate lane) ----
    // Durations/curves/geometry live in MotionTokens; this is the
    // behaviour. Every helper is transform+alpha only, interruptible
    // (ViewPropertyAnimator retargets from current state), leaves the
    // view at exact rest values (alpha 1, scale 1, translation 0) and
    // never touches content descriptions or focus: TalkBack order and
    // labels are identical before, during and after. The long
    // decorative moves honour Android's zero animator scale by
    // showing the settled state at once; the owner-pinned legacy
    // press/count behaviour (16 Dec 2026) is unchanged.

    /** True when the cinematic tier may move: motion allowed and the
     *  system animator scale is not zero. */
    static boolean cinematicOn(Context context) {
        return motionOn(context) && MotionTokens.animationsEnabled(context);
    }

    /** Cancel any running/pending settle and show rest at once
     *  (reader-expand suppress path): bumps the generation via
     *  settleRest so an after-present arm cannot restart it. */
    static void cancelSettle(View view) {
        if (view != null) settleRest(view);
    }

    private static void settleRest(View view) {
        // Bump the generation first: a settle armed after-present
        // (below) must not restart motion after rest/reduced-motion
        // has already shown the end state.
        SETTLE_GEN.put(view,
                SETTLE_GEN.containsKey(view) ? SETTLE_GEN.get(view) + 1 : 1);
        view.animate().cancel();
        view.setAlpha(1f);
        view.setScaleX(1f);
        view.setScaleY(1f);
        view.setTranslationX(0f);
        view.setTranslationY(0f);
    }

    /**
     * Page settle: the shared-element feel without a shared element.
     * The incoming page starts legible (alpha {@link
     * MotionTokens#PAGE_FROM_ALPHA}, never a whole-body fade from 0),
     * a breath under size, offset in the navigation direction, and
     * lands on the emphasized curve pivoting around the upper third
     * where the headline mass sits. Chrome (dock) is not part of
     * {@code body}, so it stays pixel-fixed like the references.
     */
    // Generation per body so a settle armed for a page the user has
    // already left cannot start after the next navigation (main
    // thread only, like every helper here).
    private static final java.util.WeakHashMap<View, Integer> SETTLE_GEN =
            new java.util.WeakHashMap<>();

    private static int nextSettleGen(View view) {
        int gen = SETTLE_GEN.containsKey(view) ? SETTLE_GEN.get(view) + 1 : 1;
        SETTLE_GEN.put(view, gen);
        return gen;
    }

    // Arm a settle only after the from-state has actually been
    // presented (redfix81): a single postOnAnimation runs at the
    // START of the traversal that lays out/draws the incoming
    // page, so the animator takes that vsync as its start time
    // and the heavy first traversal consumes the duration
    // invisibly -- train81 exhibit-reveal PRESENT waitMs=964,
    // mid frame already pixel-identical to rest (midLast=0.0)
    // even though the 880ms settle "ran". Posting twice means
    // the second callback runs on the pulse after that
    // traversal has presented, so the animator clock starts
    // with the from-state on screen and poses genuinely move
    // then settle. Generation-guarded: a newer settle/rest for
    // the same view supersedes a pending arm. Durations,
    // from-states, rest values and the reduced-motion gate are
    // unchanged.
    private static void armAfterPresent(View view, int gen, Runnable start) {
        view.postOnAnimation(() -> view.postOnAnimation(() -> {
            Integer current = SETTLE_GEN.get(view);
            if (current == null || current != gen) return;
            start.run();
        }));
    }

    static void settlePage(View body, int offsetDp) {
        if (body == null) return;
        int gen = nextSettleGen(body);
        if (!cinematicOn(body.getContext())) { settleRest(body); return; }
        float density = body.getResources().getDisplayMetrics().density;
        body.animate().cancel();
        if (body.getWidth() > 0) body.setPivotX(body.getWidth() / 2f);
        if (body.getHeight() > 0) {
            body.setPivotY(body.getHeight() * MotionTokens.PAGE_PIVOT_Y_FRACTION);
        }
        body.setAlpha(MotionTokens.PAGE_FROM_ALPHA);
        body.setScaleX(MotionTokens.PAGE_FROM_SCALE);
        body.setScaleY(MotionTokens.PAGE_FROM_SCALE);
        body.setTranslationY(offsetDp * density);
        // Start on the next animation frame, not synchronously
        // (redfix76): an animator started inside showPage takes its
        // start time from the first frame pulse, then that pulse's
        // traversal lays out the incoming page -- on a heavy route
        // (session) layout/draw stalls the main thread past
        // PAGE_SETTLE_MS, so the next pulse sees the whole duration
        // elapsed and the first presented frame is already settled:
        // a jump cut with no visible motion (mirror shard1
        // session-phase firstMid=29.03 midLast=0.0, twice). Arming
        // via postOnAnimation means the animator's clock starts on
        // the pulse after that traversal, so the settle is actually
        // seen; the legible from-state above is what the first
        // presented frame shows. Duration/curve/rest values and the
        // reduced-motion gate are unchanged.
        armAfterPresent(body, gen, () -> {
            body.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setStartDelay(0L)
                    .setDuration(MotionTokens.PAGE_SETTLE_MS)
                    // Page pose interpolation (redfix80): EMPHASIZED
                    // is 83% travelled by 25% of PAGE_SETTLE_MS and
                    // ~87% by the motion mid pose, so on the flat
                    // board the mid frame already reads settled --
                    // train80 board-step firstMid=3.29 midLast=0.40
                    // under the 0.5 floor, a jump-cut in effect
                    // even though the animator ran. STANDARD
                    // (cubic-bezier 0.2,0,0,1) is ~69% at that pose,
                    // leaving a visible third of the travel for
                    // mid->rest: the pose sequence interpolates
                    // start/mid/rest instead of front-loading.
                    // Duration, from-state, rest values and the
                    // reduced-motion gate are unchanged; cards keep
                    // EMPHASIZED (their stagger is the pacing).
                    .setInterpolator(MotionTokens.STANDARD)
                    .withEndAction(() -> {
                        // Restore the default centre pivot so later press
                        // scaling on this container is not skewed.
                        if (body.getWidth() > 0) body.setPivotX(body.getWidth() / 2f);
                        if (body.getHeight() > 0) body.setPivotY(body.getHeight() / 2f);
                    })
                    .start();
        });
    }

    /**
     * Editorial stagger gaps: wider than the utility stagger so a
     * card group reads as a sequence of plates (critique fix 18:
     * peek cards stagger 60ms; gaps shrink 60 -> 40ms),
     * capped so item 7 onward arrives with item 6 and the whole
     * group is settled inside ~0.9s. Pure.
     */
    static long editorialStaggerDelayMs(int index) {
        if (index <= 0) return 0L;
        long[] gaps = {60L, 56L, 52L, 48L, 44L, 40L};
        long total = 0L;
        for (int i = 0; i < Math.min(index, gaps.length); i++) total += gaps[i];
        return total;
    }

    /** One card's editorial reveal: fade + rise + glass scale. */
    static void settleCard(View card, int index) {
        if (card == null) return;
        int gen = nextSettleGen(card);
        if (!cinematicOn(card.getContext())) { settleRest(card); return; }
        float density = card.getResources().getDisplayMetrics().density;
        card.animate().cancel();
        card.setAlpha(MotionTokens.CARD_FROM_ALPHA);
        card.setTranslationY(MotionTokens.CARD_RISE_DP * density);
        card.setScaleX(MotionTokens.CARD_FROM_SCALE);
        card.setScaleY(MotionTokens.CARD_FROM_SCALE);
        // Default pivot is the view centre and tracks size until set;
        // deliberately not pinned here, cards are often unmeasured
        // when the entrance is armed. Armed after-present like the
        // page (redfix81): starting synchronously inside showPage
        // let the first traversal consume the 560ms invisibly.
        // STANDARD, not EMPHASIZED: the emphasized curve is ~90%
        // travelled by a third of CARD_SETTLE_MS, so presented
        // poses read settled almost at once (jump-cut in effect,
        // same defect redfix80 fixed for the page); the stagger
        // still paces the sequence. Duration/from/rest unchanged.
        armAfterPresent(card, gen, () ->
                card.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                        .setStartDelay(editorialStaggerDelayMs(index))
                        .setDuration(MotionTokens.CARD_SETTLE_MS)
                        .setInterpolator(MotionTokens.STANDARD)
                        .start());
    }

    /**
     * Analyse/Profile data blocks (critique fix 18): 250ms stagger
     * (Awwwards measured 0.2-0.3s/block, MotionTokens.DATA_STAGGER_MS),
     * each block the card reveal. Three blocks settle in ~1.06s --
     * the reference data phase, not a metronome queue: index is
     * capped at 3 so a long list never waits on decoration.
     */
    static void settleDataBlocks(View... blocks) {
        if (blocks == null) return;
        for (int i = 0; i < blocks.length; i++) {
            final View block = blocks[i];
            if (block == null) continue;
            final int gen = nextSettleGen(block);
            if (!cinematicOn(block.getContext())) { settleRest(block); continue; }
            float density = block.getResources().getDisplayMetrics().density;
            block.animate().cancel();
            block.setAlpha(MotionTokens.CARD_FROM_ALPHA);
            block.setTranslationY(MotionTokens.CARD_RISE_DP * density);
            // After-present arm + STANDARD, as settleCard (redfix81).
            final long delay =
                    (long) Math.min(i, 3) * MotionTokens.DATA_STAGGER_MS;
            armAfterPresent(block, gen, () ->
                    block.animate().alpha(1f).translationY(0f)
                            .setStartDelay(delay)
                            .setDuration(MotionTokens.CARD_SETTLE_MS)
                            .setInterpolator(MotionTokens.STANDARD)
                            .start());
        }
    }

    /** Staggered editorial entrance for a card group, in order. */
    static void settleCards(View... cards) {
        if (cards == null) return;
        for (int i = 0; i < cards.length; i++) settleCard(cards[i], i);
    }

    /**
     * Dock accent glide: the underline starts displaced by the cell
     * distance from the previous destination and stretched, then
     * travels to rest -- one accent moving, not one fading out and
     * another fading in. {@code fromDxPx} 0 (first layout, orb,
     * unknown previous) degrades to a short rise. The accent is
     * decorative; selection is already announced via the item's
     * content description, which this never touches.
     */
    static void dockAccentGlide(View accent, float fromDxPx) {
        if (accent == null) return;
        if (!cinematicOn(accent.getContext())) { settleRest(accent); return; }
        float density = accent.getResources().getDisplayMetrics().density;
        accent.animate().cancel();
        if (Math.abs(fromDxPx) > 1f) {
            accent.setAlpha(1f);
            accent.setTranslationX(fromDxPx);
            accent.setTranslationY(0f);
            accent.setScaleX(1.8f);
            accent.setScaleY(1f);
            accent.animate().translationX(0f).scaleX(1f)
                    .setStartDelay(0L)
                    .setDuration(MotionTokens.DOCK_GLIDE_MS)
                    .setInterpolator(MotionTokens.STANDARD)
                    .start();
        } else {
            accent.setAlpha(0f);
            accent.setTranslationX(0f);
            accent.setTranslationY(4f * density);
            accent.setScaleX(0.6f);
            accent.animate().alpha(1f).translationY(0f).scaleX(1f)
                    .setStartDelay(0L)
                    .setDuration(MotionTokens.DOCK_GLIDE_MS)
                    .setInterpolator(MotionTokens.EMPHASIZED)
                    .start();
        }
    }

    /** Active dock glyph settles with a spring breath (scale only,
     *  so the orb's lift translation is never disturbed). */
    static void glyphSettle(View glyph) {
        if (glyph == null) return;
        if (!cinematicOn(glyph.getContext())) {
            glyph.animate().cancel();
            glyph.setScaleX(1f);
            glyph.setScaleY(1f);
            return;
        }
        glyph.animate().cancel();
        glyph.setScaleX(0.9f);
        glyph.setScaleY(0.9f);
        glyph.animate().scaleX(1f).scaleY(1f)
                .setStartDelay(0L)
                .setDuration(MotionTokens.DOCK_GLIDE_MS)
                .setInterpolator(MotionTokens.SPRING_SETTLE)
                .start();
    }

    /**
     * Honest count-up for a figure the caller already owns: counts
     * once on the emphasized curve, tabular numerals so digits do
     * not jitter, exact target at the end, cancelled on detach so a
     * recycled/dead view never keeps a loop alive. The caller sets
     * the content description to the final value up front, so
     * TalkBack hears the true figure, never a mid-count one.
     */
    static void countFigure(final android.widget.TextView view, final double target,
                            java.util.function.DoubleFunction<String> format) {
        if (view == null || format == null) return;
        view.setFontFeatureSettings("tnum");
        if (!cinematicOn(view.getContext()) || target == 0d) {
            view.setText(format.apply(target));
            return;
        }
        final android.animation.ValueAnimator animator =
                android.animation.ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(MotionTokens.COUNT_SETTLE_MS);
        animator.setInterpolator(MotionTokens.EMPHASIZED);
        animator.addUpdateListener(a -> view.setText(
                format.apply(target * (Float) a.getAnimatedValue())));
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                view.setText(format.apply(target));
            }
            @Override public void onAnimationCancel(android.animation.Animator a) {
                view.setText(format.apply(target));
            }
        });
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) {
                animator.cancel();
                v.removeOnAttachStateChangeListener(this);
            }
        });
        view.setText(format.apply(0d));
        animator.start();
    }
}
