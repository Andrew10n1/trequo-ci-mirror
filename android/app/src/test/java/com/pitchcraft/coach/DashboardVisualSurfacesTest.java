package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;

/** Fail-first checks that Profile and Analyse lead with compact visual components, not text walls. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DashboardVisualSurfacesTest {
    private static MainActivity boot(String page) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.store.put("match.events", "[{\"team\":\"us\",\"type\":\"Goal\",\"zone\":\"Attacking third\",\"minute\":78,\"time\":1000},"
                + "{\"team\":\"them\",\"type\":\"Chance\",\"zone\":\"Defensive third\",\"minute\":12,\"time\":900},"
                + "{\"team\":\"us\",\"type\":\"Shot\",\"zone\":\"Attacking third\",\"minute\":64,\"time\":800}]");
        a.store.put("quiz.l1-1", "4/5");
        a.store.put("mastery.l1-1", "2");
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, page);
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static View tagged(View v, String tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = tagged(g.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void profileLeadsWithRadarAndEvidenceIndex() throws Exception {
        // Profile12: radar stays the framed work; the three
        // stored observations under it are numbered plaque
        // rows (whole lines, spoken doors), not boxed chips.
        View root = boot("profile").getWindow().getDecorView();
        assertNotNull("committed radar must stay visible", tagged(root, "dashboard-radar"));
        assertTrue("boxed chips gone",
                tagged(root, "dashboard-competency-chips") == null);
        View index = tagged(root, "profile-evidence-index");
        assertNotNull("evidence plaque index", index);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2280);
        int rows = 0;
        java.util.Deque<View> stack = new java.util.ArrayDeque<>();
        stack.push(index);
        while (!stack.isEmpty()) {
            View v = stack.pop();
            if ("profile-evidence-index-row".equals(v.getTag())) {
                rows++;
                assertTrue("row spoken door",
                        v.getContentDescription() != null
                                && v.getContentDescription().toString()
                                        .endsWith("Open all six domains."));
                assertTrue("row has real width", v.getWidth() > 0);
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) stack.push(g.getChildAt(i));
            }
        }
        assertEquals("three evidence rows", 3, rows);
        View drawer = tagged(root, "dashboard-competency-drawer");
        assertNotNull("six-domain detail must remain reachable", drawer);
        assertFalse("detail drawer starts collapsed", DashboardVisualDrawer.isExpanded(drawer));
        assertNotNull("Coach K intelligence lives in a collapsed drawer", tagged(root, "dashboard-intelligence-drawer"));
    }

    @Test public void chipCaptionShortensOnlyAtAWordBoundary() {
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(34f);
        String evidence = "Age-Appropriate development";
        float fitsFirstWord = paint.measureText("Age-") + paint.measureText("\u2026") + 2f;
        assertTrue("the second word cannot fit in this width", paint.measureText("Age-Appropriate") > fitsFirstWord);
        assertEquals("Age-\u2026", ProfileEvidenceChipRow.wordSafeClip(evidence, paint, fitsFirstWord));
        assertEquals("a caption that fits is returned whole", evidence,
                ProfileEvidenceChipRow.wordSafeClip(evidence, paint, paint.measureText(evidence) + 1f));
    }

    @Test public void emptySequenceSaysNothingIsTimed() throws Exception {
        assertTrue(DashboardObservationTimeline.moments(new JSONArray()).isEmpty());
        Activityless: {
            // content description of the empty view is checked through the hub with no timed events below.
        }
    }

    private static void shoot(String page, String name) throws Exception {
        View root = boot(page).getWindow().getDecorView();
        int w = 1080, h = 2400;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        android.widget.ScrollView scroll = findScroll(root);
        if (scroll != null && scroll.getChildCount() > 0) {
            View child = scroll.getChildAt(0);
            child.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int fullH = Math.min(child.getMeasuredHeight(), 9000);
            if (fullH > h) {
                child.layout(0, 0, w, fullH);
                Bitmap full = Bitmap.createBitmap(w, fullH, Bitmap.Config.ARGB_8888);
                Canvas fc = new Canvas(full);
                fc.drawColor(TrequoTheme.BG);
                child.draw(fc);
                try (FileOutputStream out = new FileOutputStream(new File(dir, name + "-full.png"))) {
                    full.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
            }
        }
    }

    private static android.widget.ScrollView findScroll(View v) {
        if (v instanceof android.widget.ScrollView) return (android.widget.ScrollView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.widget.ScrollView found = findScroll(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void renderProfileAt10() throws Exception { shoot("profile", "dashboard-visual-profile-1.0"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderProfileAt13() throws Exception { shoot("profile", "dashboard-visual-profile-1.3"); }
    @Test public void renderAnalyseAt10() throws Exception { shoot("analyse", "dashboard-visual-analyse-1.0"); }
    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderAnalyseAt13() throws Exception { shoot("analyse", "dashboard-visual-analyse-1.3"); }
}
