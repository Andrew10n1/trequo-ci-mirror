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

/** Render helper (pixels for human inspection, no assertions beyond not throwing): the chaptered track screen at 1x and 2x text. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TrackChaptersShotsTest {
    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = scroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private static boolean visible(View v) {
        for (android.view.ViewParent p = v.getParent(); v != null; v = p instanceof View ? (View) p : null, p = v == null ? null : v.getParent())
            if (v.getVisibility() != View.VISIBLE) return false;
        return true;
    }

    private static int top(View v, View stop) {
        int y = 0;
        for (View c = v; c != null && c != stop; c = c.getParent() instanceof View ? (View) c.getParent() : null) y += c.getTop();
        return y;
    }

    private void shoot(String track, String name) throws Exception { shoot(track, name, 0); }

    /** pos 0 = chapter focus (old behaviour), 1 = first scroll position (top), 2 = last scroll position (bottom). */
    private void shoot(String track, String name, int pos) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.expandedTrackId = track;
        HubSmokeSupport.tapNav(a, "Learn");
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels, h = (int) (w * 2.1f);
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        ScrollView sv = scroll(root);
        if (pos == 1) sv.scrollTo(0, 0);
        else if (pos == 2) { View c = sv.getChildAt(0); sv.scrollTo(0, Math.max(0, c.getHeight() - sv.getHeight())); }
        else for (View v : HubSmokeSupport.all(a.body)) if ("chapter-header".equals(v.getTag()) && visible(v)) {
            sv.scrollTo(0, Math.max(0, top(v, sv.getChildAt(0)) - 330));
            break;
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    @Test public void t4() throws Exception { shoot("t4", "chap-1x-t4"); }
    @Test public void t2() throws Exception { shoot("t2", "chap-1x-t2"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void t4Large() throws Exception { shoot("t4", "chap-2x-t4"); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void t2Narrow() throws Exception { shoot("t2", "chap-320-t2"); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void t2NarrowLarge() throws Exception { shoot("t2", "chap-320xl-t2"); }
    @Test public void firstLast1x() throws Exception { shoot("t4", "scr-1x-first", 1); shoot("t4", "scr-1x-last", 2); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void firstLastNarrowLarge() throws Exception { shoot("t4", "scr-320xl-first", 1); shoot("t4", "scr-320xl-last", 2); }

    /** Honest large-text fixtures: w411dp at system font scale 1.3 (the 2.0 cases above are a stress test, not 1.3). */
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void t4Scale13() throws Exception { shoot("t4", "chap-13-t4"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void t2Scale13() throws Exception { shoot("t2", "chap-13-t2"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void firstLastScale13() throws Exception { shoot("t4", "scr-13-first", 1); shoot("t4", "scr-13-last", 2); }
}
