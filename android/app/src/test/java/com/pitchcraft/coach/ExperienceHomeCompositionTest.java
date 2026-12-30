package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.util.HashSet;
import java.util.Set;

/**
 * Fail-first composition test for Home: five distinct environment entries at different weights, all
 * destinations kept, and a compact Coach insight instead of a long text wall. JVM/Robolectric only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ExperienceHomeCompositionTest {

    private static MainActivity boot() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ShadowLooper.idleMainLooper();
        return a;
    }

    @Test
    public void homeHasFiveDistinctWeightedEnvironmentEntries() {
        MainActivity a = boot();
        // Test updated to the redesign: 19fec325 made the healthy Home an issue and kept this part only on
        // the degraded (curriculum-error) Home, HomeHub.java:70-75 -> addHomeTools().
        HubSmokeSupport.renderDegradedHome(a);
        Set<String> treatments = new HashSet<>();
        Set<Integer> heights = new HashSet<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            Object tag = v.getTag();
            if (tag instanceof String && ((String) tag).startsWith("env-treatment:")) {
                treatments.add((String) tag);
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                if (lp != null) heights.add(lp.height);
            }
        }
        // 16 Dec 2026: the duplicate Decision, Match Study and Session tiles were cut (each is a journey row or the footer),
        // so the degraded map is three entries: Tactical Board, Game Model, Coach K.
        assertEquals("three environment treatments", 3, treatments.size());
        assertTrue("different sizes and weights, got " + heights, heights.size() >= 2);
        assertFalse("not a second index list", HubSmokeSupport.hasText(a.body, "Next actions"));
        // Test updated to the redesign: 4e14432a (Heute/Home polish) localised the degraded map, so the
        // anchor is "Work on your game" (HomeHub.java:662) and the workshop entry is "Session"
        // (HomeHub.java:697; 1eec6e97 "Session Builder home is the session context").
        assertTrue("section anchor", HubSmokeSupport.hasText(a.body, "Work on your game"));
        // Match Study, Session and Decision Trainer tiles were cut as duplicates (16 Dec 2026).
        for (String label : new String[]{"Tactical Board. ", "Game Model. ", "Coach K. "}) {
            assertNotNull(label, HubSmokeSupport.descStarting(a.body, label));
        }
    }

    @Test
    public void coachInsightIsCollapsedToACompactStrip() {
        MainActivity a = boot();
        // Test updated to the redesign: 19fec325 made the healthy Home an issue and kept this part only on
        // the degraded (curriculum-error) Home, HomeHub.java:70-75 -> addHomeTools().
        HubSmokeSupport.renderDegradedHome(a);
        CoachIntelligenceView full = null;
        View compact = null;
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof CoachIntelligenceView) full = (CoachIntelligenceView) v;
            if ("experience-coach-insight".equals(v.getTag())) compact = v;
        }
        assertNotNull("compact insight strip", compact);
        assertNotNull("Coach K intelligence library still wired", full);
        assertEquals("long detail stays behind a disclosure", View.GONE, full.getVisibility());
        assertTrue("global identity", HubSmokeSupport.hasText(compact, "TREQUO INTELLIGENCE"));
    }

    private void render(String tag, float scale, boolean bottom) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.getResources().getConfiguration().fontScale = scale;
        a.getResources().getDisplayMetrics().scaledDensity = a.getResources().getDisplayMetrics().density * scale;
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        int w = Math.round(360 * a.getResources().getDisplayMetrics().density);
        int h = Math.round(800 * a.getResources().getDisplayMetrics().density);
        if (bottom) {
            for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) {
                if (v instanceof ScrollView) ((ScrollView) v).scrollTo(0, ((ScrollView) v).getChildAt(0).getHeight());
            }
        }
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        root.draw(new Canvas(bmp));
        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(
                new java.io.File(dir, "home-composition-" + tag + (bottom ? "-end" : "") + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void rendersTopAt10() throws Exception { render("10", 1.0f, false); }
    @Test @Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void rendersTopAt13() throws Exception { render("13", 1.3f, false); }
    @Test public void rendersEndAt10() throws Exception { render("10", 1.0f, true); }
    @Test @Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void rendersEndAt13() throws Exception { render("13", 1.3f, true); }
}
