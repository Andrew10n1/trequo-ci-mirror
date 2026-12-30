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

/** Analyse hub render check: renders real screens with Robolectric native graphics and writes PNGs to build/shots. Pixels are for human inspection; no assertions on appearance. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CreateHubShotsTest {
    private static final int W = 1080, H = 2280;

    private static ScrollView findScroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = findScroll(g.getChildAt(i)); if (s != null) return s; } }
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
        save(bmp, name + "-screen");
        ScrollView s = findScroll(root);
        if (s != null && s.getChildCount() > 0) {
            View c = s.getChildAt(0);
            c.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int h = Math.min(c.getMeasuredHeight(), 9000);
            if (h > H) {
                c.layout(0, 0, W, h);
                Bitmap full = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(full); fc.drawColor(TrequoTheme.BG); c.draw(fc);
                save(full, name + "-full");
            }
        }
    }

    private static void page(MainActivity a, String p) throws Exception {
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, p); ShadowLooper.idleMainLooper();
    }

    private static void create(String name) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("session.blocks", "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"x\"},{\"name\":\"Rondo\",\"minutes\":20,\"focus\":\"x\"},{\"name\":\"Game\",\"minutes\":30,\"focus\":\"x\"},{\"name\":\"Cool\",\"minutes\":5,\"focus\":\"x\"}]");
        page(a, "create"); shoot(a, name);
    }

    @Test public void renderCreate10() throws Exception { create("create-art-10"); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderCreate13() throws Exception { create("create-art-13"); }

    private static void sessionPage(String name) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("session.blocks", "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\"},{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"},{\"name\":\"Cool down\",\"minutes\":5,\"focus\":\"Review\"}]");
        page(a, "session"); shoot(a, name);
    }

    @Test public void renderSession10() throws Exception { sessionPage("session-art-10"); }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderSessionLinked13() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("session.blocks", "[{\"name\":\"Warm-up\",\"minutes\":15,\"focus\":\"Passing rhythm\"},{\"name\":\"Rondo 4v1\",\"minutes\":20,\"focus\":\"Pressing triggers\",\"drillId\":\"rondo\"},{\"name\":\"Game\",\"minutes\":30,\"focus\":\"Transitions\"}]");
        page(a, "session"); shoot(a, "session-linked-13");
    }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderSession13() throws Exception { sessionPage("session-art-13"); }

    @Test public void renderSessionShortBlocks() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("session.blocks", "[{\"name\":\"A\",\"minutes\":2,\"focus\":\"a\"},{\"name\":\"B\",\"minutes\":3,\"focus\":\"b\"},{\"name\":\"C\",\"minutes\":40,\"focus\":\"c\"},{\"name\":\"D\",\"minutes\":5,\"focus\":\"d\"},{\"name\":\"E\",\"minutes\":1,\"focus\":\"e\"}]");
        page(a, "session"); shoot(a, "session-short-10");
    }

    @Test @org.robolectric.annotation.Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderSessionShortBlocks13() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("session.blocks", "[{\"name\":\"A\",\"minutes\":2,\"focus\":\"a\"},{\"name\":\"B\",\"minutes\":3,\"focus\":\"b\"},{\"name\":\"C\",\"minutes\":40,\"focus\":\"c\"},{\"name\":\"D\",\"minutes\":5,\"focus\":\"d\"},{\"name\":\"E\",\"minutes\":1,\"focus\":\"e\"}]");
        page(a, "session"); shoot(a, "session-short-13");
    }
}
