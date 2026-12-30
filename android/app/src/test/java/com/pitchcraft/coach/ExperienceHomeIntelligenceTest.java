package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.util.Locale;

/**
 * Fail-first test for wiring the Coach K intelligence library into the live Home screen. Every state
 * below is the component's own complete-state gate, not a claim about a match or a model reply.
 * JVM/Robolectric only; pixels are for human inspection, not device proof.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ExperienceHomeIntelligenceTest {

    private static MainActivity boot() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static CoachIntelligenceView band(MainActivity a) {
        for (View v : HubSmokeSupport.all(a.body)) if (v instanceof CoachIntelligenceView) return (CoachIntelligenceView) v;
        return null;
    }

    @Test
    public void homeCarriesTheIntelligenceBandWithItsHomeIdentity() {
        MainActivity a = boot();
        // Test updated to the redesign: 19fec325 made the healthy Home an issue and kept this part only on
        // the degraded (curriculum-error) Home, HomeHub.java:70-75 -> addHomeTools().
        HubSmokeSupport.renderDegradedHome(a);
        CoachIntelligenceView view = band(a);
        assertNotNull("Home must carry the Coach K intelligence band", view);
        assertEquals(CoachIntelligenceEvidence.ENV_HOME, view.environment());
        String description = String.valueOf(view.getContentDescription());
        // Visual-first design: the evidence-backed headline replaces the fixed "Why this is ..." line,
        // and the Home caption plus every limitation moved into the accessibility description.
        String connectedLine = "Your development, connected across the app.";
        assertTrue(description, description.contains(connectedLine));
        String limitLabel = "Limitations:";
        assertTrue("explicit limit in accessibility text", description.contains(limitLabel));
        String connectionLabel = "Connected:";
        assertTrue("connection in accessibility text", description.contains(connectionLabel));
        assertTrue("global identity", HubSmokeSupport.hasText(view, "TREQUO EVIDENCE"));
        assertTrue("environment identity", HubSmokeSupport.hasText(view, "HOME"));
        assertTrue("explicit limit label in the drawer", HubSmokeSupport.hasText(view, "WHAT IT CANNOT TELL YOU"));
        assertTrue("why stays visible", HubSmokeSupport.hasText(view, "Why:"));
        View compact = HubSmokeSupport.nonNull("compact insight strip",
                findByTag(a.body, ExperienceCoachInsight.TAG));
        assertTrue("compact strip names the environment",
                HubSmokeSupport.hasText(compact, "TREQUO INTELLIGENCE · HOME"));
        assertTrue("compact strip carries its connection",
                HubSmokeSupport.desc(compact).contains("compact summary"));
        assertEquals("long detail stays behind a disclosure", View.GONE, view.getVisibility());
        // Test updated to the redesign: 19fec325 (CoachIntelligenceView.java:116-125) builds an
        // "Ask Coach K about this" link into every band, GONE until an owner calls setOnAskCoach.
        // Home never wires it, so the check is that the link stays hidden and no composer exists.
        View ask = findByTag(view, "coach-intelligence-ask");
        assertTrue("ask link is not wired into Home", ask == null || ask.getVisibility() == View.GONE);
        for (View v : HubSmokeSupport.all(a.body)) {
            if (v instanceof android.widget.EditText) {
                String hint = String.valueOf(((android.widget.EditText) v).getHint()).toLowerCase(java.util.Locale.ROOT);
                assertFalse("no chat composer is wired into Home: " + hint,
                        hint.contains("ask") || hint.contains("coach") || hint.contains("message"));
            }
        }
    }

    private static View findByTag(View root, String tag) {
        for (View v : HubSmokeSupport.all(root)) if (tag.equals(v.getTag())) return v;
        return null;
    }

    @Test
    public void bandCoversAllSixCompleteStates() {
        MainActivity a = boot();
        // Test updated to the redesign: 19fec325 made the healthy Home an issue and kept this part only on
        // the degraded (curriculum-error) Home, HomeHub.java:70-75 -> addHomeTools().
        HubSmokeSupport.renderDegradedHome(a);
        CoachIntelligenceView view = band(a);
        assertNotNull("Home must carry the Coach K intelligence band", view);
        String[][] states = {{"loading", "PREPARING"}, {"empty", "NO EVIDENCE"}, {"success", "READY"},
                {"failure", "UNAVAILABLE"}, {"interruption", "PAUSED"}, {"recovery", "RESUMED"}};
        for (String[] state : states) {
            view.setState(state[0]);
            assertEquals(state[0], view.currentState());
            String description = view.stateDescription();
            assertTrue("state label for " + state[0], description.startsWith("State ")
                    && description.contains(state[0].toUpperCase(Locale.ROOT)));
            assertTrue("visible state label for " + state[0], HubSmokeSupport.hasText(view, state[1]));
            assertTrue("described state label for " + state[0], description.contains(state[1]));
        }
    }

    private void render(String tag, float scale) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ActivityLoadHelper.awaitCurriculum(a);
        a.getResources().getConfiguration().fontScale = scale;
        a.getResources().getDisplayMetrics().scaledDensity = a.getResources().getDisplayMetrics().density * scale;
        a.showPage("home");
        ShadowLooper.idleMainLooper();
        // Test updated to the redesign: 19fec325 made the healthy Home an issue and kept this part only on
        // the degraded (curriculum-error) Home, HomeHub.java:70-75 -> addHomeTools().
        HubSmokeSupport.renderDegradedHome(a);
        CoachIntelligenceView view = band(a);
        assertNotNull(view);
        int w = Math.round(360 * a.getResources().getDisplayMetrics().density);
        int h = Math.round(800 * a.getResources().getDisplayMetrics().density);

        java.io.File dir = new java.io.File("build/shots");
        dir.mkdirs();

        // Shoot the live screen first: laying out a view in place would disturb its parent's layout.
        for (View v : HubSmokeSupport.all(a.getWindow().getDecorView())) {
            if (v instanceof ScrollView) ((ScrollView) v).scrollTo(0, ((ScrollView) v).getChildAt(0).getHeight());
        }
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap screen = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        screen.eraseColor(TrequoTheme.BG);
        root.draw(new Canvas(screen));
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, "home-intelligence-screen-" + tag + ".png"))) {
            screen.compress(Bitmap.CompressFormat.PNG, 100, out);
        }

        // A separate instance keeps the live Home untouched for the standalone pixel check.
        CoachIntelligenceView standalone = new CoachIntelligenceView(a,
                CoachIntelligenceEvidence.collect(new StoreKeyValue(a.store), a.curriculum.tracks(),
                        CoachIntelligenceEvidence.ENV_HOME), CoachIntelligenceEvidence.ENV_HOME);
        Bitmap alone = Bitmap.createBitmap(w, Math.round(700 * a.getResources().getDisplayMetrics().density), Bitmap.Config.ARGB_8888);
        alone.eraseColor(TrequoTheme.BG);
        standalone.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        standalone.layout(0, 0, standalone.getMeasuredWidth(), standalone.getMeasuredHeight());
        standalone.draw(new Canvas(alone));
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(dir, "home-intelligence-band-" + tag + ".png"))) {
            alone.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test
    public void rendersBandAt10() throws Exception { render("10", 1.0f); }

    @Test
    @Config(sdk = 34, qualifiers = "w360dp-h800dp-xxhdpi", fontScale = 1.3f)
    public void rendersBandAt13() throws Exception { render("13", 1.3f); }
}
