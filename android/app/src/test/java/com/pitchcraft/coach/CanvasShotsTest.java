package com.pitchcraft.coach;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Renders the Profile bar chart, the Analyse timeline and the Profile "By track" cards at 1.0x, 1.3x and 2.0x (JVM pixels for inspection, not device). Tag from ~/cvtag.txt. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CanvasShotsTest {
    private static final int W = 1080, H = 2280;

    private static String tag() throws Exception {
        File f = new File(System.getProperty("user.home"), "cvtag.txt");
        return f.exists() ? new String(java.nio.file.Files.readAllBytes(f.toPath())).trim() : "cur";
    }

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    private static void collect(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out); }
    }

    private static Bitmap drawView(View v, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    private void run(String sc) throws Exception {
        String t = tag();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        float dens = a.getResources().getDisplayMetrics().density;
        BarChartView chart = new BarChartView(a);
        chart.setData(new String[]{"T1", "T2", "T3", "T4", "T5", "T6", "T7", "T8"}, new float[]{12, 7, 3, 0, 5, 1, 0, 0}, 0f, "none");
        int ch = BarChartView.heightPx(a, 8);
        Bitmap cb = drawView(chart, 1000, ch);
        save(cb, "cv-" + t + "-" + sc + "-bar");
        JSONArray ev = new JSONArray();
        int[] mins = {3, 8, 8, 8, 8, 14, 22, 31, 31, 45, 47, 52, 60, 66, 74, 74, 81, 88, 93};
        for (int i = 0; i < mins.length; i++) ev.put(new JSONObject().put("team", i % 3 == 0 ? "them" : "us").put("minute", mins[i]).put("type", i % 5 == 0 ? "Goal" : "Shot").put("period", mins[i] < 46 ? 1 : 2));
        AnalysisTimelineView tl = new AnalysisTimelineView(a, ev);
        save(drawView(tl, 1000, AnalysisTimelineView.heightPx(a)), "cv-" + t + "-" + sc + "-timeline");
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        show.invoke(a, "profile"); ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        java.util.List<View> all = new java.util.ArrayList<>(); collect(root, all);
        // Lane D folds licence/studios and the evidence tail behind toggle
        // rows; expand both so their disclosure rows are laid out and the
        // no-clip check below still covers them.
        for (View v : all) {
            Object tg = v.getTag();
            if ("profile.licence-studios-toggle".equals(tg)
                    || "profile.evidence-tail-toggle".equals(tg)) v.performClick();
        }
        ShadowLooper.idleMainLooper();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        all = new java.util.ArrayList<>(); collect(root, all);
        int checked = 0;
        for (View v : all) {
            if (!(v instanceof android.widget.LinearLayout)) continue;
            android.widget.LinearLayout row = (android.widget.LinearLayout) v;
            if (row.getChildCount() != 2 || !(row.getChildAt(1) instanceof android.widget.TextView)) continue;
            CharSequence tg = ((android.widget.TextView) row.getChildAt(1)).getText();
            if (!"+".contentEquals(tg)) continue;
            // Rows inside a collapsed drawer are never laid out; they cannot clip anything yet.
            if (row.getWidth() <= 0) continue;
            checked++;
            org.junit.Assert.assertTrue("title must end before the toggle: title.right=" + row.getChildAt(0).getRight()
                            + " toggle.left=" + row.getChildAt(1).getLeft() + " row.width=" + row.getWidth()
                            + " title.width=" + row.getChildAt(0).getWidth() + " toggle.width=" + row.getChildAt(1).getWidth(),
                    row.getChildAt(0).getRight() + 4 <= row.getChildAt(1).getLeft());
        }
        // Profile disclosure is fold toggles now (licence/evidence folds
        // expanded above); +-toggle section rows may legitimately be 0.
        boolean foldToggle = false;
        for (View v : all) {
            Object tg = v.getTag();
            if ("profile.licence-studios-toggle".equals(tg)
                    || "profile.evidence-tail-toggle".equals(tg)) foldToggle = true;
        }
        org.junit.Assert.assertTrue("profile fold toggles present", foldToggle);
        ScrollView sv = null; for (View v : all) if (v instanceof ScrollView) { sv = (ScrollView) v; break; }
        sv.scrollTo(0, Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight()));
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap pb = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(pb));
        save(pb, "cv-" + t + "-" + sc + "-profile-end");
    }

    private void premium(String sc) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        int w = 1080;
        int[] lv = {12, 30, 8, 3};
        JSONArray blocks = new JSONArray();
        for (int i = 0; i < 4; i++) blocks.put(new JSONObject().put("minutes", 5 + 10 * i).put("name", "B" + i).put("type", "x"));
        View[] vs = {new PremiumVisuals.LessonStepRail(a, 2), new PremiumVisuals.MasteryChart(a, lv), new PremiumVisuals.SessionTimeline(a, blocks), new PremiumVisuals.CycleProgress(a, new boolean[]{true, true, false, false}), new PremiumVisuals.MatchMap(a, new JSONArray())};
        int[] hs = {PremiumVisuals.stepRailHeight(a), PremiumVisuals.masteryHeight(a), PremiumVisuals.sessionHeight(a), PremiumVisuals.cycleHeight(a), PremiumUi.dp(a, 150)};
        int tot = 0; for (int h : hs) tot += h + 20;
        Bitmap all = Bitmap.createBitmap(w, tot, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(all); c.drawColor(0xFF000000); int y = 0;
        for (int i = 0; i < vs.length; i++) { Bitmap b = drawView(vs[i], w, hs[i]); c.drawBitmap(b, 0, y, null); y += hs[i] + 20; }
        save(all, "cv-prem-" + sc);
    }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f) public void pm13() throws Exception { premium("x13"); }
    @Test public void auditPages() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class); show.setAccessible(true);
        // "analyse" is an alias landing on Study (MatchLabScreen);
        // the Analyse tab itself is "analysehome" (MockAnalyse world).
        // Render both, named for what they are, so a render check
        // never again scores Study as the Analyse tab (VIDEO-CHECK
        // 2026-12-21 gap 6 was measured on audit-analyse = Study).
        for (String pg : new String[]{"home", "learn", "analyse", "analysehome", "create", "profile"}) {
            show.invoke(a, pg); ShadowLooper.idleMainLooper();
            View root = a.getWindow().getDecorView();
            root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, W, H);
            Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            root.draw(new Canvas(b));
            save(b, "audit-" + pg);
        }
    }

    @Test public void pm10() throws Exception { premium("x10"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f) public void pm20() throws Exception { premium("x20"); }

    @Test public void cv10() throws Exception { run("x10"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f) public void cv13() throws Exception { run("x13"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f) public void cv20() throws Exception { run("x20"); }
}
