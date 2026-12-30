package com.pitchcraft.coach;

import android.content.Context;
import android.content.res.Configuration;

/**
 * Large-screen and landscape rules for the programmatic UI (audit item 5, 10 Dec 2026).
 *
 * <p>The app has no XML layouts — every screen is built in code — so there is no
 * {@code layout-sw600dp} qualifier to lean on. These are the runtime equivalents:
 * {@code smallestScreenWidthDp} for tablets/foldables unfolded, {@code screenWidthDp}
 * for the two-column threshold, {@code orientation} for landscape. The pure width
 * math lives in static methods taking dp values so unit tests can cover it without
 * a device; only the {@link Context} overloads touch Android.
 *
 * <p>What this does NOT do: it cannot prove how a screen looks on a real tablet,
 * foldable or landscape phone. That still needs a device pass (see the item-5
 * report); the two-column drill list and the rotation fixes that use this helper
 * are code-level only until then.
 */
final class ScreenLayout {

    private ScreenLayout() {
    }

    /** Tablets and foldables unfolded: smallest width 600dp and up. */
    static final int TABLET_SMALLEST_WIDTH_DP = 600;
    /** Refactor slice 4 (13 Dec 2026): at/above this window width the
     *  destination bar becomes a left rail and content is capped. */
    static final int RAIL_MIN_WIDTH_DP = 600;
    static final int RAIL_WIDTH_DP = 80;
    /** Max shell content column width (pads included) on wide windows. */
    static final int MAX_CONTENT_DP = 640;
    /** Reader measure cap in characters (slice 4): prose never wider. */
    static final int READER_MEASURE_CH = 75;
    /** A two-column drill list needs this much width; below it, one column. */
    static final int TWO_COLUMN_MIN_WIDTH_DP = 700;

    /** True on tablets and unfolded foldables. */
    static boolean isTablet(Configuration config) {
        return config != null && config.smallestScreenWidthDp >= TABLET_SMALLEST_WIDTH_DP;
    }

    /** True when the device is in landscape. */
    static boolean isLandscape(Configuration config) {
        return config != null && config.orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    /** Columns for a drill-style list at a given width in dp. Pure, unit-tested. */
    static int columnsForWidthDp(int widthDp) {
        return columnsForWidthDp(widthDp, 1f);
    }

    /**
     * Width the layout effectively has once large text is accounted for (lane 10,
     * 12 Dec 2026): at 2.0x font scale a 700dp tablet has the reading room of a
     * 350dp phone, so two columns of enlarged text would crush each other. Pure.
     */
    static int effectiveWidthDp(int widthDp, float fontScale) {
        float scale = fontScale > 0f ? fontScale : 1f;
        return Math.round(widthDp / Math.max(1f, scale));
    }

    /** Font-scale-aware columns: large text drops back to one column. Pure. */
    static int columnsForWidthDp(int widthDp, float fontScale) {
        return effectiveWidthDp(widthDp, fontScale) >= TWO_COLUMN_MIN_WIDTH_DP ? 2 : 1;
    }

    /** True when the system font scale is in the large-text range this lane designs for. Pure. */
    static boolean isLargeText(float fontScale) {
        return fontScale >= 1.3f;
    }

    /** Nav item minimum height in dp: grows with font scale so scaled labels fit. Pure. */
    static int navItemMinHeightDp(float fontScale) {
        if (fontScale >= 1.6f) return 72;
        if (isLargeText(fontScale)) return 64;
        return 56;
    }

    /** Nav glyph size in dp: the glyph yields room to the label at large text. Pure. */
    static int navGlyphDp(float fontScale) {
        return fontScale >= 1.6f ? 18 : 24;
    }

    /** True when the current screen is wide enough for a two-column drill list. */
    static boolean useTwoColumns(Context context) {
        if (context == null) return false;
        Configuration config = context.getResources().getConfiguration();
        return columnsForWidthDp(config.screenWidthDp, config.fontScale) == 2;
    }

    /** True when the current screen is a tablet (or unfolded foldable). */
    static boolean isTablet(Context context) {
        return context != null && isTablet(context.getResources().getConfiguration());
    }

    /** Premium page padding: 20dp on phones, 32dp once the smallest width is tablet-class. Pure. */
    static int pagePadDpForSmallestWidthDp(int smallestWidthDp) {
        return smallestWidthDp >= TABLET_SMALLEST_WIDTH_DP ? 32 : TrequoTheme.PREMIUM_PAGE_PAD_DP;
    }

    /** Reading measure cap: premium plates never stretch past 720dp of content. Pure. */
    static int contentWidthDp(int screenWidthDp) {
        return Math.max(0, Math.min(screenWidthDp, 720));
    }


    /** True when the screen is in landscape. */
    static boolean isLandscape(Context context) {
        return context != null && isLandscape(context.getResources().getConfiguration());
    }

    /** True when the window is wide enough for the navigation rail. Pure. */
    static boolean useRailForWidthDp(int widthDp) {
        return widthDp >= RAIL_MIN_WIDTH_DP;
    }

    static boolean useRail(Context context) {
        return context != null && useRailForWidthDp(
                context.getResources().getConfiguration().screenWidthDp);
    }

    /**
     * The one shell side pad, in dp: the page pad on phones, growing on wide
     * windows so the content column (window minus rail) centres at
     * {@link #MAX_CONTENT_DP}. The shell applies exactly this pad to header and
     * body, and {@code PremiumShell.bleedPx} negates exactly this pad — bleed
     * and pad can no longer disagree. Pure.
     */
    /** Wide windows (>=840dp) get a two-column measure instead of a
     *  640dp phone column floating in space (P2-07). Pure. */
    static final int WIDE_TWO_COLUMN_DP = 840;
    /** Two-column reflow threshold (P2-07). Pure. */
    static boolean twoColumnForWidthDp(int widthDp) {
        return widthDp >= WIDE_TWO_COLUMN_DP;
    }

    static int maxContentDpFor(int widthDp) {
        return widthDp >= WIDE_TWO_COLUMN_DP ? 1040 : MAX_CONTENT_DP;
    }

    static int shellSidePadDpFor(int widthDp, int smallestWidthDp) {
        int pagePad = pagePadDpForSmallestWidthDp(smallestWidthDp);
        if (widthDp <= 0) return pagePad;
        int columnDp = widthDp - (useRailForWidthDp(widthDp) ? RAIL_WIDTH_DP : 0);
        return Math.max(pagePad, (columnDp - maxContentDpFor(widthDp)) / 2);
    }

    static int shellSidePadDp(Context context) {
        if (context == null) return TrequoTheme.PREMIUM_PAGE_PAD_DP;
        Configuration config = context.getResources().getConfiguration();
        return shellSidePadDpFor(config.screenWidthDp, config.smallestScreenWidthDp);
    }

    /**
     * Reader side pad: at least the page pad, growing so the measure stays at
     * or under {@link #READER_MEASURE_CH} characters (one character ≈ half the
     * body size), capped at {@link #MAX_CONTENT_DP}. Pure.
     */
    static int readerSidePadDpFor(int widthDp, float bodySp) {
        int pagePad = TrequoTheme.PREMIUM_PAGE_PAD_DP;
        if (widthDp <= 0) return pagePad;
        int measureDp = Math.min(MAX_CONTENT_DP,
                Math.round(READER_MEASURE_CH * 0.5f * Math.max(1f, bodySp)));
        return Math.max(pagePad, (widthDp - measureDp) / 2);
    }

    /**
     * Hero height rule: a hero is min-height + wrap, never a fixed height, and
     * its floor never exceeds 40% of the viewport height. Pure.
     */
    static int heroMinHeightDp(int desiredDp, int viewportHeightDp) {
        if (desiredDp <= 0) return 0;
        if (viewportHeightDp <= 0) return desiredDp;
        return Math.min(desiredDp, Math.round(viewportHeightDp * 0.40f));
    }

    /**
     * Task-screen hero cap (audit finding 3, 14 Dec 2026): on a task screen
     * (Decide, Coach K) the hero may take at most ~32% of the viewport height,
     * so the board / ask starts in the first viewport. It never caps text size.
     */
    static final float TASK_HERO_FRACTION = 0.32f;

    /** The 32% cap itself, in dp. Unknown viewport (<=0) = no cap known, 0. Pure. */
    static int heroTaskCapDp(int viewportHeightDp) {
        if (viewportHeightDp <= 0) return 0;
        return Math.round(viewportHeightDp * TASK_HERO_FRACTION);
    }

    /** A task hero's height: its desired height, capped at 32% of viewport. Pure. */
    static int heroTaskHeightDp(int desiredDp, int viewportHeightDp) {
        if (desiredDp <= 0) return 0;
        int cap = heroTaskCapDp(viewportHeightDp);
        return cap <= 0 ? desiredDp : Math.min(desiredDp, cap);
    }
}
