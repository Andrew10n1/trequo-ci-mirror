package com.pitchcraft.coach;

import android.content.Context;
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

/** In-app Players & Welfare renders with one saved player, top and scrolled to end (JVM render only, not device proof). */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class PlayerShotTest {
    private static final int W = 1080, H = 2400;

    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = scroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private static void shoot(MainActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private void run(String tag) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().putString("data.v1",
                "{\"players\":[{\"alias\":\"Player 7\",\"id\":\"p1\",\"ageBand\":\"u12\",\"goals\":[],\"playerGoal\":\"\",\"checkins\":[],\"reviewNote\":\"\"}]}").commit();
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, "players"); ShadowLooper.idleMainLooper();
        shoot(a, "rd-players-" + tag + "-top");
        ScrollView s = scroll(a.getWindow().getDecorView());
        if (s != null) { s.scrollTo(0, 100000); }
        shoot(a, "rd-players-" + tag + "-end");
    }

    @Test public void players1x() throws Exception { run("1x"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void players13x() throws Exception { run("big"); }
}
