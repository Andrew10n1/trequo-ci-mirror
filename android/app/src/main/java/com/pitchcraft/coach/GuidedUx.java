package com.pitchcraft.coach;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Guided-UX primitives (lane 3, 21 Dec 2026): first-visit explanation, empty state with a
 * next action, and error recovery with fixed localised copy. One mechanism for every route
 * so guidance cannot drift per screen.
 *
 * <p>Rules: static only (no entrance or settle animation, so the card is identical under
 * reduced motion); every string is an {@code R.string} with EN in values/ and DE in
 * values-de/; actions reuse {@link TrequoUi} builders (52/56dp targets, Button role);
 * TalkBack order is heading, body, primary action, dismiss. Dismissal persists per route
 * in the existing {@link KeyValueStore} and is announced, never toast-only. Raw exception
 * text is never shown: callers log it and show {@link #errorWithRecovery}.
 */
final class GuidedUx {

    private GuidedUx() {
    }

    /** Routes that may show a first-visit card. Keep in sync with Settings reset (P1). */
    static final String[] ROUTES = {"learn", "analysehome", "create", "coach", "boardpro"};

    /** Store key for one route's dismissal. Pure; route is sanitised to [a-z0-9_]. */
    static String seenKey(String route) {
        String clean = route == null ? "" : route.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9_]", "_");
        return "guided.seen." + clean;
    }

    /** True when the first-visit card for {@code route} has not been dismissed. Pure. */
    static boolean shouldShow(KeyValueStore store, String route) {
        return store == null || !"1".equals(store.get(seenKey(route), ""));
    }

    /** Records dismissal so the card never reappears uninvited. */
    static void markSeen(KeyValueStore store, String route) {
        if (store != null) store.put(seenKey(route), "1");
    }

    /**
     * First-visit card for one route, or null when already dismissed. The primary action is
     * optional (pass 0/null for explanation-only); dismiss is always present, labelled, and
     * removes the card in place without a re-render, so scroll and drafts survive.
     */
    // Deliberate: dismissing the guided card returns TalkBack focus to its parent instead
    // of dropping it to the top of the screen.
    @android.annotation.SuppressLint("AccessibilityFocus")
    static LinearLayout firstVisitCard(Context c, final KeyValueStore store, final String route,
                                       int titleRes, int bodyRes, int actionRes,
                                       final Runnable action) {
        if (!shouldShow(store, route)) return null;
        final LinearLayout card = TrequoUi.card(c);
        card.setTag("guided-first-" + route);
        card.addView(TrequoUi.headingText(c, c.getString(titleRes),
                TrequoTheme.TEXT_HEADING + 3, TrequoTheme.TEXT));
        TextView body = TrequoUi.text(c, c.getString(bodyRes),
                TrequoTheme.TEXT_BODY, TrequoTheme.TEXT_SECONDARY, false);
        body.setPadding(0, TrequoTheme.space(c, 2), 0, TrequoTheme.space(c, 2));
        card.addView(body);
        if (action != null && actionRes != 0) {
            card.addView(TrequoUi.primaryButton(c, c.getString(actionRes), action));
        }
        card.addView(TrequoUi.secondaryButton(c, c.getString(R.string.guided_dismiss), () -> {
            markSeen(store, route);
            ViewGroup parent = (ViewGroup) card.getParent();
            if (parent != null) {
                parent.removeView(card);
                parent.setFocusable(true);
                parent.requestFocus();
                parent.performAccessibilityAction(
                        android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                TrequoA11y.announce(parent, c.getString(R.string.guided_dismissed));
            }
        }));
        return card;
    }

    /** Empty state whose button performs the next step instead of only describing it. */
    static LinearLayout emptyWithNext(Context c, int titleRes, int bodyRes,
                                      int actionRes, Runnable action) {
        return TrequoUi.stateCard(c, "empty", c.getString(titleRes), c.getString(bodyRes),
                action == null ? null : c.getString(actionRes), action);
    }

    /** Error state with fixed recovery copy. The caller logs the real exception. */
    static LinearLayout errorWithRecovery(Context c, Runnable retry) {
        return TrequoUi.stateCard(c, "error", c.getString(R.string.guided_error_title),
                c.getString(R.string.guided_error_body),
                retry == null ? null : c.getString(R.string.guided_retry), retry);
    }
}
