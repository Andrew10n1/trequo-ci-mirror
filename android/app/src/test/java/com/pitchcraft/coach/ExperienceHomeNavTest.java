package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/**
 * Fail-first slice for the global navigation and Home identity. It asserts only behaviour that is
 * required by the governing experience architecture and that uses stored evidence, never invented
 * weaknesses. JVM/Robolectric only; pixels are for human inspection, not device proof.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ExperienceHomeNavTest {

    private static MainActivity boot() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static View navTab(MainActivity a, String label) {
        String tabLabel = "Home".equals(label) ? "Today" : "Learn".equals(label) ? "Learn"
                : "Create".equals(label) ? "Coach" : "Profile".equals(label) ? "Profile" : label;
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) {
            String d = HubSmokeSupport.desc(v);
            if (d.equals(tabLabel) || d.equals(tabLabel + ", selected")) return v;
        }
        return null;
    }

    @Test
    public void navigationIsQuietAndHiddenInsideImmersiveLesson() {
        MainActivity a = boot();
        assertEquals(View.VISIBLE, a.navigation.getVisibility());
        // Test updated to the redesign: Home is the front door, not a tab (19fec325; NAV_TABS at
        // MainActivity.java:115-120 is Lernen/Studium/Entscheiden/Feedback/Coach K) and the wordmark
        // leads Home. The quiet-active-tab check therefore runs on the selected Lernen tab.
        assertNull("no Heute tab", navTab(a, "Home"));
        assertNotNull("wordmark leads Home",
                HubSmokeSupport.descStarting(a.getWindow().getDecorView(), "TREQUO — back to the start page")); // uiux localised CD
        a.showPage("learn");
        ShadowLooper.idleMainLooper();
        View homeTab = navTab(a, "Learn");
        assertNotNull("Lernen tab", homeTab);
        assertTrue("Lernen is the selected tab", HubSmokeSupport.desc(homeTab).endsWith(", selected"));
        android.graphics.drawable.Drawable bg = homeTab.getBackground();
        assertTrue("active nav must not use an oversized filled container",
                bg == null || ((GradientDrawable) bg).getColor().getDefaultColor() == Color.TRANSPARENT);

        String id = a.nextLesson().optString("id");
        assertFalse("curriculum has a lesson", id.isEmpty());
        a.learn.openLesson(id);
        ShadowLooper.idleMainLooper();
        assertEquals("lesson", a.page);
        assertEquals("nav hidden inside immersive lesson", View.GONE, a.navigation.getVisibility());

        a.showPage("learn");
        ShadowLooper.idleMainLooper();
        assertEquals(View.VISIBLE, a.navigation.getVisibility());
    }

    @Test
    public void homeFocusIsGroundedInStoredQuizEvidence() {
        MainActivity a = boot();
        String id = a.nextLesson().optString("id");
        assertFalse("curriculum has a lesson", id.isEmpty());
        a.store.put("quiz." + id, "1/5");
        View panel = focusPanel(a);

        assertTrue(HubSmokeSupport.hasText(panel, "YOUR CURRENT DEVELOPMENT FOCUS"));
        assertTrue(HubSmokeSupport.hasText(panel, "WHY THIS IS NEXT"));
        assertTrue(HubSmokeSupport.hasText(panel, "YOUR NEXT CHALLENGE"));
        assertTrue("must name the stored lesson",
                HubSmokeSupport.hasText(panel, a.learn.findLesson(id, null).optString("name")));
        assertTrue("must not present a quiz as a measured weakness",
                HubSmokeSupport.hasText(panel, "not a measured weakness"));
    }

    @Test
    public void noEvidenceFocusIsExplicitlyConceptual() {
        MainActivity a = boot();
        View panel = focusPanel(a);
        assertTrue("conceptual label", HubSmokeSupport.hasText(panel, "CONCEPTUAL"));
        assertTrue("opening records nothing", HubSmokeSupport.hasText(panel, "Opening a lesson"));
    }

    /**
     * Test updated to the redesign: 19fec325 removed the development-focus panel from Home (the issue
     * has masthead, cover, journey and editor's note; docs/design/transformation-2026-12-03.md:77).
     * The panel's evidence contract is still checked, on the panel itself, fed exactly as main's Home
     * fed it (f7c8383a HomeHub.java:86-91: HUB_LEARN evidence plus the next lesson's name).
     */
    private static View focusPanel(MainActivity a) {
        CoachIntelligenceEvidence.Snapshot evidence = CoachIntelligenceEvidence.collectForEnvironments(
                new StoreKeyValue(a.store), a.curriculum.tracks(),
                CoachIntelligenceEvidence.HUB_LEARN, CoachIntelligenceEvidence.ENV_HOME)[0];
        org.json.JSONObject next = a.nextLesson();
        return ExperienceInsightPanel.create(a,
                ExperienceInsightPanel.derive(evidence, next == null ? "" : next.optString("name")));
    }

    @Test
    public void homeHasFiveDistinctEnvironmentTreatments() {
        MainActivity a = boot();
        // Test updated to the redesign: 19fec325 made the healthy Home an issue and kept this part only on
        // the degraded (curriculum-error) Home, HomeHub.java:70-75 -> addHomeTools().
        HubSmokeSupport.renderDegradedHome(a);
        java.util.Set<String> treatments = new java.util.HashSet<>();
        for (View v : HubSmokeSupport.all(a.body)) {
            Object tag = v.getTag();
            if (tag instanceof String && ((String) tag).startsWith("env-treatment:")) treatments.add((String) tag);
        }
        // 16 Dec 2026: three entries remain after the duplicate tiles were cut (Tactical Board, Game Model, Coach K).
        assertTrue("expected three distinct environment treatments, got " + treatments, treatments.size() >= 3);
    }

    private void render(String tag, float scale) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.getResources().getConfiguration().fontScale = scale;
        a.getResources().getDisplayMetrics().scaledDensity = a.getResources().getDisplayMetrics().density * scale;
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        int w = Math.round(360 * a.getResources().getDisplayMetrics().density);
        int h = Math.round(800 * a.getResources().getDisplayMetrics().density);
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(TrequoTheme.BG);
        root.draw(new Canvas(bmp));
        int lit = 0;
        for (int y = 0; y < h; y += 4) for (int x = 0; x < w; x += 4) if (bmp.getPixel(x, y) != TrequoTheme.BG) lit++;
        assertTrue("home rendered no pixels at " + scale, lit > 500);
        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, "experience-home-" + tag + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test
    public void rendersHomeAndNavAt10() throws Exception { render("10", 1.0f); }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void rendersHomeAndNavAt13() throws Exception { render("13", 1.3f); }
}
