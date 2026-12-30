package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Renders Game Lab and Game Model, top and scrolled end (output only; no assertions on layout). Original: five hubs for before/after comparison. Pixels for human inspection (JVM only, no device). Tag via -Dshots.tag, default "cur". */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GameScreensShotsTest {
    private static final int W = 1080, H = 2280;

    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = scroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private static View byText(View v, String t) {
        if (v instanceof android.widget.TextView && t.contentEquals(((android.widget.TextView) v).getText())) return v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { View r = byText(g.getChildAt(i), t); if (r != null) return r; } }
        return null;
    }

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static void shoot(MainActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name);
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void big() throws Exception { run("big"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void xl() throws Exception { run("xl"); }

    @Test public void normal() throws Exception { run("new"); }

    private void run(String tag) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        for (String p : new String[]{"gamelab", "model", "decision", "review"}) {
            show.invoke(a, p); ShadowLooper.idleMainLooper();
            shoot(a, "gm-" + tag + "-" + p);
            if (p.equals("gamelab")) {
                a.getWindow().getDecorView().findViewWithTag("gamelab.section.1").performClick(); ShadowLooper.idleMainLooper();
                for (int k = 0; k < 2; k++) { View add = byText(a.getWindow().getDecorView(), "+ Add principle"); if (add != null) add.performClick(); ShadowLooper.idleMainLooper(); }
                shoot(a, "gm-" + tag + "-gamelab-principles");
                a.getWindow().getDecorView().findViewWithTag("gamelab.section.2").performClick(); ShadowLooper.idleMainLooper();
                View runBtn = byText(a.getWindow().getDecorView(), "\u25b6 Run stress test");
                if (runBtn != null) { runBtn.performClick(); ShadowLooper.idleMainLooper(); }
                ScrollView s3 = scroll(a.getWindow().getDecorView());
                if (s3 != null) s3.scrollTo(0, 700);
                shoot(a, "gm-" + tag + "-gamelab-result");
                if (s3 != null) { s3.scrollTo(0, Math.max(0, s3.getChildAt(0).getHeight() - s3.getHeight())); shoot(a, "gm-" + tag + "-gamelab-result-end"); }
                ScrollView s2 = scroll(a.getWindow().getDecorView());
                if (s2 != null) s2.scrollTo(0, 0);
            }
            ScrollView sv = scroll(a.getWindow().getDecorView());
            if (sv != null) { sv.scrollTo(0, Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight())); shoot(a, "gm-" + tag + "-" + p + "-end"); sv.scrollTo(0, 0); }
        }
    }
}
