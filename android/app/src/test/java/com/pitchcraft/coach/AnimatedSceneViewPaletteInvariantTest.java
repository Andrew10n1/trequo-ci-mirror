package com.pitchcraft.coach;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Pixel-level guard that the pitch, ball and tactical player colours do not follow the accent. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AnimatedSceneViewPaletteInvariantTest {
    private static final int WIDTH = 720;
    private static final int HEIGHT = 432;

    private static final class MemoryStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();
        @Override public String get(String key, String fallback) {
            return values.containsKey(key) ? values.get(key) : fallback;
        }
        @Override public void put(String key, String value) {
            values.put(key, value);
        }
    }

    private static JSONObject readTestEightScene(Context context) throws Exception {
        try (InputStream input = context.getAssets().open("curriculum.json");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            JSONObject root = new JSONObject(output.toString("UTF-8"));
            return root.getJSONObject("lessons").getJSONObject("l4-49")
                    .getJSONArray("scenes").getJSONObject(3);
        }
    }

    private static Bitmap render(JSONObject scene, Context context) {
        AnimatedSceneView view = new AnimatedSceneView(context);
        view.setScene(scene);
        view.measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, WIDTH, HEIGHT);
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        view.onDetachedFromWindow();
        return bitmap;
    }

    @Test public void tacticalPitchPixelsStayIdenticalAcrossAllSixAccents() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        JSONObject scene = readTestEightScene(context);
        assertNotNull("l4-49 test 8 scene must exist in the generated curriculum", scene);
        MemoryStore store = new MemoryStore();
        float previousProgress = AnimatedSceneView.forcedProgress;
        Bitmap baseline = null;
        try {
            AnimatedSceneView.forcedProgress = 0.30f;
            for (AccentPalette palette : AccentPalette.ALL) {
                TrequoTheme.setAccent(store, palette.id);
                Bitmap actual = render(scene, context);
                if (baseline == null) {
                    baseline = actual;
                } else {
                    assertTrue("Tactical scene pixels changed under " + palette.name,
                            baseline.sameAs(actual));
                    actual.recycle();
                }
            }
        } finally {
            AnimatedSceneView.forcedProgress = previousProgress;
            TrequoTheme.resetAccent(store);
            if (baseline != null) baseline.recycle();
        }
    }
}
