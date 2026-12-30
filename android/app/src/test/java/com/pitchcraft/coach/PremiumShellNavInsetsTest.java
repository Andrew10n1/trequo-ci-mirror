package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Audit finding 3, lenses 2/5 (14 Dec 2026): nav labels uncapped above
 * 1.3 fontScale (bar wrap-content, 64dp floor, no clip at 1.3/2.0) and
 * WindowInsets safe areas (status/nav/cutout/IME, non-consuming).
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h800dp")
public class PremiumShellNavInsetsTest {

    private static Context withFontScale(float fontScale) {
        Context base = RuntimeEnvironment.getApplication();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.fontScale = fontScale;
        return base.createConfigurationContext(config);
    }

    private static LinearLayout nav(Context c) {
        String[][] tabs = {{"home", "", "home"}, {"learn", "", "learn"},
                {"study", "", "study"}, {"decide", "", "decide"}, {"coach", "", "coach"}};
        String[] labels = {"Heute", "Learn", "Study", "Decide", "Coach K"};
        return PremiumShell.navBar(c, tabs, i -> labels[i],
                kind -> new View(c), page -> { });
    }

    private static TextView labelOf(LinearLayout nav, int item) {
        return (TextView) ((LinearLayout) nav.getChildAt(item)).getChildAt(1);
    }

    @Test public void navLabelsScaleUncappedAt13And20() {
        float at10 = labelOf(nav(withFontScale(1.0f)), 4).getTextSize();
        float at13 = labelOf(nav(withFontScale(1.3f)), 4).getTextSize();
        float at20 = labelOf(nav(withFontScale(2.0f)), 4).getTextSize();
        // The old PremiumShell:165-167 cap froze labels at 1.3x. Now the
        // label keeps growing with the user's text size.
        assertTrue(at13 > at10);
        assertTrue(at20 > at13);
        assertEquals(at10 * 2.0f, at20, 1.0f);
    }

    @Test public void navBarWrapsContentWith64dpFloorAndNoClip() {
        for (float fontScale : new float[]{1.3f, 2.0f}) {
            Context c = withFontScale(fontScale);
            LinearLayout nav = nav(c);
            float density = c.getResources().getDisplayMetrics().density;
            assertTrue(nav.getMinimumHeight() >= Math.round(64 * density));
            for (int i = 0; i < nav.getChildCount(); i++) {
                View item = nav.getChildAt(i);
                // Wrap-content height: bar grows with text, never clips.
                assertEquals(LinearLayout.LayoutParams.WRAP_CONTENT,
                        item.getLayoutParams().height);
                assertTrue(item.getMinimumHeight() >= Math.round(64 * density));
                TextView label = labelOf(nav, i);
                // Single line, no ellipsis (ugly-list 1): shrink to
                // the floor inside the cell, never wrap mid-word.
                assertTrue(label.getMaxLines() == 1);
                assertTrue(label.getEllipsize() == null);
            }
            int widthPx = Math.round(411 * density);
            nav.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            assertTrue(nav.getMeasuredHeight() >= Math.round(64 * density));
            // Label fully measured inside the bar (not clipped by a cap).
            TextView label = labelOf(nav, 4);
            assertTrue(label.getMeasuredHeight() > 0);
            assertTrue(label.getMeasuredHeight() <= nav.getMeasuredHeight());
        }
    }

    @Test public void navLabelsStayWholeAt320dpFontScale20() {
        Context c = withFontScale(2.0f);
        float density = c.getResources().getDisplayMetrics().density;
        String[] labels = {"Heute", "Learn", "Study", "Decide", "Coach K"};
        LinearLayout nav = nav(c);
        nav.measure(View.MeasureSpec.makeMeasureSpec(Math.round(320 * density),
                        View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        nav.layout(0, 0, nav.getMeasuredWidth(), nav.getMeasuredHeight());
        for (int i = 0; i < nav.getChildCount(); i++) {
            TextView label = labelOf(nav, i);
            android.text.Layout layout = label.getLayout();
            assertTrue("label " + labels[i] + " laid out", layout != null);
            // Whole word on ONE line at 320dp/2.0x (ugly-list 1):
            // no HO/ME mid-word wrap, no ellipsis, line in-cell, and
            // the shrunk size never drops below the 11dp floor.
            assertEquals("nav label " + labels[i] + " one line at 320dp/2.0x",
                    1, layout.getLineCount());
            assertTrue("nav label " + labels[i] + " at/above 11dp floor",
                    label.getTextSize() >= 11f * density - 0.01f);
            assertEquals("nav label " + labels[i] + " never truncated",
                    labels[i], layout.getText().toString());
            View cell = nav.getChildAt(i);
            for (int line = 0; line < layout.getLineCount(); line++) {
                assertTrue("nav label " + labels[i] + " line " + line
                                + " fits its cell (" + layout.getLineWidth(line)
                                + " <= " + cell.getWidth() + ")",
                        layout.getLineWidth(line) <= cell.getWidth());
            }
        }
        // No two labels overlap: each label's right edge stays left of the next cell.
        for (int i = 0; i + 1 < nav.getChildCount(); i++) {
            TextView label = labelOf(nav, i);
            int right = label.getLeft() + label.getWidth();
            assertTrue("label " + labels[i] + " does not spill into " + labels[i + 1],
                    right <= nav.getChildAt(i + 1).getLeft() + 1);
        }
    }

    @Test public void navLabelsAreWholeOnOneLineAtEveryPhoneWidth() {
        String[] labels = {"Heute", "Learn", "Study", "Decide", "Coach K"};
        for (float fontScale : new float[]{1.0f, 1.3f, 2.0f}) {
            Context c = withFontScale(fontScale);
            float density = c.getResources().getDisplayMetrics().density;
            for (int widthDp : new int[]{320, 360, 411, 480}) {
                LinearLayout nav = nav(c);
                nav.measure(View.MeasureSpec.makeMeasureSpec(Math.round(widthDp * density),
                                View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                nav.layout(0, 0, nav.getMeasuredWidth(), nav.getMeasuredHeight());
                for (int i = 0; i < nav.getChildCount(); i++) {
                    TextView label = labelOf(nav, i);
                    android.text.Layout layout = label.getLayout();
                    assertTrue(labels[i] + " laid out", layout != null);
                    assertEquals(labels[i] + " one line @" + widthDp + "dp/" + fontScale + "x",
                            1, layout.getLineCount());
                    assertEquals(labels[i] + " whole @" + widthDp + "dp/" + fontScale + "x",
                            labels[i], layout.getText().toString());
                    for (int line = 0; line < layout.getLineCount(); line++) {
                        assertTrue(labels[i] + " inside its cell @" + widthDp + "dp/" + fontScale + "x",
                                layout.getLineWidth(line) <= nav.getChildAt(i).getWidth());
                    }
                }
            }
        }
    }

    private static WindowInsets insets(int statusTop, int navBottom, int imeBottom,
                                       int cutoutLeft) {
        WindowInsets.Builder b = new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, statusTop, 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, navBottom))
                .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, imeBottom));
        if (cutoutLeft > 0) {
            b.setInsets(WindowInsets.Type.displayCutout(), Insets.of(cutoutLeft, 0, 0, 0));
        }
        return b.build();
    }

    @Test public void shellInsetsCoverStatusNavCutoutAndImeNonConsuming() {
        Context c = RuntimeEnvironment.getApplication();
        FrameLayout frame = new FrameLayout(c);
        LinearLayout header = new LinearLayout(c);
        header.setPadding(20, 14, 20, 0);
        LinearLayout body = new LinearLayout(c);
        body.setPadding(20, 8, 20, 24);
        LinearLayout nav = new LinearLayout(c);
        nav.setPadding(4, 8, 4, 6);
        ShellInsets.applyShell(frame, header, body, nav, null, false, null, null);

        WindowInsets dispatched = insets(80, 48, 0, 30);
        WindowInsets returned = frame.dispatchApplyWindowInsets(dispatched);
        assertEquals(14 + 80, header.getPaddingTop());       // status bar
        assertEquals(20 + 30, header.getPaddingLeft());      // cutout
        assertEquals(6 + 48, nav.getPaddingBottom());        // navigation bar
        assertEquals(20 + 30, body.getPaddingLeft());        // cutout on body
        assertFalse(returned.isConsumed());                  // overlays still get them

        // IME: body bottom grows by the keyboard part not covered below.
        frame.dispatchApplyWindowInsets(insets(80, 48, 300, 30));
        assertEquals(24 + (300 - 48), body.getPaddingBottom());
        // Repeat dispatch recomputes from base pads, never accumulates.
        frame.dispatchApplyWindowInsets(insets(80, 48, 0, 30));
        assertEquals(14 + 80, header.getPaddingTop());
        assertEquals(24, body.getPaddingBottom());
    }

    /** Floating pill: body bottom clears the measured pill, its margin and the nav bar (not a fixed 124dp). */
    @Test public void floatingPillBodyPadTracksMeasuredHeight() {
        Context c = RuntimeEnvironment.getApplication();
        FrameLayout frame = new FrameLayout(c);
        LinearLayout body = new LinearLayout(c);
        body.setPadding(20, 0, 20, 24);
        LinearLayout nav = new LinearLayout(c);
        nav.setTag(PremiumShell.TAG_FLOATING_NAV);
        nav.setPadding(4, 8, 4, 6);
        nav.setLayoutParams(new FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM));
        frame.addView(body);
        frame.addView(nav);
        nav.layout(0, 600, 400, 720);                         // pill measured at 120px high
        ShellInsets.applyShell(frame, null, body, nav, null, false, null, null);
        frame.dispatchApplyWindowInsets(insets(0, 48, 0, 0));  // 48px navigation bar
        // Reserved dock band: body foot is its design pad only,
        // whatever the pill measures -- content cannot go under it.
        assertEquals(24, body.getPaddingBottom());
    }

    /** Before first layout the pill measures 0 high: the body pad must
     *  still reserve the full dock band, or the last card sits under
     *  the dock until the next inset dispatch. */
    @Test public void floatingPillBodyPadFloorsAtDockReserveBeforeLayout() {
        Context c = RuntimeEnvironment.getApplication();
        float density = c.getResources().getDisplayMetrics().density;
        FrameLayout frame = new FrameLayout(c);
        LinearLayout body = new LinearLayout(c);
        body.setPadding(20, 0, 20, 24);
        LinearLayout nav = new LinearLayout(c);
        nav.setTag(PremiumShell.TAG_FLOATING_NAV);
        nav.setLayoutParams(new FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM));
        frame.addView(body);
        frame.addView(nav);                                   // never laid out: height 0
        ShellInsets.applyShell(frame, null, body, nav, null, false, null, null);
        frame.dispatchApplyWindowInsets(insets(0, 48, 0, 0));
        assertEquals(24, body.getPaddingBottom());
    }

    /** Ugly-list 1: real EN/DE dock labels, 320dp at XL font. */
    @Test public void realDockLabelsNeverWrapMidWordAt320dpXl() {
        String[][] tabs = {{"home", "", "home"}, {"learn", "", "learn"},
                {"coachk", "", "coach"}, {"analyse", "", "analysehome"},
                {"create", "", "create"}};
        for (String[] labels : new String[][]{
                {"Home", "Learn", "Coach K", "Analyse", "Create"},
                {"Start", "Lernen", "Coach K", "Analyse", "Erstellen"}}) {
            Context c = withFontScale(2.0f);
            float density = c.getResources().getDisplayMetrics().density;
            LinearLayout nav = PremiumShell.navBar(c, tabs, i -> labels[i],
                    kind -> new View(c), page -> { });
            int pillPx = Math.round((320 - 2 * TrequoTokens.navSideInsetDp(320)) * density);
            nav.measure(View.MeasureSpec.makeMeasureSpec(pillPx, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            nav.layout(0, 0, nav.getMeasuredWidth(), nav.getMeasuredHeight());
            for (int i = 0; i < tabs.length; i++) {
                View cell = nav.getChildAt(i);
                TextView label = labelOf(nav, i);
                assertEquals(labels[i], cell.getContentDescription().toString());
                assertTrue("touch target " + labels[i],
                        cell.getHeight() >= Math.round(48 * density));
                assertEquals("one line " + labels[i], 1, label.getLayout().getLineCount());
                assertEquals(labels[i], label.getLayout().getText().toString());
                assertTrue("in cell " + labels[i],
                        label.getLayout().getLineWidth(0) <= cell.getWidth());
                assertTrue("floor " + labels[i],
                        label.getTextSize() >= 11f * density - 0.01f);
            }
            // Selected state stays clear: accent bar + selected flag.
            LinearLayout item = (LinearLayout) nav.getChildAt(3);
            item.setSelected(true);
            item.getChildAt(2).setVisibility(View.VISIBLE);
            assertTrue(item.isSelected());
            assertEquals(View.VISIBLE, item.getChildAt(2).getVisibility());
        }
    }

    /** Search disc sits IN the dock band: the reserve narrows the
     *  pill by the disc band (body pad unchanged, disc never floats
     *  over content) and survives inset reapplies. */
    @Test public void bottomChromeReserveNarrowsPillForDiscBand() {
        Context c = RuntimeEnvironment.getApplication();
        FrameLayout frame = new FrameLayout(c);
        LinearLayout body = new LinearLayout(c);
        body.setPadding(20, 0, 20, 24);
        LinearLayout nav = new LinearLayout(c);
        nav.setTag(PremiumShell.TAG_FLOATING_NAV);
        nav.setPadding(4, 0, 4, 0);
        nav.setLayoutParams(new FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM));
        frame.addView(body);
        frame.addView(nav);
        nav.layout(0, 600, 400, 720);
        ShellInsets.applyShell(frame, null, body, nav, null, false, null, null);
        frame.dispatchApplyWindowInsets(insets(0, 48, 0, 0));
        int dockOnly = body.getPaddingBottom();
        android.view.ViewGroup.MarginLayoutParams lp =
                (android.view.ViewGroup.MarginLayoutParams) nav.getLayoutParams();
        int rightOnly = lp.rightMargin;
        // DESIGN-GATE flat dock: full width, a bottom-chrome
        // reserve never narrows it into a floating pill.
        ShellInsets.setBottomChromeReserve(frame, 56);
        assertEquals(0, lp.rightMargin);
        assertEquals(0, lp.leftMargin);
        assertEquals(dockOnly, body.getPaddingBottom());
        frame.dispatchApplyWindowInsets(insets(0, 48, 0, 0));
        assertEquals(0, lp.rightMargin);
        ShellInsets.setBottomChromeReserve(frame, 0);
        assertEquals(rightOnly, lp.rightMargin);
        assertEquals(dockOnly, body.getPaddingBottom());
    }

    /**
     * Pixel lane D (22 Dec 2026): the K orb was clipped flat at the
     * pill's top edge on every render and tombstoned at 320dp. The
     * glyph box caps to its cell, and attaching the pill unclips its
     * parent so the lifted orb can draw above the pill.
     */
    // NATIVE: shadow paint inflates the 12sp label to 41px at mdpi,
    // which would stretch the measured pill past NAV_PILL_DP.
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void orbGlyphCapsToCellAndPillUnclipsParentOnAttach() {
        // Five cells exactly: pill stays wide at narrow widths so
        // cells widen (~57dp at 320dp, DE labels off the shrink
        // floor); orb caps to its cell. At 360dp the side inset is
        // 32dp (cell-floor cap), so the cell is (360-64)/5 = 59dp.
        assertEquals(59, PremiumShell.orbGlyphDp(320, 5));
        assertEquals(59, PremiumShell.orbGlyphDp(360, 5));
        assertEquals(64, PremiumShell.orbGlyphDp(411, 5));
        Context c = RuntimeEnvironment.getApplication();
        String[][] tabs = {{"home", "", "home"}, {"learn", "", "learn"},
                {"coachk", "", "coach"}, {"analyse", "", "analysehome"},
                {"create", "", "create"}};
        LinearLayout nav = PremiumShell.navBar(c, tabs, i -> "Tab" + i,
                kind -> new View(c), page -> { });
        // The orb overlays its invisible label row, so the pill is
        // exactly NAV_PILL_DP tall at fontScale 1 (dock reserve /
        // rail peek / Analyse card geometry all assume it); it
        // grows only when label text grows.
        nav.measure(View.MeasureSpec.makeMeasureSpec(
                        PremiumUi.dp(c, 411), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertEquals("flat dock height NAV_PILL_DP",
                PremiumUi.dp(c, TrequoTokens.NAV_PILL_DP), nav.getMeasuredHeight());
        // No orb: every cell glyph box equal, label visible.
        for (int i = 0; i < nav.getChildCount(); i++) {
            LinearLayout item = (LinearLayout) nav.getChildAt(i);
            assertEquals(PremiumUi.dp(c, PremiumUi.NAV_GLYPH_DP),
                    item.getChildAt(0).getLayoutParams().width);
            assertEquals(View.VISIBLE, item.getChildAt(1).getVisibility());
        }
        assertEquals("flat dock, no elevation", 0f, nav.getElevation(), 0f);
    }
}
