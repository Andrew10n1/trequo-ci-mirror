package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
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
public class LessonStageShotsTest {
    private int W = 1080, H = 2280;

    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = scroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private void shoot(MainActivity a, String name) throws Exception {
        W = a.getResources().getDisplayMetrics().widthPixels; H = a.getResources().getDisplayMetrics().heightPixels;
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        save(bmp, name); bmp.recycle();
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void big() throws Exception { run("big"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void xl() throws Exception { run("xl"); }

    @Test @Config(sdk = 34, qualifiers = "w360dp-h740dp-xxhdpi")
    public void w360() throws Exception { run("w360"); }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.3f)
    public void w320() throws Exception { run("w320"); }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2.0f)
    public void w320xl() throws Exception { run("w320xl"); }

    @Test public void normal() throws Exception { run("new"); }

    private static final String[] LESSONS = {"l1-2", "l4-28", "l7-7"};

    private void run(String tag) throws Exception {
        String prefix = "stage";
        File pf = new File("/tmp/stagepfx");
        if (pf.exists()) prefix = new String(java.nio.file.Files.readAllBytes(pf.toPath())).trim();
        for (String id : LESSONS) {
            MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
            ActivityLoadHelper.awaitCurriculum(a);
            a.learn.openLesson(id); ShadowLooper.idleMainLooper();
            View decor = a.getWindow().getDecorView();
            decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, W, H);
            W = a.getResources().getDisplayMetrics().widthPixels; H = a.getResources().getDisplayMetrics().heightPixels;
            decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, W, H);
            ScrollView sv = scroll(decor);
            sv.scrollTo(0, 0); shoot(a, prefix + "-" + tag + "-" + id + "-top");
            sv.scrollTo(0, 100000); shoot(a, prefix + "-" + tag + "-" + id + "-low");
            java.util.List<View> rows = new java.util.ArrayList<>();
            for (View v : HubSmokeSupport.all(a.body)) if (v.getContentDescription() != null && v.getContentDescription().toString().endsWith("Tap to expand.")) rows.add(v);
            for (View v : rows) v.performClick();
            decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, W, H);
            sv.scrollTo(0, 100000); shoot(a, prefix + "-" + tag + "-" + id + "-open");
        }
    }
}
