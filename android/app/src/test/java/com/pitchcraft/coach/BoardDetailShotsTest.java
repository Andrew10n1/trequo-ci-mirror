package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Tactical Board at 411 / XL fontScale 2.0 / 320 / 320-DE, first and
 * end frames: the weakest evidenced surface, render-proven against
 * the one-piece hairline grammar. Geometry pins only: canvas ==
 * display, non-flat, and scrolled to the end the last body child
 * sits fully above the dock.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BoardDetailShotsTest {

    @Before public void pinAnimationOff() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        for (String key : new String[]{
                Settings.Global.ANIMATOR_DURATION_SCALE,
                Settings.Global.WINDOW_ANIMATION_SCALE,
                Settings.Global.TRANSITION_ANIMATION_SCALE}) {
            Settings.Global.putFloat(app.getContentResolver(), key, 0f);
        }
    }

    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ScrollView s = scroll(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }

    private static int absTop(View v, View root) {
        int y = 0; View c = v;
        while (c != null && c != root) {
            y += c.getTop();
            if (c.getParent() instanceof ScrollView) y -= ((ScrollView) c.getParent()).getScrollY();
            c = c.getParent() instanceof View ? (View) c.getParent() : null;
        }
        return y;
    }

    private static void shoot(MainActivity a, String name) throws Exception {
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
        File dir = new File("build/shots"); dir.mkdirs();
        File out = new File(dir, name + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        Assert.assertTrue(name + " too small", out.length() > 10_000);
        System.out.println("BD-SHOT " + name + " " + w + "x" + h + " " + out.length() + "B");
    }

    private static View findByTag(View v, String tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = findByTag(g.getChildAt(i), tag);
                if (f != null) return f;
            }
        }
        return null;
    }

    private static android.graphics.Rect absRect(View v, View root) {
        int x = 0, y = 0; View c = v;
        while (c != null && c != root) {
            x += c.getLeft(); y += c.getTop();
            if (c.getParent() instanceof ScrollView) y -= ((ScrollView) c.getParent()).getScrollY();
            c = c.getParent() instanceof View ? (View) c.getParent() : null;
        }
        return new android.graphics.Rect(x, y, x + v.getWidth(), y + v.getHeight());
    }

    private void run(String tag) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board");
        ShadowLooper.idleMainLooper();
        String name = "bd2-" + tag;
        shoot(a, name);
        // Coach K entry card in frame (it sits between the action
        // sheet and the workflow panel, off the fraction shots).
        View decor0 = a.getWindow().getDecorView();
        ScrollView sv0 = scroll(decor0);
        View card = findByTag(decor0, "coachk-surface-entry");
        Assert.assertNotNull(name + " coachk card", card);
        if (sv0 != null) {
            int cardTop = absTop(card, decor0) + sv0.getScrollY();
            sv0.scrollTo(0, Math.max(0, cardTop - sv0.getHeight() / 3));
            ShadowLooper.idleMainLooper();
            shoot(a, name + "-coachk");
            sv0.scrollTo(0, 0);
            ShadowLooper.idleMainLooper();
        }
        // Header chrome: the library cell and the title block must
        // clear the floating search/profile discs, never sit under
        // them (the old header put layers exactly beneath the pair).
        View decor = a.getWindow().getDecorView();
        View library = findByTag(decor, "board-library");
        Assert.assertNotNull(name + " library cell", library);
        for (String discTag : new String[]{"global-search-entry", "global-profile-entry"}) {
            View disc = findByTag(decor, discTag);
            if (disc == null || disc.getVisibility() != View.VISIBLE) continue;
            Assert.assertFalse(name + " library under " + discTag,
                    android.graphics.Rect.intersects(absRect(library, decor), absRect(disc, decor)));
        }
        View root = a.getWindow().getDecorView();
        ScrollView sv = scroll(root);
        Assert.assertNotNull(name + " scroll", sv);
        int max = Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight());
        sv.scrollTo(0, max / 6);
        ShadowLooper.idleMainLooper();
        shoot(a, name + "-low");
        sv.scrollTo(0, max / 2);
        ShadowLooper.idleMainLooper();
        shoot(a, name + "-mid");
        sv.scrollTo(0, max);
        ShadowLooper.idleMainLooper();
        shoot(a, name + "-end");
        int navTop = absTop(a.navigation, root);
        View last = a.body.getChildAt(a.body.getChildCount() - 1);
        int lastBottom = absTop(last, root) + last.getHeight();
        System.out.println("BD-REACH " + name + " lastBottom=" + lastBottom + " navTop=" + navTop);
        Assert.assertTrue(name + " last content covered by dock: "
                + lastBottom + " > " + navTop, lastBottom <= navTop);
    }

    @Test public void board411() throws Exception { run("411"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void boardXLargeFont() throws Exception { run("xl"); }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void board320() throws Exception { run("320"); }

    @Test @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void board320German() throws Exception { chooseGerman(); run("320de"); }

    /** German is a Settings choice now (English default), not the
     *  device locale: choose it before boot. See AppLanguage. */
    private static void chooseGerman() {
        AppLanguage.set(org.robolectric.RuntimeEnvironment.getApplication(), AppLanguage.DE);
    }
}
