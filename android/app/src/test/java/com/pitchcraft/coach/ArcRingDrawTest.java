package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Arc (half circle, left or right) and ring entities are drawn; the shape comes from js/pitch.js and DrillDiagramView. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ArcRingDrawTest {
    private static final int W = 720, H = 432;

    private static JSONObject root(Context c) throws Exception {
        try (InputStream in = c.getAssets().open("curriculum.json"); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            return new JSONObject(out.toString("UTF-8"));
        }
    }

    private static Bitmap render(JSONObject scene, Context c) {
        AnimatedSceneView v = new AnimatedSceneView(c);
        v.setScene(scene);
        v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, W, H);
        Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bm));
        v.onDetachedFromWindow();
        return bm;
    }

    private static int diff(Bitmap a, Bitmap b) {
        int n = 0;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (a.getPixel(x, y) != b.getPixel(x, y)) n++;
        return n;
    }

    private static JSONObject without(JSONObject scene, String type) throws Exception {
        JSONObject copy = new JSONObject(scene.toString());
        JSONArray ents = copy.getJSONObject("anim").getJSONArray("entities");
        JSONArray kept = new JSONArray();
        for (int i = 0; i < ents.length(); i++) if (!type.equals(ents.getJSONObject(i).optString("type"))) kept.put(ents.getJSONObject(i));
        copy.getJSONObject("anim").put("entities", kept);
        return copy;
    }

    private static void save(Bitmap bm, String name) throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void arcIsDrawnAndSideFollowsDirection() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject scene = root(c).getJSONObject("lessons").getJSONObject("l4-16").getJSONArray("scenes").getJSONObject(1);
        Bitmap with = render(scene, c);
        Bitmap none = render(without(scene, "arc"), c);
        assertTrue("arc adds visible pixels", diff(with, none) > 300);
        JSONObject flipped = new JSONObject(scene.toString());
        JSONArray ents = flipped.getJSONObject("anim").getJSONArray("entities");
        for (int i = 0; i < ents.length(); i++) if ("arc".equals(ents.getJSONObject(i).optString("type"))) ents.getJSONObject(i).getJSONArray("arc").put(3, "right");
        assertNotEquals("left and right arcs differ", 0, diff(with, render(flipped, c)));
        save(with, "arc-l4-16-1.png");
    }

    @Test public void ringIsDrawn() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject lessons = root(c).getJSONObject("lessons");
        int checked = 0;
        for (java.util.Iterator<String> it = lessons.keys(); it.hasNext() && checked < 9; ) {
            String id = it.next();
            JSONArray scenes = lessons.getJSONObject(id).getJSONArray("scenes");
            for (int i = 0; i < scenes.length(); i++) {
                JSONObject s = scenes.getJSONObject(i);
                JSONObject anim = s.optJSONObject("anim");
                if (anim == null) continue;
                boolean hasRing = false;
                for (int k = 0; k < anim.getJSONArray("entities").length(); k++) if ("ring".equals(anim.getJSONArray("entities").getJSONObject(k).optString("type"))) hasRing = true;
                if (!hasRing) continue;
                assertTrue(id + " scene " + i, diff(render(s, c), render(without(s, "ring"), c)) > 100);
                if (checked == 0) save(render(s, c), "ring-" + id + "-" + i + ".png");
                checked++;
            }
        }
        assertTrue("the ring renderer is exercised across the scene budget", checked >= 9);
    }

    @Test public void malformedSpecsDoNotCrash() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject scene = new JSONObject("{\"cap\":\"c\",\"anim\":{\"entities\":[{\"type\":\"arc\",\"arc\":[1]},{\"type\":\"ring\",\"ring\":[1,2,-3]},{\"type\":\"arc\"}]}}");
        render(scene, c);
    }

    private static Bitmap renderEditorial(JSONObject scene, Context c) {
        EditorialSceneDiagram v = new EditorialSceneDiagram(c);
        v.setScene(scene);
        v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bm));
        return bm;
    }

    /** Inline scene: the removed l4-29 scene was the only shipped "cw" arc. The control arc proves the check can fail. */
    @Test public void unknownDirectionIsNotDrawn() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        // Authored zoom keeps the frame fixed: the arc centre would otherwise widen the auto-framed view and shift the player.
        JSONObject scene = new JSONObject("{\"cap\":\"arc direction test\",\"anim\":{\"duration\":4,\"zoom\":{\"x\":0,\"y\":0,\"w\":100,\"h\":60},\"entities\":["
                + "{\"id\":\"a1\",\"type\":\"arc\",\"arc\":[50,25,10,\"cw\"]},"
                + "{\"id\":\"p1\",\"type\":\"player\",\"num\":9,\"team\":\"us\",\"path\":[[30,30],[30,30]]}]}}");
        assertEquals("cw", scene.getJSONObject("anim").getJSONArray("entities").getJSONObject(0).getJSONArray("arc").getString(3));
        assertEquals(0, diff(render(scene, c), render(without(scene, "arc"), c)));
        assertEquals(0, diff(renderEditorial(scene, c), renderEditorial(without(scene, "arc"), c)));
        JSONObject control = new JSONObject(scene.toString());
        control.getJSONObject("anim").getJSONArray("entities").getJSONObject(0).getJSONArray("arc").put(3, "left");
        assertTrue("a left arc is drawn, so the cw check is not vacuous", diff(render(control, c), render(without(control, "arc"), c)) > 0);
    }
}
