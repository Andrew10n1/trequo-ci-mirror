package com.pitchcraft.coach;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import androidx.test.core.app.ApplicationProvider;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Render helper: concept diagram scenes alone, for human inspection (JVM, no assertions). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DiagramShotsTest {
    private void shoot(String tag) throws Exception {
        shoot(tag, new String[][]{{"l8-1", "0"}, {"l8-2", "2"}, {"l8-2", "0"}, {"l5-2", "1"}, {"l5-3", "1"}, {"l8-3", "0"}, {"l8-3", "1"}, {"l8-3", "2"}, {"l8-1", "1"}, {"l8-2", "3"}, {"l4-61", "2"}, {"l4-72", "1"}, {"l4-60", "1"}, {"a-12", "0"}, {"a-12", "1"}, {"a-12", "2"}, {"p-24", "1"}, {"f-08", "0"}, {"f-08", "2"}}, 0.95f);
    }

    /** Hand-authored pitch animations (content/scene-pitch.json): start, middle and end frame of each. */
    @Test public void pitchFrames() throws Exception {
        String[][] pick = {{"f-13", "0"}, {"f-13", "1"}, {"f-13", "2"}, {"f-14", "0"}, {"f-14", "1"}, {"f-14", "2"}, {"f-15", "0"}, {"f-15", "1"}, {"f-15", "2"}, {"b-01", "0"}, {"b-01", "1"}, {"b-01", "2"}, {"b-02", "0"}, {"b-02", "1"}, {"b-02", "2"}, {"b-03", "0"}, {"b-03", "1"}, {"b-03", "2"}, {"b-04", "0"}, {"b-04", "1"}, {"b-04", "2"}, {"b-05", "0"}, {"b-05", "1"}, {"b-05", "2"}, {"b-06", "0"}, {"b-06", "1"}, {"b-06", "2"}, {"b-07", "0"}, {"b-07", "1"}, {"b-07", "2"}, {"b-08", "0"}, {"b-08", "1"}, {"b-08", "2"}, {"b-09", "0"}, {"b-09", "1"}, {"b-09", "2"}, {"b-10", "0"}, {"b-10", "1"}, {"b-10", "2"}, {"p-52", "0"}, {"p-52", "1"}, {"p-52", "2"}, {"p-53", "1"}, {"p-54", "0"}, {"p-55", "0"}, {"p-57", "0"}, {"p-57", "2"}, {"p-59", "1"}, {"p-60", "0"}, {"p-61", "0"}, {"p-62", "0"}, {"p-64", "0"}, {"p-65", "1"}, {"f-16", "1"}, {"f-17", "0"}, {"f-17", "1"}, {"f-19", "0"}, {"p-87", "0"}, {"p-89", "1"}, {"p-91", "1"}};
        for (float p : new float[]{0f, 0.5f, 1f}) shoot("pitch" + (int) (p * 100), pick, p);
    }

    /** Every "find it on the pitch" exercise, answered: the question frame with the target rings and one wrong tap. */
    @Test public void spotAnswers() throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject lessons;
        try (InputStream in = c.getAssets().open("curriculum.json"); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            lessons = new JSONObject(out.toString("UTF-8")).getJSONObject("lessons");
        }
        int W = c.getResources().getDisplayMetrics().widthPixels - 48, H = W * 3 / 5;
        for (java.util.Iterator<String> it = lessons.keys(); it.hasNext(); ) {
            String id = it.next();
            org.json.JSONArray scenes = lessons.getJSONObject(id).getJSONArray("scenes");
            for (int i = 0; i < scenes.length(); i++) {
                if (!scenes.getJSONObject(i).has("spot")) continue;
                AnimatedSceneView v = new AnimatedSceneView(c);
                v.setScene(scenes.getJSONObject(i));
                v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
                v.layout(0, 0, W, H);
                v.startSpot(null);
                v.answerSpotTap(W * .08f, H * .9f);
                v.revealSpot();
                Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
                v.draw(new Canvas(bm));
                v.onDetachedFromWindow();
                File dir = new File("build/shots"); dir.mkdirs();
                try (FileOutputStream o = new FileOutputStream(new File(dir, "spot-" + id + "-" + i + ".png"))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
            }
        }
    }

    private void shoot(String tag, String[][] pick, float progress) throws Exception {
        Context c = ApplicationProvider.getApplicationContext();
        JSONObject lessons;
        try (InputStream in = c.getAssets().open("curriculum.json"); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            lessons = new JSONObject(out.toString("UTF-8")).getJSONObject("lessons");
        }
        int W = c.getResources().getDisplayMetrics().widthPixels - 48, H = W * 3 / 5;
        for (String[] p : pick) {
            AnimatedSceneView v = new AnimatedSceneView(c);
            v.setScene(lessons.getJSONObject(p[0]).getJSONArray("scenes").getJSONObject(Integer.parseInt(p[1])));
            v.setProgress(progress);
            v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, W, H);
            Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            v.draw(new Canvas(bm));
            v.onDetachedFromWindow();
            File dir = new File("build/shots"); dir.mkdirs();
            try (FileOutputStream o = new FileOutputStream(new File(dir, "dg-" + tag + "-" + p[0] + "-" + p[1] + ".png"))) { bm.compress(Bitmap.CompressFormat.PNG, 100, o); }
        }
    }

    @Test public void normal() throws Exception { shoot("1x"); }
    @Test @Config(sdk = 34, qualifiers = "w320dp-h640dp-xxhdpi", fontScale = 2.0f)
    public void narrowXl() throws Exception { shoot("320xl"); }
}
