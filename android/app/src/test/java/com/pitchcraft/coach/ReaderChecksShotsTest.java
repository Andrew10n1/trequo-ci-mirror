package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Inline reader checks: contrast of the check block and renders at 1.0x and 1.3x. JVM only. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ReaderChecksShotsTest {
    private static EditorialReaderActivity open(String id) {
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), EditorialReaderActivity.class).putExtra(EditorialReaderActivity.EXTRA_LESSON, id);
        return Robolectric.buildActivity(EditorialReaderActivity.class, i).create().start().resume().visible().get();
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private static void shoot(EditorialReaderActivity a, String name, int scrollY) throws Exception {
        View root = a.getWindow().getDecorView();
        java.util.List<View> all = new java.util.ArrayList<>(); collect(root, all);
        for (View v : all) if (v instanceof ScrollView) ((ScrollView) v).scrollTo(0, scrollY);
        ShadowLooper.idleMainLooper();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2280);
        Bitmap b = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static double lum(int c) {
        double[] v = {android.graphics.Color.red(c) / 255.0, android.graphics.Color.green(c) / 255.0, android.graphics.Color.blue(c) / 255.0};
        for (int i = 0; i < 3; i++) v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05); }

    private static int topOf(View v, View root) {
        int y = 0; View c = v;
        while (c != null && c != root) { y += c.getTop(); c = c.getParent() instanceof View ? (View) c.getParent() : null; }
        return y;
    }

    private static void checks(String name) throws Exception {
        EditorialReaderActivity a = open("l4-27");
        java.util.List<View> all = new java.util.ArrayList<>(); collect(a.getWindow().getDecorView(), all);
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2280);
        View check = null; ScrollView sv = null;
        for (View v : all) { if (ReaderQuizChecks.TAG.equals(v.getTag()) && check == null) check = v; if (v instanceof ScrollView) sv = (ScrollView) v; }
        assertTrue("an inline check is on the page", check != null);
        java.util.List<View> inner = new java.util.ArrayList<>(); collect(check, inner);
        for (View v : inner) if (v instanceof TextView && ((TextView) v).getText().length() > 0 && v.getVisibility() == View.VISIBLE) {
            TextView t = (TextView) v;
            int bg = EditorialReaderActivity.DARK;
            assertTrue("contrast >= 4.5 for '" + t.getText().subSequence(0, Math.min(20, t.getText().length())) + "'", contrast(t.getCurrentTextColor(), bg) >= 4.5);
        }
        int y = Math.max(0, topOf(check, sv.getChildAt(0)) - 200);
        shoot(a, name + "-before", y);
        for (View v : inner) if (v.isClickable()) { v.performClick(); break; }
        ShadowLooper.idleMainLooper();
        shoot(a, name + "-after", y);
    }

    @Test public void renderChecks10() throws Exception { checks("rc-10"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderChecks13() throws Exception { checks("rc-13"); }
}
