package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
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
 * Settings hub + seven section pages (appearance/language/
 * notifications/learning/coach/data/about) at 411 / DE411 / XL
 * fontScale 2.0 / 320 / 320-DE, top + end-scroll: 80 set-* cells.
 * Train33 judged only the rd- index; section pages were UNJUDGED
 * because this class was absent from evidenceShotClasses and set-
 * had no contact-sheet/publish rank (proof lane 2026-12-30).
 * Geometry pins only: canvas == display, non-flat, page identity,
 * and scrolled to the end the last body child sits above the dock.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsDetailShotsTest {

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
        File dir = new File("build/shots"); dir.mkdirs();
        File out = new File(dir, name + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        Assert.assertTrue(name + " too small", out.length() > 10_000);
        System.out.println("SET-SHOT " + name + " " + w + "x" + h + " " + out.length() + "B");
        return bmp;
    }

    private static String name0(String section) {
        return section.isEmpty() ? "hub" : section;
    }

    private void run(String tag) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        String[] sections = {"", "appearance", "language", "notifications", "learning", "coach", "data", "about"};
        for (String s : sections) {
            a.settingsSection = s;
            a.showPage("settings");
            ShadowLooper.idleMainLooper();
            Assert.assertEquals(name0(s) + " page identity", "settings", a.page);
            String name = "set-" + tag + "-" + (s.isEmpty() ? "hub" : s);
            shoot(a, name);
            View root = a.getWindow().getDecorView();
            ScrollView sv = scroll(root);
            Assert.assertNotNull(name + " scroll", sv);
            sv.scrollTo(0, Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight()));
            ShadowLooper.idleMainLooper();
            shoot(a, name + "-end");
            int navTop = absTop(a.navigation, root);
            View last = a.body.getChildAt(a.body.getChildCount() - 1);
            int lastBottom = absTop(last, root) + last.getHeight();
            System.out.println("SET-REACH " + name + " lastBottom=" + lastBottom + " navTop=" + navTop);
            Assert.assertTrue(name + " last content covered by dock: "
                    + lastBottom + " > " + navTop, lastBottom <= navTop);
            sv.scrollTo(0, 0);
        }
    }

    @Test public void settings411() throws Exception { run("411"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void settingsXLargeFont() throws Exception { run("xl"); }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void settings320() throws Exception { run("320"); }

    @Test @Config(sdk = 34, qualifiers = "de-w411dp-h891dp-xxhdpi")
    public void settings411German() throws Exception {
        chooseGerman();
        try { run("de411"); } finally { chooseEnglish(); }
    }

    @Test @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void settings320German() throws Exception {
        chooseGerman();
        try { run("320de"); } finally { chooseEnglish(); }
    }

    /**
     * Motion residue (settings navigation): hub -> each section ->
     * hub settle keeps the dock visible with labels/order unchanged.
     * Stills/geometry only; pacing/jank stays emulator/device tier.
     * Train44 proof: this sequence was 411-only (1/4 cells); the
     * identical switch now settles at 320/XL/320-DE (4/4), where
     * DE section names and XL labels compete with the dock.
     */
    @Test public void settingsSectionSwitchKeepsDockLabelsAndOrder() {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        settingsSectionSwitch("411");
    }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void settingsSectionSwitchSettlesAt320() {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        settingsSectionSwitch("320");
    }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi",
            fontScale = 2.0f)
    public void settingsSectionSwitchSettlesAtXl() {
        AppLanguage.set(RuntimeEnvironment.getApplication(), AppLanguage.EN);
        settingsSectionSwitch("XL");
    }

    @Test @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void settingsSectionSwitchSettlesAt320De() {
        chooseGerman();
        try {
            settingsSectionSwitch("320-DE");
        } finally {
            chooseEnglish();
        }
    }

    private static void settingsSectionSwitch(String cell) {
        MainActivity a = Robolectric.buildActivity(MainActivity.class)
                .create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        List<String> hubLabels = null;
        String[] sections = {"", "appearance", "language", "notifications",
                "learning", "coach", "data", "about", ""};
        for (String s : sections) {
            a.settingsSection = s;
            a.showPage("settings");
            ShadowLooper.idleMainLooper();
            Assert.assertEquals("settings", a.page);
            Assert.assertNotNull(a.navigation);
            Assert.assertEquals("dock visible on " + name0(s),
                    View.VISIBLE, a.navigation.getVisibility());
            List<String> labels = new ArrayList<>();
            for (int i = 0; i < a.navigation.getChildCount(); i++) {
                CharSequence cd = a.navigation.getChildAt(i)
                        .getContentDescription();
                labels.add(cd == null ? "" : cd.toString());
            }
            if (hubLabels == null) hubLabels = labels;
            Assert.assertEquals("dock labels/order changed on " + name0(s),
                    hubLabels, labels);
            System.out.println("MOTION settings settle cell=" + cell
                    + " section=" + name0(s)
                    + " dockH=" + a.navigation.getHeight());
        }
    }

    /** German is a Settings choice now (English default), not the
     *  device locale: choose it before boot. See AppLanguage. */
    private static void chooseGerman() {
        AppLanguage.set(org.robolectric.RuntimeEnvironment.getApplication(), AppLanguage.DE);
    }

    private static void chooseEnglish() {
        AppLanguage.set(org.robolectric.RuntimeEnvironment.getApplication(), AppLanguage.EN);
    }
}
