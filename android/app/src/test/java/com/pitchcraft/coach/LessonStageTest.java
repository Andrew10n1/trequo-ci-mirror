package com.pitchcraft.coach;

import static org.junit.Assert.*;

import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.json.JSONArray;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** Lesson scene screen: docked icon transport, numbered scene rail, one text column without duplicated content. Behaviour only; layout quality is judged from rendered pixels. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LessonStageTest {
    private static void all(View v, java.util.List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) all(g.getChildAt(i), out); }
    }

    private static View byDescription(View root, String startsWith) {
        java.util.List<View> l = new java.util.ArrayList<>(); all(root, l);
        for (View v : l) if (v.getContentDescription() != null && v.getContentDescription().toString().startsWith(startsWith)) return v;
        throw new AssertionError("no view described " + startsWith);
    }

    private static MainActivity openLesson(String id, float scale) {
        MainActivity a = HubSmokeSupport.boot();
        Settings.Global.putFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, scale);
        a.learn.openLesson(id);
        ShadowLooper.idleMainLooper();
        return a;
    }

    @Test public void transportIsDockedIconsWithSpokenLabels() {
        MainActivity a = openLesson("l4-27", 1f);
        for (String d : new String[] {"Go to the first frame", "Replay the scene", "Go to the last frame", "Playback speed", "Position in the scene"}) assertNotNull(byDescription(a.body, d));
        java.util.List<View> l = new java.util.ArrayList<>(); all(a.body, l);
        for (View v : l) if (v instanceof android.widget.Button && ((android.widget.Button) v).getText().toString().startsWith("Replay")) fail("no text button stack under the scene");
    }

    @Test public void startEndAndSpeedWork() {
        MainActivity a = openLesson("l4-27", 1f);
        AnimatedSceneView scene = null;
        java.util.List<View> l = new java.util.ArrayList<>(); all(a.body, l);
        for (View v : l) if (v instanceof AnimatedSceneView) scene = (AnimatedSceneView) v;
        assertNotNull(scene);
        byDescription(a.body, "Go to the last frame").performClick();
        assertEquals(1f, scene.getProgress(), 0.01f);
        byDescription(a.body, "Go to the first frame").performClick();
        assertEquals(0f, scene.getProgress(), 0.01f);
        byDescription(a.body, "Playback speed").performClick();
        assertEquals(2f, scene.getSpeed(), 0.01f);
    }

    // Removed 16 Dec 2026: the system reduced-motion setting is ignored (owner decision); see ReducedMotionIgnoredTest.

    @Test public void railHasOneNumeralPerSceneAndOpensThatScene() throws Exception {
        MainActivity a = openLesson("l1-2", 1f);
        int count = new CurriculumRepository(androidx.test.core.app.ApplicationProvider.getApplicationContext()).lesson("l1-2").getJSONArray("scenes").length();
        java.util.List<View> l = new java.util.ArrayList<>(); all(a.body, l);
        int n = 0;
        for (View v : l) if (v.getTag() != null && v.getTag().toString().startsWith("scene-rail-")) n++;
        assertEquals(count, n);
        for (View v : l) if ("scene-rail-3".equals(v.getTag())) v.performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(2, a.sceneIndex);
    }

    @Test public void railRowsAreEvenAndWrapAtLargeText() {
        assertEquals(4, SceneRail.perRow(8));
        assertEquals(5, SceneRail.perRow(5));
        assertEquals(1, SceneRail.perRow(1));
        assertEquals(4, SceneRail.perRow(4));
    }

    @Test public void noTextRepeatsOnTheSceneScreen() throws Exception {
        for (String id : new String[] {"l1-2", "l4-27", "l7-7", "l3-2"}) {
            MainActivity a = openLesson(id, 1f);
            java.util.List<View> l = new java.util.ArrayList<>(); all(a.body, l);
            java.util.Set<String> seen = new java.util.HashSet<>();
            int duplicates = 0;
            for (View v : l) {
                if (!(v instanceof TextView) || v.getVisibility() != View.VISIBLE) continue;
                String t = ((TextView) v).getText().toString().trim();
                if (t.length() < 40) continue;
                if (!seen.add(t)) duplicates++;
            }
            // The scene caption no longer repeats the problem line: the
            // bridge caption yields to the situation beat / guided example,
            // which already show situationScene.cap once. Zero repeats.
            assertEquals(id + " repeats " + duplicates + " long texts", 0, duplicates);
        }
    }

    @Test public void everyExpanderOpensAndRevealsItsFullText() throws Exception {
        for (String id : new String[] {"l1-2", "l7-7", "l4-27"}) {
            MainActivity a = openLesson(id, 1f);
            java.util.List<View> l = new java.util.ArrayList<>(); all(a.body, l);
            int opened = 0;
            for (View v : l) {
                if (v.getContentDescription() == null || !v.getContentDescription().toString().endsWith("Tap to expand.")) continue;
                if (v.getContentDescription().toString().contains("Expanded.")) { opened++; continue; }
                TextView details = null;
                View goneBox = null;
                // Drawer grammar: the described control may be the drawer box
                // itself (body is its direct child) or a head row inside the
                // box (body is its sibling). Search the control first, then
                // its parent; searching the parent first picks a wrong GONE
                // sibling section that the click never reveals.
                View[] roots = {v, v.getParent() instanceof View ? (View) v.getParent() : v};
                for (View box : roots) {
                    for (View c : (java.util.List<View>) all2(box)) {
                        if (c.getParent() == box && c.getVisibility() == View.GONE && c instanceof android.view.ViewGroup) {
                            for (View inner : (java.util.List<View>) all2(c)) {
                                if (inner instanceof TextView && ((TextView) inner).getText().length() > 20) {
                                    details = (TextView) inner; goneBox = c; break;
                                }
                            }
                        }
                        if (details != null) break;
                    }
                    if (details == null) {
                        for (View c : (java.util.List<View>) all2(box)) if (c.getParent() == box && c instanceof TextView && c.getVisibility() == View.GONE && ((TextView) c).getText().length() > 20) { details = (TextView) c; goneBox = c; break; }
                    }
                    if (details != null) break;
                }
                assertNotNull(id, details);
                String text = details.getText().toString();
                assertFalse(text.trim().isEmpty());
                v.performClick();
                assertEquals(id + " expander " + v.getContentDescription(), View.VISIBLE, goneBox.getVisibility());
                assertTrue(v.getContentDescription().toString().endsWith("Tap to collapse."));
                assertEquals("full text kept, not truncated", text, details.getText().toString());
                assertEquals("no line cap", Integer.MAX_VALUE, details.getMaxLines());
                opened++;
            }
            assertTrue(id + " has expander rows", opened >= 2);
        }
    }

    private static java.util.List<View> all2(View v) { java.util.List<View> o = new java.util.ArrayList<>(); all(v, o); return o; }

    @Test public void sourceNotesShowCitationsWithoutTheInternalClaimTypeLabels() throws Exception {
        for (String id : new String[] {"l1-2", "l7-7", "l4-27"}) {
            MainActivity a = openLesson(id, 1f);
            java.util.List<View> l = new java.util.ArrayList<>(); all(a.body, l);
            StringBuilder text = new StringBuilder();
            for (View v : l) if (v instanceof TextView) text.append(((TextView) v).getText()).append('\n');
            String lower = text.toString().toLowerCase(java.util.Locale.ROOT);
            for (String banned : new String[] {"established-concept", "practitioner-recommendation", "authored-synthesis", "pitchcraft-synthesis"}) assertFalse(id + " shows " + banned, lower.contains(banned));
            JSONArray refs = new CurriculumRepository(androidx.test.core.app.ApplicationProvider.getApplicationContext()).lesson(id).optJSONArray("sourceReferences");
            assertNotNull(refs);
            String first = refs.getJSONObject(0).optString("citation");
            assertTrue("citation kept in the opened source notes", lower.contains(first.toLowerCase(java.util.Locale.ROOT)));
            assertTrue("note kept", lower.contains(refs.getJSONObject(0).optString("note").toLowerCase(java.util.Locale.ROOT)));
        }
    }
}
