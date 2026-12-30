package com.pitchcraft.coach;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
/**
 * Shrink-on-scroll dock + collapsible masthead, extracted from
 * PremiumShell/MainActivity by the train26 integrator (2026-12-30)
 * so neither god file grows: code-gates C-13 ceilings are a split
 * instruction, not a number to raise. Behaviour is the tab-bar
 * lane's verbatim: the flat dock recedes while reading and returns
 * near the top or after a deliberate scroll back up; geometry only,
 * labels/descriptions/order/TalkBack untouched, rail never shrinks.
 */
final class DockShrink {
    private boolean shrunk;
    private int upAccumPx;

    /** Wire the page scroll to dock + masthead shrink, with hysteresis. */
    void attach(View scroll, LinearLayout nav, LinearLayout header) {
        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            float density = v.getResources().getDisplayMetrics().density;
            int dy = y - oldY;
            if (dy < 0) upAccumPx += -dy; else if (dy > 0) upAccumPx = 0;
            boolean next = dockShrunkFor(Math.round(y / density),
                    Math.round(upAccumPx / density), shrunk);
            if (next != shrunk) {
                shrunk = next;
                if (!next) upAccumPx = 0;
                setDockShrunk(nav, next);
                setHeaderCollapsed(header, next);
            }
        });
    }

    // ---- Shrink-on-scroll dock + collapsible masthead (tab-bar lane
    // 2026-12-30, ref @arshan.adili Dgtu1cRyLXi, Exhibit translation).
    // The museum plaque recedes while the room is being read and
    // returns at the top or on a deliberate scroll back up. It never
    // floats, never loses a label, never drops below a 52dp cell:
    // shrink is air and glyph only, so TalkBack order, content
    // descriptions and the >=48dp target contract are untouched, and
    // XL labels still grow the bar past both minima (wrap-content).

    /** Dock cell floor at rest / shrunk; both stay above 48dp. */
    static final int DOCK_ITEM_MIN_DP = 64;
    static final int DOCK_ITEM_SHRUNK_MIN_DP = 52;
    /** Whole-bar floor at rest / shrunk. */
    static final int DOCK_BAR_SHRUNK_MIN_DP = 56;
    /** Scroll depth (dp) before the dock may recede. */
    static final int DOCK_SHRINK_AFTER_DP = 120;
    /** Near the top the dock is always full size. */
    static final int DOCK_EXPAND_TOP_DP = 24;
    /** Accumulated upward travel (dp) that brings the dock back. */
    static final int DOCK_EXPAND_UP_DP = 48;

    /**
     * Shrink decision with hysteresis, pure. {@code upAccumDp} is the
     * caller's accumulated upward travel since the dock shrank (reset
     * on any downward move), so one fling tick never flickers the bar
     * and the reserved-band resize cannot feed back into itself.
     */
    static boolean dockShrunkFor(int scrollYDp, int upAccumDp, boolean shrunk) {
        if (scrollYDp < DOCK_EXPAND_TOP_DP) return false;
        if (!shrunk) return scrollYDp > DOCK_SHRINK_AFTER_DP;
        return upAccumDp < DOCK_EXPAND_UP_DP;
    }

    /**
     * Apply the shrunk/resting dock geometry in place: glyph box,
     * label/accent air and cell/bar minima only. Labels, accent,
     * hairline ground, order and descriptions are never touched.
     * Rail (vertical) never shrinks: it costs no reading height.
     */
    static void setDockShrunk(LinearLayout nav, boolean shrunk) {
        if (nav == null || nav.getOrientation() != LinearLayout.HORIZONTAL) return;
        Context c = nav.getContext();
        nav.setMinimumHeight(PremiumUi.dp(c,
                shrunk ? DOCK_BAR_SHRUNK_MIN_DP : TrequoTokens.NAV_PILL_DP));
        int glyphDp = shrunk ? 20 : PremiumUi.NAV_GLYPH_DP;
        for (int i = 0; i < nav.getChildCount(); i++) {
            if (!(nav.getChildAt(i) instanceof LinearLayout)) continue;
            LinearLayout item = (LinearLayout) nav.getChildAt(i);
            item.setMinimumHeight(PremiumUi.dp(c,
                    shrunk ? DOCK_ITEM_SHRUNK_MIN_DP : DOCK_ITEM_MIN_DP));
            if (item.getChildCount() > 0) {
                View glyph = item.getChildAt(0);
                LinearLayout.LayoutParams glp =
                        (LinearLayout.LayoutParams) glyph.getLayoutParams();
                glp.width = PremiumUi.dp(c, glyphDp);
                glp.height = PremiumUi.dp(c, glyphDp);
                glyph.setLayoutParams(glp);
            }
            for (int j = 1; j < item.getChildCount(); j++) {
                View child = item.getChildAt(j);
                if (child.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams lp =
                            (LinearLayout.LayoutParams) child.getLayoutParams();
                    lp.topMargin = PremiumUi.dp(c, shrunk ? 2 : 4);
                    child.setLayoutParams(lp);
                }
            }
        }
        nav.requestLayout();
    }

    /**
     * Collapsible masthead (rail only on screen; phone titles scroll
     * with their room already): top air and rule air tighten while
     * reading, wordmark and section kicker keep size, target and
     * description. No text is hidden at any width or font scale.
     */
    static void setHeaderCollapsed(LinearLayout header, boolean collapsed) {
        if (header == null) return;
        Context c = header.getContext();
        header.setPadding(header.getPaddingLeft(),
                PremiumUi.dp(c, collapsed ? 8 : 16),
                header.getPaddingRight(), header.getPaddingBottom());
        if (header.getChildCount() > 1
                && header.getChildAt(1).getLayoutParams()
                        instanceof LinearLayout.LayoutParams) {
            View rule = header.getChildAt(1);
            LinearLayout.LayoutParams rp =
                    (LinearLayout.LayoutParams) rule.getLayoutParams();
            rp.topMargin = PremiumUi.dp(c, collapsed ? 6 : 12);
            rule.setLayoutParams(rp);
        }
        header.requestLayout();
    }
}
