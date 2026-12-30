package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Functional round trip on the Create session page (type into fields, press Add, state persisted and re-rendered) and
 * layout checks of the text fields at normal and 1.3x font scale. JVM/Robolectric only, not a device.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CreateSessionRoundTripTest {
    private static final int W = 1080, H = 2280;

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private static EditText field(MainActivity a, String hint) {
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        // The ladder card above the just-create form repeats the form's "Minutes" hint, so the last
        // exact match is the form's field: the form is added after the ladder in view order.
        EditText found = null;
        for (View v : all) if (v instanceof EditText && hint.contentEquals(((EditText) v).getHint())) found = (EditText) v;
        if (found == null) throw new AssertionError("no field " + hint);
        return found;
    }

    // Whole-family iteration 4: actions are exhibit plaque doors,
    // not boxed Buttons; the door speaks "Title. Caption" once.
    private static View button(MainActivity a, String text) {
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v.getContentDescription() != null
                && v.getContentDescription().toString().startsWith(text + ". ")) return v;
        throw new AssertionError("no plaque door " + text);
    }

    private static View desc(MainActivity a, String d) {
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        for (View v : all) if (v.getContentDescription() != null && d.contentEquals(v.getContentDescription())) return v;
        throw new AssertionError("no view described " + d);
    }

    private static void clickDesc(MainActivity a, String d) {
        desc(a, d).performClick();
        ShadowLooper.idleMainLooper();
    }

    private static void showSession(MainActivity a) throws Exception {
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, "session"); ShadowLooper.idleMainLooper();
    }

    private static void layout(MainActivity a) {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
    }

    private static void shot(MainActivity a, String name) throws Exception {
        layout(a);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        a.getWindow().getDecorView().draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static int absTop(View v, View root) {
        int y = 0; View c = v;
        while (c != null && c != root) { y += c.getTop(); if (c.getParent() instanceof ScrollView) y -= ((ScrollView) c.getParent()).getScrollY(); c = c.getParent() instanceof View ? (View) c.getParent() : null; }
        return y;
    }

    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = scroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private void run(float scale, String tag) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        Configuration c = new Configuration(a.getResources().getConfiguration()); c.fontScale = scale;
        a.getResources().updateConfiguration(c, a.getResources().getDisplayMetrics());
        showSession(a);
        // Test updated to the redesign (19fec325 CreateHub "a session in chapters"): the add form
        // ("Chapter name" / "Minutes" / "Coaching focus / constraint", button "Add chapter") opens from
        // the "Add a chapter to this session" icon (19fec325 CreateHub.java:451-455); a saved chapter
        // reads "Chapter N: name, M minutes" (:326); the PDF export is the footer row "Take this session
        // to the pitch — export PDF" (:522); the bottom nav's tabs are NAV_TABS (MainActivity.java:82-85),
        // so the nav bar is located by its "Coach K" label instead of main's "Profil".
        clickDesc(a, "Just create a chapter (skip the ladder)");
        EditText name = field(a, "Chapter name"), minutes = field(a, "Minutes"), focus = field(a, "Coaching focus / constraint");
        name.setText("Rondo warm-up"); minutes.setText("12"); focus.setText("Scan before receiving");
        layout(a);
        int min48 = PremiumUi.dp(a, 48);
        for (EditText e : new EditText[]{name, minutes, focus, field(a, "Learning objective")}) {
            assertTrue(tag + " field " + e.getHint() + " height " + e.getHeight(), e.getHeight() >= min48);
        }
        shot(a, "create-" + tag + "-before");
        button(a, "Add chapter").performClick(); ShadowLooper.idleMainLooper();
        JSONArray blocks = a.store.getArray("session.blocks");
        assertEquals(tag, 1, blocks.length());
        assertEquals("Rondo warm-up", blocks.getJSONObject(0).getString("name"));
        assertEquals(12, blocks.getJSONObject(0).getInt("minutes"));
        // re-render from the store: the saved block must come back after a fresh page load
        showSession(a);
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        boolean seen = false;
        for (View v : all) if (v.getContentDescription() != null && v.getContentDescription().toString().startsWith("Chapter 1: Rondo warm-up, 12 minutes")) seen = true;
        assertTrue(tag + " block text rendered after reload", seen);
        shot(a, "create-" + tag + "-after");
        // bottom reachability: scrolled to the end, the last control must sit fully above the bottom navigation
        layout(a);
        View root = a.getWindow().getDecorView();
        ScrollView sv = scroll(root);
        sv.scrollTo(0, Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight()));
        layout(a);
        View last = desc(a, "Take this session to the pitch — export PDF");
        View navLabel = null;
        java.util.List<View> views = new java.util.ArrayList<>(); collect(root, views);
        for (View v : views) if (v instanceof android.widget.TextView && "Coach K".contentEquals(((android.widget.TextView) v).getText())) navLabel = v;
        int navTop = absTop((View) navLabel.getParent().getParent(), root);
        int lastBottom = absTop(last, root) + last.getHeight();
        System.out.println("REACH " + tag + " lastBottom=" + lastBottom + " navTop=" + navTop + " scrollH=" + sv.getHeight() + " contentH=" + sv.getChildAt(0).getHeight());
        assertTrue(tag + " export button covered by nav: bottom " + lastBottom + " navTop " + navTop, lastBottom <= navTop);
        shot(a, "create-" + tag + "-end");
    }

    @Test public void roundTripNormalFont() throws Exception { run(1.0f, "1x"); }
    @Test public void roundTripLargeFont() throws Exception { run(1.3f, "13x"); }
}
