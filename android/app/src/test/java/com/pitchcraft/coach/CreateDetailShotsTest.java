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
import java.util.ArrayList;
import java.util.List;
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
 * Create surface at 411 / XL fontScale 2.0 / 320 / 320-DE, first to
 * end frames: render-proven against the one-piece square-hairline
 * grammar (Analyse/Board/Settings). Geometry pins: exhibit hero,
 * six numbered plaque-index rows (hairline rule, >=48dp target,
 * spoken title), problem door, session-plan focal square
 * (radius 0); no all-caps label text in the body;
 * scrolled to the end the last body child sits fully above the dock.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CreateDetailShotsTest {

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

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static View findTag(View root, String tag) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) if (tag.equals(v.getTag())) return v;
        return null;
    }

    private static View findDesc(View root, String prefix) {
        List<View> all = new ArrayList<>();
        collect(root, all);
        for (View v : all) {
            CharSequence d = v.getContentDescription();
            if (d != null && d.toString().startsWith(prefix)) return v;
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
        System.out.println("CR-SHOT " + name + " " + w + "x" + h + " " + out.length() + "B");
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
        Assert.assertTrue(name + " background not GradientDrawable: " + bg,
                bg instanceof GradientDrawable);
        float r = ((GradientDrawable) bg).getCornerRadius();
        System.out.println("CR-RADIUS " + name + " " + r);
        Assert.assertEquals(name + " not square hairline cell", 0f, r, 0.5f);
    }


    /** Plaque-index row pin (bento tiles removed 2026-12-30): the
     *  row found by its spoken title must carry its plaque tag, be
     *  clickable, measure at/above the 48dp touch floor, and open
     *  with the 1dp hairline rule in the Create hairline ink --
     *  no tile plate background. Equal strength to the old
     *  square-tile pin: route target, geometry and grammar. */
    private static void assertPlaque(String name, View v, String page) {
        Assert.assertNotNull(name + " plaque row missing", v);
        Assert.assertEquals(name + " plaque tag",
                "create-plaque-" + page, v.getTag());
        Assert.assertTrue(name + " plaque row not clickable",
                v.isClickable());
        float density = v.getResources().getDisplayMetrics().density;
        Assert.assertTrue(name + " plaque row under 48dp: "
                + v.getHeight() + "px",
                v.getHeight() >= Math.round(48 * density));
        Assert.assertTrue(name + " plaque row has tile plate",
                !(v.getBackground() instanceof GradientDrawable));
        Assert.assertTrue(name + " plaque row not a group",
                v instanceof ViewGroup);
        View rule = ((ViewGroup) v).getChildAt(0);
        Assert.assertTrue(name + " hairline rule height " + rule.getHeight(),
                rule.getHeight() >= 1
                        && rule.getHeight() <= Math.max(1, Math.round(density)));
        Assert.assertTrue(name + " hairline not a colour rule: "
                + rule.getBackground(),
                rule.getBackground() instanceof
                        android.graphics.drawable.ColorDrawable);
        Assert.assertEquals(name + " hairline ink",
                TrequoWorld.CREATE.hairline(),
                ((android.graphics.drawable.ColorDrawable)
                        rule.getBackground()).getColor());
        System.out.println("CR-PLAQUE " + name + " h=" + v.getHeight());
    }

    /** Plaque surface pin: unboxed column opening with a hairline
     *  rule, never a gradient plate (whole-family redesign). */
    private static void assertPlaqueSurface(String name, View v) {
        Assert.assertNotNull(name + " missing", v);
        Assert.assertTrue(name + " has box background: " + v.getBackground(),
                !(v.getBackground() instanceof GradientDrawable));
        Assert.assertTrue(name + " not a group", v instanceof ViewGroup);
        View rule = ((ViewGroup) v).getChildAt(0);
        Assert.assertTrue(name + " first child not hairline rule: "
                + rule.getBackground(),
                rule.getBackground()
                        instanceof android.graphics.drawable.ColorDrawable);
        System.out.println("CR-PLAQUE-SURFACE " + name);
    }

    private void run(String tag) throws Exception { run(tag, false); }

    private void run(String tag, boolean german) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.store.put("session.blocks",
                "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},"
                + "{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},"
                + "{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},"
                + "{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        a.showPage("create");
        ShadowLooper.idleMainLooper();
        String name = "cr-" + tag;
        shoot(a, name);
        if ("411".equals(tag)) {
            // Index peek: plaque row 01 whole above the dock in the
            // first viewport, not sliced under it / lost in a void.
            View root0 = a.getWindow().getDecorView();
            View first = findTag(root0, "create-plaque-clipimport");
            Assert.assertNotNull(name + " first plaque missing", first);
            int firstBottom = absTop(first, root0) + first.getHeight();
            int dockTop = absTop(a.navigation, root0);
            System.out.println("CR-PEEK " + name + " firstBottom="
                    + firstBottom + " dockTop=" + dockTop);
            Assert.assertTrue(name + " first plaque sliced by dock: "
                    + firstBottom + " > " + dockTop,
                    firstBottom <= dockTop);
        }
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
        sv.scrollTo(0, 3 * max / 4);
        ShadowLooper.idleMainLooper();
        shoot(a, name + "-late");
        sv.scrollTo(0, max);
        ShadowLooper.idleMainLooper();
        shoot(a, name + "-end");
        int navTop = absTop(a.navigation, root);
        View last = a.body.getChildAt(a.body.getChildCount() - 1);
        int lastBottom = absTop(last, root) + last.getHeight();
        System.out.println("CR-REACH " + name + " lastBottom=" + lastBottom + " navTop=" + navTop);
        Assert.assertTrue(name + " last content covered by dock: "
                + lastBottom + " > " + navTop, lastBottom <= navTop);
        // One-piece grammar pins (after frames, so before-renders exist).
        // Descriptions are localized resources now (Create DE slice):
        // pin the exact spoken label in the language under test.
        // Board hero is now the full-bleed photo (ui-refs): no
        // gradient plate; it must exist and open the board.
        View boardHero = findDesc(root,
                german ? "Taktiktafel." : "Tactical board.");
        Assert.assertNotNull(name + " board-hero missing", boardHero);
        Assert.assertTrue(name + " board-hero not clickable",
                boardHero.isClickable());
        assertPlaque(name + " plan", findDesc(root,
                german ? "Einheitenplaner." : "Session builder."), "session");
        assertPlaque(name + " clip", findDesc(root,
                german ? "Clip analysieren." : "Analyse a clip."), "clipimport");
        assertPlaque(name + " youth", findDesc(root, "D\u2011Jugend."), "djugend");
        assertPlaque(name + " model", findDesc(root,
                german ? "Spielmodell." : "Game model."), "modelstudio");
        assertPlaque(name + " drill", findDesc(root,
                german ? "Neue \u00dcbung." : "New drill."), "drillnew");
        assertPlaque(name + " coachk", findDesc(root, "Coach K."), "coach");
        assertPlaqueSurface(name + " problem-door", findTag(root, "create-problem-door"));
        assertPlaqueSurface(name + " session-focal", findTag(root, "create-lead"));
        assertSquare(name + " route-segment", findTag(root, "rail-step-0"));
        assertPlaqueSurface(name + " routine-plaque", findDesc(root, "ROUTINE: Near-post flick"));
        Assert.assertNotNull(name + " week load plaque missing",
                findTag(root, "create-week-load"));
        Assert.assertNotNull(name + " week model plaque missing",
                findTag(root, "create-week-model"));
        // No tracked-uppercase label residue in the body: visible text
        // with 4+ letters is never authored all-caps.
        List<View> body = new ArrayList<>();
        collect(a.body, body);
        for (View v : body) {
            if (!(v instanceof TextView) || v.getVisibility() != View.VISIBLE) continue;
            String text = String.valueOf(((TextView) v).getText()).trim();
            int letters = 0;
            for (int i = 0; i < text.length(); i++) {
                if (Character.isLetter(text.charAt(i))) letters++;
            }
            // UNREVIEWED is the pinned honesty-status token (data, not
            // a label); every other all-caps text is label residue.
            if (letters >= 4 && !"UNREVIEWED".equals(text)) {
                System.out.println("CR-LABEL " + name + " '" + text + "'");
                Assert.assertFalse(name + " all-caps label residue: " + text,
                        text.equals(text.toUpperCase(java.util.Locale.ROOT)));
            }
        }
    }

    @Test public void create411() throws Exception { run("411"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void createXLargeFont() throws Exception { run("xl"); }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void create320() throws Exception { run("320"); }

    @Test @Config(sdk = 34, qualifiers = "de-w320dp-h640dp-xxhdpi")
    public void create320German() throws Exception { chooseGerman(); run("320de", true); }

    /** German is a Settings choice now (English default), not the
     *  device locale: choose it before boot. See AppLanguage. */
    private static void chooseGerman() {
        AppLanguage.set(org.robolectric.RuntimeEnvironment.getApplication(), AppLanguage.DE);
    }
}
