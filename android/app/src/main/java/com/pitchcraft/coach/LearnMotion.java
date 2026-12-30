package com.pitchcraft.coach;
/* R9 closure cluster D (12 Dec 2026): presentation rebuilt on PremiumUi (R4) +
   PremiumShell (R5) via PremiumUi — headline/labels/numbers at rest,
   diagram/pitch/photo leads, prose in drawers. Logic, data, honesty labels
   and content descriptions unchanged. See NOTES.md in the lane package. */

import android.animation.ValueAnimator;
import android.view.View;
import android.widget.TextView;

/**
 * Motion for the Learn screens (Lane B, ui-ux-transformation, 3 Dec 2026).
 *
 * <p>Life direction (owner, 3 Dec 2026, 18:02): the screens themselves must move — a lesson opens
 * alive, steps animate in sequence, numbers count up. What this class does is deliberately
 * small and safe: a staggered fade-and-rise entrance for views LearnHub already owns, and a
 * count-up for a numeral it already owns. It draws nothing and decides nothing about content.
 *
 * <p>What it does NOT do (other owners — see CONTRACT.md): the pitch diagram drawing itself
 * stroke by stroke when a lesson opens is {@code AnimatedSceneView}'s job (it owns the stage);
 * the step bar's segment animation is {@code EditorialUi.stepBar}'s; the mastery ring's count-up
 * is {@code PremiumVisuals.ProgressRing}'s. This class only animates views in LearnHub's own
 * layout, so a failure here degrades to "appears instantly" and never to a missing screen.
 *
 * <p>Entrance animations run once per Learn page visit for the cover and the journey (LearnHub
 * guards them with a flag — replaying them on every return would be janky). The lesson stage
 * animates on every step render, because each new scene arriving is the point.
 *
 * <p>Purple direction (T3, 4 Dec 2026): reviewed, no change. This class draws nothing and
 * holds no colour, so the purple restyle does not touch it — the entrance (300 ms) and the
 * numeral count-up (600 ms) are the Learn motion, and the 875 ms tactical token
 * ({@code TrequoTheme.MOTION_TACTICAL_MS}) still governs phase changes on the study side.
 * Durations are deliberately left exactly as they were: motion is chrome, but a restyle
 * must not silently retime it.
 */
final class LearnMotion {

    private LearnMotion() {
    }

    /**
     * Fades a view in while it rises 16dp, starting after {@code delayMs}. Safe to call on any
     * view: when the animator cannot run (detached view, animations disabled) the view is left
     * fully visible.
     */
    static void staggerIn(View view, long delayMs) {
        if (view == null) return;
        // Audit item 5 (10 Dec 2026): reduced motion skips the entrance — the
        // view appears in its final state instead of fading/rising in.
        if (TrequoTheme.reduceMotion(view.getContext())) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
            return;
        }
        float rise = MotionTokens.CARD_RISE_DP
                * view.getResources().getDisplayMetrics().density;
        view.setAlpha(MotionTokens.CARD_FROM_ALPHA);
        view.setTranslationY(rise);
        view.setScaleX(MotionTokens.CARD_FROM_SCALE);
        view.setScaleY(MotionTokens.CARD_FROM_SCALE);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setInterpolator(MotionTokens.EMPHASIZED)
                .setStartDelay(Math.min(Math.max(0L, delayMs),
                        SessionMotion.editorialStaggerDelayMs(6)))
                .setDuration(MotionTokens.CARD_SETTLE_MS).start();
    }

    /**
     * Counts a numeral up from 0 to {@code target} over ~600ms, prefixed by {@code prefix}
     * (e.g. the review glyph). A target of 0 or below is set immediately with no animation.
     */
    static void countUp(TextView view, int target, String prefix) {
        if (view == null) return;
        // Audit item 5 (10 Dec 2026): reduced motion (or a target of 0 or
        // below) sets the final numeral immediately, with no count-up.
        if (target <= 0 || TrequoTheme.reduceMotion(view.getContext())) {
            view.setText(view.getContext().getString(R.string.ui_prefix_count,
                    prefix, Math.max(0, target)));
            return;
        }
        ValueAnimator animator = ValueAnimator.ofInt(0, target);
        animator.setDuration(MotionTokens.COUNT_SETTLE_MS);
        animator.setInterpolator(MotionTokens.EMPHASIZED);
        view.setFontFeatureSettings("tnum");
        animator.addUpdateListener(a -> view.setText(view.getContext().getString(
                    R.string.ui_prefix_count, prefix, (Integer) a.getAnimatedValue())));
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                view.setText(view.getContext().getString(
                        R.string.ui_prefix_count, prefix, target));
            }
            @Override public void onAnimationCancel(android.animation.Animator a) {
                view.setText(view.getContext().getString(
                        R.string.ui_prefix_count, prefix, target));
            }
        });
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) {
                animator.cancel();
                v.removeOnAttachStateChangeListener(this);
            }
        });
        animator.start();
    }
}
