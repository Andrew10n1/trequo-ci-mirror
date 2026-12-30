package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Rendered-surface guard (redfix 2026-12-27): a scene carrying both a
 * concept diagram and tracked players must render the pitch (players/ball)
 * with the diagram teaching content in the strip below -- never the diagram
 * alone. Before the fix AnimatedSceneView returned after drawDiagram and
 * such scenes never drew their tracked players, so the visual count was
 * data-true but not rendered. Counts below are the bec6d06 curriculum truth
 * (124 combined scenes / 240 edges / 223 unlabelled, recounted from the
 * shipped asset 2026-12-28; build #59 proved every one renders before the
 * stale 114/207 count assertions failed). This test draws every combined
 * scene and asserts pitch, marker and strip pixels are really present.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SceneSurfaceGuardTest {
    private static JSONObject lessons(Context c) throws Exception {
        try (InputStream in = c.getAssets().open("curriculum.json");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) >= 0; ) out.write(buf, 0, n);
            return new JSONObject(out.toString("UTF-8")).getJSONObject("lessons");
        }
    }

    private static boolean tracked(JSONObject scene) {
        JSONObject anim = scene.optJSONObject("anim");
        return anim != null && DiagramStrip.hasTrackedPlayers(anim.optJSONArray("entities"));
    }

    /** {pitchViolet, stripViolet, markerGold} pixel counts. */
    private static int[] surfaces(Context c, JSONObject scene) {
        int w = 640;
        int pitchH = Math.round(w * 0.6f);
        int h = DiagramStrip.stageHeightForScene(c, pitchH, scene);
        AnimatedSceneView v = new AnimatedSceneView(c);
        v.setScene(scene);
        AnimatedSceneView.forcedProgress = 0.5f;
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bm));
        AnimatedSceneView.forcedProgress = -1f;
        v.onDetachedFromWindow();
        int pitch = 0, strip = 0, marker = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int px = bm.getPixel(x, y);
                int r = Color.red(px), g = Color.green(px), b = Color.blue(px);
                // Violet board (owner 2026-12-28, greens killed): pitch
                // SCENE_PITCH_FLAT #201438 in the stage region, diagram
                // strip DIAGRAM_BOARD #22103D below it -- same violet
                // family, so region (not hue) separates the surfaces.
                boolean violetBoard = g < r && b > r + 10 && r >= 16 && r < 80 && b < 120;
                if (violetBoard && y < pitchH) pitch++;
                if (violetBoard && y >= pitchH) strip++;
                // Gold marker/arrow #E3C078 (was lime).
                if (r > 200 && g > 150 && g < 225 && b < 170) marker++;
            }
        }
        bm.recycle();
        return new int[]{pitch, strip, marker};
    }

    @Test public void everyCombinedSceneRendersPitchMarkersAndStrip() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject lessons = lessons(c);
        int combined = 0;
        for (Iterator<String> it = lessons.keys(); it.hasNext(); ) {
            String id = it.next();
            JSONArray scenes = lessons.getJSONObject(id).optJSONArray("scenes");
            for (int i = 0; scenes != null && i < scenes.length(); i++) {
                JSONObject scene = scenes.getJSONObject(i);
                if (scene.optJSONObject("diagram") == null || !tracked(scene)) continue;
                combined++;
                int[] s = surfaces(c, scene);
                String where = id + " scene " + i;
                assertTrue(where + ": pitch surface not rendered (" + s[0] + "px)", s[0] > 20000);
                assertTrue(where + ": diagram strip not rendered (" + s[1] + "px)", s[1] > 8000);
                assertTrue(where + ": tracked markers not rendered (" + s[2] + "px)", s[2] > 40);
            }
        }
        assertEquals("combined pitch+diagram scenes", 124, combined);
    }

    @Test public void diagramOnlyAndPitchOnlySurfacesUnchanged() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject lessons = lessons(c);
        // Diagram-only pool exhausted (2026-12-28): anchored batch two
        // (final) converted the last 22 diagram-only scenes (incl. the
        // previous exemplar f-23 s0), so no diagram-only exemplar
        // exists any more. Stronger pin, not weakened: zero scenes in
        // the whole asset carry a diagram without tracked players
        // (week scenes excluded -- they render the week surface), and
        // f-23 s0 now renders pitch + markers with no strip.
        int diagramOnly = 0;
        for (Iterator<String> it = lessons.keys(); it.hasNext(); ) {
            JSONArray scenes = lessons.getJSONObject(it.next()).optJSONArray("scenes");
            for (int i = 0; scenes != null && i < scenes.length(); i++) {
                JSONObject scene = scenes.getJSONObject(i);
                if (scene.optJSONObject("diagram") != null && !tracked(scene)
                        && scene.optJSONObject("week") == null) diagramOnly++;
            }
        }
        assertEquals("diagram-only scenes anywhere (pool exhausted)", 0, diagramOnly);
        JSONObject converted = lessons.getJSONObject("f-23")
                .getJSONArray("scenes").getJSONObject(0);
        assertTrue(converted.optJSONObject("diagram") == null && tracked(converted));
        int[] d = surfaces(c, converted);
        assertTrue("converted f-23 s0 renders pitch", d[0] > 20000);
        assertTrue("converted f-23 s0 renders markers", d[2] > 40);
        assertEquals("converted f-23 s0 must not render strip", 0, d[1]);
        // Pitch-only scene: pitch + markers, no strip.
        JSONObject pitchOnly = lessons.getJSONObject("l4-106")
                .getJSONArray("scenes").getJSONObject(3);
        assertTrue(pitchOnly.optJSONObject("diagram") == null && tracked(pitchOnly));
        int[] p = surfaces(c, pitchOnly);
        assertTrue("pitch-only scene renders pitch", p[0] > 20000);
        assertTrue("pitch-only scene renders markers", p[2] > 40);
        assertEquals("pitch-only scene must not render strip", 0, p[1]);
    }

    @Test public void diagramTextReachesTalkBackDescription() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject lessons = lessons(c);
        // Every combined scene: node titles and every edge (labelled or
        // not -- 223 of 240 combined-scene edges are unlabelled) reach the
        // description, so topology is never visual-only or dropped.
        int edges = 0, unlabelled = 0;
        for (Iterator<String> it = lessons.keys(); it.hasNext(); ) {
            JSONArray scenes = lessons.getJSONObject(it.next()).optJSONArray("scenes");
            for (int i = 0; scenes != null && i < scenes.length(); i++) {
                JSONObject scene = scenes.getJSONObject(i);
                JSONObject diagram = scene.optJSONObject("diagram");
                if (diagram == null || !tracked(scene)) continue;
                AnimatedSceneView v = new AnimatedSceneView(c);
                v.setScene(scene);
                String desc = String.valueOf(v.getContentDescription());
                JSONArray nodes = diagram.optJSONArray("nodes");
                for (int j = 0; nodes != null && j < nodes.length(); j++) {
                    String title = nodes.getJSONObject(j).optString("title", "");
                    assertTrue("node title in description: " + title,
                            desc.indexOf(title) >= 0);
                }
                JSONArray es = diagram.optJSONArray("edges");
                for (int j = 0; es != null && j < es.length(); j++) {
                    JSONObject e = es.getJSONObject(j);
                    edges++;
                    if (e.optString("label", "").isEmpty()) unlabelled++;
                    JSONObject a = AnimatedSceneView.findNode(nodes, e.optString("from"));
                    JSONObject b = AnimatedSceneView.findNode(nodes, e.optString("to"));
                    String relation = a.optString("title", "") + " to "
                            + b.optString("title", "");
                    assertTrue("edge topology in description: " + relation,
                            desc.indexOf(relation) >= 0);
                }
                v.onDetachedFromWindow();
            }
        }
        assertEquals("combined-scene diagram edges", 240, edges);
        assertEquals("unlabelled combined-scene edges", 223, unlabelled);
    }

    @Test public void unlabelledEdgesStillGrowTheStrip() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject lessons = lessons(c);
        float withEdges = -1, withoutEdges = -1;
        for (Iterator<String> it = lessons.keys(); it.hasNext(); ) {
            JSONArray scenes = lessons.getJSONObject(it.next()).optJSONArray("scenes");
            for (int i = 0; scenes != null && i < scenes.length(); i++) {
                JSONObject scene = scenes.getJSONObject(i);
                JSONObject diagram = scene.optJSONObject("diagram");
                if (diagram == null || !tracked(scene)) continue;
                float h = DiagramStrip.diagramStripHeightPx(c, diagram);
                if (DiagramStrip.hasEdges(diagram)) withEdges = h; else withoutEdges = h;
            }
        }
        assertTrue("relation line height reserved for unlabelled edges",
                withEdges > withoutEdges && withoutEdges > 0);
    }

    @Test public void stripTextFitsCellsAt320dp() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject lessons = lessons(c);
        float dens = c.getResources().getDisplayMetrics().density;
        AnimatedSceneView v = new AnimatedSceneView(c);
        int checked = 0;
        for (Iterator<String> it = lessons.keys(); it.hasNext(); ) {
            String id = it.next();
            JSONArray scenes = lessons.getJSONObject(id).optJSONArray("scenes");
            for (int i = 0; scenes != null && i < scenes.length(); i++) {
                JSONObject scene = scenes.getJSONObject(i);
                JSONObject diagram = scene.optJSONObject("diagram");
                if (diagram == null || !tracked(scene)) continue;
                checked++;
                JSONArray nodes = diagram.optJSONArray("nodes");
                int n = nodes == null ? 0 : nodes.length();
                // Cell width mirrors DiagramStrip.stripCols: diagrams wider
                // than 5 nodes wrap to two rows (l5-5 s1: 12 nodes, 6 cols).
                int cols = DiagramStrip.stripCols(n);
                float textW = (320f / cols - 2f * (n >= 4 ? 7f : 10f)) * dens;
                for (int j = 0; j < n; j++) {
                    JSONObject nd = nodes.getJSONObject(j);
                    assertFits(v, nd.optString("title", ""), 13.5f * dens,
                            10.5f * dens, textW, 3, true, id + " s" + i + " title");
                    assertFits(v, nd.optString("sub", ""), 11f * dens,
                            8f * dens, textW, 3, false, id + " s" + i + " sub");
                }
                String relations = DiagramStrip.relationLine(diagram);
                if (!relations.isEmpty()) {
                    assertFits(v, relations, 10.5f * dens, 8.5f * dens,
                            (320f - 20f) * dens, 3, false, id + " s" + i + " relations");
                }
            }
        }
        assertEquals("combined scenes text-checked at 320dp", 124, checked);
        v.onDetachedFromWindow();
    }

    private static void assertFits(AnimatedSceneView v, String text, float target,
            float min, float maxW, int maxLines, boolean bold, String where) {
        if (text.isEmpty()) return;
        AnimatedSceneView.Fit fit = v.fitLines(text, target, min, maxW, maxLines, bold);
        assertTrue(where + ": too many lines for '" + text + "'",
                fit.lines.size() <= maxLines);
        v.paint.setFakeBoldText(bold);
        v.paint.setTextSize(fit.size);
        for (String line : fit.lines) {
            assertTrue(where + ": line overflows cell: '" + line + "'",
                    v.paint.measureText(line) <= maxW + 1f);
        }
    }
}
