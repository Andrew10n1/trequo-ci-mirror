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
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Render helper for the Tactical Board (pixels for human inspection; no assertions). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BoardShotsTest {
    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { ScrollView s = scroll(g.getChildAt(i)); if (s != null) return s; } }
        return null;
    }

    private void shoot(String name, boolean end) throws Exception { shoot(name, end, false, false); }

    private void shoot(String name, boolean end, boolean populate, boolean expand) throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        a.showPage("board"); // F-05: redirects to boardpro, the one board
        ShadowLooper.idleMainLooper();
        if (populate) {
            HubSmokeSupport.tap(HubSmokeSupport.nonNull("load", HubSmokeSupport.textButton(a.body, "Scenario template")));
            java.util.Iterator<String> names = a.curriculum.boardTemplates().keys();
            HubSmokeSupport.tapSheet(names.next());
            ShadowLooper.idleMainLooper();
            if (HubSmokeSupport.latestSheet() != null) {
                try { HubSmokeSupport.tapSheet("Import"); }
                catch (AssertionError e) { HubSmokeSupport.tapSheet("Replace"); }
                ShadowLooper.idleMainLooper();
            }
            boolean twoPhases = false;
            for (View v : HubSmokeSupport.all(a.body)) if (v instanceof android.widget.TextView
                    && ((android.widget.TextView) v).getText().toString().startsWith("Phase 1 of 2")) twoPhases = true;
            org.junit.Assert.assertTrue("template loaded with 2 phases and the label refreshed", twoPhases);
            ShadowLooper.idleMainLooper();
        }
        if (expand) {
            for (View v : HubSmokeSupport.all(a.body)) if (v instanceof android.widget.TextView
                    && "+".equals(((android.widget.TextView) v).getText().toString()) && v.getParent() instanceof View) ((View) v.getParent()).performClick();
            ShadowLooper.idleMainLooper();
        }
        render(a, name, end, false);
    }

    private void render(MainActivity a, String name, boolean end, boolean stripEnd) throws Exception {
        View root = a.getWindow().getDecorView();
        int w = a.getResources().getDisplayMetrics().widthPixels, h = (int) (w * 2.1f);
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        if (stripEnd) {
            for (View v : HubSmokeSupport.all(root)) if (v instanceof android.widget.HorizontalScrollView)
                { ((android.widget.HorizontalScrollView) v).scrollTo(100000, 0); }
            for (int ww : new int[] {w - 2, w}) {
                root.measure(View.MeasureSpec.makeMeasureSpec(ww, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, ww, h);
            }
        }
        ScrollView sv = scroll(root);
        if (end) sv.scrollTo(0, Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight()));
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    @Test public void normal() throws Exception { shoot("bd-1x", false); shoot("bd-1x-end", true); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    public void large() throws Exception { shoot("bd-2x", false); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi")
    public void narrow() throws Exception { shoot("bd-320", false); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void narrowLarge() throws Exception { shoot("bd-320xl", false); }

    @Test public void populatedAndExpanded() throws Exception {
        shoot("bd-pop-1x", false, true, false);
        shoot("bd-exp-1x-end", true, true, true);
    }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void populatedAndExpandedNarrowLarge() throws Exception {
        shoot("bd-pop-320xl", false, true, false);
        shoot("bd-exp-320xl-end", true, true, true);
    }

    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void stripScrollEnd() throws Exception {
        MainActivity a = HubSmokeSupport.boot();
        HubSmokeSupport.tapNav(a, "Create");
        HubSmokeSupport.tap(HubSmokeSupport.nonNull("board hero", HubSmokeSupport.descStarting(a.body, "Tactical board.")));
        ShadowLooper.idleMainLooper();
        render(a, "bd-strip-end-320xl", false, true);
    }
}
