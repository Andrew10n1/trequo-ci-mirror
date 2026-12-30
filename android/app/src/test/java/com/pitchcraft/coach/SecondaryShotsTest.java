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
public class SecondaryShotsTest {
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
        for (String page : new String[]{"coach","model","review"}) runPage(tag, page);
    }

    private void runPage(String tag, String page) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.getSharedPreferences("pitchcraft_playerdev", Context.MODE_PRIVATE).edit().putString("data.v1",
                "{\"players\":[{\"alias\":\"Player 7\",\"id\":\"p1\",\"ageBand\":\"u12\",\"goals\":[],\"playerGoal\":\"\",\"checkins\":[],\"reviewNote\":\"\"}]}").commit();
        if ("coach".equals(page)) {
            // LAYOUT FIXTURE ONLY: a made-up reply to see a populated response. Not a live Coach K answer; no endpoint is configured.
            a.store.put("coach.last", "Fixture text for layout only. Press from the front, keep the striker on the ball side, and ask the nearest midfielder to cover the pass back. Check what you saw before changing the plan.");
        }
        if ("review".equals(page)) {
            String[] ty = {"Turnover","Shot","Turnover","Key pass","Turnover","Tackle","Goal","Turnover","Shot","Cross","Turnover","Recovery","Turnover","Chance"};
            String[] zn = {"Defensive third","Middle third","Defensive third","Middle third","Defensive third","Middle third","Attacking third","Defensive third","Attacking third","Attacking third","Defensive third","Middle third","Defensive third","Attacking third"};
            org.json.JSONArray ev = new org.json.JSONArray();
            for (int i = 0; i < ty.length; i++) ev.put(new org.json.JSONObject().put("type", ty[i]).put("team", i % 5 == 4 ? "them" : "us").put("period", i < 8 ? 1 : 2).put("zone", zn[i]).put("minute", 5 + i * 6).put("player", "").put("time", 1700000000000L + i * 1000L));
            a.store.put("match.events", ev.toString());
        }
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, page); ShadowLooper.idleMainLooper();
        shoot(a, "rd-"+page+"-pop-" + tag + "-top");
        ScrollView s = scroll(a.getWindow().getDecorView());
        if (s != null) { s.scrollTo(0, 100000); }
        shoot(a, "rd-"+page+"-pop-" + tag + "-end");
    }

    @Test public void sec1x() throws Exception { run("1x"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void sec13x() throws Exception { run("big"); }
}
