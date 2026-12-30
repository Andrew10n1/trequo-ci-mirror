package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Fail-first wiring check: Coach K intelligence must live inside the Analyse and Profile environments. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DashboardCoachIntelligenceWiringTest {
    private static CoachIntelligenceView find(View v) {
        if (v instanceof CoachIntelligenceView) return (CoachIntelligenceView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                CoachIntelligenceView found = find(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void text(View v, List<String> out) {
        if (v instanceof TextView) out.add(((TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) text(g.getChildAt(i), out);
        }
    }

    private static MainActivity boot(String page, boolean seeded) throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().resume().get();
        ActivityLoadHelper.awaitCurriculum(a);
        if (seeded) {
            a.store.put("match.events", "[{\"team\":\"us\",\"type\":\"Goal\",\"zone\":\"Attacking third\",\"minute\":78}]");
            a.store.put("quiz.l1-1", "4/5");
            a.store.put("mastery.l1-1", "2");
        }
        Method show = MainActivity.class.getDeclaredMethod("showPage", String.class);
        show.setAccessible(true);
        show.invoke(a, page);
        ShadowLooper.idleMainLooper();
        return a;
    }

    private static void environmentIdentity(String page, String label, String caption) throws Exception {
        MainActivity a = boot(page, true);
        CoachIntelligenceView view = find(a.getWindow().getDecorView());
        assertNotNull(page + " must host the intelligence view", view);
        assertEquals(page, view.environment());
        List<String> words = new ArrayList<>();
        text(view, words);
        String joined = words.toString();
        String description = String.valueOf(view.getContentDescription());
        // Visual-first design: the global label and the short environment label are separate,
        // and the caption lives in the accessibility description instead of the visible band.
        assertTrue(page + " global identity", joined.contains("TREQUO EVIDENCE"));
        assertTrue(page + " identity", joined.contains(label));
        assertTrue(page + " caption", description.contains(caption));
        assertTrue(page + " must explain why", joined.contains("Why:"));
        assertTrue(page + " must connect out", description.contains("Connected:"));
        assertFalse("no chat composer in the hub", joined.contains("Prepare context"));
        assertTrue("headline stays compact", view.headline().length() <= 28);
        assertTrue("bounded context for the owner's handoff", view.context().length() > 0
                && view.context().length() <= CoachIntelligenceEvidence.MAX_CONTEXT_CHARS);
    }

    @Test public void profileCarriesItsOwnIntelligenceIdentity() throws Exception {
        environmentIdentity("profile", "PROFILE", "Evidence, not a tally.");
    }

    @Test public void embeddedViewsExposeAllSixStates() throws Exception {
        String[][] states = {{"loading", "PREPARING"}, {"empty", "NO EVIDENCE"}, {"success", "READY"},
                {"failure", "UNAVAILABLE"}, {"interruption", "PAUSED"}, {"recovery", "RESUMED"}};
        for (String page : new String[]{"profile"}) {
            CoachIntelligenceView view = find(boot(page, true).getWindow().getDecorView());
            assertNotNull(page, view);
            java.util.Set<String> descriptions = new java.util.HashSet<>();
            java.util.Set<Integer> colours = new java.util.HashSet<>();
            for (String[] state : states) {
                view.setState(state[0]);
                assertEquals(page + " state", state[0], view.currentState());
                List<String> words = new ArrayList<>();
                text(view, words);
                assertTrue(page + " " + state[0] + " label", words.toString().contains(state[1]));
                String description = view.stateDescription();
                assertTrue(page + " " + state[0] + " state", description.startsWith("State ")
                        && description.contains(state[0].toUpperCase()));
                assertTrue(page + " " + state[0] + " label described", description.contains(state[1]));
                descriptions.add(description);
                colours.add(view.stateColor());
            }
            assertEquals(page + " six distinct state descriptions", 6, descriptions.size());
            assertEquals(page + " six distinct state colours", 6, colours.size());
        }
    }

    private static void shoot(String page, String name) throws Exception {
        MainActivity a = boot(page, true);
        View root = a.getWindow().getDecorView();
        int w = 1080, h = 2280;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test public void renderAnalyseAt10() throws Exception { shoot("analyse", "dashboard-intelligence-analyse-1.0"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderAnalyseAt13() throws Exception { shoot("analyse", "dashboard-intelligence-analyse-1.3"); }

    @Test public void renderProfileAt10() throws Exception { shoot("profile", "dashboard-intelligence-profile-1.0"); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void renderProfileAt13() throws Exception { shoot("profile", "dashboard-intelligence-profile-1.3"); }
}
