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

/** Renders the pro-tool screens to build/shots for a human to look at. No assertions on pixels. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ProToolsShotsTest {
    private static final int W = 1080;

    private static ScrollView findScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { ScrollView s = findScroll(((ViewGroup) v).getChildAt(i)); if (s != null) return s; }
        return null;
    }

    private static void shoot(MainActivity a, String name, TrequoWorld world) throws Exception {
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        ScrollView s = findScroll(root);
        View c = s != null && s.getChildCount() > 0 ? s.getChildAt(0) : root;
        c.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = Math.min(Math.max(c.getMeasuredHeight(), 1200), 7000);
        c.layout(0, 0, W, h);
        Bitmap bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        cv.drawColor(world.bg);
        c.draw(cv);
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static MainActivity open(String page) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("session.blocks", "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"x\"},{\"name\":\"Rondo\",\"minutes\":20,\"focus\":\"x\"}]");
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, page); ShadowLooper.idleMainLooper();
        return a;
    }

    @Test public void create() throws Exception { shoot(open("create"), "protools-create", TrequoWorld.CREATE); }

    @Test public void board() throws Exception {
        MainActivity a = open("boardpro");
        for (String s : new String[]{"4-3-3"}) { java.util.List<android.widget.TextView> l = new java.util.ArrayList<>(); collect(a.body, l); for (android.widget.TextView t : l) if (t.getText().toString().equals(s)) t.performClick(); }
        shoot(a, "protools-board", TrequoWorld.BOARD);
    }

    private static void collect(View v, java.util.List<android.widget.TextView> out) {
        if (v instanceof android.widget.TextView) out.add((android.widget.TextView) v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
    }

    @Test public void studio() throws Exception { shoot(open("modelstudio"), "protools-modelstudio", TrequoWorld.CREATE); }

    @Test public void studioCompare() throws Exception {
        MainActivity a = open("modelstudio");
        java.util.List<android.widget.TextView> l = new java.util.ArrayList<>(); collect(a.body, l);
        for (android.widget.TextView t : l) if (t.getText().toString().equals("Compare")) t.performClick();
        shoot(a, "protools-modelstudio-compare", TrequoWorld.CREATE);
    }

    @Test public void drill() throws Exception { shoot(open("drillnew"), "protools-drill", TrequoWorld.CREATE); }

    @Test public void coach() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.pendingCoachContext = CoachKSurfaceEntry.sessionContext(new org.json.JSONArray());
        try {
            org.json.JSONArray objects = new org.json.JSONArray().put(new org.json.JSONObject().put("type", "player").put("team", "us").put("x", 50).put("y", 30));
            org.json.JSONObject snap = new org.json.JSONObject().put("phase", 0).put("phases", new org.json.JSONArray().put(new org.json.JSONObject().put("name", "p").put("objects", objects).put("arrows", new org.json.JSONArray()).put("zones", new org.json.JSONArray())));
            a.pendingCoachContext = CoachKSurfaceEntry.boardContext(snap);
        } catch (org.json.JSONException e) { throw new RuntimeException(e); }
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, "coach"); ShadowLooper.idleMainLooper();
        shoot(a, "protools-coach", TrequoWorld.COACH);
    }
}
