package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Render-proof matrix (lane D, 2026-12-25): the states design elevation
 * must be visible in, at proof resolution, deterministically.
 *
 * Existing evidence (CaptureSet/Redesign/CycleDrill) is one geometry:
 * 411x891dp xxhdpi, default locale, fontScale 1.0/1.3/2.0 hubs. This
 * class adds what it cannot show:
 *  - hero screens at xxxhdpi (density 4.0, 1644x3564px): hairlines,
 *    glass edges and type AA are inspectable instead of inferred;
 *  - 320dp narrow (fontScale 1.0 and XL 2.0) home/learn;
 *  - German (de qualifier) home/learn/lesson next to explicit English
 *    lesson, so translated chrome is pixel evidence, not a string test;
 *  - dark profile + tactical board with a real template applied;
 *  - dock crops at native resolution (bottom strip, unscaled) so dock
 *    label/icon regressions are readable without zooming a full frame;
 *  - dock/FAB overlap states (critique 2026-12-25: Board render stale
 *    since CI #1001, EditorialGlass Home at c6fbf235 unrendered, search
 *    FAB overlapping cards/pitch): hero Home + Board (top and scrolled
 *    end), 320dp/XL Board, and a geometric pin that the search disc
 *    never overlaps the dock pill (beside it >=360dp, above it at
 *    320dp, hidden in the immersive lesson). No score moves on these
 *    screens until this set has rendered at the exact head.
 *
 * Determinism: all three system animation scales are pinned to 0
 * before the activity is created, so every shot is the settled state
 * by construction, not "however far idleMainLooper drained an
 * entrance animator". Motion itself stays CaptureSet's fraction-
 * stepped frames; this class proves settled layout only. The double
 * measure/layout mirrors RedesignShotsTest (single pass left dock
 * labels undrawn: stale text layout, not app state).
 *
 * Assertions are geometry/ink only (canvas == display, non-flat,
 * dock labels drawn, lesson not the unavailable poster): design
 * lanes own the pixels, this class must not go red on an intended
 * redesign. visual_evidence_gate.py pins names/sizes/count.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RenderProofShotsTest {

    @Before
    public void pinAnimationOff() {
        Context app = RuntimeEnvironment.getApplication();
        for (String key : new String[]{
                Settings.Global.ANIMATOR_DURATION_SCALE,
                Settings.Global.WINDOW_ANIMATION_SCALE,
                Settings.Global.TRANSITION_ANIMATION_SCALE}) {
            Settings.Global.putFloat(app.getContentResolver(), key, 0f);
        }
        Assert.assertEquals("animator scale not pinned off", 0f,
                Settings.Global.getFloat(app.getContentResolver(),
                        Settings.Global.ANIMATOR_DURATION_SCALE, 1f), 0f);
    }

    private static MainActivity boot() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots");
        Assert.assertTrue("shots dir", dir.mkdirs() || dir.isDirectory());
        File out = new File(dir, name + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            Assert.assertTrue(name + " compress",
                    b.compress(Bitmap.CompressFormat.PNG, 100, fos));
        }
        Assert.assertTrue(name + " too small: " + out.length(),
                out.length() > 10_000);
        System.out.println("RP-SHOT " + name + " " + b.getWidth() + "x"
                + b.getHeight() + " " + out.length() + "B");
    }

    /** Settled full-frame shot; canvas must equal the display exactly. */
    private static Bitmap shoot(MainActivity a, String name) throws Exception {
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        for (int pass = 0; pass < 2; pass++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, w, h);
            ShadowLooper.idleMainLooper();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        // Save before the flat assert: a flat frame is exactly the
        // evidence needed to diagnose it (rp-hero-board 2026-12-28
        // failed at 0.9226 with no PNG written). Assert unchanged.
        save(bmp, name);
        assertNotFlat(bmp, name);
        return bmp;
    }

    private static void assertNotFlat(Bitmap bmp, String name) {
        java.util.Map<Integer, Integer> counts = new java.util.HashMap<>();
        int total = 0, best = 0;
        for (int y = 0; y < bmp.getHeight(); y += 4) {
            for (int x = 0; x < bmp.getWidth(); x += 4) {
                int n = counts.merge(bmp.getPixel(x, y), 1, Integer::sum);
                if (n > best) best = n;
                total++;
            }
        }
        double dominant = total == 0 ? 1.0 : (double) best / total;
        System.out.println("RP-FLAT " + name + " dominant=" + dominant);
        Assert.assertTrue(name + " flat/blank: " + dominant, dominant < 0.92);
    }

    private static int absLeft(View v, View root) {
        int x = 0;
        View c = v;
        while (c != null && c != root) {
            x += c.getLeft();
            c = c.getParent() instanceof View ? (View) c.getParent() : null;
        }
        return x;
    }

    private static int absTop(View v, View root) {
        int y = 0;
        View c = v;
        while (c != null && c != root) {
            y += c.getTop();
            if (c.getParent() instanceof android.widget.ScrollView) {
                y -= ((android.widget.ScrollView) c.getParent()).getScrollY();
            }
            c = c.getParent() instanceof View ? (View) c.getParent() : null;
        }
        return y;
    }

    /** Dock labels must paint glyphs in every matrix state, not just
     *  reserve space. Ink floor scales with density^2 from the
     *  RedesignShotsTest xxhdpi floor (40px at density 3.0). */
    private static void assertDockLabelsDrawn(MainActivity a, Bitmap bmp,
            String page) {
        View root = a.getWindow().getDecorView();
        float density = a.getResources().getDisplayMetrics().density;
        int floor = Math.max(12, (int) (40 * density * density / 9f));
        int checked = 0;
        for (int i = 0; i < a.navigation.getChildCount(); i++) {
            View item = a.navigation.getChildAt(i);
            if (!(item instanceof ViewGroup)
                    || ((ViewGroup) item).getChildCount() < 2) continue;
            View label = ((ViewGroup) item).getChildAt(1);
            if (label.getVisibility() != View.VISIBLE) continue;
            int x = absLeft(label, root), y = absTop(label, root);
            int w = label.getWidth(), h = label.getHeight();
            Assert.assertTrue(page + " dock label " + i + " bounds "
                    + w + "x" + h, w > 0 && h > 0);
            int pill = bmp.getPixel(Math.min(bmp.getWidth() - 1, x + 2),
                    Math.min(bmp.getHeight() - 1, y + 2));
            int ink = 0;
            for (int yy = Math.max(0, y);
                    yy < Math.min(bmp.getHeight(), y + h); yy++) {
                for (int xx = Math.max(0, x);
                        xx < Math.min(bmp.getWidth(), x + w); xx++) {
                    if (bmp.getPixel(xx, yy) != pill) ink++;
                }
            }
            System.out.println("RP-DOCK " + page + " " + i + " ink=" + ink
                    + " floor=" + floor);
            Assert.assertTrue(page + " dock label " + i
                    + " undrawn, ink=" + ink, ink > floor);
            checked++;
        }
        Assert.assertTrue(page + " no dock labels checked", checked >= 3);
    }

    /** Bottom strip at native resolution: dock + discs, unscaled. */
    private static void saveDockCrop(Bitmap full, String name) throws Exception {
        int cropH = Math.round(full.getHeight() * 0.14f);
        Bitmap crop = Bitmap.createBitmap(full, 0,
                full.getHeight() - cropH, full.getWidth(), cropH);
        save(crop, name);
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                collect(g.getChildAt(i), out);
            }
        }
    }

    private static android.widget.ScrollView scrollView(View v) {
        if (v instanceof android.widget.ScrollView) {
            return (android.widget.ScrollView) v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.widget.ScrollView sv = scrollView(g.getChildAt(i));
                if (sv != null) return sv;
            }
        }
        return null;
    }

    private static void scrollToEnd(MainActivity a) {
        android.widget.ScrollView sv =
                scrollView(a.getWindow().getDecorView());
        Assert.assertNotNull("no ScrollView to scroll to end", sv);
        // Layout first so child height is real, then scroll, then the
        // shoot() double-layout settles the end state.
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels;
        int h = a.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        sv.scrollTo(0, Math.max(0,
                sv.getChildAt(0).getHeight() - sv.getHeight()));
        ShadowLooper.idleMainLooper();
    }

    /** Search-disc pin. Design invariant (dock composition,
     *  26 Dec 2026): search is a top-end chrome disc, never a dock
     *  cell; visible+selected on search, hidden in lesson. It must
     *  keep its 48dp touch target and stay clear of the dock pill. */
    private static void assertDockFabGeometry(MainActivity a, String page,
            boolean expectVisible) {
        View root = a.getWindow().getDecorView();
        View fab = root.findViewWithTag("global-search-entry");
        Assert.assertNotNull(page + " search disc missing", fab);
        if (!expectVisible) {
            Assert.assertEquals(page + " search disc must hide",
                    View.GONE, fab.getVisibility());
            System.out.println("RP-FAB " + page + " hidden");
            return;
        }
        Assert.assertEquals(page + " search disc visible",
                View.VISIBLE, fab.getVisibility());
        int fx = absLeft(fab, root), fy = absTop(fab, root);
        int fw = fab.getWidth(), fh = fab.getHeight();
        int nx = absLeft(a.navigation, root), ny = absTop(a.navigation, root);
        int nw = a.navigation.getWidth(), nh = a.navigation.getHeight();
        float density = a.getResources().getDisplayMetrics().density;
        System.out.println("RP-FAB " + page + " fab=" + fx + "," + fy
                + " " + fw + "x" + fh + " nav=" + nx + "," + ny
                + " " + nw + "x" + nh + " density=" + density);
        Assert.assertTrue(page + " disc under 48dp touch target: "
                + fw + "x" + fh,
                fw >= 48 * density - 1 && fh >= 48 * density - 1);
        Assert.assertTrue(page + " disc off-screen",
                fx >= 0 && fy >= 0
                        && fx + fw <= root.getWidth()
                        && fy + fh <= root.getHeight());
        Assert.assertTrue(page + " search disc overlaps dock pill: fab="
                + fx + "," + fy + " " + fw + "x" + fh + " nav=" + nx + "," + ny
                + " " + nw + "x" + nh,
                fy + fh <= ny);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxxhdpi")
    public void heroDarkAndBoardAtProofResolution() throws Exception {
        MainActivity a = boot();
        Assert.assertEquals("hero density", 4.0f,
                a.getResources().getDisplayMetrics().density, 0.01f);
        a.showPage("home");
        Bitmap home = shoot(a, "rp-hero-home");
        Assert.assertEquals(1644, home.getWidth());
        Assert.assertEquals(3564, home.getHeight());
        assertDockLabelsDrawn(a, home, "rp-hero-home");
        assertDockFabGeometry(a, "rp-hero-home", true);
        saveDockCrop(home, "rp-dock-crop");
        scrollToEnd(a);
        shoot(a, "rp-hero-home-end");
        assertDockFabGeometry(a, "rp-hero-home-end", true);
        a.showPage("learn");
        shoot(a, "rp-hero-learn");
        a.showPage("profile");
        shoot(a, "rp-hero-profile-dark");
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        // Deterministic template: sorted-first key, not JSONObject
        // iteration order (RedesignShotsTest takes keys().next()).
        List<String> keys = new ArrayList<>();
        java.util.Iterator<String> it = a.curriculum.boardTemplates().keys();
        while (it.hasNext()) keys.add(it.next());
        Collections.sort(keys);
        Assert.assertFalse("no board templates", keys.isEmpty());
        List<View> vs = new ArrayList<>();
        collect(a.getWindow().getDecorView(), vs);
        boolean applied = false;
        for (View v : vs) {
            if (v instanceof PitchBoardView) {
                ((PitchBoardView) v).applyTemplate(
                        a.curriculum.boardTemplates().optJSONArray(keys.get(0)));
                applied = true;
            }
        }
        Assert.assertTrue("no PitchBoardView on board page", applied);
        System.out.println("RP-BOARD template=" + keys.get(0)
                + " scrollY=" + (a.pageScroll == null ? -1 : a.pageScroll.getScrollY())
                + " bodyAlpha=" + a.body.getAlpha()
                + " bodyTransY=" + a.body.getTranslationY()
                + " bodyH=" + a.body.getHeight()
                + " bodyChildren=" + a.body.getChildCount());
        shoot(a, "rp-hero-board");
        assertDockFabGeometry(a, "rp-hero-board", true);
        scrollToEnd(a);
        shoot(a, "rp-hero-board-end");
        assertDockFabGeometry(a, "rp-hero-board-end", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void narrow320() throws Exception {
        MainActivity a = boot();
        a.showPage("home");
        Bitmap home = shoot(a, "rp-320-home");
        Assert.assertEquals(960, home.getWidth());
        Assert.assertEquals(1920, home.getHeight());
        assertDockLabelsDrawn(a, home, "rp-320-home");
        assertDockFabGeometry(a, "rp-320-home", true);
        saveDockCrop(home, "rp-320-dock-crop");
        a.showPage("learn");
        shoot(a, "rp-320-learn");
    }

    @Test
    @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void narrow320XLargeFont() throws Exception {
        MainActivity a = boot();
        a.showPage("home");
        Bitmap home = shoot(a, "rp-320xl-home");
        assertDockLabelsDrawn(a, home, "rp-320xl-home");
        assertDockFabGeometry(a, "rp-320xl-home", true);
        a.showPage("profile");
        shoot(a, "rp-320xl-profile-dark");
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        shoot(a, "rp-320xl-board");
        assertDockFabGeometry(a, "rp-320xl-board", true);
    }

    @Test
    @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void germanChromeAndLesson() throws Exception {
        // German is a Settings choice now (English default), not the
        // device locale: choose it before boot. See AppLanguage.
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.DE);
        MainActivity a = boot();
        Assert.assertEquals("de",
                a.getResources().getConfiguration().getLocales().get(0)
                        .getLanguage());
        a.showPage("home");
        Bitmap home = shoot(a, "rp-de-home");
        assertDockLabelsDrawn(a, home, "rp-de-home");
        assertDockFabGeometry(a, "rp-de-home", true);
        a.showPage("learn");
        shoot(a, "rp-de-learn");
        shootLesson(a, "rp-de-lesson-visual");
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w411dp-h891dp-xxhdpi")
    public void englishLessonVisual() throws Exception {
        MainActivity a = boot();
        Assert.assertEquals("en",
                a.getResources().getConfiguration().getLocales().get(0)
                        .getLanguage());
        shootLesson(a, "rp-en-lesson-visual");
    }

    private static void shootLesson(MainActivity a, String name)
            throws Exception {
        Assert.assertNotNull("l1-2 missing from curriculum",
                a.curriculum.lesson("l1-2"));
        a.learn.openLesson("l1-2");
        ShadowLooper.idleMainLooper();
        a.lessonStep = 0;
        a.showPage("lesson");
        ShadowLooper.idleMainLooper();
        Assert.assertNull(name + " fell back to unavailable poster",
                a.body.findViewWithTag("lesson-unavailable-poster"));
        shoot(a, name);
        assertDockFabGeometry(a, name, false);
    }
}
