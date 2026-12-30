package com.pitchcraft.coach;

import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Shared accessibility + micro-interaction punctuation (upgrade lane 10, 12 Dec 2026).
 *
 * <p>Before this, {@code setAccessibilityHeading} appeared in exactly one file and
 * {@code announceForAccessibility} in eight, so TalkBack heading navigation found almost
 * nothing and outcome moments (prediction locked, reveal, rubric) were often silent.
 * This helper is the one place those semantics are set; shared builders in
 * {@link TrequoUi}/{@link EditorialUi} and the scene/decision/debrief flows call it.
 *
 * <p>Punctuation rule: haptic + a 150-250 ms settle ONLY for a learning outcome the
 * learner caused — prediction locked, answer revealed, evidence gained, ladder rung.
 * Never for navigation, scrolling or decoration. Under reduced motion there is no
 * animation at all: the spoken announcement (and the already-visible text) is the
 * equivalent, so nothing is communicated by motion alone.
 *
 * <p>minSdk is 26; heading/screen-reader-focusable flags are API 28+, so they are
 * guarded. On API 26-27 the content descriptions and announcements still apply.
 */
final class TrequoA11y {

    private TrequoA11y() {
    }

    /** Outcome moments that may punctuate. Anything else must not call {@link #punctuate}. */
    enum Moment { PREDICTION_LOCKED, REVEAL, EVIDENCE_GAIN, LADDER_RUNG }

    /** Punctuation duration: inside the 150-250 ms band, or 0 under reduced motion. Pure. */
    static long punctuationMs(boolean reducedMotion) {
        return reducedMotion ? 0L : 180L;
    }

    /** True when the settle animation may run. Pure. */
    static boolean shouldAnimate(boolean reducedMotion) {
        return punctuationMs(reducedMotion) > 0;
    }

    /** Canvas surface semantics (P1-12): one focusable stop whose spoken
     *  label the surface updates as its drawn state changes. Call again
     *  with the new label on every selection/state change. */
    static <T extends View> T canvasSurface(T view, CharSequence label) {
        if (view == null) return null;
        view.setContentDescription(label);
        view.setFocusable(true);
        if (Build.VERSION.SDK_INT >= 28) view.setScreenReaderFocusable(true);
        return view;
    }

    /** Canvas label size: drawn type follows fontScale, capped (P1-12). */
    static float canvasTextSp(android.content.Context c, float baseSp) {
        float scale = c.getResources().getConfiguration().fontScale;
        return baseSp * Math.min(1.3f, Math.max(1f, scale));
    }

    /** Marks a view as a TalkBack heading so heading navigation lands on it. */
    static <T extends View> T heading(T view) {
        if (view != null && Build.VERSION.SDK_INT >= 28) view.setAccessibilityHeading(true);
        return view;
    }

    /**
     * Groups a container into one TalkBack stop carrying {@code description}; children
     * are not separately focusable. Only for non-interactive blocks (stat cards, rubric
     * rows, state cards) — never wrap controls the learner must reach individually.
     */
    static <T extends View> T group(T view, CharSequence description) {
        if (view == null) return null;
        if (description != null) view.setContentDescription(description);
        hideDescendants(view);
        if (Build.VERSION.SDK_INT >= 28) view.setScreenReaderFocusable(true);
        // Non-interactive groups are one spoken stop, not a keyboard stop.
        view.setFocusable(view.isClickable());
        return view;
    }

    /** One TalkBack stop: descendants stop being separate fragments. */
    static void hideDescendants(View view) {
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) view;
            for (int i = 0; i < g.getChildCount(); i++) {
                View child = g.getChildAt(i);
                // Never downgrade a stronger hiding the builder already set:
                // NO_HIDE_DESCENDANTS (e.g. PremiumStage.phaseRail cells) also
                // covers children added later, plain NO does not.
                if (child.getImportantForAccessibility()
                        != View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS) {
                    child.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                }
                hideDescendants(child);
            }
        }
    }

    static <T extends View> T oneStop(T view, CharSequence description) {
        return group(view, description);
    }

    /** Marks a decorative view so TalkBack skips it entirely. */
    static <T extends View> T decorative(T view) {
        if (view != null) {
            view.setContentDescription(null);
            view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        return view;
    }

    /**
     * Gives a tappable container/row/card/TextView the Button role TalkBack
     * expects. The role is claimed only while the host is actually clickable:
     * factories build some rows clickable and callers then disable them (the
     * team-talk bench, conditional cards), and a disabled row must not
     * announce as a button it no longer is.
     */
    static <T extends View> T buttonRole(T view) {
        if (view == null) return null;
        // W5: a button-role host must be reachable. 233 call sites relied
        // on each builder remembering setFocusable(true); the ones that
        // forgot were TalkBack/keyboard dead ends. Focusability is set
        // here once; the node still only claims Button + focusable while
        // the host is actually clickable, so a row a caller later
        // disables does not announce as a button it no longer is.
        view.setFocusable(true);
        if (Build.VERSION.SDK_INT >= 28) view.setScreenReaderFocusable(true);
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (host.isClickable()) {
                    info.setClassName("android.widget.Button");
                    info.setFocusable(true);
                } else {
                    info.setFocusable(false);
                }
            }
        });
        return view;
    }

    /**
     * Gives a checkable row (TickRow) the native CheckBox / RadioButton
     * semantics TalkBack expects: the stock class, checkable, and the live
     * checked state read from {@code checked} at node-build time, so the
     * node can never disagree with the drawn tick. This is the checkable
     * counterpart of {@link #buttonRole} — a tick row must not announce as
     * a plain Button.
     */
    static <T extends View> T checkableRole(T view, boolean radio,
                                            java.util.function.BooleanSupplier checked) {
        if (view == null) return null;
        // W5: same reachability rule as buttonRole (see there).
        view.setFocusable(true);
        if (Build.VERSION.SDK_INT >= 28) view.setScreenReaderFocusable(true);
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(radio
                        ? "android.widget.RadioButton" : "android.widget.CheckBox");
                info.setCheckable(true);
                info.setChecked(checked != null && checked.getAsBoolean());
            }
        });
        return view;
    }

    /**
     * Expandable counterpart of {@link #buttonRole}: a show-more / disclosure
     * toggle announces as a Button carrying its live expanded state, read
     * from {@code expanded} at node-build time so TalkBack can never hear
     * "collapsed" over an open section (or the reverse after a re-render).
     * The expand/collapse actions are exposed so switch/voice control can
     * drive the toggle without a tap. Replaces any buttonRole delegate.
     */
    static <T extends View> T expandableRole(T view,
                                             java.util.function.BooleanSupplier expanded) {
        if (view == null) return null;
        view.setFocusable(true);
        if (Build.VERSION.SDK_INT >= 28) view.setScreenReaderFocusable(true);
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                boolean open = expanded != null && expanded.getAsBoolean();
                if (host.isClickable()) {
                    info.setClassName("android.widget.Button");
                    info.setFocusable(true);
                    // setExpandedState(int) is API 36+; there is no
                    // setExpanded(boolean) on the node. Below 36 the
                    // API 30 stateDescription carries the same state.
                    if (Build.VERSION.SDK_INT >= 36) {
                        info.setExpandedState(open
                                ? AccessibilityNodeInfo.EXPANDED_STATE_FULL
                                : AccessibilityNodeInfo.EXPANDED_STATE_COLLAPSED);
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        info.setStateDescription(open ? "expanded" : "collapsed");
                    }
                    info.addAction(open
                            ? AccessibilityNodeInfo.AccessibilityAction.ACTION_COLLAPSE
                            : AccessibilityNodeInfo.AccessibilityAction.ACTION_EXPAND);
                } else {
                    info.setFocusable(false);
                }
            }

            @Override public boolean performAccessibilityAction(View host, int action,
                                                                android.os.Bundle args) {
                boolean open = expanded != null && expanded.getAsBoolean();
                if ((action == AccessibilityNodeInfo.ACTION_EXPAND && !open)
                        || (action == AccessibilityNodeInfo.ACTION_COLLAPSE && open)) {
                    return host.performClick();
                }
                return super.performAccessibilityAction(host, action, args);
            }
        });
        return view;
    }

    /**
     * Marks a view as a polite live region: when its text/description changes in
     * place (async status, result, count), TalkBack speaks the new value without
     * moving focus. Polite only — assertive is reserved for true interruptions,
     * which this app does not produce. Use on status/result text that updates
     * after an async operation, not on static copy.
     */
    static <T extends View> T liveRegion(T view) {
        if (view != null) view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        return view;
    }

    /** Speaks a message without moving focus. Null/blank is a no-op. */
    static void announce(View view, CharSequence message) {
        if (view == null || message == null || message.toString().trim().isEmpty()) return;
        android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager)
                view.getContext().getSystemService(android.content.Context.ACCESSIBILITY_SERVICE);
        if (am != null && am.isEnabled()) view.announceForAccessibility(message);
    }

    /**
     * Outcome punctuation: one haptic tick, a short settle on {@code view}, and the
     * spoken outcome. Reduced motion removes the settle only — haptic and speech stay,
     * so the moment is never motion-only. {@code spoken} may be null when the caller
     * already announced through a live status line.
     */
    static void punctuate(View view, Moment moment, CharSequence spoken) {
        if (view == null || moment == null) return;
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        boolean reduced = TrequoTheme.reduceMotion(view.getContext());
        if (shouldAnimate(reduced)) {
            view.animate().cancel();
            view.setAlpha(0.55f);
            view.animate().alpha(1f).setDuration(punctuationMs(reduced)).start();
        } else {
            view.animate().cancel();
            view.setAlpha(1f);
        }
        announce(view, spoken);
    }
}
