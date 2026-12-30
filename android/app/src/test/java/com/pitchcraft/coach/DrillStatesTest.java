package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Renders the flat Drill Library list for visual review (JVM render only, not device proof). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
public class DrillStatesTest {
    private static View find(View v) {
        if (v instanceof DrillDiagramView) return v;
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { View r = find(g.getChildAt(i)); if (r != null) return r; } }
        return null;
    }
    private static int topIn(View v, View root) { int t = 0; while (v != root && v != null) { t += v.getTop(); v = (View) v.getParent(); } return t; }
    private static int leftIn(View v, View root) { int t = 0; while (v != root && v != null) { t += v.getLeft(); v = (View) v.getParent(); } return t; }

    /** In-app drill detail (real activity container), diagram cropped from the full render at start and mid-movement. JVM render only. */
    @Test public void drillStatesA() throws Exception { run(new String[]{"rondo","wallpass","overlap","thirdman","press","linebreak"}); }
    @Test public void drillStatesB() throws Exception { run(new String[]{"1v1box","switch","boxshape","buildup","finbox"}); }

    private void run(String[] ids) throws Exception {
        // W6 gate: the drill detail only renders its diagram after a committed prediction,
        // so seed the evidence log these render checks are about.
        StringBuilder ev = new StringBuilder("[");
        for (String id : ids) {
            if (ev.length() > 1) ev.append(',');
            ev.append("{\"drill\":\"").append(id).append("\"}");
        }
        ev.append(']');
        org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences("pitchcraft", 0).edit()
                .putString("drill.predict.evidence.v1", ev.toString()).commit();
        for (String id : ids) {
            for (int state = 0; state < 2; state++) {
                System.gc();
                DrillLibraryActivity a = Robolectric.buildActivity(DrillLibraryActivity.class).setup().get();
                java.lang.reflect.Field f = DrillLibraryActivity.class.getDeclaredField("openId"); f.setAccessible(true);
                f.set(a, id);
                java.lang.reflect.Method r = DrillLibraryActivity.class.getDeclaredMethod("render"); r.setAccessible(true); r.invoke(a);
                org.robolectric.shadows.ShadowLooper.idleMainLooper();
                View v = a.getWindow().getDecorView();
                v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY));
                v.layout(0, 0, 1080, 2400);
                DrillDiagramView dv = (DrillDiagramView) find(v);
                if (state == 1) {
                    dv.setPlaying(true);
                    org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(1500));
                }
                Bitmap b = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
                v.draw(new Canvas(b));
                int x = Math.max(0, leftIn(dv, v)), y = Math.max(0, topIn(dv, v));
                Bitmap crop = Bitmap.createBitmap(b, x, y, Math.min(dv.getWidth(), 1080 - x), Math.min(dv.getHeight(), 2400 - y));
                File dir = new File("build/shots"); dir.mkdirs();
                try (FileOutputStream o = new FileOutputStream(new File(dir, "rd-dstate-" + id + "-" + state + ".png"))) { crop.compress(Bitmap.CompressFormat.PNG, 100, o); }
            }
        }
    }
}
