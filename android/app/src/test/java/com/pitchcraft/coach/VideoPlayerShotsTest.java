package com.pitchcraft.coach;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Render check of the video screen with a saved stroke and two marks. Pixels are for human inspection; no clip plays. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class VideoPlayerShotsTest {
    private static void shot(String name, Uri uri) throws Exception {
        if (uri != null) {
            String id = VideoPlayerActivity.clipIdFor(uri);
            PitchCraftStore s = new PitchCraftStore(androidx.test.core.app.ApplicationProvider.getApplicationContext());
            s.put(VideoAnalysisModel.marksKey(id), VideoAnalysisModel.addMark(VideoAnalysisModel.addMark(new org.json.JSONArray(), 12000, "Press trigger"), 83500, "").toString());
            org.json.JSONArray d = VideoAnalysisModel.addStroke(new org.json.JSONArray(), 0, new float[] {0.2f, 0.7f, 0.5f, 0.4f, 0.8f, 0.5f}, TrequoTheme.accent());
            d = VideoAnalysisModel.addStroke(d, 0, new float[] {0.15f, 0.3f, 0.4f, 0.2f}, 0xFFFFFFFF, VideoAnalysisModel.KIND_ARROW);
            d = VideoAnalysisModel.addStroke(d, 0, new float[] {0.7f, 0.3f, 0.78f, 0.3f}, 0xFFFF5C72, VideoAnalysisModel.KIND_CIRCLE);
            d = VideoAnalysisModel.addNote(d, 0, 0.45f, 0.88f, 0xFFFFFFFF, "Space behind the line");
            s.put(VideoAnalysisModel.drawKey(id), d.toString());
        }
        Intent i = new Intent(androidx.test.core.app.ApplicationProvider.getApplicationContext(), VideoPlayerActivity.class);
        if (uri != null) i.setData(uri);
        VideoPlayerActivity a = Robolectric.buildActivity(VideoPlayerActivity.class, i).setup().get();
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        int W = 1080, H = 2280;
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File dir = new File("build/shots"); dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) { bmp.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }

    @Test public void clip10() throws Exception { shot("video-10", Uri.parse("content://shots/clipA")); }

    @Test @Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 1.3f)
    public void clip13() throws Exception { shot("video-13", Uri.parse("content://shots/clipB")); }

    @Test public void empty10() throws Exception { shot("video-empty-10", null); }
}
