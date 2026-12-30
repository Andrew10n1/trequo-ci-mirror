package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;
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
 * Analyse front door at 411 / XL fontScale 2.0 / 320 / 320-DE, first
 * and end frames: render-proven against the one-piece square-hairline
 * grammar (Board/Settings). Geometry pins: journey/next-step/match
 * cells square (radius 0), section heading sentence case and whole
 * (not single-line ellipsised), scrolled to the end the last body
 * child sits fully above the dock.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AnalyseDetailShotsTest {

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

    private static View findTag(View v, String tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = findTag(g.getChildAt(i), tag);
                if (f != null) return f;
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
        System.out.println("AN-SHOT " + name + " " + w + "x" + h + " " + out.length() + "B");
    }

    private static void assertSquare(String name, View v) {
        Assert.assertNotNull(name + " missing", v);
        android.graphics.drawable.Drawable bg = v.getBackground();
        while (bg instanceof android.graphics.drawable.StateListDrawable
                || bg instanceof android.graphics.drawable.LayerDrawable) {
            bg = bg instanceof android.graphics.drawable.StateListDrawable
                    ? ((android.graphics.drawable.StateListDrawable) bg).getCurrent()
                    : ((android.graphics.drawable.LayerDrawable) bg).getDrawable(0);
        }
        Assert.assertTrue(name + " background not GradientDrawable",
                bg instanceof GradientDrawable);
        float r = ((GradientDrawable) bg).getCornerRadius();
        System.out.println("AN-RADIUS " + name + " " + r);
        Assert.assertEquals(name + " not square hairline cell", 0f, r, 0.5f);
    }

    private void run(String tag) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("analysehome");
        ShadowLooper.idleMainLooper();
        String name = "an-" + tag;
        shoot(a, name);
        View root = a.getWindow().getDecorView();
        ScrollView sv = scroll(root);
        Assert.assertNotNull(name + " scroll", sv);
        int max = Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight());
        sv.scrollTo(0, max / 4);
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
        System.out.println("AN-REACH " + name + " lastBottom=" + lastBottom + " navTop=" + navTop);
        Assert.assertTrue(name + " last content covered by dock: "
                + lastBottom + " > " + navTop, lastBottom <= navTop);
        // One-piece grammar pins (after frames, so before-renders exist).
        assertSquare(name + " next-step", findTag(root, "analyse-next-step"));
        assertSquare(name + " next-action", findTag(root, "analyse-next-action"));
        View match = findTag(root, "analyse-match-card");
        if (match != null) assertSquare(name + " match-card", match);
        View heading = findTag(root, "analyse-results-heading");
        if (heading instanceof TextView) {
            TextView h = (TextView) heading;
            String text = String.valueOf(h.getText());
            System.out.println("AN-HEADING " + name + " '" + text + "'");
            Assert.assertFalse(name + " heading tracked-uppercase",
                    text.length() > 3 && text.equals(text.toUpperCase(java.util.Locale.ROOT)));
            Assert.assertFalse(name + " heading single-line ellipsised", h.isSingleLine());
            // Mixed-case count heading keeps authored casing (DE render
            // regression: "60 Von 65..." from first-letter capitalising).
            Assert.assertFalse(name + " heading casing mangled: " + text,
                    text.contains(" Von "));
        }
    }

    @Test public void analyse411() throws Exception { run("411"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void analyseXLargeFont() throws Exception { run("xl"); }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void analyse320() throws Exception { run("320"); }

    @Test @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void analyse320German() throws Exception { chooseGerman(); run("320de"); }

    /** German is a Settings choice now (English default), not the
     *  device locale: choose it before boot. See AppLanguage. */
    private static void chooseGerman() {
        AppLanguage.set(org.robolectric.RuntimeEnvironment.getApplication(), AppLanguage.DE);
    }
}
