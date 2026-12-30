package com.pitchcraft.coach;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/**
 * Derived movement cues (27 Dec 2026, all570 renderer lane): a scene whose
 * data carries only player/ball paths and a zone — no authored arrow
 * entities — must still render the gold pass arrow, the violet zone wash
 * and the deep-violet board frame. Pixel predicates, not screenshots.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SceneRendererCueTest {
    @Test public void derivedCuesRenderFromPathsAlone() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        JSONObject scene = new JSONObject("{"
                + "\"cap\":\"cue test\","
                + "\"anim\":{\"duration\":5,\"entities\":["
                + "{\"type\":\"zone\",\"rect\":[55,10,30,20]},"
                + "{\"type\":\"player\",\"team\":\"us\",\"num\":\"9\",\"path\":[[20,30],[45,30]]},"
                + "{\"type\":\"player\",\"team\":\"them\",\"num\":\"4\",\"path\":[[70,40],[70,40]]},"
                + "{\"type\":\"ball\",\"path\":[[20,30],[80,20]]}"
                + "]}}");
        int w = 900, h = Math.round(w * 0.6f);
        AnimatedSceneView view = new AnimatedSceneView(context);
        view.setScene(scene);
        AnimatedSceneView.forcedProgress = 1f;
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bmp));
        AnimatedSceneView.forcedProgress = -1f;
        view.onDetachedFromWindow();
        int gold = 0, violetWash = 0, frame = 0, homeToken = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int px = bmp.getPixel(x, y);
                int r = Color.red(px), g = Color.green(px), b = Color.blue(px);
                if (r > 190 && g > 150 && g < 225 && b > 80 && b < 170) gold++;       // #E3C078 pass arrow
                if (b > r + 25 && r > 25 && g < 120 && b > 90) violetWash++;           // violet zone over green
                if (r < 35 && g < 25 && b > 20 && b < 60) frame++;                     // #150A20 board frame
                if (r > 235 && g > 235 && b > 235) homeToken++;                        // home token lavender-white disc
            }
        }
        bmp.recycle();
        assertTrue("gold pass arrow pixels: " + gold, gold > 200);
        assertTrue("violet zone wash pixels: " + violetWash, violetWash > 2000);
        assertTrue("deep-violet frame pixels: " + frame, frame > 200);
        assertTrue("home token pixels: " + homeToken, homeToken > 200);
    }
}
