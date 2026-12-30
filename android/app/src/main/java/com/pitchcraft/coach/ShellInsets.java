package com.pitchcraft.coach;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;

import java.util.WeakHashMap;

/**
 * WindowInsets / safe-area authority (refactor slice 4, staged 13 Dec 2026).
 *
 * <p>Before this slice the app had zero {@code WindowInsets} references:
 * the shell relied on the window not being edge-to-edge, heroes bled by a
 * negative margin that assumed a 16dp page pad the body does not have
 * (the body pads {@link PremiumUi#PAGE_PAD_DP} = 20dp, so every bleed hero
 * stopped 4dp short of the edge), and the session overlay added to the
 * decor view had no safe-area handling at all.
 *
 * <p>Framework API only, deliberately: the app has no androidx.core
 * implementation dependency (checked in the staged build file 13 Dec 2026:
 * only junit / robolectric / androidx.test test dependencies), so
 * {@code ViewCompat}/{@code WindowInsetsCompat} would mean a new
 * dependency for one listener. minSdk is 26, compileSdk 34:
 * <ul>
 *   <li>API 30+: {@code WindowInsets.getInsets(Type.systemBars() |
 *       Type.displayCutout())} plus {@code Type.ime()} separately.</li>
 *   <li>API 28–29: system window insets + display-cutout safe insets;
 *       no IME inset (the window resize behaviour covers the keyboard,
 *       exactly as before this slice).</li>
 *   <li>API 26–27: system window insets only.</li>
 * </ul>
 *
 * <p>Insets are only correct once the window draws edge-to-edge:
 * {@link #edgeToEdge(Activity)} must be called before the content view is
 * set, otherwise the system has already inset the content and adding the
 * insets again as padding double-pads every surface. The listeners here
 * never consume the insets, so overlays added to the decor view (the
 * immersive session) still receive them and apply their own via
 * {@link #applyOverlay}.
 *
 * <p>Base paddings are captured once per view (first apply wins) so
 * repeated inset dispatches — rotation, keyboard, gesture-bar changes —
 * recompute from the design values instead of accumulating.
 *
 * <p>Presentation only: no learning logic, scoring, storage or copy.
 */
final class ShellInsets {

    private ShellInsets() {
    }

    /** Safe-area values in px. {@code imeBottom} is 0 below API 30. */
    static final class Values {
        final int left;
        final int top;
        final int right;
        final int bottom;
        final int imeBottom;

        Values(int left, int top, int right, int bottom, int imeBottom) {
            this.left = Math.max(0, left);
            this.top = Math.max(0, top);
            this.right = Math.max(0, right);
            this.bottom = Math.max(0, bottom);
            this.imeBottom = Math.max(0, imeBottom);
        }

        static final Values NONE = new Values(0, 0, 0, 0, 0);
    }

    /**
     * Extra bottom padding scrollable content needs so its last item can
     * scroll clear of the keyboard: the part of the IME height not already
     * covered by chrome below the scroll area (nav bar + its inset, or the
     * navigation-bar inset alone when the nav is hidden). Pure.
     */
    static int imeExtraPx(int imeBottom, int coveredBelowPx) {
        return Math.max(0, imeBottom - Math.max(0, coveredBelowPx));
    }

    /** Extract safe-area values from framework insets, API-gated. */
    static Values from(WindowInsets insets) {
        if (insets == null) return Values.NONE;
        if (Build.VERSION.SDK_INT >= 30) {
            Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsets.Type.ime());
            return new Values(bars.left, bars.top, bars.right, bars.bottom, ime.bottom);
        }
        int left = insets.getSystemWindowInsetLeft();
        int top = insets.getSystemWindowInsetTop();
        int right = insets.getSystemWindowInsetRight();
        int bottom = insets.getSystemWindowInsetBottom();
        if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
            left = Math.max(left, insets.getDisplayCutout().getSafeInsetLeft());
            top = Math.max(top, insets.getDisplayCutout().getSafeInsetTop());
            right = Math.max(right, insets.getDisplayCutout().getSafeInsetRight());
            bottom = Math.max(bottom, insets.getDisplayCutout().getSafeInsetBottom());
        }
        return new Values(left, top, right, bottom, 0);
    }

    /**
     * Draw behind the status/navigation bars and into the cutout area;
     * the listeners in this class then pad content back into the safe
     * area. Call before {@code setContentView}. Bar colours are the
     * caller's (the shell already paints them the ground colour).
     */
    /** The one decor-view access point (ui_dialog decor baseline):
     * transient plates/overlays and ActivityShell save/restore route
     * through here instead of hand-rolling decor access per host. */
    static android.view.View decorView(Activity activity) {
        return activity == null || activity.getWindow() == null
                ? null : activity.getWindow().getDecorView();
    }

    static void edgeToEdge(Activity activity) {
        if (activity == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            activity.getWindow().setDecorFitsSystemWindows(false);
        } else {
            decorView(activity).setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams attrs = activity.getWindow().getAttributes();
            attrs.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            activity.getWindow().setAttributes(attrs);
        }
    }

    // Base design paddings, captured once per view. Weak keys: a rebuilt
    // shell must not leak the old view tree.
    private static final WeakHashMap<View, int[]> BASE_PAD = new WeakHashMap<>();
    private static final WeakHashMap<View, Runnable> REAPPLIERS = new WeakHashMap<>();
    // Extra scroll reserve for floating chrome above the dock (the
    // search disc): px beyond the dock clear, set by the shell owner.
    private static final WeakHashMap<View, Integer> BOTTOM_RESERVE = new WeakHashMap<>();

    /** Last status-bar inset in px: full-bleed photo covers pull up by this much to sit under the clock. */
    static int lastTopPx;

    /** Last navigation-bar inset in px: the floating dock sits this
     *  far above the window bottom, so first-viewport geometry that
     *  must clear the dock (Home rail peek) counts it. */
    static int lastBottomPx;

    /**
     * Re-captures a view's current padding as its design base. The shell
     * owner calls this after deliberately resetting a design pad
     * (MainActivity.showPage), before {@link #reapply} layers the live
     * insets back on; without it the first-captured base went stale and
     * the reset wiped the inset/reserve additions entirely.
     */
    static void updateBasePad(View v) {
        if (v == null) return;
        BASE_PAD.put(v, new int[]{v.getPaddingLeft(), v.getPaddingTop(),
                v.getPaddingRight(), v.getPaddingBottom()});
    }

    private static int[] basePad(View v) {
        int[] base = BASE_PAD.get(v);
        if (base == null) {
            base = new int[]{v.getPaddingLeft(), v.getPaddingTop(),
                    v.getPaddingRight(), v.getPaddingBottom()};
            BASE_PAD.put(v, base);
        }
        return base;
    }

    /**
     * Re-run the last inset application for a root whose chrome visibility
     * changed without a new inset dispatch (header hidden on Home /
     * landscape: the status-bar inset moves from header to body).
     */
    static void reapply(View root) {
        Runnable r = root == null ? null : REAPPLIERS.get(root);
        if (r != null) r.run();
    }

    /**
     * Search-disc band: reservePx > 0 means the 48dp disc is visible
     * IN the dock band; applyShell narrows the pill by that width
     * (48 + 8 gap) at the end so disc and pill never overlap content
     * or each other. 0 when the disc is hidden (rail/lesson/search).
     * Single authority on every inset dispatch, so a reapply (header
     * hide, IME, rotation) can never wipe it.
     */
    static void setBottomChromeReserve(View root, int reservePx) {
        if (root == null) return;
        BOTTOM_RESERVE.put(root, Math.max(0, reservePx));
        reapply(root);
    }

    /** Air between the last card and the top of the floating nav pill. */
    static final int FLOAT_CLEAR_GAP_DP = 16; // layout fix 1: dock + 16 air

    /**
     * Shell insets: header top += status bar (body top instead while the
     * header is hidden, so a Home/landscape hero never slides under the
     * status bar), nav bottom += navigation bar (rail: left/top/bottom),
     * body sides += cutout, body bottom += IME overlap, banner host
     * lifted clear of the nav. The nav is in layout flow, so the scroll
     * area already ends above it — the scroll bottom inset is the body's
     * own bottom pad plus IME overlap, not a second nav-height pad.
     */
    static void applyShell(View root, View header, View body, View nav,
                           View bannerHost, boolean rail,
                           View searchDisc, View profileDisc) {
        if (root == null) return;
        final Values[] last = {Values.NONE};
        Runnable apply = () -> {
            Values v = last[0];
            lastTopPx = v.top;
            // Top chrome pair: status/cutout insets become margins so
            // the discs clear the status bar on every dispatch, not
            // only after the next navigation. End margins match the
            // hub top rows they replace (profile 12dp, search 68dp).
            float chromeD = root.getResources().getDisplayMetrics().density;
            if (searchDisc != null
                    && searchDisc.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp =
                        (ViewGroup.MarginLayoutParams) searchDisc.getLayoutParams();
                lp.topMargin = Math.round(10 * chromeD) + v.top;
                lp.rightMargin = Math.round(68 * chromeD) + v.right;
                searchDisc.setLayoutParams(lp);
            }
            if (profileDisc != null
                    && profileDisc.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp =
                        (ViewGroup.MarginLayoutParams) profileDisc.getLayoutParams();
                lp.topMargin = Math.round(10 * chromeD) + v.top;
                lp.rightMargin = Math.round(12 * chromeD) + v.right;
                profileDisc.setLayoutParams(lp);
            }
            lastBottomPx = v.bottom;
            boolean headerShown = header != null && header.getVisibility() == View.VISIBLE;
            if (header != null) {
                int[] b = basePad(header);
                header.setPadding(b[0] + v.left, b[1] + (headerShown ? v.top : 0),
                        b[2] + v.right, b[3]);
            }
            if (nav != null) {
                int[] b = basePad(nav);
                if (rail) {
                    nav.setPadding(b[0] + v.left, b[1] + v.top, b[2], b[3] + v.bottom);
                } else if (PremiumShell.TAG_FLOATING_NAV.equals(nav.getTag())
                        && nav.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                    // Flat dock (DESIGN-GATE): full width; cutout
                    // sides + system bar bottom become padding
                    // inside the dock ground, never floating margins.
                    nav.setPadding(b[0] + v.left, b[1], b[2] + v.right, b[3] + v.bottom);
                    ViewGroup.MarginLayoutParams nlp = (ViewGroup.MarginLayoutParams) nav.getLayoutParams();
                    nlp.leftMargin = 0;
                    nlp.rightMargin = 0;
                    nlp.topMargin = 0;
                    nlp.bottomMargin = 0;
                    nav.setLayoutParams(nlp);
                } else {
                    nav.setPadding(b[0] + v.left, b[1], b[2] + v.right, b[3] + v.bottom);
                }
            }
            if (body != null) {
                int[] b = basePad(body);
                int covered = nav != null && nav.getVisibility() == View.VISIBLE
                        ? Math.max(nav.getHeight() + (PremiumShell.TAG_FLOATING_NAV.equals(nav.getTag())
                                ? Math.round(TrequoTokens.NAV_INSET_DP * root.getResources().getDisplayMetrics().density) + v.bottom
                                : 0), v.bottom) : v.bottom;
                // Floating pill: the body's bottom pad must clear the pill's
                // measured height, its margin and the gesture/nav bar, so the
                // last card is never hidden under it (fixed 124dp was too small
                // with a 3-button bar and a grown pill at large font scale).
                // Reserved dock band (2026-12-27): the pill is in the
                // shell column under the scroll viewport, so the body
                // needs no dock-clear pad at all -- only its design
                // foot plus IME overlap. (The old floatClear layered
                // pill+inset+air into every page and still let first-
                // viewport headings land under the floating pill.)
                body.setPadding(b[0] + v.left,
                        b[1] + (headerShown ? 0 : v.top),
                        b[2] + v.right,
                        b[3] + imeExtraPx(v.imeBottom, covered));
            }
            if (bannerHost != null
                    && bannerHost.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp =
                        (ViewGroup.MarginLayoutParams) bannerHost.getLayoutParams();
                float density = root.getResources().getDisplayMetrics().density;
                int gap = Math.round(16 * density);
                lp.leftMargin = gap + (rail ? Math.round(ScreenLayout.RAIL_WIDTH_DP * density) : 0)
                        + v.left;
                // Disc sits in the dock band below the banner: no
                // end-margin carve-out needed any more.
                lp.rightMargin = gap + v.right;
                lp.bottomMargin = rail
                        ? gap + v.bottom
                        : (nav != null && nav.getHeight() > 0
                                ? nav.getHeight() + gap + (PremiumShell.TAG_FLOATING_NAV.equals(nav.getTag())
                                        ? Math.round(TrequoTokens.NAV_INSET_DP * root.getResources().getDisplayMetrics().density) + v.bottom
                                        : 0)
                                : Math.round(84 * density) + v.bottom);
                bannerHost.setLayoutParams(lp);
            }
        };
        REAPPLIERS.put(root, apply);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            last[0] = from(insets);
            apply.run();
            // Not consumed: decor-view overlays (session) need them too.
            return insets;
        });
        root.requestApplyInsets();
    }

    /**
     * Overlay insets for a full-screen surface outside the shell column
     * (reader activity, immersive session on the decor view): top chrome
     * top/sides += status bar + cutout, bottom chrome bottom +=
     * navigation bar + IME overlap, scroll content sides += cutout.
     * {@code sidesView} may be the same view as {@code bottomView}
     * (session content) or a different one (reader page vs docked pill).
     */
    static void applyOverlay(View root, View topView, View bottomView, View sidesView) {
        if (root == null) return;
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Values v = from(insets);
            if (topView != null) {
                int[] b = basePad(topView);
                topView.setPadding(b[0] + v.left, b[1] + v.top, b[2] + v.right, b[3]);
            }
            if (bottomView != null) {
                int[] b = basePad(bottomView);
                int sidesLeft = bottomView == sidesView ? v.left : 0;
                int sidesRight = bottomView == sidesView ? v.right : 0;
                bottomView.setPadding(b[0] + sidesLeft, b[1], b[2] + sidesRight,
                        b[3] + v.bottom + imeExtraPx(v.imeBottom, v.bottom));
            }
            if (sidesView != null && sidesView != bottomView && sidesView != topView) {
                int[] b = basePad(sidesView);
                sidesView.setPadding(b[0] + v.left, b[1], b[2] + v.right, b[3]);
            }
            return insets;
        });
        root.requestApplyInsets();
    }
}
